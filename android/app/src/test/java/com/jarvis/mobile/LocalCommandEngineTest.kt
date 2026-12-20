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
    fun redactsSecretsFromLogsAndMemory() {
        val sample = "My password: supersecretvalue and key sk-1234567890abcdefghijklmnop"
        assertTrue(SecureCredentialStore.containsSecret(sample))
        val clean = SecureCredentialStore.redactSecrets(sample)
        assertFalse(clean.contains("supersecretvalue"))
        assertFalse(clean.contains("sk-1234567890"))
        assertTrue(clean.contains("[REDACTED]"))
    }
}
