package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AccountEntity
import com.example.data.RoleHierarchy
import com.example.data.StatusEntity
import com.example.ui.PrayerUiState
import com.example.ui.components.GlassBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassCircleAvatar
import com.example.ui.components.SectionHeader
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalHxGlass
import java.io.File

@Composable
fun HomeScreen(
    user: AccountEntity,
    statuses: List<StatusEntity>,
    prayerState: PrayerUiState,
    accessibilityActive: Boolean,
    stealthMode: Boolean,
    notifCount: Int,
    onOpenChat: () -> Unit,
    onOpenAiCode: () -> Unit,
    onOpenPanel: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onToggleFloatingPanel: () -> Unit,
    onViewStatus: (StatusEntity) -> Unit,
    onSearchCity: (String) -> Unit,
    onPickCity: (String, String) -> Unit,
    onRetryPrayer: () -> Unit
) {
    val g = LocalHxGlass.current
    var showCityDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Compact Brand Top Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_hxkipaflox_fg_1797681655177),
                            contentDescription = "HXKIPAFLO-X",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (stealthMode) "UTILITY HUB" else "HXKIPAFLO-X",
                                style = MaterialTheme.typography.titleMedium,
                                color = g.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Floating Accessibility Suite",
                                style = MaterialTheme.typography.bodySmall,
                                color = g.textSecondary
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (notifCount > 0) {
                            GlassBadge(label = "$notifCount", accent = g.accent)
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.testTag("home_notif_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = "Notifikasi",
                                tint = g.textPrimary
                            )
                        }
                    }
                }
            }

            // 1. Global Chat Card (inspired by attached HTML)
            item {
                GlassCard(
                    onClick = onOpenChat,
                    elevated = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_global_chat_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(g.accentSoft)
                                .border(1.dp, g.accent.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Forum,
                                contentDescription = null,
                                tint = g.accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "GLOBAL CHAT",
                                style = MaterialTheme.typography.titleMedium,
                                color = g.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Ngobrol bareng & bagikan status foto, video, atau teks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = g.textSecondary,
                                maxLines = 2
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                            contentDescription = null,
                            tint = g.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // 2. Profile & Status Strip
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassCircleAvatar(initial = user.username, size = 54.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = user.username,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = g.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = "Terverifikasi",
                                    tint = g.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                GlassBadge(label = RoleHierarchy.label(user.role))
                                Text(
                                    text = if (user.expiresAt == null) "Unlimited" else "Aktif",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (user.expiresAt == null) g.ok else g.textSecondary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(68.dp)
                                    .clickable { onOpenChat() }
                                    .testTag("home_add_status_btn")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(CircleShape)
                                        .background(g.accentSoft)
                                        .border(1.5.dp, g.accent, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Tambah status",
                                        tint = g.accent,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Status Saya",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = g.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        items(statuses.take(8), key = { it.id }) { status ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(68.dp)
                                    .clickable { onViewStatus(status) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(CircleShape)
                                        .border(2.dp, g.accent, CircleShape)
                                        .background(g.glassElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (status.mediaType == "image" && status.mediaPath.isNotBlank()) {
                                        AsyncImage(
                                            model = File(status.mediaPath),
                                            contentDescription = status.caption,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else if (status.mediaType == "video") {
                                        Icon(
                                            imageVector = Icons.Rounded.Videocam,
                                            contentDescription = "Status video",
                                            tint = g.accent
                                        )
                                    } else {
                                        Text(
                                            text = status.caption.take(4).ifEmpty { "TXT" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = g.textPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = status.username,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = g.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // 3. Accessibility Floating Panel Hero Card
            item {
                GlassCard(
                    onClick = if (accessibilityActive) onToggleFloatingPanel else onOpenAccessibilitySettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_accessibility_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background((if (accessibilityActive) g.ok else g.warn).copy(alpha = 0.16f))
                                .border(
                                    1.dp,
                                    if (accessibilityActive) g.ok else g.warn,
                                    RoundedCornerShape(14.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (accessibilityActive) Icons.Rounded.PlayArrow else Icons.Rounded.AccessibilityNew,
                                contentDescription = null,
                                tint = if (accessibilityActive) g.ok else g.warn,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "PANEL FLOATING",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = g.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                GlassBadge(
                                    label = if (accessibilityActive) "AKTIF" else "IZIN OFF",
                                    accent = if (accessibilityActive) g.ok else g.warn
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (accessibilityActive) {
                                    "Ketuk untuk membuka/menutup panel mengambang."
                                } else {
                                    "Aktifkan izin Aksesibilitas untuk overlay tanpa izin lain."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = g.textSecondary
                            )
                        }
                    }
                }
            }

            // 4. Other Actions Header & 2x2 Grid
            item {
                SectionHeader(icon = Icons.Rounded.RocketLaunch, title = "Aksi Cepat")
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        QuickActionTile(
                            category = "AI STUDIO",
                            title = "Coding & Build",
                            subtitle = "GitHub Actions APK",
                            icon = Icons.Rounded.AutoAwesome,
                            onClick = onOpenAiCode,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_action_ai")
                        )
                        QuickActionTile(
                            category = "UTILITY",
                            title = "Panel Kontrol",
                            subtitle = "Browser, Calc, Notes",
                            icon = Icons.Rounded.DashboardCustomize,
                            onClick = onOpenPanel,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_action_panel")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        QuickActionTile(
                            category = "VOICE AI",
                            title = "Translate + TTS",
                            subtitle = "Auto baca & cara baca",
                            icon = Icons.Rounded.Translate,
                            onClick = onOpenPanel,
                            modifier = Modifier.weight(1f)
                        )
                        if (RoleHierarchy.isAdmin(user.role)) {
                            QuickActionTile(
                                category = "DEVELOPER",
                                title = "Admin HTML",
                                subtitle = "Kelola akun & notif",
                                icon = Icons.Rounded.AdminPanelSettings,
                                onClick = onOpenAdmin,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_action_admin")
                            )
                        } else {
                            QuickActionTile(
                                category = "KOMUNITAS",
                                title = "Global Chat",
                                subtitle = "Status & obrolan",
                                icon = Icons.Rounded.Forum,
                                onClick = onOpenChat,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 5. Jadwal Sholat (Real MyQuran API from HTML)
            item {
                SectionHeader(
                    icon = Icons.Rounded.Mosque,
                    title = "Jadwal Sholat",
                    trailing = {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = g.glassElevated,
                            modifier = Modifier
                                .clickable { showCityDialog = true }
                                .testTag("prayer_search_city_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Cari kota",
                                    tint = g.accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Cari kota",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = g.textPrimary
                                )
                            }
                        }
                    }
                )
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    val sched = prayerState.schedule
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = sched?.cityName ?: if (prayerState.loading) "Memuat..." else "Pilih kota",
                                style = MaterialTheme.typography.titleMedium,
                                color = g.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = sched?.dateLabel ?: "Kemenag RI (MyQuran API)",
                                style = MaterialTheme.typography.bodySmall,
                                color = g.textSecondary
                            )
                        }
                        if (prayerState.loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = g.accent
                            )
                        }
                    }

                    if (prayerState.error != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = prayerState.error,
                                style = MaterialTheme.typography.bodySmall,
                                color = g.danger,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onRetryPrayer) {
                                Text("Coba lagi", color = g.accent)
                            }
                        }
                    }

                    if (sched != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        // Next prayer countdown bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(g.accentSoft)
                                .border(1.dp, g.accent.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = prayerState.nextPrayerName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = g.textPrimary,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = prayerState.nextPrayerCountdown,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    letterSpacing = 1.sp
                                ),
                                color = g.accent,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        val row1 = listOf(
                            Triple("imsak", "Imsak", sched.imsak),
                            Triple("subuh", "Subuh", sched.subuh),
                            Triple("terbit", "Terbit", sched.terbit),
                            Triple("dhuha", "Dhuha", sched.dhuha)
                        )
                        val row2 = listOf(
                            Triple("dzuhur", "Dzuhur", sched.dzuhur),
                            Triple("ashar", "Ashar", sched.ashar),
                            Triple("maghrib", "Maghrib", sched.maghrib),
                            Triple("isya", "Isya", sched.isya)
                        )
                        PrayerRow(items = row1, nextKey = prayerState.nextPrayerKey)
                        Spacer(modifier = Modifier.height(8.dp))
                        PrayerRow(items = row2, nextKey = prayerState.nextPrayerKey)
                    }
                }
            }
        }
    }

    if (showCityDialog) {
        var cityQuery by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCityDialog = false },
            containerColor = if (g.isDark) Color(0xFF0E1A2B) else Color.White,
            title = { Text("Cari Kota / Kabupaten", color = g.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = cityQuery,
                        onValueChange = {
                            cityQuery = it
                            onSearchCity(it)
                        },
                        placeholder = { Text("cth: jakarta, bengkulu, padang") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = g.accent,
                            unfocusedBorderColor = g.glassBorder,
                            focusedTextColor = g.textPrimary,
                            unfocusedTextColor = g.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (prayerState.searchingCity) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = g.accent)
                    } else if (prayerState.searchResults.isEmpty()) {
                        Text(
                            text = if (cityQuery.length < 3) "Ketik minimal 3 huruf." else "Kota tidak ditemukan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = g.textSecondary
                        )
                    } else {
                        LazyColumn(modifier = Modifier.height(220.dp)) {
                            items(prayerState.searchResults.take(20)) { city ->
                                Surface(
                                    color = g.glassFill,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                        .clickable {
                                            onPickCity(city.id, city.lokasi)
                                            showCityDialog = false
                                        }
                                ) {
                                    Text(
                                        text = city.lokasi,
                                        color = g.textPrimary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCityDialog = false }) {
                    Text("Tutup", color = g.accent)
                }
            }
        )
    }
}

@Composable
private fun QuickActionTile(
    category: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val g = LocalHxGlass.current
    GlassCard(
        onClick = onClick,
        padding = 14.dp,
        modifier = modifier
    ) {
        Text(
            text = category,
            style = MaterialTheme.typography.labelSmall,
            color = g.textSecondary,
            letterSpacing = 0.8.sp
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(g.accentSoft)
                    .border(1.dp, g.accent.copy(alpha = 0.45f), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = g.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = g.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = g.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PrayerRow(
    items: List<Triple<String, String, String>>,
    nextKey: String
) {
    val g = LocalHxGlass.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { (key, label, time) ->
            val isNext = key == nextKey
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isNext) g.accent.copy(alpha = 0.22f) else g.glassFill)
                    .border(
                        1.dp,
                        if (isNext) g.accent else g.glassBorder,
                        RoundedCornerShape(12.dp)
                    )
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isNext) g.accent else g.textSecondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = time,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = g.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
