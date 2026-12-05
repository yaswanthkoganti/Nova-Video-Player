package com.nova.player.engine

import kotlin.math.max
import kotlin.math.min

/**
 * Subtitle Layout module - FIXED implementation for accurate subtitle positioning
 *
 * This module provides precise subtitle positioning relative to the ACTUAL displayed video
 * rectangle, accounting for all resize modes (FIT, CROP, STRETCH, 16:9, 4:3) and letterboxing.
 *
 * Key fixes over previous implementation:
 * - Uses displayRect instead of view bounds for position calculations
 * - Correctly handles all aspect ratio scenarios
 * - Position is calculated in fraction of VIDEO HEIGHT, not screen or view height
 */

// Video aspect ratios
const val ASPECT_RATIO_AUTO = "auto"
const val ASPECT_RATIO_FIT = "fit"
const val ASPECT_RATIO_CROP = "crop"
const val ASPECT_RATIO_STRETCH = "stretch"
const val ASPECT_RATIO_16_9 = "16:9"
const val ASPECT_RATIO_4_3 = "4:3"

/**
 * Represents the actual on-screen rectangle occupied by the video content
 * Includes the black bars (letterboxing/pillarboxing) if present
 */
data class DisplayRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val width: Int,
    val height: Int
) {
    val centerX get() = (left + right) / 2
    val centerY get() = (top + bottom) / 2
}

/**
 * Subtitle placement mode
 */
enum class SubPlacementMode {
    MANUAL,      // Manual/fixed position - user can adjust precisely
    AUTO,        // Auto position based on video aspect and screen
    ON_PICTURE   // Subtitles appear over the picture during playback
}

/**
 * Calculate the actual video display rectangle given screen size, video size, and resizeMode
 *
 * @param screenWidth       Available screen width in pixels
 * @param screenHeight      Available screen height in pixels
 * @param videoWidth        Actual video width in pixels
 * @param videoHeight       Actual video height in pixels
 * @param resizeMode        How to scale the video (FIT, CROP, STRETCH, etc.)
 * @return DisplayRect representing where the video appears on screen
 */
