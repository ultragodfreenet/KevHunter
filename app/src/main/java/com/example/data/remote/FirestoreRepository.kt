package com.example.data.remote

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirestoreRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to access KevHunter cloud features.")
    }

    fun isCurrentUserBootstrappedAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals("kelvinhappy24@gmail.com", ignoreCase = true) && user.isEmailVerified
    }

    suspend fun ensureUserProfile(): Result<UserProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val rawName = auth.currentUser?.displayName?.trim().orEmpty()
                    .ifBlank { "Hunter_${uid.take(5)}" }
                    .take(32)
                val photo = auth.currentUser?.photoUrl?.toString()?.take(500)
                val payload = mapOf(
                    "userId" to uid,
                    "username" to rawName,
                    "photoUrl" to photo,
                    "bio" to "KevHunter network explorer.",
                    "reputation" to 0L,
                    "xp" to 0L,
                    "badges" to listOf("Newcomer"),
                    "postsCount" to 0L,
                    "configsCount" to 0L,
                    "role" to "USER",
                    "suspended" to false,
                    "online" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
                val created = docRef.get().await()
                Result.success(
                    created.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: UserProfile(id = uid, userId = uid, username = rawName)
                )
            } else {
                Result.success(
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: UserProfile(id = uid, userId = uid)
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        val activeUid = auth.currentUser?.uid ?: return@flow
        if (uid.isBlank()) return@flow
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid).snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamError(error, activeUid, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeUsersForAdmin(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection("users").limit(100).snapshots()
                .map { snap -> snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun updateOwnProfile(username: String, bio: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val cleanName = username.trim().take(32)
            require(cleanName.length >= 2) { "Username must be at least 2 characters." }
            db.collection("users").document(uid).update(
                mapOf(
                    "username" to cleanName,
                    "bio" to bio.trim().take(240),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSetUserSuspended(targetUid: String, suspended: Boolean): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            requireUserId()
            db.collection("users").document(targetUid).update(
                mapOf("suspended" to suspended, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- LIVE CHANNEL MESSAGES ---
    fun observeMessages(channelId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "channels/$channelId/messages"
        emitAll(
            db.collection("channels").document(channelId).collection("messages")
                .whereEqualTo("channelId", channelId)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun sendMessage(
        channelId: String,
        username: String,
        photoUrl: String?,
        text: String,
        replyTo: ChatMessage? = null,
        configId: String? = null
    ): Result<Unit> {
        val path = "channels/$channelId/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim()
            require(cleanText.isNotEmpty() && cleanText.length <= 1000) { "Message must be 1–1000 characters." }
            val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val docRef = db.collection("channels").document(channelId).collection("messages").document(msgId)
            val payload = mapOf(
                "channelId" to channelId,
                "userId" to uid,
                "username" to username.trim().take(32).ifBlank { "Operator" },
                "photoUrl" to photoUrl?.take(500),
                "text" to cleanText,
                "replyToId" to replyTo?.id?.takeIf { it.isNotBlank() },
                "replyToUsername" to replyTo?.username?.take(32),
                "replyToSnippet" to replyTo?.text?.take(120),
                "configId" to configId?.takeIf { it.isNotBlank() },
                "removed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            runCatching {
                db.collection("users").document(uid).update(
                    mapOf(
                        "postsCount" to FieldValue.increment(1L),
                        "xp" to FieldValue.increment(5L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(channelId: String, message: ChatMessage, emoji: String): Result<Unit> {
        val path = "channels/$channelId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            val updated = message.reactions.toMutableMap()
            val currentList = updated[emoji]?.toMutableList() ?: mutableListOf()
            if (currentList.contains(uid)) currentList.remove(uid) else currentList.add(uid)
            if (currentList.isEmpty()) updated.remove(emoji) else updated[emoji] = currentList
            db.collection("channels").document(channelId).collection("messages").document(message.id)
                .update(mapOf("reactions" to updated, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeMessage(channelId: String, messageId: String): Result<Unit> {
        val path = "channels/$channelId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("channels").document(channelId).collection("messages").document(messageId)
                .update(
                    mapOf(
                        "text" to "[Message removed]",
                        "removed" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- BLOCK LIST ---
    fun observeBlockedUsers(): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/blocked_users"
        emitAll(
            db.collection("users").document(uid).collection("blocked_users").snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .catch { error ->
                    logStreamError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun blockUser(blockedUid: String, blockedUsername: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/blocked_users/$blockedUid"
        return try {
            db.collection("users").document(uid).collection("blocked_users").document(blockedUid)
                .set(
                    mapOf(
                        "blockedUserId" to blockedUid,
                        "blockedUsername" to blockedUsername.take(40),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- ANNOUNCEMENTS ---
    fun observeAnnouncements(): Flow<List<Announcement>> = flow {
        val uid = requireUserId()
        val path = "announcements"
        emitAll(
            db.collection("announcements")
                .whereIn("severity", listOf("INFO", "UPDATE", "ALERT"))
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun publishAnnouncement(title: String, body: String, severity: String): Result<Unit> {
        val path = "announcements"
        return try {
            val uid = requireUserId()
            val id = "ann_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            db.collection("announcements").document(id).set(
                mapOf(
                    "authorId" to uid,
                    "title" to title.trim().take(120),
                    "body" to body.trim().take(2000),
                    "severity" to severity,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- ZERO-RATED DIRECTORY ---
    fun observeVerifiedSites(): Flow<List<ZeroRatedSite>> = flow {
        val uid = requireUserId()
        val path = "zero_rated_sites"
        emitAll(
            db.collection("zero_rated_sites")
                .whereEqualTo("verificationStatus", "VERIFIED")
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ZeroRatedSite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    logStreamError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAllSitesForAdmin(): Flow<List<ZeroRatedSite>> = flow {
        val uid = requireUserId()
        val path = "zero_rated_sites"
        emitAll(
            db.collection("zero_rated_sites").limit(100).snapshots()
                .map { snap ->
                    snap.toObjects(ZeroRatedSite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun submitZeroRatedSite(
        domain: String,
        name: String,
        carrier: String,
        category: String,
        officialSource: String,
        notes: String
    ): Result<Unit> {
        val path = "zero_rated_sites"
        return try {
            val uid = requireUserId()
            val id = "site_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val payload = mapOf(
                "domain" to domain.trim().lowercase().take(180),
                "name" to name.trim().take(100),
                "carrier" to carrier,
                "category" to category.trim().take(50),
                "verificationStatus" to "PENDING",
                "officialSource" to officialSource.trim().take(300),
                "submittedBy" to uid,
                "notes" to notes.trim().take(500).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("zero_rated_sites").document(id).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateSiteStatus(siteId: String, status: String, verifiedDate: String?): Result<Unit> {
        val path = "zero_rated_sites/$siteId"
        return try {
            requireUserId()
            val payload = mapOf(
                "verificationStatus" to status,
                "lastVerifiedDate" to verifiedDate,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("zero_rated_sites").document(siteId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- SHARED CONFIGS ---
    fun observeApprovedConfigs(): Flow<List<SharedConfig>> = flow {
        val uid = requireUserId()
        val path = "shared_configs"
        emitAll(
            db.collection("shared_configs")
                .whereEqualTo("status", "APPROVED")
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SharedConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAllConfigsForAdmin(): Flow<List<SharedConfig>> = flow {
        val uid = requireUserId()
        val path = "shared_configs"
        emitAll(
            db.collection("shared_configs").limit(80).snapshots()
                .map { snap ->
                    snap.toObjects(SharedConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun submitSharedConfig(
        username: String,
        title: String,
        protocol: String,
        carrier: String,
        description: String,
        configContent: String
    ): Result<Unit> {
        val path = "shared_configs"
        return try {
            val uid = requireUserId()
            require(configContent.length in 10..20000) { "Config content must be 10–20,000 characters." }
            val id = "cfg_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            db.collection("shared_configs").document(id).set(
                mapOf(
                    "userId" to uid,
                    "username" to username.trim().take(32).ifBlank { "Operator" },
                    "title" to title.trim().take(80),
                    "protocol" to protocol,
                    "carrier" to carrier,
                    "description" to description.trim().take(400),
                    "configContent" to configContent,
                    "status" to "PENDING",
                    "downloads" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementConfigDownload(configId: String): Result<Unit> {
        val path = "shared_configs/$configId"
        return try {
            requireUserId()
            db.collection("shared_configs").document(configId).update(
                mapOf(
                    "downloads" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateConfigStatus(configId: String, status: String): Result<Unit> {
        val path = "shared_configs/$configId"
        return try {
            requireUserId()
            db.collection("shared_configs").document(configId).update(
                mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- REPORTS ---
    fun observeReportsForAdmin(): Flow<List<AbuseReport>> = flow {
        val uid = requireUserId()
        val path = "reports"
        emitAll(
            db.collection("reports").limit(100).snapshots()
                .map { snap ->
                    snap.toObjects(AbuseReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun submitReport(
        targetType: String,
        targetId: String,
        targetPath: String?,
        reason: String
    ): Result<Unit> {
        val path = "reports"
        return try {
            val uid = requireUserId()
            val id = "rep_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val payload = mapOf(
                "reporterId" to uid,
                "targetType" to targetType,
                "targetId" to targetId.take(128),
                "targetPath" to targetPath?.take(300),
                "reason" to reason.trim().take(500),
                "status" to "OPEN",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("reports").document(id).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminResolveReport(reportId: String, status: String): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            requireUserId()
            db.collection("reports").document(reportId).update(
                mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun logStreamError(error: Throwable, uid: String, op: OperationType, path: String) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) return
        val ex = fsError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, op, path)
        }
    }
}
