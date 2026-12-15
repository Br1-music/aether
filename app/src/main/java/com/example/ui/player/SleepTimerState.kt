package com.example.ui.player

/**
 * Sleep timer quick presets displayed in the Bottom OSD glassmorphic popover.
 */
enum class SleepTimerPreset(
    val label: String,
    val durationMinutes: Int?
) {
    OFF("Disattivo", null),
    MIN_15("15 min", 15),
    MIN_30("30 min", 30),
    MIN_45("45 min", 45),
    MIN_60("60 min", 60),
    END_OF_PROGRAM("Fine programma attuale", null)
}

/**
 * Formats remaining milliseconds for the compact OSD countdown badge (e.g. "14:52" or "1h 05m").
 */
fun formatSleepCountdown(remainingMs: Long): String {
    val totalSeconds = (remainingMs / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format("%dh %02dm", hours, minutes)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}
