# Audio Analysis Module

This module provides comprehensive audio analysis capabilities for the Organ Recorder Android app, focusing on silence detection and audio segmentation.

## Components

### AudioSegment

A data class representing a segment of audio with timing information and silence detection.

**Properties:**
- `startTimeMs`: Start time of the segment in milliseconds
- `endTimeMs`: End time of the segment in milliseconds
- `isSilent`: Whether this segment is considered silent
- `averageAmplitudeDb`: Average amplitude in decibels
- `durationMs`: Computed property for segment duration

**Methods:**
- `overlaps(startMs, endMs)`: Check if segment overlaps with a time range
- `contains(timeMs)`: Check if segment contains a specific timestamp

### AudioAnalyzer

The main class for analyzing audio files and detecting silent/non-silent segments.

**Constructor Parameters:**
- `silenceThresholdDb`: Threshold in dB below which audio is silent (default: -40dB)
- `minSegmentDurationMs`: Minimum duration for segments (default: 100ms)
- `chunkDurationMs`: Duration of processing chunks (default: 1000ms)

**Main Method:**
```kotlin
suspend fun analyzeFile(audioFile: File): List<AudioSegment>
```

## Supported Audio Formats

- MP3 (audio/mpeg)
- M4A/AAC (audio/mp4, audio/aac)
- WAV (audio/wav, audio/x-wav)
- FLAC (audio/flac)
- OGG (audio/ogg)
- 3GP (audio/3gpp)
- AMR (audio/amr-wb)

## Usage Examples

### Basic Usage

```kotlin
import com.hangvago.organrecorder.audio.AudioAnalyzer
import java.io.File

suspend fun analyzeAudio() {
    val audioFile = File("/path/to/audio.mp3")
    val analyzer = AudioAnalyzer()

    try {
        val segments = analyzer.analyzeFile(audioFile)

        segments.forEach { segment ->
            val type = if (segment.isSilent) "Silent" else "Sound"
            println("$type: ${segment.startTimeMs}ms - ${segment.endTimeMs}ms")
        }
    } catch (e: AudioAnalyzer.UnsupportedAudioFormatException) {
        println("Unsupported format: ${e.message}")
    } catch (e: AudioAnalyzer.AudioAnalysisException) {
        println("Analysis failed: ${e.message}")
    }
}
```

### Custom Threshold

```kotlin
// More sensitive silence detection (-50dB instead of -40dB)
val analyzer = AudioAnalyzer(silenceThresholdDb = -50.0)
val segments = analyzer.analyzeFile(audioFile)
```

### Fine-Grained Analysis

```kotlin
// For voice activity detection with high precision
val analyzer = AudioAnalyzer(
    silenceThresholdDb = -45.0,
    minSegmentDurationMs = 50L,
    chunkDurationMs = 100L
)
```

### Find Non-Silent Segments

```kotlin
val analyzer = AudioAnalyzer()
val segments = analyzer.analyzeFile(audioFile)
val soundSegments = segments.filter { !it.isSilent }

println("Found ${soundSegments.size} segments with sound")
```

### Calculate Durations

```kotlin
val analyzer = AudioAnalyzer()
val segments = analyzer.analyzeFile(audioFile)

val silenceDuration = segments.filter { it.isSilent }.sumOf { it.durationMs }
val soundDuration = segments.filter { !it.isSilent }.sumOf { it.durationMs }

println("Silence: ${silenceDuration}ms")
println("Sound: ${soundDuration}ms")
```

### Find Segment at Specific Time

```kotlin
val timeMs = 5000L // 5 seconds
val segment = segments.find { it.contains(timeMs) }

if (segment != null) {
    println("At ${timeMs}ms: ${if (segment.isSilent) "Silent" else "Sound"}")
}
```

### Check if Range is Silent

```kotlin
val overlappingSegments = segments.filter { it.overlaps(1000, 3000) }
val isMostlySilent = overlappingSegments
    .filter { it.isSilent }
    .sumOf { it.durationMs } > 1500 // More than 75% of 2000ms range
```

## Advanced Usage

### In ViewModel

