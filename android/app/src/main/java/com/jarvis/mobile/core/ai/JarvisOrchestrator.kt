package com.jarvis.mobile.core.ai

import com.jarvis.mobile.core.actions.ActionEngine
import com.jarvis.mobile.core.model.ActionLifecycleStatus
import com.jarvis.mobile.core.model.ActionRequest
import com.jarvis.mobile.core.model.ChatSource
import com.jarvis.mobile.core.model.RiskLevel
import com.jarvis.mobile.core.model.TaskPlanStep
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

        // Step 1: Local offline command check
        if (localCommandMode) {
            val localMatch = LocalCommandEngine.parse(userInput)
            if (localMatch != null) {
                val spec = ToolRegistry.byName(localMatch.toolName)
                val request = ActionRequest(
                    id = UUID.randomUUID().toString(),
                    actionId = "${localMatch.toolName}_${System.currentTimeMillis()}",
                    integrationId = spec?.integrationId ?: "local",
                    toolName = localMatch.toolName,
                    input = localMatch.input,
                    riskLevel = spec?.riskLevel ?: RiskLevel.LOW,
                    confirmationRequired = spec?.confirmationRequired ?: false,
                    summary = localMatch.summary
                )
                val result = actionEngine.execute(request)
                val steps = result.lifecycleTrail.mapIndexed { idx, st ->
                    TaskPlanStep(
                        stepNumber = idx + 1,
                        description = st.name.replace('_', ' '),
                        status = if (st == ActionLifecycleStatus.FAILED) "failed" else "completed",
                        toolUsed = localMatch.toolName,
                        result = if (idx == result.lifecycleTrail.lastIndex) result.message else null
                    )
                }
                return OrchestrationResult(
                    reply = result.message,
                    engineUsed = "local",
                    success = result.status == ActionLifecycleStatus.COMPLETED,
                    toolExecuted = localMatch.toolName,
                    integrationUsed = request.integrationId,
                    durationMs = result.durationMs,
                    planSteps = steps,
                    errorDetails = result.error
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
                val toolName = response.suggestedToolName
                if (toolName != null && ToolRegistry.byName(toolName) != null) {
                    val spec = ToolRegistry.byName(toolName)!!
                    val exec = actionEngine.execute(
                        ActionRequest(
                            id = UUID.randomUUID().toString(),
                            actionId = "${toolName}_${System.currentTimeMillis()}",
                            integrationId = spec.integrationId,
                            toolName = toolName,
                            input = response.suggestedToolInput,
                            riskLevel = spec.riskLevel,
                            confirmationRequired = spec.confirmationRequired,
                            summary = "${spec.name}: ${response.suggestedToolInput}"
                        )
                    )
                    OrchestrationResult(
                        reply = "${response.text}\n\n${exec.message}".trim(),
                        engineUsed = "gemini",
                        success = exec.status == ActionLifecycleStatus.COMPLETED,
                        toolExecuted = toolName,
                        integrationUsed = spec.integrationId,
                        durationMs = (System.currentTimeMillis() - start).coerceAtLeast(1L),
                        sources = response.sources,
                        errorDetails = exec.error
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
