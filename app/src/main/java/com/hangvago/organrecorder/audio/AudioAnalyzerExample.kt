package com.hangvago.organrecorder.audio

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Example usage of the AudioAnalyzer class.
 *
 * This file demonstrates various ways to use the AudioAnalyzer
 * for silence detection and audio analysis.
 */
object AudioAnalyzerExample {

    /**
     * Basic usage: Analyze an audio file with default settings.
     */
    suspend fun basicUsage(audioFile: File) {
        val analyzer = AudioAnalyzer()

        try {
            val segments = analyzer.analyzeFile(audioFile)

            println("Audio Analysis Results:")
            println("Total segments: ${segments.size}")

            segments.forEachIndexed { index, segment ->
                val type = if (segment.isSilent) "Silent" else "Sound"
                println(
                    "Segment $index: $type from ${segment.startTimeMs}ms to ${segment.endTimeMs}ms " +
                    "(${segment.durationMs}ms) - ${String.format("%.2f", segment.averageAmplitudeDb)} dB"
                )
            }
        } catch (e: AudioAnalyzer.UnsupportedAudioFormatException) {
            println("Error: ${e.message}")
        } catch (e: AudioAnalyzer.AudioAnalysisException) {
            println("Analysis failed: ${e.message}")
        }
    }

    /**
     * Custom threshold: Use a custom silence threshold.
     */
    suspend fun customThreshold(audioFile: File) {
        // More sensitive silence detection (-50dB instead of -40dB)
        val analyzer = AudioAnalyzer(silenceThresholdDb = -50.0)

        val segments = analyzer.analyzeFile(audioFile)
        println("Found ${segments.count { it.isSilent }} silent segments")
    }

    /**
     * Find all non-silent segments (where actual audio content exists).
     */
    suspend fun findNonSilentSegments(audioFile: File): List<AudioSegment> {
        val analyzer = AudioAnalyzer()
        val segments = analyzer.analyzeFile(audioFile)
        return segments.filter { !it.isSilent }
    }

    /**
     * Calculate total silence and sound duration.
     */
    suspend fun calculateDurations(audioFile: File) {
        val analyzer = AudioAnalyzer()
        val segments = analyzer.analyzeFile(audioFile)

        val silenceDuration = segments.filter { it.isSilent }.sumOf { it.durationMs }
        val soundDuration = segments.filter { !it.isSilent }.sumOf { it.durationMs }

        val totalDuration = silenceDuration + soundDuration
        val silencePercentage = (silenceDuration * 100.0) / totalDuration

        println("Total duration: ${totalDuration}ms")
        println("Silence: ${silenceDuration}ms (${String.format("%.2f", silencePercentage)}%)")
        println("Sound: ${soundDuration}ms (${String.format("%.2f", 100 - silencePercentage)}%)")
    }

    /**
     * Find the longest silent segment.
     */
    suspend fun findLongestSilence(audioFile: File): AudioSegment? {
        val analyzer = AudioAnalyzer()
        val segments = analyzer.analyzeFile(audioFile)
        return segments.filter { it.isSilent }.maxByOrNull { it.durationMs }
    }

    /**
     * Find segments that contain a specific timestamp.
     */
    suspend fun findSegmentAtTime(audioFile: File, timeMs: Long): AudioSegment? {
        val analyzer = AudioAnalyzer()
        val segments = analyzer.analyzeFile(audioFile)
        return segments.find { it.contains(timeMs) }
    }

    /**
     * Check if a specific time range is mostly silent.
     */
    suspend fun isRangeMostlySilent(
        audioFile: File,
        startMs: Long,
        endMs: Long,
        threshold: Double = 0.8 // 80% silent
    ): Boolean {
        val analyzer = AudioAnalyzer()
        val segments = analyzer.analyzeFile(audioFile)

        val overlappingSegments = segments.filter { it.overlaps(startMs, endMs) }

        var silentDuration = 0L
        var totalDuration = 0L

        for (segment in overlappingSegments) {
            val overlapStart = maxOf(segment.startTimeMs, startMs)
            val overlapEnd = minOf(segment.endTimeMs, endMs)
            val overlapDuration = overlapEnd - overlapStart

            totalDuration += overlapDuration
            if (segment.isSilent) {
                silentDuration += overlapDuration
            }
        }

        return if (totalDuration > 0) {
            (silentDuration.toDouble() / totalDuration) >= threshold
        } else {
            false
        }
    }

