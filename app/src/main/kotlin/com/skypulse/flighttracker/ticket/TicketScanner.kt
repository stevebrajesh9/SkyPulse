package com.skypulse.flighttracker.ticket

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.skypulse.flighttracker.model.ParsedTicketResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * On-device ticket uploader & scanner.
 * Accepts either a PDF e-ticket (scans up to [MAX_PDF_PAGES] pages) or a boarding pass image.
 * Runs ML Kit Barcode Scanning (IATA BCBP PDF417/Aztec/QR) first, then falls back to ML Kit OCR.
 */
class TicketScanner(private val context: Context) {

    private val barcodeOptions = BarcodeScannerOptions.Builder()
        .setBarcodeFormats(
            Barcode.FORMAT_PDF417,
            Barcode.FORMAT_AZTEC,
            Barcode.FORMAT_QR_CODE,
            Barcode.FORMAT_DATA_MATRIX
        )
        .build()

    suspend fun scanTicketUri(uri: Uri): Result<ParsedTicketResult> = withContext(Dispatchers.IO) {
        runCatching {
            val pages = decodeUriToBitmaps(uri)
            if (pages.isEmpty()) {
                error("Could not read selected file. Please pick a PDF e-ticket or image.")
            }

            val barcodeScanner = BarcodeScanning.getClient(barcodeOptions)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val ocrBuilder = StringBuilder()

            try {
                // Step 1: Try IATA Boarding Pass barcode scan across pages (highest accuracy)
                for (bitmap in pages) {
                    val inputImage = InputImage.fromBitmap(bitmap, 0)
                    val barcodes = runCatching { barcodeScanner.process(inputImage).awaitResult() }
                        .getOrDefault(emptyList())
                    for (barcode in barcodes) {
                        val raw = barcode.rawValue ?: continue
                        val parsed = TicketTextExtractor.parseIataBcbp(raw)
                        if (parsed != null) {
                            val ocrBoarding = runCatching { recognizer.process(inputImage).awaitResult().text }
                                .getOrNull()
                                ?.let(TicketTextExtractor::extractBoardingTime)
                            return@runCatching if (ocrBoarding != null) {
                                parsed.copy(
                                    boardingTime = ocrBoarding,
                                    rawSummary = "${parsed.rawSummary} • Boarding $ocrBoarding"
                                )
                            } else {
                                parsed
                            }
                        }
                    }
                }

                // Step 2: Fall back to on-device ML Kit OCR text extraction across pages
                for (bitmap in pages) {
                    val inputImage = InputImage.fromBitmap(bitmap, 0)
                    val visionText = recognizer.process(inputImage).awaitResult()
                    if (visionText.text.isNotBlank()) {
                        ocrBuilder.appendLine(visionText.text)
                    }
                }
            } finally {
                runCatching { barcodeScanner.close() }
                runCatching { recognizer.close() }
                pages.forEach { if (!it.isRecycled) it.recycle() }
            }

            val fullText = ocrBuilder.toString().trim()
            if (fullText.isBlank()) {
                error("No readable flight text or barcode detected in this ticket.")
            }
            TicketTextExtractor.extractFromOcrText(fullText)
        }
    }

    private fun decodeUriToBitmaps(uri: Uri): List<Bitmap> {
        val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
        val isPdf = mime.contains("pdf") || uri.toString().lowercase().endsWith(".pdf")
        return if (isPdf) {
            renderPdfPages(uri)
        } else {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
                // Downsample large 12–200 MP camera photos to avoid OOM while keeping barcodes sharp.
                val longest = max(info.size.width, info.size.height)
                if (longest > MAX_IMAGE_DIM) {
                    val scale = MAX_IMAGE_DIM.toFloat() / longest.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).roundToInt().coerceAtLeast(1),
                        (info.size.height * scale).roundToInt().coerceAtLeast(1)
                    )
                }
            }
            listOf(bitmap)
        }
    }

    private fun renderPdfPages(uri: Uri): List<Bitmap> {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return emptyList()
        val bitmaps = mutableListOf<Bitmap>()
        try {
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val count = renderer.pageCount.coerceAtMost(MAX_PDF_PAGES)
                    for (i in 0 until count) {
                        renderer.openPage(i).use { page ->
                            val rawW = page.width.coerceAtLeast(1)
                            val rawH = page.height.coerceAtLeast(1)
                            // Uniform scale preserving aspect ratio (no stretching)
                            val scale = (TARGET_PDF_LONGEST.toFloat() / max(rawW, rawH).toFloat())
                                .coerceIn(1.0f, 3.0f)
                            val width = (rawW * scale).roundToInt().coerceAtLeast(1)
                            val height = (rawH * scale).roundToInt().coerceAtLeast(1)
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            val canvas = Canvas(bitmap)
                            canvas.drawColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmaps.add(bitmap)
                        }
                    }
                }
            }
            return bitmaps
        } catch (e: Exception) {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
            throw e
        }
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exc ->
            if (cont.isActive) cont.resumeWithException(exc)
        }
        addOnCanceledListener {
            cont.cancel()
        }
    }

    private companion object {
        const val MAX_PDF_PAGES = 3
        const val MAX_IMAGE_DIM = 2400
        const val TARGET_PDF_LONGEST = 2200
    }
}
