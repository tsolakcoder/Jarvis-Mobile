package com.jarvis.mobile.core.ai

import com.jarvis.mobile.core.model.RiskLevel

data class RegisteredToolSpec(
    val name: String,
    val description: String,
    val integrationId: String,
    val riskLevel: RiskLevel,
    val confirmationRequired: Boolean,
    val runtime: String,
    val requiredParams: List<String> = emptyList()
)

/**
 * Central allowlisted tool registry shared between Gemini function calling and the Action Engine.
 * Only tools declared here may be invoked by the AI brain.
 */
object ToolRegistry {
    val coreTools: List<RegisteredToolSpec> = listOf(
        RegisteredToolSpec(
            name = "open_app_or_url",
            description = "Open an installed app via Android Intent or safe deep link/web URL.",
            integrationId = "sys-app-launcher",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "android",
            requiredParams = listOf("appName")
        ),
        RegisteredToolSpec(
            name = "set_timer",
            description = "Start a live countdown timer inside JARVIS or system Clock app.",
            integrationId = "sys-timer",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "android",
            requiredParams = listOf("minutes")
        ),
        RegisteredToolSpec(
            name = "create_reminder",
            description = "Save a local reminder in Room Database and optionally post a notification.",
            integrationId = "sys-alarm",
            riskLevel = RiskLevel.MEDIUM,
            confirmationRequired = false,
            runtime = "local",
            requiredParams = listOf("title")
        ),
        RegisteredToolSpec(
            name = "create_task",
            description = "Add a local task to the Room-backed task manager.",
            integrationId = "google-tasks",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "local",
            requiredParams = listOf("title")
        ),
        RegisteredToolSpec(
            name = "get_battery_status",
            description = "Read real battery level and charging status via BatteryManager.",
            integrationId = "sys-battery",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "android"
        ),
        RegisteredToolSpec(
            name = "open_calculator",
            description = "Launch the system calculator app via Intent.",
            integrationId = "sys-calculator",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "android"
        ),
        RegisteredToolSpec(
            name = "open_camera",
            description = "Launch the system camera app via Intent.",
            integrationId = "sys-camera",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "android"
        ),
        RegisteredToolSpec(
            name = "open_settings",
            description = "Open Android Settings (main, wifi, bluetooth, sound, display).",
            integrationId = "sys-settings",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "android"
        ),
        RegisteredToolSpec(
            name = "adjust_volume",
            description = "Raise, lower, or toggle mute on media volume via AudioManager.",
            integrationId = "sys-volume",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "android"
        ),
        RegisteredToolSpec(
            name = "start_focus_mode",
            description = "Start a Pomodoro focus session timer.",
            integrationId = "sys-focus-mode",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "local"
        ),
        RegisteredToolSpec(
            name = "save_memory",
            description = "Explicitly save a non-sensitive preference or fact to local Room memory.",
            integrationId = "sys-memory",
            riskLevel = RiskLevel.MEDIUM,
            confirmationRequired = false,
            runtime = "local",
            requiredParams = listOf("key", "value")
        ),
        RegisteredToolSpec(
            name = "get_weather",
            description = "Fetch real weather from the free Open-Meteo API.",
            integrationId = "open-meteo",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "network",
            requiredParams = listOf("city")
        ),
        RegisteredToolSpec(
            name = "search_wikipedia",
            description = "Search real Wikipedia articles in English or Greek.",
            integrationId = "wikipedia",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "network",
            requiredParams = listOf("query")
        ),
        RegisteredToolSpec(
            name = "search_arxiv",
            description = "Search scientific papers on arXiv.",
            integrationId = "arxiv",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "network",
            requiredParams = listOf("query")
        ),
        RegisteredToolSpec(
            name = "search_github",
            description = "Search public GitHub repositories.",
            integrationId = "github-search",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "network",
            requiredParams = listOf("query")
        ),
        RegisteredToolSpec(
            name = "prepare_message_draft",
            description = "Prepare an email or message draft for explicit user approval before opening composer.",
            integrationId = "gmail",
            riskLevel = RiskLevel.HIGH,
            confirmationRequired = true,
            runtime = "android",
            requiredParams = listOf("channel", "body")
        ),
        RegisteredToolSpec(
            name = "stop_all_agents",
            description = "Immediately stop all running local/scheduled AI agents.",
            integrationId = "sys-agents",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "local"
        ),
        RegisteredToolSpec(
            name = "play_media_in_app",
            description = "Search and play a song, artist, or playlist directly inside Spotify or default media app.",
            integrationId = "spotify",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "android",
            requiredParams = listOf("query")
        ),
        RegisteredToolSpec(
            name = "control_media_playback",
            description = "Control active media playback (play, pause, next, previous) in the currently playing app.",
            integrationId = "spotify",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "android",
            requiredParams = listOf("command")
        ),
        RegisteredToolSpec(
            name = "search_youtube",
            description = "Search directly inside the YouTube app.",
            integrationId = "youtube",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "android",
            requiredParams = listOf("query")
        ),
        RegisteredToolSpec(
            name = "search_web",
            description = "Perform a web search directly via Android search intent.",
            integrationId = "google-search",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "android",
            requiredParams = listOf("query")
        ),
        RegisteredToolSpec(
            name = "navigate_to",
            description = "Start turn-by-turn navigation directly inside Google Maps.",
            integrationId = "google-maps",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "android",
            requiredParams = listOf("destination")
        ),
        RegisteredToolSpec(
            name = "set_alarm",
            description = "Create an alarm directly inside the Android Clock app.",
            integrationId = "sys-alarm",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "android",
            requiredParams = listOf("hour", "minute")
        ),
        RegisteredToolSpec(
            name = "add_calendar_event",
            description = "Open a pre-filled event inside the user's Calendar app.",
            integrationId = "google-calendar",
            riskLevel = RiskLevel.MEDIUM,
            confirmationRequired = false,
            runtime = "android",
            requiredParams = listOf("title")
        ),
        RegisteredToolSpec(
            name = "open_dialer",
            description = "Pre-fill a phone number in the Android dialer (never calls automatically).",
            integrationId = "sms",
            riskLevel = RiskLevel.MEDIUM,
            confirmationRequired = false,
            runtime = "android",
            requiredParams = listOf("phoneNumber")
        ),
        RegisteredToolSpec(
            name = "create_note_in_app",
            description = "Create or send a note directly into Obsidian, Google Keep, Notion, or Share Sheet.",
            integrationId = "obsidian",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "android",
            requiredParams = listOf("title", "content")
        ),
        RegisteredToolSpec(
            name = "ui_tap_text",
            description = "Tap a visible button or item by its text/label using the optional Accessibility Service.",
            integrationId = "sys-app-launcher",
            riskLevel = RiskLevel.MEDIUM,
            confirmationRequired = false,
            runtime = "android",
            requiredParams = listOf("target")
        ),
        RegisteredToolSpec(
            name = "ui_type_text",
            description = "Type text into a non-password input or search box using the optional Accessibility Service.",
            integrationId = "sys-app-launcher",
            riskLevel = RiskLevel.MEDIUM,
            confirmationRequired = false,
            runtime = "android",
            requiredParams = listOf("text")
        ),
        RegisteredToolSpec(
            name = "ui_scroll",
            description = "Scroll the active screen up or down using the optional Accessibility Service.",
            integrationId = "sys-app-launcher",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "android",
            requiredParams = listOf("direction")
        ),
        RegisteredToolSpec(
            name = "ui_global_action",
            description = "Perform Home, Back, Recents, Notifications, Quick Settings, or Screenshot via Accessibility Service.",
            integrationId = "sys-settings",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "android",
            requiredParams = listOf("action")
        ),
        RegisteredToolSpec(
            name = "ui_read_screen",
            description = "Read non-password visible text labels from the active screen via Accessibility Service.",
            integrationId = "sys-app-launcher",
            riskLevel = RiskLevel.LOW,
            confirmationRequired = false,
            runtime = "android"
        )
    )

    fun byName(name: String): RegisteredToolSpec? = coreTools.find { it.name == name }
}
