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

    fun launchApp(
        packageName: String?,
        fallbackUrl: String? = null,
        deepLinkScheme: String? = null
    ): Result<String> {
        if (!packageName.isNullOrBlank()) {
            val nativeResult = runCatching {
                val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                    "Opened app ($packageName)."
                } else {
                    null
                }
            }
            val openedMsg = nativeResult.getOrNull()
            if (openedMsg != null) return Result.success(openedMsg)
        }
        if (!deepLinkScheme.isNullOrBlank()) {
            val normalizedScheme = deepLinkScheme.trim().trimEnd(':')
            val deepLink = if (normalizedScheme.equals("spotify", ignoreCase = true)) {
                "spotify://open"
            } else {
                "$normalizedScheme://"
            }
            val deepResult = openUrl(deepLink)
            if (deepResult.isSuccess) return deepResult
        }
        if (!fallbackUrl.isNullOrBlank()) {
            return openUrl(fallbackUrl)
        }
        return Result.failure(IllegalStateException("App not installed ($packageName) and no web fallback URL provided."))
    }

    fun launchAppByLabel(label: String): Result<String> = runCatching {
        val clean = label.trim()
        if (clean.isEmpty()) throw IllegalArgumentException("Empty app name.")
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = pm.queryIntentActivities(mainIntent, 0)
        val match = resolved.firstOrNull { info ->
            info.loadLabel(pm).toString().equals(clean, ignoreCase = true)
        } ?: resolved.firstOrNull { info ->
            val appLabel = info.loadLabel(pm).toString()
            appLabel.contains(clean, ignoreCase = true) || clean.contains(appLabel, ignoreCase = true)
        } ?: throw IllegalStateException("Installed app \"$clean\" not found.")

        val pkg = match.activityInfo.packageName
        val launchIntent = pm.getLaunchIntentForPackage(pkg)
            ?: Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                setClassName(pkg, match.activityInfo.name)
            }
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
        "Opened ${match.loadLabel(pm)}."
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

    fun openNavigation(destination: String): Result<String> {
        val navResult = runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=${Uri.encode(destination)}")).apply {
                setPackage("com.google.android.apps.maps")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Started navigation in Google Maps to $destination."
        }
        return navResult.recoverCatching {
            openUrl("geo:0,0?q=${Uri.encode(destination)}").getOrThrow()
        }
    }

    fun playMediaInApp(
        query: String,
        preferredPackage: String? = "com.spotify.music",
        mediaType: String = "any"
    ): Result<String> {
        val clean = query.trim()

        // Direct Spotify URI (e.g. spotify:playlist:ID) or share URL (https://open.spotify.com/playlist/ID)
        val spotifyIdMatch = Regex(
            """(?:spotify:(playlist|album|track|artist):([A-Za-z0-9]+)|https?://open\.spotify\.com/(playlist|album|track|artist)/([A-Za-z0-9]+))""",
            RegexOption.IGNORE_CASE
        ).find(clean)
        if (spotifyIdMatch != null) {
            val kind = (spotifyIdMatch.groupValues[1].ifEmpty { spotifyIdMatch.groupValues[3] }).lowercase()
            val id = spotifyIdMatch.groupValues[2].ifEmpty { spotifyIdMatch.groupValues[4] }
            val uri = "spotify:$kind:$id"
            if (isPackageInstalled("com.spotify.music")) {
                val appRes = runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply {
                        setPackage("com.spotify.music")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "Opened Spotify $kind directly."
                }
                if (appRes.isSuccess) return appRes
            }
            return openUrl("https://open.spotify.com/$kind/$id")
        }

        val isPlaylist = mediaType.equals("playlist", ignoreCase = true)
        val mediaIntentResult = runCatching {
            val intent = Intent(android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                putExtra(android.app.SearchManager.QUERY, clean)
                if (isPlaylist) {
                    putExtra(android.provider.MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/playlist")
                    putExtra(android.provider.MediaStore.EXTRA_MEDIA_PLAYLIST, clean)
                } else {
                    putExtra(android.provider.MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
                }
                if (!preferredPackage.isNullOrBlank() && isPackageInstalled(preferredPackage)) {
                    setPackage(preferredPackage)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            if (isPlaylist) {
                "Sent playlist \"$clean\" to ${preferredPackage ?: "media app"}. Tip: for exact private playlists, paste its Spotify share link."
            } else {
                "Searching and playing \"$clean\" inside ${preferredPackage ?: "media app"}."
            }
        }
        if (mediaIntentResult.isSuccess) return mediaIntentResult

        return if (preferredPackage == "com.spotify.music" && isPackageInstalled("com.spotify.music")) {
            openUrl("spotify:search:${Uri.encode(clean)}")
        } else {
            openUrl("https://open.spotify.com/search/${Uri.encode(clean)}")
        }
    }

    fun controlMediaPlayback(command: String): Result<String> = runCatching {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val keyCode = when (command.lowercase()) {
            "play" -> android.view.KeyEvent.KEYCODE_MEDIA_PLAY
            "pause" -> android.view.KeyEvent.KEYCODE_MEDIA_PAUSE
            "next" -> android.view.KeyEvent.KEYCODE_MEDIA_NEXT
            "previous", "prev" -> android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS
            else -> android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        audio.dispatchMediaKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, keyCode))
        audio.dispatchMediaKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, keyCode))
        "Sent media control command: $command."
    }

    fun searchYouTube(query: String): Result<String> {
        val clean = query.trim()
        val ytResult = runCatching {
            val intent = Intent(Intent.ACTION_SEARCH).apply {
                setPackage("com.google.android.youtube")
                putExtra(android.app.SearchManager.QUERY, clean)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Searching YouTube for \"$clean\"."
        }
        return ytResult.recoverCatching {
            openUrl("https://www.youtube.com/results?search_query=${Uri.encode(clean)}").getOrThrow()
        }
    }

    fun searchWeb(query: String): Result<String> {
        val clean = query.trim()
        val res = runCatching {
            val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                putExtra(android.app.SearchManager.QUERY, clean)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Opened web search for \"$clean\"."
        }
        return res.recoverCatching {
            openUrl("https://www.google.com/search?q=${Uri.encode(clean)}").getOrThrow()
        }
    }

    fun setAlarm(hour: Int, minute: Int, label: String = "JARVIS Alarm"): Result<String> = runCatching {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "JARVIS Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Opened Clock alarm setup for %02d:%02d (%s).".format(hour.coerceIn(0, 23), minute.coerceIn(0, 59), label)
    }

    fun openDialer(phoneNumber: String): Result<String> = runCatching {
        val sanitized = phoneNumber.replace(Regex("""[^0-9+#*]"""), "")
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$sanitized")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Opened phone dialer with $sanitized (tap Call to confirm)."
    }

    fun openMessageDraft(channel: String, recipient: String, body: String, subject: String = "Message from JARVIS"): Result<String> {
        return when (channel.lowercase()) {
            "email", "gmail" -> openEmailDraft(recipient, subject, body)
            "whatsapp" -> {
                val cleanNum = recipient.replace(Regex("""[^0-9]"""), "")
                val url = if (cleanNum.isNotEmpty()) {
                    "https://wa.me/$cleanNum?text=${Uri.encode(body)}"
                } else {
                    "https://api.whatsapp.com/send?text=${Uri.encode(body)}"
                }
                openUrl(url)
            }
            "telegram" -> openUrl("https://t.me/share/url?url=&text=${Uri.encode(body)}")
            "sms" -> runCatching {
                val uri = Uri.parse("smsto:${Uri.encode(recipient)}")
                val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                    putExtra("sms_body", body)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                "Opened SMS draft composer."
            }
            else -> shareText(body, subject)
        }
    }

    fun sendNoteToApp(appPackage: String?, title: String, content: String): Result<String> {
        if (appPackage == "md.obsidian" && isPackageInstalled("md.obsidian")) {
            val res = openUrl("obsidian://new?name=${Uri.encode(title)}&content=${Uri.encode(content)}")
            if (res.isSuccess) return res
        }
        val targeted = if (!appPackage.isNullOrBlank() && isPackageInstalled(appPackage)) {
            runCatching {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    setPackage(appPackage)
                    putExtra(Intent.EXTRA_SUBJECT, title)
                    putExtra(Intent.EXTRA_TEXT, content)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                "Sent note draft \"$title\" to $appPackage."
            }
        } else null
        return targeted ?: shareText("$title\n\n$content", title)
    }

    fun openAccessibilitySettings(): Result<String> = runCatching {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Opened Android Accessibility Settings."
    }
}
