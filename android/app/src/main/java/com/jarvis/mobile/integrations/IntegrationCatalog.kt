package com.jarvis.mobile.integrations

import com.jarvis.mobile.core.model.AuthType
import com.jarvis.mobile.core.model.ConnectionStatus
import com.jarvis.mobile.core.model.ConnectionType
import com.jarvis.mobile.core.model.Integration
import com.jarvis.mobile.core.model.IntegrationAction
import com.jarvis.mobile.core.model.IntegrationCategory
import com.jarvis.mobile.core.model.RiskLevel
import com.jarvis.mobile.integrations.android.AndroidController

/**
 * Scalable catalog containing 110+ real integrations across all 11 categories.
 * Honest capability labeling: opening an app is never misrepresented as internal API control.
 */
object IntegrationCatalog {

    private fun launchEntry(
        id: String,
        name: String,
        desc: String,
        category: IntegrationCategory,
        website: String,
        pkg: String? = null,
        scheme: String? = null,
        connType: ConnectionType = if (pkg != null) ConnectionType.ANDROID_INTENT else ConnectionType.DEEP_LINK,
        auth: AuthType = AuthType.NONE,
        status: ConnectionStatus = ConnectionStatus.AVAILABLE,
        limitations: String = "Supports launching the app or website only. Internal account actions require official API authorization."
    ) = Integration(
        id = id,
        name = name,
        description = desc,
        category = category,
        packageName = pkg,
        website = website,
        deepLinkScheme = scheme,
        connectionType = connType,
        authenticationType = auth,
        connectionStatus = status,
        supportedActions = listOf(
            IntegrationAction(
                actionId = "$id.open",
                name = "Open $name",
                description = "Launch $name via Android Intent or official web URL.",
                riskLevel = RiskLevel.LOW,
                executionHandler = "open_app_or_url"
            )
        ),
        limitations = limitations,
        setupInstructions = when (auth) {
            AuthType.OAUTH2 -> "Configure OAuth 2.0 credentials on your backend proxy to enable account API access."
            AuthType.API_KEY -> "Add your API key on the secure backend proxy (never inside the Android APK)."
            AuthType.WEBHOOK_SECRET -> "Configure an HTTPS webhook URL and secret inside integration settings."
            else -> if (pkg != null) "Install $name from Google Play for native launch; falls back to browser URL." else "Ready to launch via browser."
        }
    )

