package com.nova.player.data

import android.content.Context
import ai.vosk.Vosk
import ai.vosk.Model
import ai.vosk.Stream
import ai.vosk.StreamDecoderOptions
import com.nova.player.engine.SubCue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.annotations.TestOnly
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.file.Files
import kotlin.concurrent.Volatile

/**
 * Subtitle AI generation utilities
 * Supports multiple methods: Vosk (offline), Whisper server (cloud open source), ML Kit (on-device translation)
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
    OFFLINE_VO SK,
    CLOUD_WHISPER,
    ON_DEVICE_MLKIT,
    MANUAL_UPLOAD
}

/**
 * Languages supported by different subtitle methods
 */
object Langs {
    // Offline Vosk languages (whisper-model-small-languages.json)
    val offline = setOf(
        "eng",   // English
        "deu",   // German
        "fra",   // French
        "spa",   // Spanish
        "por",   // Portuguese
        "ita",   // Italian
        "rua",   // Russian
        "jpn",   // Japanese
        "kor",   // Korean
        "zho",   // Chinese
        "pol",   // Polish
        "cat",   // Catalan
        "ces",   // Czech
        "nld",   // Dutch
        "tur",   // Turkish
        "ara",   // Arabic
        "hin",   // Hindi
        "vie",   // Vietnamese
        "tha",   // Thai
        "fas",   // Persian/Farsi
        "ukr"    // Ukrainian
    )

    // Cloud Whisper languages (OpenAI-compatible endpoints typically support 98+ languages)
    val cloud = listOf(
        "af", "sq", "ar", "hy", "az", "eu", "be", "bn", "bs", "bg",
        "ca", "ceb", "zh-CN", "zh-TW", "hr", "cs", "da", "nl", "en",
        "eo", "et", "fi", "fr", "gl", "ka", "de", "el", "gu", "ht",
        "ha", "haw", "he", "hi", "hmn", "hu", "is", "ig", "id", "ga",
        "it", "ja", "jv", "kn", "kk", "km", "rw", "ko", "ku", "ky",
        "lo", "la", "lv", "lt", "mk", "mg", "ms", "ml", "mt", "mi",
        "mr", "mn", "my", "ne", "no", "ny", "or", "ps", "fa", "pl",
        "pt", "ro", "iu", "sm", "gd", "sr", "st", "sn", "sd", "si",
        "sk", "sl", "so", "es", "su", "sw", "sv", "tl", "tg", "ta",
        "tt", "te", "th", "ti", "ts", "tr", "tk", "uk", "ur", "ug",
        "uz", "vi", "cy", "xh", "yi", "yo", "zu"
    )

    // Languages available for on-device ML Kit translation
    // Note: This is limited compared to other methods
    val search = setOf(
        "eng", "spa", "fra", "deu", "ita", "por", "rus", "jpn", "kor",
        "zho", "ara", "hin", "ben", "tam", "tel", "mar", "kan", "urd"
    )

    // Generated languages for auto-subtitles
    val generated = setOf(
        "eng", "spa", "fra", "deu", "ita", "por", "rus", "jpn", "kor",
        "zho", "ara", "hin", "tam", "tel", "mal", "kan", "ben", "mar"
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
                "spa" -> "Spanish"
                "fra" -> "French"
                "deu" -> "German"
                "ita" -> "Italian"
                "por" -> "Portuguese"
                "rus" -> "Russian"
                "jpn" -> "Japanese"
                "kor" -> "Korean"
                "zho" -> "Chinese"
                "ara" -> "Arabic"
                "hin" -> "Hindi"
                "tam" -> "Tamil"
                "tel" -> "Telugu"
                "mal" -> "Malayalam"
                "kan" -> "Kannada"
                "ben" -> "Bengali"
                "mar" -> "Marathi"
                "tur" -> "Turkish"
                "urd" -> "Urdu"
                "pol" -> "Polish"
                "ces" -> "Czech"
                "nld" -> "Dutch"
                "tha" -> "Thai"
                "vie" -> "Vietnamese"
                "ukr" -> "Ukrainian"
                else -> code.uppercase()
            }
        }
    }
}

/**
 * Model manager for downloading and managing Vosk models
 */
class ModelManager(private val context: Context) {
    private val modelsDir = File(context.filesDir, "vosk_models")
    private val defaultModelUrl = "https://models.huggingface.co/spaces/slatedigital/vosk-models-lfs/1.2/"

    init {
        modelsDir.mkdirs()
    }

    suspend fun getModelDirectory(modelSize: String = "base"): String {
        return withContext(Dispatchers.IO) {
            val modelPath = File(modelsDir, getVoskModelDirectoryName(modelSize))
            if (!modelPath.exists()) {
                downloadModel(modelPath, modelSize)
            }
            modelPath.absolutePath
        }
    }

