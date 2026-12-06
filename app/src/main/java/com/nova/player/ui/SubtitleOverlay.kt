package com.nova.player.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Compatibility placeholder for the in-progress subtitle overlay rewrite.
 * The last successful player baseline renders subtitles through Media3's SubtitleView.
 * Keep this composable free of the unfinished cue/layout APIs so the baseline compiles.
 */
@Composable
fun SubtitleOverlay(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize())
}
