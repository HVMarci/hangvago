package com.hangvago.organrecorder.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hangvago.organrecorder.audio.PlaybackState
import kotlin.math.roundToLong

/**
 * A comprehensive playback control component for audio playback.
 *
 * This composable provides a full-featured audio player interface including:
 * - Play/pause toggle button
 * - Previous/next segment navigation
 * - Seek bar with drag support
 * - Current position and total duration labels
 * - Segment name display
 *
 * @param playbackState Current state of the audio player
 * @param onPlayPauseClick Callback invoked when play/pause button is clicked
 * @param onPreviousClick Callback invoked when previous button is clicked
 * @param onNextClick Callback invoked when next button is clicked
 * @param onSeek Callback invoked when user seeks to a new position (position in milliseconds)
 * @param modifier Modifier for the root composable
 */
@Composable
fun PlaybackControls(
    playbackState: PlaybackState,
    onPlayPauseClick: () -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Segment name and counter
            if (playbackState.currentSegmentName.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = playbackState.currentSegmentName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (playbackState.totalSegments > 1) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${playbackState.currentSegmentIndex + 1}/${playbackState.totalSegments}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            // Seek bar with time labels
            SeekBar(
                currentPosition = playbackState.currentPosition,
                duration = playbackState.duration,
                onSeek = onSeek,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Playback control buttons
            PlaybackControlButtons(
                isPlaying = playbackState.isPlaying,
                hasPrevious = playbackState.currentSegmentIndex > 0 || playbackState.currentPosition > 3000,
                hasNext = playbackState.currentSegmentIndex < playbackState.totalSegments - 1,
                onPlayPauseClick = onPlayPauseClick,
                onPreviousClick = onPreviousClick,
                onNextClick = onNextClick,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

/**
 * Seek bar with time labels showing current position and total duration.
 *
 * @param currentPosition Current playback position in milliseconds
 * @param duration Total duration in milliseconds
 * @param onSeek Callback invoked when user seeks to a new position
 * @param modifier Modifier for the root composable
 */
@Composable
private fun SeekBar(
    currentPosition: Long,
    duration: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var sliderPosition by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    // Update slider position from playback state when not dragging
    if (!isDragging) {
        sliderPosition = if (duration > 0) {
            (currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
    }

    Column(modifier = modifier) {
        Slider(
            value = sliderPosition,
            onValueChange = { value ->
                isDragging = true
                sliderPosition = value
            },
            onValueChangeFinished = {
                isDragging = false
                val seekPosition = (sliderPosition * duration).roundToLong()
                onSeek(seekPosition)
            },
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier.fillMaxWidth()
        )

        // Time labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDuration(if (isDragging) (sliderPosition * duration).roundToLong() else currentPosition),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatDuration(duration),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Row of playback control buttons (previous, play/pause, next).
 *
 * @param isPlaying Whether audio is currently playing
 * @param hasPrevious Whether there is a previous segment available
 * @param hasNext Whether there is a next segment available
 * @param onPlayPauseClick Callback for play/pause button
 * @param onPreviousClick Callback for previous button
 * @param onNextClick Callback for next button
 * @param modifier Modifier for the root composable
 */
@Composable
private fun PlaybackControlButtons(
    isPlaying: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onPlayPauseClick: () -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Previous button
        IconButton(
            onClick = onPreviousClick,
            enabled = hasPrevious,
            modifier = Modifier.size(56.dp)
        ) {
            Icon(
                imageVector = Icons.Default.SkipPrevious,
                contentDescription = "Previous segment",
                tint = if (hasPrevious) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                },
                modifier = Modifier.size(32.dp)
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Play/Pause button
        FilledIconButton(
            onClick = onPlayPauseClick,
            modifier = Modifier.size(64.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                modifier = Modifier.size(36.dp)
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Next button
        IconButton(
            onClick = onNextClick,
            enabled = hasNext,
            modifier = Modifier.size(56.dp)
        ) {
            Icon(
                imageVector = Icons.Default.SkipNext,
                contentDescription = "Next segment",
                tint = if (hasNext) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                },
                modifier = Modifier.size(32.dp)
            )
        }
    }
}

/**
 * Formats a duration in milliseconds to a human-readable string (MM:SS or HH:MM:SS).
 *
 * @param durationMs Duration in milliseconds
 * @return Formatted string in MM:SS or HH:MM:SS format
 */
fun formatDuration(durationMs: Long): String {
    if (durationMs < 0) return "00:00"

    val totalSeconds = durationMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}

// Preview composables for design-time rendering

@Preview(showBackground = true)
@Composable
private fun PlaybackControlsPreview() {
    MaterialTheme {
        PlaybackControls(
            playbackState = PlaybackState(
                isPlaying = true,
                currentPosition = 45000L,
                duration = 180000L,
                currentSegmentIndex = 1,
                currentSegmentName = "Recording 2024-03-01",
                totalSegments = 3
            ),
            onPlayPauseClick = {},
            onPreviousClick = {},
            onNextClick = {},
            onSeek = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PlaybackControlsPausedPreview() {
    MaterialTheme {
        PlaybackControls(
            playbackState = PlaybackState(
                isPlaying = false,
                currentPosition = 15000L,
                duration = 120000L,
                currentSegmentIndex = 0,
                currentSegmentName = "My Recording",
                totalSegments = 1
            ),
            onPlayPauseClick = {},
            onPreviousClick = {},
            onNextClick = {},
            onSeek = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PlaybackControlsLongDurationPreview() {
    MaterialTheme {
        PlaybackControls(
            playbackState = PlaybackState(
                isPlaying = true,
                currentPosition = 3665000L, // 1:01:05
                duration = 7230000L, // 2:00:30
                currentSegmentIndex = 2,
                currentSegmentName = "Very Long Recording With a Really Long Name That Needs to Be Truncated",
                totalSegments = 5
            ),
            onPlayPauseClick = {},
            onPreviousClick = {},
            onNextClick = {},
            onSeek = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