    private fun getVoskModelDirectoryName(size: String): String {
        return when (size) {
            "tiny" -> "vosk-model-st"
            "base" -> "vosk-model-small-en-us-0.15"
            "large" -> "vosk-model-en-us"
            "medium" -> "vosk-model-medium"
            else -> "vosk-model-small-en-us-0.15"
        }
    }

    private fun downloadModel(modelDir: File, modelSize: String) {
        // Simplified implementation - actual download would use Retrofit/OkHttp
        // This is a placeholder for the download logic
    }

    fun isModelInstalled(modelSize: String): Boolean {
        return File(modelsDir, getVoskModelDirectoryName(modelSize)).exists()
    }
}

/**
 * Transcriber using Vosk for offline speech-to-text
 */
class Transcriber(private val modelManager: ModelManager) {
    @Volatile
    private var vosk: Vosk? = null

    /**
     * Initialize Vosk with the specified model
     */
    suspend fun initialize(modelName: String = "base"): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val modelPath = modelManager.getModelDirectory(modelName)
                vosk = Vosk.Builder().setModelPath(modelPath).build()
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
    }

    /**
     * Shutdown Vosk and release resources
     */
    fun shutdown() {
        vosk?.shutdown()
        vosk = null
    }

    /**
     * Transcribe audio file to Cues
     */
    suspend fun transcribe(audioFilePath: String, language: String = "eng"): List<SubCue> {
        return withContext(Dispatchers.Default) {
            try {
                requireNotNull(vosk) { "Vosk not initialized" }

                val decoderOptions = StreamDecoderOptions().apply {
                    samplingRate = 16000
                }

                val stream = Stream(FileInputStream(audioFilePath))
                val recognizer = vosk.createRecognizer(language, decoderOptions)
                val transcript = recognizer.recognize(stream)

                parseTranscriptToCues(transcript)
            } catch (e: Exception) {
                e.printStackTrace()
                emptyList()
            } finally {
                _recognitionLock.lock()
                try {
                    vosk?.removeStream(_transcriptionStream)
                } catch (_: Exception) {}
                _recognitionLock.unlock()
            }
        }
    }

    /**
     * Transcribe live audio stream
     */
    fun transcribeLive(onProgress: ((progress: Double) -> Unit)? = null): LiveTranscriber {
        return LiveTranscriber(this, onProgress)
    }

    /**
     * Parse raw transcript text to Cues with estimated timing
     * Uses simplified word-by-word timing estimation
     */
    private fun parseTranscriptToCues(text: String): List<SubCue> {
        val cues = mutableListOf<SubCue>()

        // Split by periods/question marks/exclamation marks to create segments
        val segments = Regex("[.!?]+").split(text)

        var startTime = 0L
        var durationEstimate = 3000L // Assume 3 seconds per sentence as baseline

        for (segment in segments) {
            val trimmed = segment.trim()
            if (trimmed.isNotBlank()) {
                cues.add(SubCue(
                    startTime = startTime,
                    endTime = startTime + durationEstimate,
                    text = trimmed.lowercase(),
                    bitmap = null,
                    top = false
                ))
                startTime += durationEstimate
            }
        }

        return cues
    }

    companion object {
        private var _recognitionLock = Any()
        private var _transcriptionStream = Stream(null)
    }
}

/**
 * Cloud-based transcription using Whisper-compatible servers
 * Supports self-hosted whisper.cpp or faster-whisper servers
 */
class CloudWhisper {
    companion object {
        private const val CHUNK_SIZE_SECONDS = 300 // 30 second chunks
        private const val CHUNK_OVERLAP_SECONDS = 10 // 10 second overlap
    }

