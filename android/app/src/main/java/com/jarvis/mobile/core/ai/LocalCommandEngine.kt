package com.jarvis.mobile.core.ai

data class LocalCommandMatch(
    val toolName: String,
    val input: Map<String, String>,
    val summary: String
)

/**
 * Zero-latency offline local command parser supporting English and Greek commands.
 * Runs before calling Gemini so basic device controls work completely offline.
 */
object LocalCommandEngine {

    private val timerRegex = Regex("""(\d+(?:\.\d+)?)\s*(minute|minutes|min|mins|λεπτά|λεπτό|λεπτα|second|seconds|sec|secs|δευτερόλεπτα)""", RegexOption.IGNORE_CASE)

    fun parse(rawInput: String): LocalCommandMatch? {
        val text = rawInput.trim()
        val lower = text.lowercase()

        // Battery
        if (lower.contains("battery") || lower.contains("μπαταρία") || lower.contains("μπαταρια")) {
            return LocalCommandMatch(
                toolName = "get_battery_status",
                input = emptyMap(),
                summary = "Check device battery level"
            )
        }

        // Camera
        val hasOpenVerb = listOf("open", "launch", "άνοιξε", "ανοιξε").any { lower.contains(it) }
        if (hasOpenVerb && listOf("camera", "κάμερα", "καμερα").any { lower.contains(it) }) {
            return LocalCommandMatch(
                toolName = "open_camera",
                input = emptyMap(),
                summary = "Open system camera"
            )
        }

        // Calculator
        if (hasOpenVerb && listOf("calculator", "αριθμομηχανή", "αριθμομηχανη", "κομπιουτεράκι").any { lower.contains(it) }) {
            return LocalCommandMatch(
                toolName = "open_calculator",
                input = emptyMap(),
                summary = "Open calculator"
            )
        }

        // System settings
        if (lower.contains("wifi settings") || lower.contains("wi-fi") || lower.contains("ρυθμίσεις wifi")) {
            return LocalCommandMatch("open_settings", mapOf("section" to "wifi"), "Open Wi-Fi settings")
        }
        if (lower.contains("bluetooth settings") || lower.contains("ρυθμίσεις bluetooth")) {
            return LocalCommandMatch("open_settings", mapOf("section" to "bluetooth"), "Open Bluetooth settings")
        }
        if (hasOpenVerb && listOf("settings", "ρυθμίσεις", "ρυθμισεις").any { lower.contains(it) }) {
            return LocalCommandMatch("open_settings", mapOf("section" to "main"), "Open Android settings")
        }

        // Volume controls
        if (lower.contains("volume down") || lower.contains("turn the volume down") || lower.contains("χαμήλωσε") || lower.contains("χαμηλωσε")) {
            return LocalCommandMatch("adjust_volume", mapOf("direction" to "down"), "Lower media volume")
        }
        if (lower.contains("volume up") || lower.contains("turn the volume up") || lower.contains("δυνάμωσε") || lower.contains("δυναμωσε")) {
            return LocalCommandMatch("adjust_volume", mapOf("direction" to "up"), "Raise media volume")
        }
        if (lower.contains("mute") || lower.contains("σίγαση") || lower.contains("σιγαση")) {
            return LocalCommandMatch("adjust_volume", mapOf("direction" to "mute"), "Toggle media mute")
        }

        // Stop agents
        if (lower.contains("stop all") && (lower.contains("agent") || lower.contains("πράκτορ"))) {
            return LocalCommandMatch("stop_all_agents", emptyMap(), "Stop all active agents")
        }

        // Focus mode
        if (lower.contains("focus mode") || lower.contains("pomodoro") || lower.contains("λειτουργία εστίασης")) {
            val mins = timerRegex.find(lower)?.groupValues?.getOrNull(1) ?: "25"
            return LocalCommandMatch("start_focus_mode", mapOf("minutes" to mins), "Start $mins-minute focus session")
        }

        // Timer
        if (lower.contains("timer") || lower.contains("χρονόμετρο") || lower.contains("χρονομετρο")) {
            val match = timerRegex.find(lower)
            if (match != null) {
                val amount = match.groupValues[1].toDoubleOrNull() ?: 5.0
                val unit = match.groupValues[2].lowercase()
                val minutes = if (unit.startsWith("sec") || unit.startsWith("δευτ")) amount / 60.0 else amount
                return LocalCommandMatch(
                    toolName = "set_timer",
                    input = mapOf("minutes" to minutes.toString(), "label" to "JARVIS Timer"),
                    summary = "Set timer for $amount $unit"
                )
            }
        }

        // Explicit remember command
        val rememberEn = Regex("""^remember\s+(?:that\s+)?(.+)""", RegexOption.IGNORE_CASE).find(text)
        val rememberEl = Regex("""^(?:θυμήσου|θυμησου)\s+(?:ότι|οτι)?\s*(.+)""", RegexOption.IGNORE_CASE).find(text)
        val remembered = rememberEn?.groupValues?.getOrNull(1) ?: rememberEl?.groupValues?.getOrNull(1)
        if (!remembered.isNullOrBlank()) {
            return LocalCommandMatch(
                toolName = "save_memory",
                input = mapOf("key" to "Note", "value" to remembered.trim(), "category" to "FACTS"),
                summary = "Save fact to local memory"
            )
        }

        // Create reminder
        val reminderMatch = Regex("""(?:remind me to|create a reminder(?: for)?|υπενθύμισε μου|φτιάξε υπενθύμιση)\s+(.+)""", RegexOption.IGNORE_CASE).find(text)
        if (reminderMatch != null) {
            val title = reminderMatch.groupValues[1].trim()
            return LocalCommandMatch(
                toolName = "create_reminder",
                input = mapOf("title" to title, "dueAt" to "Upcoming"),
                summary = "Create reminder: $title"
            )
        }

        // Media playback controls (inside whichever media app is active)
        if (lower.contains("pause music") || lower.contains("pause song") || lower.contains("παύση μουσικής") || lower.contains("σταμάτα τη μουσική")) {
            return LocalCommandMatch("control_media_playback", mapOf("command" to "pause"), "Pause active media playback")
        }
        if (lower.contains("resume music") || lower.contains("resume song") || lower.contains("συνέχισε τη μουσική")) {
            return LocalCommandMatch("control_media_playback", mapOf("command" to "play"), "Resume media playback")
        }
        if (lower.contains("next song") || lower.contains("next track") || lower.contains("skip song") || lower.contains("επόμενο τραγούδι")) {
            return LocalCommandMatch("control_media_playback", mapOf("command" to "next"), "Skip to next track")
        }
        if (lower.contains("previous song") || lower.contains("previous track") || lower.contains("προηγούμενο τραγούδι")) {
            return LocalCommandMatch("control_media_playback", mapOf("command" to "previous"), "Go to previous track")
        }

        // Play music inside Spotify / media app
        val playMatch = Regex("""^(?:play|βάλε|βαλε)\s+(.+?)(?:\s+(?:on|in|στο)\s+(?:spotify|youtube music|music|μουσική))?\.?$""", RegexOption.IGNORE_CASE).find(text)
        if (playMatch != null) {
            val query = playMatch.groupValues[1].trim()
            if (query.isNotEmpty()) {
                val pkg = if (lower.contains("youtube music")) "com.google.android.apps.youtube.music" else "com.spotify.music"
                return LocalCommandMatch(
                    toolName = "play_media_in_app",
                    input = mapOf("query" to query, "packageName" to pkg),
                    summary = "Play \"$query\" in media app"
                )
            }
        }

        // Search directly inside YouTube
        val ytMatch = Regex("""(?:search\s+youtube\s+(?:for\s+)?|youtube\s+search\s+|ψάξε\s+στο\s+youtube\s+)(.+)""", RegexOption.IGNORE_CASE).find(text)
        if (ytMatch != null) {
            val query = ytMatch.groupValues[1].trim()
            return LocalCommandMatch("search_youtube", mapOf("query" to query), "Search YouTube for \"$query\"")
        }

        // Navigate directly inside Google Maps
        val navMatch = Regex("""(?:navigate to|directions to|take me to|οδήγησε με (?:στο|στη|στην|στον)|πλοήγηση (?:στο|στη|στην|στον))\s+(.+)""", RegexOption.IGNORE_CASE).find(text)
        if (navMatch != null) {
            val dest = navMatch.groupValues[1].trim()
            return LocalCommandMatch("navigate_to", mapOf("destination" to dest), "Navigate to $dest in Maps")
        }

        // Set real alarm in Clock app
        if (lower.contains("alarm") || lower.contains("ξυπνητήρι") || lower.contains("ξυπνητηρι")) {
            val timeMatch = Regex("""(\d{1,2}):(\d{2})""").find(text)
            if (timeMatch != null) {
                val hour = timeMatch.groupValues[1]
                val minute = timeMatch.groupValues[2]
                return LocalCommandMatch(
                    toolName = "set_alarm",
                    input = mapOf("hour" to hour, "minute" to minute, "label" to "JARVIS Alarm"),
                    summary = "Set alarm for $hour:$minute"
                )
            }
        }

        // Calendar event draft
        val calMatch = Regex("""(?:add calendar event|create calendar event|schedule meeting|φτιάξε εκδήλωση|νέα εκδήλωση)\s+(.+)""", RegexOption.IGNORE_CASE).find(text)
        if (calMatch != null) {
            val title = calMatch.groupValues[1].trim()
            return LocalCommandMatch("add_calendar_event", mapOf("title" to title), "Add calendar event: $title")
        }

        // Pre-fill dialer (never auto-calls)
        val callMatch = Regex("""^(?:call|dial|κάλεσε|καλεσε)\s+([0-9+\-\s]{5,20})""", RegexOption.IGNORE_CASE).find(text)
        if (callMatch != null) {
            val num = callMatch.groupValues[1].trim()
            return LocalCommandMatch("open_dialer", mapOf("phoneNumber" to num), "Open dialer for $num")
        }

        // Create note directly inside Obsidian / Keep / Notion
        val noteMatch = Regex("""(?:create note in|new note in|add note in|σημείωση στο)\s+(obsidian|keep|notion|todoist|slack)\s*[:\-]?\s*(.+)""", RegexOption.IGNORE_CASE).find(text)
        if (noteMatch != null) {
            val targetApp = noteMatch.groupValues[1].trim()
            val content = noteMatch.groupValues[2].trim()
            return LocalCommandMatch(
                toolName = "create_note_in_app",
                input = mapOf("app" to targetApp, "title" to content.take(40), "content" to content),
                summary = "Create note in $targetApp"
            )
        }

        // WhatsApp / Telegram / SMS pre-filled draft (requires explicit confirmation)
        val msgMatch = Regex("""(?:send|draft|prepare|στείλε|στειλε)\s+(?:a\s+)?(?:message\s+(?:on|via|to)\s+)?(whatsapp|telegram|sms)\s*[:\-]?\s*(.+)""", RegexOption.IGNORE_CASE).find(text)
        if (msgMatch != null) {
            val channel = msgMatch.groupValues[1].lowercase()
            val body = msgMatch.groupValues[2].trim()
            return LocalCommandMatch(
                toolName = "prepare_message_draft",
                input = mapOf("channel" to channel, "recipient" to "", "body" to body),
                summary = "Prepare $channel message draft (requires approval)"
            )
        }

        // Google / web search intent
        val webMatch = Regex("""^(?:search google for|google|search the web for|ψάξε στο google)\s+(.+)""", RegexOption.IGNORE_CASE).find(text)
        if (webMatch != null) {
            val query = webMatch.groupValues[1].trim()
            return LocalCommandMatch("search_web", mapOf("query" to query), "Search the web for \"$query\"")
        }

        // Open known apps
        val openMatch = Regex("""^(?:open|launch|άνοιξε|ανοιξε)\s+(.+?)\.?$""", RegexOption.IGNORE_CASE).find(text)
        if (openMatch != null) {
            val appName = openMatch.groupValues[1].trim()
            if (appName.isNotEmpty() && appName.length <= 40) {
                return LocalCommandMatch(
                    toolName = "open_app_or_url",
                    input = mapOf("appName" to appName),
                    summary = "Launch $appName"
                )
            }
        }

        // Weather quick lookup
        val weatherMatch = Regex("""weather(?:\s+in)?\s+([A-Za-zΑ-Ωα-ω\s]{2,30})""", RegexOption.IGNORE_CASE).find(text)
        if (weatherMatch != null) {
            val city = weatherMatch.groupValues[1].trim()
            return LocalCommandMatch("get_weather", mapOf("city" to city), "Fetch weather for $city")
        }

        // Wikipedia search
        val wikiMatch = Regex("""^(?:wikipedia|wiki|find information about|ψάξε στη wikipedia)\s+(.+)""", RegexOption.IGNORE_CASE).find(text)
        if (wikiMatch != null) {
            val query = wikiMatch.groupValues[1].trim()
            val lang = if (Regex("""[Α-Ωα-ω]""").containsMatchIn(query)) "el" else "en"
            return LocalCommandMatch("search_wikipedia", mapOf("query" to query, "lang" to lang), "Search Wikipedia for $query")
        }

        // Draft email
        if (lower.contains("draft an email") || lower.contains("email draft") || lower.contains("πρόχειρο email")) {
            return LocalCommandMatch(
                toolName = "prepare_message_draft",
                input = mapOf("channel" to "email", "recipient" to "", "subject" to "Draft from JARVIS", "body" to text),
                summary = "Prepare email draft (requires approval)"
            )
        }

        return null
    }
}
