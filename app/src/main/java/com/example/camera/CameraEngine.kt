package com.example.camera

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.MediaRecorder
import android.provider.MediaStore
import android.util.Range
import android.util.Size
import android.view.Surface
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.suspendCancellableCoroutine
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Manages real CameraX 1.5 lifecycle binding, Camera2Interop Pro/Macro controls,
 * live luma histogram + low-light analysis, JPEG capture bytes, and VideoCapture<Recorder>.
 */
class CameraEngine(private val context: Context) {

    private var cameraProvider: ProcessCameraProvider? = null
    private var activeCamera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var lastAnalysisTimestamp = 0L

    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private val analysisExecutor = Executors.newSingleThreadExecutor()

    var currentCapabilities: CameraCapabilities = CameraCapabilities()
        private set

    fun bind(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        mode: CameraMode,
        isFrontCamera: Boolean,
        settings: CameraSettings,
        onCapabilitiesReady: (CameraCapabilities) -> Unit,
        onLumaUpdated: (histogram: List<Float>, avgLuma: Float) -> Unit,
        onError: (String) -> Unit,
    ) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            runCatching {
                val provider = future.get()
                cameraProvider = provider

                val hasBack = provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                val hasFront = provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                val useFront = when {
                    isFrontCamera && hasFront -> true
                    !isFrontCamera && hasBack -> false
                    hasFront -> true
                    else -> false
                }
                val selector = if (useFront) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                val ratioConst = if (settings.aspectRatio == AspectRatioOption.SIXTEEN_NINE) {
                    AspectRatio.RATIO_16_9
                } else {
                    AspectRatio.RATIO_4_3
                }
                val resolutionSelector = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(
                        AspectRatioStrategy(ratioConst, AspectRatioStrategy.FALLBACK_RULE_AUTO)
                    )
                    .build()

                val preview = Preview.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .build()
                    .also { it.surfaceProvider = previewView.surfaceProvider }

                val captureMode = when (mode) {
                    CameraMode.NIGHT, CameraMode.MACRO, CameraMode.PORTRAIT, CameraMode.PRO ->
                        ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
                    CameraMode.ACTION -> ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
                    else -> ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
                }

                val imgCapture = ImageCapture.Builder()
                    .setCaptureMode(captureMode)
                    .setResolutionSelector(resolutionSelector)
                    .setJpegQuality(settings.jpegQuality.coerceIn(70, 100))
                    .build()
                imageCapture = imgCapture

                val analyzer = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { ia ->
                        ia.setAnalyzer(analysisExecutor) { proxy ->
                            val now = System.currentTimeMillis()
                            if (now - lastAnalysisTimestamp >= 180L) {
                                lastAnalysisTimestamp = now
                                val (bins, avg) = computeLumaHistogram(proxy)
                                ContextCompat.getMainExecutor(context).execute {
                                    onLumaUpdated(bins, avg)
                                }
                            }
                            proxy.close()
                        }
                    }
                imageAnalysis = analyzer

                provider.unbindAll()

                val cam = if (mode == CameraMode.VIDEO) {
                    val tempCamInfo = runCatching { provider.getCameraInfo(selector) }.getOrNull()
                    val videoProfiles = tempCamInfo?.let { detectVideoProfileSupport(it) } ?: VideoProfileSupport()
                    if (videoProfiles.hasAnyProfile) {
                        val targetQuality = when {
                            settings.videoQuality == VideoQualityOption.UHD_4K && videoProfiles.has4k -> Quality.UHD
                            videoProfiles.hasFhd -> Quality.FHD
                            videoProfiles.hasHd -> Quality.HD
                            else -> Quality.SD
                        }
                        val qualitySelector = QualitySelector.from(
                            targetQuality,
                            FallbackStrategy.lowerQualityOrHigherThan(targetQuality),
                        )
                        val recorder = Recorder.Builder()
                            .setQualitySelector(qualitySelector)
                            .build()
                        val vidCapture = VideoCapture.withOutput(recorder)
                        runCatching {
                            videoCapture = vidCapture
                            provider.bindToLifecycle(lifecycleOwner, selector, preview, imgCapture, vidCapture)
                        }.getOrElse {
                            videoCapture = null
                            provider.unbindAll()
                            bindPhotoUseCasesSafely(provider, lifecycleOwner, selector, preview, imgCapture, analyzer)
                        }
                    } else {
                        videoCapture = null
                        bindPhotoUseCasesSafely(provider, lifecycleOwner, selector, preview, imgCapture, analyzer)
                    }
                } else {
                    videoCapture = null
                    bindPhotoUseCasesSafely(provider, lifecycleOwner, selector, preview, imgCapture, analyzer)
                }

                activeCamera = cam
                val caps = queryCapabilities(cam, hasFront, hasBack)
                currentCapabilities = caps
                onCapabilitiesReady(caps)
            }.onFailure { err ->
                onError(err.localizedMessage ?: "Gagal membuka kamera.")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun bindPhotoUseCasesSafely(
        provider: ProcessCameraProvider,
        lifecycleOwner: LifecycleOwner,
        selector: CameraSelector,
        preview: Preview,
        imgCapture: ImageCapture,
        analyzer: ImageAnalysis,
    ): Camera {
        return runCatching {
            provider.bindToLifecycle(lifecycleOwner, selector, preview, imgCapture, analyzer)
        }.getOrElse {
            // LEGACY Camera2 devices & some emulators support only 2 simultaneous surfaces
            provider.unbindAll()
            provider.bindToLifecycle(lifecycleOwner, selector, preview, imgCapture)
        }
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun queryCapabilities(camera: Camera, hasFront: Boolean, hasBack: Boolean): CameraCapabilities {
        val zoom = camera.cameraInfo.zoomState.value
        val evRange = camera.cameraInfo.exposureState.exposureCompensationRange
        val evStep = camera.cameraInfo.exposureState.exposureCompensationStep.toFloat().takeIf { it > 0f } ?: 0.33f
        val hasFlash = camera.cameraInfo.hasFlashUnit()

        var minFocusDist = 0f
        var supportsManualFocus = false
        var supportsManualExp = false
        var isoMin = 50
        var isoMax = 3200
        var shutterMin = 1_000_000L
        var shutterMax = 250_000_000L
        var supports4k = false
        var hasMacro = false

        runCatching {
            val c2Info = Camera2CameraInfo.from(camera.cameraInfo)
            val focusDist = c2Info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE)
            if (focusDist != null && focusDist > 0f) {
                minFocusDist = focusDist
                supportsManualFocus = true
                // Lenses focusing closer than ~25 cm (4 diopters) support strong macro focus
                hasMacro = focusDist >= 4.0f
            }

            val afModes = c2Info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)
            if (afModes != null && afModes.contains(CaptureRequest.CONTROL_AF_MODE_MACRO)) {
                hasMacro = true
            }

            val caps = c2Info.getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
            if (caps != null && caps.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR)) {
                supportsManualExp = true
            }
            val isoRange: Range<Int>? = c2Info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
            if (isoRange != null) {
                isoMin = isoRange.lower
                isoMax = isoRange.upper.coerceAtMost(12800)
            }
            val expRange: Range<Long>? = c2Info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
            if (expRange != null) {
                shutterMin = expRange.lower.coerceAtLeast(100_000L)
                shutterMax = expRange.upper.coerceAtMost(1_000_000_000L)
            }

            // Check if any physical camera or ultra-wide lens is available on device
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            if (manager != null && (zoom?.minZoomRatio ?: 1f) < 0.85f) {
                hasMacro = true
            }

            // Check video EncoderProfiles / CamcorderProfile directly so CameraX never logs
            // "CapabilitiesByQuality: No supported EncoderProfiles" on virtual/unsupported cameras.
            val videoSupport = detectVideoProfileSupport(camera.cameraInfo)
            supports4k = videoSupport.has4k
        }