```kotlin
class AudioViewModel : ViewModel() {
    private val _analysisState = MutableStateFlow<AnalysisState>(AnalysisState.Idle)
    val analysisState: StateFlow<AnalysisState> = _analysisState.asStateFlow()

    fun analyzeAudio(file: File) {
        viewModelScope.launch {
            _analysisState.value = AnalysisState.Loading

            try {
                val analyzer = AudioAnalyzer()
                val segments = analyzer.analyzeFile(file)
                _analysisState.value = AnalysisState.Success(segments)
            } catch (e: Exception) {
                _analysisState.value = AnalysisState.Error(e.message ?: "Unknown error")
            }
        }
    }

    sealed class AnalysisState {
        object Idle : AnalysisState()
        object Loading : AnalysisState()
        data class Success(val segments: List<AudioSegment>) : AnalysisState()
        data class Error(val message: String) : AnalysisState()
    }
}
```

### With Progress Callback

```kotlin
// Note: Direct progress callbacks aren't built-in, but you can implement them
// by extending the AudioAnalyzer class or using Flow

class ProgressiveAudioAnalyzer(
    silenceThresholdDb: Double = DEFAULT_SILENCE_THRESHOLD_DB
) : AudioAnalyzer(silenceThresholdDb) {

    private val _progress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = _progress.asStateFlow()

    // Implementation would emit progress updates during processing
}
```

## Performance Considerations

### Chunk Size

- **Small chunks (100-500ms)**: Higher precision, more memory usage, slower processing
- **Medium chunks (1000-2000ms)**: Balanced performance and accuracy
- **Large chunks (3000-5000ms)**: Faster processing, less precision

### Memory Usage

The analyzer processes audio in chunks to avoid loading entire files into memory. For very large files (>100MB), consider:

1. Using larger chunk sizes
2. Processing in a background service
3. Implementing periodic garbage collection hints

### Threading

Always call `analyzeFile()` from a coroutine context:

```kotlin
// In Activity/Fragment
lifecycleScope.launch {
    val segments = analyzer.analyzeFile(file)
}

// In ViewModel
viewModelScope.launch {
    val segments = analyzer.analyzeFile(file)
}

// Custom coroutine scope
CoroutineScope(Dispatchers.IO).launch {
    val segments = analyzer.analyzeFile(file)
}
```

## Error Handling

The analyzer throws specific exceptions:

### UnsupportedAudioFormatException
Thrown when:
- File format is not supported
- No audio track found in file
- Missing required format information (sample rate, channel count)

### AudioAnalysisException
Thrown when:
- Codec initialization fails
- File is corrupted
- Decoding errors occur

### IOException
Thrown when:
- File doesn't exist
- File is not readable
- I/O errors during file access

Example error handling:

```kotlin
try {
    val segments = analyzer.analyzeFile(audioFile)
} catch (e: AudioAnalyzer.UnsupportedAudioFormatException) {
    // Show user-friendly message about unsupported format
    showError("This audio format is not supported")
} catch (e: AudioAnalyzer.AudioAnalysisException) {
    // Log technical error, show generic message
    Log.e(TAG, "Analysis failed", e)
    showError("Unable to analyze audio file")
} catch (e: IOException) {
    // Handle file access issues
    showError("Cannot read audio file")
}
```

## Testing

Unit tests are provided in `AudioSegmentTest.kt`. To run tests:

```bash
./gradlew test
```

For instrumented tests with actual audio files:

```bash
./gradlew connectedAndroidTest
```

## Implementation Details

### How Silence Detection Works

1. **Audio Decoding**: Uses MediaExtractor and MediaCodec to decode audio files
2. **Sample Extraction**: Extracts PCM (Pulse Code Modulation) samples
3. **RMS Calculation**: Calculates Root Mean Square of sample amplitudes
4. **Decibel Conversion**: Converts RMS to decibels (dB)
5. **Threshold Comparison**: Compares dB value to silence threshold
6. **Segment Merging**: Consecutive segments of same type are merged

### Decibel Scale Reference

- **0 dB**: Maximum digital amplitude
- **-10 dB**: Very loud
- **-20 dB**: Loud
- **-30 dB**: Moderate
- **-40 dB**: Quiet (default threshold)
- **-50 dB**: Very quiet
- **-60 dB**: Barely audible
- **-96 dB**: Digital silence

## Future Enhancements

Potential improvements:

- [ ] Real-time audio stream analysis
- [ ] Frequency-based silence detection
- [ ] Adaptive threshold based on audio characteristics
- [ ] Noise profile learning
- [ ] Background noise reduction
- [ ] Audio fingerprinting
- [ ] Waveform visualization data export

## License

This module is part of the Organ Recorder app.
