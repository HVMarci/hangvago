# ViewModel Layer Implementation - Complete Guide

## Overview

This document provides a comprehensive overview of the ViewModel layer and state management implementation for the Organ Recorder Android app. The implementation follows modern Android development best practices using MVVM architecture with StateFlow-based reactive state management.

## Implementation Summary

### What Was Created

#### 1. Core ViewModel (`MainViewModel.kt`)
The central coordinator for the entire application, managing:
- Audio file selection and validation
- Audio analysis orchestration
- Segment management (keep/delete status)
- Export operations coordination
- Settings management (silence threshold)
- Error handling and user feedback
- Lifecycle management of async operations

**Key Features:**
- Single `StateFlow<MainUiState>` as the single source of truth
- Coroutine-based async operations with proper cancellation
- Comprehensive error handling with user-friendly messages
- Computed properties for UI convenience
- Clean separation between UI state and business logic

**Location:** `C:\Users\horva\Coding\hangvago\app\src\main\java\com\hangvago\organrecorder\ui\MainViewModel.kt`

#### 2. State Classes (in `ui/state/` directory)

##### MainUiState.kt
The primary state container holding all application state:
- Selected audio file information
- List of audio segments with keep/delete status
- Analysis progress state
- Export progress state
- Playback state
- Settings (silence threshold)
- Error messages

Includes computed properties:
- `hasAudioFile`, `canReviewSegments`, `canExport`
- `keptSegmentCount`, `deletedSegmentCount`
- `keptDurationMs`, `deletedDurationMs`
- `isOperationInProgress`

##### AudioFileInfo.kt
Represents selected audio file metadata:
- URI, filename, size, duration, MIME type
- Formatted display strings for size and duration

##### SegmentState.kt
Wraps audio segments with UI-specific state:
- Underlying `AudioSegment` data
- `isKept` boolean for keep/delete status
- `toggleKeepStatus()` method for state mutation

##### AnalysisProgress.kt (Sealed Class)
Represents audio analysis state machine:
- `NotStarted` - Initial state
- `InProgress(progressPercent, currentStage)` - Active analysis
- `Completed(segmentCount, silentSegmentCount)` - Success
- `Failed(errorMessage)` - Error state

##### ExportProgress.kt (Sealed Class)
Represents export/trimming operation state:
- `NotStarted` - Initial state
- `InProgress(progressPercent, currentStage)` - Active export
- `Completed(outputUri, savedBytes)` - Success with results
- `Failed(errorMessage)` - Error state

##### PlaybackState.kt (Sealed Class)
Represents audio playback state:
- `Idle` - No audio loaded
- `Ready(currentPositionMs, durationMs)` - Ready to play
- `Playing(currentPositionMs, durationMs)` - Active playback
- `Paused(pausedAtMs, durationMs)` - Paused
- `Error(errorMessage)` - Playback error

### Architecture Decisions

#### 1. Single State Object Pattern
All UI state is consolidated in `MainUiState` rather than multiple separate StateFlows. This:
- Ensures atomic state updates
- Simplifies testing
- Prevents state inconsistencies
- Makes debugging easier

#### 2. Sealed Classes for Progress States
Using sealed classes for progress tracking (Analysis, Export, Playback) provides:
- Compile-time exhaustive when() checking
- Type-safe state transitions
- Clear state machine semantics
- Better error handling

#### 3. Immutable Data Classes
All state objects are immutable, ensuring:
- Thread safety
- Predictable state updates
- Easy time-travel debugging
- Simple equality checks

#### 4. Unidirectional Data Flow
```
User Action → ViewModel Method → State Update → UI Re-render
```

This pattern ensures:
- Predictable state changes
- Easy debugging
- Testable logic
- Clear separation of concerns

## Integration with Domain Layer

The ViewModel coordinates these existing components:

### AudioAnalyzer
- Location: `audio/AudioAnalyzer.kt`
- Purpose: Analyzes audio files to detect silent/non-silent segments
- Integration: Called in `startAnalysis()` method
- Error Handling: Catches `UnsupportedAudioFormatException` and `AudioAnalysisException`

### AudioTrimmer
- Location: `audio/AudioTrimmer.kt`
- Purpose: Trims audio files by removing unwanted segments
- Integration: Called in `exportTrimmedAudio()` method
- Progress Tracking: Supports progress callbacks for UI updates

