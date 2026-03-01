# UI Layer - ViewModel and State Management

This directory contains the UI layer implementation for the Organ Recorder app, following the MVVM (Model-View-ViewModel) architecture pattern with reactive StateFlow-based state management.

## Architecture Overview

The UI layer is structured around a single, immutable state object (`MainUiState`) that serves as the single source of truth for the entire application UI. State updates flow unidirectionally from the ViewModel to the UI, ensuring predictable and testable behavior.

```
┌─────────────────┐
│   Compose UI    │
│   (View Layer)  │
└────────┬────────┘
         │ observes StateFlow
         ▼
┌─────────────────┐
│  MainViewModel  │
│  (ViewModel)    │
└────────┬────────┘
         │ coordinates
         ▼
┌─────────────────────────────────┐
│  Domain Layer                   │
│  - AudioAnalyzer                │
│  - AudioPlayerManager           │
│  - AudioTrimmer                 │
│  - FileManager                  │
└─────────────────────────────────┘
```

## Key Components

### MainViewModel

The central coordinator that:
- Manages application state through `MainUiState`
- Coordinates between audio analysis, playback, and file management components
- Handles all business logic and state mutations
- Exposes a single `StateFlow<MainUiState>` for the UI to observe
- Manages coroutine lifecycles for async operations
- Provides comprehensive error handling

**Key Methods:**
- `selectAudioFile(uri: Uri)` - Select and validate an audio file
- `startAnalysis()` - Begin audio analysis to detect segments
- `toggleSegmentStatus(index: Int)` - Toggle segment keep/delete status
- `exportTrimmedAudio(outputFileName: String?)` - Export the trimmed audio
- `updateSilenceThreshold(thresholdDb: Double)` - Update threshold setting
- `cancelAnalysis()` / `cancelExport()` - Cancel ongoing operations
- `resetState()` - Reset the entire application state

### MainUiState

The single, immutable state object containing:
- `selectedAudioFile: AudioFileInfo?` - Currently selected audio file metadata
- `segments: List<SegmentState>` - Audio segments with keep/delete status
- `analysisProgress: AnalysisProgress` - Current analysis state
- `exportProgress: ExportProgress` - Current export state
- `playbackState: PlaybackState` - Current audio playback state
- `silenceThresholdDb: Double` - Silence detection threshold
- `errorMessage: String?` - Current error message if any

The state object includes computed properties for UI convenience:
- `hasAudioFile: Boolean`
- `keptSegmentCount: Int`
- `deletedSegmentCount: Int`
- `keptDurationMs: Long`
- `deletedDurationMs: Long`
- `canReviewSegments: Boolean`
- `canExport: Boolean`
- `isOperationInProgress: Boolean`

## State Classes

All state classes are located in the `state/` subdirectory:

### AudioFileInfo
Represents selected audio file metadata including:
- URI, filename, size, duration, MIME type
- Computed properties: `formattedFileSize`, `formattedDuration`

### SegmentState
Wraps an `AudioSegment` with UI-specific keep/delete status:
- `segment: AudioSegment` - The underlying audio segment
- `isKept: Boolean` - Whether to keep (true) or delete (false) this segment
- Method: `toggleKeepStatus()` - Returns a copy with toggled status

### AnalysisProgress (Sealed Class)
Represents the audio analysis state:
- `NotStarted` - No analysis in progress
- `InProgress(progressPercent, currentStage)` - Analysis running
- `Completed(segmentCount, silentSegmentCount)` - Analysis finished
- `Failed(errorMessage)` - Analysis failed

### ExportProgress (Sealed Class)
Represents the export/trimming operation state:
- `NotStarted` - No export in progress
- `InProgress(progressPercent, currentStage)` - Export running
- `Completed(outputUri, savedBytes)` - Export finished
- `Failed(errorMessage)` - Export failed

### PlaybackState (Sealed Class)
Represents audio playback state:
- `Idle` - No audio loaded
- `Ready(currentPositionMs, durationMs)` - Audio ready to play
- `Playing(currentPositionMs, durationMs)` - Audio playing
- `Paused(currentPositionMs, durationMs)` - Audio paused
- `Error(errorMessage)` - Playback error

