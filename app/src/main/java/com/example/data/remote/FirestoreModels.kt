package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "Operator",
    val photoUrl: String? = null,
    val bio: String? = null,
    val reputation: Long = 0L,
    val xp: Long = 0L,
    val badges: List<String> = emptyList(),
    val postsCount: Long = 0L,
    val configsCount: Long = 0L,
    val role: String = "USER",
    val suspended: Boolean = false,
    val online: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val channelId: String = "general",
    val userId: String = "",
    val username: String = "Operator",
    val photoUrl: String? = null,
    val text: String = "",
    val replyToId: String? = null,
    val replyToUsername: String? = null,
    val replyToSnippet: String? = null,
    val configId: String? = null,
    val reactions: Map<String, List<String>> = emptyMap(),
    val removed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val title: String = "",
    val body: String = "",
    val severity: String = "INFO", // INFO, UPDATE, ALERT
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ZeroRatedSite(
    @DocumentId val id: String = "",
    val domain: String = "",
    val name: String = "",
    val carrier: String = "MTN", // MTN, Vodacom, Telkom, Cell C, Rain
    val category: String = "Education",
    val verificationStatus: String = "PENDING", // PENDING, VERIFIED, REJECTED
    val officialSource: String = "",
    val lastVerifiedDate: String? = null,
    val submittedBy: String = "",
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val title: String = "",
    val protocol: String = "WIREGUARD", // WIREGUARD, OPENVPN
    val carrier: String = "ALL", // ALL, MTN, Vodacom, Telkom, Cell C, Rain
    val description: String = "",
    val configContent: String = "",
    val status: String = "PENDING", // PENDING, APPROVED, REJECTED
    val downloads: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AbuseReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetType: String = "MESSAGE", // MESSAGE, USER, CONFIG, SITE
    val targetId: String = "",
    val targetPath: String? = null,
    val reason: String = "",
    val status: String = "OPEN", // OPEN, REVIEWED, RESOLVED, DISMISSED
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedHostRemote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val host: String = "",
    val sni: String? = null,
    val port: Long = 443L,
    val connectionType: String = "HTTPS",
    val lastStatus: String = "ALIVE",
    val lastLatencyMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockedUserEntry(
    @DocumentId val id: String = "",
    val blockedUserId: String = "",
    val blockedUsername: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class CommunityChannel(val id: String, val label: String)

val CommunityChannels = listOf(
    CommunityChannel("general", "General"),
    CommunityChannel("vpn_help", "VPN Help"),
    CommunityChannel("mtn", "MTN"),
    CommunityChannel("vodacom", "Vodacom"),
    CommunityChannel("telkom", "Telkom"),
    CommunityChannel("cell_c", "Cell C"),
    CommunityChannel("rain", "Rain"),
    CommunityChannel("host_testing", "Host Testing"),
    CommunityChannel("config_sharing", "Config Sharing")
)

val SouthAfricanCarriers = listOf("MTN", "Vodacom", "Telkom", "Cell C", "Rain")
