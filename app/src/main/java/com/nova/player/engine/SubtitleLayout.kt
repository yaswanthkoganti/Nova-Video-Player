package com.nova.player.engine

fun subtitleBottomFraction(
    auto: Boolean,
    base: Float,
    fit: Boolean,
    videoW: Int,
    videoH: Int,
    viewW: Int,
    viewH: Int,
): Float {
    val safeBase = base.coerceIn(0f, 0.45f)
    if (!auto || !fit || videoW <= 0 || videoH <= 0 ||
        viewW <= 0 || viewH <= 0
    ) {
        return safeBase
    }

    val videoAspect = videoW / videoH.toFloat()
    val viewAspect = viewW / viewH.toFloat()

    if (videoAspect <= viewAspect) {
        return safeBase
    }

    val displayedHeightFraction =
        (viewAspect / videoAspect).coerceIn(0f, 1f)

    val bottomBar =
        ((1f - displayedHeightFraction) / 2f).coerceIn(0f, 0.5f)

    val textHeight = 0.07f
    val padding = if (bottomBar >= textHeight + 0.02f) {
        (bottomBar - textHeight) / 2f
    } else {
        bottomBar + safeBase
    }

    return padding.coerceIn(0f, 0.5f)
}
