package com.example.service

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.example.ai.HxAiService
import com.example.data.HxRepository
import com.example.data.PrefsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class FloatingOverlayTools(
    private val context: Context,
    private val wm: WindowManager,
    private val scope: CoroutineScope,
    private val prefs: PrefsManager,
    private val repo: HxRepository
) {
    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        context.resources.displayMetrics
    ).toInt()

    private fun glassBg(
        fillHex: Int = Color.argb(230, 10, 16, 28),
        strokeHex: Int = Color.argb(110, 0, 229, 255),
        radiusDp: Int = 20
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(radiusDp).toFloat()
        setColor(fillHex)
        setStroke(dp(1), strokeHex)
    }

    private fun chipBtn(label: String, accent: Boolean = false, onClick: () -> Unit): Button =
        Button(context).apply {
            text = label
            isAllCaps = false
            textSize = 11.5f
            setTextColor(if (accent) Color.parseColor("#041018") else Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(if (accent) Color.parseColor("#00E5FF") else Color.argb(55, 255, 255, 255))
                setStroke(dp(1), if (accent) Color.parseColor("#00E5FF") else Color.argb(75, 255, 255, 255))
            }
            setPadding(dp(10), dp(6), dp(10), dp(6))
            minHeight = dp(40)
            minimumHeight = dp(40)
            setOnClickListener { onClick() }
        }

    private fun buildWindow(
        title: String,
        widthDp: Int = 310,
        heightDp: Int = WindowManager.LayoutParams.WRAP_CONTENT,
        focusable: Boolean = true,
        onClose: (View) -> Unit
    ): Pair<LinearLayout, WindowManager.LayoutParams> {
        val flags = if (focusable) {
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        }
        val params = WindowManager.LayoutParams(
            dp(widthDp),
            if (heightDp == WindowManager.LayoutParams.WRAP_CONTENT) WindowManager.LayoutParams.WRAP_CONTENT else dp(heightDp),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(90)
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = glassBg()
            setPadding(dp(12), dp(10), dp(12), dp(12))
            elevation = dp(12).toFloat()
        }

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, 0, dp(8))
        }
        val titleView = TextView(context).apply {
            text = title
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#00E5FF"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = TextView(context).apply {
            text = "✕"
            textSize = 15f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = glassBg(Color.argb(60, 255, 255, 255), Color.argb(100, 255, 255, 255), 14)
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            setOnClickListener { onClose(root) }
        }
        header.addView(titleView)
        header.addView(closeBtn)
        root.addView(header)

        // Allow dragging floating window via its header
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        header.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = ev.rawX
                    touchY = ev.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (ev.rawX - touchX).toInt()
                    params.y = startY + (ev.rawY - touchY).toInt()
                    runCatching { wm.updateViewLayout(root, params) }
                    true
                }
                else -> false
            }
        }
        return root to params
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun createBrowserOverlay(initialUrl: String, onClose: (View) -> Unit): Pair<View, WindowManager.LayoutParams> {
        val (root, params) = buildWindow("Browser Mengambang", widthDp = 330, heightDp = 420, onClose = onClose)
        val urlInput = EditText(context).apply {
            setText(initialUrl)
            hint = "https://..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.argb(140, 255, 255, 255))
            textSize = 12f
            isSingleLine = true
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            background = glassBg(Color.argb(80, 0, 0, 0), Color.argb(90, 255, 255, 255), 10)
            setPadding(dp(8), dp(6), dp(8), dp(6))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val webView = WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    if (!url.isNullOrBlank()) {
                        urlInput.setText(url)
                        prefs.setLastBrowserUrl(url)
                    }
                }
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { topMargin = dp(8) }
        }
        val safeStart = initialUrl.trim().let {
            if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
        }
        webView.loadUrl(safeStart)

        val navRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val goBtn = chipBtn("Go", accent = true) {
            val raw = urlInput.text.toString().trim()
            val target = when {
                raw.startsWith("http://") || raw.startsWith("https://") -> raw
                "." in raw && " " !in raw -> "https://$raw"
                else -> "https://www.google.com/search?q=${android.net.Uri.encode(raw)}"
            }
            webView.loadUrl(target)
        }
        navRow.addView(urlInput)
        navRow.addView(goBtn)

        val controlRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(6), 0, 0)
            addView(chipBtn("◀") { if (webView.canGoBack()) webView.goBack() }, LinearLayout.LayoutParams(0, dp(36), 1f))
            addView(chipBtn("↻") { webView.reload() }, LinearLayout.LayoutParams(0, dp(36), 1f).apply { marginStart = dp(6) })
            addView(chipBtn("AI Ringkas") {
                val url = webView.url ?: urlInput.text.toString()
                scope.launch {
                    runCatching { HxAiService.askGeneralText("Jelaskan fungsi atau ringkas topik dari URL ini dalam 2 kalimat: $url") }
                        .onSuccess { Toast.makeText(context, it.take(180), Toast.LENGTH_LONG).show() }
                }
            }, LinearLayout.LayoutParams(0, dp(36), 1.6f).apply { marginStart = dp(6) })
        }

        root.addView(navRow)
        root.addView(webView)
        root.addView(controlRow)
        return root to params
    }

    fun createCalculatorOverlay(onClose: (View) -> Unit): Pair<View, WindowManager.LayoutParams> {
        val (root, params) = buildWindow("Kalkulator Mengambang", widthDp = 250, focusable = false, onClose = onClose)
        var expr = ""
        val display = TextView(context).apply {
            text = "0"
            textSize = 24f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.WHITE)
            gravity = Gravity.END
            background = glassBg(Color.argb(120, 0, 0, 0), Color.argb(80, 255, 255, 255), 12)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(8)
            }
        }
        root.addView(display)

        fun evalSimple(input: String): String {
            val cleaned = input.replace("×", "*").replace("÷", "/")
            return runCatching {
                val tokens = Regex("(\\d+\\.?\\d*|[+\\-*/%])").findAll(cleaned).map { it.value }.toMutableList()
                if (tokens.isEmpty()) return "0"
                var acc = tokens[0].toDouble()
                var i = 1
                while (i + 1 < tokens.size) {
                    val op = tokens[i]
                    val rhs = tokens[i + 1].toDouble()
                    acc = when (op) {
                        "+" -> acc + rhs
                        "-" -> acc - rhs
                        "*" -> acc * rhs
                        "/" -> if (rhs == 0.0) Double.NaN else acc / rhs
                        "%" -> acc * (rhs / 100.0)
                        else -> acc
                    }
                    i += 2
                }
                if (acc.isNaN() || acc.isInfinite()) "Error"
                else if (acc % 1.0 == 0.0) acc.toLong().toString()
                else "%.4f".format(acc).trimEnd('0').trimEnd('.')
            }.getOrDefault("Error")
        }

        val keys = listOf(
            "C", "⌫", "%", "÷",
            "7", "8", "9", "×",
            "4", "5", "6", "-",
            "1", "2", "3", "+",
            "0", ".", "00", "="
        )
        val grid = GridLayout(context).apply {
            columnCount = 4
            rowCount = 5
        }
        keys.forEach { key ->
            val isAccent = key == "="
            val btn = chipBtn(key, accent = isAccent) {
                when (key) {
                    "C" -> { expr = ""; display.text = "0" }
                    "⌫" -> { expr = expr.dropLast(1); display.text = expr.ifEmpty { "0" } }
                    "=" -> { expr = evalSimple(expr); display.text = expr }
                    else -> { expr += key; display.text = expr }
                }
            }
            val lp = GridLayout.LayoutParams().apply {
                width = dp(52)
                height = dp(44)
                setMargins(dp(2), dp(2), dp(2), dp(2))
            }
            grid.addView(btn, lp)
        }
        root.addView(grid)
        return root to params
    }

    fun createNotesOverlay(onClose: (View) -> Unit): Pair<View, WindowManager.LayoutParams> {
        val (root, params) = buildWindow("Catatan Mengambang", widthDp = 290, heightDp = 330, onClose = onClose)
        val titleInput = EditText(context).apply {
            hint = "Judul catatan..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.argb(140, 255, 255, 255))
            textSize = 12.5f
            isSingleLine = true
            background = glassBg(Color.argb(80, 0, 0, 0), Color.argb(80, 255, 255, 255), 10)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        val contentInput = EditText(context).apply {
            hint = "Tulis catatan cepat..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.argb(140, 255, 255, 255))
            textSize = 12f
            minLines = 4
            gravity = Gravity.TOP
            background = glassBg(Color.argb(80, 0, 0, 0), Color.argb(80, 255, 255, 255), 10)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = dp(6)
            }
        }
        val listPreview = TextView(context).apply {
            text = "Memuat catatan tersimpan..."
            textSize = 11f
            setTextColor(Color.argb(200, 210, 230, 255))
            setPadding(dp(2), dp(6), dp(2), dp(4))
        }
        fun refreshPreview() {
            scope.launch {
                val notes = repo.getAllNotes().take(3)
                listPreview.text = if (notes.isEmpty()) "Belum ada catatan."
                else notes.joinToString("\n") { "• ${it.title}: ${it.content.take(40)}" }
            }
        }
        refreshPreview()

        val saveBtn = chipBtn("Simpan Catatan", accent = true) {
            val content = contentInput.text.toString().trim()
            if (content.isNotEmpty()) {
                scope.launch {
                    repo.saveNote(title = titleInput.text.toString(), content = content)
                    titleInput.setText("")
                    contentInput.setText("")
                    refreshPreview()
                    Toast.makeText(context, "Catatan tersimpan", Toast.LENGTH_SHORT).show()
                }
            }
        }
        root.addView(titleInput)
        root.addView(contentInput)
        root.addView(saveBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40)).apply { topMargin = dp(6) })
        root.addView(listPreview)
        return root to params
    }

    fun createAiOverlay(onClose: (View) -> Unit): Pair<View, WindowManager.LayoutParams> {
        val (root, params) = buildWindow("AI Coding Mengambang", widthDp = 310, heightDp = 380, onClose = onClose)
        val output = TextView(context).apply {
            text = "Tanya kode, debug, atau perintah asisten..."
            textSize = 12f
            setTextColor(Color.WHITE)
            setTextIsSelectable(true)
        }
        val scroll = ScrollView(context).apply {
            background = glassBg(Color.argb(100, 0, 0, 0), Color.argb(80, 255, 255, 255), 12)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            addView(output)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                bottomMargin = dp(8)
            }
        }
        val input = EditText(context).apply {
            hint = "Ketik prompt AI..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.argb(140, 255, 255, 255))
            textSize = 12f
            background = glassBg(Color.argb(90, 0, 0, 0), Color.argb(90, 255, 255, 255), 10)
            setPadding(dp(8), dp(6), dp(8), dp(6))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val sendBtn = chipBtn("Kirim", accent = true) {
            val prompt = input.text.toString().trim()
            if (prompt.isEmpty()) return@chipBtn
            input.setText("")
            output.text = "Menulis jawaban..."
            scope.launch {
                runCatching {
                    HxAiService.streamCodingReply(emptyList(), prompt).collect { partial ->
                        output.text = partial
                        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
                    }
                }.onFailure { err ->
                    output.text = "Gagal: ${err.localizedMessage ?: "Periksa koneksi & Firebase AI"}"
                }
            }
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(input)
            addView(sendBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(40)).apply { marginStart = dp(6) })
        }
        val copyBtn = chipBtn("Salin Jawaban") {
            copyText(output.text.toString())
        }
        root.addView(scroll)
        root.addView(row)
        root.addView(copyBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(36)).apply { topMargin = dp(6) })
        return root to params
    }

    fun createTranslateOverlay(onClose: (View) -> Unit): Pair<View, WindowManager.LayoutParams> {
        val (root, params) = buildWindow("Translate + Cara Baca", widthDp = 310, heightDp = 340, onClose = onClose)
        val input = EditText(context).apply {
            hint = "Masukkan teks untuk diterjemahkan..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.argb(140, 255, 255, 255))
            textSize = 12f
            minLines = 2
            background = glassBg(Color.argb(90, 0, 0, 0), Color.argb(90, 255, 255, 255), 10)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        val resultView = TextView(context).apply {
            text = "Hasil terjemahan & cara baca akan tampil di sini."
            textSize = 12f
            setTextColor(Color.WHITE)
            setTextIsSelectable(true)
        }
        var lastSpoken = ""
        var lastLocale = "id-ID"
        val scroll = ScrollView(context).apply {
            background = glassBg(Color.argb(100, 0, 0, 0), Color.argb(80, 255, 255, 255), 12)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            addView(resultView)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = dp(8)
                bottomMargin = dp(8)
            }
        }
        val btnRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val translateBtn = chipBtn("Terjemahkan", accent = true) {
            val txt = input.text.toString().trim()
            if (txt.isEmpty()) return@chipBtn
            resultView.text = "Menerjemahkan..."
            scope.launch {
                val targetLang = prefs.floatingSettings.value.translateTargetLang
                runCatching { HxAiService.translateWithPronunciation(txt, targetLang) }
                    .onSuccess { res ->
                        lastSpoken = res.translatedText
                        lastLocale = res.speechLocale
                        resultView.text = "🌐 ${res.detectedLanguage} → $targetLang\n\n${res.translatedText}\n\n🗣 Cara baca:\n${res.pronunciation}"
                        if (prefs.floatingSettings.value.autoSpeakTranslate) {
                            SpeechAndLaunchHelper.speak(context, res.translatedText, res.speechLocale)
                        }
                    }
                    .onFailure { resultView.text = "Error: ${it.localizedMessage}" }
            }
        }
        val speakBtn = chipBtn("🔊 Bacakan") {
            if (lastSpoken.isNotBlank()) SpeechAndLaunchHelper.speak(context, lastSpoken, lastLocale)
        }
        btnRow.addView(translateBtn, LinearLayout.LayoutParams(0, dp(40), 1.4f))
        btnRow.addView(speakBtn, LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginStart = dp(6) })

        root.addView(input)
        root.addView(scroll)
        root.addView(btnRow)
        return root to params
    }

    fun createDownloaderOverlay(onClose: (View) -> Unit): Pair<View, WindowManager.LayoutParams> {
        val (root, params) = buildWindow("AIO Downloader", widthDp = 300, onClose = onClose)
        val input = EditText(context).apply {
            hint = "Tempel URL media / file (https://...)"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.argb(140, 255, 255, 255))
            textSize = 12f
            isSingleLine = true
            background = glassBg(Color.argb(90, 0, 0, 0), Color.argb(90, 255, 255, 255), 10)
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        val status = TextView(context).apply {
            text = "Mendukung unduhan langsung file, gambar, audio, video & dokumen ke folder Downloads."
            textSize = 11f
            setTextColor(Color.argb(210, 210, 230, 255))
            setPadding(0, dp(8), 0, dp(8))
        }
        val btn = chipBtn("Download Sekarang", accent = true) {
            val url = input.text.toString().trim()
            val res = SpeechAndLaunchHelper.enqueueDownload(context, url)
            res.onSuccess {
                status.text = "✅ Unduhan dimulai (#$it) di folder Downloads."
                Toast.makeText(context, "Unduhan dimulai", Toast.LENGTH_SHORT).show()
            }.onFailure {
                status.text = "⚠ ${it.localizedMessage}"
            }
        }
        root.addView(input)
        root.addView(status)
        root.addView(btn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42)))
        return root to params
    }

    fun createCropOverlay(
        mode: String,
        onCancel: (View) -> Unit,
        onSelected: (View, Rect) -> Unit
    ): Pair<View, WindowManager.LayoutParams> {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        val view = object : View(context) {
            private var startX = 0f
            private var startY = 0f
            private var endX = 0f
            private var endY = 0f
            private var dragging = false
            private val dimPaint = Paint().apply { color = Color.argb(120, 0, 0, 0) }
            private val boxPaint = Paint().apply {
                color = Color.parseColor("#00E5FF")
                style = Paint.Style.STROKE
                strokeWidth = dp(2).toFloat()
            }
            private val textPaint = Paint().apply {
                color = Color.WHITE
                textSize = dp(14).toFloat()
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
                typeface = Typeface.DEFAULT_BOLD
            }

            override fun onDraw(canvas: Canvas) {
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), dimPaint)
                canvas.drawText(
                    if (mode == "text") "Seret area layar untuk Crop TEXT & Translate" else "Seret area layar untuk Crop IMAGE & Analisis",
                    width / 2f,
                    dp(76).toFloat(),
                    textPaint
                )
                if (dragging) {
                    val rect = Rect(
                        minOf(startX, endX).toInt(),
                        minOf(startY, endY).toInt(),
                        maxOf(startX, endX).toInt(),
                        maxOf(startY, endY).toInt()
                    )
                    canvas.drawRect(rect, boxPaint)
                }
            }

            override fun onTouchEvent(event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = event.rawX
                        startY = event.rawY
                        endX = startX
                        endY = startY
                        dragging = true
                        invalidate()
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        endX = event.rawX
                        endY = event.rawY
                        invalidate()
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        dragging = false
                        val rect = Rect(
                            minOf(startX, endX).toInt(),
                            minOf(startY, endY).toInt(),
                            maxOf(startX, endX).toInt(),
                            maxOf(startY, endY).toInt()
                        )
                        if (rect.width() > dp(24) && rect.height() > dp(24)) {
                            onSelected(this, rect)
                        } else {
                            onCancel(this)
                        }
                        return true
                    }
                }
                return super.onTouchEvent(event)
            }
        }
        return view to params
    }

    fun createResultOverlay(
        title: String,
        body: String,
        bitmapPreview: Bitmap? = null,
        onClose: (View) -> Unit
    ): Pair<View, WindowManager.LayoutParams> {
        val (root, params) = buildWindow(title, widthDp = 315, heightDp = 360, focusable = false, onClose = onClose)
        val textView = TextView(context).apply {
            text = body
            textSize = 12f
            setTextColor(Color.WHITE)
            setTextIsSelectable(true)
        }
        val scroll = ScrollView(context).apply {
            background = glassBg(Color.argb(100, 0, 0, 0), Color.argb(80, 255, 255, 255), 12)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            addView(textView)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val actions = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
            addView(chipBtn("Salin") { copyText(body) }, LinearLayout.LayoutParams(0, dp(38), 1f))
            addView(chipBtn("🔊 Bacakan", accent = true) {
                SpeechAndLaunchHelper.speak(context, body, "id-ID")
            }, LinearLayout.LayoutParams(0, dp(38), 1.3f).apply { marginStart = dp(6) })
        }
        root.addView(scroll)
        root.addView(actions)
        if (bitmapPreview != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Keep overlay compact; preview handled inside app if needed
        }
        return root to params
    }

    private fun copyText(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("HXKIPAFLO-X", text))
        Toast.makeText(context, "Disalin ke clipboard", Toast.LENGTH_SHORT).show()
    }
}
