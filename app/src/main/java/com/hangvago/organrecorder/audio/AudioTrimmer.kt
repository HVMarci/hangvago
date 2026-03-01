package com.hangvago.organrecorder.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileDescriptor
import java.nio.ByteBuffer

/**
 * Handles audio trimming operations by removing unwanted segments from audio files.
 * Uses MediaExtractor and MediaMuxer for efficient audio processing.
 */
class AudioTrimmer(private val context: Context) {

    data class TrimResult(
        val outputUri: Uri,
        val originalSize: Long,
        val trimmedSize: Long,
        val spaceSaved: Long = originalSize - trimmedSize
    )

    /**
     * Trims an audio file by keeping only the specified segments.
     *
     * @param inputUri URI of the source audio file
     * @param segmentsToKeep List of segments to keep (with start and end times in milliseconds)
     * @param outputFileName Name for the output file
     * @param onProgress Callback to report progress (0.0 to 1.0)
     * @return TrimResult containing information about the trimmed file
     */
    suspend fun trimAudio(
        inputUri: Uri,
        segmentsToKeep: List<AudioSegment>,
        outputFileName: String,
        onProgress: (Float) -> Unit = {}
    ): TrimResult = withContext(Dispatchers.IO) {
        val inputFd = context.contentResolver.openFileDescriptor(inputUri, "r")
            ?: throw IllegalArgumentException("Cannot open input file")

        val originalSize = getFileSize(inputUri)

        // Create output file in app's cache directory
        val outputFile = File(context.cacheDir, outputFileName)
        if (outputFile.exists()) outputFile.delete()

        try {
            val extractor = MediaExtractor()
            extractor.setDataSource(inputFd.fileDescriptor)

            // Find audio track
            val audioTrackIndex = findAudioTrack(extractor)
                ?: throw IllegalStateException("No audio track found in file")

            extractor.selectTrack(audioTrackIndex)
            val format = extractor.getTrackFormat(audioTrackIndex)

            // Create muxer for output
            val muxer = MediaMuxer(
                outputFile.absolutePath,
                MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
            )

            val muxerTrackIndex = muxer.addTrack(format)
            muxer.start()

            // Process each segment to keep
            val totalDuration = segmentsToKeep.sumOf { it.endTimeMs - it.startTimeMs }
            var processedDuration = 0L

            for (segment in segmentsToKeep.filter { !it.isSilent }) {
                copySegment(
                    extractor,
                    muxer,
                    muxerTrackIndex,
                    segment.startTimeMs * 1000, // Convert to microseconds
                    segment.endTimeMs * 1000
                ) { segmentProgress ->
                    val currentProgress = (processedDuration + (segment.endTimeMs - segment.startTimeMs) * segmentProgress) / totalDuration
                    onProgress(currentProgress.toFloat())
                }
                processedDuration += segment.endTimeMs - segment.startTimeMs
            }

            muxer.stop()
            muxer.release()
            extractor.release()
            inputFd.close()

            onProgress(1.0f)

            // Save to downloads or music folder
            val savedUri = saveToPublicStorage(outputFile, outputFileName)
            val trimmedSize = outputFile.length()

            // Clean up cache file
            outputFile.delete()

            TrimResult(
                outputUri = savedUri,
                originalSize = originalSize,
                trimmedSize = trimmedSize
            )
        } catch (e: Exception) {
            inputFd.close()
            if (outputFile.exists()) outputFile.delete()
            throw e
        }
    }

    /**
     * Copies a specific segment from the source to destination.
     */
    private fun copySegment(
        extractor: MediaExtractor,
        muxer: MediaMuxer,
        trackIndex: Int,
        startTimeUs: Long,
        endTimeUs: Long,
        onProgress: (Float) -> Unit
    ) {
        extractor.seekTo(startTimeUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

        val buffer = ByteBuffer.allocate(1024 * 1024) // 1MB buffer
        val bufferInfo = MediaCodec.BufferInfo()
        val segmentDuration = endTimeUs - startTimeUs

        while (true) {
            val sampleTime = extractor.sampleTime
            if (sampleTime < 0 || sampleTime > endTimeUs) break

            bufferInfo.presentationTimeUs = sampleTime
            bufferInfo.size = extractor.readSampleData(buffer, 0)
            bufferInfo.flags = extractor.sampleFlags

            if (bufferInfo.size < 0) break

            muxer.writeSampleData(trackIndex, buffer, bufferInfo)

            extractor.advance()

            // Report progress
            val progress = ((sampleTime - startTimeUs).toFloat() / segmentDuration).coerceIn(0f, 1f)
            onProgress(progress)
        }
    }

    /**
     * Finds the audio track index in the media extractor.
     */
    private fun findAudioTrack(extractor: MediaExtractor): Int? {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) {
                return i
            }
        }
        return null
    }

    /**
     * Gets the size of a file from its URI.
     */
    private fun getFileSize(uri: Uri): Long {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            return pfd.statSize
        }
        return 0L
    }

    /**
     * Saves the trimmed file to public storage (Music folder).
     */
    private fun saveToPublicStorage(sourceFile: File, fileName: String): Uri {
        val resolver = context.contentResolver

        // For Android 10+ use MediaStore
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val contentValues = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(android.provider.MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
                put(android.provider.MediaStore.Audio.Media.RELATIVE_PATH, "Music/OrganRecordings")
            }

            val uri = resolver.insert(
                android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                contentValues
            ) ?: throw IllegalStateException("Failed to create media store entry")

            resolver.openOutputStream(uri)?.use { output ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(output)
                }
            }

            return uri
        } else {
            // For older Android versions, save to Music directory
            val musicDir = android.os.Environment.getExternalStoragePublicDirectory(
                android.os.Environment.DIRECTORY_MUSIC
            )
            val organDir = File(musicDir, "OrganRecordings")
            if (!organDir.exists()) organDir.mkdirs()

            val destFile = File(organDir, fileName)
            sourceFile.copyTo(destFile, overwrite = true)

            return Uri.fromFile(destFile)
        }
    }

    /**
     * Formats file size in human-readable format.
     */
    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return "%.1f KB".format(kb)
        val mb = kb / 1024.0
        if (mb < 1024) return "%.1f MB".format(mb)
        val gb = mb / 1024.0
        return "%.1f GB".format(gb)
    }
}
