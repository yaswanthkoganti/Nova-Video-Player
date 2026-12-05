package com.nova.player.ui

import android.content.Context
import androidx.lifecycle.*
import androidx.media3.common.PlaybackException
import com.nova.player.data.*
import com.nova.player.engine.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Main player ViewModel
 *
 * Orchestrates playback, subtitle management, enhancements, and state persistence
 */
class PlayerViewModel(
    context: Context,
    private val mediaRepo: MediaRepo = MediaRepo()
) : ViewModel() {

    // Engine selection and subscription
    private val settingsRepo = SettingsRepo(context.applicationContext)
    private var media3Engine: Media3Engine? = null
    private var vlcEngine: VlcEngine? = null

    // Playback state
    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _volume = MutableStateFlow(80)
    val volume: StateFlow<Int> = _volume.asStateFlow()

    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    private val _duration = MutableStateFlow(-1L)
    val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _progressPercentage = MutableStateFlow(0f)
    val progressPercentage: StateFlow<Float> = _progressPercentage.asStateFlow()

    private val _engine = MutableStateFlow("media3")
    val engine: StateFlow<String> = _engine.asStateFlow()

    // Subtitle state
    private val _cues = MutableStateFlow(emptyList<SubCue>())
    val cues: StateFlow<List<SubCue>> = _cues.asStateFlow()

    private val _subtitleScale = MutableStateFlow(1.0f)
    val subtitleScale: StateFlow<Float> = _subtitleScale.asStateFlow()

    private val _activeMethod = MutableStateFlow(SubtitleMethod.OFFLINE_VOSK)
    val activeMethod: StateFlow<SubtitleMethod> = _activeMethod.asStateFlow()

    // Enhancement state
    private val _enhancementParams = MutableStateFlow(EnhanceParams.IDENTITY)
    val enhancementParams: StateFlow<EnhanceParams> = _enhancementParams.asStateFlow()

    private val _enhancementEnabled = MutableStateFlow(false)
    val enhancementEnabled: StateFlow<Boolean> = _enhancementEnabled.asStateFlow()

    // Error handling
    private val _error = MutableStateFlow<EngineError?>(null)
    val error: StateFlow<EngineError?> = _error.asStateFlow()

    // PiP state
    private val _pipMode = MutableStateFlow(false)
    val pipMode: StateFlow<Boolean> = _pipMode.asStateFlow()

    // Background audio
    private val _backgroundAudio = MutableStateFlow(false)
    val backgroundAudio: StateFlow<Boolean> = _backgroundAudio.asStateFlow()

    // Initialize engines
    init {
        viewModelScope.launch {
            // Load engine preference
            settingsRepo.getEngine().collect { eng ->
                _engine.value = eng
                if (eng == "media3" && media3Engine == null) {
                    media3Engine = Media3Engine(context.applicationContext)
                    setupMedia3Observer()
                } else if (eng == "vlc" && vlcEngine == null) {
                    vlcEngine = VlcEngine(context.applicationContext)
                    setupVlcObserver()
                }
            }

            // Collect volume changes
            settingsRepo.setVolume(_volume.value)
        }
    }

    /**
     * Set the volume
     */
    fun setVolume(volume: Int) {
        this._volume.value = volume.coerceIn(0, 100)
        activeEngine?.setVolume(this._volume.value)
    }

    /**
     * Play/Pause toggle
     */
    fun playPause(): Boolean {
        return if (_isPlaying.value) {
            pausePlayback()
            false
        } else {
            startPlayback()
            true
        }
    }

    /**
     * Start playback
     */
    private fun startPlayback(): Boolean {
        val uri = getCurrentUri() ?: return false
        val position = getLastSavedPosition(uri)

        return try {
            if (_engine.value == "media3") {
                prepareAndPlay(media3Engine!!, uri, position)
            } else {
                prepareAndPlay(vlcEngine!! ?: VlcEngine(context.applicationContext), uri, position)
            }
            true
        } catch (e: Exception) {
            Timber.e(e, "Playback failed")
            showError(EngineError.DecodeFailure(-1, e.message ?: "Unknown error"))
            false
        }
    }

    /**
     * Pause current playback
     */
    fun pausePlayback() {
        activeEngine?.pause()
        _isPlaying.value = false
    }

    /**
     * Seek to position
     */
    fun seekTo(position: Long) {
        activeEngine?.seek(position)
        _currentPosition.value = position
    }

    /**
     * Set speed (1x by default)
     */
    fun setSpeed(speed: Float) {
        // Implementation for speed change
    }

    /**
     * Apply enhancements
     */
    fun setEnhancement(params: EnhanceParams) {
        _enhancementParams.value = params

        val enabled = !params.isIdentity()
        _enhancementEnabled.value = enabled

        if (enabled) {
            activeEngine?.setEnhance(params)
        } else {
            activeEngine?.clearEnhancements()
        }
    }

    /**
     * Get active engine
     */
    private fun activeEngine(): PlayerEngine? {
        return when (_engine.value) {
            "media3" -> media3Engine
            "vlc" -> vlcEngine
            else -> null
        }
    }

    private fun activeEngine(): String? {
        return when (_engine.value) {
            "media3" -> "Media3"
            "vlc" -> "libVLC"
            else -> null
        }
    }

    /**
     * Prepare and play with engine
     */
    private suspend inline fun <reified T : PlayerEngine> prepareAndPlay(
        engine: T,
        uri: String,
        startPosition: Long = 0L
    ): Boolean {
        return try {
            engine.load(uri)
            engine.seek(startPosition)
            engine.play()
            _isPlaying.value = true
            _error.value = null
            true
        } catch (e: Exception) {
            Timber.e(e, "Engine prepare failed")
            showError(EngineError.DecodeFailure(-1, e.message ?: "Prepare error"))
            false
        }
    }

    /**
     * Setup Media3 event observer
     */
    @Suppress("UNCHECKED_CAST")
    private fun setupMedia3Observer() {
        media3Engine?.subscribe(object : PlayerEngine.PlayerEngineObserver {
            override fun onStateChanged(state: EngineState) {
                _isPlaying.value = state.state != EngineState.EnginePlaybackState.PAUSED
                _currentPosition.value = state.currentPosition
                _duration.value = state.duration
                updateProgressPercentage()
                _stateFlow.value = state
            }

            override fun onError(error: EngineError) {
                _error.value = error
                handleEngineError(error)
            }

            override fun onVideoSizeChanged(width: Int, height: Int) {
                // Update display rect calculations
                _displayRect.value = calculateDisplayRectForCurrentMode(width, height)
            }

            override fun onTrackChange(tracks: TrackList) {
                _availableTracks.value = tracks
            }

            override fun onCues(cues: List<SubCue>) {
                // Throttle cue emission
                if (System.currentTimeMillis() - lastCueTime > 50) {
                    _cues.value = cues
                    lastCueTime = System.currentTimeMillis()
                }
            }
        }) as Object? as? Media3Engine
    }

    /**
     * Calculate display rectangle based on current settings
     */
    private fun calculateDisplayRectForCurrentMode(videoWidth: Int, videoHeight: Int): DisplayRect {
        val resizeMode = getResizeMode()
        return calculateDisplayRect(
            screenWidth = 1080,  // Will be actual screen size in real implementation
            screenHeight = 1920,
            videoWidth = videoWidth,
            videoHeight = videoHeight,
            resizeMode = resizeMode
        )
    }

    /**
     * Handle engine errors with auto-recovery
     */
    private fun handleEngineError(error: EngineError) {
        Timber.w("Engine error: ${error.code} - ${error.message}")

        // For video processing errors, try disabling enhancements
        if (error.code in 7000..7999) {
            // Disable enhancements silently
            _enhancementEnabled.value = false
            setEnhancement(EnhanceParams.IDENTITY)
            showError(null) // Clear error after recovery attempt
        } else {
            showError(error)
        }
    }

    /**
     * Show/hide error
     */
    private fun showError(error: EngineError?) {
        _error.value = error
    }

    /**
     * Save playback position for resume
     */
    fun savePlaybackState(mediaId: String, position: Long) {
        viewModelScope.launch {
            dbRepository.saveVideoState(VideoState(
                id = mediaId,
                uri = getCurrentUri() ?: "",
                position = position
            ))
        }
    }

    /**
     * Get last saved position
     */
    private suspend fun getLastSavedPosition(mediaId: String): Long {
        return dbRepository.getVideoState(mediaId)?.position ?: 0L
    }

    /**
     * Switch engine
     */
    fun switchEngine(newEngine: String) {
        viewModelScope.launch {
            settingsRepo.setEngine(newEngine)
            stopPlayback()
        }
    }

    /**
     * Stop playback completely
     */
    private fun stopPlayback() {
        activeEngine?.stop()
        _isPlaying.value = false
        _error.value = null
    }

    /**
     * Get current URI
     */
    private fun getCurrentUri(): String? {
        // TODO: Implement actual URI retrieval
        return null
    }

    companion object {
        private var context: Context? = null
        private lateinit var dbRepository: DataStoreWrapper
        private var lastCueTime = System.currentTimeMillis()
    }

    class DataStoreWrapper(private val context: Context) {
        val repository = SettingsRepo(context.applicationContext)
    }
}
