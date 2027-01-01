package com.example.camera

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Result of automatic document/ID-card boundary detection & crop.
 */
data class DocumentCropResult(
    val croppedBitmap: Bitmap,
    val cropRect: Rect,
    val detectedAutomatically: Boolean,
)

/**
 * Pure Kotlin on-device Document & KTP Auto-Crop Scanner engine:
 * - Detects dominant card/paper rectangle using Sobel gradient energy + luminance contrast
 * - Falls back smoothly to exact ISO ID-1 (KTP 1.586:1) or A4 (1:1.414) framing guide
 * - Applies shadow-removing "Dokumen Bersih" enhancement or photocopy-ready crisp B&W scan
 */
object DocumentCropper {

    fun detectAndCrop(
        source: Bitmap,
        preset: DocumentPreset,
        enhanceMode: DocumentEnhanceMode,
        marginAdjustment: Float = 0f,
    ): DocumentCropResult {
        val rawRect = when (preset) {
            DocumentPreset.AUTO -> detectDocumentBounds(source) ?: guideRectForPreset(source, DocumentPreset.A4, 0.84f)
            DocumentPreset.KTP -> {
                val detected = detectDocumentBounds(source)
                if (detected != null && isReasonableKtpRatio(detected)) {
                    detected
                } else {
                    guideRectForPreset(source, DocumentPreset.KTP, 0.88f)
                }
            }
            DocumentPreset.A4 -> {
                val detected = detectDocumentBounds(source)
                if (detected != null && isReasonableA4Ratio(detected)) {
                    detected
                } else {
                    guideRectForPreset(source, DocumentPreset.A4, 0.84f)
                }
            }
        }

        val wasAuto = when (preset) {
            DocumentPreset.AUTO -> detectDocumentBounds(source) != null
            DocumentPreset.KTP -> detectDocumentBounds(source)?.let { isReasonableKtpRatio(it) } == true
            DocumentPreset.A4 -> detectDocumentBounds(source)?.let { isReasonableA4Ratio(it) } == true
        }

        // Apply optional manual margin refinement (-0.08 tighter .. +0.10 wider)
        val adjX = (rawRect.width() * marginAdjustment).roundToInt()
        val adjY = (rawRect.height() * marginAdjustment).roundToInt()
        val finalLeft = (rawRect.left - adjX).coerceIn(0, max(0, source.width - 32))
        val finalTop = (rawRect.top - adjY).coerceIn(0, max(0, source.height - 32))
        val finalRight = (rawRect.right + adjX).coerceIn(finalLeft + 32, source.width)
        val finalBottom = (rawRect.bottom + adjY).coerceIn(finalTop + 32, source.height)
        val safeRect = Rect(finalLeft, finalTop, finalRight, finalBottom)

        val cropped = Bitmap.createBitmap(
            source,
            safeRect.left,
            safeRect.top,
            safeRect.width().coerceAtLeast(1),
            safeRect.height().coerceAtLeast(1),
        )

        val enhanced = enhanceDocument(cropped, enhanceMode)
        if (enhanced !== cropped) cropped.recycle()

        return DocumentCropResult(
            croppedBitmap = enhanced,
            cropRect = safeRect,
            detectedAutomatically = wasAuto,
        )
    }

    /**
     * Detects high-confidence document/card bounding rectangle against darker or contrasting desk/surface.
     */
    private fun detectDocumentBounds(source: Bitmap): Rect? {
        val targetW = 240
        val scale = targetW.toFloat() / source.width.toFloat()
        val w = targetW
        val h = max(120, (source.height * scale).roundToInt())
        val small = Bitmap.createScaledBitmap(source, w, h, true)

        val pixels = IntArray(w * h)
        small.getPixels(pixels, 0, w, 0, 0, w, h)
        small.recycle()

        // Compute grayscale luminance + edge-border reference brightness
        val luma = IntArray(w * h)
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            luma[i] = (r * 299 + g * 587 + b * 114) / 1000
        }

