package com.nova.player.engine

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.StateFlow

enum class ResizeMode(val label: String) {
    FIT("Fit"), CROP("Crop"), STRETCH("Stretch"), R16_9("16:9"), R4_3("4:3")
}

data class Track(val id: String, val label: String, val selected: Boolean)

data class Caps(
    val subtitleDelay: Boolean,
    val audioDelay: Boolean,
    val maxBoost: Int,
    val skipSilence: Boolean,
    val enhance: Boolean,
    val customSubtitlePosition: Boolean,
)

data class Enhance(
    val sharpen: Float = 0f,
    val clarity: Float = 0f,
    val hdrLook: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val brightness: Float = 0f,
    val upscale: Boolean = false,
) {
    val isIdentity: Boolean get() =
        sharpen == 0f && clarity == 0f && hdrLook == 0f && contrast == 1f && saturation == 1f &&
            brightness == 0f && !upscale
}

val EnhancePresets = listOf(
    "Off" to Enhance(),
    "Light" to Enhance(sharpen = 0.3f, contrast = 1.04f, saturation = 1.06f),
    "Vivid" to Enhance(sharpen = 0.55f, clarity = 0.45f, contrast = 1.16f, saturation = 1.35f, brightness = 0.02f),
    "Cinema" to Enhance(sharpen = 0.3f, clarity = 0.2f, contrast = 1.12f, saturation = 0.95f, brightness = -0.02f),
    "Sharp" to Enhance(sharpen = 1.2f, contrast = 1.08f, saturation = 1.08f),
    "Auto HDR-look" to Enhance(sharpen = 0.4f, clarity = 0.5f, hdrLook = 0.9f, contrast = 1.12f, saturation = 1.24f),
    "Upscale" to Enhance(sharpen = 0.75f, clarity = 0.35f, upscale = true),
)

data class SubCue(val text: CharSequence? = null, val bitmap: Bitmap? = null, val topOfScreen: Boolean = false)

interface EqController {
    val bands: List<Int>
    val minDb: Float
    val maxDb: Float
    val presets: List<String>
    var enabled: Boolean
    fun levels(): List<Float>
    fun setLevel(band: Int, db: Float)
    fun usePreset(index: Int)
}

data class EngineError(val message: String, val recoverableByOtherEngine: Boolean)

data class EngineState(
    val playing: Boolean = false,
    val buffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val speed: Float = 1f,
    val audio: List<Track> = emptyList(),
    val subs: List<Track> = emptyList(),
    val ended: Boolean = false,
    val error: EngineError? = null,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
)

interface PlayerEngine {
    val name: String
    val caps: Caps
    val state: StateFlow<EngineState>
    val eq: EqController?
    val cues: StateFlow<List<SubCue>>

    fun load(uri: android.net.Uri, startMs: Long, speed: Float)
    fun play()
    fun pause()
    fun seekTo(ms: Long, exact: Boolean = false)
    fun setSpeed(speed: Float)
    fun selectAudio(id: String)
    fun selectSubtitle(id: String?)
    fun addSubtitle(uri: android.net.Uri)
    fun setSubtitleDelay(ms: Long)
    fun setAudioDelay(ms: Long)
    fun setSubtitleScale(scale: Float)
    fun setResize(mode: ResizeMode)
    fun setSkipSilence(on: Boolean)
    fun setVolumeBoost(percent: Int)
    fun setEnhance(e: Enhance, animate: Boolean = false)
    fun stepFrame(forward: Boolean)
    fun release()

    @Composable
    fun Surface(modifier: Modifier)
}

fun fmtTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}
