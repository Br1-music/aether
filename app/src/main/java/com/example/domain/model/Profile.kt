package com.example.domain.model

enum class ProfileType {
    XTREAM,
    M3U_URL,
    M3U_FILE
}

data class Profile(
    val id: Long = 0,
    val name: String,
    val type: ProfileType,
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val m3uSource: String = "",
    val epgUrl: String = "",
    val customUserAgent: String = "",
    val autoSyncOnStartup: Boolean = false,
    val lastSyncedAt: Long = 0L,
    val accountStatus: String = "",
    val expirationTimestamp: Long? = null,
    val activeConnections: Int? = null,
    val maxConnections: Int? = null,
    val isActive: Boolean = false
)
