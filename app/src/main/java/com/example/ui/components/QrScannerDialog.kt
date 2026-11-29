package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.BaddelhaAccent
import com.example.ui.theme.BaddelhaPrimary
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Native CameraX + ZXing QR Scanner dialog for BADDELHA handover verification.
 * Extracts the 4-digit handover PIN from `BADDELHA:HANDOVER:<offerId>:<PIN>` or raw 4-digit codes.
 */
@Composable
fun QrScannerDialog(
    isArabic: Boolean,
    expectedOfferId: String,
    onCodeScanned: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequested by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        permissionRequested = true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = BaddelhaPrimary)
                        Text(
                            text = if (isArabic) "مسح كود التسليم (QR)" else "Scan Handover QR",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("qr_scanner_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = if (isArabic) "إغلاق" else "Close")
                    }
                }

                if (hasCameraPermission) {
                    Text(
                        text = if (isArabic) {
                            "وجّه الكاميرا نحو رمز QR الظاهر على شاشة المعلن لتأكيد الاستلام فوراً."
                        } else {
                            "Point your camera at the QR code on the owner's screen to verify handover."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(16.dp))
                    ) {
                        CameraQrPreview(
                            expectedOfferId = expectedOfferId,
                            onPinDetected = { pin ->
                                onCodeScanned(pin)
                            }
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(200.dp)
                                .border(3.dp, BaddelhaAccent, RoundedCornerShape(16.dp))
                        )
                    }
                } else {
                    Spacer(Modifier.height(8.dp))
                    Icon(
                        Icons.Rounded.QrCodeScanner,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = if (isArabic) {
                            "نحتاج إذن الكاميرا لمسح رمز QR الخاص بالتسليم. يمكنك أيضاً إدخال الكود المكون من 4 أرقام يدوياً."
                        } else {
                            "Camera permission is required to scan the handover QR code. You can also enter the 4-digit PIN manually."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier.testTag("qr_request_camera_button")
                    ) {
                        Text(if (isArabic) "السماح بالكاميرا" else "Allow Camera")
                    }
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("qr_manual_fallback_button")
                ) {
                    Text(if (isArabic) "إدخال الكود يدوياً" else "Enter PIN manually")
                }
            }
        }
    }
}

@Composable
private fun CameraQrPreview(
    expectedOfferId: String,
    onPinDetected: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val delivered = remember { AtomicBoolean(false) }
    val previewView = remember { PreviewView(context) }

    val reader = remember {
        MultiFormatReader().apply {
            setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)))
        }
    }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val disposed = AtomicBoolean(false)

        cameraProviderFuture.addListener({
            if (disposed.get()) return@addListener
            runCatching {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { imageAnalysis ->
                        imageAnalysis.setAnalyzer(executor) { imageProxy ->
                            decodeQrFromImageProxy(imageProxy, reader)?.let { raw ->
                                extractHandoverPin(raw, expectedOfferId)?.let { pin ->
                                    if (delivered.compareAndSet(false, true)) {
                                        mainExecutor.execute {
                                            if (!disposed.get()) onPinDetected(pin)
                                        }
                                    }
                                }
                            }
                        }
                    }

                cameraProvider.unbindAll()
                if (!disposed.get()) {
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis
                    )
                }
            }.onFailure { e ->
                Log.w("QrScannerDialog", "CameraX bind failed", e)
            }
        }, mainExecutor)

        onDispose {
            disposed.set(true)
            if (cameraProviderFuture.isDone) {
                runCatching { cameraProviderFuture.get().unbindAll() }
            }
            executor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize()
    )
}

private fun decodeQrFromImageProxy(imageProxy: ImageProxy, reader: MultiFormatReader): String? {
    return try {
        val plane = imageProxy.planes.firstOrNull() ?: return null
        val buffer = plane.buffer
        val rawBytes = ByteArray(buffer.remaining())
        buffer.get(rawBytes)
        val width = imageProxy.width
        val height = imageProxy.height
        val rowStride = plane.rowStride
        if (width <= 0 || height <= 0 || rowStride < width) return null

        val yData: ByteArray
        val dataWidth: Int
        if (rowStride == width && rawBytes.size >= width * height) {
            yData = rawBytes
            dataWidth = width
        } else {
            // Compact Y plane rows so last unpadded row never triggers PlanarYUVLuminanceSource bounds error
            yData = ByteArray(width * height)
            for (row in 0 until height) {
                val srcOffset = row * rowStride
                val available = (rawBytes.size - srcOffset).coerceAtLeast(0)
                val copyLen = minOf(width, available)
                if (copyLen > 0) {
                    System.arraycopy(rawBytes, srcOffset, yData, row * width, copyLen)
                }
            }
            dataWidth = width
        }

        val source = PlanarYUVLuminanceSource(
            yData,
            dataWidth,
            height,
            0,
            0,
            width,
            height,
            false
        )
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        reader.decodeWithState(bitmap)?.text
    } catch (_: Exception) {
        null
    } finally {
        reader.reset()
        imageProxy.close()
    }
}

internal fun extractHandoverPin(rawQr: String, expectedOfferId: String): String? {
    val trimmed = rawQr.trim()
    if (trimmed.matches(Regex("^\\d{4}$"))) return trimmed
    if (trimmed.startsWith("BADDELHA:HANDOVER:")) {
        val parts = trimmed.split(":")
        if (parts.size >= 4) {
            val offerPart = parts[2]
            val pinPart = parts[3]
            if (pinPart.matches(Regex("^\\d{4}$")) && (expectedOfferId.isBlank() || offerPart == expectedOfferId)) {
                return pinPart
            }
        }
    }
    return null
}
