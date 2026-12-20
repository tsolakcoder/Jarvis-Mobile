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
