package com.hangvago.organrecorder.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hangvago.organrecorder.R
import com.hangvago.organrecorder.ui.components.SettingsDialog
import com.hangvago.organrecorder.ui.state.UiState

/**
 * Main screen of the Organ Recorder application.
 * Provides interface for selecting, analyzing, and trimming audio recordings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var showSettings by remember { mutableStateOf(false) }

    // File picker launcher
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { viewModel.onFileSelected(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (uiState) {
                is UiState.Initial -> {
                    InitialScreen(
                        onSelectFile = { filePickerLauncher.launch("audio/*") }
                    )
                }
                is UiState.FileSelected -> {
                    FileSelectedScreen(
                        state = uiState as UiState.FileSelected,
                        onAnalyze = { viewModel.analyzeAudio() },
                        onSelectNewFile = { filePickerLauncher.launch("audio/*") }
                    )
                }
                is UiState.Analyzing -> {
                    AnalyzingScreen(
                        progress = (uiState as UiState.Analyzing).progress
                    )
                }
                is UiState.Analyzed -> {
                    AnalyzedScreen(
                        state = uiState as UiState.Analyzed,
                        onToggleSegment = { index -> viewModel.toggleSegment(index) },
                        onPlayPause = { viewModel.togglePlayPause() },
                        onSeek = { position -> viewModel.seek(position) },
                        onExport = { viewModel.exportTrimmedAudio() },
                        onSelectNewFile = { filePickerLauncher.launch("audio/*") }
                    )
                }
                is UiState.Exporting -> {
                    ExportingScreen(
                        progress = (uiState as UiState.Exporting).progress
                    )
                }
                is UiState.ExportComplete -> {
                    ExportCompleteScreen(
                        state = uiState as UiState.ExportComplete,
                        onDone = { viewModel.reset() }
                    )
                }
                is UiState.Error -> {
                    ErrorScreen(
                        error = (uiState as UiState.Error).message,
                        onDismiss = { viewModel.reset() }
                    )
                }
            }
        }
    }

    // Settings dialog
    if (showSettings) {
        SettingsDialog(
            currentThreshold = viewModel.silenceThreshold.collectAsState().value,
            onThresholdChanged = { viewModel.updateSilenceThreshold(it) },
            onDismiss = { showSettings = false }
        )
    }
}

@Composable
fun InitialScreen(onSelectFile: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.MusicNote,
            contentDescription = null,
            modifier = Modifier.size(120.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(32.dp))
        Text(
            text = "Trim Your Organ Recordings",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Select a recording to automatically detect and remove silent sections",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = onSelectFile,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Icon(Icons.Default.FolderOpen, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.select_recording))
        }
    }
}

@Composable
fun FileSelectedScreen(
    state: UiState.FileSelected,
    onAnalyze: () -> Unit,
    onSelectNewFile: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(80.dp),
            tint = MaterialTheme.colorScheme.secondary
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "File Selected",
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = state.fileName,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (state.fileSize != null) {
            Text(
                text = "Size: ${state.fileSize}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = onAnalyze,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Icon(Icons.Default.Analytics, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.analyze))
        }
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(
            onClick = onSelectNewFile,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Choose Different File")
        }
    }
}

@Composable
fun AnalyzingScreen(progress: Float) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(64.dp),
            progress = progress
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.analyzing),
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "${(progress * 100).toInt()}%",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun AnalyzedScreen(
    state: UiState.Analyzed,
    onToggleSegment: (Int) -> Unit,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onExport: () -> Unit,
    onSelectNewFile: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // File info
        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = state.fileName,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Found ${state.segments.count { it.isSilent }} silent segments",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (state.estimatedSpaceSavings != null) {
                    Text(
                        text = "Estimated space savings: ${state.estimatedSpaceSavings}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Waveform visualization placeholder
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Waveform Visualization",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Playback controls placeholder
        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPlayPause) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(48.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Segment list
        Text(
            text = "Segments (tap to toggle keep/delete)",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        state.segments.forEachIndexed { index, segment ->
            SegmentCard(
                segment = segment,
                index = index,
                onClick = { onToggleSegment(index) }
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Export button
        Button(
            onClick = onExport,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            enabled = state.segments.any { it.isSilent }
        ) {
            Icon(Icons.Default.Download, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.trim_export))
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            onClick = onSelectNewFile,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Select New File")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SegmentCard(
    segment: com.hangvago.organrecorder.audio.AudioSegment,
    index: Int,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = if (segment.isSilent)
                MaterialTheme.colorScheme.errorContainer
            else
                MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Segment ${index + 1}",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = formatTime(segment.startTimeMs) + " - " + formatTime(segment.endTimeMs),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "Duration: ${formatDuration(segment.durationMs)}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Icon(
                imageVector = if (segment.isSilent) Icons.Default.Delete else Icons.Default.Check,
                contentDescription = if (segment.isSilent) "Delete" else "Keep",
                tint = if (segment.isSilent)
                    MaterialTheme.colorScheme.onErrorContainer
                else
                    MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
fun ExportingScreen(progress: Float) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(64.dp),
            progress = progress
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.exporting),
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "${(progress * 100).toInt()}%",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ExportCompleteScreen(
    state: UiState.ExportComplete,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(120.dp),
            tint = MaterialTheme.colorScheme.secondary
        )
        Spacer(modifier = Modifier.height(32.dp))
        Text(
            text = "Export Complete!",
            style = MaterialTheme.typography.headlineMedium
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.export_complete, state.spaceSaved),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (state.outputPath != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Saved to: ${state.outputPath}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Text("Process Another Recording")
        }
    }
}

@Composable
fun ErrorScreen(
    error: String,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Error,
            contentDescription = null,
            modifier = Modifier.size(80.dp),
            tint = MaterialTheme.colorScheme.error
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Error",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.error
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = error,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Back")
        }
    }
}

private fun formatTime(timeMs: Long): String {
    val totalSeconds = timeMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    return if (totalSeconds < 60) {
        "$totalSeconds sec"
    } else {
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        "${minutes}m ${seconds}s"
    }
}