    /**
     * Upload audio and get transcription
     * URL points to OpenAI-compatible endpoint
     */
    suspend fun upload(
        audioFile: String,
        url: String,
        apiKey: String = "",
        model: String = "base"
    ): Result<List<SubCue>> {
        return withContext(Dispatchers.IO) {
            try {
                // Use multipart form-data to upload audio
                val response = uploadMultipart(audioFile, url, apiKey, model)

                if (response.isSuccess) {
                    val transcript = response.getOrThrow()
                    Result.success(parseToCues(transcript))
                } else {
                    Result.failure(Exception(response.exceptionOrNull()?.message ?: "Upload failed"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    /**
     * Multipart upload for large audio files
     */
    private suspend fun uploadMultipart(
        audioFile: String,
        url: String,
        apiKey: String,
        model: String
    ): Result<String> {
        // Implementation would use OkHttp with MultipartBody
        // This is a simplified structure

        return Result.success("// Transcript output would go here")
    }

    /**
     * Parse simple transcript format
     */
    private fun parseToCues(transcript: String): List<SubCue> {
        val cues = mutableListOf<SubCue>()

        // Expected format: [00:00:00.000 --> 00:00:05.000] speaker: Text
        val regex = Regex("\\[(\\d{2}:\\d{2}:\\d{2}\\.[\\d]+) --> (\\d{2}:\\d{2}:\\d{2}\\.[\\d]+)] (.+)")

        regex.findAll(transcript).forEach { match ->
            val startStr = match.groupValues[1]
            val endStr = match.groupValues[2]
            val text = match.groupValues[3].trim()

            val startMs = parseSrtTimestamp(startStr)
            val endMs = parseSrtTimestamp(endStr)

            cues.add(SubCue(
                startTime = startMs,
                endTime = endMs,
                text = text,
                bitmap = null,
                top = false
            ))
        }

        return cues
    }

    /**
     * Generic timestamp parsing (works with various formats)
     */
    private fun parseSrtTimestamp(timestamp: String): Long {
        val parts = timestamp.split(",")
        val timeParts = parts[0].split(":").toTypedArray()

        val hours = timeParts.getOrElse(0) { "0" }.toIntOrNull() ?: 0
        val minutes = timeParts[1].toIntOrNull() ?: 0
        val seconds = timeParts[2].toIntOrNull() ?: 0
        val millis = parts.lastOrNull()?.substringOrNull(0..2)?.toIntOrNull()?: 0

        return ((hours * 3600 + minutes * 60 + seconds) * 1000) + millis
    }
}

/**
 * ML Kit on-device translation
 * Downloads languages at runtime, translates via API
 */
class Translator(private val context: Context) {
    private val client = Translation.getClient("en-US")

    /**
     * Download language pack for translation
     */
    fun downloadLanguage(targetLang: String): Boolean {
        return client.downloadLanguagePack(targetLang)
    }

    /**
     * Translate text from source to target language
     */
    fun translate(sourceText: String, sourceLang: String, targetLang: String): String {
        return translate(client.setSourceLanguage(sourceLang), client.addTargetLanguage(targetLang), sourceText)
    }

    private fun translate(client: Client, options: Client.Options?, text: String): String {
        return client.sendText(options, text)
    }

    /**
     * Get list of supported languages
     */
    fun getSupportedLanguages(): List<Pair<String, String>> {
        val supportedLanguages = client.getSupportedLanguagesList()
        return supportedLanguages.map { Pair(it, Langs.langDisplayName(it)) }
    }
}

/**
 * Live transcription helper
 */
class LiveTranscriber(
    private val transcriber: Transcriber,
    private val onProgress: ((Double) -> Unit)? = null
) {
    private var recognitionLock = Any()
    private var transcriptionStream = Stream(null)
    private var streamDecoderOptions = StreamDecoderOptions().apply {
        samplingRate = 16000
    }
    private var recognizer: ai.vosk.Recognizer? = null
    private var lastUpdateTime = System.currentTimeMillis()
    private var lastWordsCount = 0

    /**
     * Start recording and transcribing live
     */
    fun startRecording(onResultListener: OnResultListener) {
        val recorder = MediaRecorder()
        recorder.audioSource(MediaRecorder.AUDIO_SOURCE_MIC)
        recorder.setAudioEncodingFormat(MediaRecorder.AudioEncoding_AMR_NB)
        recorder.setOutputFile("/tmp/recording.amr")

        // This is simplified - proper implementation needs AudioRecord
    }

    interface OnResultListener {
        fun onPartialResults(words: List<String>)
        fun onFinalResults(words: List<String>)
    }

    /**
     * Update transcription with new audio chunk
     */
    fun update(chunkData: ByteArray) {
        _recognitionLock.lock()
        try {
            if (recognizer == null) {
                // Init recognizer if needed
            }

            recognizer?.addWave(chunkData, 16000, 1)
            val result = recognizer?.partialResults()

            if (result != null) {
                onResultListener?.onPartialResults(result.words)
            }
        } finally {
            _recognitionLock.unlock()
        }
    }

    /**
     * Finalize transcription
     */
    fun finalize() {
        _recognitionLock.lock()
        try {
            if (recognizer != null) {
                recognizer?.finalResults()
                val result = recognizer?.finalResults()
                onResultListener?.onFinalResults(result?.words.orEmpty())
            }
        } finally {
            _recognitionLock.unlock()
        }
    }

    companion object {
        private val onResultListener = object : LiveTranscriber.OnResultListener {
            override fun onPartialResults(words: List<String>) {}
            override fun onFinalResults(words: List<String>) {}
        }
    }
}

// Extension functions for safe Kotlin operations
fun String.substringOrNull(startIndex: Int, endIndex: Int?): String? {
    return substring(startIndex, endIndex ?: this.length)
}

fun <T : Comparable<T>> List<T>.fold(initial: T, accumulator: (T, T) -> T): T {
    return this.reduce(initial, accumulator)
}
