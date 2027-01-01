package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.camera.CameraMode
import com.example.camera.CameraViewModel
import com.example.camera.CapturedMediaItem
import com.example.ui.components.ColorToneFilterBar
import com.example.ui.components.DocumentGuideOverlay
import com.example.ui.components.DocumentReviewSheet
import com.example.ui.components.FullSettingsSheet
import com.example.ui.components.GalleryOverlay
import com.example.ui.components.HorizonLevelerOverlay
import com.example.ui.components.LumaHistogramOverlay
import com.example.ui.components.MacroFocusOverlay
import com.example.ui.components.ModeCarousel
import com.example.ui.components.ModeSpecificControlsBar
import com.example.ui.components.NightSightOverlay
import com.example.ui.components.PixelQuickSettingsCard
import com.example.ui.components.PixelShutterRow
import com.example.ui.components.PixelTopBar
import com.example.ui.components.PortraitFramingOverlay
import com.example.ui.components.ProControlsDrawer
import com.example.ui.components.TapFocusRingOverlay
import com.example.ui.components.ViewfinderGridOverlay
import com.example.ui.components.ZoomSelectorPill
import com.example.ui.theme.PixelGlassBorder
import com.example.ui.theme.PixelGlassDark
import com.example.ui.theme.PixelIceBlue
import com.example.ui.theme.PixelObsidianBg
import com.example.ui.theme.PixelSurfaceContainer
import com.example.ui.theme.PixelTextPrimary
import com.example.ui.theme.PixelTextSecondary
import com.example.ui.theme.PixelVoidBlack
import kotlinx.coroutines.delay

