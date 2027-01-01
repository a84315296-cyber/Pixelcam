package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FilterBAndW
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.HdrOn
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.camera.AspectRatioOption
import com.example.camera.CameraMode
import com.example.camera.CameraUiState
import com.example.camera.ColorToneFilter
import com.example.camera.DocumentEnhanceMode
import com.example.camera.DocumentPreset
import com.example.camera.FlashSetting
import com.example.camera.GridMode
import com.example.camera.HdrMode
import com.example.camera.NightExposureOption
import com.example.camera.PortraitLighting
import com.example.camera.PortraitRetouch
import com.example.camera.ProParameter
import com.example.camera.TimerSetting
import com.example.camera.WhiteBalancePreset
import com.example.ui.theme.PixelAmber
import com.example.ui.theme.PixelCrimson
import com.example.ui.theme.PixelGlassBorder
import com.example.ui.theme.PixelGlassDark
import com.example.ui.theme.PixelGlassPill
import com.example.ui.theme.PixelIceBlue
import com.example.ui.theme.PixelMacroContainer
import com.example.ui.theme.PixelMacroTeal
import com.example.ui.theme.PixelMint
import com.example.ui.theme.PixelSkyContainer
import com.example.ui.theme.PixelSurfaceContainer
import com.example.ui.theme.PixelSurfaceHigh
import com.example.ui.theme.PixelTextMuted
import com.example.ui.theme.PixelTextPrimary
import com.example.ui.theme.PixelTextSecondary
import com.example.ui.theme.PixelVoidBlack
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun PixelTopBar(
    state: CameraUiState,
    onToggleQuickSettings: () -> Unit,
    onCycleFlash: () -> Unit,
    onOpenSettings: () -> Unit,
    onSwitchToNight: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Left: Quick Settings chevron button inside sleek glass pill
        Surface(
            onClick = onToggleQuickSettings,
            shape = CircleShape,
            color = if (state.showQuickSettings) PixelSkyContainer else PixelGlassPill,
            modifier = Modifier.testTag("quick_settings_toggle"),
        ) {
            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (state.showQuickSettings) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Pengaturan cepat kamera",
                    tint = PixelTextPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        // Center: Live status pill (Recording timer, Auto Night suggestion, or Profile + HDR+ badge)
        when {
            state.isRecordingVideo -> {
                val secs = (state.videoDurationMs / 1000L).toInt()
                val mm = secs / 60
                val ss = secs % 60
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(PixelCrimson)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(PixelTextPrimary),
                    )
                    Text(
                        text = String.format(Locale.US, "%02d:%02d • %s", mm, ss, state.settings.videoQuality.shortLabel),
                        style = MaterialTheme.typography.labelMedium,
                        color = PixelTextPrimary,
                    )
                }
            }
            state.lowLightDetected && state.mode == CameraMode.PHOTO -> {
                Surface(
                    onClick = onSwitchToNight,
                    shape = RoundedCornerShape(22.dp),
                    color = PixelAmber.copy(alpha = 0.2f),
                    modifier = Modifier
                        .border(1.dp, PixelAmber.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
                        .testTag("suggest_night_chip"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Rounded.NightsStay, null, tint = PixelAmber, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Aktifkan Malam",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = PixelAmber,
                        )
                    }
                }
            }
            else -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(PixelGlassPill)
                        .border(1.dp, PixelGlassBorder, RoundedCornerShape(22.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    val modeColor = when (state.mode) {
                        CameraMode.MACRO -> PixelMacroTeal
                        CameraMode.NIGHT -> PixelAmber
                        CameraMode.DOCUMENT -> PixelAmber
                        CameraMode.PORTRAIT -> PixelIceBlue
                        else -> PixelMint
                    }
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(modeColor),
                    )
                    Text(
                        text = buildString {
                            append(
                                when (state.mode) {
                                    CameraMode.VIDEO -> state.settings.videoQuality.shortLabel
                                    CameraMode.DOCUMENT -> "SCAN ${state.documentPreset.label.uppercase()}"
                                    CameraMode.MACRO -> "MIKRO"
                                    CameraMode.NIGHT -> "MALAM"
                                    else -> if (state.settings.hdrMode == HdrMode.ENHANCED) "HDR+" else state.settings.hdrMode.label.uppercase()
                                }
                            )
                            if (state.timerSetting != TimerSetting.OFF) append(" • ${state.timerSetting.label}")
                            if (state.colorTone != ColorToneFilter.ORIGINAL) append(" • ${state.colorTone.label}")
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = PixelTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Right: Flash quick toggle + Full Settings gear
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (state.mode != CameraMode.NIGHT && state.mode != CameraMode.PANORAMA) {
                Surface(
                    onClick = onCycleFlash,
                    shape = CircleShape,
                    color = if (state.flashSetting != FlashSetting.OFF) PixelAmber.copy(alpha = 0.22f) else PixelGlassPill,
                    modifier = Modifier.testTag("flash_toggle_button"),
                ) {
                    Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when (state.flashSetting) {
                                FlashSetting.OFF -> Icons.Rounded.FlashOff
                                FlashSetting.AUTO -> Icons.Rounded.FlashAuto
                                FlashSetting.ON -> Icons.Rounded.FlashOn
                            },
                            contentDescription = "Lampu kilat: ${state.flashSetting.label}",
                            tint = if (state.flashSetting != FlashSetting.OFF) PixelAmber else PixelTextPrimary,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
            }
            Surface(
                onClick = onOpenSettings,
                shape = CircleShape,
                color = PixelGlassPill,
                modifier = Modifier.testTag("settings_button"),
            ) {
                Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Semua pengaturan PixelCam",
                        tint = PixelTextPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun PixelQuickSettingsCard(
    state: CameraUiState,
    onSetFlash: (FlashSetting) -> Unit,
    onSetTimer: (TimerSetting) -> Unit,
    onSetRatio: (AspectRatioOption) -> Unit,
    onSetHdr: (HdrMode) -> Unit,
    onSetGrid: (GridMode) -> Unit,
    onToggleLeveler: () -> Unit,
    onToggleFilterBar: () -> Unit,
    onOpenFullSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = state.showQuickSettings,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(PixelGlassDark)
                .border(1.dp, PixelGlassBorder, RoundedCornerShape(24.dp))
                .padding(14.dp),
        ) {
            QuickChipRow(label = "Timer") {
                TimerSetting.entries.forEach { t ->
                    SelectablePillChip(
                        text = t.label,
                        selected = state.timerSetting == t,
                        onClick = { onSetTimer(t) },
                    )
                }
            }
            QuickChipRow(label = "HDR+") {
                HdrMode.entries.forEach { h ->
                    SelectablePillChip(
                        text = h.label,
                        selected = state.settings.hdrMode == h,
                        onClick = { onSetHdr(h) },
                    )
                }
            }
            QuickChipRow(label = "Rasio") {
                AspectRatioOption.entries.forEach { r ->
                    SelectablePillChip(
                        text = r.label,
                        selected = state.settings.aspectRatio == r,
                        onClick = { onSetRatio(r) },
                    )
                }
            }
            QuickChipRow(label = "Kisi") {
                GridMode.entries.forEach { g ->
                    SelectablePillChip(
                        text = g.label,
                        selected = state.settings.gridMode == g,
                        onClick = { onSetGrid(g) },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SelectablePillChip(
                    text = if (state.settings.showLeveler) "Level: Aktif" else "Level: Mati",
                    selected = state.settings.showLeveler,
                    onClick = onToggleLeveler,
                    modifier = Modifier.weight(1f),
                )
                SelectablePillChip(
                    text = "Filter Tone",
                    selected = state.showFilterBar,
                    onClick = onToggleFilterBar,
                    modifier = Modifier.weight(1f),
                )
            }
            Surface(
                onClick = onOpenFullSettings,
                shape = RoundedCornerShape(16.dp),
                color = PixelSurfaceHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("more_settings_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Rounded.Settings, null, tint = PixelIceBlue, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Profil Otomatis & Custom Lengkap",
                        style = MaterialTheme.typography.labelLarge,
                        color = PixelIceBlue,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickChipRow(label: String, content: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = PixelTextSecondary,
            modifier = Modifier.width(52.dp),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
        ) {
            content()
        }
    }
}

@Composable
fun SelectablePillChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    accent: Color = PixelIceBlue,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(if (selected) accent.copy(alpha = 0.22f) else PixelSurfaceContainer, label = "chip_bg")
    val fg by animateColorAsState(if (selected) accent else PixelTextSecondary, label = "chip_fg")
    val borderColor = if (selected) accent.copy(alpha = 0.7f) else PixelGlassBorder
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
            color = fg,
            maxLines = 1,
        )
    }
}

/**
 * Context-sensitive control strip floating inside/below viewfinder for Malam, Potret, Mikro, Dokumen, & Panorama.
 */
@Composable
fun ModeSpecificControlsBar(
    state: CameraUiState,
    onSelectNightExposure: (NightExposureOption) -> Unit,
    onSetPortraitAperture: (Float) -> Unit,
    onSelectPortraitLighting: (PortraitLighting) -> Unit,
    onSelectPortraitRetouch: (PortraitRetouch) -> Unit,
    onSetMacroFocus: (Float) -> Unit,
    onToggleMacro2x: () -> Unit,
    onToggleTorch: () -> Unit,
    onSelectDocPreset: (DocumentPreset) -> Unit,
    onSelectDocEnhance: (DocumentEnhanceMode) -> Unit,
    onFinishPanorama: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state.mode) {
        CameraMode.NIGHT -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = modifier
                    .horizontalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(22.dp))
                    .background(PixelGlassDark)
                    .border(1.dp, PixelAmber.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                NightExposureOption.entries.forEach { opt ->
                    val sel = state.nightExposure == opt
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (sel) PixelAmber.copy(alpha = 0.25f) else Color.Transparent)
                            .clickable { onSelectNightExposure(opt) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = opt.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (sel) PixelAmber else PixelTextSecondary,
                        )
                    }
                }
            }
        }

        CameraMode.PORTRAIT -> {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                // Bokeh Aperture slider pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(PixelGlassDark)
                        .border(1.dp, PixelGlassBorder, RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "f/${String.format(Locale.US, "%.1f", state.portraitApertureF)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = PixelAmber,
                        modifier = Modifier.width(42.dp),
                    )
                    Slider(
                        value = state.portraitApertureF,
                        onValueChange = onSetPortraitAperture,
                        valueRange = 1.4f..5.6f,
                        colors = SliderDefaults.colors(
                            thumbColor = PixelAmber,
                            activeTrackColor = PixelAmber,
                            inactiveTrackColor = PixelOutlineSafe,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("portrait_bokeh_slider"),
                    )
                    Text(
                        text = "Bokeh",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixelTextSecondary,
                    )
                }
                // Lighting & Retouch quick pills
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    PortraitLighting.entries.forEach { light ->
                        SelectablePillChip(
                            text = light.label,
                            selected = state.portraitLighting == light,
                            onClick = { onSelectPortraitLighting(light) },
                            accent = PixelIceBlue,
                        )
                    }
                    SelectablePillChip(
                        text = "Halus: ${state.portraitRetouch.label}",
                        selected = state.portraitRetouch != PortraitRetouch.OFF,
                        onClick = {
                            val next = when (state.portraitRetouch) {
                                PortraitRetouch.OFF -> PortraitRetouch.SOFT
                                PortraitRetouch.SOFT -> PortraitRetouch.NATURAL
                                PortraitRetouch.NATURAL -> PortraitRetouch.OFF
                            }
                            onSelectPortraitRetouch(next)
                        },
                        accent = PixelAmber,
                    )
                }
            }
        }

        CameraMode.MACRO -> {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(PixelGlassDark)
                        .border(1.dp, PixelMacroTeal.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Rounded.Spa, null, tint = PixelMacroTeal, modifier = Modifier.size(18.dp))
                    Slider(
                        value = state.macroFocusDistanceNorm,
                        onValueChange = onSetMacroFocus,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = PixelMacroTeal,
                            activeTrackColor = PixelMacroTeal,
                            inactiveTrackColor = PixelOutlineSafe,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("macro_focus_slider"),
                    )
                    Text(
                        text = "${(30 - state.macroFocusDistanceNorm * 26).roundToInt()}cm",
                        style = MaterialTheme.typography.labelMedium,
                        color = PixelMacroTeal,
                        modifier = Modifier.width(38.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectablePillChip(
                        text = if (state.macroMagnify2x) "Loupe 2×: ON" else "Loupe 2×",
                        selected = state.macroMagnify2x,
                        onClick = onToggleMacro2x,
                        accent = PixelMacroTeal,
                    )
                    if (state.capabilities.hasFlashUnit) {
                        SelectablePillChip(
                            text = if (state.isTorchOn) "LED Bantu: ON" else "LED Bantu",
                            selected = state.isTorchOn,
                            onClick = onToggleTorch,
                            accent = PixelAmber,
                        )
                    }
                }
            }
        }

        CameraMode.DOCUMENT -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
            ) {
                DocumentPreset.entries.forEach { preset ->
                    SelectablePillChip(
                        text = preset.label,
                        selected = state.documentPreset == preset,
                        onClick = { onSelectDocPreset(preset) },
                        accent = PixelAmber,
                    )
                }
                Spacer(Modifier.width(4.dp))
                DocumentEnhanceMode.entries.forEach { enh ->
                    SelectablePillChip(
                        text = enh.label,
                        selected = state.documentEnhance == enh,
                        onClick = { onSelectDocEnhance(enh) },
                        accent = PixelIceBlue,
                    )
                }
                if (state.capabilities.hasFlashUnit) {
                    SelectablePillChip(
                        text = if (state.isTorchOn) "LED ON" else "LED",
                        selected = state.isTorchOn,
                        onClick = onToggleTorch,
                        accent = PixelMint,
                    )
                }
            }
        }

        CameraMode.PANORAMA -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = modifier
                    .clip(RoundedCornerShape(22.dp))
                    .background(PixelGlassDark)
                    .border(1.dp, PixelAmber.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "Panorama ${state.panoramaShotsCount}/5",
                    style = MaterialTheme.typography.labelMedium,
                    color = PixelAmber,
                )
                if (state.panoramaShotsCount >= 2) {
                    Surface(
                        onClick = onFinishPanorama,
                        shape = RoundedCornerShape(14.dp),
                        color = PixelAmber,
                    ) {
                        Text(
                            text = "Satukan",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = PixelVoidBlack,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        else -> Unit
    }
}

private val PixelOutlineSafe = Color(0xFF475060)

@Composable
fun ColorToneFilterBar(
    selected: ColorToneFilter,
    onSelect: (ColorToneFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .clip(RoundedCornerShape(20.dp))
            .background(PixelGlassDark)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        ColorToneFilter.entries.forEach { tone ->
            SelectablePillChip(
                text = tone.label,
                selected = selected == tone,
                onClick = { onSelect(tone) },
                accent = PixelIceBlue,
            )
        }
    }
}

/**
 * Iconic Google Pixel floating zoom pill (`0.5× / 1× / 2× / 5×`).
 */
@Composable
fun ZoomSelectorPill(
    zoomRatio: Float,
    minZoom: Float,
    maxZoom: Float,
    onSelectZoom: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val stops = buildList {
        if (minZoom < 0.85f) add(0.5f)
        add(1f)
        if (maxZoom >= 2f) add(2f)
        if (maxZoom >= 4.5f) add(5f)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(PixelGlassPill)
            .border(1.dp, PixelGlassBorder, RoundedCornerShape(28.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        stops.forEach { stop ->
            val clamped = stop.coerceIn(minZoom, maxZoom)
            val isClosest = stops.minByOrNull { kotlin.math.abs(it - zoomRatio) } == stop
            val label = if (isClosest) {
                val formatted = if (kotlin.math.abs(zoomRatio - stop) < 0.08f) {
                    if (stop < 1f) ".5×" else "${stop.toInt()}×"
                } else {
                    String.format(Locale.US, "%.1f×", zoomRatio)
                }
                formatted
            } else {
                if (stop < 1f) ".5" else "${stop.toInt()}"
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(width = if (isClosest) 46.dp else 36.dp, height = 34.dp)
                    .clip(CircleShape)
                    .background(if (isClosest) PixelTextPrimary.copy(alpha = 0.2f) else Color.Transparent)
                    .clickable { onSelectZoom(clamped) },
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = if (isClosest) 12.sp else 11.sp,
                        fontWeight = if (isClosest) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (isClosest) PixelAmber else PixelTextPrimary.copy(alpha = 0.8f),
                )
            }
        }
    }
}

/**
 * Pixel 9/10 Pro horizontal ruler control drawer for EV, Shadows, WB, Manual Focus, Shutter, ISO.
 */
@Composable
fun ProControlsDrawer(
    state: CameraUiState,
    onSelectParam: (ProParameter) -> Unit,
    onSetEv: (Int) -> Unit,
    onSetShadow: (Float) -> Unit,
    onSetWb: (WhiteBalancePreset) -> Unit,
    onSetManualFocus: (Boolean, Float) -> Unit,
    onSetIso: (Int?) -> Unit,
    onSetShutter: (Long?) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(PixelGlassDark)
            .border(1.dp, PixelGlassBorder, RoundedCornerShape(22.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        // Parameter selector row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
            ) {
                ProParameter.entries.forEach { param ->
                    val sel = state.selectedProParam == param
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (sel) PixelSkyContainer else PixelSurfaceContainer)
                            .clickable { onSelectParam(param) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = param.shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (sel) PixelIceBlue else PixelTextSecondary,
                        )
                    }
                }
            }
            IconButton(onClick = onReset, modifier = Modifier.testTag("pro_reset_button")) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Reset Pro", tint = PixelTextSecondary, modifier = Modifier.size(20.dp))
            }
        }

        // Active parameter interactive control
        when (state.selectedProParam) {
            ProParameter.BRIGHTNESS -> {
                val rangeMin = state.capabilities.minEvIndex.toFloat()
                val rangeMax = state.capabilities.maxEvIndex.toFloat().coerceAtLeast(rangeMin + 1f)
                ProSliderRow(
                    label = "EV ${if (state.evIndex > 0) "+" else ""}${String.format(Locale.US, "%.1f", state.evIndex * state.capabilities.evStep)}",
                    value = state.evIndex.toFloat(),
                    range = rangeMin..rangeMax,
                    onValueChange = { onSetEv(it.roundToInt()) },
                )
            }
            ProParameter.SHADOWS -> {
                ProSliderRow(
                    label = "SHD ${if (state.shadowTone > 0) "+" else ""}${(state.shadowTone * 100).roundToInt()}",
                    value = state.shadowTone,
                    range = -1f..1f,
                    onValueChange = onSetShadow,
                )
            }
            ProParameter.WB -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    WhiteBalancePreset.entries.forEach { wb ->
                        SelectablePillChip(
                            text = wb.label,
                            selected = state.whiteBalance == wb,
                            onClick = { onSetWb(wb) },
                            accent = PixelAmber,
                        )
                    }
                }
            }
            ProParameter.FOCUS -> {
                if (state.capabilities.supportsManualFocus) {
                    ProSliderRow(
                        label = if (state.isManualFocus) "MF ${(state.manualFocusNormalized * 100).roundToInt()}%" else "AF Auto",
                        value = state.manualFocusNormalized,
                        range = 0f..1f,
                        onValueChange = { onSetManualFocus(true, it) },
                    )
                } else {
                    Text(
                        text = "Fokus manual tidak didukung oleh sensor kamera ini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PixelTextMuted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            ProParameter.ISO -> {
                val isoOptions = listOf(null, 50, 100, 200, 400, 800, 1600, 3200)
                if (state.capabilities.supportsManualExposure) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        isoOptions.forEach { iso ->
                            SelectablePillChip(
                                text = iso?.toString() ?: "Auto",
                                selected = state.manualIso == iso,
                                onClick = { onSetIso(iso) },
                                accent = PixelIceBlue,
                            )
                        }
                    }
                } else {
                    Text(
                        text = "ISO manual memakai penyesuaian EV otomatis pada perangkat ini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PixelTextMuted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            ProParameter.SHUTTER -> {
                val shutterStops = listOf<Pair<String, Long?>>(
                    "Auto" to null,
                    "1/1000" to 1_000_000L,
                    "1/500" to 2_000_000L,
                    "1/250" to 4_000_000L,
                    "1/125" to 8_000_000L,
                    "1/60" to 16_666_666L,
                    "1/30" to 33_333_333L,
                    "1/15" to 66_666_666L,
                    "1/4" to 250_000_000L,
                )
                if (state.capabilities.supportsManualExposure) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        shutterStops.forEach { (label, ns) ->
                            SelectablePillChip(
                                text = label,
                                selected = state.manualShutterNs == ns,
                                onClick = { onSetShutter(ns) },
                                accent = PixelIceBlue,
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Kecepatan rana manual tidak didukung sensor pada perangkat ini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PixelTextMuted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = PixelIceBlue,
            modifier = Modifier.width(68.dp),
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = PixelIceBlue,
                activeTrackColor = PixelIceBlue,
                inactiveTrackColor = PixelOutlineSafe,
            ),
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * Iconic bottom Pixel shutter row: Gallery Thumbnail | Morphing Shutter Button | Flip / Pause / Snapshot.
 */
@Composable
fun PixelShutterRow(
    state: CameraUiState,
    onOpenGallery: () -> Unit,
    onShutterClick: () -> Unit,
    onFlipCamera: () -> Unit,
    onTogglePauseVideo: () -> Unit,
    onVideoSnapshot: () -> Unit,
    onToggleProDrawer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val flipRotation by animateFloatAsState(
        targetValue = if (state.isFrontCamera) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 220f),
        label = "flip_rot",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left slot (weighted so shutter stays mathematically centered)
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (state.isRecordingVideo) {
                Surface(
                    onClick = onTogglePauseVideo,
                    shape = CircleShape,
                    color = PixelSurfaceHigh,
                    modifier = Modifier.testTag("video_pause_button"),
                ) {
                    Box(modifier = Modifier.size(54.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (state.isVideoPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = if (state.isVideoPaused) "Lanjutkan rekaman" else "Jeda rekaman",
                            tint = PixelTextPrimary,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            } else {
                Surface(
                    onClick = onOpenGallery,
                    shape = CircleShape,
                    color = PixelSurfaceContainer,
                    modifier = Modifier
                        .border(2.dp, PixelGlassBorder, CircleShape)
                        .testTag("gallery_thumbnail_button"),
                ) {
                    Box(modifier = Modifier.size(54.dp), contentAlignment = Alignment.Center) {
                        if (state.latestMediaUri != null) {
                            AsyncImage(
                                model = state.latestMediaUri,
                                contentDescription = "Buka galeri foto terbaru",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = "Galeri kosong",
                                tint = PixelTextSecondary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }

        // Center: Iconic Pixel morphing shutter button
        val outerSize = 82.dp
        val isVideo = state.mode == CameraMode.VIDEO
        val isRecording = state.isRecordingVideo
        val innerRadius by animateDpAsState(if (isRecording) 10.dp else 32.dp, label = "shutter_rad")
        val innerSize by animateDpAsState(if (isRecording) 28.dp else 64.dp, label = "shutter_size")
        val innerColor by animateColorAsState(
            when {
                isVideo -> PixelCrimson
                state.mode == CameraMode.NIGHT -> PixelAmber
                state.mode == CameraMode.MACRO -> PixelMacroTeal
                state.mode == CameraMode.DOCUMENT -> PixelIceBlue
                else -> PixelTextPrimary
            },
            label = "shutter_color",
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(outerSize)
                .clip(CircleShape)
                .clickable(enabled = !state.isCapturing || state.mode == CameraMode.NIGHT, onClick = onShutterClick)
                .testTag("shutter_button"),
        ) {
            Canvas(modifier = Modifier.size(outerSize)) {
                val stroke = 4.dp.toPx()
                drawCircle(
                    color = PixelTextPrimary.copy(alpha = 0.85f),
                    radius = (size.minDimension / 2f) - stroke / 2f,
                    style = Stroke(width = stroke),
                )
                if (state.mode == CameraMode.NIGHT && state.isCapturing) {
                    drawArc(
                        color = PixelAmber,
                        startAngle = -90f,
                        sweepAngle = 360f * state.captureProgress.coerceIn(0.05f, 1f),
                        useCenter = false,
                        style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(innerSize)
                    .clip(RoundedCornerShape(innerRadius))
                    .background(innerColor),
            ) {
                when {
                    isRecording -> Unit
                    state.mode == CameraMode.NIGHT -> Icon(
                        Icons.Rounded.NightsStay,
                        contentDescription = "Ambil foto malam",
                        tint = PixelVoidBlack,
                        modifier = Modifier.size(28.dp),
                    )
                    state.mode == CameraMode.MACRO -> Icon(
                        Icons.Rounded.Spa,
                        contentDescription = "Ambil foto mikro",
                        tint = PixelMacroContainer,
                        modifier = Modifier.size(26.dp),
                    )
                    state.mode == CameraMode.DOCUMENT -> Icon(
                        Icons.Rounded.DocumentScanner,
                        contentDescription = "Pindai dokumen otomatis",
                        tint = PixelVoidBlack,
                        modifier = Modifier.size(26.dp),
                    )
                    else -> Unit
                }
            }
        }

        // Right slot (weighted so shutter stays mathematically centered)
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterEnd,
        ) {
            if (state.isRecordingVideo) {
                Surface(
                    onClick = onVideoSnapshot,
                    shape = CircleShape,
                    color = PixelSurfaceHigh,
                    modifier = Modifier.testTag("video_snapshot_button"),
                ) {
                    Box(modifier = Modifier.size(54.dp), contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(PixelTextPrimary),
                        )
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        onClick = onToggleProDrawer,
                        shape = CircleShape,
                        color = if (state.showProDrawer) PixelSkyContainer else PixelSurfaceHigh,
                        modifier = Modifier.testTag("pro_drawer_toggle"),
                    ) {
                        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Kontrol Pro",
                                tint = if (state.showProDrawer) PixelIceBlue else PixelTextPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Surface(
                        onClick = onFlipCamera,
                        shape = CircleShape,
                        color = PixelSurfaceHigh,
                        modifier = Modifier.testTag("flip_camera_button"),
                    ) {
                        Box(modifier = Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.FlipCameraAndroid,
                                contentDescription = "Ganti kamera depan atau belakang",
                                tint = PixelTextPrimary,
                                modifier = Modifier
                                    .size(23.dp)
                                    .rotate(flipRotation),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Scrollable Pixel Camera mode selector carousel with active pill capsule.
 */
@Composable
fun ModeCarousel(
    selectedMode: CameraMode,
    enabled: Boolean,
    onSelectMode: (CameraMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CameraMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            val accent = when (mode) {
                CameraMode.MACRO -> PixelMacroTeal
                CameraMode.NIGHT -> PixelAmber
                CameraMode.DOCUMENT -> PixelIceBlue
                CameraMode.VIDEO -> PixelCrimson
                else -> PixelTextPrimary
            }
            val bg by animateColorAsState(
                if (selected) PixelSurfaceHigh else Color.Transparent,
                label = "mode_bg",
            )
            val fg by animateColorAsState(
                if (selected) accent else PixelTextMuted,
                label = "mode_fg",
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(22.dp))
                    .background(bg)
                    .clickable(enabled = enabled) { onSelectMode(mode) }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("mode_${mode.name.lowercase()}"),
            ) {
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp,
                    ),
                    color = fg,
                    maxLines = 1,
                )
            }
        }
    }
}
