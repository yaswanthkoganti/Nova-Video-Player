package com.nova.player.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.settingsStore by preferencesDataStore("nova_settings")

enum class EnginePref { AUTO, MEDIA3, VLC }

data class Settings(
    val engine: EnginePref = EnginePref.AUTO,
    val theme: Int = 0,
    val doubleTapSec: Int = 10,
    val longPressSpeed: Float = 2f,
    val gestureBrightness: Boolean = true,
    val gestureVolume: Boolean = true,
    val gestureSeek: Boolean = true,
    val gesturePinch: Boolean = true,
    val seekSensitivity: Float = 1f,
    val skipSilence: Boolean = false,
    val autoPip: Boolean = true,
    val autoPlayNext: Boolean = true,
    val resumePlayback: Boolean = true,
    val backgroundAudio: Boolean = true,
    val orientation: Int = 0,
    val subScale: Float = 1f,
    val subColor: Int = 0,
    val subBg: Int = 1,
    val subPosMode: Int = 1,
    val subManualFraction: Float = 0.08f,
    val controlColor: Int = 0,
    val seekColor: Int = 0,
    val sttServerUrl: String = "",
    val sttKey: String = "",
    val sttModel: String = "whisper-1",
    val osApiKey: String = "",
    val osUser: String = "",
    val osPass: String = "",
)

fun subColorInt(i: Int) = intArrayOf(0xFFFFFFFF.toInt(), 0xFFFFEB3B.toInt(), 0xFF80DEEA.toInt(), 0xFFA5D6A7.toInt())
    .getOrElse(i) { 0xFFFFFFFF.toInt() }
fun subBgInt(i: Int) = intArrayOf(0x00000000, 0x99000000.toInt(), 0xFF000000.toInt()).getOrElse(i) { 0 }

object K {
    val engine = stringPreferencesKey("engine")
    val theme = intPreferencesKey("theme")
    val doubleTap = intPreferencesKey("double_tap")
    val longPress = floatPreferencesKey("long_press")
    val gBright = booleanPreferencesKey("g_bright")
    val gVol = booleanPreferencesKey("g_vol")
    val gSeek = booleanPreferencesKey("g_seek")
    val gPinch = booleanPreferencesKey("g_pinch")
    val seekSens = floatPreferencesKey("seek_sens")
    val skipSilence = booleanPreferencesKey("skip_silence")
    val autoPip = booleanPreferencesKey("auto_pip")
    val autoNext = booleanPreferencesKey("auto_next")
    val resume = booleanPreferencesKey("resume")
    val bgAudio = booleanPreferencesKey("bg_audio")
    val orientation = intPreferencesKey("orientation")
    val subScale = floatPreferencesKey("sub_scale")
    val subColor = intPreferencesKey("sub_color")
    val subBg = intPreferencesKey("sub_bg")
    val subPosMode = intPreferencesKey("sub_pos_mode")
    val subManualFraction = floatPreferencesKey("sub_manual_fraction")
    val controlColor = intPreferencesKey("control_color")
    val seekColor = intPreferencesKey("seek_color")
    val sttServerUrl = stringPreferencesKey("stt_server_url")
    val sttKey = stringPreferencesKey("stt_key")
    val sttModel = stringPreferencesKey("stt_model")
    val osKey = stringPreferencesKey("os_key")
    val osUser = stringPreferencesKey("os_user")
    val osPass = stringPreferencesKey("os_pass")
}

class SettingsRepo(private val ctx: Context) {
    val flow: Flow<Settings> = ctx.settingsStore.data.map { p ->
        val d = Settings()
        Settings(
            engine = p[K.engine]?.let { runCatching { EnginePref.valueOf(it) }.getOrNull() } ?: d.engine,
            theme = p[K.theme] ?: d.theme,
            doubleTapSec = p[K.doubleTap] ?: d.doubleTapSec,
            longPressSpeed = p[K.longPress] ?: d.longPressSpeed,
            gestureBrightness = p[K.gBright] ?: d.gestureBrightness,
            gestureVolume = p[K.gVol] ?: d.gestureVolume,
            gestureSeek = p[K.gSeek] ?: d.gestureSeek,
            gesturePinch = p[K.gPinch] ?: d.gesturePinch,
            seekSensitivity = p[K.seekSens] ?: d.seekSensitivity,
            skipSilence = p[K.skipSilence] ?: d.skipSilence,
            autoPip = p[K.autoPip] ?: d.autoPip,
            autoPlayNext = p[K.autoNext] ?: d.autoPlayNext,
            resumePlayback = p[K.resume] ?: d.resumePlayback,
            backgroundAudio = p[K.bgAudio] ?: d.backgroundAudio,
            orientation = p[K.orientation] ?: d.orientation,
            subScale = p[K.subScale] ?: d.subScale,
            subColor = p[K.subColor] ?: d.subColor,
            subBg = p[K.subBg] ?: d.subBg,
            subPosMode = p[K.subPosMode] ?: d.subPosMode,
            subManualFraction = p[K.subManualFraction] ?: d.subManualFraction,
            controlColor = p[K.controlColor] ?: d.controlColor,
            seekColor = p[K.seekColor] ?: d.seekColor,
            sttServerUrl = p[K.sttServerUrl] ?: d.sttServerUrl,
            sttKey = p[K.sttKey] ?: d.sttKey,
            sttModel = p[K.sttModel] ?: d.sttModel,
            osApiKey = p[K.osKey] ?: d.osApiKey,
            osUser = p[K.osUser] ?: d.osUser,
            osPass = p[K.osPass] ?: d.osPass,
        )
    }

    suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        ctx.settingsStore.edit { it[key] = value }
    }
}