## Usage Example

### In a Composable

```kotlin
@Composable
fun MainScreen(viewModel: MainViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column {
        // File selection
        if (uiState.selectedAudioFile == null) {
            FilePickerButton(
                onFileSelected = { uri -> viewModel.selectAudioFile(uri) }
            )
        } else {
            AudioFileInfo(audioFile = uiState.selectedAudioFile)
        }

        // Analysis
        when (val progress = uiState.analysisProgress) {
            is AnalysisProgress.NotStarted -> {
                Button(
                    onClick = { viewModel.startAnalysis() },
                    enabled = uiState.hasAudioFile
                ) {
                    Text("Analyze Audio")
                }
            }
            is AnalysisProgress.InProgress -> {
                LinearProgressIndicator(progress = progress.progressPercent / 100f)
                Text(progress.currentStage)
            }
            is AnalysisProgress.Completed -> {
                Text("Found ${progress.segmentCount} segments")
                SegmentsList(
                    segments = uiState.segments,
                    onToggleSegment = { index -> viewModel.toggleSegmentStatus(index) }
                )
            }
            is AnalysisProgress.Failed -> {
                ErrorMessage(progress.errorMessage)
            }
        }

        // Export
        Button(
            onClick = { viewModel.exportTrimmedAudio() },
            enabled = uiState.canExport
        ) {
            Text("Export Trimmed Audio")
        }

        // Error handling
        uiState.errorMessage?.let { error ->
            Snackbar(
                message = error,
                onDismiss = { viewModel.clearError() }
            )
        }
    }
}
```

### Testing Example

```kotlin
@Test
fun `selecting audio file updates state correctly`() = runTest {
    val viewModel = MainViewModel(application)
    val testUri = Uri.parse("content://test/audio.mp3")

    viewModel.selectAudioFile(testUri)
    advanceUntilIdle()

    val state = viewModel.uiState.value
    assertNotNull(state.selectedAudioFile)
    assertEquals("audio.mp3", state.selectedAudioFile?.fileName)
}

@Test
fun `toggling segment status updates segments list`() = runTest {
    val viewModel = MainViewModel(application)
    // ... setup state with segments ...

    viewModel.toggleSegmentStatus(0)

    val state = viewModel.uiState.value
    assertTrue(state.segments[0].isKept != initialState)
}
```

## State Management Principles

1. **Single Source of Truth**: All UI state lives in `MainUiState`
2. **Immutability**: State objects are immutable data classes
3. **Unidirectional Data Flow**: State flows from ViewModel → UI, events flow from UI → ViewModel
4. **Reactive Updates**: UI observes StateFlow and automatically re-renders on changes
5. **Predictable State Changes**: All mutations happen through well-defined ViewModel methods
6. **Error Handling**: Errors are part of the state and handled declaratively

## Best Practices

1. **Never mutate state directly** - Always use `_uiState.update { ... }`
2. **Keep state flat** - Avoid deep nesting in state objects
3. **Make state observable** - Use StateFlow for reactive updates
4. **Handle errors gracefully** - Include error states in your sealed classes
5. **Cancel operations properly** - Use Job tracking for cancellable operations
6. **Test state transformations** - Write unit tests for all state mutations
7. **Use computed properties** - Add convenience properties to state classes for UI logic

## Dependencies

The ViewModel coordinates these domain layer components:
- **AudioAnalyzer** - Analyzes audio files to detect silent segments
- **AudioTrimmer** - Trims and exports audio files
- **FileManager** - Handles file I/O and metadata reading
- **AudioPlayerManager** - Manages audio playback (to be integrated)

## Future Enhancements

Potential improvements to consider:
- Dependency injection (Hilt/Koin) for better testability
- Repository pattern for data layer abstraction
- Use cases for complex business logic
- Saved state handling for process death
- Undo/redo functionality for segment changes
- Multi-file batch processing
