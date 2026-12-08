package com.nova.player.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import com.nova.player.data.*
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(repo: SettingsRepo, s: Settings, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    fun <T> set(k: Preferences.Key<T>, v: T) { scope.launch { repo.set(k, v) } }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Settings") },
            navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
        )
    }) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
            SectionTitle("Playback engine")
            Chips(listOf("Auto (Media3 → libVLC)", "Media3", "libVLC"), s.engine.ordinal) {
                set(K.engine, EnginePref.values()[it].name)
            }
            Text(
                "Auto starts with the hardware-accelerated engine and silently switches to libVLC if a file can't be decoded.",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp),
            )

            SectionTitle("Appearance")
            Chips(listOf("System", "Light", "Dark", "AMOLED"), s.theme) { set(K.theme, it) }

            SectionTitle("Gestures")
            SwitchRow("Brightness (swipe left side)", s.gestureBrightness) { set(K.gBright, it) }
            SwitchRow("Volume (swipe right side)", s.gestureVolume) { set(K.gVol, it) }
            SwitchRow("Seek (swipe horizontally)", s.gestureSeek) { set(K.gSeek, it) }
            SwitchRow("Pinch to zoom", s.gesturePinch) { set(K.gPinch, it) }
            Slide("Double-tap seek: ${s.doubleTapSec}s", s.doubleTapSec.toFloat(), 5f..60f, 10) { set(K.doubleTap, it.roundToInt()) }
            Slide("Hold-to-speed: ${s.longPressSpeed}x", s.longPressSpeed, 1.5f..4f, 4) { set(K.longPress, (it * 2).roundToInt() / 2f) }
            Slide("Swipe-seek sensitivity: ${"%.1f".format(s.seekSensitivity)}x", s.seekSensitivity, 0.5f..3f, 4) { set(K.seekSens, (it * 2).roundToInt() / 2f) }

            SectionTitle("Playback")
            SwitchRow("Resume where you left off", s.resumePlayback) { set(K.resume, it) }
            SwitchRow("Auto-play next episode", s.autoPlayNext) { set(K.autoNext, it) }
            SwitchRow("Skip silence (Media3)", s.skipSilence) { set(K.skipSilence, it) }
            SwitchRow("Auto picture-in-picture", s.autoPip) { set(K.autoPip, it) }
            SwitchRow("Background audio (keep playing when you leave)", s.backgroundAudio) { set(K.bgAudio, it) }
            Text("Start orientation", Modifier.padding(top = 8.dp))
            Chips(listOf("Auto-rotate", "Always landscape", "Match video"), s.orientation) { set(K.orientation, it) }

            SectionTitle("Player colours")
            Text("Controls (play button, active icons)")
            ColorSwatches(s.controlColor, withHue = true) { set(K.controlColor, it) }
            Text("Seek bar", Modifier.padding(top = 12.dp))
            ColorSwatches(s.seekColor, withHue = true) { set(K.seekColor, it) }

            SectionTitle("Subtitles")
            Text("Position")
            Chips(listOf("Manual", "Auto (follow video)", "On picture"), s.subPosMode) { set(K.subPosMode, it) }
            Text(
                "Manual uses a fixed height from the screen bottom. Auto centers subtitles in the " +
                    "black bar of a letterboxed film when there's room, otherwise sits just above the " +
                    "picture. On picture always stays on the video itself. Applies to the Media3 engine " +
                    "— you can also adjust this live, on screen, from the player's subtitle menu.",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp),
            )
            Slide(
                "Height: ${(s.subManualFraction * 100).roundToInt()}%", s.subManualFraction, 0f..0.4f, 0,
            ) { set(K.subManualFraction, (it * 100).roundToInt() / 100f) }
            Text("Size: ${(s.subScale * 100).roundToInt()}%", Modifier.padding(top = 8.dp))
            Slider(s.subScale.coerceIn(0.5f, 2f), { set(K.subScale, (it * 20).roundToInt() / 20f) }, valueRange = 0.5f..2f)
            Text("Colour", Modifier.padding(top = 8.dp))
            Chips(listOf("White", "Yellow", "Cyan", "Green"), s.subColor) { set(K.subColor, it) }
            Text("Background", Modifier.padding(top = 8.dp))
            Chips(listOf("None", "Translucent", "Solid"), s.subBg) { set(K.subBg, it) }

            SectionTitle("Speech-to-text server (open source)")
            Text(
                "Used to generate subtitles for languages with no offline model — Telugu, Tamil, " +
                    "Malayalam and others. Point this at a server you run yourself, free and open " +
                    "source, speaking the same simple API as OpenAI's Whisper: whisper.cpp's bundled " +
                    "\"server\" example, or a faster-whisper-based server such as \"speaches\" / " +
                    "whisper-asr-webservice. No account or API key needed for most of these — leave the " +
                    "key blank.",
                style = MaterialTheme.typography.bodySmall,
            )
            var sttUrl by remember(s.sttServerUrl) { mutableStateOf(s.sttServerUrl) }
            var sttKey by remember(s.sttKey) { mutableStateOf(s.sttKey) }
            var sttModel by remember(s.sttModel) { mutableStateOf(s.sttModel) }
            OutlinedTextField(
                sttUrl, { sttUrl = it; set(K.sttServerUrl, it) },
                label = { Text("Server URL, e.g. http://192.168.1.50:9000/v1") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            OutlinedTextField(sttModel, { sttModel = it; set(K.sttModel, it) }, label = { Text("Model name") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            OutlinedTextField(sttKey, { sttKey = it; set(K.sttKey, it) }, label = { Text("API key (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))

            SectionTitle("OpenSubtitles (online subtitle search)")
            Text("Create a free account and API key at opensubtitles.com. Stored only on this device.", style = MaterialTheme.typography.bodySmall)
            var osKey by remember(s.osApiKey) { mutableStateOf(s.osApiKey) }
            var osUser by remember(s.osUser) { mutableStateOf(s.osUser) }
            var osPass by remember(s.osPass) { mutableStateOf(s.osPass) }
            OutlinedTextField(osKey, { osKey = it; set(K.osKey, it) }, label = { Text("API key") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            OutlinedTextField(osUser, { osUser = it; set(K.osUser, it) }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            OutlinedTextField(osPass, { osPass = it; set(K.osPass, it) }, label = { Text("Password") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

@Composable
private fun Slide(label: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int, onChange: (Float) -> Unit) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(label)
        Slider(value.coerceIn(range), onChange, valueRange = range, steps = steps)
    }
}
