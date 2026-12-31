package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.DriverDocType
import com.example.i18n.tr
import com.example.media.DriverDocImageHelper
import com.example.ui.theme.TaxiNadorThemeExtras
import kotlinx.coroutines.launch

@Composable
fun DriverDocCaptureCard(
    docType: DriverDocType,
    imageBase64: String?,
    alreadyUploadedOnServer: Boolean = false,
    onImageCaptured: (String) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val brand = TaxiNadorThemeExtras.brandColors

    var isProcessing by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val previewBitmap = remember(imageBase64) {
        DriverDocImageHelper.decodeBase64ToImageBitmap(imageBase64)
    }

    fun processUri(uri: Uri) {
        scope.launch {
            isProcessing = true
            val encoded = DriverDocImageHelper.compressUriToBase64(context, uri)
            isProcessing = false
            if (encoded != null) {
                onImageCaptured(encoded)
            } else {
                onError("تعذر معالجة صورة ${docType.labelAr}. حاول بصورة أخرى أوضح.")
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            processUri(uri)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = runCatching {
                DriverDocImageHelper.createCameraCaptureUri(context, docType.key)
            }.getOrNull()
            if (uri != null) {
                pendingCameraUri = uri
                cameraLauncher.launch(uri)
            } else {
                onError("تعذر فتح الكاميرا على هذا الجهاز.")
            }
        } else {
            onError("تم رفض إذن الكاميرا. يمكنك اختيار الصورة من المعرض.")
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) processUri(uri)
    }

    fun launchCamera() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val uri = runCatching {
                DriverDocImageHelper.createCameraCaptureUri(context, docType.key)
            }.getOrNull()
            if (uri != null) {
                pendingCameraUri = uri
                cameraLauncher.launch(uri)
            } else {
                onError("تعذر فتح الكاميرا على هذا الجهاز.")
            }
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val isDone = !imageBase64.isNullOrBlank() || alreadyUploadedOnServer

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isDone) brand.emeraldOnline.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("doc_card_${docType.key}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    val docLabel = tr(docType.labelAr, docType.labelFr, docType.labelEn)
                    val docHint = tr(docType.hintAr, docType.hintFr, docType.hintEn)
                    Icon(
                        imageVector = when {
                            isDone -> Icons.Rounded.CheckCircle
                            docType == DriverDocType.TAXI_PHOTO -> Icons.Rounded.LocalTaxi
                            else -> Icons.Rounded.Badge
                        },
                        contentDescription = null,
                        tint = if (isDone) brand.emeraldOnline else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = docLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when {
                                !imageBase64.isNullOrBlank() -> tr(
                                    "تم التقاط الصورة وجاهزة للإرسال",
                                    "Photo capturée et prête à l'envoi",
                                    "Photo captured and ready to send"
                                )
                                alreadyUploadedOnServer -> tr(
                                    "مرفوعة مسبقاً (يمكنك تحديثها)",
                                    "Déjà envoyée (modifiable)",
                                    "Already uploaded (you can update it)"
                                )
                                else -> docHint
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isDone) brand.emeraldOnline else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (previewBitmap != null) {
                Image(
                    bitmap = previewBitmap,
                    contentDescription = docType.labelAr,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else if (isProcessing) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = ::launchCamera,
                    enabled = !isProcessing,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("camera_btn_${docType.key}")
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("تصوير", "Caméra", "Camera"), style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isProcessing,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("gallery_btn_${docType.key}")
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("اختيار صورة", "Galerie", "Gallery"), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
