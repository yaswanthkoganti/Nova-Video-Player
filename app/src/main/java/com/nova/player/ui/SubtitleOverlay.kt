package com.nova.player.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nova.player.engine.*

/**
 * Draws subtitles positioned against the actual displayed video rectangle, not raw screen
 * bounds — fixes position customization under letterboxing/pillarboxing. Media3 engine only;
 * libVLC renders its own subtitles and [cues] will be empty in that case.
 */
@Composable
fun SubtitleOverlay(
    cues: List<SubCue>,
    resize: ResizeMode,
    videoWidth: Int,
    videoHeight: Int,
    posMode: Int,
    manualFraction: Float,
    textScale: Float,
    textColor: Int,
    bgColor: Int,
    liftForControls: Boolean,
    modifier: Modifier = Modifier,
) {
    var viewW by remember { mutableIntStateOf(0) }
    var viewH by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current

    Box(modifier.fillMaxSize().onSizeChanged { viewW = it.width; viewH = it.height }) {
        if (cues.isEmpty() || viewW == 0 || viewH == 0) return@Box

        val rect = remember(resize, videoWidth, videoHeight, viewW, viewH) {
            displayedVideoRect(resize, videoWidth, videoHeight, viewW, viewH)
        }
        val fontSp = (18f * textScale).sp
        val subtitleHeightPx = with(density) { (fontSp.toPx() * 1.7f * cues.size.coerceIn(1, 3)) }
        val extraLiftPx = if (liftForControls) with(density) { 96.dp.toPx() } else 0f
        val baseOffsetPx = subtitleBottomOffsetPx(posMode, manualFraction, rect, viewW, viewH, subtitleHeightPx)
        val bottomDp = with(density) { (baseOffsetPx + extraLiftPx).toDp() }
        val animatedBottom by animateDpAsState(bottomDp, label = "subtitleBottom")

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = animatedBottom, start = 24.dp, end = 24.dp)
                .widthIn(max = with(density) { rect.width().toDp() }.coerceAtLeast(240.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            cues.forEach { cue -> CueBlock(cue, fontSp, Color(textColor), Color(bgColor)) }
        }
    }
}

@Composable
private fun CueBlock(cue: SubCue, fontSp: androidx.compose.ui.unit.TextUnit, color: Color, bg: Color) {
    if (cue.bitmap != null) {
        Image(cue.bitmap.asImageBitmap(), contentDescription = null, modifier = Modifier.widthIn(max = 320.dp))
        return
    }
    val text = cue.text?.toString()?.trim().orEmpty()
    if (text.isEmpty()) return
    Box(
        modifier = if (bg.alpha > 0f) Modifier.background(bg, RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 2.dp)
        else Modifier,
    ) {
        Text(
            text = text,
            textAlign = TextAlign.Center,
            style = TextStyle(
                color = color, fontSize = fontSp,
                shadow = Shadow(color = Color.Black, blurRadius = 10f, offset = androidx.compose.ui.geometry.Offset(1.5f, 1.5f)),
            ),
        )
    }
}

@Composable
fun SubtitleAdjuster(
    posMode: Int, manualFraction: Float, onModeChange: (Int) -> Unit, onFractionChange: (Float) -> Unit, onDone: () -> Unit,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        ElevatedCard(Modifier.padding(top = 72.dp, start = 20.dp, end = 20.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("Subtitle position", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Chips(listOf("Manual", "Auto", "On picture"), posMode, onModeChange)
                Spacer(Modifier.height(8.dp))
                Text(
                    when (posMode) {
                        0 -> "Height above screen bottom"
                        2 -> "Height above the video's bottom edge"
                        else -> "Nudge, used when there's no letterbox bar to center in"
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                Slider(manualFraction.coerceIn(0f, 0.4f), onFractionChange, valueRange = 0f..0.4f)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onDone) { Text("Done") }
                }
            }
        }
    }
}
