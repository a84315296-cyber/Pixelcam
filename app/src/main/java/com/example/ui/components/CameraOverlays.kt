package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.camera.CameraMode
import com.example.camera.CameraUiState
import com.example.camera.DocumentPreset
import com.example.camera.GridMode
import com.example.camera.SensorLevelState
import com.example.ui.theme.PixelAmber
import com.example.ui.theme.PixelGlassBorder
import com.example.ui.theme.PixelGlassDark
import com.example.ui.theme.PixelIceBlue
import com.example.ui.theme.PixelMacroTeal
import com.example.ui.theme.PixelMint
import com.example.ui.theme.PixelTextPrimary
import com.example.ui.theme.PixelTextSecondary
import com.example.ui.theme.PixelVoidBlack
import kotlin.math.abs
import kotlin.math.min

@Composable
fun ViewfinderGridOverlay(gridMode: GridMode, modifier: Modifier = Modifier) {
    if (gridMode == GridMode.OFF) return
    val lineColor = PixelTextPrimary.copy(alpha = 0.28f)
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val stroke = 1.dp.toPx()
        when (gridMode) {
            GridMode.RULE_OF_THIRDS -> {
                for (i in 1..2) {
                    val x = w * (i / 3f)
                    val y = h * (i / 3f)
                    drawLine(lineColor, Offset(x, 0f), Offset(x, h), stroke)
                    drawLine(lineColor, Offset(0f, y), Offset(w, y), stroke)
                }
            }
            GridMode.GRID_4X4 -> {
                for (i in 1..3) {
                    val x = w * (i / 4f)
                    val y = h * (i / 4f)
                    drawLine(lineColor, Offset(x, 0f), Offset(x, h), stroke)
                    drawLine(lineColor, Offset(0f, y), Offset(w, y), stroke)
                }
            }
            GridMode.GOLDEN_RATIO -> {
                val r1 = 0.382f
                val r2 = 0.618f
                drawLine(lineColor, Offset(w * r1, 0f), Offset(w * r1, h), stroke)
                drawLine(lineColor, Offset(w * r2, 0f), Offset(w * r2, h), stroke)
                drawLine(lineColor, Offset(0f, h * r1), Offset(w, h * r1), stroke)
                drawLine(lineColor, Offset(0f, h * r2), Offset(w, h * r2), stroke)
            }
            GridMode.OFF -> Unit
        }
    }
}

@Composable
fun HorizonLevelerOverlay(levelState: SensorLevelState, modifier: Modifier = Modifier) {
    val activeColor = if (levelState.isLevel) PixelMint else PixelTextPrimary.copy(alpha = 0.72f)
    val smoothRoll by animateFloatAsState(
        targetValue = levelState.rollDegrees.coerceIn(-45f, 45f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 260f),
        label = "horizon_roll",
    )

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val centerGap = 24.dp.toPx()
            val fixedTick = 22.dp.toPx()
            val movingHalfSpan = 64.dp.toPx()
            val stroke = if (levelState.isLevel) 2.2.dp.toPx() else 1.5.dp.toPx()

            // Fixed outer reference horizon ticks
            drawLine(
                color = PixelTextPrimary.copy(alpha = 0.45f),
                start = Offset(cx - movingHalfSpan - fixedTick, cy),
                end = Offset(cx - movingHalfSpan - 4.dp.toPx(), cy),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = PixelTextPrimary.copy(alpha = 0.45f),
                start = Offset(cx + movingHalfSpan + 4.dp.toPx(), cy),
                end = Offset(cx + movingHalfSpan + fixedTick, cy),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
            )

            // Rotating horizon line (turns Mint green when level)
            rotate(degrees = -smoothRoll, pivot = Offset(cx, cy)) {
                drawLine(
                    color = activeColor,
                    start = Offset(cx - movingHalfSpan, cy),
                    end = Offset(cx - centerGap, cy),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = activeColor,
                    start = Offset(cx + centerGap, cy),
                    end = Offset(cx + movingHalfSpan, cy),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }

            // Center dot
            drawCircle(
                color = activeColor,
                radius = if (levelState.isLevel) 3.dp.toPx() else 2.2.dp.toPx(),
                center = Offset(cx, cy),
            )
        }

        if (abs(levelState.rollDegrees) > 1.2f) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(PixelGlassDark)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "${"%.0f".format(abs(levelState.rollDegrees))}°",
                    style = MaterialTheme.typography.labelSmall,
                    color = PixelTextPrimary,
                )
            }
        }
    }
}

/**
 * Corner bracket overlay for Document & KTP Auto-Crop Scanner mode.
 */
