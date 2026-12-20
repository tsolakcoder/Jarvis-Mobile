package com.jarvis.mobile.integrations.android

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.FileProvider
import com.jarvis.mobile.core.actions.ActionEngine
import java.io.File

data class BatterySnapshot(val percent: Int, val charging: Boolean)

/**
 * Native Android Intent & System API controller.
 * Respects Android sandboxing — never claims unrestricted control over third-party apps.
 */
class AndroidController(private val context: Context) {

    fun isPackageInstalled(packageName: String): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        }.getOrDefault(false)
    }

    fun launchApp(packageName: String?, fallbackUrl: String? = null): Result<String> {
        if (!packageName.isNullOrBlank()) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return Result.success("Opened app ($packageName).")
            }
        }
        if (!fallbackUrl.isNullOrBlank()) {
            return openUrl(fallbackUrl)
        }
        return Result.failure(IllegalStateException("App not installed ($packageName) and no web fallback URL provided."))
    }

    fun openUrl(url: String): Result<String> {
        if (!ActionEngine.isSafeLaunchUrl(url)) {
            return Result.failure(IllegalArgumentException("Blocked unsafe URL scheme: $url"))
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Opened $url."
        }
    }

    fun openCamera(): Result<String> = runCatching {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Opened system camera."
    }

    fun openCalculator(): Result<String> = runCatching {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_CALCULATOR)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Opened calculator."
    }

    fun openSettings(section: String = "main"): Result<String> = runCatching {
        val action = when (section.lowercase()) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "sound", "volume" -> Settings.ACTION_SOUND_SETTINGS
            "display", "brightness" -> Settings.ACTION_DISPLAY_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(intent)
        "Opened system $section settings."
    }

    fun setTimer(seconds: Int, label: String): Result<String> = runCatching {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "JARVIS Timer" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Started system timer for ${seconds}s ($label)."
    }

    fun getBatteryStatus(): BatterySnapshot {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val percent = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
        val charging = bm.isCharging
        return BatterySnapshot(percent = percent, charging = charging)
    }

    fun adjustVolume(direction: String): Result<String> = runCatching {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val flag = when (direction.lowercase()) {
            "up" -> AudioManager.ADJUST_RAISE
            "down" -> AudioManager.ADJUST_LOWER
            "mute" -> AudioManager.ADJUST_TOGGLE_MUTE
            else -> AudioManager.ADJUST_SAME
        }
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, flag, AudioManager.FLAG_SHOW_UI)
        "Adjusted media volume ($direction)."
    }

    fun shareText(text: String, subject: String = "JARVIS Mobile"): Result<String> = runCatching {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(intent, "Share via").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        "Opened share sheet."
    }

    fun shareExportedFile(filename: String, content: String, mimeType: String = "text/plain"): Result<String> =
        runCatching {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, filename)
            file.writeText(content)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Export $filename").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            "Opened export sheet for $filename."
        }

    fun openCalendarDraft(title: String, description: String = ""): Result<String> = runCatching {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title)
            putExtra(CalendarContract.Events.DESCRIPTION, description)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Opened calendar event draft: $title."
    }

    fun openEmailDraft(recipient: String, subject: String, body: String): Result<String> = runCatching {
        val uri = Uri.parse("mailto:${Uri.encode(recipient)}" +
            "?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Opened email composer draft."
    }

    fun openNavigation(destination: String): Result<String> =
        openUrl("geo:0,0?q=${Uri.encode(destination)}")
}
