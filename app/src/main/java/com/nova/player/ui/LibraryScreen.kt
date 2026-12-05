package com.nova.player.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nova.player.data.*
import com.nova.player.engine.ResizeMode
import com.nova.player.ui.theme.NovaTheme

/**
 * Library Screen
 * Browses local video files organized by folder
 */
class LibraryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            NovaTheme {
                LibraryScreen()
            }
        }
    }
}

/**
 * Library Screen Composable
 */
@Composable
fun LibraryScreen() {
    val videos by remember { mutableStateOf(listOf<VideoItem>()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = "Library") },
                actions = {
                    IconButton(onClick = { /* refresh */ }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.padding(paddingValues).fillMaxSize()
        ) {
            items(videos) { video ->
                VideoListItem(
                    video = video,
                    onClick = { /* play video */ }
                )
            }
        }
    }
}

/**
 * Video list item in library
 */
@Composable
fun VideoListItem(
    video: VideoItem,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clickable { onClick() },
        elevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(Color(0xFF1C1B1F))
                    .clip(RoundedCornerShape(8.dp))
            ) {
                Icon(
                    imageVector = Icons.Default.Videocam,
                    contentDescription = "Video",
                    tint = Color.White
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "${video.filename} • ${formatDuration(video.duration)}",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    color = Color(0xFF757575)
                )
            }

            Icon(
                imageVector = Icons.Default.ArrowForward,
                contentDescription = "Play",
                tint = Color(0xFF757575)
            )
        }
    }
}

private fun formatDuration(ms: Long): String {
    if (ms <= 0) return "Unknown"

    val seconds = (ms / 1000) % 60
    val minutes = (ms / 60000) % 60
    val hours = (ms / 3600000)

    return if (hours > 0) {
        String.format("%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}

/**
 * Data class for video items in library
 */
data class VideoItem(
    val id: String,
    val path: String,
    val title: String,
    val filename: String,
    val duration: Long,
    val width: Int,
    val height: Int
)
