package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AiMessageEntity
import com.example.data.BuildTarget
import com.example.data.GitHubBuildConfig
import com.example.data.WorkflowRunSummary
import com.example.service.GuardEvent
import com.example.service.SafeReplyLog
import com.example.service.SpeechAndLaunchHelper
import com.example.ui.components.GlassBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalHxGlass

@Composable
fun AiCodeScreen(
    messages: List<AiMessageEntity>,
    streaming: Boolean,
    streamingText: String,
    aiError: String?,
    selectedTarget: BuildTarget,
    ghConfig: GitHubBuildConfig,
    buildMessage: String?,
    buildLoading: Boolean,
    workflowRuns: List<WorkflowRunSummary>,
    assistantStatus: String?,
    guardEvents: List<GuardEvent>,
    replyLogs: List<SafeReplyLog>,
    onSendCodingPrompt: (String) -> Unit,
    onClearChat: () -> Unit,
    onOpenBrowserUrl: (String) -> Unit,
    onSaveCodeToNote: (String, String) -> Unit,
    onSelectTarget: (BuildTarget) -> Unit,
    onSaveGhConfig: (GitHubBuildConfig) -> Unit,
    onTriggerBuild: () -> Unit,
    onRefreshRuns: () -> Unit,
    getWorkflowYaml: (BuildTarget) -> String,
    onRunAssistantCommand: (String) -> Unit,
    onToast: (String) -> Unit
) {
    val g = LocalHxGlass.current
    var subTab by rememberSaveable { mutableStateOf(0) } // 0=AI Code, 1=GitHub Build, 2=Asisten

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = g.accent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "HX AI Studio",
                        style = MaterialTheme.typography.headlineSmall,
                        color = g.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (subTab == 0 && messages.isNotEmpty()) {
                    IconButton(onClick = onClearChat) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Bersihkan chat", tint = g.textSecondary)
                    }
                }
            }

            // Sub-tab switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(g.glassFill)
                    .border(1.dp, g.glassBorder, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("AI Code", "GitHub Build", "Asisten").forEachIndexed { idx, label ->
                    val active = subTab == idx
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) g.accent.copy(alpha = 0.22f) else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { subTab = idx }
                            .testTag("ai_subtab_$idx")
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) g.accent else g.textSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (subTab) {
                0 -> CodingChatPane(
                    messages = messages,
                    streaming = streaming,
                    streamingText = streamingText,
                    aiError = aiError,
                    onSend = onSendCodingPrompt,
                    onOpenBrowserUrl = onOpenBrowserUrl,
                    onSaveNote = onSaveCodeToNote,
                    onToast = onToast
                )
                1 -> GitHubBuilderPane(
                    selectedTarget = selectedTarget,
                    ghConfig = ghConfig,
                    buildMessage = buildMessage,
                    buildLoading = buildLoading,
                    workflowRuns = workflowRuns,
                    onSelectTarget = onSelectTarget,
                    onSaveConfig = onSaveGhConfig,
                    onTriggerBuild = onTriggerBuild,
                    onRefreshRuns = onRefreshRuns,
                    getYaml = getWorkflowYaml,
                    onToast = onToast
                )
                else -> AssistantPane(
                    assistantStatus = assistantStatus,
                    guardEvents = guardEvents,
                    replyLogs = replyLogs,
                    onRunCommand = onRunAssistantCommand
                )
            }
        }
    }
}

