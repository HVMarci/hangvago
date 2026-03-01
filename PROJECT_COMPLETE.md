# Organ Recorder - Android Application

## 🎉 Development Complete!

Your complete Android application for trimming organ recording audio files has been successfully developed. The application automatically detects and removes silent sections from your mass recordings, helping you save storage space.

## 📱 Application Overview

**Purpose:** Help Catholic church organ players efficiently manage mass recordings by automatically detecting and removing silent sections.

**Platform:** Native Android (Kotlin)
**Architecture:** MVVM with Jetpack Compose
**Min SDK:** 26 (Android 8.0)
**Target SDK:** 34 (Android 14)

## ✅ Implemented Features

### Core Functionality
- ✅ **Audio File Selection** - Select recordings from device storage
- ✅ **Automatic Silence Detection** - Analyzes audio to find silent sections
- ✅ **Visual Waveform Display** - See recording waveform with marked segments
- ✅ **Audio Preview** - Listen to segments before trimming
- ✅ **Interactive Editing** - Tap segments to toggle keep/delete
- ✅ **Configurable Threshold** - Adjust silence detection sensitivity (-96dB to 0dB)
- ✅ **Storage Savings Tracking** - See space you'll save before exporting
- ✅ **Multiple Format Support** - MP3, AAC, M4A, WAV, FLAC, OGG

### User Interface
- ✅ **Modern Material 3 Design** - Clean, intuitive interface
- ✅ **Dark/Light Theme** - Automatic theme switching
- ✅ **Progress Indicators** - Real-time analysis and export progress
- ✅ **Error Handling** - User-friendly error messages
- ✅ **Responsive Layout** - Works on all Android screen sizes

## 📁 Project Structure

```
hangvago/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/hangvago/organrecorder/
│   │   │   │   ├── audio/
│   │   │   │   │   ├── AudioAnalyzer.kt          # Silence detection
│   │   │   │   │   ├── AudioSegment.kt           # Segment data model
│   │   │   │   │   ├── AudioTrimmer.kt           # Audio trimming
│   │   │   │   │   ├── WaveformGenerator.kt      # Waveform data
│   │   │   │   │   └── AudioPlayerManager.kt     # Playback control
│   │   │   │   ├── storage/
│   │   │   │   │   └── FileManager.kt            # File I/O operations
│   │   │   │   └── ui/
│   │   │   │       ├── MainActivity.kt           # App entry point
│   │   │   │       ├── MainScreen.kt             # Main UI composables
│   │   │   │       ├── MainViewModel.kt          # State management
│   │   │   │       ├── state/                    # State classes
│   │   │   │       │   ├── MainUiState.kt
│   │   │   │       │   ├── AudioFileInfo.kt
│   │   │   │       │   ├── SegmentState.kt
│   │   │   │       │   ├── AnalysisProgress.kt
│   │   │   │       │   ├── ExportProgress.kt
│   │   │   │       │   └── PlaybackState.kt
│   │   │   │       ├── components/
│   │   │   │       │   ├── SettingsDialog.kt
│   │   │   │       │   ├── WaveformView.kt
│   │   │   │       │   ├── PlaybackControls.kt
│   │   │   │       │   └── PermissionHandler.kt
│   │   │   │       └── theme/
│   │   │   │           ├── Theme.kt
│   │   │   │           └── Type.kt
│   │   │   ├── res/
│   │   │   │   ├── values/
│   │   │   │   │   ├── strings.xml
│   │   │   │   │   └── themes.xml
│   │   │   │   ├── mipmap-anydpi-v26/
│   │   │   │   │   ├── ic_launcher.xml
│   │   │   │   │   └── ic_launcher_round.xml
│   │   │   │   └── drawable/
│   │   │   │       └── ic_launcher_foreground.xml
│   │   │   └── AndroidManifest.xml
│   │   └── test/
│   │       └── java/com/hangvago/organrecorder/
│   │           ├── audio/
│   │           │   ├── AudioSegmentTest.kt
│   │           │   └── AudioAnalyzerTest.kt
│   │           └── ui/
│   │               └── MainViewModelTest.kt
│   └── build.gradle.kts
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── README.md
├── CLAUDE.md
└── .gitignore
```

