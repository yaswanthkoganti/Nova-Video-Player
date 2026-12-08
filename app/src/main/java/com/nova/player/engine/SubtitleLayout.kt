package com.nova.player.engine

data class FRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun width() = right - left
    fun height() = bottom - top
}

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
    if (!auto || !fit || videoW <= 0 || videoH <= 0 || viewW <= 0 || viewH <= 0) {
        return safeBase
    }

    val rect = displayedVideoRect(ResizeMode.FIT, videoW, videoH, viewW, viewH)
    val offset = subtitleBottomOffsetPx(
        mode = 1,
        manualFraction = safeBase,
        rect = rect,
        viewW = viewW,
        viewH = viewH,
        subtitleHeightPx = viewH * 0.07f,
    )
    return (offset / viewH).coerceIn(0f, 0.5f)
}

fun displayedVideoRect(mode: ResizeMode, videoW: Int, videoH: Int, viewW: Int, viewH: Int): FRect {
    if (videoW <= 0 || videoH <= 0 || viewW <= 0 || viewH <= 0) {
        return FRect(0f, 0f, viewW.toFloat(), viewH.toFloat())
    }
    val vw = viewW.toFloat()
    val vh = viewH.toFloat()

    val targetAspect = when (mode) {
        ResizeMode.R16_9 -> 16f / 9f
        ResizeMode.R4_3 -> 4f / 3f
        else -> vw / vh
    }
    val box = if (targetAspect <= vw / vh) {
        val h = vh
        val w = h * targetAspect
        FRect((vw - w) / 2f, 0f, (vw + w) / 2f, h)
    } else {
        val w = vw
        val h = w / targetAspect
        FRect(0f, (vh - h) / 2f, w, (vh + h) / 2f)
    }

    if (mode == ResizeMode.STRETCH) return box

    val videoAspect = videoW / videoH.toFloat()
    val boxAspect = box.width() / box.height()
    val cover = mode == ResizeMode.CROP
    val scaleToWidth = if (cover) videoAspect < boxAspect else videoAspect > boxAspect

    return if (scaleToWidth) {
        val w = box.width()
        val h = w / videoAspect
        val cy = (box.top + box.bottom) / 2f
        FRect(box.left, cy - h / 2f, box.left + w, cy + h / 2f)
    } else {
        val h = box.height()
        val w = h * videoAspect
        val cx = (box.left + box.right) / 2f
        FRect(cx - w / 2f, box.top, cx + w / 2f, box.bottom)
    }
}

fun subtitleBottomOffsetPx(
    mode: Int, manualFraction: Float, rect: FRect, viewW: Int, viewH: Int, subtitleHeightPx: Float,
): Float {
    if (viewH <= 0) return 0f
    val vh = viewH.toFloat()
    val barBelow = (vh - rect.bottom).coerceAtLeast(0f)
    val raw = when (mode) {
        0 -> manualFraction * vh
        2 -> barBelow + manualFraction * rect.height()
        else -> {
            val minBar = subtitleHeightPx + 0.02f * vh
            if (barBelow >= minBar) (barBelow - subtitleHeightPx) / 2f
            else barBelow + manualFraction * rect.height()
        }
    }
    return raw.coerceIn(0f, vh * 0.5f)
}
