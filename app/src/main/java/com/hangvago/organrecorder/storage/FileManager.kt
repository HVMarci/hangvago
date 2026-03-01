package com.hangvago.organrecorder.storage

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import androidx.annotation.RequiresApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Manages file operations for the Organ Recorder app, including reading audio files,
 * saving processed files, and managing storage permissions.
 *
 * This class handles:
 * - Reading audio files from device storage using Storage Access Framework
 * - Extracting audio file metadata (duration, size, format)
 * - Saving processed/trimmed audio files to appropriate locations
 * - Calculating storage space saved from silence removal
 * - Managing scoped storage requirements (Android 10+)
 *
 * @property context The application context
 */
class FileManager(private val context: Context) {

    companion object {
        private const val TAG = "FileManager"
        private const val APP_DIRECTORY = "OrganRecorder"
        private const val PROCESSED_DIRECTORY = "Processed"

        // Supported audio MIME types
        val SUPPORTED_AUDIO_TYPES = listOf(
            "audio/mpeg",      // MP3
            "audio/mp4",       // M4A, AAC
            "audio/wav",       // WAV
            "audio/x-wav",     // WAV (alternative)
            "audio/ogg",       // OGG
            "audio/flac",      // FLAC
            "audio/3gpp",      // 3GP
            "audio/amr"        // AMR
        )
    }

    /**
     * Data class representing audio file metadata.
     *
     * @property uri The URI of the audio file
     * @property displayName The display name of the file
     * @property size The size of the file in bytes
     * @property mimeType The MIME type of the audio file
     * @property duration The duration in milliseconds (may be null if unavailable)
     * @property dateModified The last modified date in milliseconds
     */
    data class AudioFileMetadata(
        val uri: Uri,
        val displayName: String,
        val size: Long,
        val mimeType: String?,
        val duration: Long?,
        val dateModified: Long?
    ) {
        /**
         * Returns the file size in a human-readable format.
         */
        fun getFormattedSize(): String {
            return formatFileSize(size)
        }

        /**
         * Returns the file extension from the display name.
         */
        fun getExtension(): String {
            return displayName.substringAfterLast('.', "")
        }

        /**
         * Returns the formatted duration as MM:SS or HH:MM:SS.
         */
        fun getFormattedDuration(): String? {
            return duration?.let { formatDuration(it) }
        }
    }

    /**
     * Result class for file operations.
     */
    sealed class FileOperationResult {
        data class Success(val uri: Uri, val message: String = "Operation successful") : FileOperationResult()
        data class Error(val message: String, val exception: Exception? = null) : FileOperationResult()
    }

