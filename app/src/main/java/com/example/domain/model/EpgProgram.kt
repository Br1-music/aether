package com.example.domain.model

data class EpgProgram(
    val id: Long = 0,
    val profileId: Long,
    val channelEpgId: String,
    val title: String,
    val description: String = "",
    val category: String = "",
    val startTimeMs: Long,
    val endTimeMs: Long
) {
    fun progressAt(nowMs: Long = System.currentTimeMillis()): Float {
        val total = (endTimeMs - startTimeMs).coerceAtLeast(1L)
        return ((nowMs - startTimeMs).toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }

    fun isLiveAt(nowMs: Long = System.currentTimeMillis()): Boolean {
        return nowMs in startTimeMs..endTimeMs
    }
}

data class ChannelEpgNowNext(
    val now: EpgProgram? = null,
    val next: EpgProgram? = null,
    val following: EpgProgram? = null
)
