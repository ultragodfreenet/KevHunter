package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "host_history")
data class HostHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val host: String,
    val sni: String,
    val port: Int,
    val connectionType: String,
    val category: String,
    val status: String, // ALIVE, DEAD, TIMEOUT, DNS_ERROR, TLS_ERROR
    val responseTimeMs: Long,
    val resolvedIp: String,
    val httpCode: Int?,
    val tlsInfo: String,
    val logDump: String,
    val testedAtEpochMs: Long
)

@Entity(tableName = "favourite_hosts")
data class FavouriteHostEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val host: String,
    val sni: String,
    val port: Int,
    val connectionType: String,
    val lastStatus: String,
    val lastLatencyMs: Long,
    val addedAtEpochMs: Long
)

@Entity(tableName = "vpn_configs")
data class VpnConfigEntity(
    @PrimaryKey val configId: String,
    val name: String,
    val protocol: String, // WIREGUARD or OPENVPN
    val serverEndpoint: String,
    val port: Int,
    val encryptedFileKey: String, // Reference in SecureConfigStore
    val validationSummary: String,
    val isValid: Boolean,
    val importedAtEpochMs: Long
)

@Entity(tableName = "activity_events")
data class ActivityEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // HOST_TEST, VPN, TOOL, CONFIG, COMMUNITY
    val title: String,
    val detail: String,
    val status: String, // OK, WARN, FAIL, INFO
    val timestampEpochMs: Long
)
