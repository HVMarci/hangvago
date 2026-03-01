package com.hangvago.organrecorder.ui.state

import android.net.Uri

/**
 * Represents the progress of audio export/trimming operation.
 */
sealed class ExportProgress {
    /**
     * No export operation is in progress.
     */
    data object NotStarted : ExportProgress()

    /**
     * Export is currently in progress.
     *
     * @property progressPercent The progress as a percentage (0-100)
     * @property currentStage A description of the current export stage
     */
    data class InProgress(
        val progressPercent: Int,
        val currentStage: String = "Exporting audio..."
    ) : ExportProgress()

    /**
     * Export completed successfully.
     *
     * @property outputUri The URI of the exported file
     * @property savedBytes The number of bytes saved compared to the original file
     */
    data class Completed(
        val outputUri: Uri,
        val savedBytes: Long
    ) : ExportProgress()

    /**
     * Export failed with an error.
     *
     * @property errorMessage A description of the error
     */
    data class Failed(val errorMessage: String) : ExportProgress()

    /**
     * Returns true if export is currently running.
     */
    val isExporting: Boolean
        get() = this is InProgress

    /**
     * Returns true if export has completed successfully.
     */
    val isCompleted: Boolean
        get() = this is Completed

    /**
     * Returns true if export failed.
     */
    val hasFailed: Boolean
        get() = this is Failed
}
