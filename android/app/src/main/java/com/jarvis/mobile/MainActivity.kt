package com.jarvis.mobile

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jarvis.mobile.ui.JarvisAppRoot
import com.jarvis.mobile.ui.JarvisViewModel
import com.jarvis.mobile.ui.theme.JarvisTheme

class MainActivity : FragmentActivity() {

    private var lockedByBiometric by mutableStateOf(false)

    private val recordAudioLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val app = application as JarvisApplication
        app.container.permissionManager.refresh()
        if (granted) {
            app.container.voiceEngine.startListening(
                languageTag = app.container.currentSpokenLanguageTag()
            )
        }
    }

    private val notificationsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        (application as JarvisApplication).container.permissionManager.refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as JarvisApplication
        lockedByBiometric = app.container.secureStore.isAppLockEnabled() && canUseBiometrics()
        if (lockedByBiometric) {
            promptBiometricUnlock()
        }

        setContent {
            val viewModel: JarvisViewModel = viewModel(
                factory = JarvisViewModel.Factory(app.container)
            )
            val uiState by viewModel.uiState.collectAsState()

            JarvisTheme(
                darkTheme = uiState.settings.theme == "dark",
                accentOption = uiState.settings.accentColor
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    if (lockedByBiometric) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "JARVIS Mobile is locked",
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Authenticate to unlock your local memory and agents.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(24.dp))
                            Button(onClick = { promptBiometricUnlock() }) {
                                Text("Unlock")
                            }
                        }
                    } else {
                        JarvisAppRoot(
                            viewModel = viewModel,
                            onRequestMicrophone = {
                                if (app.container.permissionManager.isGranted(Manifest.permission.RECORD_AUDIO)) {
                                    app.container.voiceEngine.startListening(
                                        languageTag = uiState.settings.spokenLanguage
                                    )
                                } else {
                                    runCatching { recordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                                }
                            },
                            onRequestNotifications = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    runCatching { notificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            (application as JarvisApplication).container.voiceEngine.release()
        }
        super.onDestroy()
    }

    private fun canUseBiometrics(): Boolean {
        val manager = BiometricManager.from(this)
        val result = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun promptBiometricUnlock() {
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    lockedByBiometric = false
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock JARVIS Mobile")
            .setSubtitle("Use biometrics or device credentials")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        runCatching { prompt.authenticate(info) }.onFailure { lockedByBiometric = false }
    }
}
