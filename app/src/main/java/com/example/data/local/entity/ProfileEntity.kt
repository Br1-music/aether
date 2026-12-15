package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.Profile
import com.example.domain.model.ProfileType

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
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
) {
    fun toDomain(): Profile = Profile(
        id = id,
        name = name,
        type = runCatching { ProfileType.valueOf(type) }.getOrDefault(ProfileType.M3U_URL),
        serverUrl = serverUrl,
        username = username,
        password = password,
        m3uSource = m3uSource,
        epgUrl = epgUrl,
        customUserAgent = customUserAgent,
        autoSyncOnStartup = autoSyncOnStartup,
        lastSyncedAt = lastSyncedAt,
        accountStatus = accountStatus,
        expirationTimestamp = expirationTimestamp,
        activeConnections = activeConnections,
        maxConnections = maxConnections,
        isActive = isActive
    )

    companion object {
        fun fromDomain(profile: Profile): ProfileEntity = ProfileEntity(
            id = profile.id,
            name = profile.name,
            type = profile.type.name,
            serverUrl = profile.serverUrl,
            username = profile.username,
            password = profile.password,
            m3uSource = profile.m3uSource,
            epgUrl = profile.epgUrl,
            customUserAgent = profile.customUserAgent,
            autoSyncOnStartup = profile.autoSyncOnStartup,
            lastSyncedAt = profile.lastSyncedAt,
            accountStatus = profile.accountStatus,
            expirationTimestamp = profile.expirationTimestamp,
            activeConnections = profile.activeConnections,
            maxConnections = profile.maxConnections,
            isActive = profile.isActive
        )
    }
}
