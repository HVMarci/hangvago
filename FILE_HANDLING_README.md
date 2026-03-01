# File Handling and Permissions Management

This document describes the file handling and permissions management system for the Organ Recorder Android app.

## Overview

The file handling system provides comprehensive support for:
- Android storage permissions (compatible with Android 6+ through Android 14+)
- Storage Access Framework (SAF) for secure file access
- Scoped storage compliance (Android 10+)
- Audio file metadata extraction
- File operations with proper error handling
- Storage space calculation

## Components

### 1. FileManager (`storage/FileManager.kt`)

A comprehensive file management class that handles all file operations.

#### Key Features

- **Metadata Reading**: Extract file information (name, size, duration, format)
- **File Operations**: Save, copy, delete audio files
- **Storage Calculations**: Calculate space saved and available storage
- **Scoped Storage Support**: Compatible with Android 10+ scoped storage
- **Error Handling**: Robust error handling with detailed logging

#### Usage Example

```kotlin
val context = applicationContext
val fileManager = FileManager(context)

// Read audio file metadata
val metadata = fileManager.readAudioFileMetadata(audioUri)
if (metadata != null) {
    println("File: ${metadata.displayName}")
    println("Size: ${metadata.getFormattedSize()}")
    println("Duration: ${metadata.getFormattedDuration()}")
    println("Type: ${metadata.mimeType}")
}

// Save a processed file
val fileName = fileManager.generateTimestampedFilename("trimmed")
val result = fileManager.saveProcessedFile(
    inputUri = sourceUri,
    outputFileName = fileName,
    extension = "mp3"
)

when (result) {
    is FileManager.FileOperationResult.Success -> {
        println("Saved: ${result.uri}")

        // Calculate storage saved
        val savings = fileManager.calculateStorageSaved(sourceUri, result.uri)
        savings?.let { (bytes, percentage) ->
            println("Saved ${formatFileSize(bytes)} (${percentage}%)")
        }
    }
    is FileManager.FileOperationResult.Error -> {
        println("Error: ${result.message}")
    }
}

// Check available storage
val availableSpace = fileManager.getFormattedAvailableSpace()
println("Available: $availableSpace")

// List all processed files
val processedFiles = fileManager.listProcessedFiles()
processedFiles.forEach { uri ->
    val fileInfo = fileManager.readAudioFileMetadata(uri)
    println("${fileInfo?.displayName}: ${fileInfo?.getFormattedSize()}")
}
```

### 2. PermissionHandler (`ui/components/PermissionHandler.kt`)

Jetpack Compose components for managing storage permissions across different Android versions.

#### Key Features

- **Version-Aware Permissions**: Automatically requests the correct permission for each Android version
  - Android 13+ (API 33+): `READ_MEDIA_AUDIO`
  - Android 6-12 (API 23-32): `READ_EXTERNAL_STORAGE`
- **Permission Rationale**: Shows explanation dialogs before requesting permissions
- **Settings Navigation**: Guides users to app settings if permission is denied
- **SAF Integration**: Includes composables for Storage Access Framework

#### Components

##### AudioPermissionHandler

Main composable for handling audio permissions.

```kotlin
@Composable
fun MyScreen() {
    AudioPermissionHandler(
        onPermissionGranted = {
            // User granted permission
        },
        onPermissionDenied = {
            // User denied permission
        }
    ) {
        // Content shown when permission is granted
        Text("You can now access audio files!")
    }
}
```

##### AudioFilePicker

Opens a file picker for selecting audio files (uses SAF - no permissions needed on Android 10+).

```kotlin
@Composable
fun SelectAudioButton() {
    AudioFilePicker(
        onFileSelected = { uri ->
            // Handle selected file
            println("Selected: $uri")
        },
        onError = { error ->
            // Handle error
            println("Error: $error")
        }
    ) { launchPicker ->
        Button(onClick = launchPicker) {
            Text("Select Audio File")
        }
    }
}
```

##### MultipleAudioFilePicker

Select multiple audio files at once.

