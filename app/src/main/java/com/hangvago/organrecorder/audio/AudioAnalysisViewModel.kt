package com.hangvago.organrecorder.audio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * ViewModel for managing audio analysis operations.
 *
 * This ViewModel demonstrates how to integrate the AudioAnalyzer
 * into an Android app using MVVM architecture with Jetpack Compose.
 */
class AudioAnalysisViewModel : ViewModel() {

    private val _analysisState = MutableStateFlow<AnalysisState>(AnalysisState.Idle)
    val analysisState: StateFlow<AnalysisState> = _analysisState.asStateFlow()

    private val _analysisSummary = MutableStateFlow<AudioAnalysisSummary?>(null)
    val analysisSummary: StateFlow<AudioAnalysisSummary?> = _analysisSummary.asStateFlow()

    /**
     * Analyzes an audio file with the default settings.
     */
    fun analyzeAudioFile(file: File) {
        analyzeAudioFile(file, silenceThresholdDb = AudioAnalyzer.DEFAULT_SILENCE_THRESHOLD_DB)
    }

    /**
     * Analyzes an audio file with a custom silence threshold.
     */
    fun analyzeAudioFile(file: File, silenceThresholdDb: Double) {
        viewModelScope.launch {
            _analysisState.value = AnalysisState.Analyzing(file.name)

            try {
                val analyzer = AudioAnalyzer(silenceThresholdDb = silenceThresholdDb)
                val segments = analyzer.analyzeFile(file)

                val summary = createSummary(segments)
                _analysisSummary.value = summary
                _analysisState.value = AnalysisState.Success(segments, summary)

            } catch (e: AudioAnalyzer.UnsupportedAudioFormatException) {
                _analysisState.value = AnalysisState.Error(
                    ErrorType.UNSUPPORTED_FORMAT,
                    e.message ?: "Unsupported audio format"
                )
            } catch (e: AudioAnalyzer.AudioAnalysisException) {
                _analysisState.value = AnalysisState.Error(
                    ErrorType.ANALYSIS_FAILED,
                    e.message ?: "Audio analysis failed"
                )
            } catch (e: Exception) {
                _analysisState.value = AnalysisState.Error(
                    ErrorType.UNKNOWN,
                    e.message ?: "An unexpected error occurred"
                )
            }
        }
    }

    /**
     * Finds all silent segments in the current analysis.
     */
    fun getSilentSegments(): List<AudioSegment> {
        val state = _analysisState.value
        return if (state is AnalysisState.Success) {
            state.segments.filter { it.isSilent }
        } else {
            emptyList()
        }
    }

    /**
     * Finds all non-silent segments in the current analysis.
     */
    fun getNonSilentSegments(): List<AudioSegment> {
        val state = _analysisState.value
        return if (state is AnalysisState.Success) {
            state.segments.filter { !it.isSilent }
        } else {
            emptyList()
        }
    }

    /**
     * Finds the segment that contains a specific timestamp.
     */
    fun getSegmentAtTime(timeMs: Long): AudioSegment? {
        val state = _analysisState.value
        return if (state is AnalysisState.Success) {
            state.segments.find { it.contains(timeMs) }
        } else {
            null
        }
    }

    /**
     * Checks if a specific time range is mostly silent.
     */
    fun isRangeMostlySilent(startMs: Long, endMs: Long, threshold: Double = 0.8): Boolean {
        val state = _analysisState.value
        if (state !is AnalysisState.Success) return false

        val overlappingSegments = state.segments.filter { it.overlaps(startMs, endMs) }
        if (overlappingSegments.isEmpty()) return false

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
     * Resets the analysis state.
     */
    fun resetAnalysis() {
        _analysisState.value = AnalysisState.Idle
        _analysisSummary.value = null
    }

    /**
     * Creates a summary from the analysis segments.
     */
    private fun createSummary(segments: List<AudioSegment>): AudioAnalysisSummary {
        val silentSegments = segments.filter { it.isSilent }
        val soundSegments = segments.filter { !it.isSilent }

        val silentDuration = silentSegments.sumOf { it.durationMs }
        val soundDuration = soundSegments.sumOf { it.durationMs }
        val totalDuration = silentDuration + soundDuration

        return AudioAnalysisSummary(
            totalDurationMs = totalDuration,
            silentDurationMs = silentDuration,
            soundDurationMs = soundDuration,
            silencePercentage = if (totalDuration > 0) {
                (silentDuration * 100.0) / totalDuration
            } else {
                0.0
            },
            totalSegments = segments.size,
            silentSegments = silentSegments.size,
            soundSegments = soundSegments.size,
            averageSegmentDurationMs = if (segments.isNotEmpty()) {
                totalDuration / segments.size
            } else {
                0L
            },
            longestSilentSegmentMs = silentSegments.maxOfOrNull { it.durationMs } ?: 0L,
            longestSoundSegmentMs = soundSegments.maxOfOrNull { it.durationMs } ?: 0L,
            averageAmplitudeDb = if (segments.isNotEmpty()) {
                segments.sumOf { it.averageAmplitudeDb } / segments.size
            } else {
                -96.0
            }
        )
    }

    /**
     * Represents the current state of audio analysis.
     */
    sealed class AnalysisState {
        object Idle : AnalysisState()

        data class Analyzing(val fileName: String) : AnalysisState()

        data class Success(
            val segments: List<AudioSegment>,
            val summary: AudioAnalysisSummary
        ) : AnalysisState()

        data class Error(
            val errorType: ErrorType,
            val message: String
        ) : AnalysisState()
    }

    /**
     * Types of errors that can occur during analysis.
     */
    enum class ErrorType {
        UNSUPPORTED_FORMAT,
        ANALYSIS_FAILED,
        FILE_NOT_FOUND,
        PERMISSION_DENIED,
        UNKNOWN
    }

    /**
     * Summary of audio analysis results.
     */
    data class AudioAnalysisSummary(
        val totalDurationMs: Long,
        val silentDurationMs: Long,
        val soundDurationMs: Long,
        val silencePercentage: Double,
        val totalSegments: Int,
        val silentSegments: Int,
        val soundSegments: Int,
        val averageSegmentDurationMs: Long,
        val longestSilentSegmentMs: Long,
        val longestSoundSegmentMs: Long,
        val averageAmplitudeDb: Double
    ) {
        /**
         * Formats duration in milliseconds to a readable string (MM:SS).
         */
        fun formatDuration(durationMs: Long): String {
            val totalSeconds = durationMs / 1000
            val minutes = totalSeconds / 60
            val seconds = totalSeconds % 60
            return String.format("%02d:%02d", minutes, seconds)
        }

        /**
         * Returns the total duration formatted as MM:SS.
         */
        val formattedTotalDuration: String
            get() = formatDuration(totalDurationMs)

        /**
         * Returns the silent duration formatted as MM:SS.
         */
        val formattedSilentDuration: String
            get() = formatDuration(silentDurationMs)

        /**
         * Returns the sound duration formatted as MM:SS.
         */
        val formattedSoundDuration: String
            get() = formatDuration(soundDurationMs)

        /**
         * Returns the silence percentage formatted as a string.
         */
        val formattedSilencePercentage: String
            get() = String.format("%.1f%%", silencePercentage)

        /**
         * Returns the average amplitude formatted as a string.
         */
        val formattedAverageAmplitude: String
            get() = String.format("%.1f dB", averageAmplitudeDb)
    }
}