@Composable
fun DocumentGuideOverlay(preset: DocumentPreset, modifier: Modifier = Modifier) {
    val accent = when (preset) {
        DocumentPreset.KTP -> PixelAmber
        DocumentPreset.A4 -> PixelIceBlue
        DocumentPreset.AUTO -> PixelMacroTeal
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val padH = size.width * 0.08f
            val padV = size.height * 0.08f
            val availW = size.width - padH * 2
            val availH = size.height - padV * 2

            val targetRatio = when (preset) {
                DocumentPreset.KTP -> 1.586f
                DocumentPreset.A4 -> 1f / 1.414f
                DocumentPreset.AUTO -> 0.85f
            }

            var rw = availW
            var rh = rw / targetRatio
            if (rh > availH) {
                rh = availH
                rw = rh * targetRatio
            }
            val left = (size.width - rw) / 2f
            val top = (size.height - rh) / 2f
            val right = left + rw
            val bottom = top + rh

            // Soft dimmed mask outside the target frame using even-odd clip path
            val outer = Path().apply {
                addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        left = left,
                        top = top,
                        right = right,
                        bottom = bottom,
                        cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                    )
                )
                fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
            }
            drawPath(outer, PixelVoidBlack.copy(alpha = 0.42f))

            // Subtle dashed perimeter
            drawRoundRect(
                color = accent.copy(alpha = 0.55f),
                topLeft = Offset(left, top),
                size = Size(rw, rh),
                cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
                ),
            )

            // Crisp corner brackets
            val cLen = min(rw, rh) * 0.16f
            val bStroke = 3.5.dp.toPx()
            // Top-left
            drawLine(accent, Offset(left, top + cLen), Offset(left, top + 6f), bStroke, StrokeCap.Round)
            drawLine(accent, Offset(left + 6f, top), Offset(left + cLen, top), bStroke, StrokeCap.Round)
            // Top-right
            drawLine(accent, Offset(right - cLen, top), Offset(right - 6f, top), bStroke, StrokeCap.Round)
            drawLine(accent, Offset(right, top + 6f), Offset(right, top + cLen), bStroke, StrokeCap.Round)
            // Bottom-left
            drawLine(accent, Offset(left, bottom - cLen), Offset(left, bottom - 6f), bStroke, StrokeCap.Round)
            drawLine(accent, Offset(left + 6f, bottom), Offset(left + cLen, bottom), bStroke, StrokeCap.Round)
            // Bottom-right
            drawLine(accent, Offset(right - cLen, bottom), Offset(right - 6f, bottom), bStroke, StrokeCap.Round)
            drawLine(accent, Offset(right, bottom - 6f), Offset(right, bottom - cLen), bStroke, StrokeCap.Round)
        }

        // Friendly guidance badge at top center inside frame
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 18.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(PixelGlassDark)
                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(
                text = when (preset) {
                    DocumentPreset.KTP -> "Pas-kan KTP/SIM • Hindari silau lampu"
                    DocumentPreset.A4 -> "Posisikan berkas A4 sejajar bingkai"
                    DocumentPreset.AUTO -> "Otomatis deteksi tepi dokumen"
                },
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                color = accent,
            )
        }
    }
}

/**
 * Live bokeh focus ellipse guide responding to Portrait aperture f-stop & tap focus position.
 */
@Composable
fun PortraitFramingOverlay(
    focusX: Float,
    focusY: Float,
    apertureF: Float,
    modifier: Modifier = Modifier,
) {
    val blurRatio = ((5.8f - apertureF) / 4.4f).coerceIn(0.18f, 1f)
    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width * focusX
        val cy = size.height * focusY
        val radius = min(size.width, size.height) * (0.44f - blurRatio * 0.11f)

        // Subtle outer soft-depth vignette preview showing focal falloff
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.56f to Color.Transparent,
                    1.0f to PixelVoidBlack.copy(alpha = 0.12f + blurRatio * 0.24f),
                ),
                center = Offset(cx, cy),
                radius = radius * 1.45f,
            )
        )

        // Delicate elliptical subject guide ring
        drawOval(
            color = PixelAmber.copy(alpha = 0.40f),
            topLeft = Offset(cx - radius * 0.72f, cy - radius * 0.92f),
            size = Size(radius * 1.44f, radius * 1.84f),
            style = Stroke(
                width = 1.25.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f)),
            ),
        )
    }
}

/**
 * Dedicated Macro (Mikro) viewfinder badge & focus reticle with distance indicator.
 */