@Composable
private fun CodingChatPane(
    messages: List<AiMessageEntity>,
    streaming: Boolean,
    streamingText: String,
    aiError: String?,
    onSend: (String) -> Unit,
    onOpenBrowserUrl: (String) -> Unit,
    onSaveNote: (String, String) -> Unit,
    onToast: (String) -> Unit
) {
    val g = LocalHxGlass.current
    val ctx = LocalContext.current
    var prompt by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, streamingText.length) {
        val total = messages.size + (if (streaming) 1 else 0)
        if (total > 0) listState.scrollToItem(total - 1)
    }

    Column(modifier = Modifier.fillMaxSize().padding(bottom = 88.dp)) {
        // Quick coding starters
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "Buatkan workflow GitHub Actions Flutter APK",
                "Buatkan layar login Kotlin Compose",
                "Setup React Native Android build release",
                "Cari docs Flutter build apk di browser"
            ).forEach { starter ->
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = g.glassFill,
                    border = androidx.compose.foundation.BorderStroke(1.dp, g.glassBorder),
                    modifier = Modifier.clickable { onSend(starter) }
                ) {
                    Text(
                        text = starter,
                        style = MaterialTheme.typography.labelSmall,
                        color = g.textPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            if (messages.isEmpty() && !streaming) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "AI Coding & Build Siap Digunakan",
                            style = MaterialTheme.typography.titleSmall,
                            color = g.accent,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Ditenagai Gemini (Firebase AI Logic). Khusus untuk generate kode Flutter, Android Native, React Native, web HTML, kontrol browser mengambang, dan pipeline GitHub Actions APK.",
                            style = MaterialTheme.typography.bodySmall,
                            color = g.textSecondary
                        )
                    }
                }
            }
            items(messages, key = { it.id }) { msg ->
                AiBubble(
                    isUser = msg.sender == "user",
                    text = msg.text,
                    onCopy = {
                        copyToClipboard(ctx, msg.text)
                        onToast("Disalin ke clipboard")
                    },
                    onSaveNote = { onSaveNote("AI Code", msg.text) },
                    onOpenBrowserUrl = onOpenBrowserUrl
                )
            }
            if (streaming) {
                item {
                    AiBubble(
                        isUser = false,
                        text = streamingText.ifBlank { "Menulis kode..." },
                        onCopy = { },
                        onSaveNote = { },
                        onOpenBrowserUrl = onOpenBrowserUrl
                    )
                }
            }
            if (!aiError.isNullOrBlank()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "⚠ $aiError",
                            style = MaterialTheme.typography.bodySmall,
                            color = g.danger
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                placeholder = { Text("Tulis perintah coding / build / buka web...") },
                maxLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = g.accent,
                    unfocusedBorderColor = g.glassBorder,
                    focusedTextColor = g.textPrimary,
                    unfocusedTextColor = g.textPrimary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_prompt_input")
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    if (prompt.isNotBlank()) {
                        onSend(prompt)
                        prompt = ""
                    }
                },
                enabled = !streaming,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = g.accent),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .size(52.dp)
                    .testTag("ai_send_btn")
            ) {
                if (streaming) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Kirim",
                        tint = if (g.isDark) g.bgTop else Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun AiBubble(
    isUser: Boolean,
    text: String,
    onCopy: () -> Unit,
    onSaveNote: () -> Unit,
    onOpenBrowserUrl: (String) -> Unit
) {
    val g = LocalHxGlass.current
    val (urlAction, searchAction) = remember(text) { SpeechAndLaunchHelper.parseAiBrowserAction(text) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        GlassCard(
            elevated = isUser,
            padding = 12.dp,
            modifier = Modifier.fillMaxWidth(if (isUser) 0.86f else 0.96f)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = if (!isUser && text.contains("```")) JetBrainsMonoFontFamily else MaterialTheme.typography.bodyMedium.fontFamily
                ),
                color = g.textPrimary
            )
            if (!isUser) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onCopy) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp), tint = g.accent)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Salin", color = g.accent, style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(onClick = onSaveNote) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(15.dp), tint = g.textSecondary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Catatan", color = g.textSecondary, style = MaterialTheme.typography.labelSmall)
                    }
                    if (urlAction != null) {
                        TextButton(onClick = { onOpenBrowserUrl(urlAction) }) {
                            Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(15.dp), tint = g.ok)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Buka Web", color = g.ok, style = MaterialTheme.typography.labelSmall)
                        }
                    } else if (searchAction != null) {
                        TextButton(onClick = {
                            onOpenBrowserUrl("https://www.google.com/search?q=${Uri.encode(searchAction)}")
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp), tint = g.ok)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Cari Web", color = g.ok, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GitHubBuilderPane(
    selectedTarget: BuildTarget,
    ghConfig: GitHubBuildConfig,
    buildMessage: String?,
    buildLoading: Boolean,
    workflowRuns: List<WorkflowRunSummary>,
    onSelectTarget: (BuildTarget) -> Unit,
    onSaveConfig: (GitHubBuildConfig) -> Unit,
    onTriggerBuild: () -> Unit,
    onRefreshRuns: () -> Unit,
    getYaml: (BuildTarget) -> String,
    onToast: (String) -> Unit
) {
    val g = LocalHxGlass.current
    val ctx = LocalContext.current
    var owner by remember(ghConfig.owner) { mutableStateOf(ghConfig.owner) }
    var repo by remember(ghConfig.repo) { mutableStateOf(ghConfig.repo) }
    var branch by remember(ghConfig.branch) { mutableStateOf(ghConfig.branch) }
    var workflow by remember(ghConfig.workflowFile) { mutableStateOf(ghConfig.workflowFile) }
    var token by remember(ghConfig.token) { mutableStateOf(ghConfig.token) }
    val yaml = remember(selectedTarget) { getYaml(selectedTarget) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(icon = Icons.Rounded.Build, title = "Target Build APK")
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BuildTarget.entries.forEach { target ->
                        val active = target == selectedTarget
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) g.accent.copy(alpha = 0.22f) else g.glassFill,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (active) g.accent else g.glassBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSelectTarget(target) }
                        ) {
                            Text(
                                text = when (target) {
                                    BuildTarget.FLUTTER -> "Flutter"
                                    BuildTarget.ANDROID_NATIVE -> "Native"
                                    BuildTarget.REACT_NATIVE -> "React N."
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) g.accent else g.textPrimary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Konfigurasi GitHub Actions", style = MaterialTheme.typography.titleSmall, color = g.textPrimary, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = owner, onValueChange = { owner = it }, label = { Text("Owner / Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(value = repo, onValueChange = { repo = it }, label = { Text("Nama Repository") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = branch, onValueChange = { branch = it }, label = { Text("Branch") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = workflow, onValueChange = { workflow = it }, label = { Text("File YAML") }, singleLine = true, modifier = Modifier.weight(1.3f))
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("GitHub PAT Token (tersimpan lokal)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onSaveConfig(GitHubBuildConfig(owner, repo, branch, workflow, token)) },
                        colors = ButtonDefaults.buttonColors(containerColor = g.glassElevated, contentColor = g.textPrimary),
                        modifier = Modifier.weight(1f)
                    ) { Text("Simpan") }
                    Button(
                        onClick = {
                            onSaveConfig(GitHubBuildConfig(owner, repo, branch, workflow, token))
                            onTriggerBuild()
                        },
                        enabled = !buildLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = g.accent, contentColor = if (g.isDark) g.bgTop else Color.White),
                        modifier = Modifier.weight(1.4f)
                    ) {
                        if (buildLoading) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Text("Trigger Build")
                    }
                }
                if (!buildMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(buildMessage, style = MaterialTheme.typography.bodySmall, color = g.textPrimary)
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Template YAML: ${selectedTarget.workflowName}",
                        style = MaterialTheme.typography.titleSmall,
                        color = g.accent,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = {
                        copyToClipboard(ctx, yaml)
                        onToast("Workflow YAML disalin")
                    }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Salin YAML", tint = g.accent)
                    }
                }
                Text(
                    text = yaml,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = g.textSecondary
                )
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Riwayat Workflow Runs", style = MaterialTheme.typography.titleSmall, color = g.textPrimary, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onRefreshRuns) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Muat ulang", tint = g.accent)
                    }
                }
                if (workflowRuns.isEmpty()) {
                    Text("Belum ada riwayat run atau belum disinkronkan.", style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                } else {
                    workflowRuns.forEach { run ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(run.name, style = MaterialTheme.typography.bodyMedium, color = g.textPrimary, fontWeight = FontWeight.SemiBold)
                                Text("${run.status} • ${run.conclusion}", style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                            }
                            GlassBadge(
                                label = run.conclusion.ifBlank { run.status },
                                accent = when (run.conclusion) {
                                    "success" -> g.ok
                                    "failure" -> g.danger
                                    else -> g.warn
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantPane(
    assistantStatus: String?,
    guardEvents: List<GuardEvent>,
    replyLogs: List<SafeReplyLog>,
    onRunCommand: (String) -> Unit
) {
    val g = LocalHxGlass.current
    var command by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(icon = Icons.Rounded.SmartToy, title = "Perintah AI Asisten")
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Contoh: \"buka wa\", \"buka youtube\", \"aktifkan mode samaran\", \"jagain layar on\", \"bales chat otomatis on\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = command,
                        onValueChange = { command = it },
                        placeholder = { Text("Ketik perintah...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (command.isNotBlank()) {
                                onRunCommand(command)
                                command = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = g.accent, contentColor = if (g.isDark) g.bgTop else Color.White)
                    ) { Text("Run") }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("buka wa", "aktifkan auto translate", "jagain layar on", "buka browser").forEach { quick ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = g.accentSoft,
                            modifier = Modifier.clickable { onRunCommand(quick) }
                        ) {
                            Text(quick, color = g.accent, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                        }
                    }
                }
                if (!assistantStatus.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(assistantStatus, style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(icon = Icons.Rounded.Shield, title = "Log Penjaga Layar")
                Spacer(modifier = Modifier.height(6.dp))
                if (guardEvents.isEmpty()) {
                    Text("Layar aman. Belum ada peringatan terdeteksi.", style = MaterialTheme.typography.bodySmall, color = g.ok)
                } else {
                    guardEvents.forEach { ev ->
                        Text(
                            text = "⚠ ${ev.message} (${ev.sourcePackage})",
                            style = MaterialTheme.typography.bodySmall,
                            color = g.danger,
                            modifier = Modifier.padding(vertical = 3.dp)
                        )
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Log Auto-Reply Aman", style = MaterialTheme.typography.titleSmall, color = g.textPrimary, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                if (replyLogs.isEmpty()) {
                    Text("Pesan sensitif (OTP/PIN/transfer/link) akan diblokir otomatis saat mode aktif.", style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                } else {
                    replyLogs.forEach { log ->
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                GlassBadge(
                                    label = if (log.isSafe) "AMAN" else "DIBLOKIR",
                                    accent = if (log.isSafe) g.ok else g.danger
                                )
                                Text(log.sender, style = MaterialTheme.typography.labelSmall, color = g.textSecondary)
                            }
                            Text("Masuk: ${log.incoming}", style = MaterialTheme.typography.bodySmall, color = g.textPrimary)
                            Text("Hasil: ${log.replyOrReason}", style = MaterialTheme.typography.bodySmall, color = if (log.isSafe) g.ok else g.danger)
                        }
                    }
                }
            }
        }
    }
}

private fun copyToClipboard(ctx: Context, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("HXKIPAFLO-X", text))
}
