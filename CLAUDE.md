# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

Android application for managing Catholic church organ mass recordings. The app helps organ players save storage by trimming silent sections (where the organ is not playing) from long mass recordings.

**Core Functionality:**
- Automatic silence/low-volume detection in audio recordings
- Visual waveform display for manual review
- Audio playback of segments before deletion
- Trim and export processed recordings

## Technology Stack

- **Language:** Kotlin
- **UI Framework:** Jetpack Compose (modern declarative UI)
- **Architecture:** MVVM (Model-View-ViewModel) with Android Architecture Components
- **Audio Processing:** Expected libraries include ExoPlayer for playback, and audio analysis libraries for waveform generation and silence detection
- **Storage:** Android MediaStore API for accessing recordings, scoped storage for Android 10+

## Development Commands

```bash
# Build the app
./gradlew build

# Run tests
./gradlew test

# Run instrumented tests
./gradlew connectedAndroidTest

# Install debug build on connected device
./gradlew installDebug

# Clean build
./gradlew clean

# Run specific test class
./gradlew test --tests "com.example.ClassName"

# Check code style (if ktlint is configured)
./gradlew ktlintCheck
```

## Architecture Overview

### Audio Processing Pipeline
1. **Input:** User selects recording file from device storage
2. **Analysis:** Process audio to detect silence/low-volume segments
   - Use amplitude analysis or FFT for frequency detection
   - Configurable threshold for what constitutes "silence"
3. **Visualization:** Generate waveform representation for UI display
4. **Review:** User can play segments and manually adjust selection
5. **Processing:** Trim selected segments and export new file

### Key Components
- **Audio Analyzer:** Core logic for detecting silent sections
- **Waveform Renderer:** Generates visual representation of audio
- **Audio Player:** Handles playback of segments during review
- **File Manager:** Handles reading/writing audio files with proper permissions
- **Trimmer:** Performs actual audio cutting and file export

### Storage Considerations
- Handle large audio files (masses can be 1+ hours)
- Consider streaming/chunked processing to avoid memory issues
- Use MediaStore API for accessing user's recordings
- Request appropriate permissions (READ_EXTERNAL_STORAGE, WRITE_EXTERNAL_STORAGE for older Android versions)

## Important Notes

### Audio Format Support
- Primary focus: Common Android recording formats (AAC, MP3, M4A, WAV)
- Consider codec compatibility for trimming (some formats require re-encoding)

### Performance Optimization
- Large audio files must be processed in chunks to prevent OOM
- Waveform generation should be asynchronous with progress indication
- Consider caching waveform data for better UI responsiveness

### User Experience
- Visual feedback during processing (progress bars, estimated time)
- Undo capability before final export
- Preview trimmed result before saving
- Clear indication of storage space saved
