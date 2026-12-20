package com.jarvis.mobile.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.jarvis.mobile.core.model.PendingConfirmation
import com.jarvis.mobile.core.model.RiskLevel
import com.jarvis.mobile.ui.theme.JarvisColors

@Composable
fun ConfirmationDialog(confirmation: PendingConfirmation) {
    val req = confirmation.request
    val riskColor = when (req.riskLevel) {
        RiskLevel.HIGH -> JarvisColors.Error
        RiskLevel.MEDIUM -> JarvisColors.Warning
        RiskLevel.LOW -> JarvisColors.Success
    }

    AlertDialog(
        onDismissRequest = { confirmation.onDecision(false) },
        title = { Text("Confirm ${req.riskLevel.name.lowercase()} risk action") },
        text = {
            Column {
                Text(
                    text = req.summary,
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Tool: ${req.toolName} · Integration: ${req.integrationId}",
                    style = MaterialTheme.typography.bodySmall,
                    color = riskColor
                )
                if (req.input.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = req.input.entries.joinToString("\n") { "${it.key}: ${it.value}" },
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { confirmation.onDecision(true) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (req.riskLevel == RiskLevel.HIGH) JarvisColors.Error else MaterialTheme.colorScheme.primary
                )
            ) {
                Text("Approve")
            }
        },
        dismissButton = {
            TextButton(onClick = { confirmation.onDecision(false) }) {
                Text("Cancel")
            }
        }
    )
}
