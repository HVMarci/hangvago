package com.hangvago.organrecorder.audio

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Manages audio playback using Media3 ExoPlayer.
 *
 * This class provides a comprehensive audio playback solution with the following features:
 * - Play/pause functionality
 * - Seek to specific positions
 * - Play individual segments from a list
 * - Track current playback position and duration
 * - Support for all common Android audio formats via ExoPlayer
 *
 * The playback state is exposed via StateFlow for reactive UI updates.
 * Proper lifecycle management ensures the player is released when no longer needed.
 *
 * @param context Android context for initializing the ExoPlayer
 */
class AudioPlayerManager(private val context: Context) {

    private var player: ExoPlayer? = null
    private val coroutineScope = CoroutineScope(Dispatchers.Main)
    private var progressUpdateJob: Job? = null

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    /**
     * List of audio segments currently loaded in the player.
     * Each segment represents a separate audio file or recording.
     */
    private val segments = mutableListOf<AudioPlaybackItem>()

    /**
     * Initializes the ExoPlayer instance.
     * This should be called before any playback operations.
     */
    fun initialize() {
        if (player == null) {
            player = ExoPlayer.Builder(context).build().apply {
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        when (playbackState) {
                            Player.STATE_ENDED -> {
                                // Auto-advance to next segment if available
                                val currentIndex = _playbackState.value.currentSegmentIndex
                                if (currentIndex < segments.size - 1) {
                                    playSegment(currentIndex + 1)
                                } else {
                                    pause()
                                    updatePlaybackState(
                                        isPlaying = false,
                                        currentPosition = 0L
                                    )
                                }
                            }
                            Player.STATE_READY -> {
                                updatePlaybackState(
                                    duration = player?.duration ?: 0L
                                )
                            }
                        }
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        updatePlaybackState(isPlaying = isPlaying)
                        if (isPlaying) {
                            startProgressUpdates()
                        } else {
                            stopProgressUpdates()
                        }
                    }
                })
            }
        }
    }

    /**
     * Loads a list of audio segments into the player.
     *
     * @param audioSegments List of audio segments to load
     */
    fun loadSegments(audioSegments: List<AudioPlaybackItem>) {
        segments.clear()
        segments.addAll(audioSegments)

        if (segments.isNotEmpty()) {
            updatePlaybackState(
                currentSegmentIndex = 0,
                totalSegments = segments.size
            )
        }
    }

    /**
     * Plays the specified segment by index.
     *
     * @param index Zero-based index of the segment to play
     */
    fun playSegment(index: Int) {
        if (index < 0 || index >= segments.size) {
            return
        }

        val segment = segments[index]
        player?.apply {
            setMediaItem(MediaItem.fromUri(segment.uri))
            prepare()
            play()
        }

        updatePlaybackState(
            currentSegmentIndex = index,
            currentSegmentName = segment.name,
            duration = 0L,
            currentPosition = 0L
        )
    }

    /**
     * Plays the next segment in the list.
     * If currently on the last segment, this does nothing.
     */
    fun playNextSegment() {
        val currentIndex = _playbackState.value.currentSegmentIndex
        if (currentIndex < segments.size - 1) {
            playSegment(currentIndex + 1)
        }
    }

    /**
     * Plays the previous segment in the list.
     * If currently on the first segment, restarts the current segment.
     */
    fun playPreviousSegment() {
        val currentIndex = _playbackState.value.currentSegmentIndex
        val currentPosition = _playbackState.value.currentPosition

        // If we're more than 3 seconds into the track, restart it
        // Otherwise, go to the previous segment
        if (currentPosition > 3000 || currentIndex == 0) {
            seekTo(0L)
        } else {
            playSegment(currentIndex - 1)
        }
    }

    /**
     * Toggles between play and pause states.
     */
    fun togglePlayPause() {
        if (_playbackState.value.isPlaying) {
            pause()
        } else {
            play()
        }
    }

    /**
     * Starts or resumes playback.
     */
    fun play() {
        player?.let {
            if (!it.isPlaying) {
                // If no media is loaded, start with the first segment
                if (it.currentMediaItem == null && segments.isNotEmpty()) {
                    playSegment(0)
                } else {
                    it.play()
                }
            }
        }
    }

    /**
     * Pauses playback.
     */
    fun pause() {
        player?.pause()
    }

    /**
     * Seeks to a specific position in the current segment.
     *
     * @param positionMs Position in milliseconds
     */
    fun seekTo(positionMs: Long) {
        player?.seekTo(positionMs)
        updatePlaybackState(currentPosition = positionMs)
    }

    /**
     * Gets the current playback position in milliseconds.
     */
    fun getCurrentPosition(): Long {
        return player?.currentPosition ?: 0L
    }

    /**
     * Gets the duration of the current segment in milliseconds.
     */
    fun getDuration(): Long {
        return player?.duration ?: 0L
    }

    /**
     * Checks if the player is currently playing.
     */
    fun isPlaying(): Boolean {
        return player?.isPlaying ?: false
    }

    /**
     * Releases all player resources.
     * This should be called when the player is no longer needed,
     * typically in the onDestroy lifecycle method.
     */
    fun release() {
        stopProgressUpdates()
        player?.release()
        player = null
        segments.clear()
        _playbackState.value = PlaybackState()
    }

    /**
     * Starts periodic updates of the playback position.
     * Updates are sent every 100ms while playing.
     */
    private fun startProgressUpdates() {
        progressUpdateJob?.cancel()
        progressUpdateJob = coroutineScope.launch {
            while (isActive) {
                player?.let {
                    updatePlaybackState(
                        currentPosition = it.currentPosition,
                        duration = it.duration
                    )
                }
                delay(100)
            }
        }
    }

    /**
     * Stops periodic playback position updates.
     */
    private fun stopProgressUpdates() {
        progressUpdateJob?.cancel()
        progressUpdateJob = null
    }

    /**
     * Updates the playback state with the provided values.
     * Only updates fields that are explicitly provided.
     */
    private fun updatePlaybackState(
        isPlaying: Boolean? = null,
        currentPosition: Long? = null,
        duration: Long? = null,
        currentSegmentIndex: Int? = null,
        currentSegmentName: String? = null,
        totalSegments: Int? = null
    ) {
        _playbackState.value = _playbackState.value.copy(
            isPlaying = isPlaying ?: _playbackState.value.isPlaying,
            currentPosition = currentPosition ?: _playbackState.value.currentPosition,
            duration = duration ?: _playbackState.value.duration,
            currentSegmentIndex = currentSegmentIndex ?: _playbackState.value.currentSegmentIndex,
            currentSegmentName = currentSegmentName ?: _playbackState.value.currentSegmentName,
            totalSegments = totalSegments ?: _playbackState.value.totalSegments
        )
    }
}

/**
 * Represents the current state of audio playback.
 *
 * @property isPlaying Whether audio is currently playing
 * @property currentPosition Current playback position in milliseconds
 * @property duration Total duration of current segment in milliseconds
 * @property currentSegmentIndex Index of the currently playing segment
 * @property currentSegmentName Name of the currently playing segment
 * @property totalSegments Total number of segments loaded
 */
data class PlaybackState(
    val isPlaying: Boolean = false,
    val currentPosition: Long = 0L,
    val duration: Long = 0L,
    val currentSegmentIndex: Int = 0,
    val currentSegmentName: String = "",
    val totalSegments: Int = 0
) {
    /**
     * Gets the playback progress as a fraction between 0.0 and 1.0.
     */
    val progress: Float
        get() = if (duration > 0) {
            (currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

/**
 * Represents an audio segment/recording.
 *
 * @property uri URI pointing to the audio file
 * @property name Display name for the segment
 * @property durationMs Duration of the segment in milliseconds (optional)
 */
data class AudioPlaybackItem(
    val uri: String,
    val name: String,
    val durationMs: Long? = null
)