@Composable
fun MacroFocusOverlay(
    focusNorm: Float,
    showFocusPeaking: Boolean,
    magnify2x: Boolean,
    modifier: Modifier = Modifier,
) {
    val estCm = (30f - focusNorm * 26f).coerceIn(4f, 30f).toInt()
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = 46.dp.toPx()
            val accent = if (showFocusPeaking) PixelMacroTeal else PixelTextPrimary.copy(alpha = 0.55f)
            drawCircle(
                color = accent.copy(alpha = 0.6f),
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = 1.4.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))),
            )
            // Precision crosshairs
            val cross = 10.dp.toPx()
            drawLine(accent, Offset(cx - cross, cy), Offset(cx + cross, cy), 1.4.dp.toPx(), StrokeCap.Round)
            drawLine(accent, Offset(cx, cy - cross), Offset(cx, cy + cross), 1.4.dp.toPx(), StrokeCap.Round)
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 18.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(PixelGlassDark)
                .border(1.dp, PixelMacroTeal.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Spa,
                contentDescription = null,
                tint = PixelMacroTeal,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "MIKRO ~${estCm} cm${if (magnify2x) " • 2× Loupe" else ""}",
                style = MaterialTheme.typography.labelMedium,
                color = PixelMacroTeal,
            )
        }
    }
}

/**
 * Animated Night Sight / Astro capture status banner & low-light suggestion pill.
 */
@Composable
fun NightSightOverlay(
    state: CameraUiState,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        // Active Night Sight progress ring & message during multi-frame stacking
        AnimatedVisibility(
            visible = state.mode == CameraMode.NIGHT && state.isCapturing,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(PixelGlassDark)
                    .border(1.dp, PixelAmber.copy(alpha = 0.4f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 24.dp, vertical = 18.dp),
            ) {
                Icon(
                    imageVector = if (state.nightExposure.isAstro) Icons.Rounded.AutoAwesome else Icons.Rounded.NightsStay,
                    contentDescription = null,
                    tint = PixelAmber,
                    modifier = Modifier.size(28.dp),
                )
                Text(
                    text = state.nightStackStatusText.ifBlank { "Tahan perangkat tetap stabil…" },
                    style = MaterialTheme.typography.titleMedium,
                    color = PixelTextPrimary,
                )
                // Horizontal capture progress pill
                Box(
                    modifier = Modifier
                        .width(160.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(PixelTextPrimary.copy(alpha = 0.16f)),
                ) {
                    val prog by animateFloatAsState(state.captureProgress.coerceIn(0.05f, 1f), label = "night_prog")
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(PixelAmber.copy(alpha = 0.25f)),
                    )
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRoundRect(
                            color = PixelAmber,
                            size = Size(size.width * prog, size.height),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        )
                    }
                }
            }
        }

        // Countdown timer giant number
        AnimatedVisibility(
            visible = state.countdownSecondsLeft > 0,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Text(
                text = "${state.countdownSecondsLeft}",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 84.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = PixelAmber,
            )
        }
    }
}

@Composable
fun TapFocusRingOverlay(
    state: CameraUiState,
    modifier: Modifier = Modifier,
) {
    val focus = state.focusIndicator ?: return
    val ringColor = when {
        focus.isFocused -> PixelAmber
        state.mode == CameraMode.MACRO -> PixelMacroTeal
        else -> PixelTextPrimary
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width * focus.normalizedX
        val cy = size.height * focus.normalizedY
        val radius = 32.dp.toPx()
        drawCircle(
            color = ringColor.copy(alpha = 0.9f),
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(width = 2.dp.toPx()),
        )
        drawCircle(
            color = ringColor.copy(alpha = 0.65f),
            radius = 3.5.dp.toPx(),
            center = Offset(cx, cy),
        )
    }
}

/**
 * Compact live 24-bin luma histogram overlay for Pro/Custom shooters.
 */
@Composable
fun LumaHistogramOverlay(
    bins: List<Float>,
    modifier: Modifier = Modifier,
) {
    if (bins.isEmpty()) return
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(PixelGlassDark)
            .border(1.dp, PixelGlassBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Canvas(
            modifier = Modifier
                .width(76.dp)
                .height(34.dp),
        ) {
            val barW = size.width / bins.size.toFloat()
            bins.forEachIndexed { i, v ->
                val h = (v.coerceIn(0.04f, 1f)) * size.height
                drawRect(
                    color = if (i >= bins.size - 2 && v > 0.85f) PixelAmber else PixelIceBlue.copy(alpha = 0.85f),
                    topLeft = Offset(i * barW + 0.5f, size.height - h),
                    size = Size((barW - 1f).coerceAtLeast(1f), h),
                )
            }
        }
    }
}
