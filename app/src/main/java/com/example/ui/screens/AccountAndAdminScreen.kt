package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.AccountEntity
import com.example.data.HxRepository
import com.example.data.NotificationEntity
import com.example.data.RoleHierarchy
import com.example.ui.components.GlassBackground
import com.example.ui.components.GlassBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassCircleAvatar
import com.example.ui.components.SectionHeader
import com.example.ui.components.ThemeSwitcherRow
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.LocalHxGlass
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AccountScreen(
    user: AccountEntity,
    themeMode: AppThemeMode,
    onThemeChange: (AppThemeMode) -> Unit,
    onSaveBio: (String) -> Unit,
    onChangePassword: (String, String, (Boolean) -> Unit) -> Unit,
    onOpenAdminHtml: () -> Unit,
    onOpenNotifications: () -> Unit,
    onLogout: () -> Unit
) {
    val g = LocalHxGlass.current
    var bio by remember(user.bio) { mutableStateOf(user.bio) }
    var showPassForm by rememberSaveable { mutableStateOf(false) }
    var oldPass by rememberSaveable { mutableStateOf("") }
    var newPass by rememberSaveable { mutableStateOf("") }
    val expiryText = remember(user.expiresAt) {
        if (user.expiresAt == null) "Unlimited (Permanen)"
        else SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")).format(Date(user.expiresAt))
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassCircleAvatar(initial = user.username, size = 60.dp)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(user.username, style = MaterialTheme.typography.titleLarge, color = g.textPrimary, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(Icons.Rounded.Verified, contentDescription = null, tint = g.accent, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                GlassBadge(label = RoleHierarchy.label(user.role))
                                Text("Exp: $expiryText", style = MaterialTheme.typography.bodySmall, color = if (user.expiresAt == null) g.ok else g.textSecondary)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it },
                        label = { Text("Bio profil") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { onSaveBio(bio) },
                        colors = ButtonDefaults.buttonColors(containerColor = g.accent, contentColor = if (g.isDark) g.bgTop else Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Simpan Bio") }
                }
            }

            if (RoleHierarchy.isAdmin(user.role)) {
                item {
                    GlassCard(
                        onClick = onOpenAdminHtml,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_admin_html_btn")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = g.accent, modifier = Modifier.size(28.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Admin Panel (HTML)", style = MaterialTheme.typography.titleSmall, color = g.textPrimary, fontWeight = FontWeight.Bold)
                                Text("Buat, perpanjang, set Unlimited & kelola semua akun via tampilan HTML.", style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                            }
                        }
                    }
                }
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(icon = Icons.Rounded.Palette, title = "Tema Aplikasi")
                    Spacer(modifier = Modifier.height(10.dp))
                    ThemeSwitcherRow(
                        selectedMode = themeMode,
                        onSelect = onThemeChange,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(icon = Icons.Rounded.Lock, title = "Keamanan Akun")
                    Spacer(modifier = Modifier.height(8.dp))
                    if (!showPassForm) {
                        Button(
                            onClick = { showPassForm = true },
                            colors = ButtonDefaults.buttonColors(containerColor = g.glassElevated, contentColor = g.textPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Ganti Password") }
                    } else {
                        OutlinedTextField(
                            value = oldPass,
                            onValueChange = { oldPass = it },
                            label = { Text("Password lama") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = newPass,
                            onValueChange = { newPass = it },
                            label = { Text("Password baru") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showPassForm = false },
                                colors = ButtonDefaults.buttonColors(containerColor = g.glassFill, contentColor = g.textPrimary),
                                modifier = Modifier.weight(1f)
                            ) { Text("Batal") }
                            Button(
                                onClick = {
                                    onChangePassword(oldPass, newPass) { ok ->
                                        if (ok) {
                                            oldPass = ""
                                            newPass = ""
                                            showPassForm = false
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = g.accent, contentColor = if (g.isDark) g.bgTop else Color.White),
                                modifier = Modifier.weight(1f)
                            ) { Text("Simpan") }
                        }
                    }
                }
            }

            item {
                GlassCard(onClick = onOpenNotifications, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Notifications, contentDescription = null, tint = g.accent)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Lihat Notifikasi & Update APK", style = MaterialTheme.typography.titleSmall, color = g.textPrimary)
                    }
                }
            }

            item {
                Button(
                    onClick = onLogout,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = g.danger.copy(alpha = 0.2f), contentColor = g.danger),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("logout_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Keluar Akun", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AdminPanelWebViewScreen(
    currentUser: AccountEntity,
    isLightTheme: Boolean,
    repo: HxRepository,
    onBack: () -> Unit,
    onDataChanged: () -> Unit
) {
    val g = LocalHxGlass.current
    BackHandler(onBack = onBack)

    GlassBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = g.textPrimary)
                }
                Text(
                    text = "Admin Panel (HTML)",
                    style = MaterialTheme.typography.titleMedium,
                    color = g.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            }

            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = true
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                view?.evaluateJavascript("if (window.refreshFromNative) window.refreshFromNative();", null)
                            }
                        }
                        addJavascriptInterface(
                            AdminJsBridge(
                                currentUser = currentUser,
                                isLightTheme = isLightTheme,
                                repo = repo,
                                onDataChanged = onDataChanged
                            ),
                            "HxAdminBridge"
                        )
                        loadUrl("file:///android_asset/admin_panel.html")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}

private class AdminJsBridge(
    private val currentUser: AccountEntity,
    private val isLightTheme: Boolean,
    private val repo: HxRepository,
    private val onDataChanged: () -> Unit
) {
    @JavascriptInterface
    fun getStateJson(): String = runBlocking {
        repo.buildAdminStateJson(currentUser, isLightTheme)
    }

    @JavascriptInterface
    fun createAccount(username: String, password: String, role: String, expiresAtStr: String): String = runBlocking {
        val expRaw = expiresAtStr.toLongOrNull() ?: 0L
        val exp = if (expRaw > 0L) expRaw else null
        val res = repo.createAccountByAdmin(currentUser, username, password, role, exp)
        if (res.isSuccess) {
            onDataChanged()
            JSONObject().put("ok", true).toString()
        } else {
            JSONObject().put("ok", false).put("error", res.exceptionOrNull()?.localizedMessage ?: "Error").toString()
        }
    }

    @JavascriptInterface
    fun extendAccount(username: String, days: Int): String = runBlocking {
        val res = repo.extendAccountByAdmin(currentUser, username, days)
        if (res.isSuccess) {
            onDataChanged()
            JSONObject().put("ok", true).toString()
        } else {
            JSONObject().put("ok", false).put("error", res.exceptionOrNull()?.localizedMessage ?: "Error").toString()
        }
    }

    @JavascriptInterface
    fun setUnlimited(username: String): String = runBlocking {
        val res = repo.setUnlimitedByAdmin(currentUser, username)
        if (res.isSuccess) {
            onDataChanged()
            JSONObject().put("ok", true).toString()
        } else {
            JSONObject().put("ok", false).put("error", res.exceptionOrNull()?.localizedMessage ?: "Error").toString()
        }
    }

    @JavascriptInterface
    fun deleteAccount(username: String): String = runBlocking {
        val res = repo.deleteAccountByAdmin(currentUser, username)
        if (res.isSuccess) {
            onDataChanged()
            JSONObject().put("ok", true).toString()
        } else {
            JSONObject().put("ok", false).put("error", res.exceptionOrNull()?.localizedMessage ?: "Error").toString()
        }
    }

    @JavascriptInterface
    fun publishNotification(type: String, title: String, body: String, url: String): String = runBlocking {
        val res = repo.publishNotification(currentUser, type, title, body, url)
        if (res.isSuccess) {
            onDataChanged()
            JSONObject().put("ok", true).toString()
        } else {
            JSONObject().put("ok", false).put("error", res.exceptionOrNull()?.localizedMessage ?: "Error").toString()
        }
    }

    @JavascriptInterface
    fun deleteNotification(id: String): String = runBlocking {
        repo.deleteNotification(id)
        onDataChanged()
        JSONObject().put("ok", true).toString()
    }
}

@Composable
fun NotificationsOverlayScreen(
    notifications: List<NotificationEntity>,
    onBack: () -> Unit
) {
    val g = LocalHxGlass.current
    val fmt = remember { SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.forLanguageTag("id-ID")) }
    BackHandler(onBack = onBack)

    GlassBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = g.textPrimary)
                }
                Text("Notifikasi & Update", style = MaterialTheme.typography.titleLarge, color = g.textPrimary, fontWeight = FontWeight.Bold)
            }
            LazyColumn(
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (notifications.isEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Belum ada notifikasi.", style = MaterialTheme.typography.bodyMedium, color = g.textSecondary)
                        }
                    }
                }
                items(notifications, key = { it.id }) { notif ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Campaign, contentDescription = null, tint = g.accent, modifier = Modifier.size(18.dp))
                            Text(notif.title, style = MaterialTheme.typography.titleSmall, color = g.textPrimary, fontWeight = FontWeight.Bold)
                            GlassBadge(label = notif.type)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(notif.body, style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(fmt.format(Date(notif.timestamp)), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                    }
                }
            }
        }
    }
}
