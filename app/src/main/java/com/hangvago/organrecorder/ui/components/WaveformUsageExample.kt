package com.hangvago.organrecorder.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hangvago.organrecorder.ui.state.WaveformViewModel
import java.io.File

/**
 * Complete usage example demonstrating how to integrate the WaveformView
 * component into your application.
 *
 * This example shows:
 * 1. Loading waveform data from an audio file
 * 2. Displaying the waveform with interactive segments
 * 3. Toggling segment status (keep/delete)
 * 4. Showing playback position
 * 5. Displaying loading progress and errors
 * 6. Using utility functions to manage segments
 *
 * To use this in your activity or screen:
 * ```
 * @Composable
 * fun MyScreen() {
 *     val audioFile = File("/path/to/audio.mp3")
 *     WaveformEditorScreen(audioFile = audioFile)
 * }
 * ```
 */
@Composable
fun WaveformEditorScreen(
    audioFile: File,
    viewModel: WaveformViewModel = viewModel()
) {
    val waveformState by viewModel.waveformState.collectAsState()
    val loadingProgress by viewModel.loadingProgress.collectAsState()

    // Load waveform when the screen is first displayed
    // In a real app, you might want to use LaunchedEffect with a key
    // to reload when the audioFile changes

    Scaffold { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Title
            Text(
                text = "Waveform Editor",
                style = MaterialTheme.typography.headlineMedium
            )

            // File info
            Text(
                text = "File: ${audioFile.name}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Duration info
            if (waveformState.durationMs > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Total: ${formatDuration(waveformState.durationMs)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Kept: ${formatDuration(viewModel.getKeptDuration())}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Deleted: ${formatDuration(viewModel.getDeletedDuration())}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Loading progress
            if (waveformState.isLoading) {
                LinearProgressIndicator(
                    progress = loadingProgress,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Waveform view
            WaveformView(
                state = waveformState,
                onSegmentTap = { sampleIndex ->
                    viewModel.toggleSegmentAt(sampleIndex)
                },
                modifier = Modifier.fillMaxWidth()
            )

            // Instructions
            Text(
                text = "Tap segments to toggle between keep (green) and delete (red)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Control buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.loadWaveform(audioFile, targetSamples = 1000) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Load")
                }

                OutlinedButton(
                    onClick = { viewModel.keepAll() },
                    modifier = Modifier.weight(1f),
                    enabled = waveformState.samples.isNotEmpty()
                ) {
                    Text("Keep All")
                }

                OutlinedButton(
                    onClick = { viewModel.deleteAll() },
                    modifier = Modifier.weight(1f),
                    enabled = waveformState.samples.isNotEmpty()
                ) {
                    Text("Delete All")
                }
            }

            // Segment management buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.createEqualSegments(4) },
                    modifier = Modifier.weight(1f),
                    enabled = waveformState.samples.isNotEmpty()
                ) {
                    Text("4 Segments")
                }

                OutlinedButton(
                    onClick = { viewModel.createEqualSegments(8) },
                    modifier = Modifier.weight(1f),
                    enabled = waveformState.samples.isNotEmpty()
                ) {
                    Text("8 Segments")
                }

                OutlinedButton(
                    onClick = { viewModel.createEqualSegments(16) },
                    modifier = Modifier.weight(1f),
                    enabled = waveformState.samples.isNotEmpty()
                ) {
                    Text("16 Segments")
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Process button
            Button(
                onClick = {
                    // Get the time ranges of segments to keep
                    val keptIndices = viewModel.getKeptSegmentIndices()
                    val timeRanges = viewModel.sampleIndicesToTimeRanges(keptIndices)

                    // Use these time ranges to extract audio segments
                    // and create the final edited recording
                    processAudioSegments(audioFile, timeRanges)
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = waveformState.samples.isNotEmpty() &&
                        viewModel.getKeptDuration() > 0
            ) {
                Text("Process Recording")
            }
        }
    }
}

/**
 * Placeholder function for processing audio segments.
 *
 * In a real application, this would:
 * 1. Use the time ranges to extract corresponding audio data
 * 2. Concatenate the segments marked as KEEP
 * 3. Save the result to a new audio file
 * 4. Update the UI to show success/failure
 *
 * @param sourceFile Original audio file
 * @param timeRanges List of (startTimeMs, endTimeMs) pairs to keep
 */
private fun processAudioSegments(
    sourceFile: File,
    timeRanges: List<Pair<Long, Long>>
) {
    // Implementation would go here
    // This might involve using MediaCodec, MediaMuxer, or FFmpeg
    // to extract and concatenate the audio segments
}

/**
 * Alternative example showing integration with MediaPlayer for playback.
 *
 * This demonstrates how to update the playback position indicator
 * as audio plays.
 */
@Composable
fun WaveformWithPlaybackExample(
    audioFile: File,
    viewModel: WaveformViewModel = viewModel(),
    currentPlaybackTimeMs: Long = 0L // This would come from your MediaPlayer
) {
    val waveformState by viewModel.waveformState.collectAsState()

    // Update playback position based on MediaPlayer time
    // In a real app, you would use LaunchedEffect to poll the MediaPlayer
    // or listen to playback position updates
    viewModel.updatePlaybackTime(currentPlaybackTimeMs)

    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        WaveformView(
            state = waveformState,
            onSegmentTap = { sampleIndex ->
                viewModel.toggleSegmentAt(sampleIndex)
            },
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatDuration(currentPlaybackTimeMs),
                style = MaterialTheme.typography.bodySmall
            )

            Text(
                text = formatDuration(waveformState.durationMs),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

/**
 * Example showing custom segment creation based on audio analysis.
 *
 * This could be used with silence detection or other audio processing
 * to automatically create segments.
 */
@Composable
fun WaveformWithAutoSegmentsExample(
    audioFile: File,
    viewModel: WaveformViewModel = viewModel()
) {
    val waveformState by viewModel.waveformState.collectAsState()

    Column(modifier = Modifier.padding(16.dp)) {
        WaveformView(
            state = waveformState,
            onSegmentTap = { sampleIndex ->
                viewModel.toggleSegmentAt(sampleIndex)
            },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                // Example: Detect silence and create segments
                // This is a simplified example - real silence detection
                // would be more sophisticated
                val silenceThreshold = 0.1f
                val segments = detectSegments(
                    waveformState.samples,
                    silenceThreshold
                )
                viewModel.setCustomSegments(segments)
            },
            enabled = waveformState.samples.isNotEmpty()
        ) {
            Text("Auto-detect Segments")
        }
    }
}

/**
 * Simple segment detection based on amplitude threshold.
 *
 * This is a basic example - real implementations would use more
 * sophisticated algorithms for silence detection.
 */
private fun detectSegments(
    samples: List<Float>,
    threshold: Float
): List<com.hangvago.organrecorder.ui.state.WaveformSegment> {
    val segments = mutableListOf<com.hangvago.organrecorder.ui.state.WaveformSegment>()
    var segmentStart: Int? = null

    samples.forEachIndexed { index, amplitude ->
        if (amplitude > threshold) {
            if (segmentStart == null) {
                segmentStart = index
            }
        } else {
            segmentStart?.let { start ->
                segments.add(
                    com.hangvago.organrecorder.ui.state.WaveformSegment(
                        startIndex = start,
                        endIndex = index,
                        status = com.hangvago.organrecorder.ui.state.SegmentStatus.KEEP
                    )
                )
                segmentStart = null
            }
        }
    }

    // Handle the last segment if it extends to the end
    segmentStart?.let { start ->
        segments.add(
            com.hangvago.organrecorder.ui.state.WaveformSegment(
                startIndex = start,
                endIndex = samples.size,
                status = com.hangvago.organrecorder.ui.state.SegmentStatus.KEEP
            )
        )
    }

    return segments
}
