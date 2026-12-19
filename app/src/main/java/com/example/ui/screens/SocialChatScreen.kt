package com.example.ui.screens

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.data.AccountEntity
import com.example.data.ChatMessageEntity
import com.example.data.RoleHierarchy
import com.example.data.StatusEntity
import com.example.ui.components.GlassBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassCircleAvatar
import com.example.ui.theme.LocalHxGlass
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SocialChatScreen(
    user: AccountEntity,
    messages: List<ChatMessageEntity>,
    statuses: List<StatusEntity>,
    onSendMessage: (String) -> Unit,
    onDeleteMessage: (Long) -> Unit,
    onPostStatus: (String, String, Uri?) -> Unit,
    onDeleteStatus: (StatusEntity) -> Unit,
    onViewStatus: (StatusEntity) -> Unit
) {
    val g = LocalHxGlass.current
    var subTab by rememberSaveable { mutableStateOf(0) } // 0=Global Chat, 1=Status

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
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Forum, contentDescription = null, tint = g.accent)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Global Chat & Status",
                    style = MaterialTheme.typography.headlineSmall,
                    color = g.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(g.glassFill)
                    .border(1.dp, g.glassBorder, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("Global Chat", "Status Akun").forEachIndexed { idx, label ->
                    val active = subTab == idx
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) g.accent.copy(alpha = 0.22f) else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { subTab = idx }
                            .testTag("social_tab_$idx")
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

            if (subTab == 0) {
                GlobalChatPane(
                    user = user,
                    messages = messages,
                    onSendMessage = onSendMessage,
                    onDeleteMessage = onDeleteMessage
                )
            } else {
                StatusFeedPane(
                    user = user,
                    statuses = statuses,
                    onPostStatus = onPostStatus,
                    onDeleteStatus = onDeleteStatus,
                    onViewStatus = onViewStatus
                )
            }
        }
    }
}

