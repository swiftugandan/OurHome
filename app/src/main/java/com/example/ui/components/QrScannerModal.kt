package com.example.ui.components

import androidx.camera.core.CameraSelector
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.share.InviteQrCodec
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ForestTealDark
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode

@Composable
fun LiveQrScannerModal(
    onCodeDetected: (String) -> Unit,
    onPickPhoto: () -> Unit,
    onTakeSnapshotFallback: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var torchEnabled by remember { mutableStateOf(false) }
    var hasDetected by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val barcodeScanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        BarcodeScanning.getClient(options)
    }

    val cameraController = remember(context) {
        LifecycleCameraController(context).apply {
            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
        }
    }

    DisposableEffect(lifecycleOwner, cameraController, barcodeScanner) {
        val analyzer = MlKitAnalyzer(
            listOf(barcodeScanner),
            CameraController.COORDINATE_SYSTEM_VIEW_REFERENCED,
            mainExecutor
        ) { result ->
            if (hasDetected) return@MlKitAnalyzer
            val barcodes = result?.getValue(barcodeScanner).orEmpty()
            val matchedCode = barcodes.firstNotNullOfOrNull { barcode ->
                InviteQrCodec.extractInviteCodeFromRawPayload(barcode.rawValue)
                    ?: InviteQrCodec.extractInviteCodeFromRawPayload(barcode.displayValue)
            }
            if (matchedCode != null) {
                hasDetected = true
                onCodeDetected(matchedCode)
            }
        }

        runCatching {
            cameraController.setImageAnalysisAnalyzer(mainExecutor, analyzer)
            cameraController.bindToLifecycle(lifecycleOwner)
        }.onFailure { err ->
            cameraError = err.localizedMessage ?: "Camera preview unavailable on this device."
        }

        onDispose {
            runCatching { cameraController.clearImageAnalysisAnalyzer() }
            runCatching { cameraController.unbind() }
            runCatching { barcodeScanner.close() }
        }
    }

    OurHomeFormModal(
        title = "Scan Household QR",
        subtitle = "Point your camera at an OurHome invite QR code",
        icon = Icons.Rounded.QrCodeScanner,
        iconBg = AmberGold.copy(alpha = 0.2f),
        iconTint = AmberGold,
        containerColor = ForestTealDark,
        contentColor = Color.White,
        headerActions = {
            if (cameraError == null) {
                IconButton(
                    onClick = {
                        torchEnabled = !torchEnabled
                        runCatching { cameraController.enableTorch(torchEnabled) }
                    }
                ) {
                    Icon(
                        imageVector = if (torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                        contentDescription = if (torchEnabled) "Turn off flashlight" else "Turn on flashlight",
                        tint = if (torchEnabled) AmberGold else Color.White
                    )
                }
            }
        },
        onDismiss = onDismiss,
        footer = {
            OutlinedButton(
                onClick = {
                    onDismiss()
                    onPickPhoto()
                },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp), tint = AmberGold)
                Spacer(Modifier.width(6.dp))
                Text("From Photo", color = Color.White, maxLines = 1)
            }
            Button(
                onClick = {
                    onDismiss()
                    onTakeSnapshotFallback()
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberGold,
                    contentColor = ForestTealDark
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Snap Still", fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    ) {
        if (cameraError != null) {
            Surface(
                color = Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCodeScanner,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = cameraError ?: "Camera unavailable",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Use 'Snap Still' or 'From Photo' below to scan the QR image.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            controller = cameraController
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Amber reticle corners inside preview
                Canvas(
                    modifier = Modifier
                        .fillMaxSize(0.68f)
                        .aspectRatio(1f)
                ) {
                    val len = size.minDimension * 0.2f
                    val stroke = 8f
                    drawRect(AmberGold, Offset(0f, 0f), Size(len, stroke))
                    drawRect(AmberGold, Offset(0f, 0f), Size(stroke, len))
                    drawRect(AmberGold, Offset(size.width - len, 0f), Size(len, stroke))
                    drawRect(AmberGold, Offset(size.width - stroke, 0f), Size(stroke, len))
                    drawRect(AmberGold, Offset(0f, size.height - stroke), Size(len, stroke))
                    drawRect(AmberGold, Offset(0f, size.height - len), Size(stroke, len))
                    drawRect(AmberGold, Offset(size.width - len, size.height - stroke), Size(len, stroke))
                    drawRect(AmberGold, Offset(size.width - stroke, size.height - len), Size(stroke, len))
                }
            }
        }
    }
}
