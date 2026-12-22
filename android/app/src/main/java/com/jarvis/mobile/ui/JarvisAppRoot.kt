package com.jarvis.mobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.jarvis.mobile.core.model.NavSection
import com.jarvis.mobile.ui.components.ConfirmationDialog
import com.jarvis.mobile.ui.screens.ActivityScreen
import com.jarvis.mobile.ui.screens.AgentsScreen
import com.jarvis.mobile.ui.screens.IntegrationsScreen
import com.jarvis.mobile.ui.screens.JarvisHomeScreen
import com.jarvis.mobile.ui.screens.OnboardingScreen
import com.jarvis.mobile.ui.screens.SettingsScreen

private data class NavItemSpec(val section: NavSection, val label: String, val icon: ImageVector)

private val NAV_ITEMS = listOf(
    NavItemSpec(NavSection.JARVIS, "JARVIS", Icons.Default.AutoAwesome),
    NavItemSpec(NavSection.AGENTS, "Agents", Icons.Default.SmartToy),
    NavItemSpec(NavSection.INTEGRATIONS, "Integrations", Icons.Default.Extension),
    NavItemSpec(NavSection.ACTIVITY, "Activity", Icons.Default.History),
    NavItemSpec(NavSection.SETTINGS, "Settings", Icons.Default.Settings)
)

@Composable
fun JarvisAppRoot(
    viewModel: JarvisViewModel,
    onRequestMicrophone: () -> Unit,
    onRequestNotifications: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    if (!uiState.settings.onboardingCompleted) {
        OnboardingScreen(onFinish = viewModel::completeOnboarding)
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val content: @Composable (Modifier) -> Unit = { mod ->
            Box(modifier = mod) {
                when (uiState.activeSection) {
                    NavSection.JARVIS -> JarvisHomeScreen(
                        uiState = uiState,
                        onSendCommand = viewModel::sendCommand,
                        onMicClick = onRequestMicrophone,
                        onStopClick = viewModel::stopActiveGeneration,
                        onOpenSettings = { viewModel.selectSection(NavSection.SETTINGS) }
                    )
                    NavSection.AGENTS -> AgentsScreen(
                        uiState = uiState,
                        onRunNow = viewModel::runAgentNow,
                        onTogglePause = viewModel::toggleAgentPause,
                        onStopAll = viewModel::stopAllAgents
                    )
                    NavSection.INTEGRATIONS -> IntegrationsScreen(
                        uiState = uiState,
                        onToggleEnabled = viewModel::toggleIntegrationEnabled,
                        onLaunch = viewModel::launchIntegration
                    )
                    NavSection.ACTIVITY -> ActivityScreen(
                        uiState = uiState,
                        onExport = viewModel::exportActivityLogs,
                        onClear = viewModel::clearActivityLogs
                    )
                    NavSection.SETTINGS -> SettingsScreen(
                        uiState = uiState,
                        onUpdateSettings = viewModel::updateSettings,
                        onTestVoice = viewModel::testVoice,
                        onDeleteMemory = viewModel::deleteMemory,
                        onClearMemories = viewModel::clearAllMemories,
                        onClearChat = viewModel::clearChatHistory,
                        onRequestMicrophone = onRequestMicrophone,
                        onRequestNotifications = onRequestNotifications,
                        onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                        onToggleDeviceControlPaused = viewModel::toggleDeviceControlPaused
                    )
                }
            }
        }

        if (useRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail {
                    NAV_ITEMS.forEach { item ->
                        NavigationRailItem(
                            selected = uiState.activeSection == item.section,
                            onClick = { viewModel.selectSection(item.section) },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) }
                        )
                    }
                }
                content(Modifier.weight(1f).fillMaxSize())
            }
        } else {
            Scaffold(
                bottomBar = {
                    NavigationBar {
                        NAV_ITEMS.forEach { item ->
                            NavigationBarItem(
                                selected = uiState.activeSection == item.section,
                                onClick = { viewModel.selectSection(item.section) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }
            ) { innerPadding ->
                content(Modifier.fillMaxSize().padding(innerPadding))
            }
        }
    }

    uiState.pendingConfirmation?.let { ConfirmationDialog(it) }
}
