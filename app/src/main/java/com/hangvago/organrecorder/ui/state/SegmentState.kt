package com.hangvago.organrecorder.ui.state

import com.hangvago.organrecorder.audio.AudioSegment

/**
 * UI state for an audio segment, including its keep/delete status.
 *
 * @property segment The underlying audio segment data
 * @property isKept Whether this segment should be kept (true) or deleted (false) in the export.
 *                  Silent segments default to false, non-silent segments default to true.
 */
data class SegmentState(
    val segment: AudioSegment,
    val isKept: Boolean = !segment.isSilent
) {
    /**
     * Returns a copy with the keep status toggled.
     */
    fun toggleKeepStatus(): SegmentState {
        return copy(isKept = !isKept)
    }

    /**
     * Returns the duration of this segment in milliseconds.
     */
    val durationMs: Long
        get() = segment.durationMs

    /**
     * Returns true if this segment is silent.
     */
    val isSilent: Boolean
        get() = segment.isSilent

    /**
     * Returns the start time in milliseconds.
     */
    val startTimeMs: Long
        get() = segment.startTimeMs

    /**
     * Returns the end time in milliseconds.
     */
    val endTimeMs: Long
        get() = segment.endTimeMs
}
