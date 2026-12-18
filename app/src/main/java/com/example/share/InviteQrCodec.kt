package com.example.share

import android.graphics.Bitmap
import android.os.Build
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

object InviteQrCodec {

    private val CODE_PARAM_REGEX = Regex("""(?:code=|join/)([A-Za-z0-9]{6})(?:[&#/?\s]|$)""")
    private val SIX_CHAR_TOKEN_REGEX = Regex("""\b([A-Z0-9]{6})\b""")

    fun encodeMatrix(inviteCode: String): BitMatrix? {
        val normalized = inviteCode.trim().uppercase()
        if (normalized.isEmpty()) return null
        return runCatching {
            QRCodeWriter().encode(
                normalized,
                BarcodeFormat.QR_CODE,
                0,
                0,
                mapOf(
                    EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                    EncodeHintType.MARGIN to 0
                )
            )
        }.getOrNull()
    }

    fun extractInviteCodeFromRawPayload(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        CODE_PARAM_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let {
            return it.uppercase()
        }
        val upper = trimmed.uppercase()
        if (upper.length == 6 && upper.all { it.isLetterOrDigit() } && upper != "NONE") {
            return upper
        }
        val match = SIX_CHAR_TOKEN_REGEX.find(upper)?.groupValues?.getOrNull(1)
        return match?.takeIf { it != "NONE" && it != "OURHOM" }
    }

    suspend fun decodeInviteCodeFromBitmap(bitmap: Bitmap): String? = withContext(Dispatchers.Default) {
        val softwareBitmap = ensureSoftwareBitmap(bitmap)
        val scaled = scaleBitmapIfNeeded(softwareBitmap, maxDim = 1400)
        try {
            // 1. Try ML Kit on-device barcode scanner (best for angled/camera photos)
            decodeWithMlKit(scaled)?.let { return@withContext it }

            // 2. Try ZXing deterministic QR reader (works offline & in unit/Robolectric tests)
            decodeWithZxing(scaled)?.let { return@withContext it }

            null
        } finally {
            if (scaled !== softwareBitmap && scaled !== bitmap) scaled.recycle()
            if (softwareBitmap !== bitmap) softwareBitmap.recycle()
        }
    }

    private suspend fun decodeWithMlKit(bitmap: Bitmap): String? =
        suspendCancellableCoroutine { cont ->
            runCatching {
                val options = BarcodeScannerOptions.Builder()
                    .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                    .build()
                val scanner = BarcodeScanning.getClient(options)
                val image = InputImage.fromBitmap(bitmap, 0)
                scanner.process(image)
                    .addOnSuccessListener { barcodes ->
                        val decoded = barcodes.firstNotNullOfOrNull { barcode ->
                            extractInviteCodeFromRawPayload(barcode.rawValue)
                                ?: extractInviteCodeFromRawPayload(barcode.displayValue)
                        }
                        if (cont.isActive) cont.resume(decoded)
                        scanner.close()
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                        scanner.close()
                    }
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        }

    fun decodeWithZxing(bitmap: Bitmap): String? {
        val readable = ensureSoftwareBitmap(bitmap)
        val width = readable.width
        val height = readable.height
        if (width <= 0 || height <= 0) return null

        val pixels = IntArray(width * height)
        readable.getPixels(pixels, 0, width, 0, 0, width, height)
        val source = RGBLuminanceSource(width, height, pixels)
        val hints = mapOf(
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.ALSO_INVERTED to true
        )
        val reader = QRCodeReader()

        val candidates = listOf(
            BinaryBitmap(HybridBinarizer(source)),
            BinaryBitmap(GlobalHistogramBinarizer(source))
        )
        for (candidate in candidates) {
            val result = runCatching { reader.decode(candidate, hints) }.getOrNull()
            val extracted = extractInviteCodeFromRawPayload(result?.text)
            if (extracted != null) return extracted
            reader.reset()
        }
        return null
    }

    fun ensureSoftwareBitmap(bitmap: Bitmap): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
            return bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: bitmap
        }
        return if (bitmap.config != Bitmap.Config.ARGB_8888) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: bitmap
        } else {
            bitmap
        }
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        if (bitmap.width <= maxDim && bitmap.height <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height)
        val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }
}
