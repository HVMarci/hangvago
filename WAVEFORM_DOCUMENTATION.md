# Waveform Visualization Component

Complete documentation for the waveform visualization feature in the Organ Recorder Android app.

## Overview

The waveform visualization component provides an interactive way to visualize and edit audio recordings. It displays audio amplitude over time and allows users to mark segments as "keep" or "delete" for selective recording editing.

## Features

- **Visual Amplitude Display**: Shows audio amplitude as vertical bars over time
- **Color-Coded Segments**: Green for keep, red for delete
- **Interactive Tap Gestures**: Tap segments to toggle their status
- **Playback Position Indicator**: Blue line showing current playback position
- **Zoom and Pan**: Pinch to zoom and drag to pan for long recordings
- **Smooth Animations**: Animated transitions when segments change state
- **Async Processing**: Waveform generation runs on background threads
- **Progress Reporting**: Real-time progress updates during waveform generation

## Architecture

### Core Components

1. **WaveformGenerator** (`audio/WaveformGenerator.kt`)
   - Extracts PCM data from audio files using MediaCodec
   - Decimates samples for efficient rendering
   - Runs asynchronously with progress callbacks

2. **WaveformState** (`ui/state/WaveformState.kt`)
   - Immutable state container for waveform data
   - Contains samples, segments, playback position
   - Helper methods for segment management

3. **WaveformSegment** (`ui/state/WaveformState.kt`)
   - Represents a segment with start/end indices
   - Contains status (KEEP or DELETE)
   - Provides utility methods for segment operations

4. **WaveformView** (`ui/components/WaveformView.kt`)
   - Composable for rendering the waveform
   - Handles touch input and gesture detection
   - Renders with Jetpack Compose Canvas

5. **WaveformViewModel** (`ui/state/WaveformViewModel.kt`)
   - Manages waveform state and business logic
   - Provides convenient methods for common operations
   - Integrates with WaveformGenerator

## Quick Start

### Basic Usage

```kotlin
@Composable
fun MyScreen() {
    val viewModel: WaveformViewModel = viewModel()
    val waveformState by viewModel.waveformState.collectAsState()

    // Load waveform data
    LaunchedEffect(Unit) {
        val audioFile = File("/path/to/audio.mp3")
        viewModel.loadWaveform(audioFile, targetSamples = 1000)
    }

    // Display waveform
    WaveformView(
        state = waveformState,
        onSegmentTap = { sampleIndex ->
            viewModel.toggleSegmentAt(sampleIndex)
        }
    )
}
```

### With Custom Colors

```kotlin
WaveformView(
    state = waveformState,
    onSegmentTap = { index -> viewModel.toggleSegmentAt(index) },
    keepColor = Color.Green,
    deleteColor = Color.Red,
    playbackIndicatorColor = Color.Blue,
    backgroundColor = Color.Black
)
```

## API Reference

### WaveformGenerator

#### Methods

##### `suspend fun generateWaveform()`
Generates waveform data from an audio file asynchronously.

**Parameters:**
- `audioFile: File` - The audio file to process
- `targetSamples: Int` - Desired number of samples (default: 1000)
- `onProgress: ((Float) -> Unit)?` - Optional progress callback (0.0 to 1.0)

**Returns:** `WaveformData` containing samples, duration, and sample rate

**Example:**
```kotlin
val generator = WaveformGenerator()
val waveformData = generator.generateWaveform(
    audioFile = audioFile,
    targetSamples = 1000,
    onProgress = { progress ->
        println("Loading: ${(progress * 100).toInt()}%")
    }
)
```

##### `fun generateWaveformSync()`
Blocking version for use on background threads.

**Parameters:**
- `audioFile: File` - The audio file to process
- `targetSamples: Int` - Desired number of samples (default: 1000)

**Returns:** `WaveformData`

### WaveformView

#### Parameters

- `state: WaveformState` - Current waveform state
- `onSegmentTap: (Int) -> Unit` - Callback when segment is tapped
- `modifier: Modifier` - Compose modifier
- `height: Dp` - Height of the waveform (default: 120.dp)
- `keepColor: Color` - Color for KEEP segments (default: green)
- `deleteColor: Color` - Color for DELETE segments (default: red)
- `playbackIndicatorColor: Color` - Color for playback line (default: blue)
- `backgroundColor: Color` - Background color (default: transparent)
- `animationSpec: AnimationSpec<Float>` - Animation configuration

