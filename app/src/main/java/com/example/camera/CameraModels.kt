package com.example.camera

import android.net.Uri
import androidx.compose.runtime.Immutable

enum class CameraMode(val label: String) {
    ACTION("Aksi"),
    NIGHT("Malam"),
    PORTRAIT("Potret"),
    PHOTO("Foto"),
    VIDEO("Video"),
    MACRO("Mikro"),
    DOCUMENT("Dokumen"),
    PANORAMA("Pano"),
    PRO("Pro"),
}

enum class DocumentPreset(val label: String, val aspectWidthToHeight: Float) {
    AUTO("Auto", 0f),
    KTP("KTP", 1.586f), // ISO/IEC 7810 ID-1 standard (85.6mm x 53.98mm)
    A4("Berkas A4", 1f / 1.414f), // ISO 216 A4 portrait ratio
}

enum class DocumentEnhanceMode(val label: String) {
    ORIGINAL("Asli"),
    CLEAN("Bersih"),
    BW("B&W"),
}

enum class FlashSetting(val label: String) {
    OFF("Mati"),
    AUTO("Otomatis"),
    ON("Nyala"),
}

enum class TimerSetting(val seconds: Int, val label: String) {
    OFF(0, "Mati"),
    S3(3, "3 dtk"),
    S10(10, "10 dtk"),
}

enum class NightExposureOption(val label: String, val framesToStack: Int, val durationMs: Long, val isAstro: Boolean = false) {
    AUTO("Auto", 2, 1200L),
    S1("1 dtk", 2, 1000L),
    S3("3 dtk", 3, 2400L),
    S6("6 dtk", 4, 3800L),
    ASTRO("Astro", 4, 5200L, isAstro = true),
}

enum class GridMode(val label: String) {
    OFF("Mati"),
    RULE_OF_THIRDS("3×3"),
    GRID_4X4("4×4"),
    GOLDEN_RATIO("Emas"),
}

enum class AspectRatioOption(val label: String, val ratioValue: Float) {
    FOUR_THREE("4:3", 3f / 4f),
    SIXTEEN_NINE("16:9", 9f / 16f),
}

enum class HdrMode(val label: String) {
    OFF("Mati"),
    AUTO("Otomatis"),
    ENHANCED("HDR+"),
}

enum class VideoQualityOption(val label: String, val shortLabel: String) {
    FHD("1080p FHD", "FHD"),
    UHD_4K("4K UHD", "4K"),
}

enum class ColorToneFilter(val label: String) {
    ORIGINAL("Asli"),
    PIXEL_VIVID("Vivid"),
    CINEMATIC("Sinem"),
    WARM_FILM("Hangat"),
    HIGH_CONTRAST("Tegas"),
    MONO("B&W"),
}

enum class PortraitLighting(val label: String) {
    NATURAL("Alami"),
    STUDIO("Studio"),
    GOLDEN("Emas"),
    MONO("Mono"),
}

enum class PortraitRetouch(val label: String) {
    OFF("Mati"),
    SOFT("Halus"),
    NATURAL("Glow"),
}

enum class WhiteBalancePreset(val label: String, val awbModeName: String) {
    AUTO("Auto", "AUTO"),
    DAYLIGHT("Siang", "DAYLIGHT"),
    CLOUDY("Berawan", "CLOUDY"),
    TUNGSTEN("Bohlam", "TUNGSTEN"),
    FLUORESCENT("Neon", "FLUORESCENT"),
}

enum class ProParameter(val label: String, val shortLabel: String) {
    BRIGHTNESS("Kecerahan", "EV"),
    SHADOWS("Bayangan", "SHD"),
    WB("White Bal", "WB"),
    FOCUS("Fokus", "MF"),
    SHUTTER("Rana", "S"),
    ISO("ISO", "ISO"),
}

@Immutable
data class CameraCapabilities(
    val minZoom: Float = 1f,
    val maxZoom: Float = 8f,
    val minEvIndex: Int = -6,
    val maxEvIndex: Int = 6,
    val evStep: Float = 0.33f,
    val hasFlashUnit: Boolean = false,
    val hasFrontCamera: Boolean = false,
    val hasBackCamera: Boolean = true,
    val supportsManualFocus: Boolean = false,
    val minFocusDistance: Float = 0f,
    val supportsManualExposure: Boolean = false,
    val isoMin: Int = 50,
    val isoMax: Int = 3200,
    val shutterMinNs: Long = 1_000_000L, // 1/1000s
    val shutterMaxNs: Long = 250_000_000L, // 1/4s
    val supports4kVideo: Boolean = false,
    val hasUltraWideOrMacro: Boolean = false,
)

enum class ConfigProfile(val label: String, val subtitle: String) {
    AUTO_BEST("Otomatis Terbaik", "Optimasi otomatis sesuai kemampuan kamera"),
    NATURAL_SHARP("Tajam & Natural", "Warna realistis, JPEG 98%, detail tinggi"),
    NIGHT_MAX("Malam Maksimal", "HDR+ & Night Sight agresif + Leveler"),
    PORTRAIT_GLOW("Potret & Selfie", "Bokeh halus, mirror selfie, rasio 4:3"),
    CUSTOM("Custom", "Konfigurasi kustom pilihan Anda"),
}

