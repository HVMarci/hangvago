# Audio Analysis Implementation Guide

## Overview

This guide provides a complete reference for implementing audio analysis and silence detection in the Organ Recorder Android app.

## File Structure

```
app/src/main/java/com/hangvago/organrecorder/audio/
├── AudioSegment.kt                    # Data class for audio segments
├── AudioAnalyzer.kt                   # Core analysis engine
├── AudioAnalyzerExample.kt            # Usage examples
├── AudioAnalysisViewModel.kt          # ViewModel for UI integration
├── AudioAnalysisScreen.kt             # Jetpack Compose UI
├── README.md                          # Detailed documentation
└── IMPLEMENTATION_GUIDE.md            # This file

app/src/test/java/com/hangvago/organrecorder/audio/
├── AudioSegmentTest.kt                # Unit tests for AudioSegment
└── AudioAnalyzerTest.kt               # Unit tests for AudioAnalyzer
```

## Quick Start

### 1. Basic Analysis

```kotlin
import com.hangvago.organrecorder.audio.AudioAnalyzer
import kotlinx.coroutines.launch
import java.io.File

// In a CoroutineScope (e.g., ViewModel)
viewModelScope.launch {
    val audioFile = File("/path/to/audio.mp3")
    val analyzer = AudioAnalyzer()

    try {
        val segments = analyzer.analyzeFile(audioFile)
        // Process segments...
    } catch (e: Exception) {
        // Handle error...
    }
}
```

### 2. With Custom Settings

```kotlin
val analyzer = AudioAnalyzer(
    silenceThresholdDb = -45.0,      // More sensitive
    minSegmentDurationMs = 50L,      // Shorter segments
    chunkDurationMs = 500L           // Smaller chunks
)

val segments = analyzer.analyzeFile(audioFile)
```

### 3. Using ViewModel

```kotlin
class MyViewModel : ViewModel() {
    private val analysisViewModel = AudioAnalysisViewModel()

    fun analyzeAudio(file: File) {
        analysisViewModel.analyzeAudioFile(file)
    }

    val analysisState = analysisViewModel.analysisState
}
```

### 4. In Compose UI

```kotlin
@Composable
fun MyScreen() {
    val viewModel: AudioAnalysisViewModel = viewModel()
    val state by viewModel.analysisState.collectAsStateWithLifecycle()

    when (state) {
        is AnalysisState.Success -> {
            val segments = state.segments
            // Display segments...
        }
        // Handle other states...
    }
}
```

## Key Components

### AudioSegment

Represents a time-based segment of audio.

**Properties:**
- `startTimeMs: Long` - Start time in milliseconds
- `endTimeMs: Long` - End time in milliseconds
- `isSilent: Boolean` - Whether segment is silent
- `averageAmplitudeDb: Double` - Average amplitude in dB
- `durationMs: Long` - Computed duration

**Methods:**
- `overlaps(startMs, endMs): Boolean`
- `contains(timeMs): Boolean`

### AudioAnalyzer

Main analysis engine.

**Constructor:**
```kotlin
AudioAnalyzer(
    silenceThresholdDb: Double = -40.0,
    minSegmentDurationMs: Long = 100L,
    chunkDurationMs: Long = 1000L
)
```

**Main Method:**
```kotlin
suspend fun analyzeFile(file: File): List<AudioSegment>
```

**Exceptions:**
- `UnsupportedAudioFormatException` - Unsupported format
- `AudioAnalysisException` - Analysis failed
- `IOException` - File access error

## Configuration Guide

### Silence Threshold

Controls what is considered "silent":

```kotlin
// Very sensitive - detects quiet background noise
AudioAnalyzer(silenceThresholdDb = -50.0)

// Default - balanced sensitivity
AudioAnalyzer(silenceThresholdDb = -40.0)

// Less sensitive - only detects obvious silence
AudioAnalyzer(silenceThresholdDb = -30.0)
```

**Reference Scale:**
- `-20 dB` - Loud audio
- `-30 dB` - Moderate audio
- `-40 dB` - Quiet audio (default threshold)
- `-50 dB` - Very quiet audio
- `-60 dB` - Barely audible
- `-96 dB` - Digital silence

