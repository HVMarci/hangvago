package com.hangvago.organrecorder.ui.state

import android.net.Uri

/**
 * Information about a selected audio file.
 *
 * @property uri The URI of the audio file
 * @property fileName The display name of the file
 * @property fileSizeBytes The size of the file in bytes
 * @property durationMs The total duration of the audio in milliseconds
 * @property mimeType The MIME type of the audio file (e.g., "audio/mpeg")
 */
data class AudioFileInfo(
    val uri: Uri,
    val fileName: String,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val mimeType: String
) {
    /**
     * Returns a human-readable file size string (e.g., "5.2 MB").
     */
    val formattedFileSize: String
        get() {
            return when {
                fileSizeBytes < 1024 -> "$fileSizeBytes B"
                fileSizeBytes < 1024 * 1024 -> String.format("%.1f KB", fileSizeBytes / 1024.0)
                fileSizeBytes < 1024 * 1024 * 1024 -> String.format("%.1f MB", fileSizeBytes / (1024.0 * 1024.0))
                else -> String.format("%.1f GB", fileSizeBytes / (1024.0 * 1024.0 * 1024.0))
            }
        }

    /**
     * Returns a human-readable duration string (e.g., "1:23:45").
     */
    val formattedDuration: String
        get() {
            val totalSeconds = durationMs / 1000
            val hours = totalSeconds / 3600
            val minutes = (totalSeconds % 3600) / 60
            val seconds = totalSeconds % 60

            return if (hours > 0) {
                String.format("%d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format("%d:%02d", minutes, seconds)
            }
        }
}