@Composable
fun CameraScreen(viewModel: CameraViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val docPreview by viewModel.docPreviewBitmap.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
    }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val picked = CapturedMediaItem(
                id = uri.hashCode().toLong(),
                uri = uri,
                displayName = uri.lastPathSegment ?: "Foto Perangkat",
                mimeType = context.contentResolver.getType(uri) ?: "image/jpeg",
                isVideo = (context.contentResolver.getType(uri)?.startsWith("video/") == true),
                dateAddedSec = System.currentTimeMillis() / 1000L,
                sizeBytes = 0L,
            )
            viewModel.selectGalleryItem(picked)
        }
    }

    // Request camera permission smoothly on first launch
    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Request mic permission politely when entering Video mode if not yet granted
    LaunchedEffect(state.mode) {
        if (state.mode == CameraMode.VIDEO && !hasAudioPermission) {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Shutter blink overlay animation
    var showShutterFlash by remember { mutableStateOf(false) }
    LaunchedEffect(state.shutterBlinkToken) {
        if (state.shutterBlinkToken > 0L) {
            showShutterFlash = true
            delay(85)
            showShutterFlash = false
        }
    }

    // Fullscreen Modal Overlays
    if (state.documentAutoCropPending && docPreview != null) {
        DocumentReviewSheet(
            bitmap = docPreview!!,
            statusLabel = state.documentAutoBoundsLabel,
            preset = state.documentPreset,
            enhanceMode = state.documentEnhance,
            marginAdjustment = state.documentCropMargin,
            onSelectPreset = viewModel::setDocumentPreset,
            onSelectEnhance = viewModel::setDocumentEnhance,
            onMarginChange = viewModel::setDocumentCropMargin,
            onRetake = viewModel::discardDocumentPreview,
            onSave = viewModel::confirmSaveDocument,
        )
        return
    }

    if (state.showGallerySheet) {
        GalleryOverlay(
            items = state.recentMedia,
            selectedItem = state.selectedGalleryItem,
            onSelectItem = viewModel::selectGalleryItem,
            onDeleteItem = viewModel::deleteMedia,
            onLoadExif = viewModel::loadExif,
            onLaunchPhotoPicker = {
                photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
            },
            onClose = { viewModel.setShowGallery(false) },
        )
        return
    }

    if (state.showFullSettings) {
        FullSettingsSheet(
            settings = state.settings,
            capabilities = state.capabilities,
            onApplyProfile = viewModel::applyConfigProfile,
            onUpdateSettings = viewModel::updateSettings,
            onResetSettings = viewModel::resetAllSettings,
            onClose = { viewModel.setShowFullSettings(false) },
        )
        return
    }

    if (!hasCameraPermission) {
        CameraPermissionScreen(
            onRequestPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
            onOpenAppSettings = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
                runCatching { context.startActivity(intent) }
            },
            onOpenGallery = { viewModel.setShowGallery(true) },
        )
        return
    }

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lifecycleOwner, hasCameraPermission) {
        if (hasCameraPermission) {
            viewModel.bindCamera(lifecycleOwner, previewView)
        }
        onDispose { }
    }

    var viewfinderSize by remember { mutableStateOf(IntSize.Zero) }
    var swipeAccumulator by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(PixelVoidBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        val isWide = maxWidth >= 600.dp

        if (isWide) {
            // Adaptive landscape / foldable / tablet layout with right control rail
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ViewfinderStage(
                        previewView = previewView,
                        state = state,
                        showShutterFlash = showShutterFlash,
                        onSizeChanged = { viewfinderSize = it },
                        onTapFocus = { x, y ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.onTapToFocus(previewView, x, y, viewfinderSize.width.toFloat(), viewfinderSize.height.toFloat())
                        },
                        onPinchZoom = { mult ->
                            viewModel.setZoomRatio(state.zoomRatio * mult)
                        },
                        onSwipeMode = { delta ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.stepMode(delta)
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                    PixelTopBar(
                        state = state,
                        onToggleQuickSettings = viewModel::toggleQuickSettings,
                        onCycleFlash = viewModel::cycleFlash,
                        onOpenSettings = { viewModel.setShowFullSettings(true) },
                        onSwitchToNight = { viewModel.selectMode(CameraMode.NIGHT) },
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                    PixelQuickSettingsCard(
                        state = state,
                        onSetFlash = viewModel::setFlash,
                        onSetTimer = viewModel::setTimer,
                        onSetRatio = { r -> viewModel.updateSettings { it.copy(aspectRatio = r) } },
                        onSetHdr = { h -> viewModel.updateSettings { it.copy(hdrMode = h) } },
                        onSetGrid = { g -> viewModel.updateSettings { it.copy(gridMode = g) } },
                        onToggleLeveler = { viewModel.updateSettings { it.copy(showLeveler = !it.showLeveler) } },
                        onToggleFilterBar = viewModel::toggleFilterBar,
                        onOpenFullSettings = { viewModel.setShowFullSettings(true) },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 62.dp),
                    )
                    ZoomSelectorPill(
                        zoomRatio = state.zoomRatio,
                        minZoom = state.capabilities.minZoom,
                        maxZoom = state.capabilities.maxZoom,
                        onSelectZoom = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setZoomRatio(it)
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp),
                    )
                }

                // Right control rail for foldables/tablets
                Column(
                    modifier = Modifier
                        .width(300.dp)
                        .fillMaxHeight()
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ModeSpecificControlsBar(
                        state = state,
                        onSelectNightExposure = viewModel::setNightExposure,
                        onSetPortraitAperture = viewModel::setPortraitAperture,
                        onSelectPortraitLighting = viewModel::setPortraitLighting,
                        onSelectPortraitRetouch = viewModel::setPortraitRetouch,
                        onSetMacroFocus = viewModel::setMacroFocusDistance,
                        onToggleMacro2x = viewModel::toggleMacroMagnify2x,
                        onToggleTorch = viewModel::toggleTorch,
                        onSelectDocPreset = viewModel::setDocumentPreset,
                        onSelectDocEnhance = viewModel::setDocumentEnhance,
                        onFinishPanorama = viewModel::finishPanoramaStitch,
                    )
                    PixelShutterRow(
                        state = state,
                        onOpenGallery = { viewModel.setShowGallery(true) },
                        onShutterClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.onShutterClicked(hasAudioPermission)
                        },
                        onFlipCamera = viewModel::toggleCameraLens,
                        onTogglePauseVideo = viewModel::togglePauseVideo,
                        onVideoSnapshot = viewModel::takeVideoSnapshot,
                        onToggleProDrawer = viewModel::toggleProDrawer,
                    )
                    ModeCarousel(
                        selectedMode = state.mode,
                        enabled = !state.isRecordingVideo,
                        onSelectMode = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.selectMode(it)
                        },
                    )
                }
            }
        } else {
            // Classic handheld Google Pixel 9 / 10 Pro portrait camera layout
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PixelTopBar(
                    state = state,
                    onToggleQuickSettings = viewModel::toggleQuickSettings,
                    onCycleFlash = viewModel::cycleFlash,
                    onOpenSettings = { viewModel.setShowFullSettings(true) },
                    onSwitchToNight = { viewModel.selectMode(CameraMode.NIGHT) },
                )

                // Viewfinder stage with rounded corners & all overlays
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ViewfinderStage(
                        previewView = previewView,
                        state = state,
                        showShutterFlash = showShutterFlash,
                        onSizeChanged = { viewfinderSize = it },
                        onTapFocus = { x, y ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.onTapToFocus(previewView, x, y, viewfinderSize.width.toFloat(), viewfinderSize.height.toFloat())
                        },
                        onPinchZoom = { mult -> viewModel.setZoomRatio(state.zoomRatio * mult) },
                        onSwipeMode = { delta ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.stepMode(delta)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(state.settings.aspectRatio.ratioValue, matchHeightConstraintsFirst = false)
                            .align(Alignment.Center),
                    )

                    // Quick Settings glass sheet floating over top of viewfinder
                    PixelQuickSettingsCard(
                        state = state,
                        onSetFlash = viewModel::setFlash,
                        onSetTimer = viewModel::setTimer,
                        onSetRatio = { r -> viewModel.updateSettings { it.copy(aspectRatio = r) } },
                        onSetHdr = { h -> viewModel.updateSettings { it.copy(hdrMode = h) } },
                        onSetGrid = { g -> viewModel.updateSettings { it.copy(gridMode = g) } },
                        onToggleLeveler = { viewModel.updateSettings { it.copy(showLeveler = !it.showLeveler) } },
                        onToggleFilterBar = viewModel::toggleFilterBar,
                        onOpenFullSettings = { viewModel.setShowFullSettings(true) },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 6.dp),
                    )

                    // Live Color Tone filter bar if toggled
                    androidx.compose.animation.AnimatedVisibility(
                        visible = state.showFilterBar && !state.showQuickSettings,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 58.dp),
                    ) {
                        ColorToneFilterBar(
                            selected = state.colorTone,
                            onSelect = viewModel::setColorTone,
                        )
                    }

                    // Zoom Selector Pill (`0.5× / 1× / 2× / 5×`)
                    if (state.mode != CameraMode.DOCUMENT) {
                        ZoomSelectorPill(
                            zoomRatio = state.zoomRatio,
                            minZoom = state.capabilities.minZoom,
                            maxZoom = state.capabilities.maxZoom,
                            onSelectZoom = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.setZoomRatio(it)
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 12.dp),
                        )
                    }

                    // Status Toast Pill
                    androidx.compose.animation.AnimatedVisibility(
                        visible = state.statusToast != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = if (state.mode == CameraMode.MACRO || state.mode == CameraMode.DOCUMENT) 58.dp else 14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(PixelGlassDark)
                                .border(1.dp, PixelGlassBorder, RoundedCornerShape(20.dp))
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = state.statusToast.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = PixelTextPrimary,
                            )
                        }
                    }
                }

                // Mode-specific context strip (Night duration, Portrait Bokeh, Macro focus, Document preset)
                Spacer(Modifier.height(6.dp))
                if (state.showProDrawer) {
                    ProControlsDrawer(
                        state = state,
                        onSelectParam = viewModel::selectProParameter,
                        onSetEv = viewModel::setEvIndex,
                        onSetShadow = viewModel::setShadowTone,
                        onSetWb = viewModel::setWhiteBalance,
                        onSetManualFocus = viewModel::setManualFocus,
                        onSetIso = viewModel::setManualIso,
                        onSetShutter = viewModel::setManualShutter,
                        onReset = viewModel::resetExposureAndPro,
                    )
                } else {
                    ModeSpecificControlsBar(
                        state = state,
                        onSelectNightExposure = viewModel::setNightExposure,
                        onSetPortraitAperture = viewModel::setPortraitAperture,
                        onSelectPortraitLighting = viewModel::setPortraitLighting,
                        onSelectPortraitRetouch = viewModel::setPortraitRetouch,
                        onSetMacroFocus = viewModel::setMacroFocusDistance,
                        onToggleMacro2x = viewModel::toggleMacroMagnify2x,
                        onToggleTorch = viewModel::toggleTorch,
                        onSelectDocPreset = viewModel::setDocumentPreset,
                        onSelectDocEnhance = viewModel::setDocumentEnhance,
                        onFinishPanorama = viewModel::finishPanoramaStitch,
                    )
                }

                Spacer(Modifier.height(10.dp))
                PixelShutterRow(
                    state = state,
                    onOpenGallery = { viewModel.setShowGallery(true) },
                    onShutterClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.onShutterClicked(hasAudioPermission)
                    },
                    onFlipCamera = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.toggleCameraLens()
                    },
                    onTogglePauseVideo = viewModel::togglePauseVideo,
                    onVideoSnapshot = viewModel::takeVideoSnapshot,
                    onToggleProDrawer = viewModel::toggleProDrawer,
                )

                Spacer(Modifier.height(10.dp))
                ModeCarousel(
                    selectedMode = state.mode,
                    enabled = !state.isRecordingVideo,
                    onSelectMode = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.selectMode(it)
                    },
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        }

        // Front-camera Screen Fill Flash overlay
        AnimatedVisibility(
            visible = state.screenFlashActive,
            enter = fadeIn(tween(80)),
            exit = fadeOut(tween(150)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PixelTextPrimary.copy(alpha = 0.92f)),
            )
        }
    }
}

