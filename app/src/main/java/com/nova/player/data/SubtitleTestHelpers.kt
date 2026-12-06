package com.nova.player.data

import com.nova.player.engine.ResizeMode
import com.nova.player.engine.SubPlacementMode
import com.nova.player.engine.calculateDisplayRect
import com.nova.player.engine.calculateSubtitlePosition

fun calculateTestSubtitlePosition(
    videoAspectRatio: Float,
    resizeMode: ResizeMode,
    hasLetterboxing: Boolean,
    screenWidth: Int = 1080,
    screenHeight: Int = 1920,
    fontPx: Float = 48f,
): Int {
    val displayRect = calculateDisplayRect(
        screenWidth,
        screenHeight,
        1920,
        1080,
        resizeMode.name,
    )
    return calculateSubtitlePosition(
        SubPlacementMode.AUTO,
        displayRect,
        screenHeight,
        fontPx,
    )
}
