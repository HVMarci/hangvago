package com.hangvago.organrecorder.ui.state

/**
 * Represents the progress of audio analysis.
 */
sealed class AnalysisProgress {
    /**
     * Analysis has not started.
     */
    data object NotStarted : AnalysisProgress()

    /**
     * Analysis is currently in progress.
     *
     * @property progressPercent The progress as a percentage (0-100)
     * @property currentStage A description of the current analysis stage
     */
    data class InProgress(
        val progressPercent: Int,
        val currentStage: String = "Analyzing audio..."
    ) : AnalysisProgress()

    /**
     * Analysis completed successfully.
     *
     * @property segmentCount The total number of segments detected
     * @property silentSegmentCount The number of silent segments detected
     */
    data class Completed(
        val segmentCount: Int,
        val silentSegmentCount: Int
    ) : AnalysisProgress()

    /**
     * Analysis failed with an error.
     *
     * @property errorMessage A description of the error
     */
    data class Failed(val errorMessage: String) : AnalysisProgress()

    /**
     * Returns true if analysis is currently running.
     */
    val isAnalyzing: Boolean
        get() = this is InProgress

    /**
     * Returns true if analysis has completed successfully.
     */
    val isCompleted: Boolean
        get() = this is Completed

    /**
     * Returns true if analysis failed.
     */
    val hasFailed: Boolean
        get() = this is Failed
}
