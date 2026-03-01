package com.hangvago.organrecorder.ui.state

/**
 * Represents the current playback state of the audio player.
 */
sealed class PlaybackState {
    /**
     * No audio is loaded or ready for playback.
     */
    data object Idle : PlaybackState()

    /**
     * Audio is loaded and ready to play.
     *
     * @property currentPositionMs The current playback position in milliseconds
     * @property durationMs The total duration of the loaded audio in milliseconds
     */
    data class Ready(
        val currentPositionMs: Long = 0,
        val durationMs: Long = 0
    ) : PlaybackState()

    /**
     * Audio is currently playing.
     *
     * @property currentPositionMs The current playback position in milliseconds
     * @property durationMs The total duration of the loaded audio in milliseconds
     */
    data class Playing(
        val currentPositionMs: Long,
        val durationMs: Long
    ) : PlaybackState()

    /**
     * Audio is paused.
     *
     * @property pausedAtMs The position where playback was paused in milliseconds
     * @property durationMs The total duration of the loaded audio in milliseconds
     */
    data class Paused(
        val pausedAtMs: Long,
        val durationMs: Long = 0
    ) : PlaybackState()

    /**
     * An error occurred during playback.
     *
     * @property errorMessage A description of the error
     */
    data class Error(val errorMessage: String) : PlaybackState()

    /**
     * Returns the current position if available, or 0.
     */
    val currentPosition: Long
        get() = when (this) {
            is Ready -> currentPositionMs
            is Playing -> currentPositionMs
            is Paused -> pausedAtMs
            else -> 0L
        }

    /**
     * Returns the duration if available, or 0.
     */
    val duration: Long
        get() = when (this) {
            is Ready -> durationMs
            is Playing -> durationMs
            is Paused -> durationMs
            else -> 0L
        }

    /**
     * Returns true if audio is currently playing.
     */
    val isPlaying: Boolean
        get() = this is Playing
}
