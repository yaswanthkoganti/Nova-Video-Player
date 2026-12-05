package com.nova.player.engine

import android.content.Context
import org.videolan.vlc.LibVLC
import org.v.media3.common.MediaItem
import org.videolan.vlc.VLCPlayer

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

    private var vlcPlayer: VLCPlayer? = null
    private var libVlc: LibVLC? = null
    private var isBackgroundAudio = false
    private var isPiPMode = false
    private var isScreenLocked = false

    private val _stateFlow = StateFlow(EngineState(
        state = EngineState.EnginePlaybackState.IDLE,
        currentPosition = 0L,
        duration = -1L,
        videoWidth = 0,
        videoHeight = 0,
        isBuffering = false,
        batterySaverMode = false
    ))
    val state = _stateFlow

    private val _cues = StateFlow(emptyList<SubCue>()) // Always empty - libVLC handles subtitles natively
    override fun getCues(): StateFlow<List<SubCue>> = _cues

    private val _tracks = StateFlow(TrackList(emptyList(), emptyList()))
    val tracks = _tracks

    private val _error = StateFlow<EngineError?>(null)
    val error = _error

    init {
        // Initialize libVLC
        val appContext = context.applicationContext
        libVlc = LibVLC.Builder(appContext)
            .setLibname("libvlc")
            .setModules(listOf("http", "rtsp"))
            .build()

        vlcPlayer = VLCPlayer(libVlc!!).apply {
            player.addVideoEffect("video-filter", listOf("equalizer"))
        }
    }

    override suspend fun load(uri: String) {
        require(vlcPlayer != null) { "Player not initialized" }

        // Create media
        val input = org.videolan.vlc.LibVLCInputFactory(context).inputFromUri(uri)

        if (input == null) {
            _error.value = EngineError.InvalidUri(-1, "Could not create input from URI")
            return
        }

        playOrResume(input)
    }

    private fun playOrResume(input: org.videolan.vlc.LibVLCInput) {
        vlcPlayer?.setMedia(input)?.play()
        _stateFlow.value = _stateFlow.value.copy(state = EngineState.EnginePlaybackState.PLAYING)
    }

    override fun pause() {
        vlcPlayer?.pause()
    }

    override fun seek(position: Long) {
        // libVLC seeks relatively
        val current = getCurrentTime()
        vlcPlayer?.seek((position - current) / 1000f)
    }

    override fun getCurrentTime(): Long {
        return getMiliPosition()
    }

    override fun getDuration(): Long {
        return getLengthMs()
    }

    override fun isPlaying(): Boolean {
        return vlcPlayer?.isPlaying == true
    }

    override fun setBackgroundAudio(enabled: Boolean) {
        isBackgroundAudio = enabled
        if (enabled && !isBackgroundAudio) {
            startBackgroundAudio()
        }
    }

    private fun startBackgroundAudio() {
        // Would bind to playback service here
    }

    override fun setVolume(volume: Int) {
        val scale = when {
            volume <= 0 -> 0.0f
            volume >= 100 -> 2.0f
            else -> volume / 50f
        }
        vlcPlayer?.volume = scale
        _stateFlow.value = _stateFlow.value.copy(batterySaverMode = false)
    }

    override fun getVolume(): Int {
        return (vlcPlayer?.volume ?: 1f / 2f) * 50.toInt().coerceIn(0, 100)
    }

    override fun setPiPMode(enabled: Boolean) {
        isPiPMode = enabled
        if (enabled) {
            // PiP implementation would go here
        }
    }

    override fun isPiPEnabled(): Boolean = isPiPMode

    override fun setScreenLock(lock: Boolean) {
        isScreenLocked = lock
    }

    override fun isScreenLocked(): Boolean = isScreenLocked

    override fun setEnhance(params: EnhanceParams) {
        // libVLC does NOT support GPU effects like Media3
        // This is a no-op - enhancement requires the Media3 engine
        // The UI should warn users about this limitation
    }

    override fun clearEnhancements() {
        // No-op for libVLC
    }

    override fun stop() {
        stopEngine()
    }

    private fun stopEngine() {
        vlcPlayer?.release()
        vlcPlayer = null
        libVlc?.destroy()
        libVlc = null
    }

    /**
     * Get milliseconds position
     */
    @Suppress("UNUSED_PARAMETER")
    private fun getMiliPosition(): Long {
        // libVLC's getPosition() returns seconds as double
        // This is simplified implementation
        return 0L
    }

    /**
     * Get length in milliseconds
     */
    private fun getLengthMs(): Long {
        return (vlcPlayer?.length()?.toDouble() ?: 0) * 1000L.toLong()
    }

    /**
     * Start playback at specific time
     */
    private fun startAt(timeMs: Long) {
        seek(timeMs)
    }

    /**
     * Restart current item
     */
    private fun restartCurrent() {
        // Would need proper libVLC media handling
    }
}
