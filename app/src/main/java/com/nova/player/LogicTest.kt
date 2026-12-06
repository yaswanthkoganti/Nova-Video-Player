package com.nova.player

import com.nova.player.data.*
import com.nova.player.engine.Enhance
import com.nova.player.engine.EnhancePresets
import com.nova.player.engine.fmtTime
import com.nova.player.engine.subtitleBottomFraction
import org.junit.Assert.*
import org.junit.Test

class LogicTest {
    @Test fun srtRoundTrip() {
        val cues = listOf(Cue(1000, 2500, "Hello"), Cue(3_600_000, 3_601_000, "A\nB"))
        assertEquals(cues, parseSrt(toSrt(cues)))
    }

    @Test fun srtIgnoresGarbage() { assertTrue(parseSrt("not a subtitle").isEmpty()) }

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

    @Test fun subtitlePositionFixedIgnoresVideo() {
        assertEquals(0.08f, subtitleBottomFraction(false, 0.08f, true, 2390, 1000, 1920, 1080), 1e-6f)
    }

    @Test fun subtitlePositionMovesIntoLetterboxBar() {
        val value = subtitleBottomFraction(true, 0.08f, true, 2390, 1000, 1920, 1080)
        assertTrue("was $value", value in 0.02f..0.04f)
    }

    @Test fun subtitlePositionRelativeToVideoEdgeWhenBarIsThin() {
        val value = subtitleBottomFraction(true, 0.08f, true, 2000, 1000, 1920, 1080)
        assertEquals(0.1356f, value, 0.001f)
    }

    @Test fun subtitlePositionNoBarCases() {
        assertEquals(0.08f, subtitleBottomFraction(true, 0.08f, true, 1920, 1080, 1920, 1080), 1e-6f)
        assertEquals(0.08f, subtitleBottomFraction(true, 0.08f, true, 1440, 1080, 1920, 1080), 1e-6f)
        assertEquals(0.08f, subtitleBottomFraction(true, 0.08f, false, 2390, 1000, 1920, 1080), 1e-6f)
        assertEquals(0f, subtitleBottomFraction(true, -1f, true, 0, 0, 1920, 1080), 1e-6f)
        assertEquals(0.45f, subtitleBottomFraction(false, 1f, true, 0, 0, 1920, 1080), 1e-6f)
    }

    @Test fun manualSubtitleOffsetShiftsAllCuesAndClampsAtZero() {
        val cues = listOf(Cue(500, 1000, "early"), Cue(2000, 2500, "later"))
        assertEquals(listOf(Cue(0, 500, "early"), Cue(1500, 2000, "later")), SubtitleTools.shift(cues, -500))
        assertEquals(listOf(Cue(1500, 2000, "early"), Cue(3000, 3500, "later")), SubtitleTools.shift(cues, 1000))
    }

    @Test fun whisperUrlAcceptsBaseOrEndpointAndDoesNotDuplicateV1() {
        assertEquals("https://host.example/v1/audio/transcriptions", SubtitleTools.transcriptionEndpoint("https://host.example/v1/"))
        assertEquals("https://host.example/v1/audio/transcriptions", SubtitleTools.transcriptionEndpoint("https://host.example/v1/audio/transcriptions"))
        assertEquals("https://host.example/api/v1/audio/transcriptions", SubtitleTools.transcriptionEndpoint("https://host.example/api"))
    }

    @Test fun whisperUrlRejectsInvalidSchemes() {
        try {
            SubtitleTools.transcriptionEndpoint("file:///tmp/server")
            fail("Expected invalid URL to be rejected")
        } catch (_: IllegalArgumentException) { }
    }

    @Test fun vlcSubtitlePositionIsBounded() {
        assertEquals(0, SubtitleTools.vlcSubtitlePosition(-1f))
        assertEquals(8, SubtitleTools.vlcSubtitlePosition(0.08f))
        assertEquals(45, SubtitleTools.vlcSubtitlePosition(1f))
    }
}
