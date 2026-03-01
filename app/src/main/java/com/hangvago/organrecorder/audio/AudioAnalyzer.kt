package com.hangvago.organrecorder.audio

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Analyzes audio files to detect silent and non-silent segments.
 *
 * This class processes audio files in chunks to efficiently handle large files,
 * using Android's MediaExtractor and MediaCodec for decoding various audio formats.
 *
 * @property silenceThresholdDb The threshold in decibels below which audio is considered silent (default: -40dB)
 * @property minSegmentDurationMs Minimum duration for a segment to be considered (default: 100ms)
 * @property chunkDurationMs Duration of each processing chunk in milliseconds (default: 1000ms)
 */
class AudioAnalyzer(
    private val silenceThresholdDb: Double = DEFAULT_SILENCE_THRESHOLD_DB,
    private val minSegmentDurationMs: Long = DEFAULT_MIN_SEGMENT_DURATION_MS,
    private val chunkDurationMs: Long = DEFAULT_CHUNK_DURATION_MS
) {
    companion object {
        const val DEFAULT_SILENCE_THRESHOLD_DB = -40.0
        const val DEFAULT_MIN_SEGMENT_DURATION_MS = 100L
        const val DEFAULT_CHUNK_DURATION_MS = 1000L
        const val TIMEOUT_US = 10000L

        // Supported audio MIME types
        private val SUPPORTED_MIME_TYPES = setOf(
            "audio/mpeg",      // MP3
            "audio/mp4",       // M4A, AAC
            "audio/aac",       // AAC
            "audio/wav",       // WAV
            "audio/x-wav",     // WAV (alternative)
            "audio/3gpp",      // 3GP
            "audio/amr-wb",    // AMR
            "audio/flac",      // FLAC
            "audio/ogg",       // OGG
            "audio/mp4a-latm"  // AAC-LC in LATM/LOAS container
        )
    }

    /**
     * Analyzes an audio file and returns a list of segments indicating silent and non-silent parts.
     *
     * @param audioFile The audio file to analyze
     * @return List of AudioSegment objects representing the analysis results
     * @throws IOException if the file cannot be read or is corrupted
     * @throws UnsupportedAudioFormatException if the audio format is not supported
     * @throws AudioAnalysisException for other analysis errors
     */
    suspend fun analyzeFile(audioFile: File): List<AudioSegment> = withContext(Dispatchers.IO) {
        if (!audioFile.exists()) {
            throw IOException("Audio file does not exist: ${audioFile.absolutePath}")
        }

        if (!audioFile.canRead()) {
            throw IOException("Audio file is not readable: ${audioFile.absolutePath}")
        }

        val extractor = MediaExtractor()
        var codec: MediaCodec? = null

        try {
            extractor.setDataSource(audioFile.absolutePath)

            val audioTrackIndex = findAudioTrack(extractor)
            if (audioTrackIndex < 0) {
                throw UnsupportedAudioFormatException("No audio track found in file: ${audioFile.name}")
            }

            extractor.selectTrack(audioTrackIndex)
            val format = extractor.getTrackFormat(audioTrackIndex)

            validateAudioFormat(format)

            val mimeType = format.getString(MediaFormat.KEY_MIME)
                ?: throw UnsupportedAudioFormatException("Could not determine MIME type")

            codec = createAndConfigureCodec(mimeType, format)

            val segments = processAudio(extractor, codec, format)

            mergeConsecutiveSegments(segments)
        } catch (e: IllegalStateException) {
            throw AudioAnalysisException("Codec error during analysis: ${e.message}", e)
        } catch (e: IllegalArgumentException) {
            throw AudioAnalysisException("Invalid codec configuration: ${e.message}", e)
        } finally {
            codec?.stop()
            codec?.release()
            extractor.release()
        }
    }

    /**
     * Finds the first audio track in the media file.
     */
    private fun findAudioTrack(extractor: MediaExtractor): Int {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) {
                return i
            }
        }
        return -1
    }

    /**
     * Validates that the audio format is supported.
     */
    private fun validateAudioFormat(format: MediaFormat) {
        val mimeType = format.getString(MediaFormat.KEY_MIME)
        if (mimeType == null || !SUPPORTED_MIME_TYPES.contains(mimeType)) {
            throw UnsupportedAudioFormatException(
                "Unsupported audio format: $mimeType. Supported formats: ${SUPPORTED_MIME_TYPES.joinToString()}"
            )
        }

        if (!format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
            throw UnsupportedAudioFormatException("Audio format missing sample rate")
        }

        if (!format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
            throw UnsupportedAudioFormatException("Audio format missing channel count")
        }
    }

    /**
     * Creates and configures a MediaCodec for the given format.
     */
    private fun createAndConfigureCodec(mimeType: String, format: MediaFormat): MediaCodec {
        val codec = try {
            MediaCodec.createDecoderByType(mimeType)
        } catch (e: IOException) {
            throw UnsupportedAudioFormatException("No decoder available for $mimeType", e)
        }

        try {
            codec.configure(format, null, null, 0)
            codec.start()
        } catch (e: Exception) {
            codec.release()
            throw AudioAnalysisException("Failed to configure codec: ${e.message}", e)
        }

        return codec
    }

    /**
     * Processes the audio data and generates segments.
     */
    private suspend fun processAudio(
        extractor: MediaExtractor,
        codec: MediaCodec,
        format: MediaFormat
    ): MutableList<AudioSegment> {
        val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

        val segments = mutableListOf<AudioSegment>()
        val bufferInfo = MediaCodec.BufferInfo()

        var inputEOS = false
        var outputEOS = false

        var currentChunkStartMs = 0L
        val chunkSamples = mutableListOf<Short>()
        val samplesPerChunk = (sampleRate * chunkDurationMs / 1000.0).toInt() * channelCount

        while (!outputEOS) {
            // Yield to prevent blocking the coroutine for too long
            yield()

            // Feed input to codec
            if (!inputEOS) {
                val inputBufferId = codec.dequeueInputBuffer(TIMEOUT_US)
                if (inputBufferId >= 0) {
                    val inputBuffer = codec.getInputBuffer(inputBufferId)
                    if (inputBuffer != null) {
                        val sampleSize = extractor.readSampleData(inputBuffer, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(
                                inputBufferId,
                                0,
                                0,
                                0,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputEOS = true
                        } else {
                            val presentationTimeUs = extractor.sampleTime
                            codec.queueInputBuffer(
                                inputBufferId,
                                0,
                                sampleSize,
                                presentationTimeUs,
                                0
                            )
                            extractor.advance()
                        }
                    }
                }
            }

            // Get output from codec
            val outputBufferId = codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
            when {
                outputBufferId >= 0 -> {
                    val outputBuffer = codec.getOutputBuffer(outputBufferId)
                    if (outputBuffer != null && bufferInfo.size > 0) {
                        val samples = extractSamples(outputBuffer, bufferInfo)
                        chunkSamples.addAll(samples)

                        // Process complete chunks
                        while (chunkSamples.size >= samplesPerChunk) {
                            val chunk = chunkSamples.take(samplesPerChunk)
                            val segment = analyzeChunk(
                                chunk,
                                currentChunkStartMs,
                                currentChunkStartMs + chunkDurationMs,
                                channelCount
                            )
                            segments.add(segment)

                            chunkSamples.subList(0, samplesPerChunk).clear()
                            currentChunkStartMs += chunkDurationMs
                        }
                    }

                    codec.releaseOutputBuffer(outputBufferId, false)

                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputEOS = true

                        // Process remaining samples
                        if (chunkSamples.isNotEmpty()) {
                            val segment = analyzeChunk(
                                chunkSamples,
                                currentChunkStartMs,
                                currentChunkStartMs + (chunkSamples.size * 1000L / (sampleRate * channelCount)),
                                channelCount
                            )
                            segments.add(segment)
                        }
                    }
                }
                outputBufferId == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    // Output format changed, continue processing
                }
                outputBufferId == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    // No output available yet, continue
                }
            }
        }

        return segments
    }

    /**
     * Extracts PCM samples from a ByteBuffer.
     */
    private fun extractSamples(buffer: ByteBuffer, bufferInfo: MediaCodec.BufferInfo): List<Short> {
        val samples = mutableListOf<Short>()
        buffer.position(bufferInfo.offset)
        buffer.limit(bufferInfo.offset + bufferInfo.size)

        while (buffer.remaining() >= 2) {
            samples.add(buffer.short)
        }

        return samples
    }

    /**
     * Analyzes a chunk of audio samples and creates a segment.
     */
    private fun analyzeChunk(
        samples: List<Short>,
        startTimeMs: Long,
        endTimeMs: Long,
        channelCount: Int
    ): AudioSegment {
        val rms = calculateRMS(samples, channelCount)
        val db = amplitudeToDecibels(rms)
        val isSilent = db < silenceThresholdDb

        return AudioSegment(
            startTimeMs = startTimeMs,
            endTimeMs = endTimeMs,
            isSilent = isSilent,
            averageAmplitudeDb = db
        )
    }

    /**
     * Calculates the Root Mean Square (RMS) of audio samples.
     * For multi-channel audio, calculates the average RMS across all channels.
     */
    private fun calculateRMS(samples: List<Short>, channelCount: Int): Double {
        if (samples.isEmpty()) return 0.0

        var sumOfSquares = 0.0
        for (sample in samples) {
            val normalized = sample.toDouble() / Short.MAX_VALUE
            sumOfSquares += normalized * normalized
        }

        return sqrt(sumOfSquares / samples.size)
    }

    /**
     * Converts amplitude (0.0 to 1.0) to decibels.
     * Returns -96.0 dB (practical silence) for zero amplitude.
     */
    private fun amplitudeToDecibels(amplitude: Double): Double {
        if (amplitude <= 0.0) return -96.0
        return 20.0 * log10(max(amplitude, 1e-10))
    }

    /**
     * Merges consecutive segments of the same type (silent or non-silent)
     * and filters out segments shorter than the minimum duration.
     */
    private fun mergeConsecutiveSegments(segments: MutableList<AudioSegment>): List<AudioSegment> {
        if (segments.isEmpty()) return emptyList()

        val merged = mutableListOf<AudioSegment>()
        var currentSegment = segments[0]

        for (i in 1 until segments.size) {
            val nextSegment = segments[i]

            if (currentSegment.isSilent == nextSegment.isSilent) {
                // Merge consecutive segments of the same type
                val avgDb = (currentSegment.averageAmplitudeDb + nextSegment.averageAmplitudeDb) / 2.0
                currentSegment = AudioSegment(
                    startTimeMs = currentSegment.startTimeMs,
                    endTimeMs = nextSegment.endTimeMs,
                    isSilent = currentSegment.isSilent,
                    averageAmplitudeDb = avgDb
                )
            } else {
                // Different type, save current and start new
                if (currentSegment.durationMs >= minSegmentDurationMs) {
                    merged.add(currentSegment)
                }
                currentSegment = nextSegment
            }
        }

        // Add the last segment
        if (currentSegment.durationMs >= minSegmentDurationMs) {
            merged.add(currentSegment)
        }

        return merged
    }

    /**
     * Exception thrown when an audio format is not supported.
     */
    class UnsupportedAudioFormatException(
        message: String,
        cause: Throwable? = null
    ) : Exception(message, cause)

    /**
     * Exception thrown when audio analysis fails.
     */
    class AudioAnalysisException(
        message: String,
        cause: Throwable? = null
    ) : Exception(message, cause)
}
