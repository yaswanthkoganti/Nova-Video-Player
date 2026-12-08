package com.nova.player

import com.nova.player.data.*
import com.nova.player.engine.*
import org.junit.Assert.*
import org.junit.Test

class LogicTest {
    @Test fun srtRoundTrip() {
        val cues = listOf(Cue(1000, 2500, "Hello"), Cue(3_600_000, 3_601_000, "A\nB"))
        assertEquals(cues, parseSrt(toSrt(cues)))
    }

    @Test fun srtIgnoresGarbage() {
        assertTrue(parseSrt("not a subtitle").isEmpty())
    }

    @Test fun naturalOrder() {
        val sorted = listOf("Ep 10", "Ep 2", "ep 1").sortedWith(Natural)
        assertEquals(listOf("ep 1", "Ep 2", "Ep 10"), sorted)
    }

    @Test fun timeFormat() {
        assertEquals("01:05", fmtTime(65_000))
        assertEquals("1:01:05", fmtTime(3_665_000))
        assertEquals("00:00", fmtTime(-5))
    }

    @Test fun enhanceIdentity() {
        assertTrue(Enhance().isIdentity)
        assertTrue(EnhancePresets.drop(1).none { it.second.isIdentity })
    }

    @Test fun defaultPlayerOrientationIsLandscape() {
        assertEquals(1, Settings().orientation)
    }

    @Test fun upscaleUsesLandscapeDisplayBoundsForLandscapeVideo() {
        assertEquals(1920 to 1080, upscaleOutputDimensions(1280, 720, 1080, 2400, true))
    }

    @Test fun upscaleUsesPortraitDisplayBoundsForPortraitVideo() {
        assertEquals(1080 to 1920, upscaleOutputDimensions(720, 1280, 2400, 1080, true))
    }

    @Test fun upscaleNeverReducesVideoResolution() {
        assertEquals(1920 to 1080, upscaleOutputDimensions(1920, 1080, 1080, 2400, true))
        assertEquals(1280 to 720, upscaleOutputDimensions(1280, 720, 1080, 2400, false))
    }

    // ---------- SubtitleLayout: displayedVideoRect ----------

    @Test fun videoRectFitLetterboxesWideFilm() {
        val r = displayedVideoRect(ResizeMode.FIT, 2390, 1000, 1920, 1080)
        assertEquals(0f, r.left, 0.01f)
        assertEquals(1920f, r.right, 0.01f)
        assertTrue("top should be > 0 (letterbox bar)", r.top > 0f)
        assertEquals(1080f - r.top, r.bottom - 0f, 0.1f) // symmetric bars
    }

    @Test fun videoRectFitExactAspectFillsView() {
        val r = displayedVideoRect(ResizeMode.FIT, 1920, 1080, 1920, 1080)
        assertEquals(FRect(0f, 0f, 1920f, 1080f), r)
    }

    @Test fun videoRectFitPillarboxes4by3() {
        val r = displayedVideoRect(ResizeMode.FIT, 1440, 1080, 1920, 1080)
        assertEquals(0f, r.top, 0.01f)
        assertEquals(1080f, r.bottom, 0.01f)
        assertEquals(240f, r.left, 0.5f)
        assertEquals(1680f, r.right, 0.5f)
    }

    @Test fun videoRectCropCanOverflowView() {
        val r = displayedVideoRect(ResizeMode.CROP, 2390, 1000, 1920, 1080)
        assertTrue("CROP should overflow horizontally for an ultra-wide source", r.left < 0f && r.right > 1920f)
    }

    @Test fun videoRectStretchFillsViewExactly() {
        val r = displayedVideoRect(ResizeMode.STRETCH, 2390, 1000, 1920, 1080)
        assertEquals(FRect(0f, 0f, 1920f, 1080f), r)
    }

    @Test fun videoRectForced4by3BoxOnWideScreen() {
        val r = displayedVideoRect(ResizeMode.R4_3, 1920, 1080, 1920, 1080)
        assertEquals(240f, r.left, 0.5f)
        assertEquals(1680f, r.right, 0.5f)
        assertEquals(135f, r.top, 0.5f)
        assertEquals(945f, r.bottom, 0.5f)
    }

    @Test fun videoRectFallsBackToFullViewWhenSizeUnknown() {
        assertEquals(FRect(0f, 0f, 1920f, 1080f), displayedVideoRect(ResizeMode.FIT, 0, 0, 1920, 1080))
    }

    // ---------- SubtitleLayout: subtitleBottomOffsetPx ----------

    @Test fun manualModeIgnoresVideoRectCompletely() {
        val letterboxed = displayedVideoRect(ResizeMode.FIT, 2390, 1000, 1920, 1080)
        val fullscreen = FRect(0f, 0f, 1920f, 1080f)
        val a = subtitleBottomOffsetPx(0, 0.08f, letterboxed, 1920, 1080, 60f)
        val b = subtitleBottomOffsetPx(0, 0.08f, fullscreen, 1920, 1080, 60f)
        assertEquals(0.08f * 1080f, a, 0.01f)
        assertEquals(a, b, 0.001f) // manual must be independent of the video rectangle
    }

    @Test fun autoModeCentersInsideALargeLetterboxBar() {
        val rect = displayedVideoRect(ResizeMode.FIT, 2390, 1000, 1920, 1080)
        val barBelow = 1080f - rect.bottom
        val off = subtitleBottomOffsetPx(1, 0.08f, rect, 1920, 1080, 60f)
        assertEquals((barBelow - 60f) / 2f, off, 0.5f)
    }

    @Test fun autoModeFallsBackToVideoEdgeWhenNoBar() {
        val rect = FRect(0f, 0f, 1920f, 1080f) // no bar at all
        val off = subtitleBottomOffsetPx(1, 0.08f, rect, 1920, 1080, 60f)
        assertEquals(0.08f * 1080f, off, 0.01f)
    }

    @Test fun onPictureModeAnchorsToVideoBottomEdgeNotScreenBottom() {
        val rect = displayedVideoRect(ResizeMode.FIT, 2390, 1000, 1920, 1080)
        val barBelow = 1080f - rect.bottom
        val off = subtitleBottomOffsetPx(2, 0.08f, rect, 1920, 1080, 60f)
        assertEquals(barBelow + 0.08f * rect.height(), off, 0.5f)
        assertTrue("on-picture should sit above the bar, not centered in it", off > barBelow)
    }

    @Test fun offsetNeverExceedsHalfTheViewHeight() {
        val rect = FRect(0f, 0f, 1920f, 1080f)
        val off = subtitleBottomOffsetPx(0, 10f, rect, 1920, 1080, 60f) // absurd manual fraction
        assertEquals(540f, off, 0.01f)
    }
}
