package com.example.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.HxAiService
import com.example.ai.TranslationResult
import com.example.data.AccountEntity
import com.example.data.AppDatabase
import com.example.data.BuildTarget
import com.example.data.FloatingSettings
import com.example.data.GitHubActionsRepository
import com.example.data.GitHubBuildConfig
import com.example.data.HxRepository
import com.example.data.LoginResult
import com.example.data.PrayerCity
import com.example.data.PrayerRepository
import com.example.data.PrayerSchedule
import com.example.data.PrefsManager
import com.example.data.StatusEntity
import com.example.data.WorkflowRunSummary
import com.example.service.FloatingCommand
import com.example.service.FloatingStateBus
import com.example.service.SpeechAndLaunchHelper
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

private const val TAG = "HxViewModel"

sealed interface MainTab {
    data object Home : MainTab
    data object AiCode : MainTab
    data object Social : MainTab
    data object Panel : MainTab
    data object Account : MainTab
}

sealed interface OverlayScreen {
    data object None : OverlayScreen
    data object AdminHtml : OverlayScreen
    data object Notifications : OverlayScreen
    data class StatusViewer(val status: StatusEntity) : OverlayScreen
}

data class PrayerUiState(
    val loading: Boolean = false,
    val schedule: PrayerSchedule? = null,
    val nextPrayerName: String = "",
    val nextPrayerCountdown: String = "--:--:--",
    val nextPrayerKey: String = "",
    val error: String? = null,
    val searchResults: List<PrayerCity> = emptyList(),
    val searchingCity: Boolean = false
)

class HxViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = PrefsManager(application)
    private val db = AppDatabase.getInstance(application)
    val repo = HxRepository(application, db.appDao(), prefs)
    private val prayerRepo = PrayerRepository()
    private val ghRepo = GitHubActionsRepository()

    val themeMode: StateFlow<AppThemeMode> = prefs.themeMode
    val floatingSettings: StateFlow<FloatingSettings> = prefs.floatingSettings
    val githubConfig: StateFlow<GitHubBuildConfig> = prefs.githubConfig

    val chatMessages = repo.chatMessagesFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val statuses = repo.statusesFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val notes = repo.notesFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val notifications = repo.notificationsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val aiCodingMessages = repo.observeAiMessages("coding").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val serviceConnected = FloatingStateBus.serviceConnected
    val guardEvents = FloatingStateBus.guardEvents
    val replyLogs = FloatingStateBus.replyLogs

    private val _currentUser = MutableStateFlow<AccountEntity?>(null)
    val currentUser: StateFlow<AccountEntity?> = _currentUser.asStateFlow()

    private val _authInitialized = MutableStateFlow(false)
    val authInitialized: StateFlow<Boolean> = _authInitialized.asStateFlow()

    private val _loginLoading = MutableStateFlow(false)
    val loginLoading: StateFlow<Boolean> = _loginLoading.asStateFlow()

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError: StateFlow<String?> = _loginError.asStateFlow()

    private val _selectedTab = MutableStateFlow<MainTab>(MainTab.Home)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _overlayScreen = MutableStateFlow<OverlayScreen>(OverlayScreen.None)
    val overlayScreen: StateFlow<OverlayScreen> = _overlayScreen.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    // Prayer
    private val _prayerState = MutableStateFlow(PrayerUiState())
    val prayerState: StateFlow<PrayerUiState> = _prayerState.asStateFlow()
    private var prayerTickJob: Job? = null

    // AI Coding streaming
    private val _aiStreaming = MutableStateFlow(false)
    val aiStreaming: StateFlow<Boolean> = _aiStreaming.asStateFlow()
    private val _aiStreamingText = MutableStateFlow("")
    val aiStreamingText: StateFlow<String> = _aiStreamingText.asStateFlow()
    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    // GitHub Actions Build
    private val _selectedBuildTarget = MutableStateFlow(BuildTarget.FLUTTER)
    val selectedBuildTarget: StateFlow<BuildTarget> = _selectedBuildTarget.asStateFlow()
    private val _buildStatusMessage = MutableStateFlow<String?>(null)
    val buildStatusMessage: StateFlow<String?> = _buildStatusMessage.asStateFlow()
    private val _workflowRuns = MutableStateFlow<List<WorkflowRunSummary>>(emptyList())
    val workflowRuns: StateFlow<List<WorkflowRunSummary>> = _workflowRuns.asStateFlow()
    private val _buildLoading = MutableStateFlow(false)
    val buildLoading: StateFlow<Boolean> = _buildLoading.asStateFlow()

    // Translator studio
    private val _translationResult = MutableStateFlow<TranslationResult?>(null)
    val translationResult: StateFlow<TranslationResult?> = _translationResult.asStateFlow()
    private val _translating = MutableStateFlow(false)
    val translating: StateFlow<Boolean> = _translating.asStateFlow()
    private val _translateError = MutableStateFlow<String?>(null)
    val translateError: StateFlow<String?> = _translateError.asStateFlow()

    // Assistant output
    private val _assistantStatus = MutableStateFlow<String?>(null)
    val assistantStatus: StateFlow<String?> = _assistantStatus.asStateFlow()

    init {
        viewModelScope.launch {
            val restored = repo.restoreSession()
            _currentUser.value = restored
            _authInitialized.value = true
            if (restored != null) {
                loadInitialPrayer()
            }
        }
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.setThemeMode(mode)
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun openOverlay(screen: OverlayScreen) {
        _overlayScreen.value = screen
    }

    fun closeOverlay() {
        _overlayScreen.value = OverlayScreen.None
    }

    fun login(username: String, password: String) {
        viewModelScope.launch {
            _loginLoading.value = true
            _loginError.value = null
            when (val res = repo.login(username, password)) {
                is LoginResult.Success -> {
                    _currentUser.value = res.account
                    _selectedTab.value = MainTab.Home
                    loadInitialPrayer()
                }
                is LoginResult.Error -> _loginError.value = res.message
            }
            _loginLoading.value = false
        }
    }

    fun logout() {
        repo.logout()
        _currentUser.value = null
        _overlayScreen.value = OverlayScreen.None
        prayerTickJob?.cancel()
    }

    fun refreshCurrentUser() {
        val uname = _currentUser.value?.username ?: return
        viewModelScope.launch {
            _currentUser.value = repo.restoreSession() ?: db.appDao().findAccount(uname)
        }
    }

    fun updateBio(newBio: String) {
        val u = _currentUser.value ?: return
        viewModelScope.launch {
            repo.updateBio(u.username, newBio)
            _currentUser.value = u.copy(bio = newBio.take(160))
            showToast("Bio diperbarui")
        }
    }

    fun changePassword(oldPass: String, newPass: String, onDone: (Boolean) -> Unit) {
        val u = _currentUser.value ?: return
        viewModelScope.launch {
            repo.changePassword(u.username, oldPass, newPass)
                .onSuccess {
                    showToast("Password berhasil diganti")
                    onDone(true)
                }
                .onFailure {
                    showToast(it.localizedMessage ?: "Gagal mengganti password")
                    onDone(false)
                }
        }
    }

    // Floating Settings & Commands
    fun updateFloating(transform: (FloatingSettings) -> FloatingSettings) {
        prefs.updateFloatingSettings(transform)
    }

    fun dispatchFloating(cmd: FloatingCommand) {
        if (!SpeechAndLaunchHelper.isAccessibilityEnabled(getApplication())) {
            showToast("Aktifkan izin Aksesibilitas HXKIPAFLO-X terlebih dahulu")
            SpeechAndLaunchHelper.openAccessibilitySettings(getApplication())
            return
        }
        FloatingStateBus.sendCommand(cmd)
    }

    // Prayer Times
    fun loadInitialPrayer() {
        viewModelScope.launch {
            val savedId = prefs.getSavedCityId()
            val savedName = prefs.getSavedCityName()
            if (savedId != null && savedName != null) {
                fetchPrayerForCity(savedId, savedName)
            } else {
                _prayerState.value = _prayerState.value.copy(loading = true, error = null)
                prayerRepo.searchCities("bengkulu")
                    .onSuccess { list ->
                        val pick = list.firstOrNull { it.lokasi.contains("KOTA BENGKULU", ignoreCase = true) }
                            ?: list.firstOrNull()
                        if (pick != null) {
                            prefs.savePrayerCity(pick.id, pick.lokasi)
                            fetchPrayerForCity(pick.id, pick.lokasi)
                        } else {
                            _prayerState.value = _prayerState.value.copy(loading = false, error = "Pilih kota terlebih dahulu.")
                        }
                    }
                    .onFailure {
                        _prayerState.value = _prayerState.value.copy(loading = false, error = "Gagal memuat jadwal sholat. Periksa koneksi.")
                    }
            }
        }
    }

    fun fetchPrayerForCity(cityId: String, cityName: String) {
        viewModelScope.launch {
            _prayerState.value = _prayerState.value.copy(loading = true, error = null)
            prayerRepo.fetchSchedule(cityId, cityName)
                .onSuccess { sched ->
                    prefs.savePrayerCity(cityId, sched.cityName)
                    _prayerState.value = _prayerState.value.copy(loading = false, schedule = sched, error = null)
                    startPrayerCountdown(sched)
                }
                .onFailure {
                    _prayerState.value = _prayerState.value.copy(loading = false, error = "Gagal memuat jadwal sholat.")
                }
        }
    }

    fun searchPrayerCity(query: String) {
        if (query.trim().length < 3) {
            _prayerState.value = _prayerState.value.copy(searchResults = emptyList(), searchingCity = false)
            return
        }
        viewModelScope.launch {
            _prayerState.value = _prayerState.value.copy(searchingCity = true)
            prayerRepo.searchCities(query)
                .onSuccess { _prayerState.value = _prayerState.value.copy(searchResults = it, searchingCity = false) }
                .onFailure { _prayerState.value = _prayerState.value.copy(searchResults = emptyList(), searchingCity = false) }
        }
    }

    private fun startPrayerCountdown(sched: PrayerSchedule) {
        prayerTickJob?.cancel()
        prayerTickJob = viewModelScope.launch {
            val items = listOf(
                "subuh" to ("Subuh" to sched.subuh),
                "dzuhur" to ("Dzuhur" to sched.dzuhur),
                "ashar" to ("Ashar" to sched.ashar),
                "maghrib" to ("Maghrib" to sched.maghrib),
                "isya" to ("Isya" to sched.isya)
            )
            while (true) {
                val now = Calendar.getInstance()
                var matchedKey = "subuh"
                var matchedName = "Subuh (besok)"
                var diffSec = 0L

                var found = false
                for ((key, pair) in items) {
                    val parts = pair.second.split(":")
                    if (parts.size >= 2) {
                        val target = Calendar.getInstance().apply {
                            set(Calendar.HOUR_OF_DAY, parts[0].toIntOrNull() ?: 0)
                            set(Calendar.MINUTE, parts[1].toIntOrNull() ?: 0)
                            set(Calendar.SECOND, 0)
                        }
                        if (target.after(now)) {
                            matchedKey = key
                            matchedName = pair.first
                            diffSec = ((target.timeInMillis - now.timeInMillis) / 1000L).coerceAtLeast(0L)
                            found = true
                            break
                        }
                    }
                }
                if (!found) {
                    val parts = sched.subuh.split(":")
                    val target = Calendar.getInstance().apply {
                        add(Calendar.DAY_OF_MONTH, 1)
                        set(Calendar.HOUR_OF_DAY, parts.getOrNull(0)?.toIntOrNull() ?: 5)
                        set(Calendar.MINUTE, parts.getOrNull(1)?.toIntOrNull() ?: 0)
                        set(Calendar.SECOND, 0)
                    }
                    diffSec = ((target.timeInMillis - now.timeInMillis) / 1000L).coerceAtLeast(0L)
                }
                val hh = diffSec / 3600
                val mm = (diffSec % 3600) / 60
                val ss = diffSec % 60
                _prayerState.value = _prayerState.value.copy(
                    nextPrayerKey = matchedKey,
                    nextPrayerName = "Menuju $matchedName",
                    nextPrayerCountdown = "%02d:%02d:%02d".format(hh, mm, ss)
                )
                delay(1000L)
            }
        }
    }

    // Chat & Status
    fun sendChat(text: String) {
        val u = _currentUser.value ?: return
        viewModelScope.launch { repo.sendChatMessage(u, text) }
    }

    fun deleteChat(id: Long) {
        viewModelScope.launch { repo.deleteChatMessage(id) }
    }

    fun postStatus(mediaType: String, caption: String, uri: Uri?) {
        val u = _currentUser.value ?: return
        viewModelScope.launch {
            repo.postStatus(u, mediaType, caption, uri)
                .onSuccess { showToast("Status berhasil diposting") }
                .onFailure { showToast(it.localizedMessage ?: "Gagal memposting status") }
        }
    }

    fun deleteStatus(status: StatusEntity) {
        viewModelScope.launch {
            repo.deleteStatus(status)
            if ((_overlayScreen.value as? OverlayScreen.StatusViewer)?.status?.id == status.id) {
                closeOverlay()
            }
            showToast("Status dihapus")
        }
    }

    // Notes
    fun saveNote(id: Long = 0, title: String, content: String) {
        if (content.isBlank()) return
        viewModelScope.launch {
            repo.saveNote(id, title, content)
            showToast("Catatan tersimpan")
        }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch { repo.deleteNote(id) }
    }

    // AI Coding Chat
    fun sendAiCodingPrompt(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _aiStreaming.value) return
        viewModelScope.launch {
            _aiError.value = null
            _aiStreaming.value = true
            _aiStreamingText.value = ""
            val history = aiCodingMessages.value.map { it.sender to it.text }
            repo.saveAiMessage("user", clean, "coding")
            try {
                val acc = StringBuilder()
                HxAiService.streamCodingReply(history, clean).collect { partial ->
                    acc.clear()
                    acc.append(partial)
                    _aiStreamingText.value = partial
                }
                val finalAnswer = acc.toString().ifBlank { "Model tidak mengembalikan jawaban." }
                repo.saveAiMessage("ai", finalAnswer, "coding")
                _aiStreamingText.value = ""
                // Auto-handle browser open tag if emitted by AI
                val (url, query) = SpeechAndLaunchHelper.parseAiBrowserAction(finalAnswer)
                if (url != null) {
                    showToast("AI menyiapkan link browser: $url")
                } else if (query != null) {
                    showToast("AI menyiapkan pencarian: $query")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI coding stream error", e)
                _aiError.value = e.localizedMessage ?: "Gagal terhubung ke Firebase AI Logic."
            } finally {
                _aiStreaming.value = false
            }
        }
    }

    fun clearAiCodingHistory() {
        viewModelScope.launch {
            repo.clearAiMessages("coding")
            _aiError.value = null
        }
    }

    // GitHub Actions
    fun selectBuildTarget(target: BuildTarget) {
        _selectedBuildTarget.value = target
    }

    fun saveGitHubConfig(cfg: GitHubBuildConfig) {
        prefs.saveGitHubConfig(cfg)
        showToast("Konfigurasi GitHub disimpan")
    }

    fun getWorkflowYaml(target: BuildTarget): String = ghRepo.generateWorkflowYaml(target)

    fun triggerGitHubBuild() {
        viewModelScope.launch {
            _buildLoading.value = true
            _buildStatusMessage.value = null
            ghRepo.triggerWorkflow(githubConfig.value, _selectedBuildTarget.value)
                .onSuccess {
                    _buildStatusMessage.value = "✅ $it"
                    refreshGitHubRuns()
                }
                .onFailure {
                    _buildStatusMessage.value = "⚠ ${it.localizedMessage}"
                }
            _buildLoading.value = false
        }
    }

    fun refreshGitHubRuns() {
        viewModelScope.launch {
            _buildLoading.value = true
            ghRepo.fetchRecentRuns(githubConfig.value)
                .onSuccess { _workflowRuns.value = it }
                .onFailure { _buildStatusMessage.value = "⚠ ${it.localizedMessage}" }
            _buildLoading.value = false
        }
    }

    // Translator Studio
    fun translateText(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _translating.value = true
            _translateError.value = null
            val targetLang = floatingSettings.value.translateTargetLang
            runCatching { HxAiService.translateWithPronunciation(clean, targetLang) }
                .onSuccess { res ->
                    _translationResult.value = res
                    if (floatingSettings.value.autoSpeakTranslate) {
                        SpeechAndLaunchHelper.speak(getApplication(), res.translatedText, res.speechLocale)
                    }
                }
                .onFailure {
                    _translateError.value = it.localizedMessage ?: "Terjemahan gagal."
                }
            _translating.value = false
        }
    }

    fun speakText(text: String, localeTag: String = "id-ID") {
        SpeechAndLaunchHelper.speak(getApplication(), text, localeTag)
    }

    // AI Assistant Commands
    fun runAssistantCommand(command: String) {
        val clean = command.trim()
        if (clean.isEmpty()) return
        val lower = clean.lowercase()
        val ctx = getApplication<Application>()

        if (lower.startsWith("buka ") && !lower.contains("browser") && !lower.contains("kalkulator")) {
            val target = lower.removePrefix("buka ").trim()
            val ok = SpeechAndLaunchHelper.launchAppByKeyword(ctx, target)
            _assistantStatus.value = if (ok) "✅ Membuka aplikasi \"$target\"" else "⚠ Aplikasi \"$target\" tidak ditemukan di perangkat."
            return
        }

        viewModelScope.launch {
            _assistantStatus.value = "Memproses perintah..."
            runCatching { HxAiService.routeAssistantCommand(clean) }
                .onSuccess { decision ->
                    when (decision.action) {
                        "open_app" -> {
                            val ok = SpeechAndLaunchHelper.launchAppByKeyword(ctx, decision.target)
                            _assistantStatus.value = if (ok) "✅ ${decision.responseText}" else "⚠ Gagal membuka ${decision.target}."
                        }
                        "open_url" -> {
                            dispatchFloating(FloatingCommand.OpenBrowser(decision.target))
                            _assistantStatus.value = "🌐 ${decision.responseText}"
                        }
                        "toggle_auto_translate" -> {
                            updateFloating { it.copy(autoTranslate = decision.target == "on") }
                            _assistantStatus.value = "🌍 ${decision.responseText}"
                        }
                        "toggle_stealth" -> {
                            updateFloating { it.copy(stealthMode = decision.target == "on") }
                            _assistantStatus.value = "🕶 ${decision.responseText}"
                        }
                        "toggle_screen_guard" -> {
                            updateFloating { it.copy(screenGuard = decision.target == "on") }
                            _assistantStatus.value = "🛡 ${decision.responseText}"
                        }
                        "toggle_auto_reply" -> {
                            updateFloating { it.copy(safeAutoReply = decision.target == "on") }
                            _assistantStatus.value = "💬 ${decision.responseText}"
                        }
                        "open_tool" -> {
                            val cmd = when (decision.target) {
                                "browser" -> FloatingCommand.OpenBrowser(prefs.getLastBrowserUrl())
                                "calculator" -> FloatingCommand.OpenCalculator
                                "notes" -> FloatingCommand.OpenNotes
                                "ai" -> FloatingCommand.OpenAi
                                "translate" -> FloatingCommand.OpenTranslate
                                "crop_text" -> FloatingCommand.StartCrop("text")
                                "crop_image" -> FloatingCommand.StartCrop("image")
                                "downloader" -> FloatingCommand.OpenDownloader
                                else -> null
                            }
                            if (cmd != null) dispatchFloating(cmd)
                            _assistantStatus.value = "⚡ ${decision.responseText}"
                        }
                        else -> _assistantStatus.value = decision.responseText
                    }
                }
                .onFailure {
                    _assistantStatus.value = "⚠ ${it.localizedMessage ?: "Gagal memproses perintah."}"
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        prayerTickJob?.cancel()
    }
}
