package com.hangvago.organrecorder.ui.components

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.PermissionState
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale

/**
 * A composable that handles audio storage permissions for different Android versions.
 *
 * This composable manages the permission request flow for reading audio files:
 * - Android 13+ (API 33+): Requests READ_MEDIA_AUDIO permission
 * - Android 6-12 (API 23-32): Requests READ_EXTERNAL_STORAGE permission
 * - Shows rationale dialog when needed
 * - Handles permission denial with option to open app settings
 *
 * @param onPermissionGranted Callback invoked when permission is granted
 * @param onPermissionDenied Callback invoked when permission is permanently denied
 * @param showRationaleDialog Whether to show a rationale dialog before requesting permission
 * @param content The content to display when permission is granted
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun AudioPermissionHandler(
    onPermissionGranted: () -> Unit = {},
    onPermissionDenied: () -> Unit = {},
    showRationaleDialog: Boolean = true,
    content: @Composable () -> Unit
) {
    // Determine which permission to request based on Android version
    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionState = rememberPermissionState(permission)

    AudioPermissionHandlerContent(
        permissionState = permissionState,
        onPermissionGranted = onPermissionGranted,
        onPermissionDenied = onPermissionDenied,
        showRationaleDialog = showRationaleDialog,
        content = content
    )
}

/**
 * Internal composable that handles the permission state logic.
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
private fun AudioPermissionHandlerContent(
    permissionState: PermissionState,
    onPermissionGranted: () -> Unit,
    onPermissionDenied: () -> Unit,
    showRationaleDialog: Boolean,
    content: @Composable () -> Unit
) {
    var showRationale by remember { mutableStateOf(false) }
    var showDeniedDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // Check permission status and invoke callbacks
    LaunchedEffect(permissionState.status) {
        if (permissionState.status.isGranted) {
            onPermissionGranted()
        }
    }

    when {
        // Permission is granted - show the content
        permissionState.status.isGranted -> {
            content()
        }

        // Should show rationale before requesting
        permissionState.status.shouldShowRationale && showRationaleDialog -> {
            showRationale = true
        }

        // Permission not granted - show permission request UI
        else -> {
            PermissionRequestScreen(
                onRequestPermission = {
                    if (permissionState.status.shouldShowRationale && showRationaleDialog) {
                        showRationale = true
                    } else {
                        permissionState.launchPermissionRequest()
                    }
                },
                onDismiss = {
                    showDeniedDialog = true
                    onPermissionDenied()
                }
            )
        }
    }

    // Rationale dialog
    if (showRationale) {
        PermissionRationaleDialog(
            onConfirm = {
                showRationale = false
                permissionState.launchPermissionRequest()
            },
            onDismiss = {
                showRationale = false
                showDeniedDialog = true
                onPermissionDenied()
            }
        )
    }

    // Permission denied dialog
    if (showDeniedDialog) {
        PermissionDeniedDialog(
            onOpenSettings = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
                context.startActivity(intent)
                showDeniedDialog = false
            },
            onDismiss = {
                showDeniedDialog = false
            }
        )
    }
}

/**
 * Screen displayed when permission is not granted, prompting the user to grant it.
 */
@Composable
private fun PermissionRequestScreen(
    onRequestPermission: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = "Permission Required",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(16.dp)
        )

        Text(
            text = "Permission Required",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "This app needs permission to access your audio files to trim silence from recordings.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onRequestPermission,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Grant Permission")
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Not Now")
        }
    }
}

/**
 * Dialog explaining why the permission is needed (rationale).
 */
@Composable
private fun PermissionRationaleDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Permission Info"
            )
        },
        title = {
            Text(
                text = "Audio Access Permission",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column {
                Text(
                    text = "Organ Recorder needs access to your audio files to:",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "• Read and analyze audio recordings\n" +
                            "• Detect and remove silence from audio\n" +
                            "• Save processed files to your device\n" +
                            "• Calculate storage space saved",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Your audio files will only be processed locally on your device. " +
                            "No data is sent to external servers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text("Allow")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Deny")
            }
        }
    )
}

/**
 * Dialog shown when permission is denied, offering to open app settings.
 */
@Composable
private fun PermissionDeniedDialog(
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Permission Denied",
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                text = "Permission Denied",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = "Without audio access permission, the app cannot read or process your audio files. " +
                        "You can grant permission in the app settings.",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(onClick = onOpenSettings) {
                Text("Open Settings")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

/**
 * A utility composable that launches a file picker for selecting audio files.
 *
 * This uses the Storage Access Framework (SAF) which doesn't require storage permissions
 * on Android 10+ for files selected by the user.
 *
 * @param onFileSelected Callback invoked when a file is selected with the file URI
 * @param onError Callback invoked when an error occurs
 * @param content The content that triggers the file picker, receives a lambda to launch the picker
 */
@Composable
fun AudioFilePicker(
    onFileSelected: (Uri) -> Unit,
    onError: (String) -> Unit = {},
    content: @Composable (launchPicker: () -> Unit) -> Unit
) {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            onFileSelected(uri)
        } else {
            onError("No file selected")
        }
    }

    content {
        try {
            // Request audio files only
            launcher.launch("audio/*")
        } catch (e: Exception) {
            onError("Error launching file picker: ${e.message}")
        }
    }
}

/**
 * A utility composable for picking multiple audio files at once.
 *
 * @param onFilesSelected Callback invoked when files are selected with the list of URIs
 * @param onError Callback invoked when an error occurs
 * @param content The content that triggers the file picker, receives a lambda to launch the picker
 */
@Composable
fun MultipleAudioFilePicker(
    onFilesSelected: (List<Uri>) -> Unit,
    onError: (String) -> Unit = {},
    content: @Composable (launchPicker: () -> Unit) -> Unit
) {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            onFilesSelected(uris)
        } else {
            onError("No files selected")
        }
    }

    content {
        try {
            // Request audio files only
            launcher.launch("audio/*")
        } catch (e: Exception) {
            onError("Error launching file picker: ${e.message}")
        }
    }
}

/**
 * A utility composable for creating/saving a file using Storage Access Framework.
 *
 * @param fileName The suggested file name
 * @param mimeType The MIME type of the file (e.g., "audio/mpeg")
 * @param onFileCreated Callback invoked when a save location is selected with the URI
 * @param onError Callback invoked when an error occurs
 * @param content The content that triggers the file creator, receives a lambda to launch it
 */
@Composable
fun AudioFileSaver(
    fileName: String,
    mimeType: String = "audio/*",
    onFileCreated: (Uri) -> Unit,
    onError: (String) -> Unit = {},
    content: @Composable (launchSaver: () -> Unit) -> Unit
) {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(mimeType)
    ) { uri: Uri? ->
        if (uri != null) {
            onFileCreated(uri)
        } else {
            onError("No save location selected")
        }
    }

    content {
        try {
            launcher.launch(fileName)
        } catch (e: Exception) {
            onError("Error launching file saver: ${e.message}")
        }
    }
}

/**
 * Preview/Example usage of permission handling with file picking.
 */
@Composable
fun PermissionHandlerExample(
    onFileSelected: (Uri) -> Unit
) {
    AudioPermissionHandler(
        onPermissionGranted = {
            // Permission granted - can now access audio files
        },
        onPermissionDenied = {
            // Permission denied - handle accordingly
        }
    ) {
        // Content shown when permission is granted
        AudioFilePicker(
            onFileSelected = onFileSelected,
            onError = { error ->
                // Handle error
            }
        ) { launchPicker ->
            Button(onClick = launchPicker) {
                Text("Select Audio File")
            }
        }
    }
}
