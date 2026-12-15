package com.example.data.repository

import com.example.data.local.dao.EpgDao
import com.example.data.local.entity.EpgProgramEntity
import com.example.data.remote.NetworkModule
import com.example.data.remote.parser.XmltvEpgParser
import com.example.domain.model.ChannelEpgNowNext
import com.example.domain.model.EpgProgram
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.Request

class EpgRepository(
    private val epgDao: EpgDao,
    private val parser: XmltvEpgParser = XmltvEpgParser()
) {

    fun observeUpcomingByChannel(profileId: Long): Flow<Map<String, List<EpgProgram>>> {
        val now = System.currentTimeMillis()
        val fromMs = now - 3600_000L
        val toMs = now + 48L * 3600_000L
        return epgDao.observeUpcomingPrograms(profileId, fromMs, toMs)
            .map { entities ->
                entities.map { it.toDomain() }.groupBy { it.channelEpgId.lowercase() }
            }
            .flowOn(Dispatchers.IO)
            .catch { emit(emptyMap()) }
    }

    fun buildNowNextMap(
        programsByChannel: Map<String, List<EpgProgram>>,
        nowMs: Long = System.currentTimeMillis()
    ): Map<String, ChannelEpgNowNext> {
        return programsByChannel.mapValues { (_, list) ->
            val current = list.firstOrNull { nowMs in it.startTimeMs..it.endTimeMs }
            val upcoming = list.filter { it.startTimeMs > nowMs }
            ChannelEpgNowNext(
                now = current,
                next = upcoming.getOrNull(0),
                following = upcoming.getOrNull(1)
            )
        }
    }

    suspend fun syncEpg(profileId: Long, epgUrl: String, userAgent: String): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (epgUrl.isBlank()) return@runCatching 0
                val request = Request.Builder()
                    .url(epgUrl.trim())
                    .header("User-Agent", userAgent)
                    .build()
                var clearedOld = false
                val totalInserted = NetworkModule.okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("EPG HTTP ${response.code}")
                    }
                    val body = response.body ?: return@use 0
                    parser.parseStreaming(
                        inputStream = body.byteStream(),
                        profileId = profileId,
                        maxPrograms = 24_000,
                        batchSize = 400
                    ) { batch ->
                        if (!clearedOld) {
                            epgDao.deleteByProfile(profileId)
                            clearedOld = true
                        }
                        epgDao.insertPrograms(batch.map { EpgProgramEntity.fromDomain(it) })
                    }
                }
                totalInserted
            }
        }
}