    /**
     * Export segments to a simple text format.
     */
    suspend fun exportSegmentsToText(audioFile: File, outputFile: File) = withContext(Dispatchers.IO) {
        val analyzer = AudioAnalyzer()
        val segments = analyzer.analyzeFile(audioFile)

        outputFile.bufferedWriter().use { writer ->
            writer.write("Audio Analysis Report\n")
            writer.write("File: ${audioFile.name}\n")
            writer.write("Total segments: ${segments.size}\n\n")

            writer.write("Start(ms)\tEnd(ms)\tDuration(ms)\tType\tAmplitude(dB)\n")

            for (segment in segments) {
                writer.write(
                    "${segment.startTimeMs}\t" +
                    "${segment.endTimeMs}\t" +
                    "${segment.durationMs}\t" +
                    "${if (segment.isSilent) "Silent" else "Sound"}\t" +
                    "${String.format("%.2f", segment.averageAmplitudeDb)}\n"
                )
            }
        }
    }

    /**
     * Fine-tuned analyzer for short segments (useful for voice activity detection).
     */
    suspend fun voiceActivityDetection(audioFile: File): List<AudioSegment> {
        val analyzer = AudioAnalyzer(
            silenceThresholdDb = -45.0,    // Slightly more sensitive
            minSegmentDurationMs = 50L,     // Shorter minimum segment
            chunkDurationMs = 100L          // Smaller chunks for finer granularity
        )

        return analyzer.analyzeFile(audioFile).filter { !it.isSilent }
    }

    /**
     * Coarse-grained analyzer for longer content (useful for detecting long pauses).
     */
    suspend fun detectLongPauses(audioFile: File): List<AudioSegment> {
        val analyzer = AudioAnalyzer(
            silenceThresholdDb = -35.0,     // Less sensitive
            minSegmentDurationMs = 500L,    // Longer minimum segment
            chunkDurationMs = 2000L         // Larger chunks
        )

        return analyzer.analyzeFile(audioFile).filter { it.isSilent && it.durationMs > 1000 }
    }

    /**
     * Get a summary of the audio analysis.
     */
    data class AudioSummary(
        val totalDurationMs: Long,
        val silentDurationMs: Long,
        val soundDurationMs: Long,
        val silencePercentage: Double,
        val segmentCount: Int,
        val silentSegmentCount: Int,
        val soundSegmentCount: Int,
        val averageSegmentDurationMs: Long,
        val longestSilentSegmentMs: Long,
        val longestSoundSegmentMs: Long
    )

    suspend fun getAudioSummary(audioFile: File): AudioSummary {
        val analyzer = AudioAnalyzer()
        val segments = analyzer.analyzeFile(audioFile)

        val silentSegments = segments.filter { it.isSilent }
        val soundSegments = segments.filter { !it.isSilent }

        val silentDuration = silentSegments.sumOf { it.durationMs }
        val soundDuration = soundSegments.sumOf { it.durationMs }
        val totalDuration = silentDuration + soundDuration

        return AudioSummary(
            totalDurationMs = totalDuration,
            silentDurationMs = silentDuration,
            soundDurationMs = soundDuration,
            silencePercentage = if (totalDuration > 0) (silentDuration * 100.0) / totalDuration else 0.0,
            segmentCount = segments.size,
            silentSegmentCount = silentSegments.size,
            soundSegmentCount = soundSegments.size,
            averageSegmentDurationMs = if (segments.isNotEmpty()) totalDuration / segments.size else 0,
            longestSilentSegmentMs = silentSegments.maxOfOrNull { it.durationMs } ?: 0,
            longestSoundSegmentMs = soundSegments.maxOfOrNull { it.durationMs } ?: 0
        )
    }
}
