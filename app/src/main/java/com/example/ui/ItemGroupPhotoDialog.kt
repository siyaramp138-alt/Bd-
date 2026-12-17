package com.example.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.LocalAppLanguage
import com.example.data.OrderPhotoHelper
import com.example.data.bi
import com.example.data.biText
import kotlinx.coroutines.launch

/**
 * Displays an Item Group folder cover photo if available (custom group photo or fallback item photo),
 * otherwise renders a clean Material 3 folder badge.
 */
@Composable
fun ItemGroupCoverThumbnail(
    photoBase64: String,
    folderName: String,
    isSubGroup: Boolean = false,
    isNewItemsFolder: Boolean = false,
    size: Dp = 54.dp,
    onClick: (() -> Unit)? = null
) {
    IosFolderIcon(
        photoBase64 = photoBase64,
        folderName = folderName,
        isSubGroup = isSubGroup,
        isNewItemsFolder = isNewItemsFolder,
        size = size,
        onClick = onClick
    )
}

/**
 * Dialog to set, update, or remove a custom cover photo for an Item Group folder
 * using in-app CameraX or Android's zero-permission Photo Picker (PickVisualMedia).
 */
@Composable
fun ItemGroupPhotoEditorDialog(
    groupName: String,
    existingPhotoBase64: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSavePhoto: (String) -> Unit,
    onRemovePhoto: () -> Unit,
    onError: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val scope = rememberCoroutineScope()

    var draftPhotoBase64 by remember(groupName, existingPhotoBase64) {
        mutableStateOf(existingPhotoBase64)
    }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var showCameraX by remember { mutableStateOf(false) }

    val previewBitmap = remember(draftPhotoBase64) {
        OrderPhotoHelper.decodeBase64ToBitmap(draftPhotoBase64)?.asImageBitmap()
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isProcessingPhoto = true
                OrderPhotoHelper.encodeUriToCompressedBase64(context, uri)
                    .onSuccess { encoded -> draftPhotoBase64 = encoded }
                    .onFailure { err ->
                        onError(
                            err.message ?: biText(
                                lang,
                                "Could not load selected photo.",
                                "चुनी गई फोटो लोड नहीं हो सकी।"
                            )
                        )
                    }
                isProcessingPhoto = false
            }
        }
    }

    if (showCameraX) {
        CameraXCaptureScreen(
            title = bi("Group Photo: $groupName", "ग्रुप फोटो: $groupName"),
            onPhotoCaptured = { file ->
                showCameraX = false
                scope.launch {
                    isProcessingPhoto = true
                    OrderPhotoHelper.encodeFileToCompressedBase64(context, file)
                        .onSuccess { encoded -> draftPhotoBase64 = encoded }
                        .onFailure { err ->
                            onError(
                                err.message ?: biText(
                                    lang,
                                    "Could not process captured photo.",
                                    "कैमरा फोटो सेव नहीं हो सकी।"
                                )
                            )
                        }
                    isProcessingPhoto = false
                }
            },
            onPickFromGallery = {
                showCameraX = false
                galleryPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDismiss = { showCameraX = false }
        )
        return
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy && !isProcessingPhoto) onDismiss() },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = bi("Item Group Photo", "आइटम ग्रुप फोटो"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = groupName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isProcessingPhoto -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                                    Text(
                                        text = bi("Processing photo...", "फोटो तैयार हो रही है..."),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            previewBitmap != null -> {
                                Image(
                                    bitmap = previewBitmap,
                                    contentDescription = groupName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(18.dp))
                                )
                            }
                            else -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AddAPhoto,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                    Text(
                                        text = bi(
                                            "Add a cover photo for this Item Group",
                                            "इस आइटम ग्रुप के लिए कवर फोटो जोड़ें"
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = { showCameraX = true },
                        enabled = !isBusy && !isProcessingPhoto,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("group_photo_camera_button")
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(bi("Camera", "कैमरा"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = {
                            galleryPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isBusy && !isProcessingPhoto,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("group_photo_gallery_button")
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(bi("Gallery", "गैलरी"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (existingPhotoBase64.isNotBlank()) {
                    Text(
                        text = bi(
                            "Saved group photo cannot be deleted.",
                            "एक बार डाली गई ग्रुप फोटो डिलीट नहीं हो सकती।"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (draftPhotoBase64.isNotBlank()) {
                        onSavePhoto(draftPhotoBase64)
                    }
                },
                enabled = !isBusy && !isProcessingPhoto && draftPhotoBase64.isNotBlank() && draftPhotoBase64 != existingPhotoBase64,
                modifier = Modifier.testTag("group_photo_save_button")
            ) {
                Text(bi("Save Photo", "फोटो सेव करें"))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy && !isProcessingPhoto
            ) {
                Text(bi("Cancel", "रद्द करें"))
            }
        }
    )
}