### WaveformState

#### Properties

- `samples: List<Float>` - Normalized amplitude values (0.0 to 1.0)
- `segments: List<WaveformSegment>` - List of segments with status
- `playbackPosition: Float` - Current playback position (0.0 to 1.0)
- `durationMs: Long` - Total duration in milliseconds
- `isLoading: Boolean` - Loading state flag
- `error: String?` - Error message if generation failed

#### Methods

##### `fun toggleSegmentAt(sampleIndex: Int): WaveformState`
Toggles the status of the segment at the given index.

##### `fun setAllSegments(status: SegmentStatus): WaveformState`
Sets all segments to the specified status.

##### `fun updatePlaybackPosition(position: Float): WaveformState`
Updates the playback position (0.0 to 1.0).

##### `companion fun create(samples, durationMs, initialStatus): WaveformState`
Factory method to create a new state with a single segment.

### WaveformViewModel

#### Methods

##### `fun loadWaveform(audioFile: File, targetSamples: Int = 1000)`
Loads waveform data from an audio file.

##### `fun toggleSegmentAt(sampleIndex: Int)`
Toggles the segment status at the given index.

##### `fun updatePlaybackPosition(position: Float)`
Updates the playback position (0.0 to 1.0).

##### `fun updatePlaybackTime(currentTimeMs: Long)`
Updates playback position based on time in milliseconds.

##### `fun keepAll()` / `fun deleteAll()`
Sets all segments to KEEP or DELETE status.

##### `fun createEqualSegments(numberOfSegments: Int)`
Splits waveform into equal segments.

##### `fun getKeptDuration(): Long`
Returns total duration of KEEP segments in milliseconds.

##### `fun getKeptSegmentIndices(): List<Pair<Int, Int>>`
Returns (startIndex, endIndex) pairs for all KEEP segments.

##### `fun sampleIndicesToTimeRanges(indices): List<Pair<Long, Long>>`
Converts sample indices to time ranges in milliseconds.

## Usage Examples

### Example 1: Basic Waveform Display

```kotlin
@Composable
fun BasicWaveformExample() {
    val viewModel: WaveformViewModel = viewModel()
    val state by viewModel.waveformState.collectAsState()

    LaunchedEffect(Unit) {
        val audioFile = File("/storage/emulated/0/Music/recording.mp3")
        viewModel.loadWaveform(audioFile, targetSamples = 1000)
    }

    Column {
        if (state.isLoading) {
            CircularProgressIndicator()
        } else {
            WaveformView(
                state = state,
                onSegmentTap = { viewModel.toggleSegmentAt(it) }
            )
        }
    }
}
```

### Example 2: With Playback Integration

```kotlin
@Composable
fun WaveformWithPlayback() {
    val viewModel: WaveformViewModel = viewModel()
    val state by viewModel.waveformState.collectAsState()
    val mediaPlayer = remember { MediaPlayer() }

    // Update playback position periodically
    LaunchedEffect(mediaPlayer) {
        while (true) {
            delay(100) // Update every 100ms
            if (mediaPlayer.isPlaying) {
                val currentMs = mediaPlayer.currentPosition.toLong()
                viewModel.updatePlaybackTime(currentMs)
            }
        }
    }

    Column {
        WaveformView(
            state = state,
            onSegmentTap = { viewModel.toggleSegmentAt(it) }
        )

        Row {
            Button(onClick = { mediaPlayer.start() }) {
                Text("Play")
            }
            Button(onClick = { mediaPlayer.pause() }) {
                Text("Pause")
            }
        }
    }
}
```

### Example 3: Custom Segment Management

```kotlin
@Composable
fun CustomSegmentExample() {
    val viewModel: WaveformViewModel = viewModel()
    val state by viewModel.waveformState.collectAsState()

    Column {
        WaveformView(
            state = state,
            onSegmentTap = { viewModel.toggleSegmentAt(it) }
        )

        // Create custom segments
        Row {
            Button(onClick = { viewModel.createEqualSegments(4) }) {
                Text("4 Segments")
            }
            Button(onClick = { viewModel.createEqualSegments(8) }) {
                Text("8 Segments")
            }
        }

        // Show segment info
        Text("Kept duration: ${viewModel.getKeptDuration() / 1000}s")
        Text("Deleted duration: ${viewModel.getDeletedDuration() / 1000}s")
    }
}
```

