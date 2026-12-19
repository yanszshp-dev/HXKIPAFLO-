package com.example.data

import android.content.Context
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class FloatingSettings(
    val autoTranslate: Boolean = false,
    val autoSpeakTranslate: Boolean = true,
    val stealthMode: Boolean = false,
    val screenGuard: Boolean = true,
    val safeAutoReply: Boolean = false,
    val translateTargetLang: String = "Bahasa Indonesia",
    val sourceLanguageCode: String = "auto"
)

data class GitHubBuildConfig(
    val owner: String = "",
    val repo: String = "",
    val branch: String = "main",
    val workflowFile: String = "build-apk.yml",
    val token: String = ""
)

class PrefsManager(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("hxkipaflox_prefs", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(loadThemeMode())
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _floatingSettings = MutableStateFlow(loadFloatingSettings())
    val floatingSettings: StateFlow<FloatingSettings> = _floatingSettings.asStateFlow()

    private val _githubConfig = MutableStateFlow(loadGitHubConfig())
    val githubConfig: StateFlow<GitHubBuildConfig> = _githubConfig.asStateFlow()

    private fun loadThemeMode(): AppThemeMode {
        val raw = prefs.getString("theme_mode", AppThemeMode.DARK.name)
        return runCatching { AppThemeMode.valueOf(raw ?: AppThemeMode.DARK.name) }
            .getOrDefault(AppThemeMode.DARK)
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString("theme_mode", mode.name).apply()
        _themeMode.value = mode
    }

    fun getLoggedInUsername(): String? = prefs.getString("session_username", null)

    fun setLoggedInUsername(username: String?) {
        if (username == null) {
            prefs.edit().remove("session_username").apply()
        } else {
            prefs.edit().putString("session_username", username).apply()
        }
    }

    fun getSavedCityId(): String? = prefs.getString("prayer_city_id", null)
    fun getSavedCityName(): String? = prefs.getString("prayer_city_name", null)
    fun savePrayerCity(id: String, name: String) {
        prefs.edit()
            .putString("prayer_city_id", id)
            .putString("prayer_city_name", name)
            .apply()
    }

    private fun loadFloatingSettings(): FloatingSettings = FloatingSettings(
        autoTranslate = prefs.getBoolean("fl_auto_translate", false),
        autoSpeakTranslate = prefs.getBoolean("fl_auto_speak", true),
        stealthMode = prefs.getBoolean("fl_stealth", false),
        screenGuard = prefs.getBoolean("fl_screen_guard", true),
        safeAutoReply = prefs.getBoolean("fl_safe_reply", false),
        translateTargetLang = prefs.getString("fl_target_lang", "Bahasa Indonesia") ?: "Bahasa Indonesia",
        sourceLanguageCode = prefs.getString("fl_src_lang", "auto") ?: "auto"
    )

    fun updateFloatingSettings(transform: (FloatingSettings) -> FloatingSettings) {
        val updated = transform(_floatingSettings.value)
        prefs.edit()
            .putBoolean("fl_auto_translate", updated.autoTranslate)
            .putBoolean("fl_auto_speak", updated.autoSpeakTranslate)
            .putBoolean("fl_stealth", updated.stealthMode)
            .putBoolean("fl_screen_guard", updated.screenGuard)
            .putBoolean("fl_safe_reply", updated.safeAutoReply)
            .putString("fl_target_lang", updated.translateTargetLang)
            .putString("fl_src_lang", updated.sourceLanguageCode)
            .apply()
        _floatingSettings.value = updated
    }

    private fun loadGitHubConfig(): GitHubBuildConfig = GitHubBuildConfig(
        owner = prefs.getString("gh_owner", "") ?: "",
        repo = prefs.getString("gh_repo", "") ?: "",
        branch = prefs.getString("gh_branch", "main") ?: "main",
        workflowFile = prefs.getString("gh_workflow", "build-apk.yml") ?: "build-apk.yml",
        token = prefs.getString("gh_token", "") ?: ""
    )

    fun saveGitHubConfig(cfg: GitHubBuildConfig) {
        prefs.edit()
            .putString("gh_owner", cfg.owner.trim())
            .putString("gh_repo", cfg.repo.trim())
            .putString("gh_branch", cfg.branch.trim().ifEmpty { "main" })
            .putString("gh_workflow", cfg.workflowFile.trim().ifEmpty { "build-apk.yml" })
            .putString("gh_token", cfg.token.trim())
            .apply()
        _githubConfig.value = cfg
    }

    fun getLastBrowserUrl(): String = prefs.getString("last_browser_url", "https://www.google.com") ?: "https://www.google.com"
    fun setLastBrowserUrl(url: String) {
        prefs.edit().putString("last_browser_url", url).apply()
    }
}
