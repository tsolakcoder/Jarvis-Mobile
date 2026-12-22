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

    private fun normalizeConversational(raw: String): String {
        var s = raw.trim()
            .trimEnd('.', '!', '?', ',')
            .trim()
        // Strip leading wake words and polite prefixes repeatedly
        val prefixRegex = Regex(
            """^(?:hey|hi|ok|okay|yo)?\s*(?:jarvis|τζαρβις|τζάρβις)[,:\s]+|^(?:please|can you|could you|would you|will you|i want you to|i need you to|μπορείς να|μπορεις να|παρακαλώ|παρακαλω)\s+""",
            RegexOption.IGNORE_CASE
        )
        repeat(3) {
            val next = prefixRegex.replace(s, "").trim()
            if (next == s) return@repeat
            s = next
        }
        // Strip trailing polite suffixes
        val suffixRegex = Regex("""\s+(?:please|for me|right now|now|παρακαλώ|παρακαλω)$""", RegexOption.IGNORE_CASE)
        s = suffixRegex.replace(s, "").trim().trimEnd('.', '!', '?', ',')
        return s
    }

    private fun cleanAppName(raw: String): String {
        return raw.trim()
            .replace(Regex("""^the\s+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+(?:app|application|εφαρμογή|εφαρμογη)$""", RegexOption.IGNORE_CASE), "")
            .trim()
            .trimEnd('.', '!', '?')
    }

    private fun cleanMediaQuery(raw: String): String {
        return raw.trim()
            .replace(Regex("""\s+(?:on|in|στο)\s+(?:spotify|youtube music|music|μουσική)$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^(?:my|the|a|τη|την|το)\s+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^(?:playlist|λίστα)(?:\s+(?:called|named|titled|με\s+όνομα))?\s+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+(?:playlist|λίστα)$""", RegexOption.IGNORE_CASE), "")
            .trim()
            .trim('"', '\'', '“', '”', '.', '!', '?')
    }

    fun parse(rawInput: String): LocalCommandMatch? {
        val text = normalizeConversational(rawInput)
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
        val hasOpenVerb = listOf("open", "launch", "start", "άνοιξε", "ανοιξε").any { lower.contains(it) }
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
        if (hasOpenVerb && !lower.contains("quick settings") && listOf("settings", "ρυθμίσεις", "ρυθμισεις").any { lower.contains(it) }) {
            return LocalCommandMatch("open_settings", mapOf("section" to "main"), "Open Android settings")
        }

        // Volume controls
        if (listOf("volume down", "turn the volume down", "turn volume down", "turn down the volume", "turn down volume", "lower volume", "lower the volume", "decrease volume", "quieter", "χαμήλωσε", "χαμηλωσε").any { lower.contains(it) }) {
            return LocalCommandMatch("adjust_volume", mapOf("direction" to "down"), "Lower media volume")
        }
        if (listOf("volume up", "turn the volume up", "turn volume up", "turn up the volume", "turn up volume", "raise volume", "raise the volume", "increase volume", "louder", "δυνάμωσε", "δυναμωσε").any { lower.contains(it) }) {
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

        // Save named playlist shortcut once ("save playlist Workout as https://open.spotify.com/playlist/...")
        val savePlaylistMatch = Regex(
            """^(?:save|remember|add|αποθήκευσε|θυμήσου)\s+(?:the\s+|my\s+)?(?:playlist|λίστα)\s+(.+?)\s+(?:as|=|:|ως)\s+(spotify:(?:playlist|album):[A-Za-z0-9]+|https?://open\.spotify\.com/(?:playlist|album)/[A-Za-z0-9]+(?:\?[^\s]*)?)$""",
            RegexOption.IGNORE_CASE
        ).find(text)
        if (savePlaylistMatch != null) {
            val playlistName = cleanMediaQuery(savePlaylistMatch.groupValues[1])
            val link = savePlaylistMatch.groupValues[2].trim()
            if (playlistName.isNotEmpty()) {
                return LocalCommandMatch(
                    toolName = "save_memory",
                    input = mapOf(
                        "key" to "playlist:$playlistName",
                        "value" to link,
                        "category" to "FAVORITES"
                    ),
                    summary = "Save playlist shortcut \"$playlistName\""
                )
            }
        }

        // Direct Spotify playlist/album/track/artist link or URI
        val spotifyLinkMatch = Regex("""(spotify:(?:playlist|album|track|artist):[A-Za-z0-9]+|https?://open\.spotify\.com/(?:playlist|album|track|artist)/[A-Za-z0-9]+(?:\?[^\s]*)?)""", RegexOption.IGNORE_CASE).find(text)
        if (spotifyLinkMatch != null) {
            val link = spotifyLinkMatch.groupValues[1]
            val type = if (link.contains("playlist", ignoreCase = true)) "playlist" else "any"
            return LocalCommandMatch(
                toolName = "play_media_in_app",
                input = mapOf("query" to link, "packageName" to "com.spotify.music", "mediaType" to type),
                summary = "Open Spotify link directly"
            )
        }

        // "Open Spotify and play ..."
        val openAndPlayMatch = Regex(
            """^(?:open|launch|start|άνοιξε|ανοιξε)\s+(?:the\s+)?(spotify|youtube music)(?:\s+app)?\s+(?:and|και)\s+(?:play|βάλε|βαλε)\s+(.+)$""",
            RegexOption.IGNORE_CASE
        ).find(text)
        if (openAndPlayMatch != null) {
            val app = openAndPlayMatch.groupValues[1].lowercase()
            val rawQuery = openAndPlayMatch.groupValues[2].trim()
            val isPlaylist = rawQuery.contains("playlist", ignoreCase = true) || rawQuery.contains("λίστα", ignoreCase = true)
            val query = cleanMediaQuery(rawQuery)
            val pkg = if (app.contains("youtube")) "com.google.android.apps.youtube.music" else "com.spotify.music"
            return LocalCommandMatch(
                toolName = "play_media_in_app",
                input = mapOf("query" to query, "packageName" to pkg, "mediaType" to if (isPlaylist) "playlist" else "any"),
                summary = "Play ${if (isPlaylist) "playlist " else ""}\"$query\" in $app"
            )
        }

        // Playlist requests: "open my workout playlist", "play the playlist Road Trip on Spotify"
        val playlistExplicitMatch = Regex(
            """^(?:play|open|launch|start|put on|βάλε|βαλε|άνοιξε|ανοιξε)\s+(?:my\s+|the\s+|a\s+|τη\s+|την\s+|το\s+)?(?:playlist|λίστα)(?:\s+(?:called|named|titled|με\s+όνομα))?\s+(.+?)(?:\s+(?:on|in|στο)\s+(?:spotify|youtube music|music|μουσική))?\.?$""",
            RegexOption.IGNORE_CASE
        ).find(text)
        val playlistTrailingMatch = Regex(
            """^(?:play|open|launch|start|put on|βάλε|βαλε|άνοιξε|ανοιξε)\s+(?:my\s+|the\s+|a\s+|τη\s+|την\s+|το\s+)?(.+?)\s+(?:playlist|λίστα)(?:\s+(?:on|in|στο)\s+(?:spotify|youtube music|music|μουσική))?\.?$""",
            RegexOption.IGNORE_CASE
        ).find(text)
        val matchedPlaylist = playlistExplicitMatch?.groupValues?.getOrNull(1)
            ?: playlistTrailingMatch?.groupValues?.getOrNull(1)
        if (!matchedPlaylist.isNullOrBlank()) {
            val query = cleanMediaQuery(matchedPlaylist)
            val pkg = if (lower.contains("youtube music")) "com.google.android.apps.youtube.music" else "com.spotify.music"
            return LocalCommandMatch(
                toolName = "play_media_in_app",
                input = mapOf("query" to query, "packageName" to pkg, "mediaType" to "playlist"),
                summary = "Play playlist \"$query\" in media app"
            )
        }

        // Play music inside Spotify / media app
        val playMatch = Regex("""^(?:play|put on|βάλε|βαλε)\s+(.+?)(?:\s+(?:on|in|στο)\s+(?:spotify|youtube music|music|μουσική))?\.?$""", RegexOption.IGNORE_CASE).find(text)
        if (playMatch != null) {
            val query = cleanMediaQuery(playMatch.groupValues[1])
            if (query.isNotEmpty()) {
                val pkg = if (lower.contains("youtube music")) "com.google.android.apps.youtube.music" else "com.spotify.music"
                return LocalCommandMatch(
                    toolName = "play_media_in_app",
                    input = mapOf("query" to query, "packageName" to pkg, "mediaType" to "any"),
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

        // Accessibility Service global navigation actions
        if (listOf("go home", "home screen", "αρχική οθόνη", "πήγαινε αρχική").any { lower.contains(it) }) {
            return LocalCommandMatch("ui_global_action", mapOf("action" to "home"), "Go to Home screen")
        }
        if (lower == "back" || listOf("go back", "press back", "tap back", "πήγαινε πίσω", "πάτα πίσω").any { lower.contains(it) }) {
            return LocalCommandMatch("ui_global_action", mapOf("action" to "back"), "Navigate back")
        }
        if (listOf("recent apps", "open recents", "show recents", "πρόσφατες εφαρμογές").any { lower.contains(it) }) {
            return LocalCommandMatch("ui_global_action", mapOf("action" to "recents"), "Open recent apps")
        }
        if (listOf("quick settings", "γρήγορες ρυθμίσεις").any { lower.contains(it) }) {
            return LocalCommandMatch("ui_global_action", mapOf("action" to "quick_settings"), "Open quick settings")
        }
        if (listOf("open notifications", "show notifications", "pull down notifications", "άνοιξε ειδοποιήσεις", "δείξε ειδοποιήσεις").any { lower.contains(it) }) {
            return LocalCommandMatch("ui_global_action", mapOf("action" to "notifications"), "Open notification shade")
        }
        if (listOf("take a screenshot", "take screenshot", "screenshot", "στιγμιότυπο οθόνης").any { lower.contains(it) }) {
            return LocalCommandMatch("ui_global_action", mapOf("action" to "screenshot"), "Take screenshot")
        }

        // Accessibility Service scroll
        if (listOf("scroll down", "swipe down", "κύλησε κάτω", "κατέβα").any { lower.contains(it) }) {
            return LocalCommandMatch("ui_scroll", mapOf("direction" to "down"), "Scroll down")
        }
        if (listOf("scroll up", "swipe up", "κύλησε πάνω", "ανέβα").any { lower.contains(it) }) {
            return LocalCommandMatch("ui_scroll", mapOf("direction" to "up"), "Scroll up")
        }

        // Accessibility Service read screen
        if (listOf("read screen", "read the screen", "what's on my screen", "what is on my screen", "διάβασε την οθόνη").any { lower.contains(it) }) {
            return LocalCommandMatch("ui_read_screen", emptyMap(), "Read visible text on screen")
        }

        // Accessibility Service tap/click button by text
        val tapMatch = Regex("""^(?:tap|click|press|select|πάτησε|πατησε|πάτα|πατα)\s+(?:on\s+|the\s+)?(.+?)(?:\s+button)?$""", RegexOption.IGNORE_CASE).find(text)
        if (tapMatch != null) {
            val target = tapMatch.groupValues[1].trim().trim('"', '\'', '“', '”')
            if (target.isNotEmpty()) {
                return LocalCommandMatch("ui_tap_text", mapOf("target" to target), "Tap \"$target\"")
            }
        }

        // Accessibility Service type text into active/search input
        val typeMatch = Regex("""^(?:type|enter|write|input|γράψε|γραψε|πληκτρολόγησε)\s+(.+?)(?:\s+(?:into|in)\s+(?:the\s+)?(.+))?$""", RegexOption.IGNORE_CASE).find(text)
        if (typeMatch != null) {
            val value = typeMatch.groupValues[1].trim().trim('"', '\'', '“', '”')
            val hint = typeMatch.groupValues[2].trim()
            if (value.isNotEmpty()) {
                val args = if (hint.isNotEmpty()) mapOf("text" to value, "hint" to hint) else mapOf("text" to value)
                return LocalCommandMatch("ui_type_text", args, "Type \"$value\"")
            }
        }

        // Google / web search intent
        val webMatch = Regex("""^(?:search google for|google|search the web for|ψάξε στο google)\s+(.+)""", RegexOption.IGNORE_CASE).find(text)
        if (webMatch != null) {
            val query = webMatch.groupValues[1].trim()
            return LocalCommandMatch("search_web", mapOf("query" to query), "Search the web for \"$query\"")
        }

        // Open known or installed apps
        val openMatch = Regex("""^(?:open|launch|start|go to|άνοιξε|ανοιξε)\s+(.+?)\.?$""", RegexOption.IGNORE_CASE).find(text)
        if (openMatch != null) {
            val appName = cleanAppName(openMatch.groupValues[1])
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

    /**
     * Parses single or multi-step compound commands (English & Greek).
     * Example: "Set a timer for 5 minutes, lower volume, and play my Workout playlist on Spotify"
     * -> executes all 3 steps in sequence.
     */
    fun parseAll(rawInput: String): List<LocalCommandMatch> {
        val cleaned = normalizeConversational(rawInput)
        if (cleaned.isEmpty()) return emptyList()

        // Preserve single intents that legitimately contain "and" / commas inside their payload
        val isAtomicOpenAndPlay = Regex(
            """^(?:open|launch|start|άνοιξε|ανοιξε)\s+(?:the\s+)?(spotify|youtube music)(?:\s+app)?\s+(?:and|και)\s+(?:play|βάλε|βαλε)\s+[^,;]+$""",
            RegexOption.IGNORE_CASE
        ).matches(cleaned)
        if (isAtomicOpenAndPlay) {
            return listOfNotNull(parse(cleaned))
        }

        val isAtomicMemoryOrMessage = Regex(
            """^(?:save|remember|remind me to|draft|send|prepare|θυμήσου|θυμησου|αποθήκευσε|υπενθύμισε)\b""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(cleaned) && !Regex(""",\s*(?:and\s+)?(?:open|play|set|start|check|turn|lower|raise|navigate|search|call|mute|tap|click|press|type|scroll)\b|;\s*|\s+(?:and\s+then|then)\s+""", RegexOption.IGNORE_CASE).containsMatchIn(cleaned)
        if (isAtomicMemoryOrMessage) {
            return listOfNotNull(parse(cleaned))
        }

        val separator = Regex(
            """\s*;\s*|\s*,\s*(?:and\s+then\s+|then\s+|and\s+|και\s+|μετά\s+)?|\s+(?:and\s+then|then|and|και\s+μετά|μετά|και)\s+""",
            RegexOption.IGNORE_CASE
        )
        val parts = cleaned.split(separator)
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (parts.size >= 2) {
            // Re-merge adjacent "open spotify" + "play X" into a single atomic play_media_in_app step
            val merged = mutableListOf<String>()
            var i = 0
            while (i < parts.size) {
                val cur = parts[i]
                val next = parts.getOrNull(i + 1)
                if (next != null &&
                    Regex("""^(?:open|launch|start|άνοιξε|ανοιξε)\s+(?:the\s+)?(spotify|youtube music)(?:\s+app)?$""", RegexOption.IGNORE_CASE).matches(cur) &&
                    Regex("""^(?:play|put on|βάλε|βαλε)\s+""", RegexOption.IGNORE_CASE).containsMatchIn(next)
                ) {
                    merged.add("$cur and $next")
                    i += 2
                } else {
                    merged.add(cur)
                    i += 1
                }
            }

            val parsedSteps = merged.mapNotNull { parse(it) }
            if (parsedSteps.size >= 2 && parsedSteps.size == merged.size) {
                return parsedSteps
            }
        }

        return listOfNotNull(parse(cleaned))
    }
}
