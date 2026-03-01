package com.hangvago.organrecorder.ui

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hangvago.organrecorder.ui.state.AnalysisProgress
import com.hangvago.organrecorder.ui.state.ExportProgress
import com.hangvago.organrecorder.ui.state.SegmentState

/**
 * Complete usage example demonstrating how to integrate MainViewModel with Jetpack Compose UI.
 *
 * This example shows:
 * 1. File selection and metadata display
 * 2. Audio analysis with progress tracking
 * 3. Segment list with toggle functionality
 * 4. Settings adjustment (silence threshold)
 * 5. Export with progress tracking
 * 6. Error handling with Snackbar
 * 7. Summary statistics
 *
 * Note: This is a simplified example. A production app would split this into
 * multiple smaller composables and add more UI polish.
 */
@Composable
fun ViewModelUsageExample(
    viewModel: MainViewModel = viewModel()
) {
    // Collect the UI state
    val uiState by viewModel.mainUiState.collectAsState()

    // Snackbar for error messages
    val snackbarHostState = remember { SnackbarHostState() }

    // Show error messages in Snackbar
    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { error ->
            snackbarHostState.showSnackbar(error)
            viewModel.clearError()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. File Selection
            FileSelectionSection(
                selectedFile = uiState.selectedAudioFile,
                onFileSelected = { uri -> viewModel.selectAudioFile(uri) }
            )

            // 2. Settings (Silence Threshold)
            if (uiState.hasAudioFile) {
                SettingsSection(
                    silenceThresholdDb = uiState.silenceThresholdDb,
                    onThresholdChanged = { threshold ->
                        viewModel.updateSilenceThreshold(threshold)
                    }
                )
            }

            // 3. Analysis Section
            if (uiState.hasAudioFile) {
                AnalysisSection(
                    analysisProgress = uiState.analysisProgress,
                    onStartAnalysis = { viewModel.startAnalysis() },
                    onCancelAnalysis = { viewModel.cancelAnalysis() }
                )
            }

            // 4. Segments List
            if (uiState.canReviewSegments) {
                StatisticsSection(uiState)

                SegmentsSection(
                    segments = uiState.segments,
                    onToggleSegment = { index -> viewModel.toggleSegmentStatus(index) },
                    onDeleteAllSilent = { viewModel.deleteAllSilentSegments() },
                    onKeepAll = { viewModel.keepAllSegments() }
                )
            }

            // 5. Export Section
            if (uiState.canReviewSegments) {
                ExportSection(
                    exportProgress = uiState.exportProgress,
                    canExport = uiState.canExport,
                    onExport = { viewModel.exportTrimmedAudio() },
                    onCancelExport = { viewModel.cancelExport() }
                )
            }

            // 6. Reset Button
            if (uiState.hasAudioFile) {
                Button(
                    onClick = { viewModel.resetState() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Start Over")
                }
            }
        }
    }
}

@Composable
private fun FileSelectionSection(
    selectedFile: com.hangvago.organrecorder.ui.state.AudioFileInfo?,
    onFileSelected: (Uri) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("File Selection", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            if (selectedFile == null) {
                Button(onClick = {
                    // In real app, this would launch file picker
                    // For demo, using a placeholder URI
                    onFileSelected(Uri.parse("content://test/audio.mp3"))
                }) {
                    Text("Select Audio File")
                }
            } else {
                Text("File: ${selectedFile.fileName}")
                Text("Size: ${selectedFile.formattedFileSize}")
                Text("Duration: ${selectedFile.formattedDuration}")
                Text("Format: ${selectedFile.mimeType}")
            }
        }
    }
}

