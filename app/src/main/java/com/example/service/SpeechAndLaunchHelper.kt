package com.example.service

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

private const val TAG = "SpeechLaunchHelper"

object SpeechAndLaunchHelper {
    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    fun speak(context: Context, text: String, localeTag: String = "id-ID") {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val appContext = context.applicationContext
        if (tts == null) {
            tts = TextToSpeech(appContext) { status ->
                isTtsReady = (status == TextToSpeech.SUCCESS)
                if (isTtsReady) {
                    performSpeak(clean, localeTag)
                }
            }
        } else if (isTtsReady) {
            performSpeak(clean, localeTag)
        }
    }

    private fun performSpeak(text: String, localeTag: String) {
        val engine = tts ?: return
        val locale = Locale.forLanguageTag(localeTag.ifBlank { "id-ID" })
        val result = engine.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.forLanguageTag("id-ID"))
        }
        engine.speak(text.take(400), TextToSpeech.QUEUE_FLUSH, null, "hx_tts_${System.currentTimeMillis()}")
    }

    fun stopSpeech() {
        runCatching { tts?.stop() }
    }

    fun shutdownSpeech() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        isTtsReady = false
    }

    fun launchAppByKeyword(context: Context, keyword: String): Boolean {
        val q = keyword.lowercase().trim()
        val packageCandidates = when {
            q == "wa" || "whatsapp" in q -> listOf("com.whatsapp", "com.whatsapp.w4b")
            "telegram" in q || q == "tele" -> listOf("org.telegram.messenger")
            "instagram" in q || q == "ig" -> listOf("com.instagram.android")
            "tiktok" in q -> listOf("com.zhiliaoapp.musically")
            "youtube" in q || q == "yt" -> listOf("com.google.android.youtube")
            "chrome" in q -> listOf("com.android.chrome")
            "pengaturan" in q || "settings" in q -> {
                return runCatching {
                    context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }.isSuccess
            }
            "kamera" in q || "camera" in q -> {
                return runCatching {
                    context.startActivity(
                        Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }.isSuccess
            }
            else -> emptyList()
        }

        val pm = context.packageManager
        for (pkg in packageCandidates) {
            val intent = pm.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return runCatching { context.startActivity(intent) }.isSuccess
            }
        }

        // Dynamic search across visible launcher apps
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = runCatching { pm.queryIntentActivities(mainIntent, 0) }.getOrDefault(emptyList())
        val match = apps.firstOrNull {
            val label = it.loadLabel(pm).toString().lowercase()
            label.contains(q)
        }
        if (match != null) {
            val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return runCatching { context.startActivity(launch) }.isSuccess
            }
        }
        return false
    }

    fun openExternalUrl(context: Context, url: String): Boolean {
        val safeUrl = url.trim().let { if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it" }
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }.isSuccess
    }

    fun enqueueDownload(context: Context, rawUrl: String): Result<Long> = runCatching {
        val clean = rawUrl.trim()
        require(clean.startsWith("https://") || clean.startsWith("http://")) {
            "URL harus diawali https:// atau http://"
        }
        val uri = Uri.parse(clean)
        val fileName = uri.lastPathSegment?.takeIf { it.isNotBlank() }?.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            ?: "hxkipaflox_${System.currentTimeMillis()}"
        val request = DownloadManager.Request(uri).apply {
            setTitle("HXKIPAFLO-X: $fileName")
            setDescription("Mengunduh file via AIO Downloader")
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            setAllowedOverMetered(true)
        }
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        dm.enqueue(request)
    }

    private val DANGER_KEYWORDS = listOf(
        "kode otp", "jangan berikan kode", "transfer sekarang", "slot gacor",
        "judi online", "pinjol", "menang undian", "klik tautan ini", "blokir rekening",
        "verifikasi password", "masukkan pin", "phishing", "scam", "apk mod ilegal"
    )

    fun detectScreenRisk(text: String): String? {
        val lower = text.lowercase()
        val hit = DANGER_KEYWORDS.firstOrNull { it in lower } ?: return null
        return "Terdeteksi potensi berbahaya: \"$hit\""
    }

    fun isMessageUnsafeForAutoReply(text: String): Boolean {
        val lower = text.lowercase()
        val blocked = listOf(
            "otp", "pin", "password", "kata sandi", "transfer", "rekening",
            "uang", "bayar", "hutang", "ktp", "nik", "ancaman", "bunuh",
            "polisi", "kecelakaan", "darurat", "judi", "slot", "link", "http"
        )
        return blocked.any { it in lower }
    }

    fun parseAiBrowserAction(aiText: String): Pair<String?, String?> {
        val urlMatch = Regex("\\[OPEN_URL:(https?://[^\\]\\s]+)]").find(aiText)
        if (urlMatch != null) return urlMatch.groupValues[1] to null
        val searchMatch = Regex("\\[BROWSER_SEARCH:([^\\]]+)]").find(aiText)
        if (searchMatch != null) return null to searchMatch.groupValues[1].trim()
        return null to null
    }

    fun isAccessibilityEnabled(context: Context): Boolean {
        val expected = "${context.packageName}/${HxAccessibilityService::class.java.canonicalName}"
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    fun openAccessibilitySettings(context: Context) {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { Log.e(TAG, "Failed to open accessibility settings", it) }
    }
}
