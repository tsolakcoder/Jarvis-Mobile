package com.jarvis.mobile.core.actions

import com.jarvis.mobile.core.model.ActionExecutionResult
import com.jarvis.mobile.core.model.ActionLifecycleStatus
import com.jarvis.mobile.core.model.ActionRequest
import com.jarvis.mobile.core.model.RiskLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.net.URI
import java.util.concurrent.ConcurrentHashMap

data class HandlerOutput(
    val message: String,
    val verified: Boolean = true
)

data class PermissionCheckResult(
    val granted: Boolean,
    val missing: List<String> = emptyList()
)

typealias ActionHandler = suspend (input: Map<String, String>) -> HandlerOutput

/**
 * Central Action Engine implementing the mandatory lifecycle:
 * PENDING -> VALIDATING -> CHECKING_PERMISSIONS -> WAITING_FOR_CONFIRMATION -> EXECUTING -> COMPLETED | FAILED | CANCELLED
 */
class ActionEngine(
    private val checkPermissions: suspend (List<String>) -> PermissionCheckResult,
    private val requestConfirmation: suspend (ActionRequest) -> Boolean,
    private val onLifecycleChange: (String, ActionLifecycleStatus, ActionRequest) -> Unit = { _, _, _ -> },
    var requireConfirmationForMedium: Boolean = false,
    var requireConfirmationForHigh: Boolean = true
) {
    private val handlers = ConcurrentHashMap<String, ActionHandler>()
    private val activeJobs = ConcurrentHashMap<String, Job>()

    fun registerHandler(toolName: String, handler: ActionHandler) {
        handlers[toolName] = handler
    }

    fun hasHandler(toolName: String): Boolean = handlers.containsKey(toolName)

    fun listRegisteredHandlers(): List<String> = handlers.keys.sorted()

    fun cancel(requestId: String): Boolean {
        val job = activeJobs.remove(requestId) ?: return false
        job.cancel()
        return true
    }

    fun cancelAll(): Int {
        val count = activeJobs.size
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        return count
    }

    suspend fun execute(request: ActionRequest): ActionExecutionResult {
        val start = System.currentTimeMillis()
        val trail = mutableListOf<ActionLifecycleStatus>()

        fun transition(status: ActionLifecycleStatus) {
            trail.add(status)
            onLifecycleChange(request.id, status, request)
        }

        fun finish(
            status: ActionLifecycleStatus,
            message: String,
            error: String? = null,
            verified: Boolean = false
        ): ActionExecutionResult {
            activeJobs.remove(request.id)
            return ActionExecutionResult(
                requestId = request.id,
                actionId = request.actionId,
                status = status,
                message = message,
                error = error,
                durationMs = (System.currentTimeMillis() - start).coerceAtLeast(1L),
                verified = verified,
                lifecycleTrail = trail.toList()
            )
        }

        // 1. PENDING
        transition(ActionLifecycleStatus.PENDING)

        // 2. VALIDATING
        transition(ActionLifecycleStatus.VALIDATING)
        if (request.toolName.isBlank()) {
            transition(ActionLifecycleStatus.FAILED)
            return finish(
                ActionLifecycleStatus.FAILED,
                "Action request failed validation: missing tool name.",
                error = "INVALID_TOOL_NAME"
            )
        }

        val handler = handlers[request.toolName]
        if (handler == null) {
            transition(ActionLifecycleStatus.FAILED)
            return finish(
                ActionLifecycleStatus.FAILED,
                "Tool \"${request.toolName}\" is not registered in the Action Engine.",
                error = "TOOL_NOT_REGISTERED"
            )
        }

        // 3. CHECKING_PERMISSIONS
        transition(ActionLifecycleStatus.CHECKING_PERMISSIONS)
        if (request.requiredPermissions.isNotEmpty()) {
            val perm = checkPermissions(request.requiredPermissions)
            if (!perm.granted) {
                transition(ActionLifecycleStatus.FAILED)
                return finish(
                    ActionLifecycleStatus.FAILED,
                    "Missing required permissions: ${perm.missing.joinToString(", ")}.",
                    error = "PERMISSION_DENIED:${perm.missing.joinToString(",")}"
                )
            }
        }

        // 4. WAITING_FOR_CONFIRMATION
        val needsConfirmation = request.confirmationRequired ||
            (request.riskLevel == RiskLevel.HIGH && requireConfirmationForHigh) ||
            (request.riskLevel == RiskLevel.MEDIUM && requireConfirmationForMedium)

        if (needsConfirmation) {
            transition(ActionLifecycleStatus.WAITING_FOR_CONFIRMATION)
            val approved = requestConfirmation(request)
            if (!approved) {
                transition(ActionLifecycleStatus.CANCELLED)
                return finish(
                    ActionLifecycleStatus.CANCELLED,
                    "Action cancelled by user before execution.",
                    error = "USER_CANCELLED"
                )
            }
        }

        // 5. EXECUTING with timeout, cancellation, and LOW-risk retries
        val maxAttempts = if (request.riskLevel == RiskLevel.LOW) (request.retries + 1).coerceAtLeast(1) else 1
        var lastError = ""

        for (attempt in 1..maxAttempts) {
            transition(ActionLifecycleStatus.EXECUTING)
            try {
                var output: HandlerOutput? = null
                coroutineScope {
                    val job = launch {
                        output = withTimeout(request.timeoutMs) {
                            handler(request.input)
                        }
                    }
                    activeJobs[request.id] = job
                    job.join()
                }
                val resolved = output ?: HandlerOutput("Action finished without output.", verified = false)
                transition(ActionLifecycleStatus.COMPLETED)
                return finish(
                    ActionLifecycleStatus.COMPLETED,
                    resolved.message,
                    verified = resolved.verified
                )
            } catch (_: CancellationException) {
                transition(ActionLifecycleStatus.CANCELLED)
                return finish(
                    ActionLifecycleStatus.CANCELLED,
                    "Action execution was cancelled.",
                    error = "ABORTED"
                )
            } catch (e: Throwable) {
                lastError = e.message ?: e::class.simpleName ?: "Unknown error"
                if (attempt < maxAttempts) continue
            }
        }

        transition(ActionLifecycleStatus.FAILED)
        return finish(
            ActionLifecycleStatus.FAILED,
            "Action \"${request.toolName}\" failed: $lastError",
            error = lastError
        )
    }

    companion object {
        private val ALLOWED_SCHEMES = setOf(
            "https", "http", "mailto", "tel", "sms", "smsto", "spotify",
            "whatsapp", "tg", "discord", "geo", "google.navigation", "obsidian",
            "todoist", "slack", "zoommtg", "vnd.youtube"
        )

        fun isSafeLaunchUrl(rawUrl: String): Boolean {
            return runCatching {
                val trimmed = rawUrl.trim()
                if (trimmed.isEmpty()) return false
                val scheme = URI(trimmed).scheme?.lowercase() ?: return false
                scheme in ALLOWED_SCHEMES
            }.getOrDefault(false)
        }
    }
}