### Example 4: Processing Audio Segments

```kotlin
suspend fun processAudioSegments(
    viewModel: WaveformViewModel,
    sourceFile: File,
    outputFile: File
) {
    // Get the segments to keep
    val keptIndices = viewModel.getKeptSegmentIndices()
    val timeRanges = viewModel.sampleIndicesToTimeRanges(keptIndices)

    // Use MediaCodec/MediaMuxer to extract and concatenate segments
    val extractor = MediaExtractor()
    val muxer = MediaMuxer(outputFile.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

    try {
        extractor.setDataSource(sourceFile.path)
        // ... extract and mux the time ranges ...
        // This is a simplified example - actual implementation would be more complex

    } finally {
        extractor.release()
        muxer.release()
    }
}
```

## Performance Considerations

### Sample Count
- **Short recordings (< 1 minute)**: 500-1000 samples
- **Medium recordings (1-5 minutes)**: 1000-2000 samples
- **Long recordings (> 5 minutes)**: 2000-5000 samples

More samples provide better visual detail but may impact rendering performance on lower-end devices.

### Memory Usage
Each sample is a Float (4 bytes). For 2000 samples:
- Samples: 2000 × 4 = 8 KB
- Very efficient even for long recordings

### Async Processing
Always load waveforms asynchronously:
```kotlin
viewModelScope.launch {
    val waveformData = waveformGenerator.generateWaveform(audioFile)
    // Update UI
}
```

## Customization

### Custom Colors
Define your own color scheme:
```kotlin
WaveformView(
    state = state,
    onSegmentTap = { ... },
    keepColor = Color(0xFF00C853),     // Material Green A700
    deleteColor = Color(0xFFD50000),    // Material Red A700
    playbackIndicatorColor = Color(0xFF2979FF) // Material Blue A700
)
```

### Custom Animations
Use different animation specifications:
```kotlin
import androidx.compose.animation.core.*

WaveformView(
    state = state,
    onSegmentTap = { ... },
    animationSpec = tween(
        durationMillis = 300,
        easing = FastOutSlowInEasing
    )
)
```

### Custom Height
Adjust waveform height:
```kotlin
WaveformView(
    state = state,
    onSegmentTap = { ... },
    height = 200.dp  // Taller waveform
)
```

## Error Handling

The component handles several error states:

1. **File Not Found**: Returns error state with message
2. **No Audio Track**: Returns error state with message
3. **Decode Errors**: Returns error state with message
4. **Empty File**: Shows empty state UI

Example error handling:
```kotlin
val state by viewModel.waveformState.collectAsState()

when {
    state.error != null -> {
        Text(
            text = "Error: ${state.error}",
            color = MaterialTheme.colorScheme.error
        )
    }
    state.isLoading -> {
        CircularProgressIndicator()
    }
    else -> {
        WaveformView(state = state, onSegmentTap = { ... })
    }
}
```

## Testing

### Unit Tests
```kotlin
@Test
fun testWaveformStateToggle() {
    val state = WaveformState.create(
        samples = List(100) { 0.5f },
        durationMs = 10000L
    )

    val toggled = state.toggleSegmentAt(50)

    assertEquals(SegmentStatus.DELETE, toggled.getStatusAt(50))
}
```

### UI Tests
```kotlin
@Test
fun testWaveformViewTap() {
    composeTestRule.setContent {
        WaveformView(
            state = testState,
            onSegmentTap = { sampleIndex ->
                tappedIndex = sampleIndex
            }
        )
    }

    composeTestRule.onNode(hasTestTag("waveform"))
        .performTouchInput { click(center) }

    assertNotNull(tappedIndex)
}
```

## Troubleshooting

### Waveform Not Displaying
- Check that the audio file exists and is readable
- Verify the file format is supported (MP3, M4A, WAV, etc.)
- Check for error messages in the state

### Performance Issues
- Reduce the number of target samples
- Use decimation for long recordings
- Profile with Android Studio Profiler

### Incorrect Playback Position
- Ensure you're calling `updatePlaybackTime()` regularly
- Verify the duration matches the actual audio file
- Check that time values are in milliseconds

## Additional Resources

- See `WaveformUsageExample.kt` for complete usage examples
- Check Android MediaCodec documentation for audio processing details
- Review Jetpack Compose Canvas documentation for rendering concepts

## License

This component is part of the Organ Recorder application.