```kotlin
@Composable
fun SelectMultipleFilesButton() {
    MultipleAudioFilePicker(
        onFilesSelected = { uris ->
            // Handle selected files
            println("Selected ${uris.size} files")
        }
    ) { launchPicker ->
        Button(onClick = launchPicker) {
            Text("Select Multiple Files")
        }
    }
}
```

##### AudioFileSaver

Create/save a file using SAF.

```kotlin
@Composable
fun SaveFileButton() {
    AudioFileSaver(
        fileName = "processed_audio.mp3",
        mimeType = "audio/mpeg",
        onFileCreated = { uri ->
            // Save to this URI
            saveAudioToUri(uri)
        }
    ) { launchSaver ->
        Button(onClick = launchSaver) {
            Text("Save File")
        }
    }
}
```

### 3. StorageUsageExample (`storage/StorageUsageExample.kt`)

Complete working examples demonstrating how to use FileManager and PermissionHandler together.

## Permission Configuration

The app's permissions are configured in `AndroidManifest.xml`:

```xml
<!-- For Android 13+ (API 33+) -->
<uses-permission android:name="android.permission.READ_MEDIA_AUDIO" />

<!-- For Android 6-12 (API 23-32) -->
<uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE"
    android:maxSdkVersion="32" />

<!-- For writing files on Android 6-9 (API 23-28) -->
<uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE"
    android:maxSdkVersion="32"
    tools:ignore="ScopedStorage" />
```

## Storage Locations

### Android 10+ (API 29+)
Files are saved to **app-specific external storage**, which:
- Doesn't require runtime permissions
- Is automatically cleaned up when app is uninstalled
- Located at: `/Android/data/com.hangvago.organrecorder/files/Music/Processed/`

### Android 6-9 (API 23-28)
Files are saved to the **public Music directory**:
- Requires `WRITE_EXTERNAL_STORAGE` permission
- Files persist after app uninstallation
- Located at: `/Music/OrganRecorder/Processed/`

## Integration Guide

### Step 1: Add Dependencies

The required dependencies are already in `app/build.gradle.kts`:

```kotlin
dependencies {
    // Permissions handling
    implementation("com.google.accompanist:accompanist-permissions:0.32.0")

    // Coroutines for async operations
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
}
```

### Step 2: Request Permissions in Your Screen

```kotlin
@Composable
fun MainScreen() {
    val context = LocalContext.current
    val fileManager = remember { FileManager(context) }
    val scope = rememberCoroutineScope()

    AudioPermissionHandler {
        AudioFilePicker(
            onFileSelected = { uri ->
                scope.launch {
                    val metadata = fileManager.readAudioFileMetadata(uri)
                    // Process file...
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

### Step 3: Process and Save Files

```kotlin
suspend fun processAudioFile(
    fileManager: FileManager,
    sourceUri: Uri
) {
    // Read source file metadata
    val metadata = fileManager.readAudioFileMetadata(sourceUri)
        ?: return // Handle error

    // Validate it's an audio file
    if (!fileManager.isValidAudioFile(sourceUri)) {
        println("Invalid audio file")
        return
    }

    // Process the audio (trim silence, etc.)
    // ... your audio processing code ...

    // Save processed file
    val fileName = fileManager.generateTimestampedFilename("processed")
    val result = fileManager.saveProcessedFile(
        inputUri = processedUri,
        outputFileName = fileName,
        extension = metadata.getExtension()
    )

    when (result) {
        is FileManager.FileOperationResult.Success -> {
            // Calculate savings
            val savings = fileManager.calculateStorageSaved(sourceUri, result.uri)
            savings?.let { (bytes, percentage) ->
                println("Saved ${formatFileSize(bytes)} (${String.format("%.1f%%", percentage)})")
            }
        }
        is FileManager.FileOperationResult.Error -> {
            println("Error: ${result.message}")
        }
    }
}
```

## Error Handling

All file operations return results that should be checked:

```kotlin
// FileManager operations return sealed class results
when (val result = fileManager.saveProcessedFile(uri, name, ext)) {
    is FileManager.FileOperationResult.Success -> {
        // Handle success
        val savedUri = result.uri
        val message = result.message
    }
    is FileManager.FileOperationResult.Error -> {
        // Handle error
        val errorMessage = result.message
        val exception = result.exception
    }
}

