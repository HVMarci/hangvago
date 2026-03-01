# Quick Start Guide - File Handling & Permissions

## Files Created

### Core Implementation (1,368 lines total)

1. **FileManager.kt** (539 lines)
   - Location: `app/src/main/java/com/hangvago/organrecorder/storage/FileManager.kt`
   - Purpose: Complete file management system with metadata reading, file operations, and storage calculations

2. **PermissionHandler.kt** (458 lines)
   - Location: `app/src/main/java/com/hangvago/organrecorder/ui/components/PermissionHandler.kt`
   - Purpose: Jetpack Compose components for permission handling and SAF integration

3. **StorageUsageExample.kt** (371 lines)
   - Location: `app/src/main/java/com/hangvago/organrecorder/storage/StorageUsageExample.kt`
   - Purpose: Complete working examples demonstrating integration

4. **FileManagerTest.kt** (160 lines)
   - Location: `app/src/test/java/com/hangvago/organrecorder/storage/FileManagerTest.kt`
   - Purpose: Unit tests for FileManager utility functions

## 5-Minute Integration

### Step 1: Basic Permission & File Selection

```kotlin
import com.hangvago.organrecorder.storage.FileManager
import com.hangvago.organrecorder.ui.components.AudioPermissionHandler
import com.hangvago.organrecorder.ui.components.AudioFilePicker

@Composable
fun MyScreen() {
    val context = LocalContext.current
    val fileManager = remember { FileManager(context) }
    val scope = rememberCoroutineScope()
    var selectedUri by remember { mutableStateOf<Uri?>(null) }

    AudioPermissionHandler {
        AudioFilePicker(
            onFileSelected = { uri ->
                selectedUri = uri
                scope.launch {
                    val metadata = fileManager.readAudioFileMetadata(uri)
                    // Use metadata...
                }
            }
        ) { launchPicker ->
            Button(onClick = launchPicker) {
                Text("Select Audio File")
            }
        }
    }
}
```

### Step 2: Process & Save File

```kotlin
suspend fun processAndSave(
    fileManager: FileManager,
    sourceUri: Uri
) {
    // Generate unique filename
    val fileName = fileManager.generateTimestampedFilename("processed")

    // Save processed file
    val result = fileManager.saveProcessedFile(
        inputUri = sourceUri,
        outputFileName = fileName,
        extension = "mp3"
    )

    when (result) {
        is FileManager.FileOperationResult.Success -> {
            // Calculate savings
            val savings = fileManager.calculateStorageSaved(
                sourceUri,
                result.uri
            )
            savings?.let { (bytes, percentage) ->
                println("Saved: ${formatFileSize(bytes)} (${percentage}%)")
            }
        }
        is FileManager.FileOperationResult.Error -> {
            println("Error: ${result.message}")
        }
    }
}
```

## Key Features

### FileManager Capabilities

- Read audio file metadata (name, size, duration, format)
- Save processed files to appropriate storage location
- Calculate storage space saved
- Delete files
- List all processed files
- Get available storage space
- Validate audio file formats
- Generate timestamped filenames

### PermissionHandler Components

1. **AudioPermissionHandler** - Main permission wrapper
2. **AudioFilePicker** - Single file selection (SAF)
3. **MultipleAudioFilePicker** - Multiple file selection
4. **AudioFileSaver** - Save file with SAF
5. **PermissionRationaleDialog** - Explain why permission is needed
6. **PermissionDeniedDialog** - Guide to settings

### Storage Strategy

#### Android 13+ (API 33+)
- Permission: `READ_MEDIA_AUDIO`
- Storage: App-specific external storage
- Path: `/Android/data/com.hangvago.organrecorder/files/Music/Processed/`

#### Android 10-12 (API 29-32)
- Permission: `READ_EXTERNAL_STORAGE`
- Storage: App-specific external storage (scoped)
- Path: `/Android/data/com.hangvago.organrecorder/files/Music/Processed/`

#### Android 6-9 (API 23-28)
- Permission: `READ_EXTERNAL_STORAGE` + `WRITE_EXTERNAL_STORAGE`
- Storage: Public Music directory
- Path: `/Music/OrganRecorder/Processed/`

## Common Use Cases

### 1. File Selection Without Permissions (Recommended)

