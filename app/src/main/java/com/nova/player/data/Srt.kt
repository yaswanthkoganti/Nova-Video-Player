package com.nova.player.data

import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * SRT subtitle parsing and formatting
 */
data class Cue(
    val startTime: Long,      // in milliseconds
    val endTime: Long,        // in milliseconds
    val text: String          // The subtitle text
)

/**
 * Parse SRT file content into Cues
 */
fun parseSrt(content: String): List<Cue> {
    val cues = mutableListOf<Cue>()

    BufferedReader(InputStreamReader(content)).useLines { lines ->
        var index = 1
        var timestamp: Pair<String, String>? = null
        var currentText = StringBuilder()

        for (line in lines) {
            when {
                line.isBlank() -> {
                    if (timestamp != null && currentText.isNotBlank()) {
                        cues.add(Cue(
                            startTime = parseTimestamp(timestamp!!.first),
                            endTime = parseTimestamp(timestamp!!.second),
                            text = currentText.toString().trim()
                        ))
                        index++
                    }
                    timestamp = null
                    currentText.clear()
                }
                line.startsWith("-->") -> {
                    timestamp = splitTimestamp(line)
                    currentText.append(" ")
                }
                else -> {
                    currentText.append(line.trim())
                    currentText.append(" ")
                }
            }
        }

        // Process last cue if present
        if (timestamp != null && currentText.isNotBlank()) {
            cues.add(Cue(
                startTime = parseTimestamp(timestamp!!.first),
                endTime = parseTimestamp(timestamp!!.second),
                text = currentText.toString().trim()
            ))
        }
    }

    return cues
}

/**
 * Convert timestamp string "00:00:00,000" to milliseconds
 */
private fun parseTimestamp(timestamp: String): Long {
    val parts = timestamp.split(",").toTypedArray()
    val timeParts = parts[0].split(":").toTypedArray()
    val millisStr = parts.last()

    val hours = timeParts.getOrElse(0) { "0" }.toIntOrNull() ?: 0
    val minutes = timeParts.getOrElse(1) { "0" }.toIntOrNull() ?: 0
    val seconds = timeParts.getOrElse(2) { "0" }.toIntOrNull() ?: 0

    return ((hours * 3600 + minutes * 60 + seconds) * 1000) +
            millisStr.substringOrNull(0..2)?.toIntOrNull()?: 0L
}

/**
 * Split timestamp line into start and end timestamps
 */
private fun splitTimestamp(line: String): Pair<String, String> {
    val arrowIndex = line.indexOf("-->")
    val startEnd = line.substring(0, arrowIndex).trim()
    val end = line.substringAfter("-->").trim()

    return Pair(startEnd, end)
}

/**
 * Format milliseconds into SRT timestamp "00:00:00,000"
 */
fun formatTime(ms: Long): String {
    val totalSeconds = ms / 1000
    val hours = (totalSeconds / 3600).abs()
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    val millis = (ms % 1000).toString().padStart(3, '0')

    return String.format("%02d:%02d:%02d,%s", hours, minutes, seconds, millis)
}

/**
 * Generate SRT content from a list of Cues
 */
fun cuesToSrt(cues: List<Cue>): String {
    return buildString {
        for ((index, cue) in cues.withIndex()) {
            append((index + 1).toString())
            append("\n")
            append(formatTime(cue.startTime))
            append(" --> ")
            append(formatTime(cue.endTime))
            append("\n")
            cue.text.lines().forEach {
                append(it)
                append("\n")
            }
            append("\n")
        }
    }
}