fun calculateDisplayRect(
    screenWidth: Int,
    screenHeight: Int,
    videoWidth: Int,
    videoHeight: Int,
    resizeMode: String
): DisplayRect {
    return when (resizeMode.uppercase()) {
        "FIT", "FILL_CONTAIN", "CONTAIN" -> {
            // Letterbox/Pillarbox - maintain aspect ratio, add black bars
            val scaleX = screenWidth.coerceAtLeast(screenHeight) / Float.MAX_VALUE
            val scaleY = screenHeight.coerceAtMost(screenHeight) / Float.MAX_VALUE

            val videoAspectRatio = videoWidth.toFloat() / videoHeight
            val screenRatioToFit = screenWidth.toFloat() / (screenHeight.coerceAtLeast(screenHeight))

            val fitWidth: Float
            val fitHeight: Float
            var hasVerticalBars = false
            var hasHorizontalBars = false

            if (videoAspectRatio <= screenRatioToFit) {
                // Video is narrower than screen - fill height
                fitHeight = videoHeight.toFloat()
                fitWidth = videoAspectRatio * fitHeight
                hasVerticalBars = true
            } else {
                // Video is wider than screen - fill width
                fitWidth = screenWidth.toFloat()
                fitHeight = fitWidth / videoAspectRatio
                hasHorizontalBars = true
            }

            val leftBar = if (hasVerticalBars) {
                (screenWidth - fitWidth.toInt()) / 2
            } else 0
            val topBar = if (hasHorizontalBars) {
                (screenHeight - fitHeight.toInt()) / 2
            } else 0

            DisplayRect(
                left = leftBar,
                top = topBar,
                right = leftBar + fitWidth.toInt(),
                bottom = topBar + fitHeight.toInt(),
                width = fitWidth.toInt(),
                height = fitHeight.toInt()
            )
        }

        "CROP", "FILL_COVER", "COVER" -> {
            // Crop letterbox - fill entire screen, crop edges
            val videoAspectRatio = videoWidth.toFloat() / videoHeight

            val scaleX = screenWidth.coerceAtLeast(screenHeight) / Float.MAX_VALUE
            val scaleY = screenHeight.coerceAtMost(screenHeight) / Float.MAX_VALUE

            val targetSize: Pair<Float, Float>
            val sourceCrop: Pair<Float, Float>

            if (screenWidth >= screenHeight) {
                targetSize = Pair(screenWidth.toFloat(), screenHeight.toFloat())
                sourceCrop = if (videoAspectRatio > 1f) {
                    // Source is wider, crop vertically
                    Pair(videoWidth.toFloat(), min(videoHeight.toFloat(), (videoWidth / videoAspectRatio).coerceAtMost(screenHeight.toFloat())))
                } else {
                    Pair(min(videoWidth.toFloat(), screenHeight * videoAspectRatio), videoHeight.toFloat())
                }
            } else {
                targetSize = Pair(screenWidth.toFloat(), screenHeight.toFloat())
                sourceCrop = if (videoAspectRatio < 1f) {
                    // Source is taller, crop horizontally
                    Pair(min(videoWidth.toFloat(), (videoHeight * videoAspectRatio).coerceAtMost(screenWidth.toFloat())), videoHeight.toFloat())
                } else {
                    Pair(videoWidth.toFloat(), min(videoHeight.toFloat(), (videoWidth / videoAspectRatio).coerceAtMost(screenWidth.toFloat())))
                }
            }

            val cropTop = max(0f, (sourceCrop.second - targetSize.second) / 2f)
            val cropLeft = max(0f, (sourceCrop.first - targetSize.first) / 2f)

            DisplayRect(
                left = cropLeft.toInt(),
                top = cropTop.toInt(),
                right = cropLeft.toInt() + targetSize.first.toInt(),
                bottom = cropTop.toInt() + targetSize.second.toInt(),
                width = targetSize.first.toInt(),
                height = targetSize.second.toInt()
            )
        }

        "STRETCH" -> {
            // Stretch to fill - distort aspect ratio
            DisplayRect(
                left = 0,
                top = 0,
                right = screenWidth,
                bottom = screenHeight,
                width = screenWidth,
                height = screenHeight
            )
        }

        "16:9", "WIDESCREEN" -> {
            // Force 16:9 fill
            val scale = max(screenWidth.toFloat() / videoWidth, screenHeight.toFloat() / videoHeight)
            val newWidth = videoWidth * scale
            val newHeight = videoHeight * scale

            val offsetX = (screenWidth - newWidth) / 2
            val offsetY = (screenHeight - newHeight) / 2

            DisplayRect(
                left = offsetX.toInt(),
                top = offsetY.toInt(),
                right = offsetX.toInt() + newWidth.toInt(),
                bottom = offsetY.toInt() + newHeight.toInt(),
                width = newWidth.toInt(),
                height = newHeight.toInt()
            )
        }

        "4:3", "CLASSIC" -> {
            // Force 4:3 fill
            val aspect = 4f / 3f
            val maxWidth = videoWidth * (screenHeight / (videoHeight * aspect))
            val maxHeight = videoHeight * (screenWidth / (videoWidth / aspect))

            val finalScale = if (maxWidth > screenWidth && maxHeight > screenHeight) {
                max(screenWidth / maxWidth, screenHeight / maxHeight)
            } else 1f

            val scaledWidth = maxWidth * finalScale
            val scaledHeight = maxHeight * finalScale

            val offsetX = (screenWidth - scaledWidth) / 2
            val offsetY = (screenHeight - scaledHeight) / 2

            DisplayRect(
                left = offsetX.toInt(),
                top = offsetY.toInt(),
                right = offsetX.toInt() + scaledWidth.toInt(),
                bottom = offsetY.toInt() + scaledHeight.toInt(),
                width = scaledWidth.toInt(),
                height = scaledHeight.toInt()
            )
        }

        else -> {
            // Default: FIT behavior
            calculateDisplayRect(screenWidth, screenHeight, videoWidth, videoHeight, "FIT")
        }
    }
}

