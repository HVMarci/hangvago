# ViewModel Quick Reference Guide

## Quick Start

### 1. Get the ViewModel in your Composable
```kotlin
@Composable
fun MyScreen(viewModel: MainViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Use uiState to render UI
}
```

### 2. Common Operations

#### Select Audio File
```kotlin
viewModel.selectAudioFile(uri)
```

#### Start Analysis
```kotlin
viewModel.startAnalysis()
```

#### Toggle Segment Keep/Delete
```kotlin
viewModel.toggleSegmentStatus(index)
```

#### Export Trimmed Audio
```kotlin
viewModel.exportTrimmedAudio()
```

#### Update Settings
```kotlin
viewModel.updateSilenceThreshold(-40.0)
```

#### Reset Everything
```kotlin
viewModel.resetState()
```

## State Checks

### Quick Boolean Checks
```kotlin
uiState.hasAudioFile              // Is a file selected?
uiState.canReviewSegments         // Can user review segments?
uiState.canExport                 // Can user export?
uiState.isOperationInProgress     // Is analysis or export running?
```

### Counts and Statistics
```kotlin
uiState.keptSegmentCount          // Number of segments to keep
uiState.deletedSegmentCount       // Number of segments to delete
uiState.keptDurationMs            // Total duration to keep (ms)
uiState.deletedDurationMs         // Total duration to delete (ms)
```

## Progress State Checks

### Analysis Progress
```kotlin
when (uiState.analysisProgress) {
    is AnalysisProgress.NotStarted -> { /* Show start button */ }
    is AnalysisProgress.InProgress -> { /* Show progress */ }
    is AnalysisProgress.Completed -> { /* Show results */ }
    is AnalysisProgress.Failed -> { /* Show error */ }
}
```

### Export Progress
```kotlin
when (uiState.exportProgress) {
    is ExportProgress.NotStarted -> { /* Show export button */ }
    is ExportProgress.InProgress -> { /* Show progress */ }
    is ExportProgress.Completed -> { /* Show success */ }
    is ExportProgress.Failed -> { /* Show error */ }
}
```

### Playback State
```kotlin
when (uiState.playbackState) {
    is PlaybackState.Idle -> { /* No audio loaded */ }
    is PlaybackState.Ready -> { /* Ready to play */ }
    is PlaybackState.Playing -> { /* Currently playing */ }
    is PlaybackState.Paused -> { /* Paused */ }
    is PlaybackState.Error -> { /* Playback error */ }
}
```

## Common UI Patterns

### File Info Display
```kotlin
uiState.selectedAudioFile?.let { file ->
    Text("File: ${file.fileName}")
    Text("Size: ${file.formattedFileSize}")
    Text("Duration: ${file.formattedDuration}")
}
```

### Progress Indicator
```kotlin
val progress = uiState.analysisProgress
if (progress is AnalysisProgress.InProgress) {
    LinearProgressIndicator(progress.progressPercent / 100f)
    Text(progress.currentStage)
}
```

### Segment List
```kotlin
LazyColumn {
    itemsIndexed(uiState.segments) { index, segment ->
        SegmentRow(
            segment = segment,
            onClick = { viewModel.toggleSegmentStatus(index) }
        )
    }
}
```

### Error Handling
```kotlin
LaunchedEffect(uiState.errorMessage) {
    uiState.errorMessage?.let { error ->
        snackbarHostState.showSnackbar(error)
        viewModel.clearError()
    }
}
```

### Button Enable States
```kotlin
// Analyze button
Button(
    onClick = { viewModel.startAnalysis() },
    enabled = uiState.hasAudioFile &&
              !uiState.isOperationInProgress
)

// Export button
Button(
    onClick = { viewModel.exportTrimmedAudio() },
    enabled = uiState.canExport
)
```

## All ViewModel Methods

### File Operations
- `selectAudioFile(uri: Uri)`
- `onFileSelected(uri: Uri)` (alias)