@Composable
private fun GlobalChatPane(
    user: AccountEntity,
    messages: List<ChatMessageEntity>,
    onSendMessage: (String) -> Unit,
    onDeleteMessage: (Long) -> Unit
) {
    val g = LocalHxGlass.current
    var draft by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.scrollToItem(messages.size - 1)
    }

    Column(modifier = Modifier.fillMaxSize().padding(bottom = 88.dp)) {
        Text(
            text = "Mode lokal perangkat (Room DB). Semua akun di perangkat ini terhubung ke ruang obrolan yang sama.",
            style = MaterialTheme.typography.bodySmall,
            color = g.textSecondary
        )
        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Belum ada pesan. Mulai obrolan pertama!", style = MaterialTheme.typography.bodyMedium, color = g.textSecondary)
                    }
                }
            }
            items(messages, key = { it.id }) { msg ->
                val isSelf = msg.username.equals(user.username, ignoreCase = true)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (isSelf) Alignment.End else Alignment.Start
                ) {
                    GlassCard(
                        elevated = isSelf,
                        padding = 12.dp,
                        modifier = Modifier.fillMaxWidth(0.84f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(msg.username, style = MaterialTheme.typography.labelLarge, color = g.accent, fontWeight = FontWeight.Bold)
                                GlassBadge(label = RoleHierarchy.label(msg.role))
                            }
                            Text(timeFmt.format(Date(msg.timestamp)), style = MaterialTheme.typography.labelSmall, color = g.textSecondary)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
                        if (isSelf || user.role == "developer") {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                IconButton(onClick = { onDeleteMessage(msg.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus pesan", tint = g.danger, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Tulis pesan global...") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = g.accent,
                    unfocusedBorderColor = g.glassBorder,
                    focusedTextColor = g.textPrimary,
                    unfocusedTextColor = g.textPrimary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_input")
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    if (draft.isNotBlank()) {
                        onSendMessage(draft)
                        draft = ""
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = g.accent),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .size(52.dp)
                    .testTag("chat_send_btn")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Kirim", tint = if (g.isDark) g.bgTop else Color.White)
            }
        }
    }
}

@Composable
private fun StatusFeedPane(
    user: AccountEntity,
    statuses: List<StatusEntity>,
    onPostStatus: (String, String, Uri?) -> Unit,
    onDeleteStatus: (StatusEntity) -> Unit,
    onViewStatus: (StatusEntity) -> Unit
) {
    val g = LocalHxGlass.current
    var caption by rememberSaveable { mutableStateOf("") }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var pickedType by remember { mutableStateOf("text") }
    val fmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            pickedUri = uri
            pickedType = "image"
        }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            pickedUri = uri
            pickedType = "video"
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                Text("Buat Status (Teks, Foto, atau Video)", style = MaterialTheme.typography.titleSmall, color = g.accent, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    placeholder = { Text("Apa yang sedang kamu kerjakan?") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (pickedUri != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        GlassBadge(label = if (pickedType == "video") "VIDEO DIPILIH" else "FOTO DIPILIH", accent = g.ok)
                        IconButton(onClick = { pickedUri = null; pickedType = "text" }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Batal media", tint = g.danger)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = g.glassFill,
                        modifier = Modifier
                            .clickable {
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                            .testTag("status_pick_photo")
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Foto", tint = g.accent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Foto", style = MaterialTheme.typography.labelMedium, color = g.textPrimary)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = g.glassFill,
                        modifier = Modifier
                            .clickable {
                                videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            }
                            .testTag("status_pick_video")
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Videocam, contentDescription = "Video", tint = g.accent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Video", style = MaterialTheme.typography.labelMedium, color = g.textPrimary)
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Button(
                        onClick = {
                            onPostStatus(pickedType, caption, pickedUri)
                            caption = ""
                            pickedUri = null
                            pickedType = "text"
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = g.accent, contentColor = if (g.isDark) g.bgTop else Color.White)
                    ) {
                        Text("Posting")
                    }
                }
            }
        }

        if (statuses.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.TextFields, contentDescription = null, tint = g.textSecondary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Belum ada status. Bagikan teks, foto, atau video!", style = MaterialTheme.typography.bodyMedium, color = g.textSecondary)
                    }
                }
            }
        }

        items(statuses, key = { it.id }) { status ->
            GlassCard(
                onClick = { onViewStatus(status) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassCircleAvatar(initial = status.username, size = 38.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(status.username, style = MaterialTheme.typography.titleSmall, color = g.textPrimary, fontWeight = FontWeight.Bold)
                            Text("${RoleHierarchy.label(status.role)} • ${fmt.format(Date(status.timestamp))}", style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                        }
                    }
                    if (status.username == user.username || user.role == "developer") {
                        IconButton(onClick = { onDeleteStatus(status) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus status", tint = g.danger)
                        }
                    }
                }
                if (status.caption.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(status.caption, style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
                }
                if (status.mediaType == "image" && status.mediaPath.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    AsyncImage(
                        model = File(status.mediaPath),
                        contentDescription = status.caption,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                } else if (status.mediaType == "video" && status.mediaPath.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(90.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(g.accentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Videocam, contentDescription = null, tint = g.accent)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Ketuk untuk memutar video status", color = g.accent, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatusViewerScreen(
    status: StatusEntity,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        when (status.mediaType) {
            "image" -> AsyncImage(
                model = File(status.mediaPath),
                contentDescription = status.caption,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            "video" -> AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoURI(Uri.fromFile(File(status.mediaPath)))
                        val controller = MediaController(ctx)
                        controller.setAnchorView(this)
                        setMediaController(controller)
                        start()
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            else -> Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(status.caption, style = MaterialTheme.typography.headlineSmall, color = Color.White)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            Text(
                text = status.username,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }

        if (status.mediaType != "text" && status.caption.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(16.dp)
            ) {
                Text(status.caption, color = Color.White, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