@Composable
private fun ViewfinderStage(
    previewView: PreviewView,
    state: com.example.camera.CameraUiState,
    showShutterFlash: Boolean,
    onSizeChanged: (IntSize) -> Unit,
    onTapFocus: (Float, Float) -> Unit,
    onPinchZoom: (Float) -> Unit,
    onSwipeMode: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragAccum by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(PixelObsidianBg)
            .onSizeChanged(onSizeChanged)
            .pointerInput(state.isRecordingVideo) {
                detectTransformGestures { _, _, zoomChange, _ ->
                    if (zoomChange != 1f) {
                        onPinchZoom(zoomChange)
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onTapFocus(offset.x, offset.y)
                }
            }
            .pointerInput(state.isRecordingVideo) {
                if (!state.isRecordingVideo) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccum = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                        onDragEnd = {
                            when {
                                dragAccum > 140f -> onSwipeMode(-1)
                                dragAccum < -140f -> onSwipeMode(1)
                            }
                            dragAccum = 0f
                        },
                    )
                }
            },
    ) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize(),
        )

        // Composition Grid
        ViewfinderGridOverlay(gridMode = state.settings.gridMode)

        // Real-time Accelerometer Horizon Leveler
        if (state.settings.showLeveler && state.mode != CameraMode.DOCUMENT) {
            HorizonLevelerOverlay(levelState = state.levelState)
        }

        // Mode-specific viewfinder guides
        when (state.mode) {
            CameraMode.DOCUMENT -> DocumentGuideOverlay(preset = state.documentPreset)
            CameraMode.PORTRAIT -> PortraitFramingOverlay(
                focusX = state.portraitFocusX,
                focusY = state.portraitFocusY,
                apertureF = state.portraitApertureF,
            )
            CameraMode.MACRO -> MacroFocusOverlay(
                focusNorm = state.macroFocusDistanceNorm,
                showFocusPeaking = state.settings.showFocusPeaking,
                magnify2x = state.macroMagnify2x,
            )
            else -> Unit
        }

        // Live Luma Histogram (enabled via Settings / Night Max profile)
        if (state.settings.showHistogram) {
            LumaHistogramOverlay(
                bins = state.lumaHistogram,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp),
            )
        }

        TapFocusRingOverlay(state = state)
        NightSightOverlay(state = state)

        // Shutter blink
        AnimatedVisibility(
            visible = showShutterFlash,
            enter = fadeIn(tween(30)),
            exit = fadeOut(tween(110)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PixelVoidBlack.copy(alpha = 0.72f)),
            )
        }

        // Error fallback banner if camera hardware is unavailable
        if (state.cameraError != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PixelObsidianBg)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.CameraAlt, null, tint = PixelIceBlue, modifier = Modifier.size(44.dp))
                    Text(
                        text = "Kamera Tidak Tersedia",
                        style = MaterialTheme.typography.titleLarge,
                        color = PixelTextPrimary,
                    )
                    Text(
                        text = state.cameraError.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = PixelTextSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraPermissionScreen(
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenGallery: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PixelObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(PixelSurfaceContainer)
                .border(1.dp, PixelGlassBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.CameraAlt,
                contentDescription = null,
                tint = PixelIceBlue,
                modifier = Modifier.size(42.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = "Izinkan Akses Kamera",
            style = MaterialTheme.typography.headlineMedium,
            color = PixelTextPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "PixelCam memerlukan kamera untuk HDR+, Night Sight, Potret bokeh, kamera Mikro jarak dekat, scan KTP/berkas otomatis, dan video 4K.",
            style = MaterialTheme.typography.bodyLarge,
            color = PixelTextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        Button(
            onClick = onRequestPermission,
            shape = RoundedCornerShape(22.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PixelIceBlue, contentColor = PixelVoidBlack),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("grant_camera_permission_button"),
        ) {
            Text("Berikan Izin Kamera", modifier = Modifier.padding(vertical = 8.dp))
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onOpenAppSettings,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Buka Pengaturan Aplikasi", color = PixelTextPrimary, modifier = Modifier.padding(vertical = 8.dp))
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onOpenGallery,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Rounded.PhotoLibrary, null, tint = PixelIceBlue, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Lihat Galeri", color = PixelIceBlue, modifier = Modifier.padding(vertical = 8.dp))
        }
    }
}