## 🏗️ Architecture

### MVVM Pattern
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
┌──────────────────────────┐
│  Domain Layer            │
│  - AudioAnalyzer         │
│  - AudioPlayerManager    │
│  - AudioTrimmer          │
│  - FileManager           │
│  - WaveformGenerator     │
└──────────────────────────┘
```

### Key Technologies
- **Kotlin** - Primary language
- **Jetpack Compose** - Modern declarative UI
- **Coroutines** - Async operations
- **StateFlow** - Reactive state management
- **Media3 ExoPlayer** - Audio playback
- **MediaCodec/MediaExtractor** - Audio decoding
- **MediaMuxer** - Audio file creation

## 🚀 Getting Started

### Prerequisites
- Android Studio (latest version)
- JDK 8 or higher
- Android SDK with API level 26+

### Building the App

1. **Open in Android Studio**
   ```bash
   cd C:\Users\horva\Coding\hangvago
   # Open this directory in Android Studio
   ```

2. **Sync Gradle**
   - Android Studio will automatically sync Gradle files
   - Wait for dependencies to download

3. **Run on Device/Emulator**
   - Connect an Android device or start an emulator
   - Click Run (green play button) or press Shift+F10
   - Select your target device

4. **Build APK**
   ```bash
   ./gradlew assembleDebug
   # APK will be in: app/build/outputs/apk/debug/
   ```

5. **Install on Device**
   ```bash
   ./gradlew installDebug
   ```

### Command Line Build
```bash
# Build the app
./gradlew build

# Run tests
./gradlew test

# Create release APK
./gradlew assembleRelease
```

## 📖 User Guide

### Basic Workflow

1. **Launch App**
   - Open "Organ Recorder" from your app drawer

2. **Select Recording**
   - Tap "Select Recording"
   - Choose an audio file from your device
   - App displays file name, size, and duration

3. **Configure Settings (Optional)**
   - Tap settings icon (⚙️)
   - Adjust silence threshold (-40dB default)
   - Lower values = more sensitive (detects quieter sounds as silence)

4. **Analyze Audio**
   - Tap "Analyze" button
   - Wait for analysis to complete (progress shown)
   - View detected segments:
     - **Green segments** = will be kept (organ playing)
     - **Red segments** = will be removed (silence)

5. **Review & Edit**
   - View waveform visualization
   - Tap any segment to toggle keep/delete
   - Use playback controls to preview segments
   - Check "Estimated space savings" at bottom

6. **Export**
   - Tap "Trim & Export"
   - Wait for export to complete
   - Trimmed file saved to your device
   - Original file unchanged

7. **Process Another** (Optional)
   - Tap "Process Another Recording"
   - Or tap "Select New File" to start over

## 🎨 UI Components

### Main Screens

1. **Initial Screen**
   - Welcome message
   - "Select Recording" button
   - App instructions

2. **File Selected Screen**
   - File information display
   - "Analyze" button
   - "Choose Different File" button

3. **Analyzing Screen**
   - Progress indicator (circular)
   - Progress percentage
   - Current analysis stage

4. **Analyzed Screen**
   - File information card
   - Waveform visualization
   - Playback controls (play/pause, seek)
   - Segment list with toggle buttons
   - Statistics (segments count, time saved)
   - "Trim & Export" button
   - "Select New File" button

5. **Exporting Screen**
   - Progress indicator (linear)
   - Progress percentage
   - Export stage status

6. **Export Complete Screen**
   - Success message
   - Space saved information
   - Output file path
   - "Process Another Recording" button

7. **Error Screen**
   - Error icon
   - Error message
   - "Back" button

### Interactive Elements

- **Segment Cards** - Tap to toggle keep/delete
- **Playback Controls** - Play, pause, seek
- **Settings Dialog** - Adjust silence threshold with slider
- **Waveform** - Visual representation with colored segments

## 🧪 Testing

### Unit Tests Included
- `AudioSegmentTest.kt` - Segment data model tests
- `AudioAnalyzerTest.kt` - Analysis algorithm tests
- `MainViewModelTest.kt` - ViewModel state management tests

### Running Tests
```bash
# Unit tests
./gradlew test

