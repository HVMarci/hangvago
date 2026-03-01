package com.hangvago.organrecorder.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hangvago.organrecorder.audio.AudioPlayerManager
import com.hangvago.organrecorder.audio.AudioPlaybackItem
import com.hangvago.organrecorder.audio.PlaybackState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel for managing audio playback in the Organ Recorder app.
 *
 * This ViewModel handles the lifecycle of the AudioPlayerManager and provides
 * a clean interface for the UI to interact with audio playback. It properly
 * manages the player's lifecycle to prevent memory leaks.
 *
 * Usage example:
 * ```
 * class AudioPlayerActivity : ComponentActivity() {
 *     private val viewModel: AudioPlayerViewModel by viewModels()
 *
 *     override fun onCreate(savedInstanceState: Bundle?) {
 *         super.onCreate(savedInstanceState)
 *         setContent {
 *             val playbackState by viewModel.playbackState.collectAsState()
 *
 *             PlaybackControls(
 *                 playbackState = playbackState,
 *                 onPlayPauseClick = { viewModel.togglePlayPause() },
 *                 onPreviousClick = { viewModel.playPrevious() },
 *                 onNextClick = { viewModel.playNext() },
 *                 onSeek = { position -> viewModel.seekTo(position) }
 *             )
 *         }
 *
 *         // Load segments
 *         viewModel.loadSegments(listOf(
 *             AudioPlaybackItem("file:///path/to/audio1.mp3", "Recording 1"),
 *             AudioPlaybackItem("file:///path/to/audio2.mp3", "Recording 2")
 *         ))
 *     }
 * }
 * ```
 */
class AudioPlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val audioPlayerManager = AudioPlayerManager(application.applicationContext)

    /**
     * StateFlow exposing the current playback state to the UI.
     */
    val playbackState: StateFlow<PlaybackState> = audioPlayerManager.playbackState

    init {
        // Initialize the player when the ViewModel is created
        audioPlayerManager.initialize()
    }

    /**
     * Loads audio segments into the player.
     *
     * @param segments List of audio segments to load
     */
    fun loadSegments(segments: List<AudioPlaybackItem>) {
        audioPlayerManager.loadSegments(segments)
    }

    /**
     * Plays a specific segment by index.
     *
     * @param index Zero-based index of the segment to play
     */
    fun playSegment(index: Int) {
        audioPlayerManager.playSegment(index)
    }

    /**
     * Toggles between play and pause states.
     */
    fun togglePlayPause() {
        audioPlayerManager.togglePlayPause()
    }

    /**
     * Plays the next segment in the list.
     */
    fun playNext() {
        audioPlayerManager.playNextSegment()
    }

    /**
     * Plays the previous segment in the list.
     */
    fun playPrevious() {
        audioPlayerManager.playPreviousSegment()
    }

    /**
     * Seeks to a specific position in the current segment.
     *
     * @param positionMs Position in milliseconds
     */
    fun seekTo(positionMs: Long) {
        audioPlayerManager.seekTo(positionMs)
    }

    /**
     * Pauses playback.
     */
    fun pause() {
        audioPlayerManager.pause()
    }

    /**
     * Starts or resumes playback.
     */
    fun play() {
        audioPlayerManager.play()
    }

    /**
     * Releases the audio player when the ViewModel is cleared.
     * This prevents memory leaks and ensures proper cleanup.
     */
    override fun onCleared() {
        super.onCleared()
        audioPlayerManager.release()
    }
}
