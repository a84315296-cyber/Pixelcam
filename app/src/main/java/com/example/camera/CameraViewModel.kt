package com.example.camera

import android.app.Application
import android.graphics.Bitmap
import android.media.MediaActionSound
import android.net.Uri
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CameraViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    val cameraEngine = CameraEngine(context)
    private val settingsDataStore = SettingsDataStore(context)
    private val mediaStoreRepo = MediaStoreRepository(context)
    private val levelSensor = HorizonLevelSensor(context)
    private val actionSound = runCatching { MediaActionSound() }.getOrNull()

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    // In-memory uncropped bitmap for instant Document/KTP crop review adjustments
    private val _docPreviewBitmap = MutableStateFlow<Bitmap?>(null)
    val docPreviewBitmap: StateFlow<Bitmap?> = _docPreviewBitmap.asStateFlow()

    private var rawDocumentBitmap: Bitmap? = null
    private val panoramaFrames = mutableListOf<Bitmap>()

    private var timerJob: Job? = null
    private var zoomHintJob: Job? = null
    private var toastJob: Job? = null
    private var focusClearJob: Job? = null

    private var boundLifecycleOwner: LifecycleOwner? = null
    private var boundPreviewView: PreviewView? = null

    init {
        viewModelScope.launch {
            settingsDataStore.settingsFlow.collect { saved ->
                val prev = _uiState.value.settings
                _uiState.update { it.copy(settings = saved) }
                if (prev.aspectRatio != saved.aspectRatio || prev.videoQuality != saved.videoQuality) {
                    rebindIfReady()
                }
            }
        }
        viewModelScope.launch {
            levelSensor.observeLevel().collect { level ->
                _uiState.update { it.copy(levelState = level) }
            }
        }
        refreshGallery()
    }

    fun bindCamera(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        boundLifecycleOwner = lifecycleOwner
        boundPreviewView = previewView
        rebindIfReady()
    }

    private fun rebindIfReady() {
        val owner = boundLifecycleOwner ?: return
        val preview = boundPreviewView ?: return
        val state = _uiState.value

        cameraEngine.bind(
            lifecycleOwner = owner,
            previewView = preview,
            mode = state.mode,
            isFrontCamera = state.isFrontCamera,
            settings = state.settings,
            onCapabilitiesReady = { caps ->
                val clampedZoom = when {
                    state.mode == CameraMode.MACRO -> if (caps.hasUltraWideOrMacro) {
                        1.0f.coerceIn(caps.minZoom, caps.maxZoom)
                    } else {
                        1.8f.coerceIn(caps.minZoom, caps.maxZoom)
                    }
                    else -> state.zoomRatio.coerceIn(caps.minZoom, caps.maxZoom)
                }
                val autoAdjustedSettings = if (state.settings.activeProfile == ConfigProfile.AUTO_BEST) {
                    buildAutoBestSettings(caps, state.settings)
                } else {
                    state.settings
                }
                _uiState.update {
                    it.copy(
                        capabilities = caps,
                        settings = autoAdjustedSettings,
                        zoomRatio = clampedZoom,
                        cameraError = null,
                        isStreaming = true,
                    )
                }
                cameraEngine.setZoomRatio(clampedZoom)
                cameraEngine.setFlashMode(state.flashSetting, state.isFrontCamera)
                cameraEngine.setExposureIndex(state.evIndex)
                applyCurrentCamera2Options()
                if (state.mode == CameraMode.MACRO && state.macroTorchAuto && !state.isFrontCamera) {
                    cameraEngine.setTorch(true)
                    _uiState.update { it.copy(isTorchOn = true) }
                } else if (state.mode != CameraMode.VIDEO && state.isTorchOn && state.mode != CameraMode.MACRO) {
                    cameraEngine.setTorch(false)
                    _uiState.update { it.copy(isTorchOn = false) }
                }
            },
            onLumaUpdated = { histogram, avgLuma ->
                _uiState.update {
                    it.copy(
                        lumaHistogram = histogram,
                        avgLuma = avgLuma,
                        lowLightDetected = avgLuma < 0.22f,
                    )
                }
            },
            onError = { msg ->
                _uiState.update { it.copy(cameraError = msg, isStreaming = false) }
            },
        )
    }

    private fun applyCurrentCamera2Options() {
        val s = _uiState.value
        cameraEngine.applyCamera2Options(
            mode = s.mode,
            whiteBalance = s.whiteBalance,
            isManualFocus = s.isManualFocus,
            manualFocusNormalized = s.manualFocusNormalized,
            manualIso = s.manualIso,
            manualShutterNs = s.manualShutterNs,
            macroFocusDistanceNorm = s.macroFocusDistanceNorm,
        )
    }

    fun selectMode(mode: CameraMode) {
        if (_uiState.value.isRecordingVideo) return
        val prev = _uiState.value.mode
        if (prev == mode) return

        // Reset temporary overlays when leaving modes
        if (prev == CameraMode.PANORAMA && panoramaFrames.isNotEmpty()) {
            clearPanoramaBuffer()
        }
        if (prev == CameraMode.MACRO && _uiState.value.isTorchOn) {
            cameraEngine.setTorch(false)
        }

        val shouldShowPro = mode == CameraMode.PRO
        val defaultZoom = when {
            mode == CameraMode.MACRO && !_uiState.value.capabilities.hasUltraWideOrMacro ->
                1.8f.coerceIn(_uiState.value.capabilities.minZoom, _uiState.value.capabilities.maxZoom)
            mode == CameraMode.PORTRAIT ->
                1.5f.coerceIn(_uiState.value.capabilities.minZoom, _uiState.value.capabilities.maxZoom)
            else -> 1f.coerceIn(_uiState.value.capabilities.minZoom, _uiState.value.capabilities.maxZoom)
        }

        _uiState.update {
            it.copy(
                mode = mode,
                zoomRatio = defaultZoom,
                showProDrawer = shouldShowPro,
                showQuickSettings = false,
                showDualExposure = false,
                isTorchOn = if (mode == CameraMode.VIDEO) it.isTorchOn else false,
                macroMagnify2x = if (mode == CameraMode.MACRO) it.macroMagnify2x else false,
                panoramaShotsCount = 0,
                isPanoramaActive = false,
                panoramaGuidanceProgress = 0f,
                statusToast = when (mode) {
                    CameraMode.MACRO -> "Mode Mikro aktif — dekatkan 4–15 cm ke objek"
                    CameraMode.PORTRAIT -> "Mode Potret Bokeh — ketuk wajah atau objek"
                    CameraMode.NIGHT -> "Mode Malam — tahan perangkat tetap stabil"
                    CameraMode.DOCUMENT -> "Arahkan ke KTP atau berkas di dalam bingkai"
                    CameraMode.PANORAMA -> "Ketuk rana untuk mulai memindai panorama"
                    else -> null
                },
                toastToken = System.currentTimeMillis(),
            )
        }
        if (mode != CameraMode.PHOTO) {
            rebindIfReady()
        } else if (prev == CameraMode.VIDEO || prev == CameraMode.MACRO || prev == CameraMode.NIGHT || prev == CameraMode.ACTION) {
            rebindIfReady()
        } else {
            cameraEngine.setZoomRatio(defaultZoom)
            applyCurrentCamera2Options()
        }
    }

    fun stepMode(delta: Int) {
        val modes = CameraMode.entries
        val idx = modes.indexOf(_uiState.value.mode)
        val next = (idx + delta).coerceIn(0, modes.lastIndex)
        if (next != idx) selectMode(modes[next])
    }

    fun toggleCameraLens() {
        if (_uiState.value.isRecordingVideo) return
        val caps = _uiState.value.capabilities
        if (!caps.hasFrontCamera || !caps.hasBackCamera) {
            showToast("Lensa kedua tidak tersedia")
            return
        }
        _uiState.update {
            it.copy(
                isFrontCamera = !it.isFrontCamera,
                zoomRatio = 1f,
                isTorchOn = false,
                focusIndicator = null,
            )
        }
        rebindIfReady()
    }

    fun setZoomRatio(ratio: Float, showHint: Boolean = true) {
        val caps = _uiState.value.capabilities
        val clamped = ratio.coerceIn(caps.minZoom, caps.maxZoom)
        cameraEngine.setZoomRatio(clamped)
        _uiState.update { it.copy(zoomRatio = clamped, zoomHintVisible = showHint) }
        if (showHint) {
            zoomHintJob?.cancel()
            zoomHintJob = viewModelScope.launch {
                delay(1400)
                _uiState.update { it.copy(zoomHintVisible = false) }
            }
        }
    }

    fun cycleFlash() {
        val next = when (_uiState.value.flashSetting) {
            FlashSetting.OFF -> FlashSetting.AUTO
            FlashSetting.AUTO -> FlashSetting.ON
            FlashSetting.ON -> FlashSetting.OFF
        }
        _uiState.update { it.copy(flashSetting = next) }
        cameraEngine.setFlashMode(next, _uiState.value.isFrontCamera)
    }

    fun setFlash(setting: FlashSetting) {
        _uiState.update { it.copy(flashSetting = setting) }
        cameraEngine.setFlashMode(setting, _uiState.value.isFrontCamera)
    }

    fun toggleTorch() {
        val next = !_uiState.value.isTorchOn
        cameraEngine.setTorch(next)
        _uiState.update { it.copy(isTorchOn = next, macroTorchAuto = if (it.mode == CameraMode.MACRO) next else it.macroTorchAuto) }
    }

    fun setTimer(timer: TimerSetting) {
        _uiState.update { it.copy(timerSetting = timer) }
    }

    fun setColorTone(tone: ColorToneFilter) {
        _uiState.update { it.copy(colorTone = tone) }
    }

    fun setNightExposure(option: NightExposureOption) {
        _uiState.update { it.copy(nightExposure = option) }
    }

    fun setPortraitAperture(apertureF: Float) {
        _uiState.update { it.copy(portraitApertureF = apertureF.coerceIn(1.4f, 5.6f)) }
    }

    fun setPortraitLighting(lighting: PortraitLighting) {
        _uiState.update { it.copy(portraitLighting = lighting) }
    }

    fun setPortraitRetouch(retouch: PortraitRetouch) {
        _uiState.update { it.copy(portraitRetouch = retouch) }
    }

    fun setMacroFocusDistance(norm: Float) {
        val clamped = norm.coerceIn(0f, 1f)
        _uiState.update { it.copy(macroFocusDistanceNorm = clamped) }
        applyCurrentCamera2Options()
    }

    fun toggleMacroMagnify2x() {
        val enable = !_uiState.value.macroMagnify2x
        val targetZoom = if (enable) 2.5f else 1.2f
        _uiState.update { it.copy(macroMagnify2x = enable) }
        setZoomRatio(targetZoom)
    }

    fun setDocumentPreset(preset: DocumentPreset) {
        _uiState.update { it.copy(documentPreset = preset) }
        if (_uiState.value.documentAutoCropPending) {
            recomputeDocumentPreview()
        }
    }

    fun setDocumentEnhance(mode: DocumentEnhanceMode) {
        _uiState.update { it.copy(documentEnhance = mode) }
        if (_uiState.value.documentAutoCropPending) {
            recomputeDocumentPreview()
        }
    }

    fun setDocumentCropMargin(margin: Float) {
        _uiState.update { it.copy(documentCropMargin = margin.coerceIn(-0.08f, 0.12f)) }
        if (_uiState.value.documentAutoCropPending) {
            recomputeDocumentPreview()
        }
    }

    fun setEvIndex(index: Int) {
        val caps = _uiState.value.capabilities
        val clamped = index.coerceIn(caps.minEvIndex, caps.maxEvIndex)
        cameraEngine.setExposureIndex(clamped)
        _uiState.update { it.copy(evIndex = clamped) }
    }

    fun setShadowTone(tone: Float) {
        _uiState.update { it.copy(shadowTone = tone.coerceIn(-1f, 1f)) }
    }

    fun setWhiteBalance(wb: WhiteBalancePreset) {
        _uiState.update { it.copy(whiteBalance = wb) }
        applyCurrentCamera2Options()
    }

    fun setManualFocus(enabled: Boolean, norm: Float) {
        _uiState.update { it.copy(isManualFocus = enabled, manualFocusNormalized = norm.coerceIn(0f, 1f)) }
        applyCurrentCamera2Options()
    }

    fun setManualIso(iso: Int?) {
        _uiState.update { it.copy(manualIso = iso) }
        applyCurrentCamera2Options()
    }

    fun setManualShutter(ns: Long?) {
        _uiState.update { it.copy(manualShutterNs = ns) }
        applyCurrentCamera2Options()
    }

    fun selectProParameter(param: ProParameter) {
        _uiState.update { it.copy(selectedProParam = param) }
    }

    fun resetExposureAndPro() {
        cameraEngine.setExposureIndex(0)
        _uiState.update {
            it.copy(
                evIndex = 0,
                shadowTone = 0f,
                whiteBalance = WhiteBalancePreset.AUTO,
                isManualFocus = false,
                manualFocusNormalized = 0f,
                manualIso = null,
                manualShutterNs = null,
            )
        }
        applyCurrentCamera2Options()
    }

    fun toggleQuickSettings() = _uiState.update {
        it.copy(showQuickSettings = !it.showQuickSettings, showDualExposure = false, showFilterBar = false)
    }

    fun setShowFullSettings(show: Boolean) = _uiState.update {
        it.copy(showFullSettings = show, showQuickSettings = false)
    }

    fun toggleDualExposure() = _uiState.update {
        it.copy(showDualExposure = !it.showDualExposure, showQuickSettings = false, showProDrawer = false)
    }

    fun toggleProDrawer() = _uiState.update {
        it.copy(showProDrawer = !it.showProDrawer, showQuickSettings = false, showDualExposure = false)
    }

    fun toggleFilterBar() = _uiState.update {
        it.copy(showFilterBar = !it.showFilterBar, showQuickSettings = false)
    }

    fun setShowGallery(show: Boolean) {
        _uiState.update { it.copy(showGallerySheet = show, selectedGalleryItem = null) }
        if (show) refreshGallery()
    }

    fun selectGalleryItem(item: CapturedMediaItem?) {
        _uiState.update { it.copy(selectedGalleryItem = item) }
    }

    fun applyConfigProfile(profile: ConfigProfile) {
        val caps = _uiState.value.capabilities
        val cur = _uiState.value.settings
        val next = when (profile) {
            ConfigProfile.AUTO_BEST -> buildAutoBestSettings(caps, cur)
            ConfigProfile.NATURAL_SHARP -> cur.copy(
                activeProfile = ConfigProfile.NATURAL_SHARP,
                hdrMode = HdrMode.AUTO,
                jpegQuality = 98,
                nightBoostStrength = 0.60f,
                macroSharpness = 0.85f,
                gridMode = GridMode.RULE_OF_THIRDS,
                showLeveler = true,
                showHistogram = false,
                showFocusPeaking = true,
                aspectRatio = AspectRatioOption.FOUR_THREE,
            )
            ConfigProfile.NIGHT_MAX -> cur.copy(
                activeProfile = ConfigProfile.NIGHT_MAX,
                hdrMode = HdrMode.ENHANCED,
                jpegQuality = 96,
                nightBoostStrength = 0.96f,
                macroSharpness = 0.65f,
                showLeveler = true,
                showHistogram = true,
                showFocusPeaking = true,
            )
            ConfigProfile.PORTRAIT_GLOW -> cur.copy(
                activeProfile = ConfigProfile.PORTRAIT_GLOW,
                hdrMode = HdrMode.ENHANCED,
                jpegQuality = 96,
                mirrorSelfie = true,
                aspectRatio = AspectRatioOption.FOUR_THREE,
                showLeveler = true,
                showHistogram = false,
            )
            ConfigProfile.CUSTOM -> cur.copy(activeProfile = ConfigProfile.CUSTOM)
        }
        _uiState.update {
            it.copy(
                settings = next,
                nightBoostStrength = next.nightBoostStrength,
                macroSharpnessBoost = next.macroSharpness,
                portraitRetouch = if (profile == ConfigProfile.PORTRAIT_GLOW) PortraitRetouch.SOFT else it.portraitRetouch,
                colorTone = if (profile == ConfigProfile.NATURAL_SHARP) ColorToneFilter.ORIGINAL else it.colorTone,
            )
        }
        viewModelScope.launch { settingsDataStore.save(next) }
        showToast("Profil aktif: ${profile.label}")
        if (cur.aspectRatio != next.aspectRatio || cur.videoQuality != next.videoQuality) {
            rebindIfReady()
        }
    }

    private fun buildAutoBestSettings(caps: CameraCapabilities, current: CameraSettings): CameraSettings {
        return current.copy(
            activeProfile = ConfigProfile.AUTO_BEST,
            hdrMode = HdrMode.ENHANCED,
            aspectRatio = AspectRatioOption.FOUR_THREE,
            videoQuality = if (caps.supports4kVideo) VideoQualityOption.UHD_4K else VideoQualityOption.FHD,
            jpegQuality = 97,
            nightBoostStrength = 0.78f,
            macroSharpness = if (caps.hasUltraWideOrMacro) 0.72f else 0.85f,
            showLeveler = true,
            showFocusPeaking = caps.supportsManualFocus,
            mirrorSelfie = true,
        )
    }

    fun updateSettings(transform: (CameraSettings) -> CameraSettings) {
        val raw = transform(_uiState.value.settings)
        val next = raw.copy(activeProfile = ConfigProfile.CUSTOM)
        _uiState.update {
            it.copy(
                settings = next,
                nightBoostStrength = next.nightBoostStrength,
                macroSharpnessBoost = next.macroSharpness,
            )
        }
        viewModelScope.launch { settingsDataStore.save(next) }
    }

    fun resetAllSettings() {
        val autoBest = buildAutoBestSettings(_uiState.value.capabilities, CameraSettings())
        viewModelScope.launch {
            settingsDataStore.save(autoBest)
            _uiState.update {
                it.copy(
                    settings = autoBest,
                    nightBoostStrength = autoBest.nightBoostStrength,
                    macroSharpnessBoost = autoBest.macroSharpness,
                )
            }
            showToast("Kembali ke setelan Otomatis Terbaik")
        }
    }

    fun onTapToFocus(previewView: PreviewView, localX: Float, localY: Float, viewW: Float, viewH: Float) {
        if (viewW <= 0f || viewH <= 0f) return
        val nx = (localX / viewW).coerceIn(0.05f, 0.95f)
        val ny = (localY / viewH).coerceIn(0.05f, 0.95f)
        val token = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                focusIndicator = FocusIndicatorState(normalizedX = nx, normalizedY = ny, isFocused = false, token = token),
                portraitFocusX = if (it.mode == CameraMode.PORTRAIT) nx else it.portraitFocusX,
                portraitFocusY = if (it.mode == CameraMode.PORTRAIT) ny else it.portraitFocusY,
                showQuickSettings = false,
            )
        }
        cameraEngine.tapToFocus(previewView, localX, localY) { success ->
            _uiState.update { cur ->
                if (cur.focusIndicator?.token == token) {
                    cur.copy(focusIndicator = cur.focusIndicator.copy(isFocused = success))
                } else cur
            }
        }
        focusClearJob?.cancel()
        focusClearJob = viewModelScope.launch {
            delay(3600)
            _uiState.update { cur ->
                if (cur.focusIndicator?.token == token) cur.copy(focusIndicator = null) else cur
            }
        }
    }

    /**
     * Main shutter button dispatcher: handles Timer countdown, Night Sight multi-frame stacking,
     * Portrait Bokeh processing, Macro sharpening, Document KTP/A4 auto-crop, Panorama stitching, and Video.
     */
    fun onShutterClicked(hasAudioPermission: Boolean) {
        val state = _uiState.value
        if (state.mode == CameraMode.VIDEO) {
            toggleVideoRecording(hasAudioPermission)
            return
        }
        if (state.mode == CameraMode.PANORAMA) {
            capturePanoramaFrame()
            return
        }
        if (state.isCapturing) return

        if (state.countdownSecondsLeft > 0) {
            timerJob?.cancel()
            _uiState.update { it.copy(countdownSecondsLeft = 0) }
            return
        }

        val timerSec = state.timerSetting.seconds
        if (timerSec > 0) {
            timerJob?.cancel()
            timerJob = viewModelScope.launch {
                for (sec in timerSec downTo 1) {
                    _uiState.update { it.copy(countdownSecondsLeft = sec) }
                    delay(1000)
                }
                _uiState.update { it.copy(countdownSecondsLeft = 0) }
                executePhotoCapture()
            }
        } else {
            executePhotoCapture()
        }
    }

    private fun executePhotoCapture() {
        val state = _uiState.value
        _uiState.update {
            it.copy(
                isCapturing = true,
                captureProgress = 0f,
                screenFlashActive = state.isFrontCamera && state.flashSetting == FlashSetting.ON,
                nightStackStatusText = if (state.mode == CameraMode.NIGHT) "Mengambil frame 1/${state.nightExposure.framesToStack}…" else "",
            )
        }

        viewModelScope.launch {
            if (state.isFrontCamera && state.flashSetting == FlashSetting.ON) {
                delay(180)
            }
            if (state.settings.shutterSound && state.mode != CameraMode.NIGHT) {
                runCatching { actionSound?.play(MediaActionSound.SHUTTER_CLICK) }
            }
            _uiState.update { it.copy(shutterBlinkToken = System.currentTimeMillis()) }

            runCatching {
                when (state.mode) {
                    CameraMode.NIGHT -> captureNightSightSequence(state)
                    CameraMode.DOCUMENT -> captureDocumentForReview(state)
                    else -> captureAndSaveSinglePhoto(state)
                }
            }.onFailure { err ->
                showToast("Gagal memotret: ${err.localizedMessage ?: "error"}")
            }

            _uiState.update {
                it.copy(
                    isCapturing = false,
                    captureProgress = 0f,
                    screenFlashActive = false,
                    nightStackStatusText = "",
                )
            }
        }
    }

    private suspend fun captureNightSightSequence(state: CameraUiState) {
        val opt = state.nightExposure
        val totalFrames = opt.framesToStack
        val frames = mutableListOf<Bitmap>()

        // Temporarily boost exposure slightly for dark environments
        val prevEv = state.evIndex
        if (state.lowLightDetected && prevEv < state.capabilities.maxEvIndex) {
            cameraEngine.setExposureIndex((prevEv + 2).coerceAtMost(state.capabilities.maxEvIndex))
        }

        try {
            val perFrameDelay = (opt.durationMs / totalFrames).coerceAtLeast(180L)
            for (i in 0 until totalFrames) {
                _uiState.update {
                    it.copy(
                        captureProgress = (i.toFloat() / totalFrames.toFloat()),
                        nightStackStatusText = if (opt.isAstro) "Astro · frame ${i + 1}/$totalFrames" else "Night Sight · ${i + 1}/$totalFrames",
                    )
                }
                val bytes = cameraEngine.captureJpegBytes()
                val decoded = withContext(Dispatchers.Default) {
                    ImageProcessor.decodeOrientedBitmap(
                        jpegBytes = bytes,
                        mirrorHorizontal = state.isFrontCamera && state.settings.mirrorSelfie,
                        maxDimension = 2048,
                    )
                }
                if (decoded != null) frames.add(decoded)
                if (i < totalFrames - 1) delay(perFrameDelay)
            }
            _uiState.update {
                it.copy(captureProgress = 0.92f, nightStackStatusText = "Menyatukan frame HDR+ Malam…")
            }

            if (frames.isEmpty()) throw IllegalStateException("Tidak ada frame malam")
            val stacked = withContext(Dispatchers.Default) {
                val night = ImageProcessor.stackAndEnhanceNightSight(frames, opt, state.nightBoostStrength)
                frames.forEach { it.recycle() }
                if (state.colorTone != ColorToneFilter.ORIGINAL) {
                    val toned = ImageProcessor.applyPostProcessing(
                        night, CameraMode.NIGHT, HdrMode.OFF, 0f, state.colorTone
                    )
                    if (toned !== night) night.recycle()
                    toned
                } else {
                    night
                }
            }
            val uri = mediaStoreRepo.saveBitmapJpeg(stacked, state.settings.jpegQuality, prefix = if (opt.isAstro) "PXL_ASTRO" else "PXL_NIGHT")
            stacked.recycle()
            if (uri != null) {
                onMediaSaved(uri, if (opt.isAstro) "Astro selesai disimpan" else "Night Sight disimpan")
            }
        } finally {
            cameraEngine.setExposureIndex(prevEv)
        }
    }

    private suspend fun captureDocumentForReview(state: CameraUiState) {
        val bytes = cameraEngine.captureJpegBytes()
        val raw = withContext(Dispatchers.Default) {
            ImageProcessor.decodeOrientedBitmap(
                jpegBytes = bytes,
                mirrorHorizontal = false,
                maxDimension = 2400,
            )
        } ?: throw IllegalStateException("Gagal mendekode gambar dokumen")

        rawDocumentBitmap?.recycle()
        rawDocumentBitmap = raw

        val result = withContext(Dispatchers.Default) {
            DocumentCropper.detectAndCrop(
                source = raw,
                preset = state.documentPreset,
                enhanceMode = state.documentEnhance,
                marginAdjustment = state.documentCropMargin,
            )
        }
        _docPreviewBitmap.value?.recycle()
        _docPreviewBitmap.value = result.croppedBitmap
        val label = if (result.detectedAutomatically) "Tepi dokumen terdeteksi otomatis" else "Dipotong sesuai bingkai ${state.documentPreset.label}"
        _uiState.update {
            it.copy(
                documentAutoCropPending = true,
                documentAutoBoundsLabel = label,
            )
        }
    }

    private fun recomputeDocumentPreview() {
        val raw = rawDocumentBitmap ?: return
        val state = _uiState.value
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                DocumentCropper.detectAndCrop(
                    source = raw,
                    preset = state.documentPreset,
                    enhanceMode = state.documentEnhance,
                    marginAdjustment = state.documentCropMargin,
                )
            }
            _docPreviewBitmap.value = result.croppedBitmap
            val label = if (result.detectedAutomatically) "Tepi dokumen terdeteksi otomatis" else "Dipotong sesuai bingkai ${state.documentPreset.label}"
            _uiState.update { it.copy(documentAutoBoundsLabel = label) }
        }
    }

    fun confirmSaveDocument() {
        val bmp = _docPreviewBitmap.value ?: return
        val state = _uiState.value
        viewModelScope.launch {
            val prefix = if (state.documentPreset == DocumentPreset.KTP) "PXL_KTP" else "PXL_DOC"
            val uri = mediaStoreRepo.saveBitmapJpeg(bmp, quality = 97, prefix = prefix)
            discardDocumentPreview()
            if (uri != null) {
                onMediaSaved(uri, "${state.documentPreset.label} tersimpan ke Galeri")
            } else {
                showToast("Gagal menyimpan dokumen")
            }
        }
    }

    fun discardDocumentPreview() {
        _docPreviewBitmap.value = null
        rawDocumentBitmap?.recycle()
        rawDocumentBitmap = null
        _uiState.update { it.copy(documentAutoCropPending = false, documentCropMargin = 0f, documentAutoBoundsLabel = "") }
    }

    private suspend fun captureAndSaveSinglePhoto(state: CameraUiState) {
        val bytes = cameraEngine.captureJpegBytes()
        val processed = withContext(Dispatchers.Default) {
            val oriented = ImageProcessor.decodeOrientedBitmap(
                jpegBytes = bytes,
                mirrorHorizontal = state.isFrontCamera && state.settings.mirrorSelfie,
                maxDimension = 2560,
            ) ?: return@withContext null

            val afterMode = when (state.mode) {
                CameraMode.PORTRAIT -> ImageProcessor.applyPortraitBokeh(
                    source = oriented,
                    focusX = state.portraitFocusX,
                    focusY = state.portraitFocusY,
                    apertureF = state.portraitApertureF,
                    lighting = state.portraitLighting,
                    retouch = state.portraitRetouch,
                )
                else -> ImageProcessor.applyPostProcessing(
                    source = oriented,
                    mode = state.mode,
                    hdrMode = state.settings.hdrMode,
                    shadowTone = state.shadowTone,
                    colorTone = state.colorTone,
                    macroSharpness = state.macroSharpnessBoost,
                )
            }
            if (afterMode !== oriented) oriented.recycle()
            afterMode
        } ?: return

        val prefix = when (state.mode) {
            CameraMode.PORTRAIT -> "PXL_PORTRAIT"
            CameraMode.MACRO -> "PXL_MACRO"
            CameraMode.ACTION -> "PXL_ACTION"
            CameraMode.PRO -> "PXL_PRO"
            else -> "PXL"
        }
        val uri = mediaStoreRepo.saveBitmapJpeg(processed, state.settings.jpegQuality, prefix = prefix)
        processed.recycle()
        if (uri != null) {
            val msg = when (state.mode) {
                CameraMode.PORTRAIT -> "Potret Bokeh (f/${"%.1f".format(state.portraitApertureF)}) disimpan"
                CameraMode.MACRO -> "Foto Mikro tajam disimpan"
                else -> null
            }
            onMediaSaved(uri, msg)
        }
    }

    fun capturePanoramaFrame() {
        if (_uiState.value.isCapturing) return
        if (panoramaFrames.size >= 5) {
            finishPanoramaStitch()
            return
        }
        _uiState.update { it.copy(isCapturing = true, isPanoramaActive = true) }
        viewModelScope.launch {
            runCatching {
                val bytes = cameraEngine.captureJpegBytes()
                val bmp = withContext(Dispatchers.Default) {
                    ImageProcessor.decodeOrientedBitmap(bytes, mirrorHorizontal = false, maxDimension = 1440)
                }
                if (bmp != null) {
                    panoramaFrames.add(bmp)
                    val count = panoramaFrames.size
                    _uiState.update {
                        it.copy(
                            panoramaShotsCount = count,
                            panoramaGuidanceProgress = (count / 5f).coerceIn(0f, 1f),
                            statusToast = if (count < 5) "Geser ke kanan lalu ketuk lagi ($count/5)" else "Menyatukan panorama…",
                            toastToken = System.currentTimeMillis(),
                        )
                    }
                    if (count >= 5) {
                        finishPanoramaStitch()
                    }
                }
            }.onFailure {
                showToast("Gagal menangkap frame panorama")
            }
            _uiState.update { it.copy(isCapturing = false) }
        }
    }

    fun finishPanoramaStitch() {
        if (panoramaFrames.isEmpty()) return
        val snapshot = panoramaFrames.toList()
        panoramaFrames.clear()
        _uiState.update { it.copy(isCapturing = true, isPanoramaActive = false, panoramaShotsCount = 0, panoramaGuidanceProgress = 0f) }
        viewModelScope.launch {
            val stitched = withContext(Dispatchers.Default) {
                ImageProcessor.stitchPanorama(snapshot).also {
                    snapshot.forEach { it.recycle() }
                }
            }
            val uri = mediaStoreRepo.saveBitmapJpeg(stitched, quality = 95, prefix = "PXL_PANO")
            stitched.recycle()
            _uiState.update { it.copy(isCapturing = false) }
            if (uri != null) onMediaSaved(uri, "Panorama tersimpan!")
        }
    }

    private fun clearPanoramaBuffer() {
        panoramaFrames.forEach { it.recycle() }
        panoramaFrames.clear()
    }

    private fun toggleVideoRecording(hasAudioPermission: Boolean) {
        val state = _uiState.value
        if (state.isRecordingVideo) {
            cameraEngine.stopVideoRecording()
            if (state.settings.shutterSound) {
                runCatching { actionSound?.play(MediaActionSound.STOP_VIDEO_RECORDING) }
            }
            return
        }

        if (state.settings.shutterSound) {
            runCatching { actionSound?.play(MediaActionSound.START_VIDEO_RECORDING) }
        }
        val started = cameraEngine.startVideoRecording(mediaStoreRepo, withAudio = hasAudioPermission) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    _uiState.update { it.copy(isRecordingVideo = true, isVideoPaused = false, videoDurationMs = 0L) }
                }
                is VideoRecordEvent.Status -> {
                    val durationMs = event.recordingStats.recordedDurationNanos / 1_000_000L
                    _uiState.update { it.copy(videoDurationMs = durationMs) }
                }
                is VideoRecordEvent.Pause -> _uiState.update { it.copy(isVideoPaused = true) }
                is VideoRecordEvent.Resume -> _uiState.update { it.copy(isVideoPaused = false) }
                is VideoRecordEvent.Finalize -> {
                    _uiState.update { it.copy(isRecordingVideo = false, isVideoPaused = false, videoDurationMs = 0L) }
                    if (!event.hasError()) {
                        val uri = event.outputResults.outputUri
                        if (uri != Uri.EMPTY) onMediaSaved(uri, "Video tersimpan ke Galeri")
                    } else {
                        showToast("Rekaman video dihentikan")
                    }
                }
            }
        }
        if (!started) showToast("Profil encoder video tidak tersedia pada kamera ini")
    }

    fun togglePauseVideo() {
        val state = _uiState.value
        if (!state.isRecordingVideo) return
        if (state.isVideoPaused) cameraEngine.resumeVideoRecording() else cameraEngine.pauseVideoRecording()
    }

    fun takeVideoSnapshot() {
        if (!_uiState.value.isRecordingVideo) return
        viewModelScope.launch {
            runCatching {
                val bytes = cameraEngine.captureJpegBytes()
                val bmp = withContext(Dispatchers.Default) {
                    ImageProcessor.decodeOrientedBitmap(bytes, mirrorHorizontal = _uiState.value.isFrontCamera && _uiState.value.settings.mirrorSelfie)
                }
                if (bmp != null) {
                    val uri = mediaStoreRepo.saveBitmapJpeg(bmp, 94, prefix = "PXL_SNAP")
                    bmp.recycle()
                    if (uri != null) onMediaSaved(uri, "Foto saat merekam disimpan")
                }
            }
        }
    }

    fun refreshGallery() {
        viewModelScope.launch {
            val items = mediaStoreRepo.loadRecentPixelCamMedia(limit = 60)
            _uiState.update {
                it.copy(
                    recentMedia = items,
                    latestMediaUri = items.firstOrNull()?.uri ?: it.latestMediaUri,
                )
            }
        }
    }

    fun deleteMedia(item: CapturedMediaItem) {
        viewModelScope.launch {
            val ok = mediaStoreRepo.deleteMedia(item.uri)
            if (ok) {
                _uiState.update { it.copy(selectedGalleryItem = null) }
                refreshGallery()
                showToast("Media dihapus")
            } else {
                showToast("Tidak dapat menghapus media")
            }
        }
    }

    suspend fun loadExif(item: CapturedMediaItem): MediaExifDetails = mediaStoreRepo.readExifDetails(item)

    private fun onMediaSaved(uri: Uri, toast: String?) {
        _uiState.update { it.copy(latestMediaUri = uri) }
        refreshGallery()
        if (toast != null) showToast(toast)
    }

    fun showToast(message: String) {
        val token = System.currentTimeMillis()
        _uiState.update { it.copy(statusToast = message, toastToken = token) }
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            delay(2600)
            _uiState.update { if (it.toastToken == token) it.copy(statusToast = null) else it }
        }
    }

    override fun onCleared() {
        super.onCleared()
        clearPanoramaBuffer()
        rawDocumentBitmap?.recycle()
        runCatching { actionSound?.release() }
        cameraEngine.release()
    }
}
