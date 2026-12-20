package com.jarvis.mobile.core.permissions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PermissionStatusItem(
    val permission: String,
    val label: String,
    val rationale: String,
    val granted: Boolean
)

class PermissionManager(private val context: Context) {

    private val _items = MutableStateFlow(buildList())
    val items: StateFlow<List<PermissionStatusItem>> = _items.asStateFlow()

    fun refresh() {
        _items.value = buildList()
    }

    fun isGranted(permission: String): Boolean {
        if (permission == Manifest.permission.POST_NOTIFICATIONS &&
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
        ) {
            return true
        }
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    fun checkAll(permissions: List<String>): Pair<Boolean, List<String>> {
        val missing = permissions.filterNot { isGranted(it) }
        return missing.isEmpty() to missing
    }

    private fun buildList(): List<PermissionStatusItem> = listOf(
        PermissionStatusItem(
            permission = Manifest.permission.RECORD_AUDIO,
            label = "Microphone",
            rationale = "Used only during push-to-talk voice commands. Never records continuously.",
            granted = isGranted(Manifest.permission.RECORD_AUDIO)
        ),
        PermissionStatusItem(
            permission = Manifest.permission.POST_NOTIFICATIONS,
            label = "Notifications",
            rationale = "Used for local reminders, timers, and scheduled agent summaries.",
            granted = isGranted(Manifest.permission.POST_NOTIFICATIONS)
        ),
        PermissionStatusItem(
            permission = Manifest.permission.CAMERA,
            label = "Camera",
            rationale = "Optional. Standard camera intent launches the system camera app without holding camera permission.",
            granted = isGranted(Manifest.permission.CAMERA)
        )
    )
}
