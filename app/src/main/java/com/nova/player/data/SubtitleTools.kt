package com.nova.player.data

/**
 * Pure helpers shared by subtitle import, timing controls and Whisper-compatible services.
 * These intentionally do not depend on Android so they can be exercised in local JVM tests.
 */
object SubtitleTools {
    /** Shift every cue by [offsetMs], clamping starts at zero while preserving positive durations. */
    fun shift(cues: List<Cue>, offsetMs: Long): List<Cue> = cues.map { cue ->
        val start = (cue.startMs + offsetMs).coerceAtLeast(0L)
        val end = (cue.endMs + offsetMs).coerceAtLeast(start + 1L)
        cue.copy(startMs = start, endMs = end)
    }

    /** Normalize a configured OpenAI-compatible base URL to the API root. */
    fun transcriptionEndpoint(configuredUrl: String): String {
        val trimmed = configuredUrl.trim().trimEnd('/')
        require(trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
            "Whisper server URL must start with http:// or https://"
        }
        val suffixes = listOf("/audio/transcriptions", "/audio/translations", "/v1")
        val root = suffixes.firstOrNull { trimmed.endsWith(it, ignoreCase = true) }
            ?.let { trimmed.dropLast(it.length).trimEnd('/') } ?: trimmed
        require(root.isNotBlank()) { "Whisper server URL is empty" }
        return "$root/v1/audio/transcriptions"
    }

    /** Map a normalized subtitle height (distance from bottom) to VLC's 0..100 scale. */
    fun vlcSubtitlePosition(bottomFraction: Float): Int =
        (bottomFraction.coerceIn(0f, 0.45f) * 100f).toInt().coerceIn(0, 45)
}
