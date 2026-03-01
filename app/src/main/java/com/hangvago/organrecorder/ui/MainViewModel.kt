package com.hangvago.organrecorder.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hangvago.organrecorder.audio.AudioAnalyzer
import com.hangvago.organrecorder.audio.AudioSegment
import com.hangvago.organrecorder.audio.AudioTrimmer
import com.hangvago.organrecorder.storage.FileManager
import com.hangvago.organrecorder.ui.state.AnalysisProgress
import com.hangvago.organrecorder.ui.state.AudioFileInfo
import com.hangvago.organrecorder.ui.state.ExportProgress
import com.hangvago.organrecorder.ui.state.MainUiState
import com.hangvago.organrecorder.ui.state.PlaybackState
import com.hangvago.organrecorder.ui.state.SegmentState
import com.hangvago.organrecorder.ui.state.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.pow

/**
 * Main ViewModel for the Organ Recorder application.
 *
 * This ViewModel follows the MVVM architecture pattern and serves as the single source
 * of truth for UI state. It coordinates between the audio analysis, playback, and file
 * management components, exposing a reactive StateFlow-based API for the UI layer.
 *
 * Key responsibilities:
 * - Managing audio file selection and metadata
 * - Coordinating audio analysis to detect silent segments
 * - Managing segment keep/delete states
 * - Handling audio playback state
 * - Coordinating audio export/trimming operations
 * - Managing application settings (silence threshold)
 * - Comprehensive error handling and user feedback
 *
 * All state mutations happen through well-defined action methods, ensuring
 * predictable state updates and easy testing.
 *
 * @param application The application context for Android-specific operations
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {

    // Dependencies - these would ideally be injected via dependency injection
    private val fileManager = FileManager(application)
    private val audioAnalyzer = AudioAnalyzer()
    private val audioTrimmer = AudioTrimmer(application)

    // Internal mutable state
    private val _uiState = MutableStateFlow(MainUiState())

    /**
     * The main UI state exposed to the view layer.
     * This is the single source of truth for all UI rendering.
     *
     * Note: This is mapped to UiState sealed class for MainScreen.kt compatibility.
     */
    val uiState: StateFlow<UiState> = _uiState.map { mainState ->
        convertToUiState(mainState)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Initial)

    /**
     * The raw MainUiState for components that need the full state.
     */
    val mainUiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    /**
     * Silence threshold as a Float for MainScreen.kt compatibility.
     */
    val silenceThreshold: StateFlow<Float> = _uiState.map { it.silenceThresholdDb.toFloat() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, -40f)

    // Job tracking for cancellable operations
    private var analysisJob: Job? = null
    private var exportJob: Job? = null

    /**
     * Selects an audio file for processing.
     *
     * This method:
     * 1. Validates the file URI
     * 2. Reads file metadata (name, size, duration, format)
     * 3. Updates the UI state with file information
     * 4. Resets any previous analysis or export state
     *
     * @param uri The URI of the selected audio file
     */
    fun selectAudioFile(uri: Uri) {
        viewModelScope.launch {
            try {
                // Clear any error state
                _uiState.update { it.copy(errorMessage = null) }

                // Validate the file
                if (!fileManager.isValidAudioFile(uri)) {
                    _uiState.update {
                        it.copy(
                            errorMessage = "Unsupported audio format. Please select a valid audio file."
                        )
                    }
                    return@launch
                }

                // Read file metadata
                val metadata = fileManager.readAudioFileMetadata(uri)
                if (metadata == null) {
                    _uiState.update {
                        it.copy(
                            errorMessage = "Failed to read audio file. Please check file permissions."
                        )
                    }
                    return@launch
                }

                // Create AudioFileInfo from metadata
                val audioFileInfo = AudioFileInfo(
                    uri = metadata.uri,
                    fileName = metadata.displayName,
                    fileSizeBytes = metadata.size,
                    durationMs = metadata.duration ?: 0L,
                    mimeType = metadata.mimeType ?: "audio/*"
                )

                // Update state with new file, clearing previous analysis
                _uiState.update {
                    it.copy(
                        selectedAudioFile = audioFileInfo,
                        segments = emptyList(),
                        analysisProgress = AnalysisProgress.NotStarted,
                        exportProgress = ExportProgress.NotStarted,
                        playbackState = PlaybackState.Idle,
                        errorMessage = null
                    )
                }
            } catch (e: Exception) {
                handleError("Error selecting audio file", e)
            }
        }
    }

    /**
     * Starts the audio analysis process to detect silent and non-silent segments.
     *
     * This method:
     * 1. Validates that a file is selected
     * 2. Cancels any ongoing analysis
     * 3. Converts the URI to a file path for analysis
     * 4. Runs the analysis with progress updates
     * 5. Updates the UI state with detected segments
     *
     * The analysis runs asynchronously and reports progress through the UI state.
     * Users can cancel the operation at any time.
     */
    fun startAnalysis() {
        val selectedFile = _uiState.value.selectedAudioFile
        if (selectedFile == null) {
            _uiState.update {
                it.copy(errorMessage = "Please select an audio file first")
            }
            return
        }

        // Cancel any ongoing analysis
        analysisJob?.cancel()

        analysisJob = viewModelScope.launch {
            try {
                // Update state to show analysis starting
                _uiState.update {
                    it.copy(
                        analysisProgress = AnalysisProgress.InProgress(
                            progressPercent = 0,
                            currentStage = "Preparing analysis..."
                        ),
                        errorMessage = null
                    )
                }

                // Convert URI to file path
                // Note: For content:// URIs, we need to copy to cache first
                val audioFile = uriToFile(selectedFile.uri)

                // Update progress
                _uiState.update {
                    it.copy(
                        analysisProgress = AnalysisProgress.InProgress(
                            progressPercent = 10,
                            currentStage = "Analyzing audio segments..."
                        )
                    )
                }

                // Perform the analysis
                val segments = audioAnalyzer.analyzeFile(audioFile)

                // Convert to SegmentState objects
                val segmentStates = segments.map { segment ->
                    SegmentState(
                        segment = segment,
                        isKept = !segment.isSilent // Keep non-silent, delete silent by default
                    )
                }

                // Count silent segments
                val silentCount = segments.count { it.isSilent }

                // Update state with results
                _uiState.update {
                    it.copy(
                        segments = segmentStates,
                        analysisProgress = AnalysisProgress.Completed(
                            segmentCount = segments.size,
                            silentSegmentCount = silentCount
                        ),
                        errorMessage = null
                    )
                }

                // Clean up temporary file if created
                if (audioFile.absolutePath.contains(getApplication<Application>().cacheDir.absolutePath)) {
                    audioFile.delete()
                }
            } catch (e: CancellationException) {
                // Analysis was cancelled, reset state
                _uiState.update {
                    it.copy(
                        analysisProgress = AnalysisProgress.NotStarted
                    )
                }
            } catch (e: AudioAnalyzer.UnsupportedAudioFormatException) {
                _uiState.update {
                    it.copy(
                        analysisProgress = AnalysisProgress.Failed(
                            errorMessage = "Unsupported audio format: ${e.message}"
                        )
                    )
                }
            } catch (e: AudioAnalyzer.AudioAnalysisException) {
                _uiState.update {
                    it.copy(
                        analysisProgress = AnalysisProgress.Failed(
                            errorMessage = "Analysis failed: ${e.message}"
                        )
                    )
                }
            } catch (e: Exception) {
                handleError("Analysis failed", e)
                _uiState.update {
                    it.copy(
                        analysisProgress = AnalysisProgress.Failed(
                            errorMessage = e.message ?: "Unknown error during analysis"
                        )
                    )
                }
            }
        }
    }

    /**
     * Toggles the keep/delete status of a segment at the specified index.
     *
     * This allows users to manually override the automatic silence detection
     * by marking silent segments to keep or non-silent segments to delete.
     *
     * @param index The index of the segment to toggle (0-based)
     */
    fun toggleSegmentStatus(index: Int) {
        if (index < 0 || index >= _uiState.value.segments.size) {
            return
        }

        _uiState.update { state ->
            val updatedSegments = state.segments.toMutableList()
            updatedSegments[index] = updatedSegments[index].toggleKeepStatus()
            state.copy(segments = updatedSegments)
        }
    }

    /**
     * Marks all silent segments for deletion.
     *
     * This is a convenience method to quickly revert to the default
     * analysis results after manual adjustments.
     */
    fun deleteAllSilentSegments() {
        _uiState.update { state ->
            val updatedSegments = state.segments.map { segmentState ->
                if (segmentState.isSilent) {
                    segmentState.copy(isKept = false)
                } else {
                    segmentState
                }
            }
            state.copy(segments = updatedSegments)
        }
    }

    /**
     * Marks all segments for keeping (no deletion).
     *
     * This is useful if the user wants to cancel all deletions and
     * keep the entire audio file.
     */
    fun keepAllSegments() {
        _uiState.update { state ->
            val updatedSegments = state.segments.map { it.copy(isKept = true) }
            state.copy(segments = updatedSegments)
        }
    }

    /**
     * Exports the trimmed audio file by removing segments marked for deletion.
     *
     * This method:
     * 1. Validates that analysis is complete and segments are ready
     * 2. Prepares the list of segments to keep
     * 3. Runs the audio trimming operation with progress updates
     * 4. Saves the result to storage
     * 5. Reports the storage space saved
     *
     * The export operation is cancellable and reports progress through the UI state.
     *
     * @param outputFileName Optional custom name for the output file. If null, generates a timestamped name.
     */
    fun exportTrimmedAudio(outputFileName: String? = null) {
        val selectedFile = _uiState.value.selectedAudioFile
        if (selectedFile == null) {
            _uiState.update {
                it.copy(errorMessage = "No audio file selected")
            }
            return
        }

        if (_uiState.value.segments.isEmpty()) {
            _uiState.update {
                it.copy(errorMessage = "Please analyze the audio file first")
            }
            return
        }

        // Cancel any ongoing export
        exportJob?.cancel()

        exportJob = viewModelScope.launch {
            try {
                // Update state to show export starting
                _uiState.update {
                    it.copy(
                        exportProgress = ExportProgress.InProgress(
                            progressPercent = 0,
                            currentStage = "Preparing export..."
                        ),
                        errorMessage = null
                    )
                }

                // Get segments to keep
                val segmentsToKeep = _uiState.value.segments
                    .filter { it.isKept }
                    .map { it.segment }

                if (segmentsToKeep.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            exportProgress = ExportProgress.Failed(
                                errorMessage = "No segments selected to keep. Please select at least one segment."
                            )
                        )
                    }
                    return@launch
                }

                // Generate output filename
                val fileName = outputFileName
                    ?: fileManager.generateTimestampedFilename("organ_recording_trimmed")

                // Perform the trimming operation
                val result = audioTrimmer.trimAudio(
                    inputUri = selectedFile.uri,
                    segmentsToKeep = segmentsToKeep,
                    outputFileName = "$fileName.m4a",
                    onProgress = { progress ->
                        _uiState.update {
                            it.copy(
                                exportProgress = ExportProgress.InProgress(
                                    progressPercent = (progress * 100).toInt(),
                                    currentStage = "Trimming audio... ${(progress * 100).toInt()}%"
                                )
                            )
                        }
                    }
                )

                // Update state with success
                _uiState.update {
                    it.copy(
                        exportProgress = ExportProgress.Completed(
                            outputUri = result.outputUri,
                            savedBytes = result.spaceSaved
                        ),
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                // Export was cancelled
                _uiState.update {
                    it.copy(
                        exportProgress = ExportProgress.NotStarted
                    )
                }
            } catch (e: Exception) {
                handleError("Export failed", e)
                _uiState.update {
                    it.copy(
                        exportProgress = ExportProgress.Failed(
                            errorMessage = e.message ?: "Unknown error during export"
                        )
                    )
                }
            }
        }
    }

    /**
     * Updates the silence threshold setting.
     *
     * This affects future analysis operations. Existing analysis results
     * are not automatically re-calculated.
     *
     * @param thresholdDb The new silence threshold in decibels (typically negative, e.g., -40.0)
     */
    fun updateSilenceThreshold(thresholdDb: Double) {
        // Validate threshold is in reasonable range
        val validatedThreshold = thresholdDb.coerceIn(-96.0, 0.0)

        _uiState.update {
            it.copy(silenceThresholdDb = validatedThreshold)
        }
    }

    /**
     * Updates the silence threshold (Float overload for MainScreen.kt compatibility).
     */
    fun updateSilenceThreshold(thresholdDb: Float) {
        updateSilenceThreshold(thresholdDb.toDouble())
    }

    /**
     * Re-analyzes the current audio file with the updated silence threshold.
     *
     * This is a convenience method that applies the new threshold and
     * immediately starts a new analysis.
     */
    fun reanalyzeWithNewThreshold() {
        startAnalysis()
    }

    /**
     * Updates the playback state.
     *
     * This method is called by the audio player component to update
     * the current playback position and state.
     *
     * @param newPlaybackState The new playback state
     */
    fun updatePlaybackState(newPlaybackState: PlaybackState) {
        _uiState.update {
            it.copy(playbackState = newPlaybackState)
        }
    }

    /**
     * Plays a specific audio segment for preview.
     *
     * @param segmentIndex The index of the segment to play
     */
    fun playSegment(segmentIndex: Int) {
        if (segmentIndex < 0 || segmentIndex >= _uiState.value.segments.size) {
            return
        }

        val selectedFile = _uiState.value.selectedAudioFile ?: return
        val segment = _uiState.value.segments[segmentIndex].segment

        // Update playback state to show which segment is playing
        // Note: Actual audio playback would be handled by AudioPlayerManager
        // This is a placeholder that updates the UI state
        _uiState.update {
            it.copy(
                playbackState = PlaybackState.Playing(
                    currentPositionMs = segment.startTimeMs,
                    durationMs = segment.durationMs
                )
            )
        }
    }

    /**
     * Stops audio playback and resets playback state.
     */
    fun stopPlayback() {
        _uiState.update {
            it.copy(playbackState = PlaybackState.Idle)
        }
    }

    /**
     * Clears any error message from the UI state.
     */
    fun clearError() {
        _uiState.update {
            it.copy(errorMessage = null)
        }
    }

    /**
     * Resets the entire application state.
     *
     * This clears the selected file, segments, and all progress states.
     * Useful for starting over with a new file.
     */
    fun resetState() {
        // Cancel ongoing operations
        analysisJob?.cancel()
        exportJob?.cancel()

        // Reset to initial state
        _uiState.update { MainUiState() }
    }

    /**
     * Cancels the ongoing analysis operation.
     */
    fun cancelAnalysis() {
        analysisJob?.cancel()
        _uiState.update {
            it.copy(analysisProgress = AnalysisProgress.NotStarted)
        }
    }

    /**
     * Cancels the ongoing export operation.
     */
    fun cancelExport() {
        exportJob?.cancel()
        _uiState.update {
            it.copy(exportProgress = ExportProgress.NotStarted)
        }
    }

    /**
     * Converts MainUiState to the simpler UiState sealed class for MainScreen.kt compatibility.
     */
    private fun convertToUiState(mainState: MainUiState): UiState {
        // Check for error first
        if (mainState.errorMessage != null) {
            return UiState.Error(mainState.errorMessage)
        }

        // Check export progress
        return when (val exportProgress = mainState.exportProgress) {
            is ExportProgress.InProgress -> {
                UiState.Exporting(exportProgress.progressPercent / 100f)
            }
            is ExportProgress.Completed -> {
                val savedBytes = exportProgress.savedBytes
                val spaceSaved = formatFileSize(savedBytes)
                val outputPath = exportProgress.outputUri?.path
                UiState.ExportComplete(spaceSaved, outputPath)
            }
            is ExportProgress.Failed -> {
                UiState.Error(exportProgress.errorMessage)
            }
            else -> {
                // Check analysis progress
                when (val analysisProgress = mainState.analysisProgress) {
                    is AnalysisProgress.InProgress -> {
                        UiState.Analyzing(analysisProgress.progressPercent / 100f)
                    }
                    is AnalysisProgress.Completed -> {
                        // Analysis complete, show analyzed state
                        val segments = mainState.segments.map { it.segment }
                        val fileName = mainState.selectedAudioFile?.fileName ?: "Unknown"

                        // Calculate estimated savings
                        val totalDuration = segments.sumOf { it.durationMs }
                        val deletedDuration = mainState.segments
                            .filter { !it.isKept }
                            .sumOf { it.segment.durationMs }

                        val savingsPercent = if (totalDuration > 0) {
                            (deletedDuration.toDouble() / totalDuration * 100).toInt()
                        } else 0

                        val fileSize = mainState.selectedAudioFile?.fileSizeBytes ?: 0L
                        val estimatedSavedBytes = if (totalDuration > 0) {
                            fileSize * deletedDuration / totalDuration
                        } else 0L

                        val estimatedSavings = "$savingsPercent% (${formatFileSize(estimatedSavedBytes)})"

                        val isPlaying = mainState.playbackState is PlaybackState.Playing
                        val currentPosition = when (val playback = mainState.playbackState) {
                            is PlaybackState.Playing -> playback.currentPositionMs
                            is PlaybackState.Paused -> playback.pausedAtMs
                            else -> 0L
                        }

                        UiState.Analyzed(
                            fileName = fileName,
                            segments = segments,
                            estimatedSpaceSavings = estimatedSavings,
                            isPlaying = isPlaying,
                            currentPosition = currentPosition
                        )
                    }
                    is AnalysisProgress.Failed -> {
                        UiState.Error(analysisProgress.errorMessage)
                    }
                    else -> {
                        // Check if file is selected
                        val selectedFile = mainState.selectedAudioFile
                        if (selectedFile != null) {
                            UiState.FileSelected(
                                fileName = selectedFile.fileName,
                                fileSize = formatFileSize(selectedFile.fileSizeBytes)
                            )
                        } else {
                            UiState.Initial
                        }
                    }
                }
            }
        }
    }

    private fun formatFileSize(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB")
        val digitGroups = (kotlin.math.log10(bytes.toDouble()) / kotlin.math.log10(1024.0)).toInt()
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return String.format("%.1f %s", value, units[digitGroups.coerceIn(0, units.size - 1)])
    }

    /**
     * Converts a URI to a File object.
     *
     * For content:// URIs, this copies the file to the app's cache directory.
     * For file:// URIs, this returns a direct File reference.
     *
     * @param uri The URI to convert
     * @return A File object that can be used for analysis
     */
    private suspend fun uriToFile(uri: Uri): File {
        return when (uri.scheme) {
            "file" -> {
                File(uri.path ?: throw IllegalArgumentException("Invalid file URI"))
            }
            "content" -> {
                // Copy to cache directory for analysis
                val context = getApplication<Application>()
                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalArgumentException("Cannot open input stream for URI")

                val cacheFile = File(context.cacheDir, "temp_audio_${System.currentTimeMillis()}")

                inputStream.use { input ->
                    cacheFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }

                cacheFile
            }
            else -> throw IllegalArgumentException("Unsupported URI scheme: ${uri.scheme}")
        }
    }

    /**
     * Handles errors by logging and updating the UI state with an error message.
     *
     * @param message A user-friendly error message
     * @param exception The exception that occurred
     */
    private fun handleError(message: String, exception: Exception) {
        android.util.Log.e(TAG, message, exception)
        _uiState.update {
            it.copy(
                errorMessage = "$message: ${exception.message ?: "Unknown error"}"
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        // Cancel all ongoing operations when ViewModel is destroyed
        analysisJob?.cancel()
        exportJob?.cancel()
    }

    // Compatibility methods for MainScreen.kt

    /**
     * Alias for selectAudioFile() to match MainScreen.kt's expected API.
     */
    fun onFileSelected(uri: Uri) = selectAudioFile(uri)

    /**
     * Alias for startAnalysis() to match MainScreen.kt's expected API.
     */
    fun analyzeAudio() = startAnalysis()

    /**
     * Alias for toggleSegmentStatus() to match MainScreen.kt's expected API.
     */
    fun toggleSegment(index: Int) = toggleSegmentStatus(index)

    /**
     * Toggles play/pause for audio playback.
     */
    fun togglePlayPause() {
        val currentState = _uiState.value.playbackState
        if (currentState is PlaybackState.Playing) {
            stopPlayback()
        } else {
            // Resume playback from current position
            val currentPos = when (currentState) {
                is PlaybackState.Paused -> currentState.pausedAtMs
                else -> 0L
            }
            _uiState.update {
                it.copy(
                    playbackState = PlaybackState.Playing(
                        currentPositionMs = currentPos,
                        durationMs = _uiState.value.selectedAudioFile?.durationMs ?: 0L
                    )
                )
            }
        }
    }

    /**
     * Seeks to a specific position in milliseconds.
     */
    fun seek(positionMs: Long) {
        _uiState.update {
            it.copy(
                playbackState = when (val current = it.playbackState) {
                    is PlaybackState.Playing -> current.copy(currentPositionMs = positionMs)
                    is PlaybackState.Paused -> current.copy(pausedAtMs = positionMs)
                    else -> PlaybackState.Paused(pausedAtMs = positionMs)
                }
            )
        }
    }

    /**
     * Alias for resetState() to match MainScreen.kt's expected API.
     */
    fun reset() = resetState()

    companion object {
        private const val TAG = "MainViewModel"
    }
}
