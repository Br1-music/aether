package com.example.domain.model

import androidx.compose.ui.graphics.Color
import com.squareup.moshi.JsonClass

/**
 * Netflix / Prime-style Viewer Profile ("Chi sta guardando?").
 * Independent of IPTV Playlist Sources ([Profile]): every viewer profile keeps
 * its own isolated watch history ("Visti di recente"), favorites, search history,
 * and player/UI preferences.
 */
@JsonClass(generateAdapter = true)
data class ViewerProfile(
    val id: String,
    val name: String,
    val avatarPresetId: String = ViewerAvatarPreset.INDIGO_AETHER.id,
    val customPhotoUri: String = "",
    val pinHash: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
) {
    val hasPin: Boolean
        get() = pinHash.isNotBlank()

    val initials: String
        get() = name.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "A" }

    val avatarPreset: ViewerAvatarPreset
        get() = ViewerAvatarPreset.fromId(avatarPresetId)

    companion object {
        const val DEFAULT_PROFILE_ID = "default"

        fun createDefault(): ViewerProfile = ViewerProfile(
            id = DEFAULT_PROFILE_ID,
            name = "Principale",
            avatarPresetId = ViewerAvatarPreset.INDIGO_AETHER.id,
            customPhotoUri = "",
            pinHash = "",
            createdAtMs = 0L
        )
    }
}

enum class ViewerAvatarPreset(
    val id: String,
    val label: String,
    val startColorHex: Long,
    val endColorHex: Long,
    val accentHex: Long,
    val badgeGlyph: String
) {
    INDIGO_AETHER("indigo_aether", "Aether", 0xFF5B4CFF, 0xFF22D3EE, 0xFFFFFFFF, "★"),
    NEON_CYAN("neon_cyan", "Oceano", 0xFF06B6D4, 0xFF1D4ED8, 0xFFE0F2FE, "◈"),
    SUNSET_CORAL("sunset_coral", "Tramonto", 0xFFF97316, 0xFFDB2777, 0xFFFFEDD5, "☀"),
    EMERALD_MINT("emerald_mint", "Smeraldo", 0xFF10B981, 0xFF0F766E, 0xFFD1FAE5, "❖"),
    ROYAL_GOLD("royal_gold", "Cinema", 0xFFF59E0B, 0xFFB45309, 0xFFFEF3C7, "✦"),
    AURORA_VIOLET("aurora_violet", "Aurora", 0xFF9333EA, 0xFF4F46E5, 0xFFF3E8FF, "✧"),
    RUBY_FIRE("ruby_fire", "Rubino", 0xFFEF4444, 0xFF991B1B, 0xFFFEE2E2, "♦"),
    KIDS_SUNNY("kids_sunny", "Bambini", 0xFF38BDF8, 0xFF34D399, 0xFFFFFFFF, "☺"),
    ROSE_VELVET("rose_velvet", "Velluto", 0xFFEC4899, 0xFF7C3AED, 0xFFFCE7F3, "♥"),
    SLATE_TITAN("slate_titan", "Titanio", 0xFF475569, 0xFF1E293B, 0xFFCBD5E1, "▲");

    val startColor: Color get() = Color(startColorHex)
    val endColor: Color get() = Color(endColorHex)
    val accentColor: Color get() = Color(accentHex)

    companion object {
        fun fromId(id: String): ViewerAvatarPreset =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: INDIGO_AETHER
    }
}
