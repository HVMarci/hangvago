package com.hangvago.organrecorder.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hangvago.organrecorder.audio.AudioPlaybackItem
import com.hangvago.organrecorder.ui.components.PlaybackControls
import com.hangvago.organrecorder.ui.screens.AudioPreviewScreen
import com.hangvago.organrecorder.ui.theme.OrganRecorderTheme
import java.io.File

/**
 * INTEGRATION EXAMPLE: Audio Player in an Activity
 *
 * This example demonstrates how to integrate the audio player components
 * into your app to preview recordings before deletion.
 *
 * Usage Scenarios:
 * 1. Simple playback controls in any screen
 * 2. Preview recordings before deletion
 * 3. Review recordings in a list
 */

/**
 * Example 1: Simple Activity with Playback Controls
 *
 * This is the simplest integration - just add playback controls to any screen.
 */
class SimpleAudioPlayerActivity : ComponentActivity() {
    private val viewModel: AudioPlayerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Example: Load recordings from app's files directory
        val recordingsDir = File(filesDir, "recordings")
        val audioFiles = recordingsDir.listFiles { file ->
            file.extension in listOf("mp3", "wav", "m4a", "aac")
        } ?: emptyArray()

        // Convert to AudioPlaybackItem objects
        val segments = audioFiles.map { file ->
            AudioPlaybackItem(
                uri = file.toURI().toString(),
                name = file.nameWithoutExtension,
                durationMs = null // Will be calculated by ExoPlayer
            )
        }

        // Load segments into the player
        viewModel.loadSegments(segments)

        setContent {
            OrganRecorderTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SimplePlayerScreen(viewModel)
                }
            }
        }
    }
}

@Composable
private fun SimplePlayerScreen(viewModel: AudioPlayerViewModel) {
    val playbackState by viewModel.playbackState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Audio Player",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 24.dp)
        )

        // Just add the playback controls
        PlaybackControls(
            playbackState = playbackState,
            onPlayPauseClick = { viewModel.togglePlayPause() },
            onPreviousClick = { viewModel.playPrevious() },
            onNextClick = { viewModel.playNext() },
            onSeek = { position -> viewModel.seekTo(position) }
        )
    }
}

/**
 * Example 2: Preview Before Delete Activity
 *
 * This shows how to let users preview recordings before deleting them,
 * which is the main use case for the Organ Recorder app.
 */
class PreviewBeforeDeleteActivity : ComponentActivity() {
    private val viewModel: AudioPlayerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Get recordings from intent or load from storage
        val recordingsToPreview = loadRecordingsToPreview()

        // Load into player
        viewModel.loadSegments(recordingsToPreview)

        setContent {
            OrganRecorderTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    PreviewAndDeleteScreen(
                        viewModel = viewModel,
                        segments = recordingsToPreview,
                        onDeleteSegment = { segment ->
                            handleDeleteSegment(segment)
                        },
                        onFinish = {
                            finish()
                        }
                    )
                }
            }
        }
    }

    private fun loadRecordingsToPreview(): List<AudioPlaybackItem> {
        // In a real app, you'd get these from intent extras or storage
        val recordingsDir = File(filesDir, "recordings")
        val audioFiles = recordingsDir.listFiles { file ->
            file.extension in listOf("mp3", "wav", "m4a", "aac")
        } ?: emptyArray()

        return audioFiles.map { file ->
            AudioPlaybackItem(
                uri = file.toURI().toString(),
                name = file.nameWithoutExtension,
                durationMs = null
            )
        }
    }

    private fun handleDeleteSegment(segment: AudioPlaybackItem) {
        // Delete the actual file
        val uri = segment.uri.removePrefix("file://")
        val file = File(uri)
        if (file.exists()) {
            file.delete()
        }

        // Reload remaining segments
        val remainingSegments = loadRecordingsToPreview()
        viewModel.loadSegments(remainingSegments)

        // If no segments left, finish
        if (remainingSegments.isEmpty()) {
            finish()
        }
    }
}

@Composable
private fun PreviewAndDeleteScreen(
    viewModel: AudioPlayerViewModel,
    segments: List<AudioPlaybackItem>,
    onDeleteSegment: (AudioPlaybackItem) -> Unit,
    onFinish: () -> Unit
) {
    var segmentToDelete by remember { mutableStateOf<AudioPlaybackItem?>(null) }
    var currentSegments by remember { mutableStateOf(segments) }

    // Update segments list when it changes
    LaunchedEffect(segments) {
        currentSegments = segments
    }

    // Show the preview screen
    AudioPreviewScreen(
        viewModel = viewModel,
        segments = currentSegments,
        onDeleteSegment = { segment ->
            // Show confirmation dialog
            segmentToDelete = segment
        }
    )

    // Delete confirmation dialog
    segmentToDelete?.let { segment ->
        AlertDialog(
            onDismissRequest = { segmentToDelete = null },
            title = { Text("Delete Recording?") },
            text = {
                Text("Are you sure you want to delete \"${segment.name}\"? This action cannot be undone.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteSegment(segment)
                        segmentToDelete = null

                        // Update local list
                        currentSegments = currentSegments.filter { it != segment }

                        // If no segments left, finish
                        if (currentSegments.isEmpty()) {
                            onFinish()
                        }
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { segmentToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

/**
 * Example 3: Integration with Existing Fragment/Screen
 *
 * This shows how to add playback controls to an existing composable.
 */
@Composable
fun ExistingScreenWithAudioPlayer(
    viewModel: AudioPlayerViewModel,
    // ... other parameters for your screen
) {
    val playbackState by viewModel.playbackState.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        // Your existing UI here
        Text("Your existing screen content")

        // Add playback controls wherever needed
        PlaybackControls(
            playbackState = playbackState,
            onPlayPauseClick = { viewModel.togglePlayPause() },
            onPreviousClick = { viewModel.playPrevious() },
            onNextClick = { viewModel.playNext() },
            onSeek = { position -> viewModel.seekTo(position) },
            modifier = Modifier.padding(16.dp)
        )
    }
}

/**
 * TIPS FOR INTEGRATION:
 *
 * 1. ViewModel Scope:
 *    - Use by viewModels() for activity-scoped player
 *    - Use by activityViewModels() for fragment-shared player
 *    - Use viewModel(owner = parent) for parent scope
 *
 * 2. Loading Segments:
 *    - From local files: File.toURI().toString()
 *    - From MediaStore: Use content:// URIs
 *    - From assets: android.resource://package_name/asset_path
 *
 * 3. Lifecycle:
 *    - No manual cleanup needed with ViewModel
 *    - Player auto-pauses on config changes
 *    - Call viewModel.pause() in onPause() if needed
 *
 * 4. Permissions:
 *    - READ_EXTERNAL_STORAGE for external files
 *    - No permission needed for app-internal files
 *
 * 5. Error Handling:
 *    - ExoPlayer handles missing files gracefully
 *    - Listen to playbackState for error indicators
 *    - Show user-friendly error messages
 *
 * 6. Performance:
 *    - Player is lightweight (Media3)
 *    - Progress updates only while playing
 *    - Minimal battery impact
 *
 * 7. Testing:
 *    - Use test audio files in androidTest
 *    - Preview composables for UI testing
 *    - Mock viewModel for unit tests
 */
