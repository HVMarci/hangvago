package com.hangvago.organrecorder.audio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * Composable screen for displaying audio analysis results.
 *
 * This demonstrates how to integrate the AudioAnalyzer with Jetpack Compose UI.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioAnalysisScreen(
    viewModel: AudioAnalysisViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val analysisSummary by viewModel.analysisSummary.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Audio Analysis") }
            )
        },
        modifier = modifier
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (val state = analysisState) {
                is AudioAnalysisViewModel.AnalysisState.Idle -> {
                    IdleState()
                }

                is AudioAnalysisViewModel.AnalysisState.Analyzing -> {
                    AnalyzingState(fileName = state.fileName)
                }

                is AudioAnalysisViewModel.AnalysisState.Success -> {
                    SuccessState(
                        segments = state.segments,
                        summary = state.summary
                    )
                }

                is AudioAnalysisViewModel.AnalysisState.Error -> {
                    ErrorState(
                        errorType = state.errorType,
                        message = state.message,
                        onRetry = { /* Implement retry logic */ }
                    )
                }
            }
        }
    }
}

@Composable
private fun IdleState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "No audio file analyzed yet",
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

@Composable
private fun AnalyzingState(fileName: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircularProgressIndicator()
            Text(
                text = "Analyzing $fileName...",
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

@Composable
private fun SuccessState(
    segments: List<AudioSegment>,
    summary: AudioAnalysisViewModel.AudioAnalysisSummary
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Summary Card
        item {
            SummaryCard(summary = summary)
        }

        // Segments Header
        item {
            Text(
                text = "Audio Segments (${segments.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        // Segment List
        itemsIndexed(segments) { index, segment ->
            SegmentCard(
                segment = segment,
                index = index
            )
        }
    }
}

@Composable
private fun ErrorState(
    errorType: AudioAnalysisViewModel.ErrorType,
    message: String,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.error
            )
            Text(
                text = when (errorType) {
                    AudioAnalysisViewModel.ErrorType.UNSUPPORTED_FORMAT ->
                        "Unsupported Audio Format"
                    AudioAnalysisViewModel.ErrorType.ANALYSIS_FAILED ->
                        "Analysis Failed"
                    AudioAnalysisViewModel.ErrorType.FILE_NOT_FOUND ->
                        "File Not Found"
                    AudioAnalysisViewModel.ErrorType.PERMISSION_DENIED ->
                        "Permission Denied"
                    AudioAnalysisViewModel.ErrorType.UNKNOWN ->
                        "Unknown Error"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onRetry) {
                Text("Retry")
            }
        }
    }
}

@Composable
private fun SummaryCard(
    summary: AudioAnalysisViewModel.AudioAnalysisSummary
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Analysis Summary",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Divider()

            SummaryRow(
                label = "Total Duration",
                value = summary.formattedTotalDuration
            )

            SummaryRow(
                label = "Sound Duration",
                value = summary.formattedSoundDuration,
                icon = Icons.Default.VolumeUp,
                iconTint = Color(0xFF4CAF50)
            )

            SummaryRow(
                label = "Silence Duration",
                value = summary.formattedSilentDuration,
                icon = Icons.Default.VolumeOff,
                iconTint = Color(0xFFFF9800)
            )

            SummaryRow(
                label = "Silence Percentage",
                value = summary.formattedSilencePercentage
            )

            SummaryRow(
                label = "Total Segments",
                value = "${summary.totalSegments}"
            )

            SummaryRow(
                label = "Average Amplitude",
                value = summary.formattedAverageAmplitude
            )
        }
    }
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = iconTint
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SegmentCard(
    segment: AudioSegment,
    index: Int
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (segment.isSilent) {
                MaterialTheme.colorScheme.surfaceVariant
            } else {
                MaterialTheme.colorScheme.primaryContainer
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (segment.isSilent) {
                            Icons.Default.VolumeOff
                        } else {
                            Icons.Default.VolumeUp
                        },
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = if (segment.isSilent) {
                            Color(0xFFFF9800)
                        } else {
                            Color(0xFF4CAF50)
                        }
                    )
                    Text(
                        text = "Segment #${index + 1}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Text(
                    text = if (segment.isSilent) "Silent" else "Sound",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "${formatTime(segment.startTimeMs)} - ${formatTime(segment.endTimeMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "Duration: ${formatTime(segment.durationMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = String.format("%.1f dB", segment.averageAmplitudeDb),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

/**
 * Formats time in milliseconds to MM:SS format.
 */
private fun formatTime(milliseconds: Long): String {
    val totalSeconds = milliseconds / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%02d:%02d", minutes, seconds)
}
