package com.jarvis.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jarvis.mobile.core.model.CoreState
import com.jarvis.mobile.ui.components.ArcReactorCore

private val ONBOARDING_STEPS = listOf(
    "Welcome to JARVIS Mobile" to "A hybrid local and cloud personal assistant built natively with Kotlin and Jetpack Compose.",
    "Choose language" to "English and Greek commands are built in. Switch anytime in Settings.",
    "Configure voice" to "Push-to-talk speech recognition and native TextToSpeech. Never records continuously.",
    "Configure AI provider" to "Connect your secure Gemini backend proxy URL in Settings so API keys stay off the device.",
    "Explore integrations" to "110+ integrations catalogued with honest Android Intent, deep link, and REST API support.",
    "Review permissions" to "Permissions are requested only when needed — never all at startup.",
    "Launch JARVIS" to "Local commands, timers, Room memory, and public research APIs work right away."
)

@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    val (title, body) = ONBOARDING_STEPS[step]

    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onFinish) { Text("Skip") }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ArcReactorCore(state = CoreState.IDLE, size = 160.dp)
            Spacer(Modifier.height(24.dp))
            Text("Step ${step + 1} of ${ONBOARDING_STEPS.size}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(10.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (step > 0) {
                OutlinedButton(onClick = { step-- }) { Text("Back") }
            } else {
                Spacer(Modifier.height(1.dp))
            }
            Button(onClick = {
                if (step < ONBOARDING_STEPS.lastIndex) step++ else onFinish()
            }) {
                Text(if (step < ONBOARDING_STEPS.lastIndex) "Next" else "Launch")
            }
        }
    }
}