        return CameraCapabilities(
            minZoom = zoom?.minZoomRatio ?: 1f,
            maxZoom = (zoom?.maxZoomRatio ?: 8f).coerceAtLeast(1f),
            minEvIndex = evRange.lower,
            maxEvIndex = evRange.upper,
            evStep = evStep,
            hasFlashUnit = hasFlash,
            hasFrontCamera = hasFront,
            hasBackCamera = hasBack,
            supportsManualFocus = supportsManualFocus,
            minFocusDistance = minFocusDist,
            supportsManualExposure = supportsManualExp,
            isoMin = isoMin,
            isoMax = isoMax,
            shutterMinNs = shutterMin,
            shutterMaxNs = shutterMax,
            supports4kVideo = supports4k,
            hasUltraWideOrMacro = hasMacro,
        )
    }

    private data class VideoProfileSupport(
        val has4k: Boolean = false,
        val hasFhd: Boolean = false,
        val hasHd: Boolean = false,
        val hasSd: Boolean = false,
    ) {
        val hasAnyProfile: Boolean get() = has4k || hasFhd || hasHd || hasSd
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun detectVideoProfileSupport(cameraInfo: androidx.camera.core.CameraInfo): VideoProfileSupport {
        val c2Info = runCatching { Camera2CameraInfo.from(cameraInfo) }.getOrNull()
            ?: return VideoProfileSupport()

        // Inspect SCALER_STREAM_CONFIGURATION_MAP silently — avoids E/MediaProfiles spam
        // on devices/emulators missing specific CamcorderProfile qualities (8, 6, 4).
        val recorderSizes = runCatching {
            c2Info.getCameraCharacteristic(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                ?.getOutputSizes(MediaRecorder::class.java)
        }.getOrNull()

        if (recorderSizes.isNullOrEmpty()) {
            return VideoProfileSupport()
        }

        return VideoProfileSupport(
            has4k = recorderSizes.any { it.width >= 3840 && it.height >= 2160 },
            hasFhd = recorderSizes.any { it.width >= 1920 && it.height >= 1080 },
            hasHd = recorderSizes.any { it.width >= 1280 && it.height >= 720 },
            hasSd = recorderSizes.any { it.width >= 640 && it.height >= 480 },
        )
    }

    fun setZoomRatio(ratio: Float) {
        val cam = activeCamera ?: return
        val clamped = ratio.coerceIn(currentCapabilities.minZoom, currentCapabilities.maxZoom)
        cam.cameraControl.setZoomRatio(clamped)
    }

    fun setFlashMode(setting: FlashSetting, isFrontCamera: Boolean) {
        val capture = imageCapture ?: return
        if (isFrontCamera) {
            capture.flashMode = ImageCapture.FLASH_MODE_OFF
            return
        }
        capture.flashMode = when (setting) {
            FlashSetting.OFF -> ImageCapture.FLASH_MODE_OFF
            FlashSetting.AUTO -> ImageCapture.FLASH_MODE_AUTO
            FlashSetting.ON -> ImageCapture.FLASH_MODE_ON
        }
    }

    fun setTorch(enabled: Boolean) {
        val cam = activeCamera ?: return
        if (cam.cameraInfo.hasFlashUnit()) {
            cam.cameraControl.enableTorch(enabled)
        }
    }

    fun setExposureIndex(evIndex: Int) {
        val cam = activeCamera ?: return
        val clamped = evIndex.coerceIn(currentCapabilities.minEvIndex, currentCapabilities.maxEvIndex)
        cam.cameraControl.setExposureCompensationIndex(clamped)
    }

    fun tapToFocus(previewView: PreviewView, x: Float, y: Float, onResult: (Boolean) -> Unit) {
        val cam = activeCamera ?: return
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(
            point,
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE,
        )
            .setAutoCancelDuration(4, TimeUnit.SECONDS)
            .build()

        val future = cam.cameraControl.startFocusAndMetering(action)
        future.addListener({
            runCatching { onResult(future.get().isFocusSuccessful) }
                .onFailure { onResult(false) }
        }, ContextCompat.getMainExecutor(context))
    }

    /**
     * Applies real Camera2Interop options for Macro (Mikro), Night Sight (Malam), and Pro modes.
     */
    @OptIn(ExperimentalCamera2Interop::class)
    fun applyCamera2Options(
        mode: CameraMode,
        whiteBalance: WhiteBalancePreset,
        isManualFocus: Boolean,
        manualFocusNormalized: Float,
        manualIso: Int?,
        manualShutterNs: Long?,
        macroFocusDistanceNorm: Float,
    ) {
        val cam = activeCamera ?: return
        runCatching {
            val c2Control = Camera2CameraControl.from(cam.cameraControl)
            val builder = CaptureRequestOptions.Builder()

            // White balance preset
            val awbMode = when (whiteBalance) {
                WhiteBalancePreset.AUTO -> CaptureRequest.CONTROL_AWB_MODE_AUTO
                WhiteBalancePreset.DAYLIGHT -> CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT
                WhiteBalancePreset.CLOUDY -> CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT
                WhiteBalancePreset.TUNGSTEN -> CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT
                WhiteBalancePreset.FLUORESCENT -> CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT
            }
            builder.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, awbMode)

            // Focus strategy: Macro mode prioritizes closest focusing distance / AF_MODE_MACRO
            when {
                mode == CameraMode.MACRO && currentCapabilities.supportsManualFocus -> {
                    val diopters = (macroFocusDistanceNorm.coerceIn(0f, 1f)) * currentCapabilities.minFocusDistance
                    builder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
                    builder.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, diopters)
                }
                mode == CameraMode.MACRO -> {
                    builder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_MACRO)
                }
                isManualFocus && currentCapabilities.supportsManualFocus -> {
                    val diopters = (manualFocusNormalized.coerceIn(0f, 1f)) * currentCapabilities.minFocusDistance
                    builder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
                    builder.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, diopters)
                }
                else -> {
                    builder.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AF_MODE,
                        CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                    )
                }
            }

            // Manual exposure for Pro mode (only when hardware declares manual sensor support)
            if (mode == CameraMode.PRO && currentCapabilities.supportsManualExposure && (manualIso != null || manualShutterNs != null)) {
                builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
                manualIso?.let { iso ->
                    val clampedIso = iso.coerceIn(currentCapabilities.isoMin, currentCapabilities.isoMax)
                    builder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, clampedIso)
                }
                manualShutterNs?.let { ns ->
                    val clampedNs = ns.coerceIn(currentCapabilities.shutterMinNs, currentCapabilities.shutterMaxNs)
                    builder.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, clampedNs)
                }
            } else {
                builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            }

            c2Control.setCaptureRequestOptions(builder.build())
        }
    }

    /**
     * Captures a single in-memory JPEG byte array for computational processing (Night Sight, Portrait Bokeh, Macro).
     */
    suspend fun captureJpegBytes(): ByteArray = suspendCancellableCoroutine { cont ->
        val capture = imageCapture
        if (capture == null) {
            cont.resumeWithException(IllegalStateException("Kamera belum siap."))
            return@suspendCancellableCoroutine
        }

        capture.takePicture(
            cameraExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    try {
                        val buffer: ByteBuffer = image.planes[0].buffer
                        val bytes = ByteArray(buffer.remaining())
                        buffer.get(bytes)
                        cont.resume(bytes)
                    } catch (e: Exception) {
                        cont.resumeWithException(e)
                    } finally {
                        image.close()
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    cont.resumeWithException(exception)
                }
            }
        )
    }

    @SuppressLint("MissingPermission")
    fun startVideoRecording(
        mediaStoreRepo: MediaStoreRepository,
        withAudio: Boolean,
        onEvent: (VideoRecordEvent) -> Unit,
    ): Boolean {
        val vidCapture = videoCapture ?: return false
        val outputOptions = MediaStoreOutputOptions.Builder(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
        )
            .setContentValues(mediaStoreRepo.createVideoContentValues())
            .build()

        var pending = vidCapture.output.prepareRecording(context, outputOptions)
        if (withAudio) {
            pending = pending.withAudioEnabled()
        }

        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            onEvent(event)
        }
        return true
    }

    fun pauseVideoRecording() {
        activeRecording?.pause()
    }

    fun resumeVideoRecording() {
        activeRecording?.resume()
    }

    fun stopVideoRecording() {
        activeRecording?.stop()
        activeRecording = null
    }

    fun release() {
        runCatching { activeRecording?.stop() }
        activeRecording = null
        cameraProvider?.unbindAll()
        cameraExecutor.shutdown()
        analysisExecutor.shutdown()
    }

    private fun computeLumaHistogram(image: ImageProxy): Pair<List<Float>, Float> {
        val plane = image.planes.firstOrNull() ?: return Pair(emptyList(), 0.5f)
        val buffer = plane.buffer.duplicate()
        val binCount = 24
        val bins = IntArray(binCount)
        var total = 0L
        var samples = 0
        val step = 16
        val limit = buffer.limit()
        var pos = 0
        while (pos < limit) {
            val luma = buffer.get(pos).toInt() and 0xFF
            val bin = (luma * binCount) / 256
            bins[bin.coerceIn(0, binCount - 1)]++
            total += luma
            samples++
            pos += step
        }
        val maxBin = bins.maxOrNull()?.coerceAtLeast(1) ?: 1
        val normalized = bins.map { it.toFloat() / maxBin.toFloat() }
        val avg = if (samples > 0) (total.toFloat() / samples) / 255f else 0.5f
        return Pair(normalized, avg)
    }
}