@Immutable
data class CameraSettings(
    val activeProfile: ConfigProfile = ConfigProfile.AUTO_BEST,
    val gridMode: GridMode = GridMode.RULE_OF_THIRDS,
    val showLeveler: Boolean = true,
    val shutterSound: Boolean = true,
    val mirrorSelfie: Boolean = true,
    val hdrMode: HdrMode = HdrMode.ENHANCED,
    val aspectRatio: AspectRatioOption = AspectRatioOption.FOUR_THREE,
    val videoQuality: VideoQualityOption = VideoQualityOption.FHD,
    val jpegQuality: Int = 96,
    val nightBoostStrength: Float = 0.78f,
    val macroSharpness: Float = 0.72f,
    val showHistogram: Boolean = false,
    val showFocusPeaking: Boolean = true,
)

@Immutable
data class FocusIndicatorState(
    val normalizedX: Float,
    val normalizedY: Float,
    val isLocked: Boolean = false,
    val isFocused: Boolean = false,
    val token: Long = System.currentTimeMillis(),
)

@Immutable
data class CapturedMediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val dateAddedSec: Long,
    val sizeBytes: Long,
    val width: Int = 0,
    val height: Int = 0,
    val durationMs: Long = 0L,
)

@Immutable
data class MediaExifDetails(
    val resolution: String,
    val fileSize: String,
    val dateFormatted: String,
    val cameraModel: String,
    val iso: String,
    val shutterSpeed: String,
    val aperture: String,
    val focalLength: String,
    val fileName: String,
)

@Immutable
data class SensorLevelState(
    val rollDegrees: Float = 0f,
    val pitchDegrees: Float = 0f,
    val isLevel: Boolean = true,
)

@Immutable
data class CameraUiState(
    val mode: CameraMode = CameraMode.PHOTO,
    val isFrontCamera: Boolean = false,
    val flashSetting: FlashSetting = FlashSetting.OFF,
    val timerSetting: TimerSetting = TimerSetting.OFF,
    val colorTone: ColorToneFilter = ColorToneFilter.ORIGINAL,
    val zoomRatio: Float = 1f,
    val isTorchOn: Boolean = false,

    // Dual exposure & Pro controls
    val evIndex: Int = 0,
    val shadowTone: Float = 0f, // -1f..1f
    val whiteBalance: WhiteBalancePreset = WhiteBalancePreset.AUTO,
    val isManualFocus: Boolean = false,
    val manualFocusNormalized: Float = 0f, // 0f = infinity, 1f = closest macro
    val manualIso: Int? = null, // null = Auto
    val manualShutterNs: Long? = null, // null = Auto
    val selectedProParam: ProParameter = ProParameter.BRIGHTNESS,

    // Portrait mode controls
    val portraitApertureF: Float = 2.0f, // f/1.4 to f/5.6
    val portraitLighting: PortraitLighting = PortraitLighting.NATURAL,
    val portraitRetouch: PortraitRetouch = PortraitRetouch.SOFT,
    val portraitFocusX: Float = 0.5f,
    val portraitFocusY: Float = 0.42f,

    // Macro / Mikro mode controls
    val macroFocusDistanceNorm: Float = 0.85f, // Close macro focus
    val macroMagnify2x: Boolean = false,
    val macroTorchAuto: Boolean = false,
    val macroSharpnessBoost: Float = 0.7f,

    // Night Sight / Mode Malam controls
    val nightExposure: NightExposureOption = NightExposureOption.AUTO,
    val nightBoostStrength: Float = 0.75f,
    val lowLightDetected: Boolean = false,
    val avgLuma: Float = 0.5f,
    val nightStackStatusText: String = "",

    // Document / KTP Auto-Crop scanner controls
    val documentPreset: DocumentPreset = DocumentPreset.KTP,
    val documentEnhance: DocumentEnhanceMode = DocumentEnhanceMode.CLEAN,
    val documentAutoCropPending: Boolean = false,
    val documentCropMargin: Float = 0f, // -0.08f (tighter) .. +0.10f (wider)
    val documentAutoBoundsLabel: String = "",

    // Panorama session state
    val panoramaShotsCount: Int = 0,
    val isPanoramaActive: Boolean = false,
    val panoramaGuidanceProgress: Float = 0f,

    // Recording & Capture state
    val isCapturing: Boolean = false,
    val captureProgress: Float = 0f, // Used for Night Sight / Long exposure countdown
    val countdownSecondsLeft: Int = 0,
    val isRecordingVideo: Boolean = false,
    val isVideoPaused: Boolean = false,
    val videoDurationMs: Long = 0L,
    val shutterBlinkToken: Long = 0L,
    val screenFlashActive: Boolean = false,

    // Panels & overlays
    val showQuickSettings: Boolean = false,
    val showFullSettings: Boolean = false,
    val showDualExposure: Boolean = false,
    val showProDrawer: Boolean = false,
    val showFilterBar: Boolean = false,
    val showGallerySheet: Boolean = false,
    val selectedGalleryItem: CapturedMediaItem? = null,
    val focusIndicator: FocusIndicatorState? = null,
    val zoomHintVisible: Boolean = false,

    // Real hardware & sensors
    val capabilities: CameraCapabilities = CameraCapabilities(),
    val settings: CameraSettings = CameraSettings(),
    val levelState: SensorLevelState = SensorLevelState(),
    val lumaHistogram: List<Float> = emptyList(),
    val isStreaming: Boolean = false,
    val cameraError: String? = null,
    val statusToast: String? = null,
    val toastToken: Long = 0L,

    // MediaStore gallery
    val recentMedia: List<CapturedMediaItem> = emptyList(),
    val latestMediaUri: Uri? = null,
)
