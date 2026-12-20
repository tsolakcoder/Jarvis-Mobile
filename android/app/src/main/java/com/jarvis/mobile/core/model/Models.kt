package com.jarvis.mobile.core.model

import kotlinx.serialization.Serializable

enum class CoreState {
    IDLE,
    LISTENING,
    THINKING,
    EXECUTING,
    SPEAKING,
    SUCCESS,
    ERROR
}

enum class NavSection(val route: String) {
    JARVIS("jarvis"),
    AGENTS("agents"),
    INTEGRATIONS("integrations"),
    ACTIVITY("activity"),
    SETTINGS("settings")
}

enum class RiskLevel { LOW, MEDIUM, HIGH }

enum class ActionLifecycleStatus {
    PENDING,
    VALIDATING,
    CHECKING_PERMISSIONS,
    WAITING_FOR_CONFIRMATION,
    EXECUTING,
    COMPLETED,
    FAILED,
    CANCELLED
}

enum class IntegrationCategory(val label: String) {
    GOOGLE("Google Ecosystem"),
    MUSIC_MEDIA("Music and Media"),
    COMMUNICATION("Communication"),
    PRODUCTIVITY("Productivity"),
    EDUCATION("Education"),
    CREATIVITY("Creativity"),
    DEVELOPER("Developer Tools"),
    CLOUD_STORAGE("Cloud Storage"),
    AUTOMATION("Automation"),
    RESEARCH("Research and Utilities"),
    ANDROID_SYSTEM("Android System Tools")
}

enum class ConnectionType(val label: String) {
    ANDROID_INTENT("Android Intent"),
    DEEP_LINK("Deep Link"),
    OFFICIAL_REST_API("Official REST API"),
    OAUTH_2("OAuth 2.0"),
    WEBHOOK("Webhook"),
    AUTOMATION_SERVICE("Automation Service"),
    LOCAL_SYSTEM_API("Local System API")
}

enum class AuthType { NONE, OAUTH2, API_KEY, WEBHOOK_SECRET, RUNTIME_PERMISSION }

enum class ConnectionStatus(val label: String) {
    CONNECTED("Connected"),
    AVAILABLE("Available"),
    REQUIRES_SETUP("Requires setup"),
    REQUIRES_AUTHORIZATION("Requires authorization"),
    APP_NOT_INSTALLED("App not installed"),
    UNSUPPORTED("Unsupported"),
    DISABLED("Disabled")
}

@Serializable
data class IntegrationAction(
    val actionId: String,
    val name: String,
    val description: String,
    val riskLevel: RiskLevel,
    val permissionRequirements: List<String> = emptyList(),
    val confirmationRequired: Boolean = false,
    val executionHandler: String
)

data class Integration(
    val id: String,
    val name: String,
    val description: String,
    val category: IntegrationCategory,
    val packageName: String? = null,
    val website: String,
    val deepLinkScheme: String? = null,
    val connectionType: ConnectionType,
    val authenticationType: AuthType,
    val connectionStatus: ConnectionStatus,
    val supportedActions: List<IntegrationAction>,
    val requiredPermissions: List<String> = emptyList(),
    val limitations: String,
    val setupInstructions: String,
    val enabled: Boolean = true,
    val favorite: Boolean = false,
    val lastUsed: String? = null
)

data class ActionRequest(
    val id: String,
    val actionId: String,
    val integrationId: String,
    val toolName: String,
    val input: Map<String, String>,
    val riskLevel: RiskLevel,
    val confirmationRequired: Boolean,
    val requiredPermissions: List<String> = emptyList(),
    val source: String = "orchestrator",
    val summary: String,
    val retries: Int = 1,
    val timeoutMs: Long = 20_000L
)

data class ActionExecutionResult(
    val requestId: String,
    val actionId: String,
    val status: ActionLifecycleStatus,
    val message: String,
    val error: String? = null,
    val durationMs: Long,
    val verified: Boolean,
    val lifecycleTrail: List<ActionLifecycleStatus>,
    val completedAt: Long = System.currentTimeMillis()
)

data class TaskPlanStep(
    val stepNumber: Int,
    val description: String,
    val status: String,
    val toolUsed: String,
    val result: String? = null,
    val error: String? = null
)

data class ChatSource(
    val url: String,
    val title: String
)

data class ChatMessage(
    val id: String,
    val role: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val engine: String? = null,
    val status: String = "ok",
    val sources: List<ChatSource> = emptyList(),
    val planSteps: List<TaskPlanStep> = emptyList()
)

enum class MemoryCategory(val label: String) {
    PREFERENCES("Preferences"),
    SETTINGS("Settings"),
    FACTS("Facts"),
    COMMANDS("Commands"),
    FAVORITES("Favorites"),
    CONVERSATIONS("Conversations"),
    AGENTS("Agents"),
    WORKFLOWS("Workflows"),
    TASKS("Tasks")
}

data class MemoryItem(
    val id: String,
    val category: MemoryCategory,
    val key: String,
    val value: String,
    val createdAt: Long = System.currentTimeMillis(),
    val source: String = "user"
)

data class ReminderItem(
    val id: String,
    val title: String,
    val dueAt: String,
    val completed: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class LocalTaskItem(
    val id: String,
    val title: String,
    val priority: String = "medium",
    val completed: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class TimerItem(
    val id: String,
    val label: String,
    val totalSeconds: Int,
    val remainingSeconds: Int,
    val running: Boolean = true
)

enum class AgentStatus { IDLE, RUNNING, PAUSED, STOPPED, ERROR }

data class AgentConfig(
    val id: String,
    val name: String,
    val description: String,
    val templateType: String,
    val systemInstructions: String,
    val allowedTools: List<String>,
    val schedule: String,
    val enabled: Boolean = true,
    val status: AgentStatus = AgentStatus.IDLE,
    val lastRunSummary: String? = null,
    val lastRunAt: Long? = null
)

data class WorkflowStep(
    val id: String,
    val kind: String,
    val label: String,
    val detail: String,
    val requiresApproval: Boolean = false
)

data class WorkflowConfig(
    val id: String,
    val name: String,
    val description: String,
    val triggerLabel: String,
    val enabled: Boolean = true,
    val steps: List<WorkflowStep>
)

data class ActivityEntry(
    val id: String,
    val timestamp: Long = System.currentTimeMillis(),
    val userCommand: String,
    val toolExecuted: String,
    val integrationUsed: String,
    val category: String,
    val status: String,
    val result: String,
    val durationMs: Long,
    val errorDetails: String? = null
)

enum class AccentOption(val label: String) {
    CYAN("Electric Cyan"),
    COBALT("Cobalt"),
    EMERALD("Emerald"),
    AMBER("Amber")
}

data class JarvisSettings(
    val language: String = "en",
    val spokenLanguage: String = "en-US",
    val theme: String = "dark",
    val accentColor: AccentOption = AccentOption.CYAN,
    val reducedMotion: Boolean = false,
    val geminiModel: String = "gemini-2.5-flash",
    val responseLength: String = "balanced",
    val localCommandMode: Boolean = true,
    val voiceRate: Float = 1.0f,
    val voicePitch: Float = 1.0f,
    val autoSpeakResponses: Boolean = false,
    val memoryEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val backgroundAgentsEnabled: Boolean = true,
    val requireApprovalMediumRisk: Boolean = false,
    val requireApprovalHighRisk: Boolean = true,
    val appLockEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val backendProxyUrl: String = ""
)

data class PendingConfirmation(
    val request: ActionRequest,
    val onDecision: (Boolean) -> Unit
)
