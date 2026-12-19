package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

sealed interface LoginResult {
    data class Success(val account: AccountEntity) : LoginResult
    data class Error(val message: String) : LoginResult
}

object RoleHierarchy {
    val creatableRoles = mapOf(
        "developer" to listOf("owner", "reseller", "member"),
        "owner" to listOf("reseller", "member"),
        "reseller" to listOf("member"),
        "member" to emptyList()
    )

    fun label(role: String): String = when (role.lowercase()) {
        "developer" -> "Developer"
        "owner" -> "Owner"
        "reseller" -> "Reseller"
        else -> "Member"
    }

    fun isAdmin(role: String): Boolean = role.lowercase() in setOf("developer", "owner", "reseller")
}

class HxRepository(
    private val context: Context,
    private val dao: AppDao,
    val prefs: PrefsManager
) {
    val accountsFlow: Flow<List<AccountEntity>> = dao.observeAccounts()
    val chatMessagesFlow: Flow<List<ChatMessageEntity>> = dao.observeChatMessages()
    val statusesFlow: Flow<List<StatusEntity>> = dao.observeStatuses()
    val notesFlow: Flow<List<NoteEntity>> = dao.observeNotes()
    val notificationsFlow: Flow<List<NotificationEntity>> = dao.observeNotifications()

    fun observeAiMessages(mode: String): Flow<List<AiMessageEntity>> = dao.observeAiMessages(mode)

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        val existingDev = dao.findAccount("yansz")
        if (existingDev == null) {
            val salt = CryptoUtil.randomSaltHex()
            val hash = CryptoUtil.hashPassword(salt, "1")
            dao.upsertAccount(
                AccountEntity(
                    username = "yansz",
                    role = "developer",
                    salt = salt,
                    passwordHash = hash,
                    createdBy = "system",
                    expiresAt = null, // Unlimited
                    bio = "Developer Utama HXKIPAFLO-X",
                    isSeed = true
                )
            )
        }
        val existingNotifs = dao.getAllNotifications()
        if (existingNotifs.isEmpty()) {
            dao.upsertNotification(
                NotificationEntity(
                    id = "n_welcome",
                    type = "info",
                    title = "Selamat datang di HXKIPAFLO-X",
                    body = "Aktifkan izin Aksesibilitas untuk menampilkan panel mengambang all-in-one dengan Browser, Kalkulator, AI Code, Translate Auto-Bacakan, Crop Layar, dan Mode Samaran.",
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun login(username: String, password: String): LoginResult = withContext(Dispatchers.IO) {
        val cleanUser = username.trim()
        if (cleanUser.isEmpty() || password.isEmpty()) {
            return@withContext LoginResult.Error("Isi username dan password.")
        }
        ensureSeeded()
        val acc = dao.findAccount(cleanUser)
            ?: return@withContext LoginResult.Error("Username atau password salah.")

        if (!CryptoUtil.verifyPassword(acc.salt, password, acc.passwordHash)) {
            return@withContext LoginResult.Error("Username atau password salah.")
        }
        if (acc.expiresAt != null && acc.expiresAt <= System.currentTimeMillis()) {
            return@withContext LoginResult.Error("Masa aktif akun sudah habis. Hubungi developer.")
        }
        prefs.setLoggedInUsername(acc.username)
        LoginResult.Success(acc)
    }

    suspend fun restoreSession(): AccountEntity? = withContext(Dispatchers.IO) {
        ensureSeeded()
        val saved = prefs.getLoggedInUsername() ?: return@withContext null
        val acc = dao.findAccount(saved) ?: return@withContext null
        if (acc.expiresAt != null && acc.expiresAt <= System.currentTimeMillis()) {
            prefs.setLoggedInUsername(null)
            return@withContext null
        }
        acc
    }

    fun logout() {
        prefs.setLoggedInUsername(null)
    }

    suspend fun changePassword(username: String, oldPass: String, newPass: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (newPass.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Password baru tidak boleh kosong."))
            val acc = dao.findAccount(username) ?: return@withContext Result.failure(IllegalStateException("Akun tidak ditemukan."))
            if (!CryptoUtil.verifyPassword(acc.salt, oldPass, acc.passwordHash)) {
                return@withContext Result.failure(IllegalArgumentException("Password lama salah."))
            }
            val newSalt = CryptoUtil.randomSaltHex()
            val newHash = CryptoUtil.hashPassword(newSalt, newPass)
            dao.updateAccount(acc.copy(salt = newSalt, passwordHash = newHash))
            Result.success(Unit)
        }

    suspend fun updateBio(username: String, bio: String) = withContext(Dispatchers.IO) {
        val acc = dao.findAccount(username) ?: return@withContext
        dao.updateAccount(acc.copy(bio = bio.take(160)))
    }

    // Admin actions bridged with HTML Admin Panel
    suspend fun createAccountByAdmin(
        actor: AccountEntity,
        newUsername: String,
        password: String,
        role: String,
        expiresAt: Long?
    ): Result<AccountEntity> = withContext(Dispatchers.IO) {
        val allowed = RoleHierarchy.creatableRoles[actor.role] ?: emptyList()
        if (role !in allowed) {
            return@withContext Result.failure(IllegalAccessException("Role ${actor.role} tidak boleh membuat role $role."))
        }
        val clean = newUsername.trim()
        if (!Regex("^[a-zA-Z0-9_]{3,24}$").matches(clean)) {
            return@withContext Result.failure(IllegalArgumentException("Username harus 3-24 karakter (huruf, angka, _)."))
        }
        if (password.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Password wajib diisi."))
        }
        if (dao.findAccount(clean) != null) {
            return@withContext Result.failure(IllegalArgumentException("Username sudah dipakai."))
        }
        val safeExpiry = if (actor.role == "developer") expiresAt else (expiresAt ?: (System.currentTimeMillis() + 30L * 86_400_000L))
        val salt = CryptoUtil.randomSaltHex()
        val acc = AccountEntity(
            username = clean,
            role = role,
            salt = salt,
            passwordHash = CryptoUtil.hashPassword(salt, password),
            createdBy = actor.username,
            expiresAt = safeExpiry
        )
        dao.upsertAccount(acc)
        Result.success(acc)
    }

    suspend fun extendAccountByAdmin(actor: AccountEntity, targetUser: String, days: Int): Result<Unit> =
        withContext(Dispatchers.IO) {
            val target = dao.findAccount(targetUser) ?: return@withContext Result.failure(IllegalArgumentException("Akun tidak ditemukan."))
            if (target.isSeed) return@withContext Result.failure(IllegalAccessException("Akun utama tidak bisa diubah."))
            if (actor.role != "developer" && target.createdBy != actor.username) {
                return@withContext Result.failure(IllegalAccessException("Tidak ada izin mengelola akun ini."))
            }
            val base = maxOf(target.expiresAt ?: System.currentTimeMillis(), System.currentTimeMillis())
            dao.updateAccount(target.copy(expiresAt = base + days.toLong() * 86_400_000L))
            Result.success(Unit)
        }

    suspend fun setUnlimitedByAdmin(actor: AccountEntity, targetUser: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (actor.role != "developer") {
                return@withContext Result.failure(IllegalAccessException("Hanya Developer yang bisa set Unlimited."))
            }
            val target = dao.findAccount(targetUser) ?: return@withContext Result.failure(IllegalArgumentException("Akun tidak ditemukan."))
            dao.updateAccount(target.copy(expiresAt = null))
            Result.success(Unit)
        }

    suspend fun deleteAccountByAdmin(actor: AccountEntity, targetUser: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val target = dao.findAccount(targetUser) ?: return@withContext Result.failure(IllegalArgumentException("Akun tidak ditemukan."))
            if (target.isSeed || target.username.equals(actor.username, ignoreCase = true)) {
                return@withContext Result.failure(IllegalAccessException("Akun utama atau akun sendiri tidak dapat dihapus."))
            }
            if (actor.role != "developer" && target.createdBy != actor.username) {
                return@withContext Result.failure(IllegalAccessException("Tidak ada izin menghapus akun ini."))
            }
            dao.deleteAccount(target.username)
            Result.success(Unit)
        }

    suspend fun publishNotification(actor: AccountEntity, type: String, title: String, body: String, url: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (actor.role != "developer") {
                return@withContext Result.failure(IllegalAccessException("Hanya Developer yang bisa kirim notifikasi."))
            }
            if (title.isBlank()) return@withContext Result.failure(IllegalArgumentException("Judul wajib diisi."))
            val safeUrl = url.trim().takeIf { it.startsWith("https://") || it.startsWith("http://") }.orEmpty()
            dao.upsertNotification(
                NotificationEntity(
                    id = "n_${UUID.randomUUID().toString().take(8)}",
                    type = if (type == "apk") "apk" else "info",
                    title = title.trim().take(80),
                    body = body.trim().take(300),
                    url = safeUrl,
                    timestamp = System.currentTimeMillis()
                )
            )
            Result.success(Unit)
        }

    suspend fun deleteNotification(id: String) = withContext(Dispatchers.IO) {
        dao.deleteNotification(id)
    }

    suspend fun buildAdminStateJson(currentUser: AccountEntity, isLightTheme: Boolean): String =
        withContext(Dispatchers.IO) {
            val allAccounts = dao.getAllAccounts().filter {
                currentUser.role == "developer" || it.createdBy == currentUser.username || it.username == currentUser.username
            }
            val notifs = dao.getAllNotifications()

            val accArray = JSONArray()
            allAccounts.forEach { a ->
                accArray.put(
                    JSONObject().apply {
                        put("username", a.username)
                        put("role", a.role)
                        put("createdBy", a.createdBy)
                        put("createdAt", a.createdAt)
                        if (a.expiresAt != null) put("expiresAt", a.expiresAt) else put("expiresAt", JSONObject.NULL)
                        put("isSeed", a.isSeed)
                    }
                )
            }
            val notifArray = JSONArray()
            notifs.forEach { n ->
                notifArray.put(
                    JSONObject().apply {
                        put("id", n.id)
                        put("type", n.type)
                        put("title", n.title)
                        put("body", n.body)
                        put("url", n.url)
                        put("timestamp", n.timestamp)
                    }
                )
            }
            JSONObject().apply {
                put("currentUsername", currentUser.username)
                put("currentRole", currentUser.role)
                put("theme", if (isLightTheme) "light" else "dark")
                put("accounts", accArray)
                put("notifications", notifArray)
            }.toString()
        }

    // Chat
    suspend fun sendChatMessage(user: AccountEntity, text: String) = withContext(Dispatchers.IO) {
        val clean = text.trim()
        if (clean.isEmpty()) return@withContext
        dao.insertChatMessage(
            ChatMessageEntity(
                username = user.username,
                role = user.role,
                text = clean.take(600),
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteChatMessage(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteChatMessage(id)
    }

    // Statuses (Text / Photo / Video)
    suspend fun postStatus(
        user: AccountEntity,
        mediaType: String,
        caption: String,
        pickedUri: Uri?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        var savedPath = ""
        if (pickedUri != null) {
            val dir = File(context.filesDir, "status_media").apply { mkdirs() }
            val ext = if (mediaType == "video") "mp4" else "jpg"
            val dest = File(dir, "status_${System.currentTimeMillis()}.$ext")
            val copied = runCatching {
                context.contentResolver.openInputStream(pickedUri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                } ?: throw IllegalStateException("Gagal membuka file media.")
            }
            if (copied.isFailure) return@withContext Result.failure(copied.exceptionOrNull()!!)
            savedPath = dest.absolutePath
        }
        if (caption.isBlank() && savedPath.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Isi teks atau pilih foto/video."))
        }
        dao.insertStatus(
            StatusEntity(
                username = user.username,
                role = user.role,
                mediaType = if (savedPath.isEmpty()) "text" else mediaType,
                caption = caption.trim().take(500),
                mediaPath = savedPath,
                timestamp = System.currentTimeMillis()
            )
        )
        Result.success(Unit)
    }

    suspend fun deleteStatus(status: StatusEntity) = withContext(Dispatchers.IO) {
        if (status.mediaPath.isNotEmpty()) {
            runCatching { File(status.mediaPath).delete() }
        }
        dao.deleteStatus(status.id)
    }

    // Notes
    suspend fun saveNote(id: Long = 0, title: String, content: String): Long = withContext(Dispatchers.IO) {
        dao.upsertNote(
            NoteEntity(
                id = id,
                title = title.trim().ifEmpty { "Catatan" },
                content = content,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun getAllNotes(): List<NoteEntity> = withContext(Dispatchers.IO) {
        dao.getAllNotes()
    }

    suspend fun deleteNote(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteNote(id)
    }

    // AI Chat History
    suspend fun saveAiMessage(sender: String, text: String, mode: String) = withContext(Dispatchers.IO) {
        dao.insertAiMessage(
            AiMessageEntity(
                sender = sender,
                text = text,
                mode = mode,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearAiMessages(mode: String) = withContext(Dispatchers.IO) {
        dao.clearAiMessages(mode)
    }
}
