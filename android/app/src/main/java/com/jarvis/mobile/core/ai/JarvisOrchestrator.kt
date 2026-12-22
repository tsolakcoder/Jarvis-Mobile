package com.jarvis.mobile.core.ai

import com.jarvis.mobile.core.actions.ActionEngine
import com.jarvis.mobile.core.model.ActionLifecycleStatus
import com.jarvis.mobile.core.model.ActionRequest
import com.jarvis.mobile.core.model.ChatSource
import com.jarvis.mobile.core.model.RiskLevel
import com.jarvis.mobile.core.model.TaskPlanStep
import kotlinx.coroutines.delay
import java.util.UUID

data class OrchestrationResult(
    val reply: String,
    val engineUsed: String,
    val success: Boolean,
    val toolExecuted: String,
    val integrationUsed: String,
    val durationMs: Long,
    val sources: List<ChatSource> = emptyList(),
    val planSteps: List<TaskPlanStep> = emptyList(),
    val errorDetails: String? = null
)

/**
 * Central AI orchestrator:
 * Input -> Intent Detection -> Local Command Check -> Gemini Planning -> Tool Selection
 *       -> Permission Check -> Confirmation -> Action Engine -> Result Validation -> Response
 */
class JarvisOrchestrator(
    private val actionEngine: ActionEngine,
    private val geminiClient: GeminiClient
) {
    suspend fun process(
        userInput: String,
        localCommandMode: Boolean,
        online: Boolean,
        model: String,
        language: String,
        responseLength: String,
        memoryContext: List<String>
    ): OrchestrationResult {
        val start = System.currentTimeMillis()

        // Step 1: Local offline command check (single or multi-step multitasking)
        if (localCommandMode) {
            val localMatches = LocalCommandEngine.parseAll(userInput)
            if (localMatches.isNotEmpty()) {
                val allSteps = mutableListOf<TaskPlanStep>()
                val replyLines = mutableListOf<String>()
                var allSucceeded = true
                var lastError: String? = null
                var totalDuration = 0L
                val executedTools = mutableListOf<String>()
                val usedIntegrations = mutableListOf<String>()

                for ((index, localMatch) in localMatches.withIndex()) {
                    val spec = ToolRegistry.byName(localMatch.toolName)
                    val request = ActionRequest(
                        id = UUID.randomUUID().toString(),
                        actionId = "${localMatch.toolName}_${System.currentTimeMillis()}_$index",
                        integrationId = spec?.integrationId ?: "local",
                        toolName = localMatch.toolName,
                        input = localMatch.input,
                        riskLevel = spec?.riskLevel ?: RiskLevel.LOW,
                        confirmationRequired = spec?.confirmationRequired ?: false,
                        summary = localMatch.summary
                    )
                    val prevTool = executedTools.lastOrNull()
                    if (prevTool != null &&
                        localMatch.toolName.startsWith("ui_") &&
                        (prevTool == "open_app_or_url" || prevTool == "play_media_in_app" || prevTool.startsWith("ui_"))
                    ) {
                        delay(750L)
                    }
                    val result = actionEngine.execute(request)
                    val ok = result.status == ActionLifecycleStatus.COMPLETED
                    if (!ok) {
                        allSucceeded = false
                        lastError = result.error
                    }
                    totalDuration += result.durationMs
                    executedTools.add(localMatch.toolName)
                    usedIntegrations.add(request.integrationId)
                    replyLines.add(
                        if (localMatches.size > 1) "${index + 1}. ${result.message}" else result.message
                    )
                    allSteps.add(
                        TaskPlanStep(
                            stepNumber = index + 1,
                            description = localMatch.summary,
                            status = if (ok) "completed" else "failed",
                            toolUsed = localMatch.toolName,
                            result = result.message,
                            error = result.error
                        )
                    )
                }

                return OrchestrationResult(
                    reply = replyLines.joinToString("\n"),
                    engineUsed = "local",
                    success = allSucceeded,
                    toolExecuted = executedTools.joinToString(", "),
                    integrationUsed = usedIntegrations.distinct().joinToString(", "),
                    durationMs = totalDuration.coerceAtLeast(1L),
                    planSteps = allSteps,
                    errorDetails = lastError
                )
            }
        }

        // Step 2: Offline guard — never pretend cloud AI works offline
        if (!online) {
            return OrchestrationResult(
                reply = "Offline mode active. Try local commands like \"Open camera\", \"Show battery\", \"Set a timer for 5 minutes\", or \"Remind me to study\".",
                engineUsed = "local",
                success = false,
                toolExecuted = "none",
                integrationUsed = "local",
                durationMs = (System.currentTimeMillis() - start).coerceAtLeast(1L),
                errorDetails = "OFFLINE"
            )
        }

        // Step 3: Cloud Gemini planning via secure backend proxy
        if (!geminiClient.isConfigured) {
            return OrchestrationResult(
                reply = "Local command not matched, and no Gemini backend proxy URL is configured yet. Add your proxy URL in Settings -> AI, or use built-in commands like \"Open Spotify\", \"Weather in Athens\", \"Wikipedia robotics\", or \"Show battery\".",
                engineUsed = "local",
                success = false,
                toolExecuted = "none",
                integrationUsed = "gemini",
                durationMs = (System.currentTimeMillis() - start).coerceAtLeast(1L),
                errorDetails = "PROXY_NOT_CONFIGURED"
            )
        }

        val cloudResult = geminiClient.chat(userInput, model, language, responseLength, memoryContext)
        return cloudResult.fold(
            onSuccess = { response ->
                val calls = response.allToolCalls.filter { ToolRegistry.byName(it.name) != null }
                if (calls.isNotEmpty()) {
                    val stepLines = mutableListOf<String>()
                    val planSteps = mutableListOf<TaskPlanStep>()
                    var allOk = true
                    var lastErr: String? = null
                    val toolNames = mutableListOf<String>()
                    val integrationNames = mutableListOf<String>()

                    for ((idx, call) in calls.withIndex()) {
                        val spec = ToolRegistry.byName(call.name)!!
                        val prevCloudTool = toolNames.lastOrNull()
                        if (prevCloudTool != null &&
                            call.name.startsWith("ui_") &&
                            (prevCloudTool == "open_app_or_url" || prevCloudTool == "play_media_in_app" || prevCloudTool.startsWith("ui_"))
                        ) {
                            delay(750L)
                        }
                        val exec = actionEngine.execute(
                            ActionRequest(
                                id = UUID.randomUUID().toString(),
                                actionId = "${call.name}_${System.currentTimeMillis()}_$idx",
                                integrationId = spec.integrationId,
                                toolName = call.name,
                                input = call.args,
                                riskLevel = spec.riskLevel,
                                confirmationRequired = spec.confirmationRequired,
                                summary = "${spec.name}: ${call.args}"
                            )
                        )
                        val ok = exec.status == ActionLifecycleStatus.COMPLETED
                        if (!ok) {
                            allOk = false
                            lastErr = exec.error
                        }
                        toolNames.add(call.name)
                        integrationNames.add(spec.integrationId)
                        stepLines.add(if (calls.size > 1) "${idx + 1}. ${exec.message}" else exec.message)
                        planSteps.add(
                            TaskPlanStep(
                                stepNumber = idx + 1,
                                description = spec.name,
                                status = if (ok) "completed" else "failed",
                                toolUsed = call.name,
                                result = exec.message,
                                error = exec.error
                            )
                        )
                    }

                    OrchestrationResult(
                        reply = "${response.text}\n\n${stepLines.joinToString("\n")}".trim(),
                        engineUsed = "gemini",
                        success = allOk,
                        toolExecuted = toolNames.joinToString(", "),
                        integrationUsed = integrationNames.distinct().joinToString(", "),
                        durationMs = (System.currentTimeMillis() - start).coerceAtLeast(1L),
                        sources = response.sources,
                        planSteps = planSteps,
                        errorDetails = lastErr
                    )
                } else {
                    OrchestrationResult(
                        reply = response.text,
                        engineUsed = "gemini",
                        success = true,
                        toolExecuted = "chat",
                        integrationUsed = "gemini",
                        durationMs = (System.currentTimeMillis() - start).coerceAtLeast(1L),
                        sources = response.sources
                    )
                }
            },
            onFailure = { err ->
                OrchestrationResult(
                    reply = "Cloud AI request failed: ${err.message}",
                    engineUsed = "gemini",
                    success = false,
                    toolExecuted = "chat",
                    integrationUsed = "gemini",
                    durationMs = (System.currentTimeMillis() - start).coerceAtLeast(1L),
                    errorDetails = err.message
                )
            }
        )
    }
}
