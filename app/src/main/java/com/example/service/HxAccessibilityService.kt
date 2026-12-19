package com.example.service

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.Log
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.example.ai.HxAiService
import com.example.data.AppDatabase
import com.example.data.HxRepository
import com.example.data.PrefsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val TAG = "HxAccessibilitySvc"

class HxAccessibilityService : AccessibilityService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var wm: WindowManager
    private lateinit var prefs: PrefsManager
    private lateinit var repo: HxRepository
    private lateinit var tools: FloatingOverlayTools

    private var bubbleView: TextView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var panelView: LinearLayout? = null
    private var subtitleView: TextView? = null
    private val activeWindows = mutableListOf<View>()

    private var lastTranslateTime = 0L
    private var lastSeenText = ""
    private var lastGuardTime = 0L
    private var lastNotifHash = 0

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = PrefsManager(applicationContext)
        val db = AppDatabase.getInstance(applicationContext)
        repo = HxRepository(applicationContext, db.appDao(), prefs)
        tools = FloatingOverlayTools(applicationContext, wm, serviceScope, prefs, repo)

        FloatingStateBus.setServiceConnected(true)
        createFloatingBubble()

        serviceScope.launch {
            FloatingStateBus.commandFlow.collect { cmd ->
                if (cmd != null) {
                    FloatingStateBus.clearCommand()
                    handleExternalCommand(cmd)
                }
            }
        }
        serviceScope.launch {
            prefs.floatingSettings.collect { settings ->
                updateBubbleAppearance(settings.stealthMode)
                if (!settings.autoTranslate) {
                    removeSubtitlePill()
                }
            }
        }
        Log.d(TAG, "HxAccessibilityService connected.")
    }

    private fun dp(v: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        v.toFloat(),
        resources.displayMetrics
    ).toInt()

    private fun handleExternalCommand(cmd: FloatingCommand) {
        when (cmd) {
            is FloatingCommand.OpenBrowser -> openOverlay { tools.createBrowserOverlay(cmd.url, it) }
            FloatingCommand.OpenCalculator -> openOverlay { tools.createCalculatorOverlay(it) }
            FloatingCommand.OpenNotes -> openOverlay { tools.createNotesOverlay(it) }
            FloatingCommand.OpenAi -> openOverlay { tools.createAiOverlay(it) }
            FloatingCommand.OpenTranslate -> openOverlay { tools.createTranslateOverlay(it) }
            is FloatingCommand.StartCrop -> startScreenCrop(cmd.mode)
            FloatingCommand.OpenDownloader -> openOverlay { tools.createDownloaderOverlay(it) }
            FloatingCommand.TogglePanel -> toggleMainPanel()
            FloatingCommand.ApplyStealth -> updateBubbleAppearance(prefs.floatingSettings.value.stealthMode)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createFloatingBubble() {
        if (bubbleView != null) return
        val params = WindowManager.LayoutParams(
            dp(54),
            dp(54),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(220)
        }
        val bubble = TextView(applicationContext).apply {
            text = "HX"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#00E5FF"))
            gravity = Gravity.CENTER
            elevation = dp(10).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(230, 8, 14, 24))
                setStroke(dp(2), Color.parseColor("#00E5FF"))
            }
        }
        var downX = 0f
        var downY = 0f
        var initX = 0
        var initY = 0
        var moved = false
        bubble.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    initX = params.x
                    initY = params.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (ev.rawX - downX).toInt()
                    val dy = (ev.rawY - downY).toInt()
                    if (abs(dx) > 6 || abs(dy) > 6) moved = true
                    params.x = initX + dx
                    params.y = initY + dy
                    runCatching { wm.updateViewLayout(bubble, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) toggleMainPanel()
                    true
                }
                else -> false
            }
        }
        bubbleParams = params
        bubbleView = bubble
        runCatching { wm.addView(bubble, params) }
        updateBubbleAppearance(prefs.floatingSettings.value.stealthMode)
    }

    private fun updateBubbleAppearance(stealth: Boolean) {
        val bubble = bubbleView ?: return
        bubble.alpha = if (stealth) 0.22f else 0.96f
        bubble.text = if (stealth) "•" else "HX"
        bubble.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (stealth) Color.argb(120, 40, 48, 60) else Color.argb(230, 8, 14, 24))
            setStroke(dp(if (stealth) 1 else 2), if (stealth) Color.argb(90, 200, 210, 220) else Color.parseColor("#00E5FF"))
        }
    }

    private fun toggleMainPanel() {
        if (panelView != null) {
            removeViewSafe(panelView)
            panelView = null
            return
        }
        val settings = prefs.floatingSettings.value
        val params = WindowManager.LayoutParams(
            dp(320),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }
        val root = LinearLayout(applicationContext).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(Color.argb(238, 8, 14, 24))
                setStroke(dp(1), Color.argb(120, 0, 229, 255))
            }
            elevation = dp(16).toFloat()
        }

        val header = LinearLayout(applicationContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, 0, dp(10))
        }
        val title = TextView(applicationContext).apply {
            text = if (settings.stealthMode) "Utility Panel" else "HXKIPAFLO-X PANEL"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#00E5FF"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val close = TextView(applicationContext).apply {
            text = "✕"
            textSize = 15f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.argb(50, 255, 255, 255))
            }
            setOnClickListener { toggleMainPanel() }
        }
        header.addView(title)
        header.addView(close)
        root.addView(header)

        val grid = GridLayout(applicationContext).apply {
            columnCount = 2
        }

        fun addTile(label: String, highlight: Boolean = false, onClick: () -> Unit) {
            val btn = Button(applicationContext).apply {
                text = label
                isAllCaps = false
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (highlight) Color.parseColor("#041018") else Color.WHITE)
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if (highlight) Color.parseColor("#00E5FF") else Color.argb(38, 255, 255, 255))
                    setStroke(dp(1), if (highlight) Color.parseColor("#00E5FF") else Color.argb(75, 255, 255, 255))
                }
                setOnClickListener {
                    toggleMainPanel()
                    onClick()
                }
            }
            val lp = GridLayout.LayoutParams().apply {
                width = dp(140)
                height = dp(46)
                setMargins(dp(3), dp(3), dp(3), dp(3))
            }
            grid.addView(btn, lp)
        }

        addTile("🌐 Browser") { openOverlay { tools.createBrowserOverlay(prefs.getLastBrowserUrl(), it) } }
        addTile("🧮 Kalkulator") { openOverlay { tools.createCalculatorOverlay(it) } }
        addTile("📝 Catatan") { openOverlay { tools.createNotesOverlay(it) } }
        addTile("🤖 AI Code") { openOverlay { tools.createAiOverlay(it) } }
        addTile("🌍 Translate") { openOverlay { tools.createTranslateOverlay(it) } }
        addTile(
            if (settings.autoTranslate) "Auto Trans: ON" else "Auto Trans: OFF",
            highlight = settings.autoTranslate
        ) {
            prefs.updateFloatingSettings { it.copy(autoTranslate = !it.autoTranslate) }
            Toast.makeText(
                applicationContext,
                "Auto Translate ${if (!settings.autoTranslate) "AKTIF" else "NONAKTIF"}",
                Toast.LENGTH_SHORT
            ).show()
        }
        addTile("✂ Crop Text") { startScreenCrop("text") }
        addTile("🖼 Crop Image") { startScreenCrop("image") }
        addTile(
            if (settings.stealthMode) "Samaran: ON" else "Samaran: OFF",
            highlight = settings.stealthMode
        ) {
            prefs.updateFloatingSettings { it.copy(stealthMode = !it.stealthMode) }
        }
        addTile("⬇ Downloader") { openOverlay { tools.createDownloaderOverlay(it) } }
        root.addView(grid)

        // Quick AI Assistant command row
        val cmdRow = LinearLayout(applicationContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, 0)
        }
        val cmdInput = EditText(applicationContext).apply {
            hint = "Perintah AI (cth: buka wa)..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.argb(140, 255, 255, 255))
            textSize = 11.5f
            isSingleLine = true
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.argb(90, 0, 0, 0))
                setStroke(dp(1), Color.argb(80, 255, 255, 255))
            }
            setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val runCmdBtn = Button(applicationContext).apply {
            text = "Run"
            isAllCaps = false
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#041018"))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#00E5FF"))
            }
            setOnClickListener {
                val cmd = cmdInput.text.toString().trim()
                if (cmd.isNotEmpty()) {
                    toggleMainPanel()
                    executeAssistantCommand(cmd)
                }
            }
        }
        cmdRow.addView(cmdInput)
        cmdRow.addView(runCmdBtn, LinearLayout.LayoutParams(dp(58), dp(40)).apply { marginStart = dp(6) })
        root.addView(cmdRow)

        panelView = root
        runCatching { wm.addView(root, params) }
    }

    private fun openOverlay(factory: ((View) -> Unit) -> Pair<View, WindowManager.LayoutParams>) {
        var createdView: View? = null
        val (view, params) = factory { v ->
            removeViewSafe(v)
            activeWindows.remove(v)
        }
        createdView = view
        activeWindows.add(createdView)
        runCatching { wm.addView(createdView, params) }
            .onFailure { Log.e(TAG, "Failed to add overlay window", it) }
    }

    private fun startScreenCrop(mode: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            Toast.makeText(applicationContext, "Crop layar memerlukan Android 11 atau lebih baru.", Toast.LENGTH_LONG).show()
            return
        }
        val (cropView, params) = tools.createCropOverlay(
            mode = mode,
            onCancel = { removeViewSafe(it) },
            onSelected = { overlay, rect ->
                removeViewSafe(overlay)
                captureAndAnalyzeRegion(rect, mode)
            }
        )
        runCatching { wm.addView(cropView, params) }
    }

    private fun captureAndAnalyzeRegion(rect: Rect, mode: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        takeScreenshot(
            Display.DEFAULT_DISPLAY,
            mainExecutor,
            object : TakeScreenshotCallback {
                override fun onSuccess(screenshot: ScreenshotResult) {
                    val buffer = screenshot.hardwareBuffer
                    val colorSpace = screenshot.colorSpace
                    val raw = Bitmap.wrapHardwareBuffer(buffer, colorSpace)
                    if (raw == null) {
                        buffer.close()
                        Toast.makeText(applicationContext, "Gagal memproses screenshot.", Toast.LENGTH_SHORT).show()
                        return
                    }
                    val soft = raw.copy(Bitmap.Config.ARGB_8888, false)
                    buffer.close()
                    val left = rect.left.coerceIn(0, soft.width - 1)
                    val top = rect.top.coerceIn(0, soft.height - 1)
                    val w = rect.width().coerceIn(1, soft.width - left)
                    val h = rect.height().coerceIn(1, soft.height - top)
                    val cropped = Bitmap.createBitmap(soft, left, top, w, h)

                    Toast.makeText(applicationContext, "Menganalisis hasil crop...", Toast.LENGTH_SHORT).show()
                    serviceScope.launch {
                        val targetLang = prefs.floatingSettings.value.translateTargetLang
                        runCatching { HxAiService.analyzeCroppedBitmap(cropped, mode, targetLang) }
                            .onSuccess { answer ->
                                val title = if (mode == "text") "Hasil Crop Text" else "Hasil Crop Image"
                                openOverlay { tools.createResultOverlay(title, answer, cropped, it) }
                                if (mode == "text" && prefs.floatingSettings.value.autoSpeakTranslate) {
                                    SpeechAndLaunchHelper.speak(applicationContext, answer.take(260), "id-ID")
                                }
                            }
                            .onFailure {
                                openOverlay { v -> tools.createResultOverlay("Error AI", it.localizedMessage ?: "Gagal menganalisis.", onClose = v) }
                            }
                    }
                }

                override fun onFailure(errorCode: Int) {
                    Toast.makeText(applicationContext, "Gagal ambil layar (kode $errorCode)", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    private fun executeAssistantCommand(raw: String) {
        val lower = raw.lowercase()
        // Fast local handling for instant responsiveness
        if (lower.startsWith("buka ") && !lower.contains("browser") && !lower.contains("kalkulator")) {
            val target = lower.removePrefix("buka ").trim()
            val ok = SpeechAndLaunchHelper.launchAppByKeyword(applicationContext, target)
            Toast.makeText(
                applicationContext,
                if (ok) "Membuka $target..." else "Aplikasi \"$target\" tidak ditemukan.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        serviceScope.launch {
            runCatching { HxAiService.routeAssistantCommand(raw) }
                .onSuccess { decision ->
                    when (decision.action) {
                        "open_app" -> SpeechAndLaunchHelper.launchAppByKeyword(applicationContext, decision.target)
                        "open_url" -> openOverlay { tools.createBrowserOverlay(decision.target, it) }
                        "toggle_auto_translate" -> prefs.updateFloatingSettings { it.copy(autoTranslate = decision.target == "on") }
                        "toggle_stealth" -> prefs.updateFloatingSettings { it.copy(stealthMode = decision.target == "on") }
                        "toggle_screen_guard" -> prefs.updateFloatingSettings { it.copy(screenGuard = decision.target == "on") }
                        "toggle_auto_reply" -> prefs.updateFloatingSettings { it.copy(safeAutoReply = decision.target == "on") }
                        "open_tool" -> when (decision.target) {
                            "browser" -> openOverlay { tools.createBrowserOverlay(prefs.getLastBrowserUrl(), it) }
                            "calculator" -> openOverlay { tools.createCalculatorOverlay(it) }
                            "notes" -> openOverlay { tools.createNotesOverlay(it) }
                            "ai" -> openOverlay { tools.createAiOverlay(it) }
                            "translate" -> openOverlay { tools.createTranslateOverlay(it) }
                            "crop_text" -> startScreenCrop("text")
                            "crop_image" -> startScreenCrop("image")
                            "downloader" -> openOverlay { tools.createDownloaderOverlay(it) }
                        }
                    }
                    Toast.makeText(applicationContext, decision.responseText, Toast.LENGTH_LONG).show()
                }
                .onFailure {
                    Toast.makeText(applicationContext, "Asisten: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg == packageName) return

        val settings = prefs.floatingSettings.value
        val now = System.currentTimeMillis()

        // 1. Safe Auto-Reply on incoming chat notifications
        if (settings.safeAutoReply && event.eventType == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED) {
            val joined = event.text.joinToString(" ").trim()
            if (joined.length in 3..300) {
                val hash = (pkg + joined).hashCode()
                if (hash != lastNotifHash) {
                    lastNotifHash = hash
                    handleNotificationSafeReply(pkg, joined)
                }
            }
        }

        // 2. Screen Guard & Auto Translate (throttled)
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED ||
            event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        ) {
            if ((settings.screenGuard || settings.autoTranslate) && now - lastTranslateTime > 3000L) {
                val root = rootInActiveWindow ?: return
                val sampleText = collectVisibleText(root, maxChars = 420)
                if (sampleText.length >= 12 && sampleText != lastSeenText) {
                    lastSeenText = sampleText
                    lastTranslateTime = now

                    if (settings.screenGuard && now - lastGuardTime > 8000L) {
                        val risk = SpeechAndLaunchHelper.detectScreenRisk(sampleText)
                        if (risk != null) {
                            lastGuardTime = now
                            FloatingStateBus.addGuardEvent(GuardEvent(risk, pkg))
                            Toast.makeText(applicationContext, "🛡 $risk", Toast.LENGTH_LONG).show()
                        }
                    }

                    if (settings.autoTranslate) {
                        serviceScope.launch {
                            runCatching {
                                HxAiService.translateWithPronunciation(
                                    sampleText.take(260),
                                    settings.translateTargetLang
                                )
                            }.onSuccess { res ->
                                FloatingStateBus.updateAutoTranslate(res.translatedText, res.pronunciation)
                                showSubtitlePill("${res.translatedText}\n(${res.pronunciation})")
                                if (settings.autoSpeakTranslate) {
                                    SpeechAndLaunchHelper.speak(applicationContext, res.translatedText, res.speechLocale)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun handleNotificationSafeReply(pkg: String, text: String) {
        if (SpeechAndLaunchHelper.isMessageUnsafeForAutoReply(text)) {
            FloatingStateBus.addReplyLog(
                SafeReplyLog(
                    sender = pkg,
                    incoming = text,
                    isSafe = false,
                    replyOrReason = "Diblokir otomatis: mengandung kata sensitif/berbahaya."
                )
            )
            return
        }
        serviceScope.launch {
            runCatching { HxAiService.evaluateSafeReply(pkg, text) }
                .onSuccess { decision ->
                    FloatingStateBus.addReplyLog(
                        SafeReplyLog(
                            sender = pkg,
                            incoming = text,
                            isSafe = decision.isSafe,
                            replyOrReason = if (decision.isSafe) decision.suggestedReply else "Diblokir AI: ${decision.riskReason}"
                        )
                    )
                }
        }
    }

    private fun collectVisibleText(node: AccessibilityNodeInfo?, maxChars: Int): String {
        if (node == null) return ""
        val sb = StringBuilder()
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || sb.length >= maxChars) return
            val t = n.text?.toString()?.trim()
            if (!t.isNullOrEmpty() && t.length > 2) {
                if (sb.isNotEmpty()) sb.append(" ")
                sb.append(t)
            }
            for (i in 0 until n.childCount) {
                if (sb.length >= maxChars) break
                walk(n.getChild(i))
            }
        }
        walk(node)
        return sb.toString().take(maxChars)
    }

    private fun showSubtitlePill(text: String) {
        if (subtitleView == null) {
            val tv = TextView(applicationContext).apply {
                textSize = 11.5f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(8), dp(12), dp(8))
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(Color.argb(215, 6, 12, 24))
                    setStroke(dp(1), Color.parseColor("#00E5FF"))
                }
                setOnClickListener { removeSubtitlePill() }
            }
            val params = WindowManager.LayoutParams(
                dp(300),
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                y = dp(90)
            }
            subtitleView = tv
            runCatching { wm.addView(tv, params) }
        }
        subtitleView?.text = text
    }

    private fun removeSubtitlePill() {
        removeViewSafe(subtitleView)
        subtitleView = null
    }

    private fun removeViewSafe(v: View?) {
        if (v != null) {
            runCatching { wm.removeView(v) }
        }
    }

    override fun onInterrupt() {
        Log.w(TAG, "Accessibility service interrupted.")
    }

    override fun onDestroy() {
        super.onDestroy()
        FloatingStateBus.setServiceConnected(false)
        removeViewSafe(bubbleView)
        removeViewSafe(panelView)
        removeSubtitlePill()
        activeWindows.forEach { removeViewSafe(it) }
        activeWindows.clear()
        SpeechAndLaunchHelper.shutdownSpeech()
        serviceScope.cancel()
    }
}
