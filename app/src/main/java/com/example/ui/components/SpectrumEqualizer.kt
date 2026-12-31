package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalAppColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private const val SPECTRUM_BAR_COUNT = 28
private const val LED_SEGMENTS_PER_COLUMN = 22

// Classic LED Spectrum Analyzer palette matching the reference image
private val LedPanelBg = Color(0xFF050705)
private val LedPanelBorder = Color(0xFF1F2B20)
private val LedGreenBase = Color(0xFF00D647)
private val LedLime = Color(0xFF7BE818)
private val LedYellow = Color(0xFFF5E11B)
private val LedOrange = Color(0xFFFF8800)
private val LedRed = Color(0xFFFF3300)
private val LedFreqLabelColor = Color(0xFF6FA873)

private fun ledSegmentColor(rowFraction: Float): Color {
    return when {
        rowFraction < 0.48f -> LedGreenBase
        rowFraction < 0.64f -> lerp(LedGreenBase, LedLime, (rowFraction - 0.48f) / 0.16f)
        rowFraction < 0.78f -> lerp(LedLime, LedYellow, (rowFraction - 0.64f) / 0.14f)
        rowFraction < 0.90f -> lerp(LedYellow, LedOrange, (rowFraction - 0.78f) / 0.12f)
        else -> lerp(LedOrange, LedRed, ((rowFraction - 0.90f) / 0.10f).coerceIn(0f, 1f))
    }
}

private fun ledGhostColor(litColor: Color): Color {
    return litColor.copy(alpha = 0.08f)
}

