package com.nova.player.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nova_settings")

class SettingsRepo(private val context: Context) {
    companion object {
        private const val PREFS_NAME = "nova_settings"
        val INSTANCE: DataStore<Preferences> =
            context.dataStore

        // Engine settings
        val ENGINE_KEY = stringPreferencesKey("engine")
        val THEME_KEY = stringPreferencesKey("theme")

        // Gesture controls
        val GESTURE_BRIGHTNESS_KEY = stringPreferencesKey("gesture_brightness")
        val GESTURE_VOLUME_KEY = stringPreferencesKey("gesture_volume")
        val GESTURE_SEEK_KEY = stringPreferencesKey("gesture_seek")

        // Playback features
        val RESUME_PLAYBACK_KEY = stringPreferencesKey("resume_playback")
        val AUTO_NEXT_KEY = stringPreferencesKey("auto_next")
        val SKIP_SILENCE_KEY = stringPreferencesKey("skip_silence")
        val AUTO_PIP_KEY = stringPreferencesKey("auto_pip")
        val BACKGROUND_AUDIO_KEY = stringPreferencesKey("background_audio")

        // Subtitle settings
        val SUB_SCALE_KEY = stringPreferencesKey("sub_scale")
        val SUB_COLOR_KEY = stringPreferencesKey("sub_color")
        val SUB_BG_COLOR_KEY = stringPreferencesKey("sub_bg_color")
        val SUB_POS_MODE_KEY = stringPreferencesKey("sub_pos_mode") // 0=fixed, 1=auto, 2=on picture
        val SUB_BOTTOM_KEY = stringPreferencesKey("sub_bottom_manual")
        val ORIENTATION_KEY = stringPreferencesKey("orientation") // 0=auto, 1=landscape, 2=match_video

        // Accent colors
        val CONTROL_COLOR_KEY = stringPreferencesKey("control_color")
        val SEEK_COLOR_KEY = stringPreferencesKey("seek_color")

        // AI Subtitle generation
        val WHISPER_URL_KEY = stringPreferencesKey("whisper_url")
        val WHISPER_KEY_KEY = stringPreferencesKey("whisper_key")
        val WHISPER_MODEL_KEY = stringPreferencesKey("whisper_model")
        val MLKIT_LANGUAGE_KEY = stringPreferencesKey("mlkit_language")
        val CLOUD_SUBTITLE_METHOD_KEY = stringPreferencesKey("cloud_subtitle_method") // 0=vosk, 1=whisper_server, 2=mlkit
    }

    suspend fun initialize() {}

    fun getEngine(): Flow<String> = INSTANCE.map { prefs ->
        prefs[ENGINE_KEY] ?: "media3"
    }

    fun getTheme(): Flow<String> = INSTANCE.map { prefs ->
        prefs[THEME_KEY] ?: "system"
    }

    suspend fun setEngine(value: String) {
        INSTANCE.edit { preferences ->
            preferences[ENGINE_KEY] = value
        }
    }

    suspend fun setTheme(value: String) {
        INSTANCE.edit { preferences ->
            preferences[THEME_KEY] = value
        }
    }

    fun getSubtitlePositionMode(): Flow<Int> = INSTANCE.map { prefs ->
        prefs[SUB_POS_MODE_KEY]?: 0
    }

    fun getSubtitleBottom(): Flow<Float> = INSTANCE.map { prefs ->
        prefs[SUB_BOTTOM_KEY]?.toFloatOrNull()?: 0.85f
    }

    suspend fun setSubtitlePositionMode(mode: Int) {
        INSTANCE.edit { preferences ->
            preferences[SUB_POS_MODE_KEY] = mode
        }
    }

    suspend fun setSubtitleBottom(bottom: Float) {
        INSTANCE.edit { preferences ->
            preferences[SUB_BOTTOM_KEY] = bottom.toString()
        }
    }

    suspend fun setControlColor(color: String) {
        INSTANCE.edit { preferences ->
            preferences[CONTROL_COLOR_KEY] = color
        }
    }

    suspend fun setSeekColor(color: String) {
        INSTANCE.edit { preferences ->
            preferences[SEEK_COLOR_KEY] = color
        }
    }

    fun getWhisperUrl(): Flow<String> = INSTANCE.map { prefs ->
        prefs[WHISPER_URL_KEY] ?: "http://localhost:9000/v1" // Default to open-source whisper.cpp server
    }

    suspend fun setWhisperUrl(url: String) {
        INSTANCE.edit { preferences ->
            preferences[WHISPER_URL_KEY] = url
        }
    }

    suspend fun setWhisperKey(key: String) {
        INSTANCE.edit { preferences ->
            preferences[WHISPER_KEY_KEY] = key
        }
    }

    suspend fun setWhisperModel(model: String) {
        INSTANCE.edit { preferences ->
            preferences[WHISPER_MODEL_KEY] = model
        }
    }

    fun getCLOUDSubtitleMethod(): Flow<Int> = INSTANCE.map { prefs ->
        prefs[CLOUD_SUBTITLE_METHOD_KEY] ?: 1 // Default to whisper server (open source)
    }
}
