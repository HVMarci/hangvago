package com.hangvago.organrecorder.audio

/**
 * AUDIO PLAYER COMPONENTS - USAGE GUIDE
 * ======================================
 *
 * This file provides comprehensive documentation for the audio player components
 * in the Organ Recorder Android app.
 *
 * ## Overview
 *
 * The audio player system consists of three main components:
 * 1. AudioPlayerManager - Core playback logic using Media3 ExoPlayer
 * 2. PlaybackControls - UI component for playback control
 * 3. AudioPlayerViewModel - ViewModel for lifecycle management
 *
 * ## Quick Start
 *
 * ```kotlin
 * // In your Activity or Fragment
 * class MyActivity : ComponentActivity() {
 *     private val viewModel: AudioPlayerViewModel by viewModels()
 *
 *     override fun onCreate(savedInstanceState: Bundle?) {
 *         super.onCreate(savedInstanceState)
 *
 *         // Load audio segments
 *         val segments = listOf(
 *             AudioSegment("file:///path/to/audio1.mp3", "Recording 1"),
 *             AudioSegment("file:///path/to/audio2.mp3", "Recording 2")
 *         )
 *         viewModel.loadSegments(segments)
 *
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
 *     }
 * }
 * ```
 *
 * ## AudioPlayerManager
 *
 * The core class that manages audio playback using Media3 ExoPlayer.
 *
 * ### Features:
 * - Play/pause audio
 * - Seek to specific positions
 * - Play individual segments from a list
 * - Track current playback position and duration
 * - Auto-advance to next segment when current ends
 * - Smart previous (restart if >3s into track, else go to previous)
 * - Progress updates every 100ms while playing
 * - All state exposed via StateFlow
 *
 * ### Basic Usage:
 *
 * ```kotlin
 * // Initialize
 * val audioPlayerManager = AudioPlayerManager(context)
 * audioPlayerManager.initialize()
 *
 * // Load segments
 * val segments = listOf(
 *     AudioSegment("file:///path/to/audio1.mp3", "Recording 1"),
 *     AudioSegment("file:///path/to/audio2.mp3", "Recording 2")
 * )
 * audioPlayerManager.loadSegments(segments)
 *
 * // Play first segment
 * audioPlayerManager.playSegment(0)
 *
 * // Control playback
 * audioPlayerManager.togglePlayPause()
 * audioPlayerManager.playNextSegment()
 * audioPlayerManager.playPreviousSegment()
 * audioPlayerManager.seekTo(5000L) // Seek to 5 seconds
 *
 * // Observe state
 * audioPlayerManager.playbackState.collect { state ->
 *     println("Playing: ${state.isPlaying}")
 *     println("Position: ${state.currentPosition}ms / ${state.duration}ms")
 *     println("Segment: ${state.currentSegmentIndex + 1}/${state.totalSegments}")
 * }
 *
 * // Clean up
 * audioPlayerManager.release()
 * ```
 *
 * ## PlaybackState
 *
 * Data class representing the current playback state.
 *
 * ### Properties:
 * - `isPlaying: Boolean` - Whether audio is currently playing
 * - `currentPosition: Long` - Current playback position in milliseconds
 * - `duration: Long` - Total duration of current segment in milliseconds
 * - `currentSegmentIndex: Int` - Index of the currently playing segment
 * - `currentSegmentName: String` - Name of the currently playing segment
 * - `totalSegments: Int` - Total number of segments loaded
 * - `progress: Float` - Computed property: playback progress as fraction (0.0-1.0)
 *
 * ## AudioSegment
 *
 * Data class representing an audio file or recording segment.
 *
 * ### Properties:
 * - `uri: String` - URI pointing to the audio file (e.g., "file:///path/to/audio.mp3")
 * - `name: String` - Display name for the segment
 * - `durationMs: Long?` - Optional pre-calculated duration in milliseconds
 *
 * ### Example:
 *
 * ```kotlin
 * val segment = AudioSegment(
 *     uri = "file:///storage/emulated/0/Music/recording.mp3",
 *     name = "Recording 2024-03-01 10:30",
 *     durationMs = 125000L // 2 minutes 5 seconds
 * )
 * ```
 *
 * ## PlaybackControls Composable
 *
 * Material 3 Composable providing complete playback control UI.
 *
 * ### Features:
 * - Play/pause toggle button (filled, primary color)
 * - Previous/next segment buttons (disabled when not applicable)
 * - Interactive seek bar with real-time position display
 * - Time labels showing current position and total duration
 * - Segment name with counter (e.g., "Recording Name • 2/5")
 * - Proper Material 3 theming and elevation
 *
 * ### Usage:
 *
 * ```kotlin
 * @Composable
 * fun MyScreen(viewModel: AudioPlayerViewModel) {
 *     val playbackState by viewModel.playbackState.collectAsState()
 *
 *     PlaybackControls(
 *         playbackState = playbackState,
 *         onPlayPauseClick = { viewModel.togglePlayPause() },
 *         onPreviousClick = { viewModel.playPrevious() },
 *         onNextClick = { viewModel.playNext() },
 *         onSeek = { position -> viewModel.seekTo(position) }
 *     )
 * }
 * ```
 *
 * ## AudioPlayerViewModel
 *
 * ViewModel that manages AudioPlayerManager lifecycle and provides
 * a clean interface for UI interaction.
 *
 * ### Benefits:
 * - Automatic lifecycle management (no manual release needed)
 * - Survives configuration changes
 * - Clean separation of concerns
 * - Easy testing
 *
 * ### Usage:
 *
 * ```kotlin
 * class MyActivity : ComponentActivity() {
 *     private val viewModel: AudioPlayerViewModel by viewModels()
 *
 *     override fun onCreate(savedInstanceState: Bundle?) {
 *         super.onCreate(savedInstanceState)
 *
 *         // Load segments
 *         viewModel.loadSegments(segments)
 *
 *         setContent {
 *             val playbackState by viewModel.playbackState.collectAsState()
 *             // Use playbackState in your UI
 *         }
 *     }
 * }
 * ```
 *
 * ## Complete Example: Audio Preview Screen
 *
 * See `AudioPreviewScreen.kt` for a complete implementation showing:
 * - List of audio segments with play/delete buttons
 * - Current playing indicator
 * - Integrated playback controls at bottom
 * - Proper Material 3 design
 *
 * ## Supported Audio Formats
 *
 * ExoPlayer supports all common Android audio formats:
 * - MP3, AAC, FLAC, WAV, OGG Vorbis, Opus, AMR, and more
 *
 * ## Lifecycle Management
 *
 * ### With ViewModel (Recommended):
 * - Automatic initialization and cleanup
 * - Player released when ViewModel is cleared
 * - No manual management needed
 *
 * ### Manual Management:
 * ```kotlin
 * // In onCreate or onStart
 * audioPlayerManager.initialize()
 *
 * // In onDestroy or onStop
 * audioPlayerManager.release()
 * ```
 *
 * ## Thread Safety
 *
 * - All player operations run on Main thread
 * - StateFlow updates are thread-safe
 * - Safe to collect playbackState from any coroutine context
 *
 * ## Performance
 *
 * - Progress updates: 100ms intervals while playing
 * - Updates stop automatically when paused
 * - Minimal memory footprint when not in use
 * - Player released properly to free resources
 *
 * ## Error Handling
 *
 * The player gracefully handles:
 * - Invalid segment indices (operations become no-ops)
 * - Missing media files (ExoPlayer error callbacks)
 * - Lifecycle transitions (proper cleanup)
 *
 * ## Testing
 *
 * ### Unit Testing:
 * ```kotlin
 * @Test
 * fun testPlaybackState() {
 *     val state = PlaybackState(
 *         currentPosition = 45000L,
 *         duration = 180000L
 *     )
 *     assertEquals(0.25f, state.progress, 0.01f)
 * }
 * ```
 *
 * ### UI Testing:
 * Preview composables are included for design-time testing:
 * - `PlaybackControlsPreview`
 * - `PlaybackControlsPausedPreview`
 * - `PlaybackControlsLongDurationPreview`
 *
 * ## Integration with File System
 *
 * ### Using File URIs:
 * ```kotlin
 * val file = File(context.filesDir, "recording.mp3")
 * val segment = AudioSegment(
 *     uri = file.toURI().toString(),
 *     name = "My Recording"
 * )
 * ```
 *
 * ### Using Content URIs:
 * ```kotlin
 * val contentUri = "content://media/external/audio/media/12345"
 * val segment = AudioSegment(
 *     uri = contentUri,
 *     name = "External Recording"
 * )
 * ```
 *
 * ## Dependencies
 *
 * Required in build.gradle.kts (already included):
 * ```kotlin
 * implementation("androidx.media3:media3-exoplayer:1.2.0")
 * implementation("androidx.media3:media3-ui:1.2.0")
 * implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
 * implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
 * ```
 *
 * ## Best Practices
 *
 * 1. Always use ViewModel for lifecycle management
 * 2. Load segments before starting playback
 * 3. Observe playbackState for UI updates
 * 4. Use formatDuration() helper for displaying times
 * 5. Test with various audio formats and durations
 * 6. Handle permission requests for external storage
 * 7. Consider showing loading state while preparing media
 *
 * ## Common Patterns
 *
 * ### Preview Before Delete:
 * ```kotlin
 * // Load segments
 * viewModel.loadSegments(recordingsToDelete)
 *
 * // Let user preview
 * AudioPreviewScreen(
 *     viewModel = viewModel,
 *     segments = recordingsToDelete,
 *     onDeleteSegment = { segment ->
 *         // Delete the file
 *         deleteRecording(segment)
 *         // Reload remaining segments
 *         viewModel.loadSegments(updatedSegments)
 *     }
 * )
 * ```
 *
 * ### Auto-play First Segment:
 * ```kotlin
 * viewModel.loadSegments(segments)
 * viewModel.playSegment(0)
 * ```
 *
 * ### Pause on Screen Exit:
 * ```kotlin
 * DisposableEffect(Unit) {
 *     onDispose {
 *         viewModel.pause()
 *     }
 * }
 * ```
 */

// This file is for documentation purposes only
// See the actual implementation files:
// - AudioPlayerManager.kt
// - PlaybackControls.kt
// - AudioPlayerViewModel.kt
// - AudioPreviewScreen.kt
