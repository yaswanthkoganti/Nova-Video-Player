package com.nova.player.engine

import android.content.Context
import android.graphics.Color
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.util.DisplayMetrics
import android.view.View
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.*
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.Locale
import kotlin.math.log10

@OptIn(UnstableApi::class)
class Media3Engine(private val ctx: Context) : PlayerEngine {
    override val name = "Media3"
    override val caps = Caps(
        subtitleDelay = false, audioDelay = false, maxBoost = 300, skipSilence = true,
        enhance = true, customSubtitlePosition = true,
    )

    private val _state = MutableStateFlow(EngineState())
    override val state = _state.asStateFlow()
    private val _cues = MutableStateFlow<List<SubCue>>(emptyList())
    override val cues = _cues.asStateFlow()

    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())

    private val player: ExoPlayer = ExoPlayer.Builder(
        ctx,
        DefaultRenderersFactory(ctx)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true),
    ).build()

    private val media3Eq = Media3Eq()
    override val eq: EqController get() = media3Eq

    private val enhanceParams = EnhanceParams()
    private var currentEnhance = Enhance()
    private val screenSize: Pair<Int, Int> by lazy {
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        (ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(dm)
        dm.widthPixels to dm.heightPixels
    }

    private var enhancer: LoudnessEnhancer? = null
    private var boost = 100
    private var current: Uri? = null
    private val extraSubs = mutableListOf<Uri>()
    private var resize = ResizeMode.FIT
    var title: String = ""
    val exoPlayer: ExoPlayer get() = player

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) = publish()
        override fun onIsPlayingChanged(isPlaying: Boolean) = publish()
        override fun onTracksChanged(tracks: Tracks) = publish()
        override fun onPlaybackParametersChanged(p: PlaybackParameters) = publish()
        override fun onVideoSizeChanged(videoSize: VideoSize) = publish()
        override fun onAudioSessionIdChanged(audioSessionId: Int) = rebuildEnhancer(audioSessionId)

        override fun onCues(cueGroup: CueGroup) {
            _cues.value = cueGroup.cues.map { c: Cue -> SubCue(text = c.text, bitmap = c.bitmap, topOfScreen = false) }
        }

        override fun onPlayerError(error: PlaybackException) {
            val recoverable = error.errorCode !in 2000..2999
            if (error.errorCode in 7000..7999 && !currentEnhance.isIdentity) {
                setEnhance(Enhance())
            }
            _state.update { it.copy(error = EngineError(error.errorCodeName, recoverable)) }
        }
    }

    init {
        player.addListener(listener)
        player.setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true,
        )
        player.setHandleAudioBecomingNoisy(true)
        rebuildEnhancer(player.audioSessionId)
        scope.launch {
            while (isActive) {
                if (player.isPlaying) tick()
                delay(200)
            }
        }
    }

    private fun tick() = _state.update { it.copy(positionMs = player.currentPosition.coerceAtLeast(0)) }

    private fun publish() {
        val tr = player.currentTracks
        val vs = player.videoSize
        val swap = vs.unappliedRotationDegrees % 180 != 0
        val dw = (vs.width * (if (vs.pixelWidthHeightRatio > 0f) vs.pixelWidthHeightRatio else 1f)).toInt()
        val effW = if (swap) vs.height else dw
        val effH = if (swap) dw else vs.height
        _state.update {
            it.copy(
                playing = player.isPlaying,
                buffering = player.playbackState == Player.STATE_BUFFERING,
                positionMs = player.currentPosition.coerceAtLeast(0),
                durationMs = player.duration.takeIf { d -> d > 0 } ?: 0L,
                speed = player.playbackParameters.speed,
                audio = list(tr, C.TRACK_TYPE_AUDIO),
                subs = list(tr, C.TRACK_TYPE_TEXT),
                ended = player.playbackState == Player.STATE_ENDED,
                videoWidth = effW,
                videoHeight = effH,
            )
        }
    }

    private fun list(tr: Tracks, type: Int): List<Track> =
        tr.groups.withIndex()
            .filter { it.value.type == type && it.value.isSupported }
            .map { (gi, g) ->
                val f = g.getTrackFormat(0)
                val label = listOfNotNull(
                    f.label,
                    f.language?.let { l -> runCatching { Locale.forLanguageTag(l).displayLanguage }.getOrNull()?.ifBlank { null } },
                    if (type == C.TRACK_TYPE_AUDIO && f.channelCount > 0) "${f.channelCount}ch" else null,
                ).distinct().joinToString(" · ").ifBlank { "Track ${gi + 1}" }
                Track(gi.toString(), label, g.isSelected)
            }

    private fun rebuildEnhancer(sessionId: Int) {
        runCatching { enhancer?.release() }
        enhancer = runCatching { LoudnessEnhancer(sessionId) }.getOrNull()
        media3Eq.bind(sessionId)
        applyBoost()
    }

    private fun applyBoost() {
        if (boost <= 100) {
            runCatching { enhancer?.setEnabled(false) }
            player.volume = boost / 100f
        } else {
            player.volume = 1f
            runCatching {
                enhancer?.setTargetGain((2000 * log10(boost / 100.0)).toInt())
                enhancer?.setEnabled(true)
            }
        }
    }

    private fun mimeFor(u: Uri): String {
        val p = (u.lastPathSegment ?: "").lowercase()
        return when {
            p.endsWith(".vtt") -> MimeTypes.TEXT_VTT
            p.endsWith(".ass") || p.endsWith(".ssa") -> MimeTypes.TEXT_SSA
            p.endsWith(".ttml") || p.endsWith(".xml") -> MimeTypes.APPLICATION_TTML
            else -> MimeTypes.APPLICATION_SUBRIP
        }
    }

    private fun buildItem(): MediaItem = MediaItem.Builder()
        .setUri(current!!)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
        .setSubtitleConfigurations(extraSubs.map {
            MediaItem.SubtitleConfiguration.Builder(it)
                .setMimeType(mimeFor(it))
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
        })
        .build()

    override fun load(uri: Uri, startMs: Long, speed: Float) {
        current = uri
        extraSubs.clear()
        _state.update { EngineState() }
        _cues.value = emptyList()
        player.setMediaItem(buildItem(), startMs)
        player.setPlaybackSpeed(speed)
        player.prepare()
    }

    override fun play() { player.play() }
    override fun pause() { player.pause() }

    override fun seekTo(ms: Long, exact: Boolean) {
        player.setSeekParameters(if (exact) SeekParameters.EXACT else SeekParameters.CLOSEST_SYNC)
        player.seekTo(ms)
        tick()
    }

    override fun setSpeed(speed: Float) = player.setPlaybackParameters(PlaybackParameters(speed, 1f))

    override fun selectAudio(id: String) {
        val g = player.currentTracks.groups.getOrNull(id.toIntOrNull() ?: return) ?: return
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, 0)).build()
    }

    override fun selectSubtitle(id: String?) {
        val b = player.trackSelectionParameters.buildUpon()
        val g = id?.toIntOrNull()?.let { player.currentTracks.groups.getOrNull(it) }
        if (g == null) {
            b.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            _cues.value = emptyList()
        } else {
            b.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, 0))
        }
        player.trackSelectionParameters = b.build()
    }

    override fun addSubtitle(uri: Uri) {
        extraSubs += uri
        val pos = player.currentPosition
        val wasPlaying = player.playWhenReady
        player.setMediaItem(buildItem(), pos)
        player.prepare()
        player.playWhenReady = wasPlaying
    }

    override fun setSubtitleDelay(ms: Long) {}
    override fun setAudioDelay(ms: Long) {}
    override fun setSubtitleScale(scale: Float) {}

    override fun setResize(mode: ResizeMode) { resize = mode }
    override fun setSkipSilence(on: Boolean) { player.skipSilenceEnabled = on }
    override fun setVolumeBoost(percent: Int) { boost = percent.coerceIn(0, caps.maxBoost); applyBoost() }

    override fun setEnhance(e: Enhance, animate: Boolean) {
        val startsFromOff = currentEnhance.isIdentity && !e.isIdentity
        val shouldAnimate = !e.isIdentity && (animate || startsFromOff)
        val needsRebuild = e.isIdentity != currentEnhance.isIdentity || e.upscale != currentEnhance.upscale
        enhanceParams.set(e)
        currentEnhance = e
        if (needsRebuild) {
            val (sw, sh) = screenSize
            player.setVideoEffects(if (e.isIdentity) emptyList() else listOf(EnhanceEffect(enhanceParams, sw, sh)))
            if (current != null) {
                val pos = player.currentPosition.coerceAtLeast(0)
                val shouldResume = player.playWhenReady
                player.stop()
                player.seekTo(pos)
                player.prepare()
                if (shouldAnimate && shouldResume) enhanceParams.beginTransition()
                else if (shouldAnimate) enhanceParams.finishTransition()
                player.playWhenReady = shouldResume
            }
        } else if (shouldAnimate) {
            if (player.playWhenReady) enhanceParams.beginTransition()
            else enhanceParams.finishTransition()
        }
    }

    override fun stepFrame(forward: Boolean) {
        player.pause()
        player.setSeekParameters(SeekParameters.EXACT)
        val fps = player.videoFormat?.frameRate?.takeIf { it > 0 } ?: 30f
        val step = (1000f / fps).toLong().coerceAtLeast(1)
        player.seekTo((player.currentPosition + if (forward) step else -step).coerceAtLeast(0))
        tick()
    }

    override fun release() {
        scope.cancel()
        runCatching { enhancer?.release() }
        media3Eq.release()
        player.removeListener(listener)
        player.release()
    }

    @Composable
    override fun Surface(modifier: Modifier) {
        val boxModifier = when (resize) {
            ResizeMode.R16_9 -> Modifier.aspectRatio(16f / 9f)
            ResizeMode.R4_3 -> Modifier.aspectRatio(4f / 3f)
            else -> Modifier.fillMaxSize()
        }
        Box(modifier, contentAlignment = Alignment.Center) {
            AndroidView(
                modifier = boxModifier,
                factory = { c ->
                    PlayerView(c).apply {
                        useController = false
                        setShutterBackgroundColor(Color.BLACK)
                        setPlayer(this@Media3Engine.player)
                        subtitleView?.visibility = View.GONE
                    }
                },
                update = { v ->
                    v.resizeMode = when (resize) {
                        ResizeMode.FIT, ResizeMode.R16_9, ResizeMode.R4_3 -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        ResizeMode.CROP -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        ResizeMode.STRETCH -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    }
                },
            )
        }
    }
}
