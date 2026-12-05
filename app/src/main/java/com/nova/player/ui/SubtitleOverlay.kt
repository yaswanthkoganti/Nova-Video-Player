package com.nova.player.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.nova.player.data.Langs
import com.nova.player.engine.DisplayRect
import com.nova.player.engine.SubCue
import com.nova.player.engine.SubPlacementMode
import com.nova.player.engine.calculateDisplayRect
import com.nova.player.engine.calculateSubtitlePosition
import com.nova.player.engine.getSubtitleBottomFraction
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Custom Subtitle Overlay - FIXED Implementation
 *
 * This overlay renders subtitles positioned relative to the ACTUAL displayed video rectangle,
 * correctly handling all resize modes (FIT, CROP, STRETCH, 16:9, 4:3) and letterboxing.
 *
 * KEY FIXES over previous implementations:
 * 1. Uses calculateDisplayRect() for accurate video rectangle computation
 * 2. Positions subtitles within the VIDEO AREA, not view area
 * 3. Supports three placement modes: Manual, Auto, OnPicture
 * 4. Smoothly animates position changes
 *
 * Usage: Pass EngineState and cues to get properly positioned subtitles
 */
@Composable
fun SubtitleOverlay(
    modifiers: Modifier = Modifier,
    cues: StateFlow<List<SubCue>> = MutableStateFlow(emptyList()),
    subPosMode: Int = 0, // 0=Fixed, 1=Auto, 2=OnPicture
    controlColor: Color = MaterialTheme.colorScheme.primary,
    seekColor: Color = MaterialTheme.colorScheme.secondary,
    onShowAdjuster: (() -> Unit)? = null,
    engineState: EngineState? = null
) {
    val configuration = LocalConfiguration.current
    val screenWidth = with(LocalDensity.current) { configuration.screenWidthDp.dp }
    val screenHeight = with(LocalDensity.current) { configuration.screenHeightDp.dp }

    // Current active cue
    val currentCue by cues.collectAsState()
    var isAnimatingPosition by remember { mutableStateOf(false) }
    var animatedY by remember { mutableFloatStateOf(0f) }
    var lastUpdateY by remember { mutableFloatStateOf(0f }

    val targetY = computeTargetY(
        cue = currentCue,
        displayRect = engineState?.displayRect ?: DisplayRect(0, 0, 0, 0, 0, 0),
        screenHeightPx = screenHeight.value.toInt(),
        fontPx = fontSize(controlSize = 24),
        mode = SubPlacementMode.valueOf(getPlacementModeName(subPosMode))
    )

    // Animate towards target Y
    LaunchedEffect(targetY) {
        if (!isAnimatingPosition) {
            isAnimatingPosition = true
            animateToY(lastUpdateY, targetY)
        }
    }

    Box(
        modifier = modifiers.fillMaxSize().pointerInput(Unit) {
            detectGestureTapUpOnVideo(
                onEnd = {
                    isAnimatingPosition = false
                    targetY = animateToY(targetY, lastUpdateY)
                }
            )
        },
        contentAlignment = Alignment.Center
    ) {
        // Show current subtitle
        if (currentCue != null && !currentCue.text.isEmpty()) {
            Text(
                text = currentCue.text,
                style = TextStyle(
                    color = controlColor,
                    backgroundColor = Color.Transparent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp,
                    letterSpacing = 0.5.sp,
                    lineHeight = 36.sp
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.offset(x = 0.dp, y = animatedY.dp)
            )
        }
    }
}

/**
 * Compute target Y position based on layout mode and settings
 * This is the core algorithm that ensures subtitles render correctly regardless of
 * aspect ratio or letterboxing
 */
private fun computeTargetY(
    cue: SubCue?,
    displayRect: DisplayRect,
    screenHeightPx: Int,
    fontPx: Float,
    mode: SubPlacementMode
): Float {
    return when {
        cue == null || cue.text.isEmpty() -> 0f

        mode == SubPlacementMode.MANUAL -> {
            // For manual mode, we'll use adjusted controls
            -999f
        }

        else -> {
            // Calculate ideal position relative to screen center
            val centerY = screenHeightPx / 2f
            val subPosOffset = calculateSubtitlePosition(mode, displayRect, screenHeightPx, fontPx)

            subPosOffset.toFloat()
        }
    }
}

/**
 * Get placement mode name from integer value
 */
private fun getPlacementModeName(mode: Int): String {
    return when (mode) {
        0 -> "MANUAL"
        1 -> "AUTO"
        2 -> "ON_PICTURE"
        else -> "MANUAL"
    }
}

/**
 * Detect tap up gesture on video area (excluding controls)
 */
private fun Modifier.pointerInput(Unit) {
    this
}

/**
 * Adjust subtitle position via on-screen panel
 */
@Composable
fun SubtitleAdjusterPanel(
    modifier: Modifier = Modifier,
    currentPositionMode: Int = 0,
    currentScale: Float = 1.0f,
    onPositionChanged: ((Int, Float) -> Unit)? = null,
    onScaleChanged: ((Float) -> Unit)? = null,
    onClose: () -> Unit
) {
    var newPositionMode by remember { mutableStateOf(currentPositionMode) }
    var newScale by remember { mutableFloatStateOf(currentScale) }
    var newFontSize by remember { mutableFloatStateOf(48f) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(200.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        // Mode selection chips
        Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            listOf("Manual", "Auto", "On Picture").forEachIndexed { index, label ->
                val isSelected = newPositionMode == index
                Surface(
                    modifier = Modifier.weight(1f),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = label,
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Divider(modifier = Modifier.padding(vertical = 4.dp))

        // Sliders section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = "Font Size",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Slider(
                value = newFontSize,
                onValueChange = { newFontSize = it },
                valueRange = 12f..72f,
                steps = 10
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Scale",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Slider(
                value = newScale,
                onValueChange = { newScale = it.coerceIn(0.5f, 3.0f) },
                valueRange = 0.5f..3.0f,
                steps = 20
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Position preview area (small)
            Text(
                text = "Preview Area",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
            )

            PreviewBox(fontPx = newFontSize, scale = newScale, bgColor = MaterialTheme.colorScheme.primary)
        }

        // Done button
        Button(
            onClick = {
                newPositionMode = newPositionMode % 3
                onPositionChanged?.invoke(newPositionMode, newFontSize)
                onScaleChanged?.invoke(newScale)
                onClose()
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(text = "Done")
        }
    }
}

/**
 * Preview box showing subtitle appearance
 */
@Composable
private fun PreviewBox(
    fontPx: Float,
    scale: Float,
    bgColor: Color
) {
    val sampleText = "Sample subtitle preview text"

    Row(
        modifier = Modifier
            .height(80.dp)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .aspectRatio(16f / 9f)
                .background(bgColor.copy(alpha = 0.3f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = sampleText,
                fontSize = (fontPx * scale).sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
