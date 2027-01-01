package com.example.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import android.media.ExifInterface
import java.io.ByteArrayInputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure Android computational photography pipeline for PixelCam:
 * - EXIF orientation & selfie mirroring
 * - HDR+ Enhanced shadow lift & highlight balance
 * - Night Sight (Mode Malam) multi-frame averaging & low-light curve enhancement
 * - Portrait Bokeh (Mode Potret) elliptical optical depth-of-field blur centered on focus point
 * - Macro (Mode Mikro) texture microcontrast sharpening
 * - Action / Color Tone LUT matrices
 * - Multi-shot horizontal Panorama stitching with feathered seam blending
 */
object ImageProcessor {

    fun decodeOrientedBitmap(
        jpegBytes: ByteArray,
        mirrorHorizontal: Boolean = false,
        maxDimension: Int = 2560,
    ): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

        var sampleSize = 1
        while (max(boundsOpts.outWidth, boundsOpts.outHeight) / sampleSize > maxDimension) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size, decodeOpts) ?: return null

        val orientation = runCatching {
            ExifInterface(ByteArrayInputStream(jpegBytes))
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        }
        if (mirrorHorizontal) {
            matrix.postScale(-1f, 1f)
        }

        return if (matrix.isIdentity) {
            decoded
        } else {
            val transformed = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (transformed !== decoded) decoded.recycle()
            transformed
        }
    }

    /**
     * Averages multiple Night Sight frames to reduce high-ISO noise and applies
     * adaptive low-light shadow lift + highlight roll-off + clarity.
     */
    fun stackAndEnhanceNightSight(
        frames: List<Bitmap>,
        exposureOption: NightExposureOption,
        boostStrength: Float = 0.75f,
    ): Bitmap {
        val base = frames.first()
        val w = base.width
        val h = base.height
        val count = w * h

        val accR = IntArray(count)
        val accG = IntArray(count)
        val accB = IntArray(count)
        val rowBuf = IntArray(count)

        val usableFrames = frames.filter { it.width == w && it.height == h }
        val n = usableFrames.size.coerceAtLeast(1)

        usableFrames.forEach { bmp ->
            bmp.getPixels(rowBuf, 0, w, 0, 0, w, h)
            for (i in 0 until count) {
                val p = rowBuf[i]
                accR[i] += (p shr 16) and 0xFF
                accG[i] += (p shr 8) and 0xFF
                accB[i] += p and 0xFF
            }
        }

        // Compute average luminance to adaptively lift dark scenes without overexposing bright lamps
        var sumLuma = 0L
        val step = max(1, count / 4096)
        var samples = 0
        var idx = 0
        while (idx < count) {
            val r = accR[idx] / n
            val g = accG[idx] / n
            val b = accB[idx] / n
            sumLuma += ((r * 299 + g * 587 + b * 114) / 1000)
            samples++
            idx += step
        }
        val avgLumaNorm = if (samples > 0) (sumLuma.toFloat() / samples) / 255f else 0.5f

        val darknessFactor = ((0.52f - avgLumaNorm).coerceIn(0f, 0.45f) / 0.45f)
        val astroBonus = if (exposureOption.isAstro) 0.18f else 0f
        val gamma = (1.0f - (0.34f * darknessFactor + astroBonus) * boostStrength).coerceIn(0.46f, 0.96f)
        val gain = 1.0f + (0.28f * darknessFactor + (if (exposureOption.isAstro) 0.15f else 0.0f)) * boostStrength

        // Precompute shadow-lifting tone LUT with smooth highlight compression
        val lut = IntArray(256) { v ->
            val norm = v / 255f
            val lifted = norm.pow(gamma) * gain
            // Soft Reinhard-style highlight rolloff above 0.72
            val rolled = if (lifted > 0.72f) {
                val over = lifted - 0.72f
                0.72f + over / (1f + over * 1.45f)
            } else {
                lifted
            }
            (rolled * 255f).roundToInt().coerceIn(0, 255)
        }

        // Subtle cool-indigo shadow cleanliness + crisp saturation retention
        val satBoost = if (exposureOption.isAstro) 1.16f else 1.09f
        for (i in 0 until count) {
            val r0 = lut[(accR[i] / n).coerceIn(0, 255)]
            val g0 = lut[(accG[i] / n).coerceIn(0, 255)]
            val b0 = lut[(accB[i] / n).coerceIn(0, 255)]
            val luma = (0.299f * r0 + 0.587f * g0 + 0.114f * b0)
            var r = (luma + (r0 - luma) * satBoost)
            var g = (luma + (g0 - luma) * satBoost)
            var b = (luma + (b0 - luma) * satBoost)

            if (exposureOption.isAstro && luma < 75f) {
                // Deep-sky crisp indigo-black shadow clean
                r *= 0.94f
                b = min(255f, b * 1.05f + 2f)
            }
            rowBuf[i] = Color.rgb(
                r.roundToInt().coerceIn(0, 255),
                g.roundToInt().coerceIn(0, 255),
                b.roundToInt().coerceIn(0, 255),
            )
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(rowBuf, 0, w, 0, 0, w, h)
        return applySharpen(out, if (exposureOption.isAstro) 0.55f else 0.35f)
    }

    /**
     * Applies smooth computational Portrait Bokeh depth-of-field blur around the focal point,
     * scaled by aperture f-stop (f/1.4 strongest blur -> f/5.6 subtle natural falloff).
     */
    fun applyPortraitBokeh(
        source: Bitmap,
        focusX: Float,
        focusY: Float,
        apertureF: Float,
        lighting: PortraitLighting,
        retouch: PortraitRetouch,
    ): Bitmap {
        val w = source.width
        val h = source.height

        // Stronger blur for wider aperture (smaller f-number)
        val blurStrength = ((5.8f - apertureF) / 4.4f).coerceIn(0.18f, 1.0f)
        val blurRadius = (10 + blurStrength * 22).roundToInt()

        // Create downscaled heavily blurred copy for fast, creamy optical bokeh
        val scale = (0.28f - blurStrength * 0.08f).coerceIn(0.16f, 0.32f)
        val smallW = max(16, (w * scale).roundToInt())
        val smallH = max(16, (h * scale).roundToInt())
        val small = Bitmap.createScaledBitmap(source, smallW, smallH, true)
        val blurredSmall = boxBlurMultiPass(small, max(2, blurRadius / 4), passes = 3)
        if (small !== blurredSmall) small.recycle()
        val blurredFull = Bitmap.createScaledBitmap(blurredSmall, w, h, true)
        if (blurredSmall !== blurredFull) blurredSmall.recycle()

        // Slightly soften subject for Retouch modes when requested
        val sharpLayer = when (retouch) {
            PortraitRetouch.OFF -> source
            PortraitRetouch.SOFT -> blendBitmaps(source, blurredFull, 0.09f)
            PortraitRetouch.NATURAL -> blendBitmaps(source, blurredFull, 0.05f)
        }

        // Compose sharp focal subject over creamy bokeh background using elliptical alpha mask
        val mask = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val maskCanvas = Canvas(mask)
        val cx = (focusX.coerceIn(0.15f, 0.85f)) * w
        val cy = (focusY.coerceIn(0.15f, 0.85f)) * h
        val outerRadius = max(w, h) * (0.48f - blurStrength * 0.14f)
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx,
                cy,
                outerRadius,
                intArrayOf(
                    Color.argb(255, 255, 255, 255),
                    Color.argb(248, 255, 255, 255),
                    Color.argb(120, 255, 255, 255),
                    Color.argb(0, 255, 255, 255),
                ),
                floatArrayOf(0f, 0.42f, 0.72f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        // Stretch slightly vertically for natural head-and-shoulders framing
        maskCanvas.save()
        maskCanvas.scale(0.86f, 1.18f, cx, cy)
        maskCanvas.drawCircle(cx, cy, outerRadius, maskPaint)
        maskCanvas.restore()

        val sharpMasked = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val smCanvas = Canvas(sharpMasked)
        smCanvas.drawBitmap(sharpLayer, 0f, 0f, null)
        val dstInPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        smCanvas.drawBitmap(mask, 0f, 0f, dstInPaint)
        mask.recycle()

        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawBitmap(blurredFull, 0f, 0f, null)
        canvas.drawBitmap(sharpMasked, 0f, 0f, null)

        // Subtle optical studio vignette
        val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx,
                cy,
                max(w, h) * 0.78f,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.argb((18 + blurStrength * 36).roundToInt(), 0, 0, 0),
                ),
                floatArrayOf(0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), vignettePaint)

        blurredFull.recycle()
        sharpMasked.recycle()
        if (sharpLayer !== source) sharpLayer.recycle()

        return applyPortraitLighting(result, lighting)
    }

    private fun applyPortraitLighting(source: Bitmap, lighting: PortraitLighting): Bitmap {
        val cm = when (lighting) {
            PortraitLighting.NATURAL -> ColorMatrix().apply { setSaturation(1.06f) }
            PortraitLighting.STUDIO -> ColorMatrix().apply {
                setSaturation(1.04f)
                postConcat(contrastBrightnessMatrix(1.08f, 12f))
            }
            PortraitLighting.GOLDEN -> ColorMatrix(
                floatArrayOf(
                    1.12f, 0.04f, 0f, 0f, 8f,
                    0.02f, 1.04f, 0f, 0f, 4f,
                    0f, 0f, 0.88f, 0f, -6f,
                    0f, 0f, 0f, 1f, 0f,
                )
            )
            PortraitLighting.MONO -> ColorMatrix().apply {
                setSaturation(0f)
                postConcat(contrastBrightnessMatrix(1.22f, -6f))
            }
        }
        return applyColorMatrix(source, cm)
    }

    /**
     * Applies HDR+ tone punch, Macro microcontrast sharpening, or selected Color Tone LUT.
     */
    fun applyPostProcessing(
        source: Bitmap,
        mode: CameraMode,
        hdrMode: HdrMode,
        shadowTone: Float,
        colorTone: ColorToneFilter,
        macroSharpness: Float = 0.7f,
    ): Bitmap {
        var working = source

        if (hdrMode == HdrMode.ENHANCED && mode != CameraMode.PRO) {
            val hdrContrast = if (mode == CameraMode.ACTION) 1.12f else 1.06f
            val lift = 6f + shadowTone * 20f
            working = applyColorMatrix(working, contrastBrightnessMatrix(hdrContrast, lift), recycleInput = false)
        } else if (abs(shadowTone) > 0.05f) {
            working = applyColorMatrix(working, contrastBrightnessMatrix(1.0f, shadowTone * 24f), recycleInput = false)
        }

        if (colorTone != ColorToneFilter.ORIGINAL) {
            val filterBmp = applyColorMatrix(working, colorToneMatrix(colorTone), recycleInput = (working !== source))
            working = filterBmp
        }

        if (mode == CameraMode.MACRO) {
            val sharpened = applySharpen(working, 0.45f + macroSharpness * 0.55f)
            if (working !== source) working.recycle()
            working = sharpened
        } else if (mode == CameraMode.ACTION) {
            val crisp = applySharpen(working, 0.40f)
            if (working !== source) working.recycle()
            working = crisp
        }

        return working
    }

    /**
     * Stitches multiple captured horizontal frames into a wide Panorama image with smooth feathered blending.
     */
    fun stitchPanorama(frames: List<Bitmap>): Bitmap {
        if (frames.isEmpty()) return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        if (frames.size == 1) return frames.first()

        val targetH = frames.minOf { it.height }.coerceAtMost(1440)
        val scaled = frames.map { bmp ->
            val ratio = targetH.toFloat() / bmp.height.toFloat()
            val tw = max(1, (bmp.width * ratio).roundToInt())
            Bitmap.createScaledBitmap(bmp, tw, targetH, true)
        }

        // Advance each subsequent tile with 28% overlap for smooth feathered transition
        val overlapFraction = 0.28f
        var totalWidth = scaled.first().width
        for (i in 1 until scaled.size) {
            totalWidth += (scaled[i].width * (1f - overlapFraction)).roundToInt()
        }

        val out = Bitmap.createBitmap(totalWidth, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        var cursorX = 0

        scaled.forEachIndexed { index, tile ->
            if (index == 0) {
                canvas.drawBitmap(tile, 0f, 0f, null)
                cursorX = tile.width
            } else {
                val overlapW = (tile.width * overlapFraction).roundToInt().coerceAtLeast(16)
                val drawX = cursorX - overlapW

                val feathered = Bitmap.createBitmap(tile.width, targetH, Bitmap.Config.ARGB_8888)
                val fCanvas = Canvas(feathered)
                fCanvas.drawBitmap(tile, 0f, 0f, null)
                val fadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                    shader = LinearGradient(
                        0f, 0f, overlapW.toFloat(), 0f,
                        Color.TRANSPARENT, Color.WHITE,
                        Shader.TileMode.CLAMP,
                    )
                }
                fCanvas.drawRect(0f, 0f, tile.width.toFloat(), targetH.toFloat(), fadePaint)
                canvas.drawBitmap(feathered, drawX.toFloat(), 0f, null)
                feathered.recycle()
                cursorX = drawX + tile.width
            }
            tile.recycle()
        }
        return out
    }

    private fun applyColorMatrix(
        input: Bitmap,
        matrix: ColorMatrix,
        recycleInput: Boolean = false,
    ): Bitmap {
        val out = Bitmap.createBitmap(input.width, input.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(matrix)
        }
        canvas.drawBitmap(input, 0f, 0f, paint)
        if (recycleInput) input.recycle()
        return out
    }

    private fun contrastBrightnessMatrix(contrast: Float, brightness: Float): ColorMatrix {
        val t = (1f - contrast) * 128f + brightness
        return ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, t,
                0f, contrast, 0f, 0f, t,
                0f, 0f, contrast, 0f, t,
                0f, 0f, 0f, 1f, 0f,
            )
        )
    }

    private fun colorToneMatrix(tone: ColorToneFilter): ColorMatrix = when (tone) {
        ColorToneFilter.ORIGINAL -> ColorMatrix()
        ColorToneFilter.PIXEL_VIVID -> ColorMatrix().apply {
            setSaturation(1.26f)
            postConcat(contrastBrightnessMatrix(1.09f, 2f))
        }
        ColorToneFilter.CINEMATIC -> ColorMatrix(
            floatArrayOf(
                1.08f, 0.02f, -0.04f, 0f, -4f,
                0f, 1.03f, 0.02f, 0f, 0f,
                -0.02f, 0.05f, 1.12f, 0f, 6f,
                0f, 0f, 0f, 1f, 0f,
            )
        )
        ColorToneFilter.WARM_FILM -> ColorMatrix(
            floatArrayOf(
                1.14f, 0.04f, 0f, 0f, 10f,
                0.02f, 1.05f, 0f, 0f, 4f,
                0f, 0f, 0.86f, 0f, -8f,
                0f, 0f, 0f, 1f, 0f,
            )
        )
        ColorToneFilter.HIGH_CONTRAST -> ColorMatrix().apply {
            setSaturation(1.08f)
            postConcat(contrastBrightnessMatrix(1.28f, -12f))
        }
        ColorToneFilter.MONO -> ColorMatrix().apply {
            setSaturation(0f)
            postConcat(contrastBrightnessMatrix(1.20f, -4f))
        }
    }

    private fun blendBitmaps(base: Bitmap, overlay: Bitmap, alpha: Float): Bitmap {
        val out = base.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.alpha = (alpha * 255).roundToInt().coerceIn(0, 255)
        }
        canvas.drawBitmap(overlay, 0f, 0f, paint)
        return out
    }

    /**
     * Fast separable box-blur-based unsharp mask for crisp Macro and Action detail enhancement.
     */
    private fun applySharpen(source: Bitmap, amount: Float): Bitmap {
        if (amount <= 0.02f) return source
        val w = source.width
        val h = source.height
        val count = w * h
        val orig = IntArray(count)
        source.getPixels(orig, 0, w, 0, 0, w, h)

        val out = IntArray(count)
        // Fast 3x3 cross Laplacian unsharp mask
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val idx = row + x
                if (x == 0 || y == 0 || x == w - 1 || y == h - 1) {
                    out[idx] = orig[idx]
                    continue
                }
                val c = orig[idx]
                val u = orig[idx - w]
                val d = orig[idx + w]
                val l = orig[idx - 1]
                val r = orig[idx + 1]

                val cr = (c shr 16) and 0xFF
                val cg = (c shr 8) and 0xFF
                val cb = c and 0xFF

                val avgR = (((u shr 16) and 0xFF) + ((d shr 16) and 0xFF) + ((l shr 16) and 0xFF) + ((r shr 16) and 0xFF)) / 4
                val avgG = (((u shr 8) and 0xFF) + ((d shr 8) and 0xFF) + ((l shr 8) and 0xFF) + ((r shr 8) and 0xFF)) / 4
                val avgB = ((u and 0xFF) + (d and 0xFF) + (l and 0xFF) + (r and 0xFF)) / 4

                val nr = (cr + ((cr - avgR) * amount)).roundToInt().coerceIn(0, 255)
                val ng = (cg + ((cg - avgG) * amount)).roundToInt().coerceIn(0, 255)
                val nb = (cb + ((cb - avgB) * amount)).roundToInt().coerceIn(0, 255)
                out[idx] = Color.rgb(nr, ng, nb)
            }
        }
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        result.setPixels(out, 0, w, 0, 0, w, h)
        return result
    }

    private fun boxBlurMultiPass(src: Bitmap, radius: Int, passes: Int): Bitmap {
        val r = radius.coerceIn(1, 14)
        var current = src.copy(Bitmap.Config.ARGB_8888, true)
        val w = current.width
        val h = current.height
        val pix = IntArray(w * h)
        val tmp = IntArray(w * h)

        repeat(passes) {
            current.getPixels(pix, 0, w, 0, 0, w, h)
            // Horizontal pass
            for (y in 0 until h) {
                val row = y * w
                for (x in 0 until w) {
                    var sr = 0; var sg = 0; var sb = 0; var cnt = 0
                    val start = max(0, x - r)
                    val end = min(w - 1, x + r)
                    for (kx in start..end) {
                        val p = pix[row + kx]
                        sr += (p shr 16) and 0xFF
                        sg += (p shr 8) and 0xFF
                        sb += p and 0xFF
                        cnt++
                    }
                    tmp[row + x] = Color.rgb(sr / cnt, sg / cnt, sb / cnt)
                }
            }
            // Vertical pass
            for (x in 0 until w) {
                for (y in 0 until h) {
                    var sr = 0; var sg = 0; var sb = 0; var cnt = 0
                    val start = max(0, y - r)
                    val end = min(h - 1, y + r)
                    for (ky in start..end) {
                        val p = tmp[ky * w + x]
                        sr += (p shr 16) and 0xFF
                        sg += (p shr 8) and 0xFF
                        sb += p and 0xFF
                        cnt++
                    }
                    pix[y * w + x] = Color.rgb(sr / cnt, sg / cnt, sb / cnt)
                }
            }
            current.setPixels(pix, 0, w, 0, 0, w, h)
        }
        return current
    }
}
