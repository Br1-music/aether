package com.example.web

import android.util.Base64
import com.example.domain.model.Profile
import com.example.domain.model.ProfileType
import org.json.JSONObject

data class WebSyncPayload(
    val name: String,
    val type: String, // "XTREAM" or "M3U_URL"
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val m3uUrl: String = "",
    val epgUrl: String = "",
    val userAgent: String = ""
)

/**
 * Portable client-side sync codec linking Aether Android with the decoupled standalone
 * Aether Web browser app (`https://br1-music.github.io/br1-aether/`).
 *
 * Uses URL fragments (`#sync=AETHER1-...`) so credentials never touch any web server or HTTP log
 * and stay 100% private inside the user's browser.
 */
object AetherWebSyncCodec {
    const val AETHER_WEB_URL = "https://br1-music.github.io/br1-aether/"
    private const val PREFIX = "AETHER1-"

    fun canSyncToWeb(profile: Profile?): Boolean {
        if (profile == null) return false
        return when (profile.type) {
            ProfileType.XTREAM -> profile.serverUrl.isNotBlank() && profile.username.isNotBlank()
            ProfileType.M3U_URL -> profile.m3uSource.startsWith("http://", ignoreCase = true) ||
                profile.m3uSource.startsWith("https://", ignoreCase = true)
            ProfileType.M3U_FILE -> false
        }
    }

    fun encode(profile: Profile): String? {
        if (!canSyncToWeb(profile)) return null
        val json = JSONObject().apply {
            put("v", 1)
            put("n", profile.name.trim().ifBlank { "Aether" })
            when (profile.type) {
                ProfileType.XTREAM -> {
                    put("t", "XTREAM")
                    put("s", profile.serverUrl.trim())
                    put("u", profile.username.trim())
                    put("p", profile.password)
                }
                ProfileType.M3U_URL -> {
                    put("t", "M3U_URL")
                    put("m", profile.m3uSource.trim())
                }
                ProfileType.M3U_FILE -> return null
            }
            if (profile.epgUrl.isNotBlank()) put("e", profile.epgUrl.trim())
            if (profile.customUserAgent.isNotBlank()) put("ua", profile.customUserAgent.trim())
        }
        val bytes = json.toString().toByteArray(Charsets.UTF_8)
        val encoded = Base64.encodeToString(
            bytes,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        return "$PREFIX$encoded"
    }

    fun buildDirectSyncUrl(profile: Profile?): String {
        val code = profile?.let { encode(it) } ?: return AETHER_WEB_URL
        return "${AETHER_WEB_URL}#sync=$code"
    }

    fun decode(rawInput: String): WebSyncPayload? {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return null
        val token = when {
            trimmed.contains("#sync=", ignoreCase = true) ->
                trimmed.substringAfter("#sync=").substringBefore('&').trim()
            trimmed.contains("sync=", ignoreCase = true) ->
                trimmed.substringAfter("sync=").substringBefore('&').trim()
            else -> trimmed
        }
        if (!token.startsWith(PREFIX)) return null
        val b64 = token.removePrefix(PREFIX).trim()
        if (b64.isBlank()) return null
        return runCatching {
            val decodedBytes = Base64.decode(b64, Base64.URL_SAFE or Base64.NO_WRAP)
            val obj = JSONObject(String(decodedBytes, Charsets.UTF_8))
            val type = obj.optString("t").uppercase()
            if (type != "XTREAM" && type != "M3U_URL") return null
            WebSyncPayload(
                name = obj.optString("n", "Aether"),
                type = type,
                serverUrl = obj.optString("s"),
                username = obj.optString("u"),
                password = obj.optString("p"),
                m3uUrl = obj.optString("m"),
                epgUrl = obj.optString("e"),
                userAgent = obj.optString("ua")
            )
        }.getOrNull()
    }
}