// Metadata operations return nullable types
val metadata = fileManager.readAudioFileMetadata(uri)
if (metadata != null) {
    // Use metadata
} else {
    // Handle error - file couldn't be read
}
```

## Best Practices

### 1. Use Storage Access Framework (SAF) When Possible

SAF doesn't require permissions on Android 10+ and provides better user control:

```kotlin
// Preferred: Use SAF
AudioFilePicker(onFileSelected = { uri -> /* ... */ })

// Instead of: Requesting broad storage permissions
```

### 2. Handle Permission Denial Gracefully

```kotlin
AudioPermissionHandler(
    onPermissionGranted = {
        // Enable file selection
    },
    onPermissionDenied = {
        // Show alternative UI or explanation
        // Guide user to manually grant in settings if needed
    }
)
```

### 3. Always Check File Validity

```kotlin
if (fileManager.isValidAudioFile(uri)) {
    // Process audio file
} else {
    // Show error: "Please select an audio file"
}
```

### 4. Use Coroutines for File Operations

All file operations are suspend functions and should be called from a coroutine:

```kotlin
val scope = rememberCoroutineScope()

Button(onClick = {
    scope.launch {
        val metadata = fileManager.readAudioFileMetadata(uri)
        // Use metadata...
    }
}) {
    Text("Load File")
}
```

### 5. Provide User Feedback

```kotlin
val snackbarHostState = remember { SnackbarHostState() }

scope.launch {
    when (val result = fileManager.saveProcessedFile(uri, name, ext)) {
        is Success -> snackbarHostState.showSnackbar(result.message)
        is Error -> snackbarHostState.showSnackbar("Error: ${result.message}")
    }
}
```

## Supported Audio Formats

The FileManager supports the following audio formats:

- **MP3** (`audio/mpeg`)
- **M4A/AAC** (`audio/mp4`)
- **WAV** (`audio/wav`, `audio/x-wav`)
- **OGG** (`audio/ogg`)
- **FLAC** (`audio/flac`)
- **3GP** (`audio/3gpp`)
- **AMR** (`audio/amr`)

## Testing

### Manual Testing Checklist

1. **Permission Flow**
   - [ ] App requests correct permission for Android version
   - [ ] Rationale dialog appears before permission request
   - [ ] Denial dialog offers to open settings
   - [ ] Permission persistence across app restarts

2. **File Selection**
   - [ ] File picker opens and shows audio files
   - [ ] Selected file URI is valid
   - [ ] Metadata is correctly extracted
   - [ ] Invalid files are rejected

3. **File Saving**
   - [ ] Files save to correct location
   - [ ] Duplicate filenames are handled
   - [ ] File contents are correct
   - [ ] Sufficient storage space check

4. **Cross-Version Testing**
   - [ ] Test on Android 6-8 (API 23-27)
   - [ ] Test on Android 9 (API 28)
   - [ ] Test on Android 10-12 (API 29-32)
   - [ ] Test on Android 13+ (API 33+)

## Troubleshooting

### Issue: Permission keeps getting denied
**Solution**: Check that permissions are declared in AndroidManifest.xml with correct SDK versions.

### Issue: Files not saving
**Solution**: Check available storage space with `fileManager.getAvailableStorageSpace()`.

### Issue: Can't read file metadata
**Solution**: Verify the URI is valid and the file still exists. The user may have deleted it.

### Issue: File picker not opening
**Solution**: Ensure you're calling the picker from a composition (not during initialization).

## API Reference

See the KDoc comments in the source files for detailed API documentation:

- `FileManager.kt` - Complete file management API
- `PermissionHandler.kt` - Permission handling composables
- `StorageUsageExample.kt` - Working integration examples
