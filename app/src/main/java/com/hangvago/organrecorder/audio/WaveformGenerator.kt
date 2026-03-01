package com.hangvago.organrecorder.audio

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Utility class for generating waveform visualization data from audio files.
 *
 * This class processes audio files asynchronously to extract amplitude samples
 * that can be used for rendering waveforms. It handles decimation to ensure
 * efficient rendering even for long audio files.
 *
 * Usage:
 * ```
 * val generator = WaveformGenerator()
 * val waveformData = generator.generateWaveform(audioFile, targetSamples = 1000)
 * ```
 */
class WaveformGenerator {

    /**
     * Represents waveform data generated from an audio file.
     *
     * @property samples Normalized amplitude values ranging from 0.0 to 1.0
     * @property durationMs Duration of the audio file in milliseconds
     * @property sampleRate Sample rate of the source audio
     */
    data class WaveformData(
        val samples: List<Float>,
        val durationMs: Long,
        val sampleRate: Int
    )

    /**
     * Generates waveform data from an audio file.
     *
     * This method runs asynchronously on the IO dispatcher to avoid blocking
     * the UI thread. It extracts PCM audio data and decimates it to the
     * specified number of target samples.
     *
     * @param audioFile The audio file to process
     * @param targetSamples Desired number of samples in the output (default: 1000)
     * @param onProgress Optional callback for progress updates (0.0 to 1.0)
     * @return WaveformData containing the processed amplitude samples
     * @throws IllegalArgumentException if the file doesn't exist or can't be read
     * @throws IllegalStateException if audio extraction fails
     */
    suspend fun generateWaveform(
        audioFile: File,
        targetSamples: Int = 1000,
        onProgress: ((Float) -> Unit)? = null
    ): WaveformData = withContext(Dispatchers.IO) {
        require(audioFile.exists() && audioFile.canRead()) {
            "Audio file does not exist or cannot be read: ${audioFile.absolutePath}"
        }

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(audioFile.absolutePath)

            // Find the audio track
            val trackIndex = findAudioTrack(extractor)
            require(trackIndex >= 0) { "No audio track found in file" }

            extractor.selectTrack(trackIndex)
            val format = extractor.getTrackFormat(trackIndex)

            // Extract audio format information
            val mimeType = format.getString(MediaFormat.KEY_MIME) ?: ""
            val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val durationUs = format.getLong(MediaFormat.KEY_DURATION)
            val durationMs = durationUs / 1000

            // Decode and extract PCM data
            val pcmData = extractPcmData(
                extractor = extractor,
                format = format,
                mimeType = mimeType,
                channelCount = channelCount,
                onProgress = onProgress
            )

            // Decimate the PCM data to target number of samples
            val decimatedSamples = decimateSamples(pcmData, targetSamples)

            WaveformData(
                samples = decimatedSamples,
                durationMs = durationMs,
                sampleRate = sampleRate
            )
        } finally {
            extractor.release()
        }
    }

    /**
     * Finds the first audio track in the media file.
     *
     * @param extractor MediaExtractor instance
     * @return Track index, or -1 if no audio track found
     */
    private fun findAudioTrack(extractor: MediaExtractor): Int {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) {
                return i
            }
        }
        return -1
    }

    /**
     * Extracts PCM data from the audio file using MediaCodec.
     *
     * @param extractor MediaExtractor positioned at the audio track
     * @param format MediaFormat of the audio track
     * @param mimeType MIME type of the audio
     * @param channelCount Number of audio channels
     * @param onProgress Optional progress callback
     * @return List of normalized amplitude values
     */
    private fun extractPcmData(
        extractor: MediaExtractor,
        format: MediaFormat,
        mimeType: String,
        channelCount: Int,
        onProgress: ((Float) -> Unit)?
    ): List<Float> {
        val codec = MediaCodec.createDecoderByType(mimeType)
        val pcmSamples = mutableListOf<Float>()

        try {
            codec.configure(format, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var isInputDone = false
            var isOutputDone = false

            val durationUs = format.getLong(MediaFormat.KEY_DURATION)

            while (!isOutputDone) {
                // Feed input to codec
                if (!isInputDone) {
                    val inputBufferIndex = codec.dequeueInputBuffer(TIMEOUT_US)
                    if (inputBufferIndex >= 0) {
                        val inputBuffer = codec.getInputBuffer(inputBufferIndex)
                        inputBuffer?.clear()

                        val sampleSize = extractor.readSampleData(inputBuffer!!, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(
                                inputBufferIndex,
                                0,
                                0,
                                0,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            isInputDone = true
                        } else {
                            val presentationTimeUs = extractor.sampleTime
                            codec.queueInputBuffer(
                                inputBufferIndex,
                                0,
                                sampleSize,
                                presentationTimeUs,
                                0
                            )
                            extractor.advance()

                            // Report progress
                            onProgress?.invoke(
                                (presentationTimeUs.toFloat() / durationUs).coerceIn(0f, 1f)
                            )
                        }
                    }
                }

                // Get output from codec
                val outputBufferIndex = codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
                when {
                    outputBufferIndex >= 0 -> {
                        val outputBuffer = codec.getOutputBuffer(outputBufferIndex)
                        if (outputBuffer != null && bufferInfo.size > 0) {
                            // Process PCM data
                            processPcmBuffer(outputBuffer, bufferInfo, channelCount, pcmSamples)
                        }

                        codec.releaseOutputBuffer(outputBufferIndex, false)

                        if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            isOutputDone = true
                        }
                    }
                    outputBufferIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        // Output format changed, we can ignore this for PCM extraction
                    }
                }
            }

            onProgress?.invoke(1f)
        } finally {
            codec.stop()
            codec.release()
        }

        return pcmSamples
    }

    /**
     * Processes a PCM buffer and extracts amplitude values.
     *
     * Converts PCM samples to normalized amplitude values and handles
     * multi-channel audio by averaging channels.
     *
     * @param buffer ByteBuffer containing PCM data
     * @param bufferInfo MediaCodec buffer information
     * @param channelCount Number of audio channels
     * @param output Mutable list to append amplitude values to
     */
    private fun processPcmBuffer(
        buffer: ByteBuffer,
        bufferInfo: MediaCodec.BufferInfo,
        channelCount: Int,
        output: MutableList<Float>
    ) {
        buffer.position(bufferInfo.offset)
        buffer.order(ByteOrder.LITTLE_ENDIAN)

        // PCM data is typically in 16-bit signed integer format
        val shortBuffer = buffer.asShortBuffer()
        val samples = ShortArray(bufferInfo.size / 2)
        shortBuffer.get(samples)

        // Convert to mono by averaging channels and normalize
        var i = 0
        while (i < samples.size) {
            var sum = 0f
            for (ch in 0 until channelCount) {
                if (i + ch < samples.size) {
                    sum += abs(samples[i + ch].toFloat())
                }
            }
            val average = sum / channelCount
            // Normalize to 0.0 - 1.0 range (Short.MAX_VALUE = 32767)
            val normalized = (average / Short.MAX_VALUE).coerceIn(0f, 1f)
            output.add(normalized)
            i += channelCount
        }
    }

    /**
     * Decimates a large sample array to a target size using peak detection.
     *
     * This method divides the input samples into chunks and takes the maximum
     * value from each chunk to preserve the visual peaks in the waveform.
     * This ensures that important amplitude information is retained even
     * when significantly reducing the number of samples.
     *
     * @param samples Input amplitude samples
     * @param targetSize Desired number of output samples
     * @return Decimated list of amplitude values
     */
    private fun decimateSamples(samples: List<Float>, targetSize: Int): List<Float> {
        if (samples.size <= targetSize) {
            return samples
        }

        val decimated = mutableListOf<Float>()
        val chunkSize = samples.size.toFloat() / targetSize

        for (i in 0 until targetSize) {
            val startIdx = (i * chunkSize).toInt()
            val endIdx = min(((i + 1) * chunkSize).toInt(), samples.size)

            // Find the maximum value in this chunk to preserve peaks
            var maxValue = 0f
            for (j in startIdx until endIdx) {
                maxValue = max(maxValue, samples[j])
            }
            decimated.add(maxValue)
        }

        return decimated
    }

    /**
     * Generates waveform data synchronously (blocking).
     *
     * This is a convenience method for when you're already on a background thread.
     * For most cases, prefer the suspend function version.
     *
     * @param audioFile The audio file to process
     * @param targetSamples Desired number of samples in the output
     * @return WaveformData containing the processed amplitude samples
     */
    fun generateWaveformSync(
        audioFile: File,
        targetSamples: Int = 1000
    ): WaveformData {
        require(audioFile.exists() && audioFile.canRead()) {
            "Audio file does not exist or cannot be read: ${audioFile.absolutePath}"
        }

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(audioFile.absolutePath)

            val trackIndex = findAudioTrack(extractor)
            require(trackIndex >= 0) { "No audio track found in file" }

            extractor.selectTrack(trackIndex)
            val format = extractor.getTrackFormat(trackIndex)

            val mimeType = format.getString(MediaFormat.KEY_MIME) ?: ""
            val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val durationUs = format.getLong(MediaFormat.KEY_DURATION)
            val durationMs = durationUs / 1000

            val pcmData = extractPcmData(
                extractor = extractor,
                format = format,
                mimeType = mimeType,
                channelCount = channelCount,
                onProgress = null
            )

            val decimatedSamples = decimateSamples(pcmData, targetSamples)

            return WaveformData(
                samples = decimatedSamples,
                durationMs = durationMs,
                sampleRate = sampleRate
            )
        } finally {
            extractor.release()
        }
    }

    companion object {
        private const val TIMEOUT_US = 10000L
    }
}