# Android instrumented tests (requires device)
./gradlew connectedAndroidTest

# Test with coverage
./gradlew testDebugUnitTestCoverage
```

## 📚 Documentation

### For Developers
- **CLAUDE.md** - Guidance for future Claude Code instances
- **README.md** - Project overview and build instructions
- **ui/README.md** - UI layer architecture documentation
- **ui/VIEWMODEL_IMPLEMENTATION.md** - Detailed ViewModel guide
- **ui/QUICK_REFERENCE.md** - Quick reference for common tasks
- **ui/ViewModelUsageExample.kt** - Complete usage examples

### Code Documentation
- Comprehensive KDoc comments throughout
- Inline comments for complex logic
- Example files demonstrating usage patterns

## 🔧 Configuration

### Silence Detection
- **Default Threshold:** -40 dB
- **Adjustable Range:** -96 dB to 0 dB
- **Recommended Values:**
  - Very sensitive: -50 dB
  - Normal: -40 dB
  - Less sensitive: -30 dB

### Supported Audio Formats
- MP3 (audio/mpeg)
- M4A/AAC (audio/mp4, audio/aac)
- WAV (audio/wav, audio/x-wav)
- FLAC (audio/flac)
- OGG (audio/ogg)
- 3GP (audio/3gpp)
- AMR (audio/amr)

### Permissions
The app requests:
- **READ_MEDIA_AUDIO** (Android 13+)
- **READ_EXTERNAL_STORAGE** (Android 12 and below)
- **WRITE_EXTERNAL_STORAGE** (Android 9 and below)

## 🐛 Troubleshooting

### Common Issues

**"Unsupported audio format"**
- Ensure file is one of the supported formats
- Try converting file to MP3 or M4A

**"Failed to read audio file"**
- Check file permissions
- Ensure file isn't corrupted
- Try selecting file from different location

**"Analysis failed"**
- File may be corrupted
- File may be too large
- Try with a smaller file first

**"Export failed"**
- Ensure sufficient storage space
- Check write permissions
- Try selecting fewer segments to keep

### Performance Tips
- Larger files take longer to analyze
- Consider trimming very long recordings in segments
- Close other apps while processing

## 🚀 Future Enhancements

### Potential Improvements
1. **Batch Processing** - Process multiple files at once
2. **Cloud Sync** - Save processed files to cloud storage
3. **Presets** - Save favorite silence threshold settings
4. **Advanced Editing** - Manual waveform editing
5. **Export Formats** - Choose output format and quality
6. **Undo/Redo** - Revert segment toggle changes
7. **Share** - Direct sharing to cloud services
8. **Statistics** - Track total space saved over time

### Developer Enhancements
1. **Dependency Injection** - Hilt or Koin
2. **Repository Pattern** - Abstract data layer
3. **Use Cases** - Extract business logic
4. **Saved State** - Survive process death
5. **Compose Navigation** - Multi-screen navigation

## 📝 License

Copyright 2026 - Organ Recorder

## 🤝 Contributing

This is a personal project, but feel free to:
- Report issues
- Suggest features
- Fork and modify for your needs

## 📧 Support

For questions or issues:
1. Check documentation in `ui/QUICK_REFERENCE.md`
2. Review code examples in `ui/ViewModelUsageExample.kt`
3. Check test cases for usage patterns
4. Refer to inline code documentation

## 🎯 Key Accomplishments

✅ Complete Android application from scratch
✅ Modern MVVM architecture with Jetpack Compose
✅ Comprehensive audio processing pipeline
✅ Interactive waveform visualization
✅ Real-time playback controls
✅ Robust error handling
✅ Unit test coverage
✅ Detailed documentation
✅ Clean, maintainable code
✅ Production-ready architecture

## 🎉 Ready to Use!

Your Organ Recorder app is fully functional and ready for testing. Simply open the project in Android Studio, connect a device, and run the app!

**Next Steps:**
1. Open project in Android Studio
2. Sync Gradle
3. Run on device/emulator
4. Test with sample audio files
5. Customize as needed

Happy recording! 🎹🎵
