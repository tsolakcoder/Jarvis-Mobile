package com.jarvis.mobile.core.di

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.jarvis.mobile.core.accessibility.JarvisAccessibilityService
import com.jarvis.mobile.core.actions.ActionEngine
import com.jarvis.mobile.core.actions.HandlerOutput
import com.jarvis.mobile.core.actions.PermissionCheckResult
import com.jarvis.mobile.core.ai.GeminiClient
import com.jarvis.mobile.core.ai.JarvisOrchestrator
import com.jarvis.mobile.core.database.JarvisDatabase
import com.jarvis.mobile.core.database.MemoryEntity
import com.jarvis.mobile.core.database.ReminderEntity
import com.jarvis.mobile.core.database.TaskEntity
import com.jarvis.mobile.core.model.ActionRequest
import com.jarvis.mobile.core.model.Integration
import com.jarvis.mobile.core.notifications.NotificationHelper
import com.jarvis.mobile.core.permissions.PermissionManager
import com.jarvis.mobile.core.security.SecureCredentialStore
import com.jarvis.mobile.core.voice.VoiceEngine
import com.jarvis.mobile.integrations.IntegrationCatalog
import com.jarvis.mobile.integrations.android.AndroidController
import com.jarvis.mobile.integrations.research.PublicResearchClient
import kotlinx.coroutines.flow.first
import okhttp3.OkHttpClient
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Lightweight dependency injection container shared across Activities, ViewModels, and Workers.
 */
class AppContainer(private val appContext: Context) {

    val secureStore = SecureCredentialStore(appContext)
    val database = JarvisDatabase.getInstance(appContext)
    val permissionManager = PermissionManager(appContext)
    val notificationHelper = NotificationHelper(appContext)
    val androidController = AndroidController(appContext)

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    val researchClient = PublicResearchClient(httpClient)
    val geminiClient = GeminiClient(httpClient) { secureStore.getBackendProxyUrl() }
    val integrations: List<Integration> = IntegrationCatalog.buildAll(androidController)

    var onConfirmRequest: (suspend (ActionRequest) -> Boolean)? = null
    var onStartInAppTimer: ((Int, String) -> Unit)? = null
    var onStopAllAgents: (() -> Unit)? = null
    var onVoiceTranscript: ((String) -> Unit)? = null

    val voiceEngine = VoiceEngine(appContext) { transcript ->
        onVoiceTranscript?.invoke(transcript)
    }

    val actionEngine: ActionEngine = ActionEngine(
        checkPermissions = { perms ->
            val (granted, missing) = permissionManager.checkAll(perms)
            PermissionCheckResult(granted, missing)
        },
        requestConfirmation = { req ->
            onConfirmRequest?.invoke(req) ?: false
        }
    ).also { engine ->
        registerCoreHandlers(engine)
    }

    val orchestrator = JarvisOrchestrator(actionEngine, geminiClient)

    fun currentSpokenLanguageTag(): String = "en-US"