@Composable
private fun SettingsSection(
    silenceThresholdDb: Double,
    onThresholdChanged: (Double) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Settings", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            Text("Silence Threshold: ${String.format("%.1f", silenceThresholdDb)} dB")
            Slider(
                value = silenceThresholdDb.toFloat(),
                onValueChange = { onThresholdChanged(it.toDouble()) },
                valueRange = -96f..0f,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "Lower values detect quieter sounds as silence",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun AnalysisSection(
    analysisProgress: AnalysisProgress,
    onStartAnalysis: () -> Unit,
    onCancelAnalysis: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Audio Analysis", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            when (analysisProgress) {
                is AnalysisProgress.NotStarted -> {
                    Button(
                        onClick = onStartAnalysis,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Analyze Audio")
                    }
                }

                is AnalysisProgress.InProgress -> {
                    LinearProgressIndicator(
                        progress = analysisProgress.progressPercent / 100f,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(analysisProgress.currentStage)
                    Button(
                        onClick = onCancelAnalysis,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cancel")
                    }
                }

                is AnalysisProgress.Completed -> {
                    Text("Analysis Complete!")
                    Text("Found ${analysisProgress.segmentCount} segments")
                    Text("Silent segments: ${analysisProgress.silentSegmentCount}")
                }

                is AnalysisProgress.Failed -> {
                    Text(
                        "Analysis Failed: ${analysisProgress.errorMessage}",
                        color = MaterialTheme.colorScheme.error
                    )
                    Button(
                        onClick = onStartAnalysis,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Retry")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatisticsSection(uiState: com.hangvago.organrecorder.ui.state.MainUiState) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Statistics", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Segments to Keep")
                    Text(
                        "${uiState.keptSegmentCount}",
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
                Column {
                    Text("Segments to Delete")
                    Text(
                        "${uiState.deletedSegmentCount}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val deletedMinutes = uiState.deletedDurationMs / 60000
            Text("Estimated time saved: $deletedMinutes minutes")
        }
    }
}

@Composable
private fun SegmentsSection(
    segments: List<SegmentState>,
    onToggleSegment: (Int) -> Unit,
    onDeleteAllSilent: () -> Unit,
    onKeepAll: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Segments", style = MaterialTheme.typography.titleMedium)

                Row {
                    Button(onClick = onDeleteAllSilent) {
                        Text("Delete Silent")
                    }
                    Button(onClick = onKeepAll) {
                        Text("Keep All")
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.height(300.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(segments) { index, segment ->
                    SegmentItem(
                        segment = segment,
                        onToggle = { onToggleSegment(index) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SegmentItem(
    segment: SegmentState,
    onToggle: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (segment.isSilent) "Silent" else "Audio",
                    style = MaterialTheme.typography.bodyMedium
                )
                val startSec = segment.startTimeMs / 1000.0
                val endSec = segment.endTimeMs / 1000.0
                Text(
                    String.format("%.1fs - %.1fs", startSec, endSec),
                    style = MaterialTheme.typography.bodySmall
                )
            }

            IconButton(onClick = onToggle) {
                Icon(
                    imageVector = if (segment.isKept) Icons.Default.CheckCircle else Icons.Default.Delete,
                    contentDescription = if (segment.isKept) "Keep" else "Delete",
                    tint = if (segment.isKept) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )
            }
        }
    }
}

@Composable
private fun ExportSection(
    exportProgress: ExportProgress,
    canExport: Boolean,
    onExport: () -> Unit,
    onCancelExport: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Export", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            when (exportProgress) {
                is ExportProgress.NotStarted -> {
                    Button(
                        onClick = onExport,
                        enabled = canExport,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Export Trimmed Audio")
                    }
                }

                is ExportProgress.InProgress -> {
                    LinearProgressIndicator(
                        progress = exportProgress.progressPercent / 100f,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(exportProgress.currentStage)
                    Button(
                        onClick = onCancelExport,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cancel Export")
                    }
                }

                is ExportProgress.Completed -> {
                    Text("Export Complete!", color = MaterialTheme.colorScheme.primary)
                    Text("Saved: ${formatBytes(exportProgress.savedBytes)}")
                    Text("Location: ${exportProgress.outputUri}")
                }

                is ExportProgress.Failed -> {
                    Text(
                        "Export Failed: ${exportProgress.errorMessage}",
                        color = MaterialTheme.colorScheme.error
                    )
                    Button(
                        onClick = onExport,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Retry Export")
                    }
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format("%.1f KB", bytes / 1024.0)
        bytes < 1024 * 1024 * 1024 -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
        else -> String.format("%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    }
}
