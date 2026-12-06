package com.nova.player.engine

/**
 * Computes SubtitleView bottom padding as a fraction of its own height. Auto mode follows the
 * displayed video frame (not the source dimensions), so rotation, pixel aspect ratio, and custom
 * PlayerView sizing must be resolved before calling this function.
 */
fun subtitleBottomFraction(
    auto: Boolean, base: Float, fit: Boolean,
    videoW: Int, videoH: Int, viewW: Int, viewH: Int,
): Float {
    val safeBase = base.coerceIn(0f, 0.45f)
    if (!auto || !fit || videoW <= 0 || videoH <= 0 || viewW <= 0 || viewH <= 0) return safeBase

    val videoAspect = videoW / videoH.toFloat()
    val viewAspect = viewW / viewH.toFloat()
    // Pillarbox and exact-fit layouts do not have a bottom letterbox bar.
    if (videoAspect <= viewAspect) return safeBase

    val displayedHeightFraction = (viewAspect / videoAspect).coerceIn(0f, 1f)
    val bottomBar = ((1f - displayedHeightFraction) / 2f).coerceIn(0f, 0.5f)
    // When the bottom bar can fit a subtitle line, center it there. Otherwise align just above
    // the video's lower edge, keeping the configured gap as much as possible.
    val textHeight = 0.07f
    val padding = if (bottomBar >= textHeight + 0.02f) {
        (bottomBar - textHeight) / 2f
    } else {
        bottomBar + safeBase
    }
    return padding.coerceIn(0f, 0.5f)
}
