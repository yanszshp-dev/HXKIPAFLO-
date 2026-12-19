package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.configureAppCheck
import com.example.service.FloatingCommand
import com.example.service.SpeechAndLaunchHelper
import com.example.ui.HxViewModel
import com.example.ui.MainTab
import com.example.ui.OverlayScreen
import com.example.ui.components.GlassBackground
import com.example.ui.components.HxBottomNavBar
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.AdminPanelWebViewScreen
import com.example.ui.screens.AiCodeScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.NotificationsOverlayScreen
import com.example.ui.screens.PanelToolsScreen
import com.example.ui.screens.SocialChatScreen
import com.example.ui.screens.StatusViewerScreen
import com.example.ui.theme.HxTheme
import com.example.ui.theme.LocalHxGlass

class MainActivity : ComponentActivity() {
    private val viewModel: HxViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent BEFORE Compose UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            HxTheme(themeMode = themeMode) {
                HxAppRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun HxAppRoot(viewModel: HxViewModel) {
    val ctx = LocalContext.current
    val authReady by viewModel.authInitialized.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val loginLoading by viewModel.loginLoading.collectAsStateWithLifecycle()
    val loginError by viewModel.loginError.collectAsStateWithLifecycle()
    val toastMsg by viewModel.toastMessage.collectAsStateWithLifecycle()

    LaunchedEffect(toastMsg) {
        if (!toastMsg.isNullOrBlank()) {
            Toast.makeText(ctx, toastMsg, Toast.LENGTH_SHORT).show()
            viewModel.consumeToast()
        }
    }

    if (!authReady) {
        GlassBackground {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = LocalHxGlass.current.accent)
            }
        }
        return
    }

    val user = currentUser
    if (user == null) {
        LoginScreen(
            themeMode = themeMode,
            isLoading = loginLoading,
            errorMessage = loginError,
            onThemeChange = viewModel::setThemeMode,
            onLogin = viewModel::login
        )
        return
    }

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val overlay by viewModel.overlayScreen.collectAsStateWithLifecycle()
    val floatingSettings by viewModel.floatingSettings.collectAsStateWithLifecycle()
    val serviceConnected by viewModel.serviceConnected.collectAsStateWithLifecycle()
    val accessibilityEnabled = serviceConnected || SpeechAndLaunchHelper.isAccessibilityEnabled(ctx)

    val statuses by viewModel.statuses.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val prayerState by viewModel.prayerState.collectAsStateWithLifecycle()

    val aiMessages by viewModel.aiCodingMessages.collectAsStateWithLifecycle()
    val aiStreaming by viewModel.aiStreaming.collectAsStateWithLifecycle()
    val aiStreamingText by viewModel.aiStreamingText.collectAsStateWithLifecycle()
    val aiError by viewModel.aiError.collectAsStateWithLifecycle()

    val selectedTarget by viewModel.selectedBuildTarget.collectAsStateWithLifecycle()
    val ghConfig by viewModel.githubConfig.collectAsStateWithLifecycle()
    val buildMessage by viewModel.buildStatusMessage.collectAsStateWithLifecycle()
    val buildLoading by viewModel.buildLoading.collectAsStateWithLifecycle()
    val workflowRuns by viewModel.workflowRuns.collectAsStateWithLifecycle()

    val translationResult by viewModel.translationResult.collectAsStateWithLifecycle()
    val translating by viewModel.translating.collectAsStateWithLifecycle()
    val translateError by viewModel.translateError.collectAsStateWithLifecycle()

    val assistantStatus by viewModel.assistantStatus.collectAsStateWithLifecycle()
    val guardEvents by viewModel.guardEvents.collectAsStateWithLifecycle()
    val replyLogs by viewModel.replyLogs.collectAsStateWithLifecycle()

    val isLight = !LocalHxGlass.current.isDark

    // Secondary full-screen overlays
    when (val ov = overlay) {
        OverlayScreen.AdminHtml -> {
            AdminPanelWebViewScreen(
                currentUser = user,
                isLightTheme = isLight,
                repo = viewModel.repo,
                onBack = viewModel::closeOverlay,
                onDataChanged = viewModel::refreshCurrentUser
            )
            return
        }
        OverlayScreen.Notifications -> {
            NotificationsOverlayScreen(
                notifications = notifications,
                onBack = viewModel::closeOverlay
            )
            return
        }
        is OverlayScreen.StatusViewer -> {
            StatusViewerScreen(
                status = ov.status,
                onBack = viewModel::closeOverlay
            )
            return
        }
        OverlayScreen.None -> Unit
    }

    GlassBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            when (selectedTab) {
                MainTab.Home -> HomeScreen(
                    user = user,
                    statuses = statuses,
                    prayerState = prayerState,
                    accessibilityActive = accessibilityEnabled,
                    stealthMode = floatingSettings.stealthMode,
                    notifCount = notifications.size,
                    onOpenChat = { viewModel.selectTab(MainTab.Social) },
                    onOpenAiCode = { viewModel.selectTab(MainTab.AiCode) },
                    onOpenPanel = { viewModel.selectTab(MainTab.Panel) },
                    onOpenAdmin = { viewModel.openOverlay(OverlayScreen.AdminHtml) },
                    onOpenNotifications = { viewModel.openOverlay(OverlayScreen.Notifications) },
                    onOpenAccessibilitySettings = { SpeechAndLaunchHelper.openAccessibilitySettings(ctx) },
                    onToggleFloatingPanel = { viewModel.dispatchFloating(FloatingCommand.TogglePanel) },
                    onViewStatus = { viewModel.openOverlay(OverlayScreen.StatusViewer(it)) },
                    onSearchCity = viewModel::searchPrayerCity,
                    onPickCity = viewModel::fetchPrayerForCity,
                    onRetryPrayer = viewModel::loadInitialPrayer
                )
                MainTab.AiCode -> AiCodeScreen(
                    messages = aiMessages,
                    streaming = aiStreaming,
                    streamingText = aiStreamingText,
                    aiError = aiError,
                    selectedTarget = selectedTarget,
                    ghConfig = ghConfig,
                    buildMessage = buildMessage,
                    buildLoading = buildLoading,
                    workflowRuns = workflowRuns,
                    assistantStatus = assistantStatus,
                    guardEvents = guardEvents,
                    replyLogs = replyLogs,
                    onSendCodingPrompt = viewModel::sendAiCodingPrompt,
                    onClearChat = viewModel::clearAiCodingHistory,
                    onOpenBrowserUrl = { url -> viewModel.dispatchFloating(FloatingCommand.OpenBrowser(url)) },
                    onSaveCodeToNote = { title, text -> viewModel.saveNote(title = title, content = text) },
                    onSelectTarget = viewModel::selectBuildTarget,
                    onSaveGhConfig = viewModel::saveGitHubConfig,
                    onTriggerBuild = viewModel::triggerGitHubBuild,
                    onRefreshRuns = viewModel::refreshGitHubRuns,
                    getWorkflowYaml = viewModel::getWorkflowYaml,
                    onRunAssistantCommand = viewModel::runAssistantCommand,
                    onToast = viewModel::showToast
                )
                MainTab.Social -> SocialChatScreen(
                    user = user,
                    messages = chatMessages,
                    statuses = statuses,
                    onSendMessage = viewModel::sendChat,
                    onDeleteMessage = viewModel::deleteChat,
                    onPostStatus = viewModel::postStatus,
                    onDeleteStatus = viewModel::deleteStatus,
                    onViewStatus = { viewModel.openOverlay(OverlayScreen.StatusViewer(it)) }
                )
                MainTab.Panel -> PanelToolsScreen(
                    accessibilityActive = accessibilityEnabled,
                    settings = floatingSettings,
                    notes = notes,
                    translationResult = translationResult,
                    translating = translating,
                    translateError = translateError,
                    onOpenAccessibilitySettings = { SpeechAndLaunchHelper.openAccessibilitySettings(ctx) },
                    onDispatchFloating = viewModel::dispatchFloating,
                    onUpdateSettings = viewModel::updateFloating,
                    onTranslate = viewModel::translateText,
                    onSpeak = viewModel::speakText,
                    onSaveNote = { title, content -> viewModel.saveNote(title = title, content = content) },
                    onDeleteNote = viewModel::deleteNote,
                    onToast = viewModel::showToast
                )
                MainTab.Account -> AccountScreen(
                    user = user,
                    themeMode = themeMode,
                    onThemeChange = viewModel::setThemeMode,
                    onSaveBio = viewModel::updateBio,
                    onChangePassword = viewModel::changePassword,
                    onOpenAdminHtml = { viewModel.openOverlay(OverlayScreen.AdminHtml) },
                    onOpenNotifications = { viewModel.openOverlay(OverlayScreen.Notifications) },
                    onLogout = viewModel::logout
                )
            }

            HxBottomNavBar(
                selectedTab = selectedTab,
                onSelect = viewModel::selectTab,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