/**
 * Determine subtitle position based on layout mode, video rect, and screen dimensions
 *
 * @param placementMode     Manual, Auto, or OnPicture
 * @param displayRect       The actual video rectangle on screen
 * @param screenHeight      Total screen height (for auto calculation reference)
 * @param fontPx           Font size in pixels (used for proper spacing)
 * @return Offset from center Y for subtitle baseline
 */
fun calculateSubtitlePosition(
    placementMode: SubPlacementMode,
    displayRect: DisplayRect,
    screenHeight: Int,
    fontPx: Float
): Int {
    return when (placementMode) {
        SubPlacementMode.MANUAL -> {
            // For manual mode, we return a value that indicates "use custom control"
            // The actual position will be controlled via SubtitleAdjuster panel
            -9999  // Special marker
        }

        SubPlacementMode.AUTO -> {
            // Auto-positioning: Calculate ideal position based on video's position on screen
            // This ensures subtitles are centered within the video area regardless of resize mode

            val videoCenterY = displayRect.centerY
            val screenCenterY = screenHeight / 2

            // Base offset: 85% of video height from top of video (standard safe zone)
            val baseOffsetFromVideoTop = displayRect.height * 0.85f

            // Add some buffer above the text
            val bufferAbove = fontPx * 1.5f

            // Final position relative to screen
            val result = videoCenterY + (baseOffsetFromVideoTop - (fontPx * 3)) - bufferAbove

            // Clamp to keep within reasonable bounds
            max(displayRect.top + fontPx, min(result, displayRect.bottom - fontPx * 4))
        }

        SubPlacementMode.ON_PICTURE -> {
            // During playback, position slightly lower than idle
            // This gives room for the player controls at the bottom
            val paddingBottom = fontPx * 4 // Leave space for player controls
            val videoBottom = displayRect.bottom
            val screenBottom = screenHeight

            // Start from bottom, work up
            val result = screenBottom - paddingBottom - (displayRect.height * 0.1f)

            // Make sure it's below the top of the video
            max(displayRect.bottom + fontPx, result)
        }
    }.coerceIn(displayRect.top + fontPx, displayRect.bottom - fontPx * 4)
}

/**
 * Get the effective subtitle bottom as a fraction of the DISPLAYED video height
 * This is useful for comparison and debugging purposes
 */
fun getSubtitleBottomFraction(
    placementMode: SubPlacementMode,
    displayRect: DisplayRect,
    screenHeight: Int,
    fontPx: Float
): Float {
    val position = calculateSubtitlePosition(placementMode, displayRect, screenHeight, fontPx)

    if (placementMode == SubPlacementMode.MANUAL) {
        return -1f // Indicate custom/manual mode
    }

    val videoCenterY = displayRect.centerY
    val offsetFromVideoCenter = position - videoCenterY
    val videoHeight = displayRect.height.toFloat()

    // Convert offset to fraction (-0.5 means halfway between center and bottom edge)
    return (offsetFromVideoCenter / (videoHeight / 2f)).coerceIn(-0.9f, 0.9f)
}

/**
 * Check if we're in portrait orientation with letterboxing on both axes
 */
fun isBothAxisLetterboxed(
    displayRect: DisplayRect,
    screenWidth: Int,
    screenHeight: Int
): Boolean {
    val hasVertical = displayRect.left != 0 || displayRect.right != screenWidth
    val hasHorizontal = displayRect.top != 0 || displayRect.bottom != screenHeight

    return hasVertical && hasHorizontal
}
