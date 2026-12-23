package com.skypulse.flighttracker.feature.flights.sheets

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.ui.design.controls.SheetHeader
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Offline Boarding Pass Barcode Vault ("Gate Mode").
 * Renders scannable Aztec / QR / PDF417 barcodes locally using `com.google.zxing:core`
 * with automatic max screen brightness while open and clean restoration on dismiss.
 */
@Composable
fun GatePassBarcodeSheet(
    flight: Flight,
    use24HourClock: Boolean = true,
    onClose: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    val context = LocalContext.current
    val bcbpRaw = flight.bcbpRaw.orEmpty()
    val format = remember(flight.bcbpFormat) { resolveBarcodeFormat(flight.bcbpFormat) }

    var bitmap by remember(bcbpRaw, format) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(bcbpRaw, format) { mutableStateOf(false) }

    // Temporarily boost screen brightness to 100% for airport optical scanners & restore on exit.
    DisposableEffect(context) {
        val window = context.findActivity()?.window
        val previousBrightness = window?.attributes?.screenBrightness
        if (window != null) {
            val lp = window.attributes
            lp.screenBrightness = 1.0f
            window.attributes = lp
        }
        onDispose {
            if (window != null && previousBrightness != null) {
                val lp = window.attributes
                lp.screenBrightness = previousBrightness
                window.attributes = lp
            }
        }
    }

    LaunchedEffect(bcbpRaw, format) {
        failed = false
        bitmap = null
        if (bcbpRaw.isBlank()) {
            failed = true
            return@LaunchedEffect
        }
        val rendered = withContext(Dispatchers.Default) {
            runCatching {
                val isLinear2D = format == BarcodeFormat.PDF_417
                val width = if (isLinear2D) 960 else 640
                val height = if (isLinear2D) 280 else 640
                val matrix = encodeBcbpMatrix(bcbpRaw, format, width, height)
                bitMatrixToBitmap(matrix)
            }.getOrNull()
        }
        if (rendered != null) {
            bitmap = rendered
        } else {
            failed = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SheetHeader(
            title = "Gate Mode",
            subtitle = "Offline boarding pass · Max brightness active",
            onClose = onClose
        )

        // Flight & Passenger summary card
        Surface(
            color = colors.cardSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, colors.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = flight.passengerName.ifBlank { "Passenger" },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${flight.flightNumber} · ${flight.origin.iata} → ${flight.destination.iata}",
                            fontSize = 12.sp,
                            color = colors.textSecondary
                        )
                    }
                    Surface(
                        color = colors.cyan.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = format.name.replace('_', ' '),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.cyan,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PassMetaItem(label = "SEAT", value = flight.seat.ifBlank { "—" })
                    PassMetaItem(label = "GATE", value = flight.gate.ifBlank { "—" })
                    PassMetaItem(
                        label = "BOARDING",
                        value = flight.formatBoardingTime(use24HourClock)
                    )
                    PassMetaItem(label = "PNR", value = flight.bookingRef.ifBlank { "—" })
                }
            }
        }

        // Pure white quiet-zone barcode card for reliable gate optical scanning
        Surface(
            color = Color.White,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, Color(0xFFE5E7EB)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                contentAlignment = Alignment.Center
            ) {
                when {
                    bitmap != null -> {
                        val bmp = bitmap!!
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Boarding pass barcode",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (format == BarcodeFormat.PDF_417) Modifier.height(140.dp)
                                    else Modifier.size(232.dp)
                                )
                        )
                    }
                    failed -> {
                        Text(
                            text = "Unable to render barcode from stored pass data.",
                            color = Color(0xFF374151),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                    else -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = Color(0xFF111827),
                            strokeWidth = 2.5.dp
                        )
                    }
                }
            }
        }

        Text(
            text = "Brightness automatically restores when you close Gate Mode.",
            fontSize = 11.sp,
            color = colors.textMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun PassMetaItem(label: String, value: String) {
    val colors = SkyPulseTheme.colors
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = colors.textMuted
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary
        )
    }
}

internal fun resolveBarcodeFormat(rawFormat: String?): BarcodeFormat =
    when (rawFormat?.trim()?.uppercase(Locale.ROOT)) {
        "QR", "QR_CODE" -> BarcodeFormat.QR_CODE
        "PDF417", "PDF_417" -> BarcodeFormat.PDF_417
        else -> BarcodeFormat.AZTEC
    }

internal fun encodeBcbpMatrix(
    content: String,
    format: BarcodeFormat,
    width: Int = 640,
    height: Int = 640
): BitMatrix = MultiFormatWriter().encode(content, format, width, height)

private fun bitMatrixToBitmap(matrix: BitMatrix): Bitmap {
    val w = matrix.width
    val h = matrix.height
    val pixels = IntArray(w * h)
    for (y in 0 until h) {
        val offset = y * w
        for (x in 0 until w) {
            pixels[offset + x] = if (matrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE
        }
    }
    return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
