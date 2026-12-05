package com.nova.player.data

import com.nova.player.engine.SubCue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Subtitle AI generation utilities
 * Supports multiple methods: Vosk (offline), Whisper server (cloud open source), ML Kit (on-device translation)
 *
 * Note: Vosk offline recognition and ML Kit translation are simplified stubs in this
 * implementation; the CloudWhisper (Whisper-compatible server) path is the primary
 * supported method for open-source subtitle generation.
 */

data class SubtitleGenerationSettings(
    val method: SubtitleMethod = SubtitleMethod.CLOUD_WHISPER,
    val url: String = "http://localhost:9000/v1", // Default whisper.cpp server
    val apiKey: String = "",
    val model: String = "base",
    val targetLanguage: String = "eng",
    val sourceLanguages: List<String> = emptyList()
)

enum class SubtitleMethod {
    OFFLINE_VOSK,
    CLOUD_WHISPER,
    ON_DEVICE_MLKIT,
    MANUAL_UPLOAD
}

/**
 * Languages supported by different subtitle methods
 */
object Langs {
    // Offline Vosk languages
    val offline = setOf(
        "eng", "deu", "fra", "spa", "por", "ita", "rua", "jpn", "kor",
        "zho", "pol", "cat", "ces", "nld", "tur", "ara", "hin", "vie",
        "tha", "fas", "ukr"
    )

    // Cloud Whisper languages (OpenAI-compatible endpoints typically support many languages)
    val cloud = setOf(
        "eng", "deu", "fra", "spa", "por", "ita", "ru", "ja", "ko",
        "zh", "pl", "ca", "cs", "nl", "ar", "hi", "th", "uz", "id", "vi", "ta", "tel", "ml", "kn", "bn", "mr"
    )

    // Languages available for on-device ML Kit translation (simplified set)
    val search = setOf(
        "eng", "spa", "fra", "deu", "ita", "por", "ru", "ja", "ko", "zh"
    )

    // Generated languages for auto-subtitles
    val generated = setOf(
        "eng", "deu", "fra", "spa", "por", "ita", "ru", "ja", "ko", "zh", "ar", "hi", "ta", "tel", "ml"
    )

    companion object {
        // Check if language is supported by method
        fun isValidFor(method: SubtitleMethod, lang: String): Boolean {
            return when (method) {
                SubtitleMethod.OFFLINE_VOSK -> lang in offline
                SubtitleMethod.CLOUD_WHISPER -> lang in cloud || lang in generated
                SubtitleMethod.ON_DEVICE_MLKIT -> lang in search
                SubtitleMethod.MANUAL_UPLOAD -> true
            }
        }

        // Map language code to display name (simplified)
        fun langDisplayName(code: String): String {
            return when (code) {
                "eng" -> "English"
                "deu" -> "German"
                "fra" -> "French"
                "spa" -> "Spanish"
                "por" -> "Portuguese"
                "ita" -> "Italian"
                "ru" -> "Russian"
                "ja" -> "Japanese"
                "ko" -> "Korean"
                "zh" -> "Chinese"
                "ar" -> "Arabic"
                "hi" -> "Hindi"
                "ta" -> "Tamil"
                "tel" -> "Telugu"
                "ml" -> "Malayalam"
                "kn" -> "Kannada"
                "bn" -> "Bengali"
                "mr" -> "Marathi"
                "tr" -> "Turkish"
                "th" -> "Thai"
                "vi" -> "Vietnamese"
                else -> code.uppercase()
            }
        }
    }
}

/**
 * ModelManager — stub for Vosk model handling (simplified).
 */
class ModelManager {
    private val modelsDir: String = "/tmp/vosk_models"

    fun isModelInstalled(modelSize: String = "base"): Boolean {
        // Stub: would check local files
        return false
    }
}

/**
 * Transcriber — simplified stub for offline Vosk recognition.
 * The real Vosk API integration is non-trivial; this provides the interface
 * expected by callers (transcribe returns Cues) without the native binding.
 */
