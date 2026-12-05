package com.nova.player.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nova.player.data.*
import com.nova.player.engine.*
import com.nova.player.ui.theme.NovaTheme
import kotlinx.coroutines.flow.collectAsState

/**
 * Settings Screen
 *
 * Allows user to configure:
 * - Subtitle position (Fixed / Auto / On Picture)
 * - Accent colors for controls and seek bar
 * - Whisper/STT server settings
 * - Enhancement presets
 * - Engine selection
 */
class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            NovaTheme {
                SettingsScreen()
            }
        }
    }
}

/**
 * Settings Screen Composable
 */
@Composable
fun SettingsScreen() {
    val subPosMode by remember { mutableStateOf(1) } // Default to Auto
    val subColor by remember { mutableStateOf(Color(0xFFFFFFFF)) }
    val subBgColor by remember { mutableStateOf(Color(0xFF000000)) }
    val controlColor by remember { mutableStateOf(Color(0xFF6750A4)) }
    val seekColor by remember { mutableStateOf(Color(0xFF00BCD4)) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = "Settings") },
                navigationIcon = {
                    IconButton(onClick = { /* navigate back */ }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.padding(paddingValues).fillMaxSize()
        ) {
            // Subtitle section
            item {
                Text(
                    text = "Subtitles",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                )
            }

            item {
                Card(
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "Position Mode",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                        SubtitlePositionModeSelector(
                            currentMode = subPosMode,
                            onModeChanged = { subPosMode = it }
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "Subtitle Color",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                        ColorPicker(
                            selectedColor = subColor,
                            onColorChanged = { subColor = it }
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "Background Color",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                        ColorPicker(
                            selectedColor = subBgColor,
                            onColorChanged = { subBgColor = it }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Accent colors section
            item {
                Text(
                    text = "Accent Colors",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                )
            }

            item {
                Card(
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "Controls Color",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                        ColorPicker(
                            selectedColor = controlColor,
                            onColorChanged = { controlColor = it }
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "Seek Bar Color",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                        ColorPicker(
                            selectedColor = seekColor,
                            onColorChanged = { seekColor = it }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // AI Subtitle section
            item {
                Text(
                    text = "AI Subtitles",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                )
            }

            item {
                Card(
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "Speech-to-Text Server",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                        Text(
                            text = "Use an open-source Whisper-compatible server " +
                                "(e.g., whisper.cpp or faster-whisper) for subtitle generation.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )

                        OutlinedTextField(
                            value = "http://localhost:9000/v1",
                            onValueChange = {},
                            label = { Text("Server URL") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Recommended: whisper.cpp server (self-hosted, fully open source)",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )

                        Button(
                            onClick = {},
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(text = "Setup Whisper Server Guide")
                        }
                    }
                }
            }
        }
    }
}

/**
 * Color picker for accent color selection
 */
@Composable
fun ColorPicker(
    selectedColor: Color,
    onColorChanged: (Color) -> Unit
) {
    val colors = listOf(
        Color(0xFF6750A4), // Violet
        Color(0xFF625B71), // Indigo
        Color(0xFF2E7D32), // Blue
        Color(0xFF26A69A), // Cyan
        Color(0xFF4CAF50), // Green
        Color(0xFFCDDC39), // Lime
        Color(0xFFEB3B),   // Yellow
        Color(0xFFC107),   // Amber
        Color(0xFF9800),   // Orange
        Color(0xFF5722)    // Deep Orange
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        colors.forEach { color ->
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clickable { onColorChanged(color) }
                    .border(
                        if (selectedColor == color) 2.dp else 0.dp,
                        selectedColor,
                        RoundedCornerShape(16.dp)
                    )
                    .background(color)
                    .clip(RoundedCornerShape(16.dp))
            )
        }
    }
}