```kotlin
// Using SAF - no permissions needed on Android 10+
AudioFilePicker(
    onFileSelected = { uri -> /* process */ }
) { launchPicker ->
    Button(onClick = launchPicker) {
        Text("Select File")
    }
}
```

### 2. Multiple File Processing

```kotlin
MultipleAudioFilePicker(
    onFilesSelected = { uris ->
        scope.launch {
            uris.forEach { uri ->
                processFile(uri)
            }
        }
    }
) { launchPicker ->
    Button(onClick = launchPicker) {
        Text("Select Multiple Files")
    }
}
```

### 3. Custom Save Location

```kotlin
AudioFileSaver(
    fileName = "my_audio.mp3",
    mimeType = "audio/mpeg",
    onFileCreated = { uri ->
        scope.launch {
            // Write to the selected URI
            saveDataToUri(uri, audioData)
        }
    }
) { launchSaver ->
    Button(onClick = launchSaver) {
        Text("Save As...")
    }
}
```

### 4. Display File Information

```kotlin
scope.launch {
    val metadata = fileManager.readAudioFileMetadata(uri)
    metadata?.let {
        println("Name: ${it.displayName}")
        println("Size: ${it.getFormattedSize()}")
        println("Duration: ${it.getFormattedDuration()}")
        println("Type: ${it.mimeType}")
        println("Extension: ${it.getExtension()}")
    }
}
```

### 5. Storage Management

```kotlin
// Check available space
val availableSpace = fileManager.getFormattedAvailableSpace()
println("Available: $availableSpace")

// List all processed files
val processedFiles = fileManager.listProcessedFiles()
processedFiles.forEach { uri ->
    val info = fileManager.readAudioFileMetadata(uri)
    println("${info?.displayName}: ${info?.getFormattedSize()}")
}

// Delete a file
val deleted = fileManager.deleteFile(uri)
if (deleted) {
    println("File deleted successfully")
}
```

## Supported Audio Formats

- MP3 (`audio/mpeg`)
- M4A/AAC (`audio/mp4`)
- WAV (`audio/wav`, `audio/x-wav`)
- OGG (`audio/ogg`)
- FLAC (`audio/flac`)
- 3GP (`audio/3gpp`)
- AMR (`audio/amr`)

## Error Handling

Always check for null and handle errors:

```kotlin
// FileManager operations return nullable or sealed classes
val metadata = fileManager.readAudioFileMetadata(uri)
if (metadata == null) {
    // Handle error - file couldn't be read
    showError("Could not read file")
    return
}

// File operations return Result sealed class
when (val result = fileManager.saveProcessedFile(uri, name, ext)) {
    is FileManager.FileOperationResult.Success -> {
        showSuccess(result.message)
    }
    is FileManager.FileOperationResult.Error -> {
        showError(result.message)
        result.exception?.printStackTrace()
    }
}
```

## Testing

Run the unit tests:

```bash
./gradlew test
```

The tests cover:
- File size formatting
- Duration formatting
- Metadata extraction
- Extension parsing
- Supported audio type validation

## Troubleshooting

### "Permission denied" errors
- Check AndroidManifest.xml has correct permissions
- Verify permission is granted at runtime
- For Android 13+, ensure READ_MEDIA_AUDIO is requested

### "File not found" errors
- URI may be temporary and expired
- File may have been deleted by user
- Check with `contentResolver.query()` if URI still valid

### "Storage full" errors
- Check available space: `fileManager.getAvailableStorageSpace()`
- Clean up old processed files if needed

### SAF picker not opening
- Ensure called from composition (not initialization)
- Check no other activity result launcher is active
- Try catch block around launcher.launch()

## Next Steps

1. Integrate FileManager into your ViewModels
2. Add progress indicators for file operations
3. Implement background processing for large files
4. Add batch processing capabilities
5. Create user settings for storage location preferences

## Documentation

For complete documentation, see:
- `FILE_HANDLING_README.md` - Comprehensive documentation
- Source file KDoc comments - API reference
- `StorageUsageExample.kt` - Working examples

## Dependencies

All required dependencies are already in `app/build.gradle.kts`:

```kotlin
implementation("com.google.accompanist:accompanist-permissions:0.32.0")
implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
```

No additional setup required - ready to use!
