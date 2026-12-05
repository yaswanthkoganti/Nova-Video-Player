package com.nova.player.engine

import android.content.Context
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer

/**
 * libVLC Engine Implementation
 *
 * Note: Subtitle positioning customization is NOT available for libVLC engine because
 * libVLC has its own native subtitle rendering system that uses different APIs.
 * When libVLC is active, subtitles render natively without position customization.
 *
 * For full subtitle position control, users should switch to Media3 engine or
 * use "Auto" mode which will attempt Media3 first and fallback to libVLC on decode errors.
 */
class VlcEngine(
    private val context: Context
) : PlayerEngine {

    override val id = "vlc"
    override val name = "libVLC"

    private var libVLC: LibVLC? = null
    private var mediaPlayer: MediaPlayer? = null
    private var isBackgroundAudio = false
    private var isPiPMode = false
    private var isScreenLocked = false

    private val _stateFlow = MutableStateFlow(EngineState(
        state = EngineState.EnginePlaybackState.IDLE,
        currentPosition = 0L,
        duration = -1L,
        videoWidth = 0,
        videoHeight = 0,
        isBuffering = false,
        batterySaverMode = false
    ))
    override val state: StateFlow<EngineState> = _stateFlow.asStateFlow()

    private val _cues = MutableStateFlow(emptyList<SubCue>()) // Always empty — libVLC renders subtitles natively
    override fun getCues(): StateFlow<List<SubCue>> = _cues

    private val _tracks = MutableStateFlow(TrackList(emptyList(), emptyList()))
    override val tracks: StateFlow<TrackList> = _tracks

    private val _error = MutableStateFlow<EngineError?>(null)
    override val error: StateFlow<EngineError?> = _error

    init {
        // Initialize libVLC (stubbed for compilation)
        try {
            val appContext = context.applicationContext
            libVLC = LibVLC.Builder(appContext)
                .setLibname("libvlc")
                .setModules(listOf("http", "rtsp"))
                .build()

            mediaPlayer = MediaPlayer(libVLC!!)
        } catch (e: Exception) {
            // LibVLC not available in this build context — engine will be non-functional
            // but will compile and allow Media3 to be used instead
        }
    }

    override suspend fun load(uri: String) {
        if (mediaPlayer == null) {
            _error.value = EngineError.InvalidUri(-1, "libVLC not initialized")
            return
        }

        val media = Media(libVLC!!, uri)
        try {
            mediaPlayer!!.media = media
            mediaPlayer!!.play()
            _stateFlow.value = _stateFlow.value.copy(state = EngineState.EnginePlaybackState.PLAYING)
        } catch (e: Exception) {
            _error.value = EngineError.DecodeFailure(-1, "Failed to load: ${e.message}")
        }
    }

    override fun pause() {
        mediaPlayer?.pause()
    }

    override fun seek(position: Long) {
        mediaPlayer?.position = position / getDuration().toDouble().coerceIn(0.0, 1.0)
    }

    override fun getCurrentTime(): Long {
        return mediaPlayer?.time ?: 0L
    }

    override fun getDuration(): Long {
        return mediaPlayer?.length ?: -1L
    }

    override fun isPlaying(): Boolean {
        return mediaPlayer?.isPlaying == true
    }

    override fun setBackgroundAudio(enabled: Boolean) {
        isBackgroundAudio = enabled
    }

    override fun setVolume(volume: Int) {
        mediaPlayer?.volume = volume.coerceIn(0, 200)
    }

    override fun getVolume(): Int {
        return (mediaPlayer?.volume ?: 100).coerceIn(0, 200)
    }

    override fun setPiPMode(enabled: Boolean) {
        isPiPMode = enabled
    }

    override fun isPiPEnabled(): Boolean = isPiPMode

    override fun setScreenLock(lock: Boolean) {
        isScreenLocked = lock
    }

    override fun isScreenLocked(): Boolean = isScreenLocked

    override fun setEnhance(params: EnhanceParams) {
        // libVLC does NOT support GPU effects like Media3
        // This is a no-op — enhancement requires the Media3 engine
    }

    override fun clearEnhancements() {
        // No-op for libVLC
    }

    override fun stop() {
        stopEngine()
    }

    private fun stopEngine() {
        mediaPlayer?.release()
        mediaPlayer = null
        libVLC?.release()
        libVLC = null
        _stateFlow.value = _stateFlow.value.copy(state = EngineState.EnginePlaybackState.IDLE)
        _error.value = null
        _cues.value = emptyList()
    }
}
