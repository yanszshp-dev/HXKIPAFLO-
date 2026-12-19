package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "HxAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand",
    "resource exhausted", "resource_exhausted",
    "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class TranslationResult(
    val detectedLanguage: String,
    val translatedText: String,
    val pronunciation: String, // Cara baca yang mudah diucapkan
    val speechLocale: String
)

data class AssistantDecision(
    val action: String, // open_app, open_url, toggle_auto_translate, toggle_stealth, toggle_screen_guard, toggle_auto_reply, open_tool, reply_text
    val target: String,
    val responseText: String
)

data class SafeReplyDecision(
    val isSafe: Boolean,
    val riskReason: String,
    val suggestedReply: String
)

object HxAiService {
    private val codingSystemInstruction = content {
        text(
            """
            Kamu adalah HXKIPAFLO-X Code AI, engineer Android, Flutter, React Native, Web, dan CI/CD GitHub Actions berbahasa Indonesia.
            Tugas utamamu:
            1. Menulis kode bersih, lengkap, siap pakai (Kotlin/Compose, Dart/Flutter, JS/TS React Native, HTML/CSS/JS, Bash, YAML).
            2. Membantu build APK Flutter, Android Native, dan React Native menggunakan GitHub Actions YAML yang valid.
            3. Jika pengguna meminta membuka website/pencarian/dokumentasi, sisipkan tag aksi di baris akhir:
               [OPEN_URL:https://contoh.com] atau [BROWSER_SEARCH:kata kunci]
               agar aplikasi dapat langsung membuka Browser Mengambang.
            4. Jawab ringkas, teknis, terstruktur, dan gunakan blok kode ```bahasa ... ```.
            """.trimIndent()
        )
    }

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: Boolean = false,
        responseSchemaObj: Schema? = null,
        maxTokens: Int? = null
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig { thinkingLevel = level }
            if (responseSchemaObj != null) {
                responseMimeType = "application/json"
                responseSchema = responseSchemaObj
            }
            if (maxTokens != null) maxOutputTokens = maxTokens
        },
        systemInstruction = if (systemInstructionText) codingSystemInstruction else null
    )

    private val primaryCodingModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemInstructionText = true)
    }
    private val fallbackCodingModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemInstructionText = true)
    }

    private val primaryGeneralModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }
    private val fallbackGeneralModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val translateSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "detectedLanguage" to Schema.string(description = "Nama bahasa asal"),
                "translatedText" to Schema.string(description = "Hasil terjemahan akurat"),
                "pronunciation" to Schema.string(description = "Cara baca fonetik ramah telinga Indonesia untuk teks asli/terjemahan"),
                "speechLocale" to Schema.string(description = "Kode bahasa BCP-47 untuk TTS seperti id-ID, en-US, ja-JP, ar-SA, ko-KR")
            )
        )
    }

    private val primaryTranslateModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, responseSchemaObj = translateSchema, maxTokens = 2048)
    }
    private val fallbackTranslateModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, responseSchemaObj = translateSchema, maxTokens = 2048)
    }

    private val assistantSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "action" to Schema.enumeration(
                    values = listOf(
                        "open_app", "open_url", "toggle_auto_translate", "toggle_stealth",
                        "toggle_screen_guard", "toggle_auto_reply", "open_tool", "reply_text"
                    ),
                    description = "Aksi yang harus dijalankan aplikasi"
                ),
                "target" to Schema.string(description = "Nama aplikasi/URL/tool/on/off atau kosong"),
                "responseText" to Schema.string(description = "Balasan singkat bahasa Indonesia untuk pengguna")
            )
        )
    }

    private val primaryAssistantModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, responseSchemaObj = assistantSchema, maxTokens = 1024)
    }
    private val fallbackAssistantModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, responseSchemaObj = assistantSchema, maxTokens = 1024)
    }

    private val safeReplySchema by lazy {
        Schema.obj(
            properties = mapOf(
                "isSafe" to Schema.boolean(description = "false jika pesan meminta OTP, password, transfer, phishing, judi, ancaman, atau berbahaya"),
                "riskReason" to Schema.string(description = "Alasan singkat jika tidak aman, kosong jika aman"),
                "suggestedReply" to Schema.string(description = "Balasan sopan dan singkat jika aman, kosong jika tidak aman")
            )
        )
    }

    private val primarySafeReplyModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, responseSchemaObj = safeReplySchema, maxTokens = 1024)
    }
    private val fallbackSafeReplyModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, responseSchemaObj = safeReplySchema, maxTokens = 1024)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; trying fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; trying fallback", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun streamCodingReply(
        historyPairs: List<Pair<String, String>>,
        userPrompt: String
    ): Flow<String> = flow {
        val chatHistory = historyPairs.takeLast(12).map { (sender, text) ->
            content(if (sender == "user") "user" else "model") { text(text) }
        }
        var emittedAny = false
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val chat = primaryCodingModel.startChat(history = chatHistory)
                val acc = StringBuilder()
                chat.sendMessageStream(userPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        emittedAny = true
                        acc.append(delta)
                        emit(acc.toString())
                    }
                }
            }
            if (!emittedAny) {
                Log.w(TAG, "Primary coding stream returned empty text; falling back")
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Coding stream primary timed out; falling back", e)
            } else {
                throw e
            }
        } catch (e: Exception) {
            if (!isTransientFailure(e) || emittedAny) throw e
            Log.w(TAG, "Coding stream primary transient failure; falling back", e)
        }

        if (!emittedAny) {
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = fallbackCodingModel.startChat(history = chatHistory)
                val acc = StringBuilder()
                chat.sendMessageStream(userPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        emittedAny = true
                        acc.append(delta)
                        emit(acc.toString())
                    }
                }
            }
        }
    }

    suspend fun askGeneralText(prompt: String): String =
        runWithFallback(primaryGeneralModel, fallbackGeneralModel) { model ->
            model.generateContent(prompt).text.orEmpty()
        }

    suspend fun translateWithPronunciation(text: String, targetLang: String): TranslationResult {
        val prompt = """
            Terjemahkan teks berikut ke $targetLang.
            Sertakan juga "pronunciation" yaitu cara baca fonetik yang mudah diucapkan oleh orang Indonesia untuk hasil terjemahannya (atau teks asingnya jika mengandung aksara non-Latin seperti Jepang/Arab/Korea/Mandarin).
            Teks:
            $text
        """.trimIndent()
        val raw = runWithFallback(primaryTranslateModel, fallbackTranslateModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
        val json = JSONObject(raw)
        return TranslationResult(
            detectedLanguage = json.optString("detectedLanguage", "Auto"),
            translatedText = json.optString("translatedText", text),
            pronunciation = json.optString("pronunciation", ""),
            speechLocale = json.optString("speechLocale", "id-ID")
        )
    }

    suspend fun analyzeCroppedBitmap(bitmap: Bitmap, mode: String, targetLang: String): String {
        val promptText = if (mode == "text") {
            "Baca seluruh teks pada gambar hasil crop ini (OCR), lalu terjemahkan ke $targetLang beserta CARA BACA (pronunciation) yang mudah diucapkan. Format rapi: [Teks Asli], [Terjemahan], [Cara Baca]."
        } else {
            "Analisis gambar hasil crop ini secara ringkas dan jelas dalam Bahasa Indonesia. Jika berisi kode, UI, soal, atau error, berikan solusi langsung."
        }
        val prompt = content {
            image(bitmap)
            text(promptText)
        }
        return runWithFallback(primaryGeneralModel, fallbackGeneralModel) { model ->
            model.generateContent(prompt).text.orEmpty()
        }
    }

    suspend fun routeAssistantCommand(command: String): AssistantDecision {
        val prompt = """
            Klasifikasikan perintah pengguna HXKIPAFLO-X berikut:
            "$command"
            Aturan target:
            - open_app: "whatsapp", "telegram", "instagram", "tiktok", "youtube", "chrome", "settings", "camera", "calculator" atau nama app.
            - open_url: URL lengkap diawali https://
            - toggle_auto_translate / toggle_stealth / toggle_screen_guard / toggle_auto_reply: "on" atau "off"
            - open_tool: "browser", "calculator", "notes", "ai", "translate", "crop_text", "crop_image", "downloader"
            - reply_text: jika hanya pertanyaan umum/ngobrol.
        """.trimIndent()
        val raw = runWithFallback(primaryAssistantModel, fallbackAssistantModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { buf.append(it.text.orEmpty()) }
            buf.toString()
        }
        val json = JSONObject(raw)
        return AssistantDecision(
            action = json.optString("action", "reply_text"),
            target = json.optString("target", ""),
            responseText = json.optString("responseText", "Siap.")
        )
    }

    suspend fun evaluateSafeReply(sender: String, incomingMessage: String): SafeReplyDecision {
        val prompt = """
            Evaluasi apakah pesan chat berikut AMAN untuk dibalas otomatis.
            WAJIB isSafe=false jika mengandung: permintaan OTP/PIN/password/kode verifikasi, transfer/uang/pinjol/judi, link mencurigakan, ancaman/pemerasan, kata kasar ekstrem, atau urusan pribadi/darurat penting.
            Pengirim: $sender
            Pesan: $incomingMessage
        """.trimIndent()
        val raw = runWithFallback(primarySafeReplyModel, fallbackSafeReplyModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { buf.append(it.text.orEmpty()) }
            buf.toString()
        }
        val json = JSONObject(raw)
        return SafeReplyDecision(
            isSafe = json.optBoolean("isSafe", false),
            riskReason = json.optString("riskReason", ""),
            suggestedReply = json.optString("suggestedReply", "")
        )
    }
}
