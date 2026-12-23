package com.skypulse.flighttracker.feature.importexport.ticket.scanner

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
import com.skypulse.flighttracker.feature.importexport.ticket.parser.MultiFlightTicketParser
import com.skypulse.flighttracker.feature.importexport.ticket.parser.MultiFlightTicketResult
import com.skypulse.flighttracker.core.model.flight.ParsedTicketResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.roundToInt
import com.skypulse.flighttracker.feature.importexport.ticket.parser.OcrLineBox
import com.skypulse.flighttracker.feature.importexport.ticket.parser.TicketTextExtractor
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.util.concurrent.atomic.AtomicBoolean

/**
 * On-device ticket uploader & scanner.
 * Accepts either a PDF e-ticket (iterating EVERY page sequentially with per-page bitmap recycling
 * to stay memory-safe on low-RAM phones) or a boarding pass image.
 * Runs ML Kit Barcode Scanning (IATA BCBP PDF417/Aztec/QR/DataMatrix) and ML Kit OCR off the main thread.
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

    /**
     * Scans a ticket URI and returns the primary (first) flight leg as [ParsedTicketResult].
     * For multi-leg itineraries, prefer [scanTicketAllLegs].
     */
    suspend fun scanTicketUri(uri: Uri): Result<ParsedTicketResult> =
        scanTicketAllLegs(uri).mapCatching { result ->
            result.primaryLeg?.toParsedTicketResult()
                ?: error("No readable flight text or barcode detected in this ticket.")
        }

    /**
     * Scans EVERY page of a PDF e-ticket (no 3-page cap) or a boarding pass image,
     * decoding all multi-leg `M1`–`M9` barcodes and segmenting OCR text into a deduplicated,
     * chronologically sorted [MultiFlightTicketResult].
     */
    suspend fun scanTicketAllLegs(uri: Uri): Result<MultiFlightTicketResult> = withContext(Dispatchers.IO) {
        runCatching {
            val barcodeScanner = BarcodeScanning.getClient(barcodeOptions)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val barcodePayloads = mutableListOf<String>()
            val ocrPages = mutableListOf<String>()

            suspend fun processPageBitmap(bitmap: Bitmap) {
                currentCoroutineContext().ensureActive()
                val inputImage = InputImage.fromBitmap(bitmap, 0)
                val barcodes = runCatching { barcodeScanner.process(inputImage).awaitResult() }
                    .getOrDefault(emptyList())
                for (barcode in barcodes) {
                    val raw = barcode.rawValue ?: continue
                    if (raw.isNotBlank()) barcodePayloads.add(raw)
                }
                val visionText = runCatching { recognizer.process(inputImage).awaitResult() }.getOrNull()
                if (visionText != null) {
                    val lineBoxes = visionText.textBlocks.flatMap { block ->
                        block.lines.mapNotNull { line ->
                            val box = line.boundingBox
                            if (box != null && line.text.isNotBlank()) {
                                OcrLineBox(
                                    text = line.text,
                                    left = box.left,
                                    top = box.top,
                                    right = box.right,
                                    bottom = box.bottom
                                )
                            } else null
                        }
                    }
                    val pageText = if (lineBoxes.isNotEmpty()) {
                        TicketTextExtractor.reconstructSpatialText(lineBoxes)
                    } else {
                        visionText.text
                    }
                    if (pageText.isNotBlank()) {
                        ocrPages.add(pageText)
                    }
                }
            }

            try {
                val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
                val isPdf = mime.contains("pdf") || uri.toString().lowercase().endsWith(".pdf")

                if (isPdf) {
                    // 1. Try instant, exact digital PDF text extraction via pdfbox-android (lazy IO init)
                    val digitalText = extractDigitalPdfText(uri)
                    if (shouldPreferDigitalPdfText(digitalText)) {
                        val digitalResult = MultiFlightTicketParser.parseMultiPageTicket(
                            barcodePayloads = emptyList(),
                            ocrPages = listOf(digitalText.orEmpty())
                        )
                        if (digitalResult.legs.any { it.canImport }) {
                            return@runCatching digitalResult
                        }
                    }

                    // 2. Fallback to existing PdfRenderer + ML Kit OCR + Barcode pipeline
                    val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                        ?: error("Could not read selected file. Please pick a PDF e-ticket or image.")
                    var renderedAny = false
                    pfd.use { descriptor ->
                        PdfRenderer(descriptor).use { renderer ->
                            val totalPages = renderer.pageCount
                            for (pageIndex in 0 until totalPages) {
                                currentCoroutineContext().ensureActive()
                                val bitmap = renderSinglePdfPage(renderer, pageIndex)
                                try {
                                    renderedAny = true
                                    processPageBitmap(bitmap)
                                } finally {
                                    if (!bitmap.isRecycled) bitmap.recycle()
                                }
                            }
                        }
                    }
                    if (!renderedAny) {
                        error("Could not read selected PDF. Please pick a valid e-ticket or image.")
                    }
                } else {
                    val bitmap = decodeImageUri(uri)
                    try {
                        processPageBitmap(bitmap)
                    } finally {
                        if (!bitmap.isRecycled) bitmap.recycle()
                    }
                }
            } finally {
                runCatching { barcodeScanner.close() }
                runCatching { recognizer.close() }
            }

            if (barcodePayloads.isEmpty() && ocrPages.isEmpty()) {
                error("No readable flight text or barcode detected in this ticket.")
            }

            val parsed = MultiFlightTicketParser.parseMultiPageTicket(
                barcodePayloads = barcodePayloads,
                ocrPages = ocrPages
            )
            if (parsed.legs.isEmpty()) {
                error("No readable flight text or barcode detected in this ticket.")
            }
            parsed
        }
    }

    private fun renderSinglePdfPage(renderer: PdfRenderer, pageIndex: Int): Bitmap {
        renderer.openPage(pageIndex).use { page ->
            val rawW = page.width.coerceAtLeast(1)
            val rawH = page.height.coerceAtLeast(1)
            // Memory-safe uniform scale preserving aspect ratio (~10-12 MB transient bitmap max).
            val scale = (TARGET_PDF_LONGEST.toFloat() / max(rawW, rawH).toFloat())
                .coerceIn(1.0f, 2.5f)
            val width = (rawW * scale).roundToInt().coerceAtLeast(1)
            val height = (rawH * scale).roundToInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return bitmap
        }
    }

    private fun decodeImageUri(uri: Uri): Bitmap {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
            // Downsample large 12-200 MP camera photos to avoid OOM while keeping barcodes sharp.
            val longest = max(info.size.width, info.size.height)
            if (longest > MAX_IMAGE_DIM) {
                val scale = MAX_IMAGE_DIM.toFloat() / longest.toFloat()
                decoder.setTargetSize(
                    (info.size.width * scale).roundToInt().coerceAtLeast(1),
                    (info.size.height * scale).roundToInt().coerceAtLeast(1)
                )
            }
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

    private fun extractDigitalPdfText(uri: Uri): String? {
        return runCatching {
            if (pdfBoxInitialized.compareAndSet(false, true)) {
                PDFBoxResourceLoader.init(context.applicationContext)
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                PDDocument.load(stream).use { doc ->
                    val maxPages = minOf(doc.numberOfPages, MAX_DIGITAL_PDF_PAGES)
                    if (maxPages <= 0) return@use null
                    val stripper = PDFTextStripper().apply {
                        sortByPosition = true
                        startPage = 1
                        endPage = maxPages
                    }
                    stripper.getText(doc)
                }
            }
        }.getOrNull()
    }

    companion object {
        private val pdfBoxInitialized = AtomicBoolean(false)
        private const val MAX_DIGITAL_PDF_PAGES = 6
        const val MIN_DIGITAL_PDF_CHARS = 60
        const val MAX_IMAGE_DIM = 2200
        const val TARGET_PDF_LONGEST = 2000

        /** Pure helper deciding whether extracted digital PDF text is rich enough to parse directly. */
        fun shouldPreferDigitalPdfText(text: String?): Boolean {
            if (text.isNullOrBlank()) return false
            val nonWs = text.count { !it.isWhitespace() }
            return nonWs >= MIN_DIGITAL_PDF_CHARS
        }
    }
}
