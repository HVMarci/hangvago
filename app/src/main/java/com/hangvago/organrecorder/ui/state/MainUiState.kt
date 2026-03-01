package com.hangvago.organrecorder.ui.state

/**
 * The main UI state for the Organ Recorder application.
 * This is the single source of truth for the UI layer.
 *
 * @property selectedAudioFile Information about the currently selected audio file, or null if none
 * @property segments List of audio segments with their keep/delete status
 * @property analysisProgress The current state of audio analysis
 * @property exportProgress The current state of export operation
 * @property playbackState The current state of audio playback
 * @property silenceThresholdDb The current silence detection threshold in decibels
 * @property errorMessage General error message to display, or null if no error
 */
data class MainUiState(
    val selectedAudioFile: AudioFileInfo? = null,
    val segments: List<SegmentState> = emptyList(),
    val analysisProgress: AnalysisProgress = AnalysisProgress.NotStarted,
    val exportProgress: ExportProgress = ExportProgress.NotStarted,
    val playbackState: PlaybackState = PlaybackState.Idle,
    val silenceThresholdDb: Double = -40.0,
    val errorMessage: String? = null
) {
    /**
     * Returns true if an audio file is selected.
     */
    val hasAudioFile: Boolean
        get() = selectedAudioFile != null

    /**
     * Returns the number of segments that will be kept in the export.
     */
    val keptSegmentCount: Int
        get() = segments.count { it.isKept }

    /**
     * Returns the number of segments that will be deleted in the export.
     */
    val deletedSegmentCount: Int
        get() = segments.count { !it.isKept }

    /**
     * Returns the total duration of segments that will be kept, in milliseconds.
     */
    val keptDurationMs: Long
        get() = segments.filter { it.isKept }.sumOf { it.durationMs }

    /**
     * Returns the total duration of segments that will be deleted, in milliseconds.
     */
    val deletedDurationMs: Long
        get() = segments.filter { !it.isKept }.sumOf { it.durationMs }

    /**
     * Returns true if the analysis has completed and there are segments to review.
     */
    val canReviewSegments: Boolean
        get() = analysisProgress is AnalysisProgress.Completed && segments.isNotEmpty()

    /**
     * Returns true if the user can start the export operation.
     */
    val canExport: Boolean
        get() = canReviewSegments &&
                exportProgress !is ExportProgress.InProgress &&
                keptSegmentCount > 0

    /**
     * Returns true if any operation is currently in progress.
     */
    val isOperationInProgress: Boolean
        get() = analysisProgress.isAnalyzing || exportProgress.isExporting
}
