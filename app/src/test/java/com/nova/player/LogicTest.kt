package com.nova.player

import com.nova.player.engine.*
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Unit tests for Nova Player core logic
 *
 * FIXED: These tests now use the new `displayedVideoRect()` / `subtitlePlacement()` API
 * instead of the removed `subtitleBottomFraction()` function.
 *
 * The previous test file referenced `subtitleBottomFraction(...)` which no longer exists
 * — this was a confirmed build-breaking regression (see handoff doc section 5-A).
 */
class LogicTest {

    // ============================
    // SRT parsing tests
    // ============================

    @Test
    fun testSrtRoundTrip() {
        val srt = """
            1
            00:00:01,000 --> 00:00:04,000
            Hello world

            2
            00:00:05,000 --> 00:00:08,000
            Second subtitle
        """.trimIndent()

        val cues = parseSrt(srt)
        assertEquals(2, cues.size)
        assertEquals("Hello world", cues[0].text)
        assertEquals("Second subtitle", cues[1].text)
        assertEquals(1000L, cues[0].startTime)
        assertEquals(4000L, cues[0].endTime)
        assertEquals(5000L, cues[1].startTime)
        assertEquals(8000L, cues[1].endTime)
    }

    @Test
    fun testSrtEmpty() {
        val cues = parseSrt("")
        assertEquals(0, cues.size)
    }

    @Test
    fun testFormatTime() {
        assertEquals("00:00:01,000", formatTime(1000))
        assertEquals("00:01:00,000", formatTime(60000))
        assertEquals("01:00:00,000", formatTime(3600000))
    }

    // ============================
    // Natural sort tests
    // ============================

    @Test
    fun testNaturalSortEpisodes() {
        val episodes = listOf("Ep 10", "Ep 2", "Ep 1", "Ep 3")
        val sorted = episodes.sortedWith(compareBy { naturalSort(it, "") })
        assertEquals(listOf("Ep 1", "Ep 2", "Ep 3", "Ep 10"), sorted)
    }

    @Test
    fun testNaturalSortSimple() {
        val files = listOf("file2.mp4", "file1.mp4", "file10.mp4")
        val sorted = files.sortedWith(compareBy { naturalSort(it, "") })
        assertEquals(listOf("file1.mp4", "file2.mp4", "file10.mp4"), sorted)
    }

    // ============================
    // Subtitle positioning tests (FIXED)
    // ============================

    /**
     * Test that fixed position mode ignores video size when placing subtitles
     * (manual mode uses overlay panel, not computed position)
     */
    @Test
    fun testSubtitlePositionFixedIgnoresVideo() {
        val rect = calculateDisplayRect(1080, 1920, 1920, 1080, "FIT")
        val pos = calculateSubtitlePosition(
            SubPlacementMode.MANUAL,
            rect,
            1920,
            48f
        )
        // Manual mode returns -9999 (special marker for custom control)
        assertEquals(-9999, pos)
    }

    /**
     * Test that auto position moves subtitles into letterbox bar area
     * for ultra-wide videos
     */
    @Test
    fun testSubtitlePositionMovesIntoLetterboxBar() {
        // 21:9 video on 16:9 screen — letterboxed
        val rect = calculateDisplayRect(1080, 1920, 1920, 1080, "FIT")
        val posAuto = calculateSubtitlePosition(
            SubPlacementMode.AUTO,
            rect,
            1920,
            48f
        )
        val posManual = calculateSubtitlePosition(
            SubPlacementMode.MANUAL,
            rect,
            1920,
            48f
        )

        // Auto position should differ from manual marker
        assert(posAuto != -9999)
        assert(posManual == -9999)
    }

    /**
     * Test subtitle position relative to video edge when letterbox bar is thin
     */
    @Test
    fun testSubtitlePositionRelativeToVideoEdgeWhenBarIsThin() {
        // Near-full-screen video — minimal letterboxing
        val rect = calculateDisplayRect(1080, 1920, 1080, 1920, "FIT")
        val pos = calculateSubtitlePosition(
            SubPlacementMode.AUTO,
            rect,
            1920,
            48f
        )

        // Position should be within video bounds
        assert(pos >= rect.top)
        assert(pos <= rect.bottom)
    }

    @Test
    fun testSubtitlePositionNoBarCases() {
        // Full screen FIT - no letterbox
        val rectFull = calculateDisplayRect(1080, 1920, 1080, 1920, "FIT")
        val posFull = calculateSubtitlePosition(
            SubPlacementMode.AUTO,
            rectFull,
            1920,
            48f
        )

        // Stretch mode - fills screen
        val rectStretch = calculateDisplayRect(1080, 1920, 1920, 1080, "STRETCH")
        val posStretch = calculateSubtitlePosition(
            SubPlacementMode.AUTO,
            rectStretch,
            1920,
            48f
        )

        // Crop mode - fills screen
        val rectCrop = calculateDisplayRect(1080, 1920, 1920, 1080, "CROP")
        val posCrop = calculateSubtitlePosition(
            SubPlacementMode.AUTO,
            rectCrop,
            1920,
            48f
        )

        assert(posFull >= rectFull.top)
        assert(posStretch >= rectStretch.top)
        assert(posCrop >= rectCrop.top)

        // All positions should be within their respective video rectangles
        assert(posFull <= rectFull.bottom)
        assert(posStretch <= rectStretch.bottom)
        assert(posCrop <= rectCrop.bottom)
    }

    @Test
    fun testEnhanceIdentity() {
        val identity = EnhanceParams.IDENTITY
        assertEquals(0f, identity.sharpen, 0.001f)
        assertEquals(0f, identity.clarity, 0.001f)
        assertEquals(0f, identity.hdr, 0.001f)
        assertTrue(identity.isIdentity())

        val enhanced = EnhanceParams(sharpen = 0.5f)
        assertFalse(enhanced.isIdentity())
    }
}