    fun isNetworkAvailable(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun registerCoreHandlers(engine: ActionEngine) {
        engine.registerHandler("open_app_or_url") { input ->
            val rawName = input["appName"].orEmpty().trim()
            val name = rawName
                .replace(Regex("""^the\s+""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""\s+(?:app|application|εφαρμογή|εφαρμογη)$""", RegexOption.IGNORE_CASE), "")
                .trim()
            val match = integrations.firstOrNull {
                it.name.equals(name, ignoreCase = true) || it.id.equals(name, ignoreCase = true)
            } ?: integrations
                .filter { it.name.contains(name, ignoreCase = true) || name.contains(it.name, ignoreCase = true) }
                .maxByOrNull { it.name.length }

            val result = if (match != null) {
                androidController.launchApp(match.packageName, match.website, match.deepLinkScheme)
            } else {
                androidController.launchAppByLabel(name).recoverCatching {
                    androidController.openUrl("https://www.google.com/search?q=${java.net.URLEncoder.encode(name, "UTF-8")}").getOrThrow()
                }
            }
            result.fold(
                onSuccess = { HandlerOutput(it, verified = true) },
                onFailure = { throw it }
            )
        }

        engine.registerHandler("set_timer") { input ->
            val minutes = input["minutes"]?.toDoubleOrNull() ?: 5.0
            val seconds = (minutes * 60).toInt().coerceAtLeast(1)
            val label = input["label"].orEmpty().ifBlank { "JARVIS Timer" }
            onStartInAppTimer?.invoke(seconds, label)
            androidController.setTimer(seconds, label)
            HandlerOutput("Started timer for ${"%.1f".format(minutes).removeSuffix(".0")} min ($label).")
        }

        engine.registerHandler("start_focus_mode") { input ->
            val minutes = input["minutes"]?.toIntOrNull() ?: 25
            onStartInAppTimer?.invoke(minutes * 60, "Focus Session")
            HandlerOutput("Focus mode started for $minutes minutes.")
        }

        engine.registerHandler("create_reminder") { input ->
            val title = input["title"].orEmpty().ifBlank { "Reminder" }
            val due = input["dueAt"].orEmpty().ifBlank { "Upcoming" }
            database.reminderDao().upsert(
                ReminderEntity(UUID.randomUUID().toString(), title, due, false, System.currentTimeMillis())
            )
            notificationHelper.show(NotificationHelper.CHANNEL_REMINDERS, "Reminder saved", "$title ($due)")
            HandlerOutput("Saved reminder: \"$title\" ($due).")
        }

        engine.registerHandler("create_task") { input ->
            val title = input["title"].orEmpty().ifBlank { "Task" }
            val priority = input["priority"].orEmpty().ifBlank { "medium" }
            database.taskDao().upsert(
                TaskEntity(UUID.randomUUID().toString(), title, priority, false, System.currentTimeMillis())
            )
            HandlerOutput("Added task: \"$title\" ($priority priority).")
        }

        engine.registerHandler("get_battery_status") {
            val snap = androidController.getBatteryStatus()
            val state = if (snap.charging) "charging" else "not charging"
            HandlerOutput("Battery level is ${snap.percent}% ($state).")
        }

        engine.registerHandler("open_camera") {
            HandlerOutput(androidController.openCamera().getOrThrow())
        }

        engine.registerHandler("open_calculator") {
            HandlerOutput(androidController.openCalculator().getOrThrow())
        }

        engine.registerHandler("open_settings") { input ->
            HandlerOutput(androidController.openSettings(input["section"].orEmpty().ifBlank { "main" }).getOrThrow())
        }

        engine.registerHandler("adjust_volume") { input ->
            HandlerOutput(androidController.adjustVolume(input["direction"].orEmpty().ifBlank { "down" }).getOrThrow())
        }

        engine.registerHandler("save_memory") { input ->
            val key = input["key"].orEmpty().ifBlank { "Fact" }
            val value = input["value"].orEmpty()
            if (SecureCredentialStore.containsSecret(value)) {
                throw IllegalArgumentException("Blocked: JARVIS never stores passwords, tokens, or API keys in local memory.")
            }
            val category = input["category"].orEmpty().ifBlank { "FACTS" }
            database.memoryDao().upsert(
                MemoryEntity(UUID.randomUUID().toString(), category, key, value, System.currentTimeMillis(), "user")
            )
            HandlerOutput("Saved to local memory: $key — \"$value\".")
        }

        engine.registerHandler("get_weather") { input ->
            val res = researchClient.getWeather(input["city"].orEmpty().ifBlank { "Athens" })
            HandlerOutput(res.summary)
        }

        engine.registerHandler("search_wikipedia") { input ->
            val res = researchClient.searchWikipedia(input["query"].orEmpty(), input["lang"].orEmpty().ifBlank { "en" })
            HandlerOutput(res.summary)
        }

        engine.registerHandler("search_arxiv") { input ->
            val res = researchClient.searchArxiv(input["query"].orEmpty())
            HandlerOutput(res.summary)
        }

        engine.registerHandler("search_github") { input ->
            val res = researchClient.searchGithub(input["query"].orEmpty())
            HandlerOutput(res.summary)
        }

        engine.registerHandler("prepare_message_draft") { input ->
            val channel = input["channel"].orEmpty().ifBlank { "email" }
            val recipient = input["recipient"].orEmpty()
            val subject = input["subject"].orEmpty().ifBlank { "Message from JARVIS" }
            val body = input["body"].orEmpty()
            HandlerOutput(androidController.openMessageDraft(channel, recipient, body, subject).getOrThrow())
        }

        engine.registerHandler("play_media_in_app") { input ->
            val query = input["query"].orEmpty().trim()
            val pkg = input["packageName"].orEmpty().ifBlank { "com.spotify.music" }
            val mediaType = input["mediaType"].orEmpty().ifBlank { "any" }

            // Check locally saved playlist shortcuts (saved with key "playlist:<name>")
            val savedShortcut = if (!query.startsWith("spotify:", ignoreCase = true) &&
                !query.startsWith("http", ignoreCase = true)
            ) {
                runCatching {
                    val saved = database.memoryDao().observeAll().first()
                        .filter { it.key.startsWith("playlist:", ignoreCase = true) }
                    saved.firstOrNull {
                        it.key.removePrefix("playlist:").trim().equals(query, ignoreCase = true)
                    } ?: saved.firstOrNull {
                        val name = it.key.removePrefix("playlist:").trim()
                        name.isNotEmpty() && (name.contains(query, ignoreCase = true) || query.contains(name, ignoreCase = true))
                    }
                }.getOrNull()
            } else null

            val resolvedQuery = savedShortcut?.value ?: query
            val resolvedType = if (savedShortcut != null) "playlist" else mediaType
            HandlerOutput(androidController.playMediaInApp(resolvedQuery, pkg, resolvedType).getOrThrow())
        }

        engine.registerHandler("control_media_playback") { input ->
            val cmd = input["command"].orEmpty().ifBlank { "play_pause" }
            HandlerOutput(androidController.controlMediaPlayback(cmd).getOrThrow())
        }

        engine.registerHandler("search_youtube") { input ->
            HandlerOutput(androidController.searchYouTube(input["query"].orEmpty()).getOrThrow())
        }

        engine.registerHandler("search_web") { input ->
            HandlerOutput(androidController.searchWeb(input["query"].orEmpty()).getOrThrow())
        }

        engine.registerHandler("navigate_to") { input ->
            HandlerOutput(androidController.openNavigation(input["destination"].orEmpty()).getOrThrow())
        }

        engine.registerHandler("set_alarm") { input ->
            val hour = input["hour"]?.toIntOrNull() ?: 8
            val minute = input["minute"]?.toIntOrNull() ?: 0
            val label = input["label"].orEmpty().ifBlank { "JARVIS Alarm" }
            HandlerOutput(androidController.setAlarm(hour, minute, label).getOrThrow())
        }

        engine.registerHandler("add_calendar_event") { input ->
            val title = input["title"].orEmpty().ifBlank { "JARVIS Event" }
            val desc = input["description"].orEmpty()
            HandlerOutput(androidController.openCalendarDraft(title, desc).getOrThrow())
        }

        engine.registerHandler("open_dialer") { input ->
            HandlerOutput(androidController.openDialer(input["phoneNumber"].orEmpty()).getOrThrow())
        }

        engine.registerHandler("create_note_in_app") { input ->
            val app = input["app"].orEmpty().lowercase()
            val pkg = when {
                app.contains("obsidian") -> "md.obsidian"
                app.contains("keep") -> "com.google.android.keep"
                app.contains("notion") -> "notion.id"
                app.contains("todoist") -> "com.todoist"
                app.contains("slack") -> "com.Slack"
                else -> null
            }
            val title = input["title"].orEmpty().ifBlank { "JARVIS Note" }
            val content = input["content"].orEmpty()
            HandlerOutput(androidController.sendNoteToApp(pkg, title, content).getOrThrow())
        }

        engine.registerHandler("ui_tap_text") { input ->
            HandlerOutput(JarvisAccessibilityService.tapByText(input["target"].orEmpty()).getOrThrow())
        }

        engine.registerHandler("ui_type_text") { input ->
            HandlerOutput(JarvisAccessibilityService.typeIntoInput(input["text"].orEmpty(), input["hint"]).getOrThrow())
        }

        engine.registerHandler("ui_scroll") { input ->
            HandlerOutput(JarvisAccessibilityService.scroll(input["direction"].orEmpty().ifBlank { "down" }).getOrThrow())
        }

        engine.registerHandler("ui_global_action") { input ->
            HandlerOutput(JarvisAccessibilityService.performGlobal(input["action"].orEmpty()).getOrThrow())
        }

        engine.registerHandler("ui_read_screen") {
            HandlerOutput(JarvisAccessibilityService.readVisibleSummary().getOrThrow())
        }

        engine.registerHandler("stop_all_agents") {
            JarvisAccessibilityService.automationPaused = true
            onStopAllAgents?.invoke()
            HandlerOutput("Stopped all active agents and paused device control.")
        }
    }
}