    /**
     * Reads metadata from an audio file URI.
     *
     * This method uses the ContentResolver to query file information without
     * requiring direct file system access, compatible with scoped storage.
     *
     * @param uri The URI of the audio file
     * @return AudioFileMetadata containing file information, or null if reading fails
     */
    suspend fun readAudioFileMetadata(uri: Uri): AudioFileMetadata? = withContext(Dispatchers.IO) {
        try {
            val contentResolver = context.contentResolver

            // Query basic file information
            val projection = arrayOf(
                OpenableColumns.DISPLAY_NAME,
                OpenableColumns.SIZE
            )

            var displayName = "Unknown"
            var size = 0L

            contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)

                    if (nameIndex != -1) {
                        displayName = cursor.getString(nameIndex) ?: "Unknown"
                    }
                    if (sizeIndex != -1) {
                        size = cursor.getLong(sizeIndex)
                    }
                }
            }

            // Get MIME type
            val mimeType = contentResolver.getType(uri)

            // Try to get duration from MediaStore
            val duration = getAudioDuration(uri)

            // Get last modified date
            val dateModified = getLastModifiedDate(uri)

            Log.d(TAG, "Read metadata for: $displayName, size: $size bytes, duration: $duration ms")

            AudioFileMetadata(
                uri = uri,
                displayName = displayName,
                size = size,
                mimeType = mimeType,
                duration = duration,
                dateModified = dateModified
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error reading audio file metadata", e)
            null
        }
    }

    /**
     * Attempts to retrieve the duration of an audio file.
     *
     * @param uri The URI of the audio file
     * @return Duration in milliseconds, or null if unavailable
     */
    private suspend fun getAudioDuration(uri: Uri): Long? = withContext(Dispatchers.IO) {
        try {
            // Try to get duration from MediaStore if available
            if (uri.scheme == "content" && uri.authority == "media") {
                val projection = arrayOf(MediaStore.Audio.Media.DURATION)
                context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val durationIndex = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                        if (durationIndex != -1) {
                            return@withContext cursor.getLong(durationIndex)
                        }
                    }
                }
            }

            // If MediaStore query fails, return null
            // Duration can be obtained using MediaMetadataRetriever if needed
            null
        } catch (e: Exception) {
            Log.w(TAG, "Could not retrieve audio duration", e)
            null
        }
    }

    /**
     * Gets the last modified date of a file.
     *
     * @param uri The URI of the file
     * @return Last modified date in milliseconds, or null if unavailable
     */
    private suspend fun getLastModifiedDate(uri: Uri): Long? = withContext(Dispatchers.IO) {
        try {
            if (uri.scheme == "content") {
                val projection = arrayOf(MediaStore.MediaColumns.DATE_MODIFIED)
                context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val dateIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                        if (dateIndex != -1) {
                            // DATE_MODIFIED is in seconds, convert to milliseconds
                            return@withContext cursor.getLong(dateIndex) * 1000
                        }
                    }
                }
            } else if (uri.scheme == "file") {
                val file = File(uri.path ?: return@withContext null)
                return@withContext file.lastModified()
            }
            null
        } catch (e: Exception) {
            Log.w(TAG, "Could not retrieve last modified date", e)
            null
        }
    }

    /**
     * Saves a processed audio file to the app's directory.
     *
     * For Android 10+ (API 29+), this uses scoped storage and saves to
     * app-specific external storage which doesn't require permissions.
     * For older versions, it saves to the public Music directory.
     *
     * @param inputUri The URI of the source audio file
     * @param outputFileName The desired output file name (without extension)
     * @param extension The file extension (e.g., "mp3", "wav")
     * @return FileOperationResult indicating success or failure
     */
    suspend fun saveProcessedFile(
        inputUri: Uri,
        outputFileName: String,
        extension: String
    ): FileOperationResult = withContext(Dispatchers.IO) {
        try {
            val outputFile = getProcessedFilePath(outputFileName, extension)

            // Copy the file
            context.contentResolver.openInputStream(inputUri)?.use { inputStream ->
                FileOutputStream(outputFile).use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            } ?: return@withContext FileOperationResult.Error("Could not open input file")

            Log.d(TAG, "Saved processed file: ${outputFile.absolutePath}")

            FileOperationResult.Success(
                uri = Uri.fromFile(outputFile),
                message = "File saved successfully to ${outputFile.name}"
            )
        } catch (e: IOException) {
            Log.e(TAG, "Error saving processed file", e)
            FileOperationResult.Error("Failed to save file: ${e.message}", e)
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error saving processed file", e)
            FileOperationResult.Error("Unexpected error: ${e.message}", e)
        }
    }

    /**
     * Gets the file path for saving a processed file.
     * Creates the directory if it doesn't exist.
     *
     * @param fileName The base file name
     * @param extension The file extension
     * @return File object for the processed file
     */
    private fun getProcessedFilePath(fileName: String, extension: String): File {
        val directory = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android 10+: Use app-specific external storage
            File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), PROCESSED_DIRECTORY)
        } else {
            // Android 9 and below: Use public directory
            @Suppress("DEPRECATION")
            File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                "$APP_DIRECTORY/$PROCESSED_DIRECTORY"
            )
        }

        // Create directory if it doesn't exist
        if (!directory.exists()) {
            directory.mkdirs()
        }

        // Generate unique filename if file already exists
        var file = File(directory, "$fileName.$extension")
        var counter = 1
        while (file.exists()) {
            file = File(directory, "${fileName}_$counter.$extension")
            counter++
        }

        return file
    }

    /**
     * Copies a file from a URI to app storage.
     *
     * @param sourceUri The source file URI
     * @param destinationFile The destination file
     * @return True if successful, false otherwise
     */
    private suspend fun copyFile(sourceUri: Uri, destinationFile: File): Boolean =
        withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    FileOutputStream(destinationFile).use { output ->
                        input.copyTo(output)
                    }
                }
                true
            } catch (e: IOException) {
                Log.e(TAG, "Error copying file", e)
                false
            }
        }

    /**
     * Calculates the storage space saved by comparing original and processed file sizes.
     *
     * @param originalUri The URI of the original file
     * @param processedUri The URI of the processed file
     * @return A pair of (bytes saved, percentage saved), or null if calculation fails
     */
    suspend fun calculateStorageSaved(
        originalUri: Uri,
        processedUri: Uri
    ): Pair<Long, Double>? = withContext(Dispatchers.IO) {
        try {
            val originalSize = getFileSize(originalUri) ?: return@withContext null
            val processedSize = getFileSize(processedUri) ?: return@withContext null

            val bytesSaved = originalSize - processedSize
            val percentageSaved = if (originalSize > 0) {
                (bytesSaved.toDouble() / originalSize.toDouble()) * 100.0
            } else {
                0.0
            }

            Log.d(TAG, "Storage saved: $bytesSaved bytes (${String.format("%.1f", percentageSaved)}%)")

            Pair(bytesSaved, percentageSaved)
        } catch (e: Exception) {
            Log.e(TAG, "Error calculating storage saved", e)
            null
        }
    }

    /**
     * Gets the size of a file from its URI.
     *
     * @param uri The file URI
     * @return File size in bytes, or null if unavailable
     */
    private fun getFileSize(uri: Uri): Long? {
        return try {
            val projection = arrayOf(OpenableColumns.SIZE)
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIndex != -1) {
                        cursor.getLong(sizeIndex)
                    } else null
                } else null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting file size", e)
            null
        }
    }

    /**
     * Gets available storage space on the device.
     *
     * @return Available space in bytes
     */
    fun getAvailableStorageSpace(): Long {
        return try {
            val path = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.getExternalFilesDir(null)?.path
            } else {
                @Suppress("DEPRECATION")
                Environment.getExternalStorageDirectory().path
            }

            path?.let {
                val stat = StatFs(it)
                stat.availableBlocksLong * stat.blockSizeLong
            } ?: 0L
        } catch (e: Exception) {
            Log.e(TAG, "Error getting available storage space", e)
            0L
        }
    }

    /**
     * Gets the formatted available storage space.
     *
     * @return Human-readable storage space string (e.g., "1.5 GB")
     */
    fun getFormattedAvailableSpace(): String {
        return formatFileSize(getAvailableStorageSpace())
    }

    /**
     * Deletes a file from the given URI.
     * For content URIs, this requires appropriate permissions.
     *
     * @param uri The URI of the file to delete
     * @return True if deletion was successful, false otherwise
     */
    suspend fun deleteFile(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            when (uri.scheme) {
                "content" -> {
                    // For content URIs, try to delete through ContentResolver
                    val deleted = context.contentResolver.delete(uri, null, null)
                    deleted > 0
                }
                "file" -> {
                    // For file URIs, delete the file directly
                    val file = File(uri.path ?: return@withContext false)
                    file.delete()
                }
                else -> false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting file", e)
            false
        }
    }

    /**
     * Lists all processed files saved by the app.
     *
     * @return List of file URIs for processed files
     */
    suspend fun listProcessedFiles(): List<Uri> = withContext(Dispatchers.IO) {
        try {
            val directory = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), PROCESSED_DIRECTORY)
            } else {
                @Suppress("DEPRECATION")
                File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                    "$APP_DIRECTORY/$PROCESSED_DIRECTORY"
                )
            }

            if (!directory.exists()) {
                return@withContext emptyList()
            }

            directory.listFiles()
                ?.filter { it.isFile && isAudioFile(it.name) }
                ?.map { Uri.fromFile(it) }
                ?: emptyList()
        } catch (e: Exception) {
            Log.e(TAG, "Error listing processed files", e)
            emptyList()
        }
    }

    /**
     * Checks if a file is an audio file based on its extension.
     *
     * @param fileName The file name to check
     * @return True if the file appears to be an audio file
     */
    private fun isAudioFile(fileName: String): Boolean {
        val audioExtensions = listOf("mp3", "m4a", "wav", "ogg", "flac", "aac", "3gp", "amr")
        val extension = fileName.substringAfterLast('.', "").lowercase()
        return extension in audioExtensions
    }

    /**
     * Validates that a URI points to a supported audio file.
     *
     * @param uri The URI to validate
     * @return True if the file is a supported audio format
     */
    fun isValidAudioFile(uri: Uri): Boolean {
        val mimeType = context.contentResolver.getType(uri)
        return mimeType in SUPPORTED_AUDIO_TYPES
    }

    /**
     * Generates a timestamped filename for saving processed files.
     *
     * @param prefix Optional prefix for the filename
     * @return A unique filename with timestamp
     */
    fun generateTimestampedFilename(prefix: String = "processed"): String {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "${prefix}_$timestamp"
    }
}

/**
 * Formats a file size in bytes to a human-readable string.
 *
 * @param bytes The size in bytes
 * @return Formatted string (e.g., "1.5 MB", "500 KB")
 */
fun formatFileSize(bytes: Long): String {
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format("%.1f KB", bytes / 1024.0)
        bytes < 1024 * 1024 * 1024 -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
        else -> String.format("%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    }
}

/**
 * Formats a duration in milliseconds to a readable string.
 *
 * @param durationMs Duration in milliseconds
 * @return Formatted string (e.g., "3:45", "1:23:45")
 */
fun formatDuration(durationMs: Long): String {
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
