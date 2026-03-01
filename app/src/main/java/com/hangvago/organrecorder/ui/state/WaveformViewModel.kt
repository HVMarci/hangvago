package com.hangvago.organrecorder.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hangvago.organrecorder.audio.WaveformGenerator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * ViewModel for managing waveform visualization state.
 *
 * This ViewModel demonstrates how to integrate the WaveformGenerator
 * with the WaveformView composable. It handles loading waveform data
 * asynchronously and managing segment states.
 *
 * Usage example:
 * ```
 * class MyActivity : ComponentActivity() {
 *     private val viewModel: WaveformViewModel by viewModels()
 *
 *     override fun onCreate(savedInstanceState: Bundle?) {
 *         super.onCreate(savedInstanceState)
 *         setContent {
 *             val state by viewModel.waveformState.collectAsState()
 *             WaveformView(
 *                 state = state,
 *                 onSegmentTap = { index -> viewModel.toggleSegmentAt(index) }
 *             )
 *         }
 *     }
 * }
 * ```
 */
class WaveformViewModel : ViewModel() {

    private val waveformGenerator = WaveformGenerator()

    private val _waveformState = MutableStateFlow(WaveformState())
    val waveformState: StateFlow<WaveformState> = _waveformState.asStateFlow()

    private val _loadingProgress = MutableStateFlow(0f)
    val loadingProgress: StateFlow<Float> = _loadingProgress.asStateFlow()

    /**
     * Loads waveform data from an audio file.
     *
     * This method runs asynchronously and updates the state with either
     * the generated waveform data or an error message.
     *
     * @param audioFile The audio file to visualize
     * @param targetSamples Number of samples to generate (default: 1000)
     */
    fun loadWaveform(audioFile: File, targetSamples: Int = 1000) {
        viewModelScope.launch {
            try {
                _waveformState.value = WaveformState.loading()
                _loadingProgress.value = 0f

                val waveformData = waveformGenerator.generateWaveform(
                    audioFile = audioFile,
                    targetSamples = targetSamples,
                    onProgress = { progress ->
                        _loadingProgress.value = progress
                    }
                )

                val state = WaveformState.create(
                    samples = waveformData.samples,
                    durationMs = waveformData.durationMs,
                    initialStatus = SegmentStatus.KEEP
                )

                _waveformState.value = state
            } catch (e: Exception) {
                _waveformState.value = WaveformState.error(
                    e.message ?: "Unknown error occurred"
                )
            }
        }
    }

    /**
     * Toggles the status of the segment at the given sample index.
     *
     * @param sampleIndex Index of the sample within the segment to toggle
     */
    fun toggleSegmentAt(sampleIndex: Int) {
        _waveformState.value = _waveformState.value.toggleSegmentAt(sampleIndex)
    }

    /**
     * Updates the playback position.
     *
     * @param position Playback position as a fraction (0.0 to 1.0)
     */
    fun updatePlaybackPosition(position: Float) {
        _waveformState.value = _waveformState.value.updatePlaybackPosition(position)
    }

    /**
     * Updates the playback position based on time in milliseconds.
     *
     * @param currentTimeMs Current playback time in milliseconds
     */
    fun updatePlaybackTime(currentTimeMs: Long) {
        val duration = _waveformState.value.durationMs
        if (duration > 0) {
            val position = (currentTimeMs.toFloat() / duration).coerceIn(0f, 1f)
            updatePlaybackPosition(position)
        }
    }

    /**
     * Sets all segments to the specified status.
     *
     * @param status Status to set for all segments
     */
    fun setAllSegments(status: SegmentStatus) {
        _waveformState.value = _waveformState.value.setAllSegments(status)
    }

    /**
     * Marks all segments as KEEP.
     */
    fun keepAll() = setAllSegments(SegmentStatus.KEEP)

    /**
     * Marks all segments as DELETE.
     */
    fun deleteAll() = setAllSegments(SegmentStatus.DELETE)

    /**
     * Creates custom segments for the waveform.
     *
     * This allows you to define specific segments programmatically,
     * for example based on silence detection or other audio analysis.
     *
     * @param segments List of custom segments
     */
    fun setCustomSegments(segments: List<WaveformSegment>) {
        val currentState = _waveformState.value
        _waveformState.value = currentState.copy(segments = segments)
    }

    /**
     * Splits the waveform into equal segments.
     *
     * Useful for creating initial segments that users can then
     * mark as keep or delete individually.
     *
     * @param numberOfSegments Number of segments to create
     */
    fun createEqualSegments(numberOfSegments: Int) {
        val currentState = _waveformState.value
        if (currentState.samples.isEmpty() || numberOfSegments <= 0) return

        val samplesPerSegment = currentState.samples.size / numberOfSegments
        val segments = mutableListOf<WaveformSegment>()

        for (i in 0 until numberOfSegments) {
            val startIndex = i * samplesPerSegment
            val endIndex = if (i == numberOfSegments - 1) {
                currentState.samples.size
            } else {
                (i + 1) * samplesPerSegment
            }

            segments.add(
                WaveformSegment(
                    startIndex = startIndex,
                    endIndex = endIndex,
                    status = SegmentStatus.KEEP
                )
            )
        }

        _waveformState.value = currentState.copy(segments = segments)
    }

    /**
     * Gets the total duration of segments marked as KEEP.
     *
     * @return Duration in milliseconds
     */
    fun getKeptDuration(): Long {
        val state = _waveformState.value
        val totalSamples = state.samples.size
        if (totalSamples == 0) return 0L

        val keptSamples = state.segments
            .filter { it.status == SegmentStatus.KEEP }
            .sumOf { it.length }

        return (keptSamples.toFloat() / totalSamples * state.durationMs).toLong()
    }

    /**
     * Gets the total duration of segments marked as DELETE.
     *
     * @return Duration in milliseconds
     */
    fun getDeletedDuration(): Long {
        val state = _waveformState.value
        return state.durationMs - getKeptDuration()
    }

    /**
     * Gets the indices of all segments marked as KEEP.
     *
     * This can be used to extract the corresponding audio segments
     * for creating the final edited recording.
     *
     * @return List of pairs (startIndex, endIndex) for KEEP segments
     */
    fun getKeptSegmentIndices(): List<Pair<Int, Int>> {
        return _waveformState.value.segments
            .filter { it.status == SegmentStatus.KEEP }
            .map { it.startIndex to it.endIndex }
    }

    /**
     * Converts sample indices to time ranges in milliseconds.
     *
     * @param sampleIndices List of (startIndex, endIndex) pairs
     * @return List of (startTimeMs, endTimeMs) pairs
     */
    fun sampleIndicesToTimeRanges(
        sampleIndices: List<Pair<Int, Int>>
    ): List<Pair<Long, Long>> {
        val state = _waveformState.value
        val totalSamples = state.samples.size
        if (totalSamples == 0) return emptyList()

        return sampleIndices.map { (startIdx, endIdx) ->
            val startTimeMs = (startIdx.toFloat() / totalSamples * state.durationMs).toLong()
            val endTimeMs = (endIdx.toFloat() / totalSamples * state.durationMs).toLong()
            startTimeMs to endTimeMs
        }
    }

    /**
     * Resets the waveform state to initial values.
     */
    fun reset() {
        _waveformState.value = WaveformState()
        _loadingProgress.value = 0f
    }
}
