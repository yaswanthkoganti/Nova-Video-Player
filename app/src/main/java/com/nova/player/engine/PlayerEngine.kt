package com.nova.player.engine

import kotlinx.coroutines.flow.StateFlow

/**
 * Core player engine contract.
 * Implemented by Media3Engine and VlcEngine.
 */
interface PlayerEngine {
    val id: String
    val name: String

    /** Live playback state (position, duration, video size, buffering). */
    val state: StateFlow<EngineState>

    /** Available audio/video tracks. */
    val tracks: StateFlow<TrackList>

    /** Last error, or null. */
    val error: StateFlow<EngineError?>

    /** Current subtitle cues (Media3 only; libVLC renders natively and returns empty). */
    fun getCues(): StateFlow<List<SubCue>>

    /** Load and start playing a media item. */
    suspend fun load(uri: String)

    /** Resume playback. */
    fun play()

    /** Pause playback. */
    fun pause()

    /** Stop playback and release resources. */
    fun stop()

    /** Seek to position (milliseconds). */
    fun seek(position: Long)

    /** Current playback time (ms). */
    fun getCurrentTime(): Long

    /** Total duration (ms), or -1 if unknown. */
    fun getDuration(): Long

    /** Whether playback is currently active. */
    fun isPlaying(): Boolean

    /** Enable/disable background audio playback. */
    fun setBackgroundAudio(enabled: Boolean)

    /** Set volume (0-100). */
    fun setVolume(volume: Int)

    /** Get current volume (0-100). */
    fun getVolume(): Int

    /** Enter/exit picture-in-picture. */
    fun setPiPMode(enabled: Boolean)
    fun isPiPEnabled(): Boolean

    /** Screen lock while playing. */
    fun setScreenLock(lock: Boolean)
    fun isScreenLocked(): Boolean

    /** Apply enhancement filters (Media3 only; no-op on libVLC). */
    fun setEnhance(params: EnhanceParams)

    /** Clear all enhancements. */
    fun clearEnhancements()

    /** Set subtitle scale (Media3 only). */
    fun setSubtitleScale(scale: Float)

    /** Subscribe to engine events. */
    fun subscribe(observer: PlayerEngineObserver)

    interface PlayerEngineObserver {
        fun onStateChanged(state: EngineState)
        fun onVideoSizeChanged(width: Int, height: Int)
        fun onTrackChange(tracks: TrackList)
        fun onError(error: EngineError)
        fun onCues(cues: List<SubCue>)
    }
}

/**
 * Enhancement parameters for video effects.
 */
data class EnhanceParams(
    val sharpen: Float = 0f,
    val clarity: Float = 0f,
    val hdr: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val brightness: Float = 0f,
    val upscale: Boolean = false,
    val split: Boolean = false
) {
    companion object {
        val IDENTITY = EnhanceParams()
    }

    fun isIdentity(): Boolean = this == IDENTITY
}

/**
 * Resize modes for video display.
 */
enum class ResizeMode(val value: String) {
    FIT("fit"),
    CROP("crop"),
    STRETCH("stretch"),
    FILL_16_9("16:9"),
    FILL_4_3("4:3")
}

/**
 * Subtitle cue data.
 */
data class SubCue(
    val startTime: Long,
    val endTime: Long,
    val text: String,
    val bitmap: ByteArray? = null,
    val top: Boolean = false
)

data class AudioTrack(
    val index: Int,
    val languageCode: String,
    val languageName: String,
    val isDefault: Boolean,
    val bitrate: Int
)

data class VideoTrack(
    val index: Int,
    val codec: String,
    val width: Int,
    val height: Int,
    val frameRate: Double,
    val colorSpace: String,
    val bitrate: Int
)

data class TrackList(
    val audioTracks: List<AudioTrack>,
    val videoTracks: List<VideoTrack>
)

data class Track(
    val audioIndex: Int,
    val videoIndex: Int
)

sealed class EngineError : Exception() {
    abstract val code: Int
    abstract val message: String

    data class DecodeFailure(override val code: Int, override val message: String) : EngineError()
    data class NetworkError(override val code: Int, override val message: String) : EngineError()
    data class InvalidUri(override val code: Int, override val message: String) : EngineError()
    data class UnsupportedFormat(override val code: Int, override val message: String) : EngineError()
    data class PlaybackInterrupted(override val code: Int, override val message: String) : EngineError()
}

data class EngineState(
    val state: EnginePlaybackState,
    val currentPosition: Long,
    val duration: Long,
    val videoWidth: Int,
    val videoHeight: Int,
    val isBuffering: Boolean,
    val batterySaverMode: Boolean
) {
    enum class EnginePlaybackState {
        IDLE, PLAYING, PAUSED, BUFFERING, ERROR, ENDED, LIVE, PI
    }
}

data class Caps(
    val enhance: Boolean = true,
    val pip: Boolean = true,
    val backgroundAudio: Boolean = true,
    val subtitles: Boolean = true,
    val equalizer: Boolean = true,
    val hardwareTitleDisplay: Boolean = true,
    val sleepTimer: Boolean = true
)

/**
 * Format milliseconds as HH:MM:SS.mmm or MM:SS.mmm.
 */
fun fmtTime(ms: Long): String {
    val hours = ms / 3600000
    val minutes = (ms % 3600000) / 60000
    val seconds = (ms % 60000) / 1000
    val millis = ms % 1000
    return when {
        hours > 0 -> String.format("%02d:%02d:%02d.%03d", hours, minutes, seconds, millis)
        else -> String.format("%02d:%02d.%03d", minutes, seconds, millis)
    }
}

/**
 * Natural (numeric-aware) string comparison: "Ep 2" < "Ep 10".
 */
fun naturalSort(a: String, b: String): Int {
    val partsA = a.split(Regex("\\D+"))
    val partsB = b.split(Regex("\\D+"))

    for (i in 0 until minOf(partsA.size, partsB.size)) {
        val pa = partsA[i]
        val pb = partsB[i]
        val na = pa.toIntOrNull()
        val nb = pb.toIntOrNull()
        val cmp = when {
            na != null && nb != null -> na.compareTo(nb)
            else -> pa.compareTo(pb)
        }
        if (cmp != 0) return cmp
    }
    return partsA.size.compareTo(partsB.size)
}