package com.jarvis.mobile.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jarvis.mobile.core.accessibility.JarvisAccessibilityService
import com.jarvis.mobile.core.agents.AgentScheduler
import com.jarvis.mobile.core.database.ActivityEntity
import com.jarvis.mobile.core.database.ChatMessageEntity
import com.jarvis.mobile.core.database.MemoryEntity
import com.jarvis.mobile.core.di.AppContainer
import com.jarvis.mobile.core.model.AccentOption
import com.jarvis.mobile.core.model.ActivityEntry
import com.jarvis.mobile.core.model.AgentConfig
import com.jarvis.mobile.core.model.AgentStatus
import com.jarvis.mobile.core.model.ChatMessage
import com.jarvis.mobile.core.model.CoreState
import com.jarvis.mobile.core.model.Integration
import com.jarvis.mobile.core.model.JarvisSettings
import com.jarvis.mobile.core.model.LocalTaskItem
import com.jarvis.mobile.core.model.MemoryCategory
import com.jarvis.mobile.core.model.MemoryItem
import com.jarvis.mobile.core.model.NavSection
import com.jarvis.mobile.core.model.PendingConfirmation
import com.jarvis.mobile.core.model.ReminderItem
import com.jarvis.mobile.core.model.TimerItem
import com.jarvis.mobile.core.model.WorkflowConfig
import com.jarvis.mobile.core.permissions.PermissionStatusItem
import com.jarvis.mobile.core.security.SecureCredentialStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class JarvisUiState(
    val activeSection: NavSection = NavSection.JARVIS,
    val coreState: CoreState = CoreState.IDLE,
    val statusMessage: String = "Ready for voice or text commands.",
    val online: Boolean = true,
    val busy: Boolean = false,
    val messages: List<ChatMessage> = emptyList(),
    val memories: List<MemoryItem> = emptyList(),
    val reminders: List<ReminderItem> = emptyList(),
    val tasks: List<LocalTaskItem> = emptyList(),
    val timers: List<TimerItem> = emptyList(),
    val integrations: List<Integration> = emptyList(),
    val agents: List<AgentConfig> = AgentScheduler.starterAgents,
    val workflows: List<WorkflowConfig> = AgentScheduler.starterWorkflows,
    val activities: List<ActivityEntry> = emptyList(),
    val permissions: List<PermissionStatusItem> = emptyList(),
    val settings: JarvisSettings = JarvisSettings(),
    val pendingConfirmation: PendingConfirmation? = null,
    val audioLevel: Float = 0f,
    val partialTranscript: String = "",
    val voiceError: String? = null,
    val accessibilityEnabled: Boolean = false,
    val deviceControlPaused: Boolean = false
)

class JarvisViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(
        JarvisUiState(
            integrations = container.integrations,
            online = container.isNetworkAvailable(),
            settings = JarvisSettings(
                onboardingCompleted = container.secureStore.isOnboardingCompleted(),
                appLockEnabled = container.secureStore.isAppLockEnabled(),
                backendProxyUrl = container.secureStore.getBackendProxyUrl()
            )
        )
    )
    val uiState: StateFlow<JarvisUiState> = _uiState.asStateFlow()

    private var activeCommandJob: Job? = null

    init {
        container.onConfirmRequest = { request ->
            val deferred = CompletableDeferred<Boolean>()
            _uiState.update {
                it.copy(
                    pendingConfirmation = PendingConfirmation(request) { approved ->
                        _uiState.update { st -> st.copy(pendingConfirmation = null) }
                        deferred.complete(approved)
                    }
                )
            }
            deferred.await()
        }

        container.onStartInAppTimer = { seconds, label ->
            val item = TimerItem(UUID.randomUUID().toString(), label, seconds, seconds, true)
            _uiState.update { it.copy(timers = listOf(item) + it.timers) }
        }

        container.onStopAllAgents = {
            _uiState.update { state ->
                state.copy(agents = state.agents.map { it.copy(status = AgentStatus.STOPPED) })
            }
        }

        container.onVoiceTranscript = { transcript ->
            sendCommand(transcript)
        }

        observeDatabase()
        observeVoice()
        observePermissions()
        observeAccessibility()
        startTimerTicker()
    }

    private fun observeDatabase() {
        viewModelScope.launch {
            container.database.chatDao().observeAll().collect { rows ->
                _uiState.update { st ->
                    st.copy(
                        messages = rows.map {
                            ChatMessage(it.id, it.role, it.content, it.timestamp, it.engine, it.status)
                        }
                    )
                }
            }
        }
        viewModelScope.launch {
            container.database.memoryDao().observeAll().collect { rows ->
                _uiState.update { st ->
                    st.copy(
                        memories = rows.map {
                            val cat = runCatching { MemoryCategory.valueOf(it.category) }.getOrDefault(MemoryCategory.FACTS)
                            MemoryItem(it.id, cat, it.key, it.value, it.createdAt, it.source)
                        }
                    )
                }
            }
        }
        viewModelScope.launch {
            container.database.reminderDao().observeAll().collect { rows ->
                _uiState.update { st ->
                    st.copy(reminders = rows.map { ReminderItem(it.id, it.title, it.dueAt, it.completed, it.createdAt) })
                }
            }
        }
        viewModelScope.launch {
            container.database.taskDao().observeAll().collect { rows ->
                _uiState.update { st ->
                    st.copy(tasks = rows.map { LocalTaskItem(it.id, it.title, it.priority, it.completed, it.createdAt) })
                }
            }
        }
        viewModelScope.launch {
            container.database.activityDao().observeRecent().collect { rows ->
                _uiState.update { st ->
                    st.copy(
                        activities = rows.map {
                            ActivityEntry(
                                it.id, it.timestamp, it.userCommand, it.toolExecuted,
                                it.integrationUsed, it.category, it.status, it.result,
                                it.durationMs, it.errorDetails
                            )
                        }
                    )
                }
            }
        }
    }

    private fun observeVoice() {
        viewModelScope.launch {
            container.voiceEngine.state.collect { vs ->
                _uiState.update { st ->
                    val derivedState = when {
                        vs.listening -> CoreState.LISTENING
                        vs.speaking -> CoreState.SPEAKING
                        st.coreState == CoreState.LISTENING || st.coreState == CoreState.SPEAKING -> CoreState.IDLE
                        else -> st.coreState
                    }
                    st.copy(
                        coreState = derivedState,
                        audioLevel = vs.audioLevelRms,
                        partialTranscript = vs.partialTranscript,
                        voiceError = vs.lastError
                    )
                }
            }
        }
    }

    private fun observePermissions() {
        viewModelScope.launch {
            container.permissionManager.items.collect { list ->
                _uiState.update { it.copy(permissions = list) }
            }
        }
    }

    private fun observeAccessibility() {
        viewModelScope.launch {
            JarvisAccessibilityService.connected.collect { enabled ->
                _uiState.update {
                    it.copy(
                        accessibilityEnabled = enabled,
                        deviceControlPaused = JarvisAccessibilityService.automationPaused
                    )
                }
            }
        }
    }

    fun openAccessibilitySettings() {
        container.androidController.openAccessibilitySettings()
    }

    fun toggleDeviceControlPaused(paused: Boolean) {
        JarvisAccessibilityService.automationPaused = paused
        _uiState.update { it.copy(deviceControlPaused = paused) }
    }

    private fun startTimerTicker() {
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                _uiState.update { st ->
                    val updated = st.timers.map { t ->
                        if (t.running && t.remainingSeconds > 0) t.copy(remainingSeconds = t.remainingSeconds - 1) else t
                    }
                    st.copy(timers = updated.filter { it.remainingSeconds > 0 })
                }
            }
        }
    }

    fun selectSection(section: NavSection) {
        _uiState.update { it.copy(activeSection = section) }
    }

    fun sendCommand(raw: String) {
        val text = raw.trim()
        if (text.isEmpty() || _uiState.value.busy) return

        activeCommandJob = viewModelScope.launch {
            try {
                val online = runCatching { container.isNetworkAvailable() }.getOrDefault(false)
                _uiState.update {
                    it.copy(
                        online = online,
                        busy = true,
                        coreState = CoreState.THINKING,
                        statusMessage = "Processing command…"
                    )
                }

                runCatching {
                    container.database.chatDao().insert(
                        ChatMessageEntity(UUID.randomUUID().toString(), "user", SecureCredentialStore.redactSecrets(text), System.currentTimeMillis(), null, "ok")
                    )
                }

                val st = _uiState.value
                val result = container.orchestrator.process(
                    userInput = text,
                    localCommandMode = st.settings.localCommandMode,
                    online = online,
                    model = st.settings.geminiModel,
                    language = st.settings.language,
                    responseLength = st.settings.responseLength,
                    memoryContext = if (st.settings.memoryEnabled) st.memories.take(10).map { "${it.key}: ${it.value}" } else emptyList()
                )

                runCatching {
                    container.database.chatDao().insert(
                        ChatMessageEntity(
                            id = UUID.randomUUID().toString(),
                            role = "assistant",
                            content = result.reply,
                            timestamp = System.currentTimeMillis(),
                            engine = result.engineUsed,
                            status = if (result.success) "ok" else "error"
                        )
                    )
                    container.database.activityDao().insert(
                        ActivityEntity(
                            id = UUID.randomUUID().toString(),
                            timestamp = System.currentTimeMillis(),
                            userCommand = SecureCredentialStore.redactSecrets(text),
                            toolExecuted = result.toolExecuted,
                            integrationUsed = result.integrationUsed,
                            category = if (result.engineUsed == "local") "system" else "ai",
                            status = if (result.success) "success" else "failed",
                            result = SecureCredentialStore.redactSecrets(result.reply).take(240),
                            durationMs = result.durationMs,
                            errorDetails = result.errorDetails
                        )
                    )
                }

                _uiState.update {
                    it.copy(
                        busy = false,
                        coreState = if (result.success) CoreState.SUCCESS else CoreState.ERROR,
                        statusMessage = result.reply.take(80)
                    )
                }

                if (st.settings.autoSpeakResponses && result.success) {
                    container.voiceEngine.speak(result.reply, st.settings.spokenLanguage)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                val msg = "Something went wrong: ${e.message ?: e::class.simpleName ?: "unexpected error"}"
                _uiState.update {
                    it.copy(busy = false, coreState = CoreState.ERROR, statusMessage = msg.take(100))
                }
                runCatching {
                    container.database.chatDao().insert(
                        ChatMessageEntity(UUID.randomUUID().toString(), "assistant", msg, System.currentTimeMillis(), "local", "error")
                    )
                }
            }

            delay(1500L)
            _uiState.update { cur ->
                if (!cur.busy && (cur.coreState == CoreState.SUCCESS || cur.coreState == CoreState.ERROR)) {
                    cur.copy(coreState = CoreState.IDLE, statusMessage = "Ready for voice or text commands.")
                } else cur
            }
        }
    }

    fun stopActiveGeneration() {
        activeCommandJob?.cancel()
        JarvisAccessibilityService.automationPaused = true
        container.actionEngine.cancelAll()
        container.voiceEngine.stopListening()
        container.voiceEngine.stopSpeaking()
        _uiState.update {
            it.copy(
                busy = false,
                deviceControlPaused = true,
                coreState = CoreState.IDLE,
                statusMessage = "Stopped."
            )
        }
    }

    fun stopSpeaking() {
        container.voiceEngine.stopSpeaking()
    }

    fun testVoice() {
        val st = _uiState.value.settings
        container.voiceEngine.speechRate = st.voiceRate
        container.voiceEngine.speechPitch = st.voicePitch
        val sample = if (st.spokenLanguage.startsWith("el")) {
            "Ο JARVIS είναι έτοιμος."
        } else {
            "JARVIS Mobile is online and ready."
        }
        container.voiceEngine.speak(sample, st.spokenLanguage)
    }

    fun toggleIntegrationEnabled(id: String) {
        _uiState.update { st ->
            st.copy(integrations = st.integrations.map { if (it.id == id) it.copy(enabled = !it.enabled) else it })
        }
    }

    fun toggleIntegrationFavorite(id: String) {
        _uiState.update { st ->
            st.copy(integrations = st.integrations.map { if (it.id == id) it.copy(favorite = !it.favorite) else it })
        }
    }

    fun launchIntegration(integration: Integration) {
        sendCommand("Open ${integration.name}")
    }

    fun runAgentNow(agent: AgentConfig) {
        _uiState.update { st ->
            st.copy(agents = st.agents.map { if (it.id == agent.id) it.copy(status = AgentStatus.RUNNING) else it })
        }
        sendCommand(agent.systemInstructions)
    }

    fun toggleAgentPause(agentId: String) {
        _uiState.update { st ->
            st.copy(
                agents = st.agents.map {
                    if (it.id == agentId) {
                        it.copy(status = if (it.status == AgentStatus.PAUSED) AgentStatus.IDLE else AgentStatus.PAUSED)
                    } else it
                }
            )
        }
    }

    fun stopAllAgents() {
        JarvisAccessibilityService.automationPaused = true
        _uiState.update { st ->
            st.copy(
                deviceControlPaused = true,
                agents = st.agents.map { it.copy(status = AgentStatus.STOPPED) }
            )
        }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch { container.database.memoryDao().deleteById(id) }
    }

    fun clearAllMemories() {
        viewModelScope.launch { container.database.memoryDao().clearAll() }
    }

    fun clearChatHistory() {
        viewModelScope.launch { container.database.chatDao().clearAll() }
    }

    fun clearActivityLogs() {
        viewModelScope.launch { container.database.activityDao().clearAll() }
    }

    fun exportActivityLogs() {
        val text = _uiState.value.activities.joinToString("\n") {
            "[${it.status.uppercase()}] ${it.toolExecuted} (${it.durationMs}ms) — ${it.userCommand} -> ${it.result}"
        }.ifBlank { "No activity recorded yet." }
        container.androidController.shareExportedFile("jarvis_activity_log.txt", text)
    }

    fun updateSettings(transform: (JarvisSettings) -> JarvisSettings) {
        _uiState.update { st ->
            val updated = transform(st.settings)
            container.secureStore.setBackendProxyUrl(updated.backendProxyUrl)
            container.secureStore.setAppLockEnabled(updated.appLockEnabled)
            container.actionEngine.requireConfirmationForHigh = updated.requireApprovalHighRisk
            container.actionEngine.requireConfirmationForMedium = updated.requireApprovalMediumRisk
            container.voiceEngine.speechRate = updated.voiceRate
            container.voiceEngine.speechPitch = updated.voicePitch
            st.copy(settings = updated)
        }
    }

    fun completeOnboarding() {
        container.secureStore.setOnboardingCompleted(true)
        _uiState.update { it.copy(settings = it.settings.copy(onboardingCompleted = true)) }
    }

    fun setAccent(accent: AccentOption) = updateSettings { it.copy(accentColor = accent) }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return JarvisViewModel(container) as T
        }
    }
}