### Minimum Segment Duration

Filters out very short segments:

```kotlin
// Keep all segments
AudioAnalyzer(minSegmentDurationMs = 0L)

// Filter segments shorter than 100ms (default)
AudioAnalyzer(minSegmentDurationMs = 100L)

// Only keep substantial segments
AudioAnalyzer(minSegmentDurationMs = 500L)
```

### Chunk Duration

Affects processing granularity:

```kotlin
// High precision, slower processing
AudioAnalyzer(chunkDurationMs = 100L)

// Balanced (default)
AudioAnalyzer(chunkDurationMs = 1000L)

// Fast processing, lower precision
AudioAnalyzer(chunkDurationMs = 5000L)
```

## Common Use Cases

### 1. Voice Activity Detection

```kotlin
val analyzer = AudioAnalyzer(
    silenceThresholdDb = -45.0,
    minSegmentDurationMs = 50L,
    chunkDurationMs = 100L
)

val segments = analyzer.analyzeFile(audioFile)
val voiceSegments = segments.filter { !it.isSilent }
```

### 2. Auto-Trimming Silent Parts

```kotlin
val segments = analyzer.analyzeFile(audioFile)

// Find first and last non-silent segments
val firstSound = segments.firstOrNull { !it.isSilent }
val lastSound = segments.lastOrNull { !it.isSilent }

val trimStart = firstSound?.startTimeMs ?: 0L
val trimEnd = lastSound?.endTimeMs ?: audioFile.duration
```

### 3. Detecting Long Pauses

```kotlin
val analyzer = AudioAnalyzer(
    silenceThresholdDb = -40.0,
    minSegmentDurationMs = 1000L  // At least 1 second
)

val segments = analyzer.analyzeFile(audioFile)
val longPauses = segments.filter {
    it.isSilent && it.durationMs >= 2000L
}
```

### 4. Audio Quality Check

```kotlin
val segments = analyzer.analyzeFile(audioFile)
val summary = AudioAnalyzerExample.getAudioSummary(audioFile)

// Check if file is mostly silence (might indicate recording issue)
if (summary.silencePercentage > 80.0) {
    showWarning("File is mostly silent")
}

// Check if average amplitude is very low
if (summary.averageAmplitudeDb < -50.0) {
    showWarning("Audio level is very low")
}
```

### 5. Segment Export

```kotlin
val segments = analyzer.analyzeFile(audioFile)

// Export to JSON
val json = segments.map {
    """
    {
        "start": ${it.startTimeMs},
        "end": ${it.endTimeMs},
        "duration": ${it.durationMs},
        "silent": ${it.isSilent},
        "amplitude": ${it.averageAmplitudeDb}
    }
    """.trimIndent()
}
```

## Integration Examples

### With Existing Audio Player

```kotlin
class AudioPlayerViewModel : ViewModel() {
    private val analyzer = AudioAnalyzer()
    private var segments: List<AudioSegment> = emptyList()

    fun loadAndAnalyze(file: File) {
        viewModelScope.launch {
            // Analyze in parallel with loading
            val analysisJob = launch {
                segments = analyzer.analyzeFile(file)
            }

            // Load audio player
            loadAudioFile(file)

            // Wait for analysis
            analysisJob.join()
        }
    }

    fun getCurrentSegment(currentTimeMs: Long): AudioSegment? {
        return segments.find { it.contains(currentTimeMs) }
    }

    fun skipToNextSound() {
        val currentTime = player.currentPosition
        val nextSound = segments.firstOrNull {
            !it.isSilent && it.startTimeMs > currentTime
        }
        nextSound?.let { player.seekTo(it.startTimeMs) }
    }
}
```

### Background Processing

```kotlin
class AudioAnalysisWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val filePath = inputData.getString("file_path") ?: return Result.failure()
        val file = File(filePath)

        return try {
            val analyzer = AudioAnalyzer()
            val segments = analyzer.analyzeFile(file)

            // Save results
            saveSegmentsToDatabase(segments)

            Result.success()
        } catch (e: Exception) {
            Result.failure()
        }
    }
}
```

