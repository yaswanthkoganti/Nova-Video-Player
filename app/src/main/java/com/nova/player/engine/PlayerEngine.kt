package com.nova.player.engine

/**
 * Core player engine contract
 * Defines the interface for both Media3 and libVLC playback engines
 */

interface PlayerEngine {
    val id: String
    val name: String

    /**
     * Check if this engine can play a media item
     */
    fun canPlay(uri: String): Boolean

    /**
     * Load and start playing a media item
     */
    fun load(uri: String)

    /**
     * Start playing from current position or resume
     */
    fun play()

    /**
     * Pause playback
     */
    fun pause()

    /**
     * Stop playback and reset state
     */
    fun stop()

    /**
     * Seek to position (milliseconds)
     */
    fun seek(position: Long)

    /**
     * Get current playback time
     */
    fun getCurrentTime(): Long

    /**
     * Get total duration in milliseconds (-1 if unknown)
     */
    fun getDuration(): Long

    /**
     * Check if playback is currently active
     */
    fun isPlaying(): Boolean

    /**
     * Enable/disable background audio playback
     */
    fun setBackgroundAudio(enabled: Boolean)

    /**
     * Set volume (0-100)
     */
    fun setVolume(volume: Int)

    /**
     * Get current volume
     */
    fun getVolume(): Int

    /**
     * Set picture-in-picture mode
     */
    fun setPiPMode(enabled: Boolean)

    /**
     * Check if PiP is enabled
     */
    fun isPiPEnabled(): Boolean

    /**
     * Enable/disable screen lock while playing
     */
    fun setScreenLock(lock: Boolean)

    /**
     * Is screen locked?
     */
    fun isScreenLocked(): Boolean

    /**
     * Apply enhancement filters
     */
    fun setEnhance(params: EnhanceParams)

    /**
     * Clear all enhancements
     */
    fun clearEnhancements()

    /**
     * Get current subtitle cues flow
     */
    fun getCues(): StateFlow<List<SubCue>>

    /**
     * Set subtitle scale (only for Media3 engine)
     */
    fun setSubtitleScale(scale: Float)

    /**
     * Subscribe to player state changes
     */
    fun subscribe(stateObserver: PlayerEngineObserver)

    interface PlayerEngineObserver {
        fun onStateChanged(state: EngineState)
        fun onVideoSizeChanged(width: Int, height: Int)
        fun onTrackChange(tracks: TrackList)
        fun onError(error: EngineError)
    }
}

/**
 * Enhancement parameters for video effects
 */
data class EnhanceParams(
    val sharpen: Float = 0f,
    val clarity: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val brightness: Float = 0f,
    val hdrIntensity: Float = 0f,
    val upscale: Boolean = false,
    val splitLeft: Boolean = false
) {
    companion object {
        // Identity transform - no enhancement
        val IDENTITY = EnhanceParams(0f, 0f, 0f, 0f, 0f, 0f, false, false)
    }

    fun isIdentity(): Boolean = this == IDENTITY
}

/**
 * Pre-built enhancement presets
 */
enum class EnhancePreset {
    OFF,         // No enhancement
    SHARPEN,     // Edge sharpening only
    CLARITY,     // Local contrast enhancement
    CONTRAST,    // Contrast boost
    SATURATION,  // Color saturation
    BRIGHTNESS,  // Brightness boost
    HDR,         // Pseudo-HDR tone mapping
    UPSCALE,     // Bicubic upscaling
    AUTO_HDR,    // Automatic HDR-like adjustment
    SPLIT,       // Split screen comparison (left orig, right enhanced)
    CUSTOM       // User-defined via sliders
}

/**
 * Resize modes for video display
 */
enum class ResizeMode(val value: String) {
    FIT("fit"),          // Letterbox to maintain aspect ratio
    CROP("crop"),        // Fill screen, crop edges
    STRETCH("stretch"),  // Fill screen, distort aspect ratio
    FILL_16_9("fill_16:9"), // Force 16:9 fill
    FILL_4_3("fill_4:3")   // Force 4:3 fill
}

/**
 * Subtitle cue data
 */
data class SubCue(
    val startTime: Long,      // Milliseconds
    val endTime: Long,        // Milliseconds
    val text: String,         // Plain text subtitles
    val bitmap: ByteArray?,   // PNG encoded bitmaps for image subs (PGS/VobSub)
    val top: Boolean = false  // Display at top of screen
)

/**
 * Audio track info
 */
data class AudioTrack(
    val index: Int,
    val languageCode: String,
    val languageName: String,
    val isDefault: Boolean,
    val bitrate: Int
)

/**
 * Video track info
 */
data class VideoTrack(
    val index: Int,
    val codec: String,
    val width: Int,
    val height: Int,
    val frameRate: Double,
    val colorSpace: String,
    val bitrate: Int
)

/**
 * Complete list of available tracks
 */
data class TrackList(
    val audioTracks: List<AudioTrack>,
    val videoTracks: List<VideoTrack>
)

/**
 * Current track selection
 */
data class Track(
    val audioIndex: Int,
    val videoIndex: Int
)

/**
 * Engine error types
 */
sealed class EngineError : Exception() {
    abstract val code: Int
    abstract val message: String

    data class DecodeFailure(override val code: Int, override val message: String) : EngineError()
    data class NetworkError(override val code: Int, override val message: String) : EngineError()
    data class InvalidUri(override val code: Int, override val message: String) : EngineError()
    data class UnsupportedFormat(override val code: Int, override val message: String) : EngineError()
    data class PlaybackInterrupted(override val code: Int, override val message: String) : EngineError()
}

/**
 * Engine state information
 */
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
        IDLE,
        PLAYING,
        PAUSED,
        BUFFERING,
        ERROR,
        ENDED,
        LIVE,
        PI
    }
}

/**
 * Caps - what features are supported
 */
data class Caps(
    val enhance: Boolean = true,
    val pip: Boolean = true,
    val backgroundAudio: Boolean = true,
    val subtitles: Boolean = true,
    val equalizer: Boolean = true,
    val hardwareTitleDisplay: Boolean = true,
    val sleepTimer: Boolean = true
) {
    fun hasFeature(feature: Feature): Boolean = when (feature) {
        Feature.ENHANCE -> enhance
        Feature.PIP -> pip
        Feature.BACKGROUND_AUDIO -> backgroundAudio
        Feature.SUBTITLES -> subtitles
        Feature.EQUALIZER -> equalizer
        Feature.HARDWARE_TITLE_DISPLAY -> hardwareTitleDisplay
        Feature.SLEEP_TIMER -> sleepTimer
    }

    enum class Feature {
        ENHANCE,
        PIP,
        BACKGROUND_AUDIO,
        SUBTITLES,
        EQUALIZER,
        HARDWARE_TITLE_DISPLAY,
        SLEEP_TIMER
    }
}

/**
 * Format time helper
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
 * Natural string sort for filenames like "Ep 2" < "Ep 10"
 */
fun naturalSort(a: String, b: String): Int {
    val partsA = a.split("\\D+".toRegex())
    val partsB = b.split("\\D+".toRegex())

    return when {
        partsA.size != partsB.size -> partsA.size.compareTo(partsB.size)
        else -> partsA.zip(partsB).mapIndexed { index, pair ->
            if (!pair.first.isDigit() && !pair.second.isDigit()) {
                pair.first.compare(pair.second)
            } else {
                pair.first.toIntOrNull()?.compareTo(pair.second.toIntOrNull()) ?: 0
            }
        }.fold(0) { acc, diff -> if (diff != 0) diff else acc }
    }
}
