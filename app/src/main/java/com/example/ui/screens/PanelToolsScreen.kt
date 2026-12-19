package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.TranslationResult
import com.example.data.FloatingSettings
import com.example.data.NoteEntity
import com.example.service.FloatingCommand
import com.example.service.SpeechAndLaunchHelper
import com.example.ui.components.GlassBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalHxGlass

@Composable
fun PanelToolsScreen(
    accessibilityActive: Boolean,
    settings: FloatingSettings,
    notes: List<NoteEntity>,
    translationResult: TranslationResult?,
    translating: Boolean,
    translateError: String?,
    onOpenAccessibilitySettings: () -> Unit,
    onDispatchFloating: (FloatingCommand) -> Unit,
    onUpdateSettings: ((FloatingSettings) -> FloatingSettings) -> Unit,
    onTranslate: (String) -> Unit,
    onSpeak: (String, String) -> Unit,
    onSaveNote: (String, String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onToast: (String) -> Unit
) {
    val g = LocalHxGlass.current
    val ctx = LocalContext.current
    var translateInput by rememberSaveable { mutableStateOf("") }
    var noteTitle by rememberSaveable { mutableStateOf("") }
    var noteContent by rememberSaveable { mutableStateOf("") }
    var downloadUrl by rememberSaveable { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.DashboardCustomize, contentDescription = null, tint = g.accent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Panel Floating & Tools",
                        style = MaterialTheme.typography.headlineSmall,
                        color = g.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Accessibility status card
            item {
                GlassCard(
                    onClick = if (accessibilityActive) {
                        { onDispatchFloating(FloatingCommand.TogglePanel) }
                    } else onOpenAccessibilitySettings,
                    elevated = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AccessibilityNew,
                            contentDescription = null,
                            tint = if (accessibilityActive) g.ok else g.warn,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Izin Aksesibilitas", style = MaterialTheme.typography.titleSmall, color = g.textPrimary, fontWeight = FontWeight.Bold)
                                GlassBadge(
                                    label = if (accessibilityActive) "AKTIF" else "BELUM AKTIF",
                                    accent = if (accessibilityActive) g.ok else g.warn
                                )
                            }
                            Text(
                                text = if (accessibilityActive) "Ketuk untuk tampilkan / sembunyikan Panel Floating." else "Wajib diaktifkan agar panel mengambang berjalan di atas aplikasi lain.",
                                style = MaterialTheme.typography.bodySmall,
                                color = g.textSecondary
                            )
                        }
                    }
                }
            }

            // Launchers Grid (All requested floating tools)
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Buka Modul Mengambang", style = MaterialTheme.typography.titleSmall, color = g.accent, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(10.dp))
                    val rows = listOf(
                        listOf(
                            Triple("Browser", Icons.Rounded.Public, FloatingCommand.OpenBrowser("https://www.google.com")),
                            Triple("Kalkulator", Icons.Rounded.Calculate, FloatingCommand.OpenCalculator)
                        ),
                        listOf(
                            Triple("Catatan", Icons.Rounded.EditNote, FloatingCommand.OpenNotes),
                            Triple("AI Code", Icons.Rounded.AutoAwesome, FloatingCommand.OpenAi)
                        ),
                        listOf(
                            Triple("Translate", Icons.Rounded.Translate, FloatingCommand.OpenTranslate),
                            Triple("AIO Download", Icons.Rounded.Download, FloatingCommand.OpenDownloader)
                        ),
                        listOf(
                            Triple("Crop Text", Icons.Rounded.CropFree, FloatingCommand.StartCrop("text")),
                            Triple("Crop Image", Icons.Rounded.ImageSearch, FloatingCommand.StartCrop("image"))
                        )
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rows.forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { (label, icon, cmd) ->
                                    LauncherChip(
                                        label = label,
                                        icon = icon,
                                        onClick = { onDispatchFloating(cmd) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Smart Toggles
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(icon = Icons.Rounded.Security, title = "Saklar Pintar")
                    Spacer(modifier = Modifier.height(8.dp))
                    ToggleRow(
                        title = "Auto Translate Layar",
                        subtitle = "Terjemahkan teks layar otomatis saat aktif",
                        checked = settings.autoTranslate,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(autoTranslate = v) } }
                    )
                    ToggleRow(
                        title = "Auto Bacakan (TTS)",
                        subtitle = "Bacakan hasil terjemahan dengan suara",
                        checked = settings.autoSpeakTranslate,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(autoSpeakTranslate = v) } }
                    )
                    ToggleRow(
                        title = "Mode Samaran",
                        subtitle = "Ubah bubble jadi titik samar & sembunyikan judul",
                        checked = settings.stealthMode,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(stealthMode = v) } }
                    )
                    ToggleRow(
                        title = "Jagain Layar (Screen Guard)",
                        subtitle = "Deteksi kata penipuan, OTP, judi & link berisiko",
                        checked = settings.screenGuard,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(screenGuard = v) } }
                    )
                    ToggleRow(
                        title = "Bales Chat Otomatis Aman",
                        subtitle = "Blokir balasan otomatis untuk pesan sensitif/berbahaya",
                        checked = settings.safeAutoReply,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(safeAutoReply = v) } }
                    )
                }
            }

            // Translate + Pronunciation + Auto-Read Studio
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(icon = Icons.Rounded.Translate, title = "Translate & Cara Baca")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = translateInput,
                        onValueChange = { translateInput = it },
                        placeholder = { Text("Masukkan teks bahasa apa saja...") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("translate_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onTranslate(translateInput) },
                            enabled = !translating,
                            colors = ButtonDefaults.buttonColors(containerColor = g.accent, contentColor = if (g.isDark) g.bgTop else Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("translate_submit_btn")
                        ) {
                            if (translating) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            else Text("Terjemahkan")
                        }
                        if (translationResult != null) {
                            Button(
                                onClick = { onSpeak(translationResult.translatedText, translationResult.speechLocale) },
                                colors = ButtonDefaults.buttonColors(containerColor = g.glassElevated, contentColor = g.textPrimary)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Bacakan", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Bacakan")
                            }
                        }
                    }
                    if (!translateError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("⚠ $translateError", color = g.danger, style = MaterialTheme.typography.bodySmall)
                    }
                    if (translationResult != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(g.accentSoft)
                                .padding(12.dp)
                        ) {
                            Text("Bahasa asal: ${translationResult.detectedLanguage}", style = MaterialTheme.typography.labelSmall, color = g.accent)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(translationResult.translatedText, style = MaterialTheme.typography.bodyLarge, color = g.textPrimary, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Cara baca: ${translationResult.pronunciation}", style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                        }
                    }
                }
            }

            // AIO Downloader
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(icon = Icons.Rounded.Download, title = "AIO Downloader")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = downloadUrl,
                        onValueChange = { downloadUrl = it },
                        placeholder = { Text("Tempel URL langsung (https://...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            SpeechAndLaunchHelper.enqueueDownload(ctx, downloadUrl)
                                .onSuccess {
                                    onToast("Unduhan dimulai (#$it) di folder Downloads")
                                    downloadUrl = ""
                                }
                                .onFailure { onToast(it.localizedMessage ?: "URL tidak valid") }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = g.accent, contentColor = if (g.isDark) g.bgTop else Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Download ke Folder Downloads")
                    }
                }
            }

            // Notes
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(icon = Icons.Rounded.EditNote, title = "Catatan Cepat")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = noteTitle,
                        onValueChange = { noteTitle = it },
                        placeholder = { Text("Judul") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = noteContent,
                        onValueChange = { noteContent = it },
                        placeholder = { Text("Isi catatan (tersinkron dengan catatan mengambang)...") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            onSaveNote(noteTitle, noteContent)
                            noteTitle = ""
                            noteContent = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = g.accent, contentColor = if (g.isDark) g.bgTop else Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Simpan Catatan") }
                }
            }

            items(notes, key = { it.id }) { note ->
                GlassCard(modifier = Modifier.fillMaxWidth(), padding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(note.title, style = MaterialTheme.typography.titleSmall, color = g.accent, fontWeight = FontWeight.Bold)
                            Text(note.content, style = MaterialTheme.typography.bodySmall, color = g.textPrimary, maxLines = 4)
                        }
                        IconButton(onClick = { onDeleteNote(note.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus catatan", tint = g.danger)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LauncherChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val g = LocalHxGlass.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(g.glassFill)
            .border(1.dp, g.glassBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = g.accent, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = g.textPrimary, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val g = LocalHxGlass.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = g.textPrimary, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = g.accent
            )
        )
    }
}
