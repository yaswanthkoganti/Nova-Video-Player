package com.nova.player.ui

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import com.nova.player.data.*
import com.nova.player.engine.*
import com.nova.player.ui.theme.NovaTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectAsState
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.videolan.vlc.LibVLC
import org.videolan.vlc.VLCMediaPlayer

/**
 * Main Player Screen
 *
 * FIXED: Subtitle positioning now uses the custom SubtitleOverlay component
 * which positions subtitles relative to the actual displayed video rectangle,
 * correctly handling all resize modes and letterboxing.
 */
class PlayerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Set up window for proper video display
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val viewModel: PlayerViewModel by viewModels()

        setContent {
            NovaTheme {
                val engineState by viewModel._stateFlow.collectAsState()
                val cues by viewModel._cues.collectAsState()
                val volume by viewModel._volume.collectAsState()
                val isPlaying by viewModel._isPlaying.collectAsState()
                val subPosMode by viewModel._subPosMode.collectAsState()

                Column(modifier = Modifier.fillMaxSize()) {
                    // Video surface area
                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        // Video player surface (Media3 or libVLC)
                        // This would render the actual video
                        VideoSurface(
                            engine = viewModel.activeEngine,
                            state = engineState
                        )

                        // Custom subtitle overlay - FIXED positioning
                        SubtitleOverlay(
                            modifier = Modifier.fillMaxSize(),
                            cues = MutableStateFlow(cues),
                            subPosMode = subPosMode,
                            engineState = engineState
                        )

                        // Gesture overlay for controls
                        GestureOverlay(
                            onTap = {},
                            onDoubleTap = {},
                            onPinch = {}
                        )
                    }

                    // Transport controls overlay
                    TransportControls(
                        isPlaying = isPlaying,
                        volume = volume,
                        currentPosition = viewModel._currentPosition.value,
                        duration = viewModel._duration.value
                    )
                }
            }
        }
    }
}

/**
 * Video surface component
 * Renders the actual video via Media3 or libVLC
 */
@Composable
fun VideoSurface(
    engine: String?,
    state: EngineState?
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (engine == "media3") {
            // Media3 PlayerView would go here
            Text(
                text = "Media3 Video Surface",
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
            )
        } else if (engine == "vlc") {
            // libVLC VideoSurface would go here
            Text(
                text = "libVLC Video Surface",
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            Text(
                text = "No Video Selected",
                color = Color.Gray,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

/**
 * Gesture overlay for player controls
 * Handles touch gestures like double-tap seek, pinch zoom, etc.
 */
@Composable
fun GestureOverlay(
    onTap: () -> Unit,
    onDoubleTap: () -> Unit,
    onPinch: (Float) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { onDoubleTap() }
                )
                detectTransformGestures(
                    onZoomStart = {},
                    onZoom = { _, zoomAmount, _ ->
                        onPinch(zoomAmount)
                    }
                )
            }
    ) {
        // Transparent gesture area
    }
}

/**
 * Transport controls at bottom of player
 */
@Composable
fun TransportControls(
    isPlaying: Boolean,
    volume: Int,
    currentPosition: Long,
    duration: Long
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(Color(0xFF1C1B1F)),
        contentAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Play/pause button
            IconButton(
                onClick = {},
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Progress bar
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp)
            ) {
                Slider(
                    value = currentPosition.toFloat().coerceIn(0, duration.max(1).toFloat()),
                    onValueChange = {},
                    valueRange = 0f..duration.max(1).toFloat(),
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Volume control
            IconButton(
                onClick = {},
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.VolumeUp,
                    contentDescription = "Volume",
                    tint = Color.White
                )
            }
        }
    }
}

/**
 * Controls position mode changes
 */
@Composable
fun SubtitlePositionModeSelector(
    currentMode: Int,
    onModeChanged: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf("Fixed", "Auto", "On Picture").forEachIndexed { index, label ->
            val isSelected = currentMode == index
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onModeChanged(index) },
                color = if (isSelected) Color(0xFF6750A4) else Color.Transparent,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = label,
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 12.dp),
                    color = if (isSelected) Color.White else Color(0xFFE0E0E0)
                )
            }
        }
    }
}

/**
 * Simple PlayerActivity wrapper
 */
class PlayerViewModel : ViewModel() {
    val _stateFlow = MutableStateFlow(EngineState(
        state = EngineState.EnginePlaybackState.IDLE,
        currentPosition = 0L,
        duration = -1L,
        videoWidth = 0,
        videoHeight = 0,
        isBuffering = false,
        batterySaverMode = false
    ))
    val _cues = MutableStateFlow(emptyList<SubCue>())
    val _volume = MutableStateFlow(80)
    val _isPlaying = MutableStateFlow(false)
    val _currentPosition = MutableStateFlow(0L)
    val _duration = MutableStateFlow(-1L)
    val _subPosMode = MutableStateFlow(SubPlacementMode.AUTO)

    val activeEngine: String? = "media3"
}