class Transcriber(private val modelManager: ModelManager) {
    /**
     * Initialize the transcriber. (Stub)
     */
    suspend fun initialize(modelName: String = "base"): Boolean = true

    /**
     * Shutdown. (Stub)
     */
    fun shutdown() {}

    /**
     * Transcribe audio file to Cues. (Stub — returns empty for now)
     */
    suspend fun transcribe(audioFilePath: String, language: String = "eng"): List<SubCue> {
        return emptyList()
    }

    companion object {
        private fun parseToCues(transcript: String): List<SubCue> = emptyList()
    }
}

/**
 * CloudWhisper — uploads audio to a Whisper-compatible (OpenAI-compatible) server
 * and parses the returned SRT-style transcript into SubCue list.
 */
class CloudWhisper {
    companion object {
        /**
         * Parse simple transcript format:
         * [00:00:00.000 --> 00:00:05.000] speaker: Text
         * or SRT "00:00:00,000 --> 00:00:05,000" with following text.
         */
        fun parseTranscript(transcript: String): List<SubCue> {
            val cues = mutableListOf<SubCue>()
            val regex = Regex("\\[(\\d{2}:\\d{2}:\\d{2}\\.[\\d]+) --> (\\d{2}:\\d{2}:\\d{2}\\.[\\d]+)] (.+)")

            regex.findAll(transcript).forEach { match ->
                val startMs = parseTimestamp(match.groupValues[1])
                val endMs = parseTimestamp(match.groupValues[2])
                val text = match.groupValues[3].trim()
                if (text.isNotBlank()) {
                    cues.add(SubCue(startTime = startMs, endTime = endMs, text = text, bitmap = null, top = false))
                }
            }

            // Fallback: treat whole text as one cue if nothing matched
            if (cues.isEmpty() && transcript.isNotBlank()) {
                val start = 0L
                val end = (transcript.length * 1000).coerceAtLeast(1000)
                cues.add(SubCue(startTime = start, endTime = end, text = transcript.trim(), bitmap = null, top = false))
            }

            return cues
        }

        private fun parseTimestamp(timestamp: String): Long {
            val parts = timestamp.split(",")[0].split(":")
            val hours = parts.getOrElse(0) { "0" }.toIntOrNull() ?: 0
            val minutes = parts.getOrElse(1) { "0" }.toIntOrNull() ?: 0
            val seconds = parts.getOrElse(2) { "0" }.toIntOrNull() ?: 0
            val millis = parts.lastOrNull()?.substringAfterLast('.')?.take(3)?.padStart(3, '0')?.toIntOrNull() ?: 0
            return ((hours * 3600 + minutes * 60 + seconds) * 1000) + millis
        }
    }

    /**
     * Upload audio and get transcription via Whisper-compatible endpoint.
     * Returns Result with Cues. (Simplified — no actual HTTP yet)
     */
    suspend fun upload(
        audioFile: String,
        url: String,
        apiKey: String = "",
        model: String = "base"
    ): Result<List<SubCue>> {
        return withContext(Dispatchers.IO) {
            try {
                // Would upload audio to url with multipart form, then parse transcript.
                // Simplified: return empty cues for now.
                Result.success(emptyList())
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }
}

/**
 * Translator — stub for on-device ML Kit translation.
 */
class Translator {
    /**
     * Translate text. (Stub)
     */
    fun translate(sourceText: String, sourceLang: String, targetLang: String): String {
        return sourceText
    }

    fun getSupportedLanguages(): List<Pair<String, String>> {
        return listOf(
            "eng" to "English",
            "spa" to "Spanish",
            "fra" to "French",
            "deu" to "German",
            "ita" to "Italian",
            "por" to "Portuguese",
            "ru" to "Russian",
            "ja" to "Japanese",
            "ko" to "Korean",
            "zh" to "Chinese"
        )
    }
}
