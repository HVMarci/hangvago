package com.hangvago.organrecorder.ui.state

import androidx.compose.runtime.Immutable

/**
 * Represents the status of a waveform segment.
 */
enum class SegmentStatus {
    /** Segment is marked to be kept in the final recording */
    KEEP,
    /** Segment is marked to be deleted from the final recording */
    DELETE
}

/**
 * Represents a segment of the waveform with a specific status.
 *
 * @property startIndex Start index in the waveform samples array
 * @property endIndex End index in the waveform samples array (exclusive)
 * @property status Current status of this segment (keep or delete)
 */
@Immutable
data class WaveformSegment(
    val startIndex: Int,
    val endIndex: Int,
    val status: SegmentStatus = SegmentStatus.KEEP
) {
    /**
     * Returns the number of samples in this segment.
     */
    val length: Int get() = endIndex - startIndex

    /**
     * Checks if the given sample index is within this segment.
     *
     * @param index Sample index to check
     * @return true if the index is within this segment's range
     */
    fun contains(index: Int): Boolean = index in startIndex until endIndex

    /**
     * Creates a copy of this segment with toggled status.
     *
     * @return New segment with opposite status
     */
    fun toggleStatus(): WaveformSegment = copy(
        status = if (status == SegmentStatus.KEEP) SegmentStatus.DELETE else SegmentStatus.KEEP
    )
}

/**
 * Represents the complete state of the waveform visualization.
 *
 * @property samples Normalized amplitude values (0.0 to 1.0) for each sample point
 * @property segments List of segments with their keep/delete status
 * @property playbackPosition Current playback position as a fraction (0.0 to 1.0)
 * @property durationMs Total duration of the audio in milliseconds
 * @property isLoading Whether waveform data is currently being loaded
 * @property error Error message if waveform generation failed
 */
@Immutable
data class WaveformState(
    val samples: List<Float> = emptyList(),
    val segments: List<WaveformSegment> = emptyList(),
    val playbackPosition: Float = 0f,
    val durationMs: Long = 0L,
    val isLoading: Boolean = false,
    val error: String? = null
) {
    /**
     * Returns the segment at the given sample index, or null if not found.
     *
     * @param sampleIndex Index of the sample
     * @return WaveformSegment containing this index, or null
     */
    fun getSegmentAt(sampleIndex: Int): WaveformSegment? {
        return segments.find { it.contains(sampleIndex) }
    }

    /**
     * Returns the status of the sample at the given index.
     *
     * @param sampleIndex Index of the sample
     * @return SegmentStatus of the segment containing this sample, or KEEP if not found
     */
    fun getStatusAt(sampleIndex: Int): SegmentStatus {
        return getSegmentAt(sampleIndex)?.status ?: SegmentStatus.KEEP
    }

    /**
     * Creates a new state with the segment at the given index toggled.
     *
     * @param sampleIndex Index of a sample within the segment to toggle
     * @return New WaveformState with the segment toggled, or same state if segment not found
     */
    fun toggleSegmentAt(sampleIndex: Int): WaveformState {
        val segmentIndex = segments.indexOfFirst { it.contains(sampleIndex) }
        if (segmentIndex < 0) return this

        val newSegments = segments.toMutableList()
        newSegments[segmentIndex] = newSegments[segmentIndex].toggleStatus()

        return copy(segments = newSegments)
    }

    /**
     * Creates a new state with all segments set to the given status.
     *
     * @param status Status to set for all segments
     * @return New WaveformState with all segments updated
     */
    fun setAllSegments(status: SegmentStatus): WaveformState {
        val newSegments = segments.map { it.copy(status = status) }
        return copy(segments = newSegments)
    }

    /**
     * Creates a new state with updated playback position.
     *
     * @param position New playback position (0.0 to 1.0)
     * @return New WaveformState with updated playback position
     */
    fun updatePlaybackPosition(position: Float): WaveformState {
        return copy(playbackPosition = position.coerceIn(0f, 1f))
    }

    companion object {
        /**
         * Creates a WaveformState with a single segment covering all samples.
         *
         * @param samples Amplitude samples
         * @param durationMs Duration in milliseconds
         * @param initialStatus Initial status for the segment (default: KEEP)
         * @return New WaveformState
         */
        fun create(
            samples: List<Float>,
            durationMs: Long,
            initialStatus: SegmentStatus = SegmentStatus.KEEP
        ): WaveformState {
            val segment = if (samples.isNotEmpty()) {
                listOf(WaveformSegment(0, samples.size, initialStatus))
            } else {
                emptyList()
            }

            return WaveformState(
                samples = samples,
                segments = segment,
                durationMs = durationMs,
                isLoading = false
            )
        }

        /**
         * Creates a loading state.
         */
        fun loading(): WaveformState = WaveformState(isLoading = true)

        /**
         * Creates an error state.
         *
         * @param message Error message
         */
        fun error(message: String): WaveformState = WaveformState(error = message)
    }
}