### FileManager
- Location: `storage/FileManager.kt`
- Purpose: Handles file I/O, metadata reading, validation
- Integration: Used in `selectAudioFile()` for validation and metadata
- Validation: Checks MIME types and file accessibility

### AudioPlayerManager (Future Integration)
- Location: `audio/AudioPlayerManager.kt`
- Purpose: Manages audio playback
- Current Status: Placeholder methods in ViewModel
- Future Work: Full integration needed for segment preview

## Usage Patterns

### Basic File Selection Flow
```kotlin
val viewModel: MainViewModel = viewModel()
val uiState by viewModel.uiState.collectAsStateWithLifecycle()

// Select file
FilePicker { uri ->
    viewModel.selectAudioFile(uri)
}

// Display file info
uiState.selectedAudioFile?.let { fileInfo ->
    Text("File: ${fileInfo.fileName}")
    Text("Size: ${fileInfo.formattedFileSize}")
    Text("Duration: ${fileInfo.formattedDuration}")
}
```

### Analysis Flow
```kotlin
// Start analysis
Button(
    onClick = { viewModel.startAnalysis() },
    enabled = uiState.hasAudioFile && !uiState.isOperationInProgress
) {
    Text("Analyze")
}

// Show progress
when (val progress = uiState.analysisProgress) {
    is AnalysisProgress.InProgress -> {
        LinearProgressIndicator(progress.progressPercent / 100f)
        Text(progress.currentStage)
    }
    is AnalysisProgress.Completed -> {
        Text("Found ${progress.segmentCount} segments")
    }
    is AnalysisProgress.Failed -> {
        ErrorMessage(progress.errorMessage)
    }
    else -> {}
}
```

### Segment Management
```kotlin
// Display segments
LazyColumn {
    itemsIndexed(uiState.segments) { index, segment ->
        SegmentCard(
            segment = segment,
            onClick = { viewModel.toggleSegmentStatus(index) }
        )
    }
}

// Bulk operations
Row {
    Button(onClick = { viewModel.deleteAllSilentSegments() }) {
        Text("Delete Silent")
    }
    Button(onClick = { viewModel.keepAllSegments() }) {
        Text("Keep All")
    }
}
```

### Export Flow
```kotlin
// Export button
Button(
    onClick = { viewModel.exportTrimmedAudio() },
    enabled = uiState.canExport
) {
    Text("Export")
}

// Show export result
when (val export = uiState.exportProgress) {
    is ExportProgress.Completed -> {
        Text("Saved ${formatBytes(export.savedBytes)}")
        Text("Location: ${export.outputUri}")
    }
    else -> {}
}
```

### Error Handling
```kotlin
// Display errors with Snackbar
val snackbarHostState = remember { SnackbarHostState() }

LaunchedEffect(uiState.errorMessage) {
    uiState.errorMessage?.let { error ->
        snackbarHostState.showSnackbar(error)
        viewModel.clearError()
    }
}
```

## Testing Strategy

### Unit Tests
See `MainViewModelTest.kt` for comprehensive test examples covering:

1. **State Transitions**
   - File selection updates state correctly
   - Analysis progress transitions properly
   - Export completes successfully

2. **Error Handling**
   - Invalid files show appropriate errors
   - Failed operations update error state
   - Error messages can be cleared

3. **Computed Properties**
   - `canExport` requires analysis and kept segments
   - Segment counts calculated correctly
   - Duration calculations accurate

4. **Lifecycle Management**
   - Operations cancelled on ViewModel destruction
   - State reset clears all data properly

### Testing Best Practices
```kotlin
@OptIn(ExperimentalCoroutinesApi::class)
@Test
fun `selecting audio file updates state correctly`() = runTest {
    // Given
    val testUri = Uri.parse("content://test/audio.mp3")

    // When
    viewModel.selectAudioFile(testUri)
    advanceUntilIdle()

    // Then
    val state = viewModel.uiState.value
    assertNotNull(state.selectedAudioFile)
    assertEquals("audio.mp3", state.selectedAudioFile?.fileName)
}
```

## File Structure