### Batch Processing

```kotlin
suspend fun analyzeMultipleFiles(files: List<File>) = coroutineScope {
    val analyzer = AudioAnalyzer()

    files.map { file ->
        async {
            try {
                val segments = analyzer.analyzeFile(file)
                FileAnalysisResult.Success(file, segments)
            } catch (e: Exception) {
                FileAnalysisResult.Error(file, e)
            }
        }
    }.awaitAll()
}

sealed class FileAnalysisResult {
    data class Success(val file: File, val segments: List<AudioSegment>) : FileAnalysisResult()
    data class Error(val file: File, val error: Exception) : FileAnalysisResult()
}
```

## Performance Tips

### 1. Memory Management

```kotlin
// For very large files (>100MB), use larger chunks
val largeFileAnalyzer = AudioAnalyzer(chunkDurationMs = 5000L)

// Process in background to avoid blocking UI
viewModelScope.launch(Dispatchers.IO) {
    val segments = analyzer.analyzeFile(largeFile)
    withContext(Dispatchers.Main) {
        updateUI(segments)
    }
}
```

### 2. Caching Results

```kotlin
class AnalysisCache {
    private val cache = mutableMapOf<String, List<AudioSegment>>()

    suspend fun analyze(file: File, analyzer: AudioAnalyzer): List<AudioSegment> {
        val key = "${file.absolutePath}_${file.lastModified()}"

        return cache[key] ?: run {
            val segments = analyzer.analyzeFile(file)
            cache[key] = segments
            segments
        }
    }
}
```

### 3. Progressive Loading

```kotlin
// For UI responsiveness, show results as they come
flow {
    val segments = analyzer.analyzeFile(file)
    segments.chunked(10).forEach { chunk ->
        emit(chunk)
    }
}.flowOn(Dispatchers.IO)
 .collect { segmentBatch ->
     updateUI(segmentBatch)
 }
```

## Testing

### Unit Tests

```bash
./gradlew test
```

### Instrumented Tests

Create test files in `androidTest`:

```kotlin
@RunWith(AndroidJUnit4::class)
class AudioAnalyzerInstrumentedTest {

    @Test
    fun testRealAudioFile() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val audioFile = createTestAudioFile(context)

        val analyzer = AudioAnalyzer()
        val segments = analyzer.analyzeFile(audioFile)

        assertTrue(segments.isNotEmpty())
    }
}
```

## Troubleshooting

### Issue: "Unsupported audio format"

**Solution:** Check that your file is one of:
- MP3, M4A, AAC, WAV, FLAC, OGG

### Issue: "No decoder available"

**Solution:** Some devices may not support all codecs. Handle gracefully:

```kotlin
try {
    val segments = analyzer.analyzeFile(file)
} catch (e: AudioAnalyzer.UnsupportedAudioFormatException) {
    showError("This audio format is not supported on your device")
}
```

### Issue: Analysis is too slow

**Solutions:**
1. Increase `chunkDurationMs` to 2000-5000ms
2. Run in background with WorkManager
3. Cache results for repeated analysis

### Issue: Too many short segments

**Solution:** Increase `minSegmentDurationMs`:

```kotlin
AudioAnalyzer(minSegmentDurationMs = 500L)
```

### Issue: Not detecting quiet sounds

**Solution:** Make threshold more sensitive:

```kotlin
AudioAnalyzer(silenceThresholdDb = -50.0)
```

## Dependencies

Already included in `build.gradle.kts`:

```kotlin
// Media and Audio
implementation("androidx.media3:media3-exoplayer:1.2.0")
implementation("androidx.media3:media3-ui:1.2.0")

// Coroutines
implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
```

## Next Steps

1. Test with real audio files
2. Implement UI for displaying segments
3. Add export functionality
4. Integrate with audio trimming
5. Add waveform visualization

## Support

For issues or questions:
1. Check README.md for detailed documentation
2. Review examples in AudioAnalyzerExample.kt
3. Check test files for usage patterns
