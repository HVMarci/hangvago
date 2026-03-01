# Organ Recorder - Audio Trimming App

An Android application designed for Catholic church organ players to efficiently manage mass recordings by automatically detecting and removing silent sections where the organ is not playing.

## Features

- **Automatic Silence Detection**: Analyzes audio files to identify silent sections
- **Visual Waveform Display**: See your recording's waveform with clearly marked segments
- **Audio Preview**: Listen to segments before trimming
- **Interactive Editing**: Tap segments to toggle between keep/delete
- **Configurable Threshold**: Adjust silence detection sensitivity
- **Storage Savings Tracking**: See how much space you'll save before exporting
- **Multiple Format Support**: Works with MP3, AAC, M4A, and WAV files

## Building the App

### Prerequisites

- Android Studio (latest version)
- JDK 8 or higher
- Android SDK with minimum API level 26 (Android 8.0)

### Build Commands

```bash
# Build the app
./gradlew build

# Install debug build on connected device
./gradlew installDebug

# Run tests
./gradlew test

# Run instrumented tests
./gradlew connectedAndroidTest
```

## Usage

1. **Select Recording**: Tap "Select Recording" to choose an audio file from your device
2. **Analyze**: The app will automatically analyze the file to detect silent sections
3. **Review**: View the detected segments in the waveform and list
   - Green segments will be kept
   - Red segments will be removed
   - Tap any segment to toggle its status
4. **Preview**: Use playback controls to listen to segments
5. **Adjust Settings**: Fine-tune the silence threshold if needed
6. **Export**: Tap "Trim & Export" to save the trimmed recording

## Technical Details

- **Language**: Kotlin
- **UI Framework**: Jetpack Compose
- **Architecture**: MVVM (Model-View-ViewModel)
- **Audio Processing**: Media3 ExoPlayer, MediaExtractor, MediaMuxer
- **Minimum SDK**: 26 (Android 8.0)
- **Target SDK**: 34 (Android 14)

## Permissions

The app requests the following permissions:
- **READ_MEDIA_AUDIO** (Android 13+): To access audio files
- **READ_EXTERNAL_STORAGE** (Android 12 and below): To access audio files
- **WRITE_EXTERNAL_STORAGE** (Android 9 and below): To save trimmed recordings

## License

Copyright 2026 - Organ Recorder
