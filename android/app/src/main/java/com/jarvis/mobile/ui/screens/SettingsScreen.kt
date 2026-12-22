package com.jarvis.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jarvis.mobile.core.ai.ToolRegistry
import com.jarvis.mobile.core.model.JarvisSettings
import com.jarvis.mobile.ui.JarvisUiState

@Composable
fun SettingsScreen(
    uiState: JarvisUiState,
    onUpdateSettings: ((JarvisSettings) -> JarvisSettings) -> Unit,
    onTestVoice: () -> Unit,
    onDeleteMemory: (String) -> Unit,
    onClearMemories: () -> Unit,
    onClearChat: () -> Unit,
    onRequestMicrophone: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onToggleDeviceControlPaused: (Boolean) -> Unit
) {
    val s = uiState.settings

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Text("Settings", style = MaterialTheme.typography.headlineSmall) }

        item {
            SettingsCard("AI & Backend Proxy") {
                OutlinedTextField(
                    value = s.backendProxyUrl,
                    onValueChange = { url -> onUpdateSettings { it.copy(backendProxyUrl = url) } },
                    label = { Text("Secure Gemini Proxy URL") },
                    placeholder = { Text("https://your-backend.example.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                ToggleRow("Local offline command mode", s.localCommandMode) { v ->
                    onUpdateSettings { it.copy(localCommandMode = v) }
                }
            }
        }

        item {
            SettingsCard("Voice") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onUpdateSettings { it.copy(spokenLanguage = "en-US", language = "en") } }) {
                        Text(if (s.spokenLanguage == "en-US") "English (US) ✓" else "English (US)")
                    }
                    OutlinedButton(onClick = { onUpdateSettings { it.copy(spokenLanguage = "el-GR", language = "el") } }) {
                        Text(if (s.spokenLanguage == "el-GR") "Ελληνικά ✓" else "Ελληνικά")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Speed: ${"%.2f".format(s.voiceRate)}x", style = MaterialTheme.typography.bodySmall)
                Slider(value = s.voiceRate, onValueChange = { v -> onUpdateSettings { it.copy(voiceRate = v) } }, valueRange = 0.6f..1.6f)
                Text("Pitch: ${"%.2f".format(s.voicePitch)}", style = MaterialTheme.typography.bodySmall)
                Slider(value = s.voicePitch, onValueChange = { v -> onUpdateSettings { it.copy(voicePitch = v) } }, valueRange = 0.7f..1.4f)
                ToggleRow("Auto-speak responses", s.autoSpeakResponses) { v -> onUpdateSettings { it.copy(autoSpeakResponses = v) } }
                Button(onClick = onTestVoice) { Text("Test voice") }
            }
        }

        item {
            SettingsCard("Appearance & Accessibility") {
                ToggleRow("Dark theme", s.theme == "dark") { v ->
                    onUpdateSettings { it.copy(theme = if (v) "dark" else "light") }
                }
                ToggleRow("Reduced motion", s.reducedMotion) { v ->
                    onUpdateSettings { it.copy(reducedMotion = v) }
                }
            }
        }

        item {
            SettingsCard("Security & Permissions") {
                ToggleRow("Biometric app lock", s.appLockEnabled) { v ->
                    onUpdateSettings { it.copy(appLockEnabled = v) }
                }
                ToggleRow("Confirm HIGH-risk actions", s.requireApprovalHighRisk) { v ->
                    onUpdateSettings { it.copy(requireApprovalHighRisk = v) }
                }
                ToggleRow("Confirm MEDIUM-risk actions", s.requireApprovalMediumRisk) { v ->
                    onUpdateSettings { it.copy(requireApprovalMediumRisk = v) }
                }
                Spacer(Modifier.height(8.dp))
                uiState.permissions.forEach { perm ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${perm.label} · ${if (perm.granted) "Granted" else "Not granted"}", style = MaterialTheme.typography.bodyMedium)
                            Text(perm.rationale, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (!perm.granted) {
                            TextButton(onClick = {
                                if (perm.permission.contains("RECORD_AUDIO")) onRequestMicrophone()
                                else onRequestNotifications()
                            }) { Text("Allow") }
                        }
                    }
                }
            }
        }

        item {
            SettingsCard("Device Control (Accessibility)") {
                val statusLabel = when {
                    !uiState.accessibilityEnabled -> "Off (default)"
                    uiState.deviceControlPaused -> "Enabled · Paused"
                    else -> "Enabled · Ready"
                }
                Text("Status: $statusLabel", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Optional Android Accessibility helper for multi-step UI tasks (tap, type, scroll, Back/Home). Password fields, banking apps, and payment buttons stay blocked.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Button(onClick = onOpenAccessibilitySettings) {
                    Text(if (uiState.accessibilityEnabled) "Manage in Accessibility Settings" else "Open Accessibility Settings")
                }
                Spacer(Modifier.height(8.dp))
                ToggleRow("Pause device control (Emergency Stop)", uiState.deviceControlPaused) { paused ->
                    onToggleDeviceControlPaused(paused)
                }
            }
        }

        item {
            SettingsCard("Memory Manager (${uiState.memories.size})") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onClearMemories) { Text("Clear memories") }
                    OutlinedButton(onClick = onClearChat) { Text("Clear chat") }
                }
                Spacer(Modifier.height(6.dp))
                uiState.memories.forEach { mem ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mem.key, style = MaterialTheme.typography.bodyMedium)
                            Text(mem.value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { onDeleteMemory(mem.id) }) { Text("Delete") }
                    }
                }
            }
        }

        item {
            SettingsCard("Developer · Registered Tools (${ToolRegistry.coreTools.size})") {
                ToolRegistry.coreTools.forEach { tool ->
                    Text(
                        "${tool.name} · ${tool.riskLevel.name} · ${tool.runtime}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
