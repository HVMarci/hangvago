package com.hangvago.organrecorder.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hangvago.organrecorder.audio.AudioPlaybackItem
import com.hangvago.organrecorder.audio.PlaybackState
import com.hangvago.organrecorder.ui.AudioPlayerViewModel
import com.hangvago.organrecorder.ui.components.PlaybackControls
import com.hangvago.organrecorder.ui.components.formatDuration

/**
 * Screen for previewing audio segments before deletion.
 *
 * This screen demonstrates the full integration of the audio player components,
 * showing how to:
 * - Display a list of audio segments
 * - Preview segments using the PlaybackControls
 * - Delete segments after reviewing them
 *
 * @param viewModel ViewModel managing the audio playback
 * @param segments List of audio segments to display
 * @param onDeleteSegment Callback invoked when a segment should be deleted
 * @param modifier Modifier for the root composable
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioPreviewScreen(
    viewModel: AudioPlayerViewModel,
    segments: List<AudioPlaybackItem>,
    onDeleteSegment: (AudioPlaybackItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val playbackState by viewModel.playbackState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Preview Recordings") }
            )
        },
        bottomBar = {
            // Show playback controls at the bottom
            PlaybackControls(
                playbackState = playbackState,
                onPlayPauseClick = { viewModel.togglePlayPause() },
                onPreviousClick = { viewModel.playPrevious() },
                onNextClick = { viewModel.playNext() },
                onSeek = { position -> viewModel.seekTo(position) },
                modifier = Modifier.padding(16.dp)
            )
        },
        modifier = modifier
    ) { paddingValues ->
        SegmentList(
            segments = segments,
            currentPlayingIndex = playbackState.currentSegmentIndex,
            isPlaying = playbackState.isPlaying,
            onPlaySegment = { index -> viewModel.playSegment(index) },
            onDeleteSegment = onDeleteSegment,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        )
    }
}

/**
 * List of audio segments with play and delete actions.
 *
 * @param segments List of audio segments to display
 * @param currentPlayingIndex Index of the currently playing segment
 * @param isPlaying Whether audio is currently playing
 * @param onPlaySegment Callback when a segment is selected for playback
 * @param onDeleteSegment Callback when a segment should be deleted
 * @param modifier Modifier for the root composable
 */
@Composable
private fun SegmentList(
    segments: List<AudioPlaybackItem>,
    currentPlayingIndex: Int,
    isPlaying: Boolean,
    onPlaySegment: (Int) -> Unit,
    onDeleteSegment: (AudioPlaybackItem) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(segments) { index, segment ->
            SegmentListItem(
                segment = segment,
                isCurrentlyPlaying = index == currentPlayingIndex && isPlaying,
                onPlayClick = { onPlaySegment(index) },
                onDeleteClick = { onDeleteSegment(segment) }
            )
        }

        if (segments.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "No recordings available",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Individual segment list item with play and delete buttons.
 *
 * @param segment Audio segment to display
 * @param isCurrentlyPlaying Whether this segment is currently playing
 * @param onPlayClick Callback when play button is clicked
 * @param onDeleteClick Callback when delete button is clicked
 */
@Composable
private fun SegmentListItem(
    segment: AudioPlaybackItem,
    isCurrentlyPlaying: Boolean,
    onPlayClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrentlyPlaying) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Play button
            IconButton(onClick = onPlayClick) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Play ${segment.name}",
                    tint = if (isCurrentlyPlaying) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }

            // Segment info
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    text = segment.name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (isCurrentlyPlaying) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )

                if (segment.durationMs != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatDuration(segment.durationMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isCurrentlyPlaying) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            // Delete button
            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete ${segment.name}",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

// Preview composables

@Preview(showBackground = true)
@Composable
private fun SegmentListItemPreview() {
    MaterialTheme {
        SegmentListItem(
            segment = AudioPlaybackItem(
                uri = "file:///test.mp3",
                name = "Recording 2024-03-01 10:30",
                durationMs = 125000L
            ),
            isCurrentlyPlaying = false,
            onPlayClick = {},
            onDeleteClick = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SegmentListItemPlayingPreview() {
    MaterialTheme {
        SegmentListItem(
            segment = AudioPlaybackItem(
                uri = "file:///test.mp3",
                name = "Recording 2024-03-01 10:30",
                durationMs = 125000L
            ),
            isCurrentlyPlaying = true,
            onPlayClick = {},
            onDeleteClick = {}
        )
    }
}