```
ui/
├── MainViewModel.kt                  # Main ViewModel implementation
├── ViewModelUsageExample.kt         # Composable usage examples
├── README.md                         # UI layer documentation
├── VIEWMODEL_IMPLEMENTATION.md      # This file
├── state/
│   ├── MainUiState.kt               # Primary state container
│   ├── AudioFileInfo.kt             # File metadata state
│   ├── SegmentState.kt              # Segment UI state
│   ├── AnalysisProgress.kt          # Analysis progress state
│   ├── ExportProgress.kt            # Export progress state
│   └── PlaybackState.kt             # Playback state
└── components/
    └── [UI components]

test/java/.../ui/
└── MainViewModelTest.kt             # ViewModel unit tests
```

## Dependencies

### Gradle Dependencies (already in build.gradle.kts)
```kotlin
// Core Android
implementation("androidx.core:core-ktx:1.12.0")
implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")

// ViewModel
implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")

// Coroutines
implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

// Testing
testImplementation("junit:junit:4.13.2")
testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")
```

## Future Enhancements

### Recommended Improvements

1. **Dependency Injection**
   ```kotlin
   @HiltViewModel
   class MainViewModel @Inject constructor(
       private val fileManager: FileManager,
       private val audioAnalyzer: AudioAnalyzer,
       private val audioTrimmer: AudioTrimmer,
       private val audioPlayerManager: AudioPlayerManager
   ) : ViewModel()
   ```

2. **Repository Pattern**
   - Abstract data layer behind repository interface
   - Easier to test with mock repositories
   - Better separation of concerns

3. **Use Cases**
   - Extract complex business logic into use cases
   - Single Responsibility Principle
   - Reusable across multiple ViewModels

4. **Saved State Handling**
   ```kotlin
   class MainViewModel(
       private val savedStateHandle: SavedStateHandle
   ) : ViewModel() {
       val uiState = savedStateHandle.getStateFlow(
           key = "ui_state",
           initialValue = MainUiState()
       )
   }
   ```

5. **Undo/Redo**
   - Stack-based undo for segment changes
   - Time-travel debugging capability
   - User-friendly error recovery

6. **Batch Processing**
   - Support multiple file processing
   - Queue management
   - Background processing

## Common Pitfalls to Avoid

### ❌ Don't: Mutate state directly
```kotlin
// BAD
_uiState.value.segments[0].isKept = true
```

### ✅ Do: Use update function
```kotlin
// GOOD
_uiState.update { state ->
    val updatedSegments = state.segments.toMutableList()
    updatedSegments[0] = updatedSegments[0].copy(isKept = true)
    state.copy(segments = updatedSegments)
}
```

### ❌ Don't: Create multiple StateFlows for related state
```kotlin
// BAD
val selectedFile = MutableStateFlow<AudioFileInfo?>(null)
val segments = MutableStateFlow<List<SegmentState>>(emptyList())
val analysisProgress = MutableStateFlow<AnalysisProgress>(NotStarted)
```

### ✅ Do: Use single state object
```kotlin
// GOOD
val uiState = MutableStateFlow(MainUiState())
```

### ❌ Don't: Forget to cancel jobs
```kotlin
// BAD
viewModelScope.launch {
    // Long-running operation without cancellation handling
}
```

### ✅ Do: Track and cancel properly
```kotlin
// GOOD
private var analysisJob: Job? = null

fun startAnalysis() {
    analysisJob?.cancel()
    analysisJob = viewModelScope.launch {
        try {
            // Operation
        } catch (e: CancellationException) {
            // Handle cancellation
        }
    }
}

override fun onCleared() {
    analysisJob?.cancel()
}
```

## Support and Documentation

- **README.md**: High-level UI layer overview
- **ViewModelUsageExample.kt**: Complete Composable integration example
- **MainViewModelTest.kt**: Comprehensive testing examples
- **VIEWMODEL_IMPLEMENTATION.md**: This detailed implementation guide

## Contact

For questions or issues with the ViewModel implementation, refer to:
1. Code comments in `MainViewModel.kt`
2. Usage examples in `ViewModelUsageExample.kt`
3. Test cases in `MainViewModelTest.kt`
4. Android documentation: https://developer.android.com/topic/libraries/architecture/viewmodel
