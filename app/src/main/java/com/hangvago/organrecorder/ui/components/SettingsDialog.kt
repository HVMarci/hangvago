package com.hangvago.organrecorder.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hangvago.organrecorder.R
import kotlin.math.roundToInt

/**
 * Dialog for configuring app settings, primarily the silence detection threshold.
 */
@Composable
fun SettingsDialog(
    currentThreshold: Float,
    onThresholdChanged: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    var threshold by remember { mutableFloatStateOf(currentThreshold) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.settings))
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.silence_threshold),
                    style = MaterialTheme.typography.titleMedium
                )

                Text(
                    text = "Current: ${threshold.roundToInt()} dB",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Slider(
                    value = threshold,
                    onValueChange = { threshold = it },
                    valueRange = -60f..-20f,
                    steps = 39,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Lower values detect quieter sounds as silence.\nHigher values keep more audio.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Visual guide
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ThresholdGuideItem(
                        label = "Very sensitive (-60 to -50 dB)",
                        description = "Keeps most sounds, removes only absolute silence"
                    )
                    ThresholdGuideItem(
                        label = "Moderate (-50 to -35 dB)",
                        description = "Balanced - removes quiet background noise"
                    )
                    ThresholdGuideItem(
                        label = "Aggressive (-35 to -20 dB)",
                        description = "Removes quieter playing sections too"
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onThresholdChanged(threshold)
                    onDismiss()
                }
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ThresholdGuideItem(
    label: String,
    description: String
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
