package com.hangvago.organrecorder.audio

/**
 * Represents a segment of audio with timing information and silence detection.
 *
 * @property startTimeMs The start time of the segment in milliseconds
 * @property endTimeMs The end time of the segment in milliseconds
 * @property isSilent Whether this segment is considered silent based on the threshold
 * @property averageAmplitudeDb The average amplitude of this segment in decibels
 */
data class AudioSegment(
    val startTimeMs: Long,
    val endTimeMs: Long,
    val isSilent: Boolean,
    val averageAmplitudeDb: Double
) {
    /**
     * The duration of this segment in milliseconds.
     */
    val durationMs: Long
        get() = endTimeMs - startTimeMs

    /**
     * Returns true if this segment overlaps with the given time range.
     */
    fun overlaps(startMs: Long, endMs: Long): Boolean {
        return startTimeMs < endMs && endTimeMs > startMs
    }

    /**
     * Returns true if this segment contains the given timestamp.
     */
    fun contains(timeMs: Long): Boolean {
        return timeMs >= startTimeMs && timeMs < endTimeMs
    }
}
