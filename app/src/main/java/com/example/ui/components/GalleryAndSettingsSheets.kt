package com.example.ui.components

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.camera.AspectRatioOption
import com.example.camera.CameraCapabilities
import com.example.camera.CameraSettings
import com.example.camera.CapturedMediaItem
import com.example.camera.ConfigProfile
import com.example.camera.GridMode
import com.example.camera.HdrMode
import com.example.camera.MediaExifDetails
import com.example.camera.VideoQualityOption
import com.example.ui.theme.PixelAmber
import com.example.ui.theme.PixelCrimsonSoft
import com.example.ui.theme.PixelGlassBorder
import com.example.ui.theme.PixelGlassDark
import com.example.ui.theme.PixelIceBlue
import com.example.ui.theme.PixelMacroTeal
import com.example.ui.theme.PixelMint
import com.example.ui.theme.PixelObsidianBg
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
fun GalleryOverlay(
    items: List<CapturedMediaItem>,
    selectedItem: CapturedMediaItem?,
    onSelectItem: (CapturedMediaItem?) -> Unit,
    onDeleteItem: (CapturedMediaItem) -> Unit,
    onLoadExif: suspend (CapturedMediaItem) -> MediaExifDetails,
    onLaunchPhotoPicker: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler {
        if (selectedItem != null) onSelectItem(null) else onClose()
    }

    if (selectedItem != null) {
        MediaDetailViewer(
            item = selectedItem,
            onBack = { onSelectItem(null) },
            onDelete = { onDeleteItem(selectedItem) },
            onLoadExif = { onLoadExif(selectedItem) },
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PixelObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("gallery_close_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = PixelTextPrimary)
                }
                Text(
                    text = "Galeri PixelCam",
                    style = MaterialTheme.typography.titleLarge,
                    color = PixelTextPrimary,
                )
            }
            TextButton(
                onClick = onLaunchPhotoPicker,
                modifier = Modifier.testTag("photo_picker_button"),
            ) {
                Icon(Icons.Rounded.PhotoLibrary, null, tint = PixelIceBlue, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Pilih Foto", color = PixelIceBlue)
            }
        }

        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(PixelSurfaceContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = PixelIceBlue,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Text(
                        text = "Belum Ada Foto",
                        style = MaterialTheme.typography.titleLarge,
                        color = PixelTextPrimary,
                    )
                    Text(
                        text = "Foto, Night Sight, Potret, Mikro, scan KTP/berkas, dan video dari PixelCam akan tampil otomatis di sini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PixelTextSecondary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onLaunchPhotoPicker,
                        colors = ButtonDefaults.buttonColors(containerColor = PixelIceBlue, contentColor = PixelVoidBlack),
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Text("Buka Pemilih Foto Perangkat")
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 112.dp),
                contentPadding = PaddingValues(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(items, key = { "${it.isVideo}_${it.id}" }) { media ->
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(PixelSurfaceContainer)
                            .clickable { onSelectItem(media) },
                    ) {
                        AsyncImage(
                            model = media.uri,
                            contentDescription = media.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (media.isVideo) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(PixelGlassDark)
                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Icon(Icons.Rounded.PlayCircle, null, tint = PixelTextPrimary, modifier = Modifier.size(12.dp))
                                    val s = (media.durationMs / 1000L).toInt()
                                    Text(
                                        text = String.format(Locale.US, "%d:%02d", s / 60, s % 60),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PixelTextPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaDetailViewer(
    item: CapturedMediaItem,
    onBack: () -> Unit,
    onDelete: () -> Unit,
    onLoadExif: suspend () -> MediaExifDetails,
) {
    val context = LocalContext.current
    var zoom by remember { mutableFloatStateOf(1f) }
    var showExif by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var exifDetails by remember { mutableStateOf<MediaExifDetails?>(null) }

    LaunchedEffect(showExif, item.uri) {
        if (showExif && exifDetails == null) {
            exifDetails = onLoadExif()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PixelVoidBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = PixelTextPrimary)
            }
            Text(
                text = item.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = PixelTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
            )
            IconButton(onClick = { showExif = true }) {
                Icon(Icons.Rounded.Info, contentDescription = "Detail EXIF", tint = PixelTextPrimary)
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(item.uri) {
                    detectTransformGestures { _, _, zoomChange, _ ->
                        zoom = (zoom * zoomChange).coerceIn(1f, 4f)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = item.uri,
                contentDescription = item.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(scaleX = zoom, scaleY = zoom),
            )
            if (item.isVideo) {
                Surface(
                    onClick = {
                        val playIntent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(item.uri, item.mimeType)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching { context.startActivity(playIntent) }
                    },
                    shape = CircleShape,
                    color = PixelGlassDark,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayCircle,
                        contentDescription = "Putar video",
                        tint = PixelTextPrimary,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(56.dp),
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            OutlinedButton(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = item.mimeType
                        putExtra(Intent.EXTRA_STREAM, item.uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching { context.startActivity(Intent.createChooser(shareIntent, "Bagikan dari PixelCam")) }
                },
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Rounded.Share, null, tint = PixelIceBlue, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Bagikan", color = PixelIceBlue)
            }
            OutlinedButton(
                onClick = { showDeleteConfirm = true },
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Rounded.Delete, null, tint = PixelCrimsonSoft, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Hapus", color = PixelCrimsonSoft)
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = PixelSurfaceContainer,
            title = { Text("Hapus Media?", color = PixelTextPrimary) },
            text = { Text("Item ini akan dihapus permanen dari galeri perangkat.", color = PixelTextSecondary) },
            confirmButton = {
                TextButton(onClick = { showDeleteConfirm = false; onDelete() }) {
                    Text("Hapus", color = PixelCrimsonSoft)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Batal", color = PixelTextSecondary)
                }
            },
        )
    }

    if (showExif) {
        val d = exifDetails
        AlertDialog(
            onDismissRequest = { showExif = false },
            containerColor = PixelSurfaceContainer,
            title = { Text("Detail EXIF", color = PixelTextPrimary) },
            text = {
                if (d == null) {
                    Text("Membaca metadata…", color = PixelTextSecondary)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ExifLine("File", d.fileName)
                        ExifLine("Tanggal", d.dateFormatted)
                        ExifLine("Resolusi", d.resolution)
                        ExifLine("Ukuran", d.fileSize)
                        ExifLine("Perangkat", d.cameraModel)
                        if (!item.isVideo) {
                            ExifLine("ISO", d.iso)
                            ExifLine("Rana", d.shutterSpeed)
                            ExifLine("Bukaan", d.aperture)
                            ExifLine("Fokus", d.focalLength)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showExif = false }) {
                    Text("Tutup", color = PixelIceBlue)
                }
            },
        )
    }
}

@Composable
private fun ExifLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = PixelTextMuted)
        Text(value, style = MaterialTheme.typography.labelMedium, color = PixelTextPrimary)
    }
}

/**
 * Full PixelCam Settings screen with:
 * - One-tap Config Profiles (Otomatis Terbaik / Tajam & Natural / Malam Maksimal / Potret & Selfie / Custom)
 * - Real detected hardware support report
 * - Full custom sliders (JPEG quality, Night Sight boost, Macro sharpness) & toggles persisted via DataStore.
 */
@Composable
fun FullSettingsSheet(
    settings: CameraSettings,
    capabilities: CameraCapabilities,
    onApplyProfile: (ConfigProfile) -> Unit,
    onUpdateSettings: ((CameraSettings) -> CameraSettings) -> Unit,
    onResetSettings: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler { onClose() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PixelObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("settings_close_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Tutup pengaturan", tint = PixelTextPrimary)
                }
                Column {
                    Text("Pengaturan PixelCam", style = MaterialTheme.typography.titleLarge, color = PixelTextPrimary)
                    Text(
                        text = "Profil: ${settings.activeProfile.label}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = PixelIceBlue,
                    )
                }
            }
            IconButton(onClick = onResetSettings, modifier = Modifier.testTag("settings_reset_button")) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Reset ke Otomatis Terbaik", tint = PixelTextSecondary)
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // Section 1: Auto-Best & Custom Config Profiles
            item {
                SettingsCard(title = "Profil Konfigurasi Kamera") {
                    Text(
                        text = "Pilih setelan otomatis terbaik sesuai sensor perangkat Anda, atau ubah parameter di bawah untuk mode Custom.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PixelTextSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ConfigProfile.entries.forEach { profile ->
                            val selected = settings.activeProfile == profile
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (selected) PixelSkyContainer else PixelSurfaceHigh)
                                    .border(
                                        1.dp,
                                        if (selected) PixelIceBlue.copy(alpha = 0.7f) else PixelGlassBorder,
                                        RoundedCornerShape(16.dp),
                                    )
                                    .clickable { onApplyProfile(profile) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("profile_${profile.name.lowercase()}"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = if (profile == ConfigProfile.CUSTOM) Icons.Rounded.Tune else Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = if (selected) PixelIceBlue else PixelAmber,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Column {
                                        Text(profile.label, style = MaterialTheme.typography.labelLarge, color = PixelTextPrimary)
                                        Text(profile.subtitle, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp), color = PixelTextSecondary)
                                    }
                                }
                                if (selected) {
                                    Icon(Icons.Rounded.CheckCircle, null, tint = PixelIceBlue, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Section 2: Real Hardware Capability Detection Report
            item {
                SettingsCard(title = "Dukungan Hardware Terdeteksi") {
                    HardwareBadgeRow("Video 4K UHD", capabilities.supports4kVideo)
                    HardwareBadgeRow("Fokus Mikro / Makro", capabilities.hasUltraWideOrMacro || capabilities.supportsManualFocus)
                    HardwareBadgeRow("Kontrol Manual ISO / Rana", capabilities.supportsManualExposure)
                    HardwareBadgeRow("Fokus Manual (MF)", capabilities.supportsManualFocus)
                    HardwareBadgeRow("Lampu Kilat / LED", capabilities.hasFlashUnit)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Rentang Zoom Sensor", style = MaterialTheme.typography.bodyMedium, color = PixelTextSecondary)
                        Text(
                            text = String.format(Locale.US, "%.1f× – %.1f×", capabilities.minZoom, capabilities.maxZoom),
                            style = MaterialTheme.typography.labelMedium,
                            color = PixelIceBlue,
                        )
                    }
                }
            }

            // Section 3: Custom Image Quality & Computational Tuning
            item {
                SettingsCard(title = "Kustomisasi Kualitas & Pemrosesan") {
                    Text("Mode HDR+", style = MaterialTheme.typography.bodyMedium, color = PixelTextSecondary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HdrMode.entries.forEach { mode ->
                            SelectablePillChip(
                                text = mode.label,
                                selected = settings.hdrMode == mode,
                                onClick = { onUpdateSettings { it.copy(hdrMode = mode) } },
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Resolusi Video", style = MaterialTheme.typography.bodyMedium, color = PixelTextSecondary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VideoQualityOption.entries.forEach { q ->
                            val enabled = q != VideoQualityOption.UHD_4K || capabilities.supports4kVideo
                            SelectablePillChip(
                                text = if (enabled) q.label else "${q.shortLabel} (Auto FHD)",
                                selected = settings.videoQuality == q,
                                onClick = { if (enabled) onUpdateSettings { it.copy(videoQuality = q) } },
                                accent = if (enabled) PixelIceBlue else PixelTextMuted,
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    SettingsSliderRow(
                        label = "Kualitas JPEG",
                        valueLabel = "${settings.jpegQuality}%",
                        value = settings.jpegQuality.toFloat(),
                        range = 75f..100f,
                        onValueChange = { v -> onUpdateSettings { it.copy(jpegQuality = v.roundToInt()) } },
                    )
                    SettingsSliderRow(
                        label = "Boost Night Sight",
                        valueLabel = "${(settings.nightBoostStrength * 100).roundToInt()}%",
                        value = settings.nightBoostStrength,
                        range = 0.25f..1.0f,
                        accent = PixelAmber,
                        onValueChange = { v -> onUpdateSettings { it.copy(nightBoostStrength = v) } },
                    )
                    SettingsSliderRow(
                        label = "Ketajaman Mikro",
                        valueLabel = "${(settings.macroSharpness * 100).roundToInt()}%",
                        value = settings.macroSharpness,
                        range = 0.1f..1.0f,
                        accent = PixelMacroTeal,
                        onValueChange = { v -> onUpdateSettings { it.copy(macroSharpness = v) } },
                    )
                }
            }

            // Section 4: Framing & Interface Toggles
            item {
                SettingsCard(title = "Komposisi & Tampilan") {
                    Text("Rasio Aspek Default", style = MaterialTheme.typography.bodyMedium, color = PixelTextSecondary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AspectRatioOption.entries.forEach { r ->
                            SelectablePillChip(
                                text = r.label,
                                selected = settings.aspectRatio == r,
                                onClick = { onUpdateSettings { it.copy(aspectRatio = r) } },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Jenis Kisi (Grid)", style = MaterialTheme.typography.bodyMedium, color = PixelTextSecondary)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        GridMode.entries.forEach { g ->
                            SelectablePillChip(
                                text = g.label,
                                selected = settings.gridMode == g,
                                onClick = { onUpdateSettings { it.copy(gridMode = g) } },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = PixelGlassBorder)
                    SettingsSwitchRow("Horizon Leveler", settings.showLeveler) { checked ->
                        onUpdateSettings { it.copy(showLeveler = checked) }
                    }
                    SettingsSwitchRow("Histogram Luma Langsung", settings.showHistogram) { checked ->
                        onUpdateSettings { it.copy(showHistogram = checked) }
                    }
                    SettingsSwitchRow("Indikator Fokus Peaking", settings.showFocusPeaking) { checked ->
                        onUpdateSettings { it.copy(showFocusPeaking = checked) }
                    }
                    SettingsSwitchRow("Cermin Kamera Selfie", settings.mirrorSelfie) { checked ->
                        onUpdateSettings { it.copy(mirrorSelfie = checked) }
                    }
                    SettingsSwitchRow("Suara Rana Kamera", settings.shutterSound) { checked ->
                        onUpdateSettings { it.copy(shutterSound = checked) }
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(PixelSurfaceContainer)
            .border(1.dp, PixelGlassBorder, RoundedCornerShape(22.dp))
            .padding(16.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = PixelTextPrimary,
        )
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun HardwareBadgeRow(label: String, supported: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = PixelTextSecondary)
        Text(
            text = if (supported) "Didukung ✓" else "Mode Fallback",
            style = MaterialTheme.typography.labelSmall,
            color = if (supported) PixelMint else PixelAmber,
        )
    }
}

@Composable
private fun SettingsSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color = PixelIceBlue,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = PixelTextSecondary)
            Text(valueLabel, style = MaterialTheme.typography.labelMedium, color = accent)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
            ),
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = PixelTextPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PixelVoidBlack,
                checkedTrackColor = PixelIceBlue,
            ),
        )
    }
}
