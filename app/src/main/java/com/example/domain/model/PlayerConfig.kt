package com.example.domain.model

enum class VideoAspectMode(val label: String) {
    FIT("Adatta"),
    FILL("Riempi"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3")
}

enum class BufferPreset(
    val label: String,
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferForRebufferMs: Int
) {
    LOW_LATENCY("Bassa Latenza (2s-8s)", 2_000, 8_000, 1_000, 2_000),
    BALANCED("Bilanciato (5s-25s)", 5_000, 25_000, 2_000, 4_000),
    HIGH_STABILITY("Alta Stabilità (15s-50s)", 15_000, 50_000, 3_500, 6_000)
}

enum class ExternalPlayerOption(
    val label: String,
    val description: String,
    val packageName: String? = null
) {
    INTERNAL(
        label = "Aether Media3 · Hardware",
        description = "Decodifica hardware MediaCodec (predefinito, massima qualità 4K/HDR)"
    ),
    MEDIA3_COMPAT(
        label = "Aether Media3 · Compatibilità SW",
        description = "Fallback software per stream MKV, HEVC, AC3 o MPEG-TS difficili"
    ),
    MEDIA3_LOW_LATENCY(
        label = "Aether Media3 · Live Turbo",
        description = "Avvio ultra-rapido e bassa latenza ottimizzato per zapping TV"
    ),
    LIBVLC(
        label = "libVLC · Motore Universale",
        description = "Motore libVLC integrato per MPEG-TS, MKV, HEVC, AC3/DTS e sottotitoli avanzati"
    );

    companion object {
        fun fromPersistedName(raw: String?): ExternalPlayerOption = when (raw) {
            "INTERNAL" -> INTERNAL
            "MEDIA3_COMPAT" -> MEDIA3_COMPAT
            "MEDIA3_LOW_LATENCY", "MX_PLAYER" -> MEDIA3_LOW_LATENCY
            "LIBVLC", "VLC", "ANDROID_NATIVE", "SYSTEM_CHOOSER" -> LIBVLC
            else -> INTERNAL
        }
    }
}

data class PlayerSettings(
    val bufferPreset: BufferPreset = BufferPreset.BALANCED,
    val externalPlayer: ExternalPlayerOption = ExternalPlayerOption.INTERNAL,
    val defaultAspectMode: VideoAspectMode = VideoAspectMode.FIT,
    val defaultUserAgent: String = "AetherIPTV/1.0 (Android; Media3)",
    val autoSyncOnStartup: Boolean = false,
    val autoSyncEvery6Hours: Boolean = true,
    val lastAutoSyncAtMs: Long = 0L,
    val updateCheckUrl: String = "",
    val tmdbApiKey: String = "",
    val backgroundPlaybackEnabled: Boolean = false,
    val hasParentalPin: Boolean = false,
    val lockedCategories: Set<String> = emptySet(),
    val appLanguageTag: String = "system"
)