@Composable
fun SpectrumEqualizer(
    isPlaying: Boolean,
    eqPresetName: String,
    bassBoostStrength: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    val currentHeights = remember { FloatArray(SPECTRUM_BAR_COUNT) { 0.06f } }
    val peakHolds = remember { FloatArray(SPECTRUM_BAR_COUNT) { 0.06f } }
    val peakDecayDelay = remember { FloatArray(SPECTRUM_BAR_COUNT) { 0f } }
    var frameTick by remember { mutableLongStateOf(0L) }

    val segmentColors = remember {
        Array(LED_SEGMENTS_PER_COLUMN) { row ->
            val frac = row.toFloat() / (LED_SEGMENTS_PER_COLUMN - 1)
            ledSegmentColor(frac)
        }
    }
    val ghostColors = remember {
        Array(LED_SEGMENTS_PER_COLUMN) { row ->
            ledGhostColor(segmentColors[row])
        }
    }

    val eqCurve = remember(eqPresetName, bassBoostStrength) {
        val baseBands = when (eqPresetName) {
            "Hi-Fi Studio" -> floatArrayOf(0.84f, 0.92f, 0.96f, 0.80f, 0.66f)
            "Bass Master" -> floatArrayOf(1.00f, 0.94f, 0.70f, 0.52f, 0.36f)
            "Vocal Clarity" -> floatArrayOf(0.56f, 0.80f, 0.98f, 0.88f, 0.58f)
            "Electronic" -> floatArrayOf(0.96f, 0.86f, 0.62f, 0.82f, 0.92f)
            "Jazz & Akustik" -> floatArrayOf(0.76f, 0.74f, 0.86f, 0.76f, 0.68f)
            else -> floatArrayOf(0.80f, 0.82f, 0.82f, 0.76f, 0.64f)
        }
        val bassFactor = (bassBoostStrength / 100f) * 0.22f
        FloatArray(SPECTRUM_BAR_COUNT) { i ->
            val norm = i.toFloat() / (SPECTRUM_BAR_COUNT - 1)
            val pos = norm * (baseBands.size - 1)
            val lo = pos.toInt().coerceIn(0, baseBands.lastIndex)
            val hi = (lo + 1).coerceIn(0, baseBands.lastIndex)
            val frac = pos - lo
            val interpolated = baseBands[lo] * (1f - frac) + baseBands[hi] * frac
            val lowEndWeight = (1f - norm).coerceIn(0f, 1f)
            // Natural slight roll-off on the rightmost high-frequency bins like a real analyzer
            val naturalRollOff = if (norm > 0.72f) 1f - ((norm - 0.72f) / 0.28f) * 0.48f else 1f
            ((interpolated + lowEndWeight * lowEndWeight * bassFactor) * naturalRollOff)
                .coerceIn(0.22f, 1.05f)
        }
    }

    LaunchedEffect(isPlaying, eqCurve) {
        var elapsedSec = 0f
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) {
                    0.016f
                } else {
                    ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.06f)
                }
                lastNanos = nanos
                elapsedSec += dt

                var stillMoving = false
                for (i in 0 until SPECTRUM_BAR_COUNT) {
                    val target = if (isPlaying) {
                        val f = i.toFloat()
                        val beatPulse = 0.58f + 0.42f * sin(elapsedSec * 5.0f).toFloat()
                        val wave1 = abs(sin(elapsedSec * (3.2f + (i % 5) * 0.52f) + f * 0.46f)).toFloat()
                        val wave2 = abs(sin(elapsedSec * (6.4f + (i % 3) * 0.85f) - f * 0.79f)).toFloat()
                        val wave3 = 0.5f + 0.5f * sin(elapsedSec * 10.8f + f * PI.toFloat() * 0.35f).toFloat()
                        val rawEnergy = (wave1 * 0.48f + wave2 * 0.32f + wave3 * 0.20f) * (0.72f + 0.28f * beatPulse)
                        (rawEnergy * eqCurve[i]).coerceIn(0.05f, 0.98f)
                    } else {
                        0.04f
                    }

                    val smoothing = if (target > currentHeights[i]) 0.40f else 0.16f
                    val next = currentHeights[i] + (target - currentHeights[i]) * smoothing
                    if (abs(next - currentHeights[i]) > 0.003f) stillMoving = true
                    currentHeights[i] = next

                    if (next >= peakHolds[i]) {
                        peakHolds[i] = next
                        peakDecayDelay[i] = 0.30f
                    } else if (peakDecayDelay[i] > 0f) {
                        peakDecayDelay[i] = (peakDecayDelay[i] - dt).coerceAtLeast(0f)
                        stillMoving = true
                    } else {
                        val decayed = (peakHolds[i] - dt * 0.50f).coerceAtLeast(next)
                        if (abs(decayed - peakHolds[i]) > 0.003f) stillMoving = true
                        peakHolds[i] = decayed
                    }
                }
                frameTick = nanos
                if (!isPlaying && !stillMoving) {
                    return@withFrameNanos
                }
            }
            if (!isPlaying && currentHeights.all { it < 0.06f } && peakHolds.all { it < 0.07f }) {
                break
            }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .semantics {
                contentDescription = if (isPlaying) {
                    "Visual spectrum equalizer LED aktif, preset $eqPresetName"
                } else {
                    "Visual spectrum equalizer LED dijeda, preset $eqPresetName"
                }
            }
            .testTag("spectrum_equalizer_card"),
        shape = RoundedCornerShape(14.dp),
        color = LedPanelBg,
        border = BorderStroke(1.dp, if (colors.isDark) LedPanelBorder else colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(LedPanelBg)
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = if (isPlaying) LedGreenBase else Color(0xFF4A664D),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "SPECTRUM ANALYZER",
                        color = Color(0xFFB5E3B8),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Text(
                    text = "$eqPresetName • Bass $bassBoostStrength%",
                    color = LedYellow,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .testTag("spectrum_equalizer_canvas")
            ) {
                // Consume frameTick to drive smooth Canvas redraws
                val unusedTick = frameTick
                if (unusedTick < 0L) return@Canvas

                val width = size.width
                val height = size.height
                if (width <= 0f || height <= 0f) return@Canvas

                val colSlot = width / SPECTRUM_BAR_COUNT
                val colGap = (colSlot * 0.24f).coerceIn(2f, 5f)
                val segWidth = (colSlot - colGap).coerceAtLeast(2f)

                val rowSlot = height / LED_SEGMENTS_PER_COLUMN
                val rowGap = (rowSlot * 0.34f).coerceIn(1.5f, 3.5f)
                val segHeight = (rowSlot - rowGap).coerceAtLeast(1.5f)
                val corner = CornerRadius(1.dp.toPx(), 1.dp.toPx())

                for (col in 0 until SPECTRUM_BAR_COUNT) {
                    val left = col * colSlot + colGap / 2f
                    val litCount = if (isPlaying) {
                        (currentHeights[col] * LED_SEGMENTS_PER_COLUMN)
                            .roundToInt()
                            .coerceIn(0, LED_SEGMENTS_PER_COLUMN)
                    } else {
                        (currentHeights[col] * LED_SEGMENTS_PER_COLUMN)
                            .roundToInt()
                            .coerceIn(0, 1)
                    }

                    val peakRow = ((peakHolds[col] * LED_SEGMENTS_PER_COLUMN).roundToInt() - 1)
                        .coerceIn(0, LED_SEGMENTS_PER_COLUMN - 1)

                    for (row in 0 until LED_SEGMENTS_PER_COLUMN) {
                        // row = 0 is the bottom segment; row = max is the top segment
                        val top = height - (row + 1) * rowSlot + rowGap / 2f
                        val isLit = row < litCount
                        val isPeakHold = isPlaying && row == peakRow && peakRow >= litCount && peakRow > 0

                        val drawColor = when {
                            isLit || isPeakHold -> segmentColors[row]
                            else -> ghostColors[row]
                        }

                        drawRoundRect(
                            color = drawColor,
                            topLeft = Offset(left, top),
                            size = Size(segWidth, segHeight),
                            cornerRadius = corner
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val labels = listOf("31", "63", "125", "250", "500", "1k", "2k", "4k", "8k")
                labels.forEach { freq ->
                    Text(
                        text = freq,
                        color = LedFreqLabelColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
fun MiniSpectrumBars(
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val barCount = 4
    val segCount = 6
    val heights = remember { FloatArray(barCount) { 0.25f } }
    var frameTick by remember { mutableLongStateOf(0L) }

    val miniColors = remember {
        Array(segCount) { row ->
            ledSegmentColor(row.toFloat() / (segCount - 1))
        }
    }

    LaunchedEffect(isPlaying) {
        var elapsed = 0f
        var lastNanos = 0L
        while (isPlaying) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.06f)
                lastNanos = nanos
                elapsed += dt
                for (i in 0 until barCount) {
                    val v = abs(sin(elapsed * (5.0f + i * 1.3f) + i * 1.1f)).toFloat()
                    heights[i] = (0.20f + v * 0.78f).coerceIn(0.18f, 1f)
                }
                frameTick = nanos
            }
        }
    }

    Canvas(
        modifier = modifier
            .size(width = 22.dp, height = 18.dp)
            .semantics {
                contentDescription = if (isPlaying) "Sedang diputar" else "Dijeda"
            }
    ) {
        val unusedTick = frameTick
        if (unusedTick < 0L) return@Canvas
        val colSlot = size.width / barCount
        val colGap = 1.5.dp.toPx()
        val segW = (colSlot - colGap).coerceAtLeast(1.5f)
        val rowSlot = size.height / segCount
        val rowGap = 1.dp.toPx()
        val segH = (rowSlot - rowGap).coerceAtLeast(1f)

        for (col in 0 until barCount) {
            val left = col * colSlot + colGap / 2f
            val litCount = if (isPlaying) {
                (heights[col] * segCount).roundToInt().coerceIn(1, segCount)
            } else {
                1
            }
            for (row in 0 until segCount) {
                val top = size.height - (row + 1) * rowSlot + rowGap / 2f
                drawRoundRect(
                    color = if (row < litCount) miniColors[row] else miniColors[row].copy(alpha = 0.14f),
                    topLeft = Offset(left, top),
                    size = Size(segW, segH),
                    cornerRadius = CornerRadius(0.5.dp.toPx(), 0.5.dp.toPx())
                )
            }
        }
    }
}