### Analysis Operations
- `startAnalysis()`
- `analyzeAudio()` (alias)
- `cancelAnalysis()`
- `reanalyzeWithNewThreshold()`

### Segment Operations
- `toggleSegmentStatus(index: Int)`
- `toggleSegment(index: Int)` (alias)
- `deleteAllSilentSegments()`
- `keepAllSegments()`

### Export Operations
- `exportTrimmedAudio(outputFileName: String? = null)`
- `cancelExport()`

### Playback Operations
- `playSegment(segmentIndex: Int)`
- `stopPlayback()`
- `togglePlayPause()`
- `seek(positionMs: Long)`
- `updatePlaybackState(newPlaybackState: PlaybackState)`

### Settings
- `updateSilenceThreshold(thresholdDb: Double)`

### State Management
- `clearError()`
- `resetState()`
- `reset()` (alias)

## State Object Properties

### MainUiState
```kotlin
data class MainUiState(
    val selectedAudioFile: AudioFileInfo?,
    val segments: List<SegmentState>,
    val analysisProgress: AnalysisProgress,
    val exportProgress: ExportProgress,
    val playbackState: PlaybackState,
    val silenceThresholdDb: Double,
    val errorMessage: String?
)
```

### AudioFileInfo
```kotlin
data class AudioFileInfo(
    val uri: Uri,
    val fileName: String,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val mimeType: String
)
```

### SegmentState
```kotlin
data class SegmentState(
    val segment: AudioSegment,
    val isKept: Boolean
)
```

## Typical User Flow

```kotlin
// 1. User selects file
viewModel.selectAudioFile(uri)

// 2. User starts analysis
viewModel.startAnalysis()

// 3. User reviews segments
uiState.segments.forEachIndexed { index, segment ->
    if (shouldToggle) {
        viewModel.toggleSegmentStatus(index)
    }
}

// 4. User exports
viewModel.exportTrimmedAudio()

// 5. Show result
when (val export = uiState.exportProgress) {
    is ExportProgress.Completed -> {
        showSuccess(export.outputUri, export.savedBytes)
    }
    else -> {}
}
```

## Testing Quick Reference

```kotlin
@Test
fun `test name`() = runTest {
    // Given
    val viewModel = MainViewModel(application)

    // When
    viewModel.someAction()
    advanceUntilIdle()

    // Then
    val state = viewModel.uiState.value
    assertEquals(expected, state.property)
}
```

## Common Values

### Silence Threshold Range
- Valid range: `-96.0` to `0.0` dB
- Default: `-40.0` dB
- Quieter threshold: `-50.0` dB (more sensitive)
- Louder threshold: `-30.0` dB (less sensitive)

### File Formats Supported
- MP3 (`audio/mpeg`)
- M4A/AAC (`audio/mp4`, `audio/aac`)
- WAV (`audio/wav`, `audio/x-wav`)
- OGG (`audio/ogg`)
- FLAC (`audio/flac`)
- 3GP (`audio/3gpp`)
- AMR (`audio/amr`)

## Tips

1. **Always check state before actions**
   ```kotlin
   if (uiState.hasAudioFile) {
       viewModel.startAnalysis()
   }
   ```

2. **Use computed properties**
   ```kotlin
   Button(enabled = uiState.canExport) { }
   // Instead of manually checking conditions
   ```

3. **Handle errors gracefully**
   ```kotlin
   LaunchedEffect(uiState.errorMessage) {
       uiState.errorMessage?.let {
           showError(it)
           viewModel.clearError()
       }
   }
   ```

4. **Cancel operations when leaving screen**
   ```kotlin
   DisposableEffect(Unit) {
       onDispose {
           viewModel.cancelAnalysis()
           viewModel.cancelExport()
       }
   }
   ```

5. **Observe with lifecycle awareness**
   ```kotlin
   val uiState by viewModel.uiState.collectAsStateWithLifecycle()
   // Not just collectAsState()
   ```
