package com.jarvis.mobile

import com.jarvis.mobile.core.ai.LocalCommandEngine
import com.jarvis.mobile.core.security.SecureCredentialStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalCommandEngineTest {

    @Test
    fun parsesEnglishAndGreekBatteryCommands() {
        val en = LocalCommandEngine.parse("Show my battery percentage")
        val el = LocalCommandEngine.parse("Δείξε μου τη μπαταρία")
        assertEquals("get_battery_status", en?.toolName)
        assertEquals("get_battery_status", el?.toolName)
    }

    @Test
    fun parsesTimerAndCameraCommands() {
        val timer = LocalCommandEngine.parse("Set a timer for 25 minutes")
        assertNotNull(timer)
        assertEquals("set_timer", timer?.toolName)

        val camEl = LocalCommandEngine.parse("Άνοιξε την κάμερα")
        assertEquals("open_camera", camEl?.toolName)
    }

    @Test
    fun parsesInAppActionCommands() {
        assertEquals("play_media_in_app", LocalCommandEngine.parse("Play Daft Punk on Spotify")?.toolName)
        assertEquals("control_media_playback", LocalCommandEngine.parse("Pause music")?.toolName)
        assertEquals("search_youtube", LocalCommandEngine.parse("Search YouTube for robotics")?.toolName)
        assertEquals("navigate_to", LocalCommandEngine.parse("Navigate to Athens")?.toolName)
        assertEquals("set_alarm", LocalCommandEngine.parse("Set an alarm for 07:30")?.toolName)
        assertEquals("add_calendar_event", LocalCommandEngine.parse("Add calendar event Robotics Lab")?.toolName)
        assertEquals("open_dialer", LocalCommandEngine.parse("Call 6912345678")?.toolName)
        assertEquals("create_note_in_app", LocalCommandEngine.parse("Create note in Obsidian: Study plan")?.toolName)
        assertEquals("prepare_message_draft", LocalCommandEngine.parse("Send WhatsApp: Running late")?.toolName)
    }

    @Test
    fun parsesConversationalOpenAppCommands() {
        val open1 = LocalCommandEngine.parse("Hey Jarvis, can you open Spotify please?")
        assertEquals("open_app_or_url", open1?.toolName)
        assertEquals("Spotify", open1?.input?.get("appName"))

        val open2 = LocalCommandEngine.parse("Open the Spotify app")
        assertEquals("open_app_or_url", open2?.toolName)
        assertEquals("Spotify", open2?.input?.get("appName"))

        val openAndPlay = LocalCommandEngine.parse("Open Spotify and play Daft Punk")
        assertEquals("play_media_in_app", openAndPlay?.toolName)
        assertEquals("Daft Punk", openAndPlay?.input?.get("query"))

        val startYt = LocalCommandEngine.parse("Start YouTube")
        assertEquals("open_app_or_url", startYt?.toolName)
        assertEquals("YouTube", startYt?.input?.get("appName"))
    }

    @Test
    fun parsesPlaylistCommandsAndLinks() {
        val p1 = LocalCommandEngine.parse("Play my Workout playlist on Spotify")
        assertEquals("play_media_in_app", p1?.toolName)
        assertEquals("playlist", p1?.input?.get("mediaType"))
        assertEquals("Workout", p1?.input?.get("query"))

        val p2 = LocalCommandEngine.parse("Open playlist Road Trip")
        assertEquals("play_media_in_app", p2?.toolName)
        assertEquals("playlist", p2?.input?.get("mediaType"))
        assertEquals("Road Trip", p2?.input?.get("query"))

        val link = LocalCommandEngine.parse("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M")
        assertEquals("play_media_in_app", link?.toolName)
        assertEquals("playlist", link?.input?.get("mediaType"))

        val saveShortcut = LocalCommandEngine.parse("Save playlist Workout as https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M")
        assertEquals("save_memory", saveShortcut?.toolName)
        assertEquals("playlist:Workout", saveShortcut?.input?.get("key"))
        assertEquals("FAVORITES", saveShortcut?.input?.get("category"))
    }

    @Test
    fun parsesMultiStepCommands() {
        val multi = LocalCommandEngine.parseAll("Set a timer for 5 minutes, lower volume, and open Spotify and play Daft Punk")
        assertEquals(3, multi.size)
        assertEquals("set_timer", multi[0].toolName)
        assertEquals("adjust_volume", multi[1].toolName)
        assertEquals("play_media_in_app", multi[2].toolName)
        assertEquals("Daft Punk", multi[2].input["query"])

        val atomic = LocalCommandEngine.parseAll("Open Spotify and play Jazz")
        assertEquals(1, atomic.size)
        assertEquals("play_media_in_app", atomic[0].toolName)
    }

    @Test
    fun parsesAccessibilityUiCommands() {
        val seq = LocalCommandEngine.parseAll("Open Spotify, tap Search, and type Workout")
        assertEquals(3, seq.size)
        assertEquals("open_app_or_url", seq[0].toolName)
        assertEquals("ui_tap_text", seq[1].toolName)
        assertEquals("Search", seq[1].input["target"])
        assertEquals("ui_type_text", seq[2].toolName)
        assertEquals("Workout", seq[2].input["text"])

        assertEquals("ui_global_action", LocalCommandEngine.parse("Go home")?.toolName)
        assertEquals("ui_scroll", LocalCommandEngine.parse("Scroll down")?.toolName)
        assertEquals("ui_read_screen", LocalCommandEngine.parse("Read screen")?.toolName)
    }

    @Test
    fun redactsSecretsFromLogsAndMemory() {
        val sample = "My password: supersecretvalue and key sk-1234567890abcdefghijklmnop"
        assertTrue(SecureCredentialStore.containsSecret(sample))
        val clean = SecureCredentialStore.redactSecrets(sample)
        assertFalse(clean.contains("supersecretvalue"))
        assertFalse(clean.contains("sk-1234567890"))
        assertTrue(clean.contains("[REDACTED]"))
    }
}