        // Estimate background luminance from outer 6% frame perimeter
        val borderMarginX = max(4, (w * 0.06f).roundToInt())
        val borderMarginY = max(4, (h * 0.06f).roundToInt())
        var bgSum = 0L
        var bgCount = 0
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (x < borderMarginX || x >= w - borderMarginX || y < borderMarginY || y >= h - borderMarginY) {
                    bgSum += luma[y * w + x]
                    bgCount++
                }
            }
        }
        val bgLuma = if (bgCount > 0) (bgSum / bgCount).toInt() else 64

        // Build row & column energy scores combining Sobel edges and foreground brightness contrast
        val rowEnergy = FloatArray(h)
        val colEnergy = FloatArray(w)

        for (y in 2 until h - 2) {
            for (x in 2 until w - 2) {
                val idx = y * w + x
                val gx = abs(luma[idx + 1] - luma[idx - 1])
                val gy = abs(luma[idx + w] - luma[idx - w])
                val edge = (gx + gy).toFloat()
                val contrast = abs(luma[idx] - bgLuma).toFloat()
                val isForeground = if (contrast > 30f || edge > 34f) 1f else 0f
                val score = isForeground * (1f + edge * 0.04f)
                rowEnergy[y] += score
                colEnergy[x] += score
            }
        }

        val maxRow = rowEnergy.maxOrNull() ?: return null
        val maxCol = colEnergy.maxOrNull() ?: return null
        if (maxRow < w * 0.16f || maxCol < h * 0.16f) return null

        val rowThresh = maxRow * 0.30f
        val colThresh = maxCol * 0.30f

        var top = 0
        while (top < h / 2 && rowEnergy[top] < rowThresh) top++
        var bottom = h - 1
        while (bottom > h / 2 && rowEnergy[bottom] < rowThresh) bottom--
        var left = 0
        while (left < w / 2 && colEnergy[left] < colThresh) left++
        var right = w - 1
        while (right > w / 2 && colEnergy[right] < colThresh) right--

        val rectW = right - left
        val rectH = bottom - top
        val areaRatio = (rectW.toFloat() * rectH.toFloat()) / (w.toFloat() * h.toFloat())

        // Reject tiny noise or whole-frame selections
        if (areaRatio < 0.12f || areaRatio > 0.92f) return null

        val invScale = 1f / scale
        return Rect(
            (left * invScale).roundToInt().coerceIn(0, source.width - 1),
            (top * invScale).roundToInt().coerceIn(0, source.height - 1),
            (right * invScale).roundToInt().coerceIn(1, source.width),
            (bottom * invScale).roundToInt().coerceIn(1, source.height),
        )
    }

    private fun isReasonableKtpRatio(rect: Rect): Boolean {
        if (rect.height() <= 0) return false
        val r = rect.width().toFloat() / rect.height().toFloat()
        return r in 1.15f..2.10f
    }

    private fun isReasonableA4Ratio(rect: Rect): Boolean {
        if (rect.height() <= 0) return false
        val r = rect.width().toFloat() / rect.height().toFloat()
        return r in 0.50f..0.98f
    }

    private fun guideRectForPreset(source: Bitmap, preset: DocumentPreset, fillFraction: Float): Rect {
        val sw = source.width.toFloat()
        val sh = source.height.toFloat()
        val targetRatio = if (preset == DocumentPreset.KTP) 1.586f else (1f / 1.414f)

        var rw = sw * fillFraction
        var rh = rw / targetRatio
        if (rh > sh * fillFraction) {
            rh = sh * fillFraction
            rw = rh * targetRatio
        }
        val left = ((sw - rw) / 2f).roundToInt().coerceIn(0, source.width - 1)
        val top = ((sh - rh) / 2f).roundToInt().coerceIn(0, source.height - 1)
        return Rect(
            left,
            top,
            (left + rw.roundToInt()).coerceIn(left + 1, source.width),
            (top + rh.roundToInt()).coerceIn(top + 1, source.height),
        )
    }

    fun enhanceDocument(source: Bitmap, mode: DocumentEnhanceMode): Bitmap {
        if (mode == DocumentEnhanceMode.ORIGINAL) return source

        val w = source.width
        val h = source.height
        val count = w * h
        val pixels = IntArray(count)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        // Find 5th & 95th percentile luminance to normalize uneven room shadows cleanly
        val hist = IntArray(256)
        val step = max(1, count / 4096)
        var sampled = 0
        var i = 0
        while (i < count) {
            val p = pixels[i]
            val l = (((p shr 16) and 0xFF) * 299 + ((p shr 8) and 0xFF) * 587 + (p and 0xFF) * 114) / 1000
            hist[l.coerceIn(0, 255)]++
            sampled++
            i += step
        }

        val lowTarget = (sampled * 0.04f).toInt()
        val highTarget = (sampled * 0.90f).toInt()
        var acc = 0
        var pLow = 20
        var pHigh = 225
        for (bin in 0..255) {
            acc += hist[bin]
            if (acc >= lowTarget) {
                pLow = bin
                break
            }
        }
        acc = 0
        for (bin in 0..255) {
            acc += hist[bin]
            if (acc >= highTarget) {
                pHigh = max(pLow + 40, bin)
                break
            }
        }
        val range = (pHigh - pLow).coerceAtLeast(40).toFloat()

        when (mode) {
            DocumentEnhanceMode.CLEAN -> {
                // Brightens white paper background while preserving colorful KTP photos & stamps
                for (idx in 0 until count) {
                    val p = pixels[idx]
                    val r0 = (p shr 16) and 0xFF
                    val g0 = (p shr 8) and 0xFF
                    val b0 = p and 0xFF

                    val nr = (((r0 - pLow) / range) * 265f).roundToInt().coerceIn(0, 255)
                    val ng = (((g0 - pLow) / range) * 265f).roundToInt().coerceIn(0, 255)
                    val nb = (((b0 - pLow) / range) * 265f).roundToInt().coerceIn(0, 255)

                    // Slight saturation lift keeps KTP photo/blue background sharp
                    val lum = (0.299f * nr + 0.587f * ng + 0.114f * nb)
                    val r = (lum + (nr - lum) * 1.12f).roundToInt().coerceIn(0, 255)
                    val g = (lum + (ng - lum) * 1.12f).roundToInt().coerceIn(0, 255)
                    val b = (lum + (nb - lum) * 1.12f).roundToInt().coerceIn(0, 255)
                    pixels[idx] = Color.rgb(r, g, b)
                }
            }
            DocumentEnhanceMode.BW -> {
                // High-contrast crisp photocopy scan (ideal for printed text berkas)
                for (idx in 0 until count) {
                    val p = pixels[idx]
                    val l = (((p shr 16) and 0xFF) * 299 + ((p shr 8) and 0xFF) * 587 + (p and 0xFF) * 114) / 1000
                    val norm = ((l - pLow) / range).coerceIn(0f, 1f)
                    val crisp = when {
                        norm > 0.62f -> 255
                        norm < 0.28f -> 18
                        else -> (((norm - 0.28f) / 0.34f) * 237f + 18f).roundToInt().coerceIn(0, 255)
                    }
                    pixels[idx] = Color.rgb(crisp, crisp, crisp)
                }
            }
            DocumentEnhanceMode.ORIGINAL -> Unit
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }
}
