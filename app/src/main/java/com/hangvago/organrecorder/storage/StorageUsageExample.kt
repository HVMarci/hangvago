package com.hangvago.organrecorder.storage

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hangvago.organrecorder.ui.components.AudioFilePicker
import com.hangvago.organrecorder.ui.components.AudioPermissionHandler
import kotlinx.coroutines.launch

/**
 * Example demonstrating how to use FileManager and PermissionHandler together.
 *
 * This example shows:
 * 1. Requesting audio permissions
 * 2. Selecting an audio file using Storage Access Framework
 * 3. Reading file metadata
 * 4. Saving a processed file
 * 5. Calculating storage saved
 * 6. Displaying available storage space
 */
@Composable
fun FileManagerUsageExample() {
    val context = LocalContext.current
    val fileManager = remember { FileManager(context) }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedFileUri by remember { mutableStateOf<Uri?>(null) }
    var fileMetadata by remember { mutableStateOf<FileManager.AudioFileMetadata?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var availableSpace by remember { mutableStateOf("") }

    // Get available storage space on launch
    LaunchedEffect(Unit) {
        availableSpace = fileManager.getFormattedAvailableSpace()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        AudioPermissionHandler(
            onPermissionGranted = {
                // Permission granted - user can now select files
            },
            onPermissionDenied = {
                scope.launch {
                    snackbarHostState.showSnackbar(
                        "Permission denied. Cannot access audio files."
                    )
                }
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "File Manager Example",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )

                // Available storage space
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "Available Storage",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = availableSpace,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // File picker button
                AudioFilePicker(
                    onFileSelected = { uri ->
                        selectedFileUri = uri
                        isLoading = true

                        scope.launch {
                            val metadata = fileManager.readAudioFileMetadata(uri)
                            fileMetadata = metadata
                            isLoading = false

                            if (metadata != null) {
                                snackbarHostState.showSnackbar(
                                    "File loaded: ${metadata.displayName}"
                                )
                            } else {
                                snackbarHostState.showSnackbar(
                                    "Error reading file metadata"
                                )
                            }
                        }
                    },
                    onError = { error ->
                        scope.launch {
                            snackbarHostState.showSnackbar("Error: $error")
                        }
                    }
                ) { launchPicker ->
                    Button(
                        onClick = launchPicker,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Select Audio File")
                    }
                }

                // Loading indicator
                if (isLoading) {
                    CircularProgressIndicator()
                }

                // Display file metadata
                fileMetadata?.let { metadata ->
                    Card(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = "File Information",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            InfoRow("Name:", metadata.displayName)
                            InfoRow("Size:", metadata.getFormattedSize())
                            InfoRow("Type:", metadata.mimeType ?: "Unknown")
                            metadata.getFormattedDuration()?.let { duration ->
                                InfoRow("Duration:", duration)
                            }
                            InfoRow("Extension:", metadata.getExtension())
                        }
                    }
                }

                // Save processed file button
                selectedFileUri?.let { uri ->
                    Button(
                        onClick = {
                            isLoading = true
                            scope.launch {
                                val fileName = fileManager.generateTimestampedFilename("processed")
                                val result = fileManager.saveProcessedFile(
                                    inputUri = uri,
                                    outputFileName = fileName,
                                    extension = "mp3"
                                )

                                isLoading = false

                                when (result) {
                                    is FileManager.FileOperationResult.Success -> {
                                        snackbarHostState.showSnackbar(result.message)

                                        // Calculate storage saved
                                        val savings = fileManager.calculateStorageSaved(
                                            uri,
                                            result.uri
                                        )
                                        savings?.let { (bytes, percentage) ->
                                            snackbarHostState.showSnackbar(
                                                "Saved ${formatFileSize(bytes)} (${String.format("%.1f", percentage)}%)"
                                            )
                                        }
                                    }
                                    is FileManager.FileOperationResult.Error -> {
                                        snackbarHostState.showSnackbar(
                                            "Error: ${result.message}"
                                        )
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Processed File")
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

/**
 * Example showing how to use FileManager in a ViewModel.
 */
class FileManagerViewModel(
    private val fileManager: FileManager
) {
    private var _selectedFile = mutableStateOf<FileManager.AudioFileMetadata?>(null)
    val selectedFile: FileManager.AudioFileMetadata? get() = _selectedFile.value

    private var _isLoading = mutableStateOf(false)
    val isLoading: Boolean get() = _isLoading.value

    suspend fun loadAudioFile(uri: Uri): Boolean {
        _isLoading.value = true
        return try {
            val metadata = fileManager.readAudioFileMetadata(uri)
            _selectedFile.value = metadata
            metadata != null
        } catch (e: Exception) {
            false
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun saveProcessedFile(
        inputUri: Uri,
        fileName: String,
        extension: String
    ): FileManager.FileOperationResult {
        _isLoading.value = true
        return try {
            fileManager.saveProcessedFile(inputUri, fileName, extension)
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun calculateStorageSavings(
        originalUri: Uri,
        processedUri: Uri
    ): Pair<Long, Double>? {
        return fileManager.calculateStorageSaved(originalUri, processedUri)
    }

    fun getAvailableSpace(): String {
        return fileManager.getFormattedAvailableSpace()
    }

    suspend fun deleteFile(uri: Uri): Boolean {
        return fileManager.deleteFile(uri)
    }

    suspend fun listAllProcessedFiles(): List<Uri> {
        return fileManager.listProcessedFiles()
    }
}

/**
 * Comprehensive example showing all FileManager capabilities.
 */
suspend fun demonstrateFileManagerCapabilities(
    fileManager: FileManager,
    audioUri: Uri
): String {
    val results = StringBuilder()

    // 1. Read file metadata
    results.appendLine("=== Reading File Metadata ===")
    val metadata = fileManager.readAudioFileMetadata(audioUri)
    if (metadata != null) {
        results.appendLine("Name: ${metadata.displayName}")
        results.appendLine("Size: ${metadata.getFormattedSize()}")
        results.appendLine("Type: ${metadata.mimeType}")
        results.appendLine("Duration: ${metadata.getFormattedDuration()}")
        results.appendLine()
    }

    // 2. Check if valid audio file
    results.appendLine("=== Validating Audio File ===")
    val isValid = fileManager.isValidAudioFile(audioUri)
    results.appendLine("Is valid audio: $isValid")
    results.appendLine()

    // 3. Save processed file
    results.appendLine("=== Saving Processed File ===")
    val fileName = fileManager.generateTimestampedFilename("trimmed")
    val saveResult = fileManager.saveProcessedFile(
        inputUri = audioUri,
        outputFileName = fileName,
        extension = "mp3"
    )
    when (saveResult) {
        is FileManager.FileOperationResult.Success -> {
            results.appendLine("Success: ${saveResult.message}")
            results.appendLine("Saved to: ${saveResult.uri}")

            // 4. Calculate storage saved
            results.appendLine()
            results.appendLine("=== Calculating Storage Saved ===")
            val savings = fileManager.calculateStorageSaved(audioUri, saveResult.uri)
            if (savings != null) {
                val (bytes, percentage) = savings
                results.appendLine("Bytes saved: ${formatFileSize(bytes)}")
                results.appendLine("Percentage saved: ${String.format("%.1f%%", percentage)}")
            }
        }
        is FileManager.FileOperationResult.Error -> {
            results.appendLine("Error: ${saveResult.message}")
        }
    }
    results.appendLine()

    // 5. Get available storage
    results.appendLine("=== Storage Information ===")
    results.appendLine("Available space: ${fileManager.getFormattedAvailableSpace()}")
    results.appendLine()

    // 6. List all processed files
    results.appendLine("=== Processed Files ===")
    val processedFiles = fileManager.listProcessedFiles()
    results.appendLine("Total processed files: ${processedFiles.size}")
    processedFiles.take(5).forEach { uri ->
        val fileMetadata = fileManager.readAudioFileMetadata(uri)
        results.appendLine("- ${fileMetadata?.displayName} (${fileMetadata?.getFormattedSize()})")
    }

    return results.toString()
}