    fun buildAll(android: AndroidController? = null): List<Integration> {
        val raw = listOf(
            // GOOGLE ECOSYSTEM (15)
            launchEntry("gmail", "Gmail", "Email reading, search, and draft preparation via OAuth.", IntegrationCategory.GOOGLE, "https://mail.google.com", "com.google.android.gm", null, ConnectionType.OAUTH_2, AuthType.OAUTH2, ConnectionStatus.REQUIRES_AUTHORIZATION, "Drafts & composer work via mailto intent; mailbox access requires Google OAuth."),
            launchEntry("google-calendar", "Google Calendar", "View schedule and draft calendar events.", IntegrationCategory.GOOGLE, "https://calendar.google.com", "com.google.android.calendar", null, ConnectionType.OAUTH_2, AuthType.OAUTH2, ConnectionStatus.REQUIRES_AUTHORIZATION, "Event creation works via CalendarContract intent; reading events requires OAuth."),
            launchEntry("google-drive", "Google Drive", "Browse and search authorized Drive files.", IntegrationCategory.GOOGLE, "https://drive.google.com", "com.google.android.apps.docs", null, ConnectionType.OAUTH_2, AuthType.OAUTH2, ConnectionStatus.REQUIRES_AUTHORIZATION),
            launchEntry("google-docs", "Google Docs", "Open and create Google documents.", IntegrationCategory.GOOGLE, "https://docs.google.com", "com.google.android.apps.docs.editors.docs", null, ConnectionType.OAUTH_2, AuthType.OAUTH2, ConnectionStatus.REQUIRES_AUTHORIZATION),
            launchEntry("google-sheets", "Google Sheets", "Open and manage spreadsheets.", IntegrationCategory.GOOGLE, "https://sheets.google.com", "com.google.android.apps.docs.editors.sheets", null, ConnectionType.OAUTH_2, AuthType.OAUTH2, ConnectionStatus.REQUIRES_AUTHORIZATION),
            launchEntry("google-slides", "Google Slides", "Open presentations.", IntegrationCategory.GOOGLE, "https://slides.google.com", "com.google.android.apps.docs.editors.slides", null, ConnectionType.OAUTH_2, AuthType.OAUTH2, ConnectionStatus.REQUIRES_AUTHORIZATION),
            launchEntry("google-tasks", "Google Tasks", "Local task tracking with optional Google Tasks sync.", IntegrationCategory.GOOGLE, "https://tasks.google.com", "com.google.android.apps.tasks", null, ConnectionType.LOCAL_SYSTEM_API, AuthType.NONE, ConnectionStatus.CONNECTED, "Local Room tasks work immediately; cloud sync requires Google OAuth."),
            launchEntry("google-maps", "Google Maps", "Open locations and launch geo navigation.", IntegrationCategory.GOOGLE, "https://maps.google.com", "com.google.android.apps.maps", "geo:", ConnectionType.DEEP_LINK),
            launchEntry("google-keep", "Google Keep", "Launch Google Keep notes.", IntegrationCategory.GOOGLE, "https://keep.google.com", "com.google.android.keep"),
            launchEntry("youtube", "YouTube", "Launch YouTube and video search.", IntegrationCategory.GOOGLE, "https://www.youtube.com", "com.google.android.youtube", "vnd.youtube:"),
            launchEntry("youtube-music", "YouTube Music", "Launch music searches on YouTube Music.", IntegrationCategory.GOOGLE, "https://music.youtube.com", "com.google.android.apps.youtube.music"),
            launchEntry("google-photos", "Google Photos", "Open Google Photos library.", IntegrationCategory.GOOGLE, "https://photos.google.com", "com.google.android.apps.photos"),
            launchEntry("google-contacts", "Google Contacts", "Open Contacts app.", IntegrationCategory.GOOGLE, "https://contacts.google.com", "com.google.android.contacts"),
            launchEntry("google-translate", "Google Translate", "Launch Google Translate.", IntegrationCategory.GOOGLE, "https://translate.google.com", "com.google.android.apps.translate"),
            launchEntry("google-classroom", "Google Classroom", "Open Google Classroom courses.", IntegrationCategory.GOOGLE, "https://classroom.google.com", "com.google.android.apps.classroom"),

            // MUSIC AND MEDIA (10)
            launchEntry("spotify", "Spotify", "Launch Spotify, search tracks, optional OAuth playback.", IntegrationCategory.MUSIC_MEDIA, "https://open.spotify.com", "com.spotify.music", "spotify:", ConnectionType.DEEP_LINK, AuthType.OAUTH2, ConnectionStatus.AVAILABLE),
            launchEntry("soundcloud", "SoundCloud", "Launch SoundCloud music streaming.", IntegrationCategory.MUSIC_MEDIA, "https://soundcloud.com", "com.soundcloud.android"),
            launchEntry("deezer", "Deezer", "Launch Deezer streaming app.", IntegrationCategory.MUSIC_MEDIA, "https://www.deezer.com", "deezer.android.app"),
            launchEntry("shazam", "Shazam", "Open Shazam song recognition.", IntegrationCategory.MUSIC_MEDIA, "https://www.shazam.com", "com.shazam.android"),
            launchEntry("vlc", "VLC", "Open VLC media player.", IntegrationCategory.MUSIC_MEDIA, "https://www.videolan.org/vlc/", "org.videolan.vlc"),
            launchEntry("twitch", "Twitch", "Launch Twitch live streams.", IntegrationCategory.MUSIC_MEDIA, "https://www.twitch.tv", "tv.twitch.android.app"),
            launchEntry("netflix", "Netflix", "Launch Netflix.", IntegrationCategory.MUSIC_MEDIA, "https://www.netflix.com", "com.netflix.mediaclient"),
            launchEntry("disney-plus", "Disney+", "Launch Disney+.", IntegrationCategory.MUSIC_MEDIA, "https://www.disneyplus.com", "com.disney.disneyplus"),
            launchEntry("plex", "Plex", "Launch Plex media server client.", IntegrationCategory.MUSIC_MEDIA, "https://app.plex.tv", "com.plexapp.android"),
            launchEntry("bandcamp", "Bandcamp", "Launch Bandcamp music store.", IntegrationCategory.MUSIC_MEDIA, "https://bandcamp.com", "com.bandcamp.android"),

            // COMMUNICATION (10)
            launchEntry("whatsapp", "WhatsApp", "Open WhatsApp and prepare approved share drafts.", IntegrationCategory.COMMUNICATION, "https://web.whatsapp.com", "com.whatsapp", "whatsapp:"),
            launchEntry("telegram", "Telegram", "Launch Telegram and share text drafts.", IntegrationCategory.COMMUNICATION, "https://web.telegram.org", "org.telegram.messenger", "tg:"),
            launchEntry("discord", "Discord", "Launch Discord servers and channels.", IntegrationCategory.COMMUNICATION, "https://discord.com/app", "com.discord", "discord:"),
            launchEntry("messenger", "Messenger", "Launch Meta Messenger.", IntegrationCategory.COMMUNICATION, "https://www.messenger.com", "com.facebook.orca"),
            launchEntry("outlook", "Outlook", "Launch Microsoft Outlook.", IntegrationCategory.COMMUNICATION, "https://outlook.live.com", "com.microsoft.office.outlook", "mailto:"),
            launchEntry("teams", "Microsoft Teams", "Launch Microsoft Teams.", IntegrationCategory.COMMUNICATION, "https://teams.microsoft.com", "com.microsoft.teams"),
            launchEntry("slack", "Slack", "Launch Slack workspaces.", IntegrationCategory.COMMUNICATION, "https://app.slack.com", "com.Slack", "slack:"),
            launchEntry("zoom", "Zoom", "Launch Zoom meetings.", IntegrationCategory.COMMUNICATION, "https://zoom.us", "us.zoom.videomeetings", "zoommtg:"),
            launchEntry("sms", "SMS", "Open default SMS composer with user approval.", IntegrationCategory.COMMUNICATION, "https://messages.google.com", null, "sms:"),
            launchEntry("signal", "Signal", "Launch Signal private messenger.", IntegrationCategory.COMMUNICATION, "https://signal.org", "org.thoughtcrime.securesms"),

            // PRODUCTIVITY (12)
            launchEntry("notion", "Notion", "Open Notion workspace.", IntegrationCategory.PRODUCTIVITY, "https://www.notion.so", "notion.id", null, ConnectionType.OAUTH_2, AuthType.OAUTH2, ConnectionStatus.REQUIRES_SETUP),
            launchEntry("todoist", "Todoist", "Open Todoist tasks.", IntegrationCategory.PRODUCTIVITY, "https://todoist.com/app", "com.todoist", "todoist:"),
            launchEntry("onenote", "Microsoft OneNote", "Launch OneNote notebooks.", IntegrationCategory.PRODUCTIVITY, "https://www.onenote.com", "com.microsoft.office.onenote"),
            launchEntry("word", "Microsoft Word", "Launch Microsoft Word.", IntegrationCategory.PRODUCTIVITY, "https://www.office.com/launch/word", "com.microsoft.office.word"),
            launchEntry("excel", "Microsoft Excel", "Launch Microsoft Excel.", IntegrationCategory.PRODUCTIVITY, "https://www.office.com/launch/excel", "com.microsoft.office.excel"),
            launchEntry("powerpoint", "PowerPoint", "Launch Microsoft PowerPoint.", IntegrationCategory.PRODUCTIVITY, "https://www.office.com/launch/powerpoint", "com.microsoft.office.powerpoint"),
            launchEntry("trello", "Trello", "Launch Trello boards.", IntegrationCategory.PRODUCTIVITY, "https://trello.com", "com.trello"),
            launchEntry("obsidian", "Obsidian", "Launch Obsidian vault via deep link.", IntegrationCategory.PRODUCTIVITY, "https://obsidian.md", "md.obsidian", "obsidian:"),
            launchEntry("ticktick", "TickTick", "Launch TickTick tasks.", IntegrationCategory.PRODUCTIVITY, "https://ticktick.com", "com.ticktick.task"),
            launchEntry("evernote", "Evernote", "Launch Evernote notes.", IntegrationCategory.PRODUCTIVITY, "https://www.evernote.com", "com.evernote"),
            launchEntry("ms-todo", "Microsoft To Do", "Launch Microsoft To Do.", IntegrationCategory.PRODUCTIVITY, "https://to-do.office.com", "com.microsoft.todos"),
            launchEntry("google-workspace", "Google Workspace", "Open Google Workspace hub.", IntegrationCategory.PRODUCTIVITY, "https://workspace.google.com"),

            // EDUCATION (10)
            launchEntry("quizlet", "Quizlet", "Launch Quizlet flashcards.", IntegrationCategory.EDUCATION, "https://quizlet.com", "com.quizlet.quizletandroid"),
            launchEntry("anki", "Anki", "Launch AnkiDroid spaced repetition.", IntegrationCategory.EDUCATION, "https://apps.ankiweb.net", "com.ichi2.anki"),
            launchEntry("duolingo", "Duolingo", "Launch Duolingo language lessons.", IntegrationCategory.EDUCATION, "https://www.duolingo.com", "com.duolingo"),
            launchEntry("moodle", "Moodle", "Launch Moodle LMS.", IntegrationCategory.EDUCATION, "https://moodle.org", "com.moodle.moodlemobile"),
            launchEntry("khan-academy", "Khan Academy", "Launch Khan Academy.", IntegrationCategory.EDUCATION, "https://www.khanacademy.org", "org.khanacademy.android"),
            launchEntry("wikipedia", "Wikipedia", "Live English & Greek Wikipedia article search.", IntegrationCategory.EDUCATION, "https://www.wikipedia.org", "org.wikipedia", null, ConnectionType.OFFICIAL_REST_API, AuthType.NONE, ConnectionStatus.CONNECTED, "Free public REST API — works directly with no key."),
            launchEntry("wolfram", "Wolfram Alpha", "Open Wolfram Alpha computational engine.", IntegrationCategory.EDUCATION, "https://www.wolframalpha.com", "com.wolfram.android.alpha"),
            launchEntry("geogebra", "GeoGebra", "Launch GeoGebra math tools.", IntegrationCategory.EDUCATION, "https://www.geogebra.org", "org.geogebra.android.calculator.suite"),
            launchEntry("photomath", "Photomath", "Launch Photomath.", IntegrationCategory.EDUCATION, "https://photomath.com", "com.microblink.photomath"),
            launchEntry("brainly", "Brainly", "Launch Brainly Q&A.", IntegrationCategory.EDUCATION, "https://brainly.com", "co.brainly"),

            // CREATIVITY (10)
            launchEntry("canva", "Canva", "Launch Canva design studio.", IntegrationCategory.CREATIVITY, "https://www.canva.com", "com.canva.editor"),
            launchEntry("figma", "Figma", "Launch Figma design files.", IntegrationCategory.CREATIVITY, "https://www.figma.com", "com.figma.mirror"),
            launchEntry("capcut", "CapCut", "Launch CapCut video editor.", IntegrationCategory.CREATIVITY, "https://www.capcut.com", "com.lemon.lvoverseas"),
            launchEntry("adobe-express", "Adobe Express", "Launch Adobe Express.", IntegrationCategory.CREATIVITY, "https://express.adobe.com", "com.adobe.spark.post"),
            launchEntry("photoshop", "Photoshop", "Launch Adobe Photoshop.", IntegrationCategory.CREATIVITY, "https://photoshop.adobe.com", "com.adobe.psmobile"),
            launchEntry("photopea", "Photopea", "Open Photopea web editor.", IntegrationCategory.CREATIVITY, "https://www.photopea.com"),
            launchEntry("pixlr", "Pixlr", "Launch Pixlr photo editor.", IntegrationCategory.CREATIVITY, "https://pixlr.com", "com.pixlr.express"),
            launchEntry("sketchbook", "Sketchbook", "Launch Sketchbook drawing app.", IntegrationCategory.CREATIVITY, "https://www.sketchbook.com", "com.adsk.sketchbook"),
            launchEntry("pinterest", "Pinterest", "Launch Pinterest.", IntegrationCategory.CREATIVITY, "https://www.pinterest.com", "com.pinterest"),
            launchEntry("inkscape", "Inkscape", "Open Inkscape vector tool documentation.", IntegrationCategory.CREATIVITY, "https://inkscape.org"),

            // DEVELOPER TOOLS (10)
            launchEntry("github", "GitHub", "Launch GitHub and search public repositories.", IntegrationCategory.DEVELOPER, "https://github.com", "com.github.android", null, ConnectionType.OFFICIAL_REST_API, AuthType.NONE, ConnectionStatus.CONNECTED, "Public repo search works without credentials."),
            launchEntry("gitlab", "GitLab", "Launch GitLab.", IntegrationCategory.DEVELOPER, "https://gitlab.com"),
            launchEntry("stackoverflow", "Stack Overflow", "Launch Stack Overflow.", IntegrationCategory.DEVELOPER, "https://stackoverflow.com"),
            launchEntry("ai-studio", "Google AI Studio", "Open Google AI Studio console.", IntegrationCategory.DEVELOPER, "https://aistudio.google.com"),
            launchEntry("firebase", "Firebase", "Open Firebase console.", IntegrationCategory.DEVELOPER, "https://console.firebase.google.com"),
            launchEntry("supabase", "Supabase", "Open Supabase dashboard.", IntegrationCategory.DEVELOPER, "https://supabase.com/dashboard"),
            launchEntry("vercel", "Vercel", "Open Vercel deployments.", IntegrationCategory.DEVELOPER, "https://vercel.com/dashboard"),
            launchEntry("netlify", "Netlify", "Open Netlify sites.", IntegrationCategory.DEVELOPER, "https://app.netlify.com"),
            launchEntry("replit", "Replit", "Open Replit IDE.", IntegrationCategory.DEVELOPER, "https://replit.com", "com.replit.app"),
            launchEntry("codepen", "CodePen", "Open CodePen.", IntegrationCategory.DEVELOPER, "https://codepen.io"),

            // CLOUD STORAGE (5 — Google Drive listed in Google Ecosystem)
            launchEntry("dropbox", "Dropbox", "Launch Dropbox files.", IntegrationCategory.CLOUD_STORAGE, "https://www.dropbox.com", "com.dropbox.android"),
            launchEntry("onedrive", "OneDrive", "Launch Microsoft OneDrive.", IntegrationCategory.CLOUD_STORAGE, "https://onedrive.live.com", "com.microsoft.skydrive"),
            launchEntry("box", "Box", "Launch Box cloud storage.", IntegrationCategory.CLOUD_STORAGE, "https://app.box.com", "com.box.android"),
            launchEntry("mega", "MEGA", "Launch MEGA encrypted cloud.", IntegrationCategory.CLOUD_STORAGE, "https://mega.nz", "mega.privacy.android.app"),
            launchEntry("pcloud", "pCloud", "Launch pCloud.", IntegrationCategory.CLOUD_STORAGE, "https://my.pcloud.com", "com.pcloud.pcloud"),

            // AUTOMATION (12)
            launchEntry("tasker", "Tasker", "Trigger user-configured Tasker tasks.", IntegrationCategory.AUTOMATION, "https://tasker.joaoapps.com", "net.dinglisch.android.taskerm", null, ConnectionType.AUTOMATION_SERVICE, AuthType.NONE, ConnectionStatus.REQUIRES_SETUP),
            launchEntry("macrodroid", "MacroDroid", "Open MacroDroid automations.", IntegrationCategory.AUTOMATION, "https://www.macrodroid.com", "com.arlosoft.macrodroid", null, ConnectionType.AUTOMATION_SERVICE),
            launchEntry("make", "Make.com", "Trigger authorized Make webhooks.", IntegrationCategory.AUTOMATION, "https://www.make.com", null, null, ConnectionType.WEBHOOK, AuthType.WEBHOOK_SECRET, ConnectionStatus.REQUIRES_SETUP),
            launchEntry("zapier", "Zapier", "Trigger authorized Zapier webhooks.", IntegrationCategory.AUTOMATION, "https://zapier.com", null, null, ConnectionType.WEBHOOK, AuthType.WEBHOOK_SECRET, ConnectionStatus.REQUIRES_SETUP),
            launchEntry("n8n", "n8n", "Trigger self-hosted n8n workflows.", IntegrationCategory.AUTOMATION, "https://n8n.io", null, null, ConnectionType.WEBHOOK, AuthType.WEBHOOK_SECRET, ConnectionStatus.REQUIRES_SETUP),
            launchEntry("ifttt", "IFTTT", "Trigger IFTTT webhooks.", IntegrationCategory.AUTOMATION, "https://ifttt.com", "com.ifttt.ifttt", null, ConnectionType.WEBHOOK, AuthType.WEBHOOK_SECRET, ConnectionStatus.REQUIRES_SETUP),
            launchEntry("node-red", "Node-RED", "Connect to self-hosted Node-RED.", IntegrationCategory.AUTOMATION, "https://nodered.org", null, null, ConnectionType.WEBHOOK, AuthType.WEBHOOK_SECRET, ConnectionStatus.REQUIRES_SETUP),
            launchEntry("home-assistant", "Home Assistant", "Connect to Home Assistant REST/webhook API.", IntegrationCategory.AUTOMATION, "https://www.home-assistant.io", "io.homeassistant.companion.android", null, ConnectionType.OFFICIAL_REST_API, AuthType.API_KEY, ConnectionStatus.REQUIRES_SETUP),
            launchEntry("smartthings", "SmartThings", "Launch Samsung SmartThings.", IntegrationCategory.AUTOMATION, "https://www.smartthings.com", "com.samsung.android.oneconnect"),
            launchEntry("google-home", "Google Home", "Launch Google Home app.", IntegrationCategory.AUTOMATION, "https://home.google.com", "com.google.android.apps.chromecast.app"),
            launchEntry("philips-hue", "Philips Hue", "Launch Philips Hue app.", IntegrationCategory.AUTOMATION, "https://www.philips-hue.com", "com.philips.lighting.hue2"),
            launchEntry("shelly", "Shelly", "Launch Shelly smart home app.", IntegrationCategory.AUTOMATION, "https://www.shelly.com", "cloud.shelly.smartcontrol"),

            // RESEARCH AND UTILITIES (12)
            launchEntry("google-search", "Google Search", "Open Google Search in browser.", IntegrationCategory.RESEARCH, "https://www.google.com"),
            launchEntry("google-news", "Google News", "Open Google News.", IntegrationCategory.RESEARCH, "https://news.google.com", "com.google.android.apps.magazines"),
            launchEntry("reddit", "Reddit", "Launch Reddit.", IntegrationCategory.RESEARCH, "https://www.reddit.com", "com.reddit.frontpage"),
            launchEntry("open-meteo", "Open-Meteo", "Live global weather forecast with zero API key.", IntegrationCategory.RESEARCH, "https://open-meteo.com", null, null, ConnectionType.OFFICIAL_REST_API, AuthType.NONE, ConnectionStatus.CONNECTED, "Free public API — active out of the box."),
            launchEntry("openstreetmap", "OpenStreetMap", "Explore OpenStreetMap.", IntegrationCategory.RESEARCH, "https://www.openstreetmap.org"),
            launchEntry("arxiv", "arXiv", "Search scientific papers directly.", IntegrationCategory.RESEARCH, "https://arxiv.org", null, null, ConnectionType.OFFICIAL_REST_API, AuthType.NONE, ConnectionStatus.CONNECTED, "Free public API — active out of the box."),
            launchEntry("nasa", "NASA APIs", "Explore NASA open APIs.", IntegrationCategory.RESEARCH, "https://api.nasa.gov", null, null, ConnectionType.OFFICIAL_REST_API, AuthType.API_KEY, ConnectionStatus.REQUIRES_SETUP),
            launchEntry("open-library", "Open Library", "Search Open Library catalog.", IntegrationCategory.RESEARCH, "https://openlibrary.org"),
            launchEntry("github-search", "GitHub Search", "Search public GitHub repos live.", IntegrationCategory.RESEARCH, "https://github.com/search", null, null, ConnectionType.OFFICIAL_REST_API, AuthType.NONE, ConnectionStatus.CONNECTED, "Free public API — active out of the box."),
            launchEntry("brave-search", "Brave Search", "Web search via Brave Search.", IntegrationCategory.RESEARCH, "https://search.brave.com", null, null, ConnectionType.OFFICIAL_REST_API, AuthType.API_KEY, ConnectionStatus.REQUIRES_SETUP),
            launchEntry("openweather", "OpenWeather", "Weather via OpenWeather API key.", IntegrationCategory.RESEARCH, "https://openweathermap.org", null, null, ConnectionType.OFFICIAL_REST_API, AuthType.API_KEY, ConnectionStatus.REQUIRES_SETUP),
            launchEntry("dictionary", "Dictionary", "Open Wiktionary lookup.", IntegrationCategory.RESEARCH, "https://en.wiktionary.org"),

            // ANDROID SYSTEM TOOLS (14)
            launchEntry("sys-camera", "Camera", "Launch native system camera app.", IntegrationCategory.ANDROID_SYSTEM, "https://developer.android.com", null, null, ConnectionType.ANDROID_INTENT, AuthType.NONE, ConnectionStatus.CONNECTED, "Uses MediaStore intent."),
            launchEntry("sys-calculator", "Calculator", "Launch system calculator.", IntegrationCategory.ANDROID_SYSTEM, "https://developer.android.com", null, null, ConnectionType.ANDROID_INTENT, AuthType.NONE, ConnectionStatus.CONNECTED),
            launchEntry("sys-alarm", "Alarms & Reminders", "Save local reminders and trigger system alarms.", IntegrationCategory.ANDROID_SYSTEM, "https://developer.android.com", null, null, ConnectionType.LOCAL_SYSTEM_API, AuthType.NONE, ConnectionStatus.CONNECTED),
            launchEntry("sys-timer", "Timer", "Live in-app countdown and AlarmClock intent.", IntegrationCategory.ANDROID_SYSTEM, "https://developer.android.com", null, null, ConnectionType.LOCAL_SYSTEM_API, AuthType.NONE, ConnectionStatus.CONNECTED),
            launchEntry("sys-settings", "System Settings", "Open Android system settings panels.", IntegrationCategory.ANDROID_SYSTEM, "https://developer.android.com", null, null, ConnectionType.ANDROID_INTENT, AuthType.NONE, ConnectionStatus.CONNECTED),
            launchEntry("sys-wifi", "Wi-Fi Settings", "Jump directly to Wi-Fi settings.", IntegrationCategory.ANDROID_SYSTEM, "https://developer.android.com", null, null, ConnectionType.ANDROID_INTENT, AuthType.NONE, ConnectionStatus.CONNECTED),
            launchEntry("sys-bluetooth", "Bluetooth Settings", "Jump directly to Bluetooth settings.", IntegrationCategory.ANDROID_SYSTEM, "https://developer.android.com", null, null, ConnectionType.ANDROID_INTENT, AuthType.NONE, ConnectionStatus.CONNECTED),
            launchEntry("sys-volume", "Volume Controls", "Adjust media volume via AudioManager.", IntegrationCategory.ANDROID_SYSTEM, "https://developer.android.com", null, null, ConnectionType.LOCAL_SYSTEM_API, AuthType.NONE, ConnectionStatus.CONNECTED),
            launchEntry("sys-battery", "Battery Information", "Read live charge % and status via BatteryManager.", IntegrationCategory.ANDROID_SYSTEM, "https://developer.android.com", null, null, ConnectionType.LOCAL_SYSTEM_API, AuthType.NONE, ConnectionStatus.CONNECTED),
            launchEntry("sys-focus-mode", "Focus Mode", "Run Pomodoro focus timer sessions.", IntegrationCategory.ANDROID_SYSTEM, "https://developer.android.com", null, null, ConnectionType.LOCAL_SYSTEM_API, AuthType.NONE, ConnectionStatus.CONNECTED),
            launchEntry("sys-share", "Share Sheet", "Share text and exported logs via Android Sharesheet.", IntegrationCategory.ANDROID_SYSTEM, "https://developer.android.com", null, null, ConnectionType.ANDROID_INTENT, AuthType.NONE, ConnectionStatus.CONNECTED),
            launchEntry("sys-calendar", "Calendar Intent", "Open pre-filled event draft in default Calendar app.", IntegrationCategory.ANDROID_SYSTEM, "https://developer.android.com", null, null, ConnectionType.ANDROID_INTENT, AuthType.NONE, ConnectionStatus.CONNECTED),
            launchEntry("sys-app-launcher", "Installed App Launcher", "Launch installed Android apps safely via PackageManager.", IntegrationCategory.ANDROID_SYSTEM, "https://developer.android.com", null, null, ConnectionType.ANDROID_INTENT, AuthType.NONE, ConnectionStatus.CONNECTED),
            launchEntry("sys-memory", "Local Memory (Room)", "Persistent encrypted-ready local memory database.", IntegrationCategory.ANDROID_SYSTEM, "https://developer.android.com", null, null, ConnectionType.LOCAL_SYSTEM_API, AuthType.NONE, ConnectionStatus.CONNECTED)
        )

        if (android == null) return raw
        return raw.map { item ->
            if (item.packageName != null && item.connectionStatus == ConnectionStatus.AVAILABLE) {
                val installed = android.isPackageInstalled(item.packageName)
                item.copy(
                    connectionStatus = if (installed) ConnectionStatus.AVAILABLE else ConnectionStatus.APP_NOT_INSTALLED
                )
            } else {
                item
            }
        }
    }
}
