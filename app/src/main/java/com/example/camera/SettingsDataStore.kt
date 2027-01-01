package com.example.camera

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.pixelCamDataStore: DataStore<Preferences> by preferencesDataStore(name = "pixelcam_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val ACTIVE_PROFILE = stringPreferencesKey("active_profile")
        val GRID_MODE = stringPreferencesKey("grid_mode")
        val SHOW_LEVELER = booleanPreferencesKey("show_leveler")
        val SHUTTER_SOUND = booleanPreferencesKey("shutter_sound")
        val MIRROR_SELFIE = booleanPreferencesKey("mirror_selfie")
        val HDR_MODE = stringPreferencesKey("hdr_mode")
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val VIDEO_QUALITY = stringPreferencesKey("video_quality")
        val JPEG_QUALITY = intPreferencesKey("jpeg_quality")
        val NIGHT_BOOST = floatPreferencesKey("night_boost")
        val MACRO_SHARPNESS = floatPreferencesKey("macro_sharpness")
        val SHOW_HISTOGRAM = booleanPreferencesKey("show_histogram")
        val SHOW_FOCUS_PEAKING = booleanPreferencesKey("show_focus_peaking")
    }

    val settingsFlow: Flow<CameraSettings> = context.pixelCamDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { prefs ->
            CameraSettings(
                activeProfile = prefs[Keys.ACTIVE_PROFILE]?.let { runCatching { ConfigProfile.valueOf(it) }.getOrNull() }
                    ?: ConfigProfile.AUTO_BEST,
                gridMode = prefs[Keys.GRID_MODE]?.let { runCatching { GridMode.valueOf(it) }.getOrNull() }
                    ?: GridMode.RULE_OF_THIRDS,
                showLeveler = prefs[Keys.SHOW_LEVELER] ?: true,
                shutterSound = prefs[Keys.SHUTTER_SOUND] ?: true,
                mirrorSelfie = prefs[Keys.MIRROR_SELFIE] ?: true,
                hdrMode = prefs[Keys.HDR_MODE]?.let { runCatching { HdrMode.valueOf(it) }.getOrNull() }
                    ?: HdrMode.ENHANCED,
                aspectRatio = prefs[Keys.ASPECT_RATIO]?.let { runCatching { AspectRatioOption.valueOf(it) }.getOrNull() }
                    ?: AspectRatioOption.FOUR_THREE,
                videoQuality = prefs[Keys.VIDEO_QUALITY]?.let { runCatching { VideoQualityOption.valueOf(it) }.getOrNull() }
                    ?: VideoQualityOption.FHD,
                jpegQuality = prefs[Keys.JPEG_QUALITY] ?: 96,
                nightBoostStrength = prefs[Keys.NIGHT_BOOST] ?: 0.78f,
                macroSharpness = prefs[Keys.MACRO_SHARPNESS] ?: 0.72f,
                showHistogram = prefs[Keys.SHOW_HISTOGRAM] ?: false,
                showFocusPeaking = prefs[Keys.SHOW_FOCUS_PEAKING] ?: true,
            )
        }

    suspend fun save(settings: CameraSettings) {
        context.pixelCamDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PROFILE] = settings.activeProfile.name
            prefs[Keys.GRID_MODE] = settings.gridMode.name
            prefs[Keys.SHOW_LEVELER] = settings.showLeveler
            prefs[Keys.SHUTTER_SOUND] = settings.shutterSound
            prefs[Keys.MIRROR_SELFIE] = settings.mirrorSelfie
            prefs[Keys.HDR_MODE] = settings.hdrMode.name
            prefs[Keys.ASPECT_RATIO] = settings.aspectRatio.name
            prefs[Keys.VIDEO_QUALITY] = settings.videoQuality.name
            prefs[Keys.JPEG_QUALITY] = settings.jpegQuality.coerceIn(70, 100)
            prefs[Keys.NIGHT_BOOST] = settings.nightBoostStrength.coerceIn(0.2f, 1.0f)
            prefs[Keys.MACRO_SHARPNESS] = settings.macroSharpness.coerceIn(0.1f, 1.0f)
            prefs[Keys.SHOW_HISTOGRAM] = settings.showHistogram
            prefs[Keys.SHOW_FOCUS_PEAKING] = settings.showFocusPeaking
        }
    }

    suspend fun reset() {
        context.pixelCamDataStore.edit { it.clear() }
    }
}
