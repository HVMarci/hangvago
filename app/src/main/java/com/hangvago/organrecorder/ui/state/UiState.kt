package com.hangvago.organrecorder.ui.state

import com.hangvago.organrecorder.audio.AudioSegment

/**
 * Represents the different states of the Organ Recorder application UI.
 * This sealed class provides a type-safe way to handle different app states.
 */
sealed class UiState {
    /**
     * Initial state when no file is selected.
     */
    data object Initial : UiState()

    /**
     * State after a file has been selected but not yet analyzed.
     *
     * @property fileName The name of the selected file
     * @property fileSize The formatted size of the file (e.g., "12.5 MB"), or null if unknown
     */
    data class FileSelected(
        val fileName: String,
        val fileSize: String? = null
    ) : UiState()

    /**
     * State while the audio file is being analyzed.
     *
     * @property progress Analysis progress from 0.0 to 1.0
     */
    data class Analyzing(
        val progress: Float = 0f
    ) : UiState()

    /**
     * State after analysis is complete with detected segments.
     *
     * @property fileName The name of the analyzed file
     * @property segments List of detected audio segments
     * @property estimatedSpaceSavings Formatted string showing estimated space savings (e.g., "15.2 MB")
     * @property isPlaying Whether audio is currently playing
     * @property currentPosition Current playback position in milliseconds
     */
    data class Analyzed(
        val fileName: String,
        val segments: List<AudioSegment>,
        val estimatedSpaceSavings: String? = null,
        val isPlaying: Boolean = false,
        val currentPosition: Long = 0
    ) : UiState()

    /**
     * State while exporting the trimmed audio.
     *
     * @property progress Export progress from 0.0 to 1.0
     */
    data class Exporting(
        val progress: Float = 0f
    ) : UiState()

    /**
     * State after export is complete.
     *
     * @property spaceSaved Formatted string showing space saved (e.g., "15.2 MB")
     * @property outputPath The path where the file was saved, or null if not available
     */
    data class ExportComplete(
        val spaceSaved: String,
        val outputPath: String? = null
    ) : UiState()

    /**
     * Error state.
     *
     * @property message The error message to display
     */
    data class Error(
        val message: String
    ) : UiState()
}
