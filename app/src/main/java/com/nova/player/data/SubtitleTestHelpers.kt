package com.nova.player.data

import com.nova.player.engine.subtitleBottomFraction

/** Legacy test helper kept independent from the unfinished overlay rewrite. */
fun calculateTestSubtitlePosition(
    videoAspectRatio: Float,
    resizeMode: com.nova.player.engine.ResizeMode,
    hasLetterboxing: Boolean,
    screenWidth: Int = 1080,
    screenHeight: Int = 1920,
    fontPx: Float = 48f,
): Int {
    val videoWidth = (videoAspectRatio * 1000).toInt().coerceAtLeast(1)
    val auto = hasLetterboxing && resizeMode == com.nova.player.engine.ResizeMode.FIT
    return (subtitleBottomFraction(
        auto = auto,
        base = 0.08f,
        fit = resizeMode == com.nova.player.engine.ResizeMode.FIT,
        videoW = videoWidth,
        videoH = 1000,
        viewW = screenWidth,
        viewH = screenHeight,
    ) * screenHeight).toInt()
}
