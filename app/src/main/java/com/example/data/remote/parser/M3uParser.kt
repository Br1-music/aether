package com.example.data.remote.parser

import com.example.domain.model.Channel
import com.example.domain.model.VodMovie
import com.example.player.StreamUrlHeaderParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader

data class M3uParseResult(
    val detectedEpgUrl: String = "",
    val channels: List<Channel> = emptyList(),
    val vodMovies: List<VodMovie> = emptyList()
)

data class M3uStreamSummary(
    val detectedEpgUrl: String = "",
    val channelsCount: Int = 0,
    val vodCount: Int = 0
)

class M3uParser {

    private val attributeRegex = Regex("""([a-zA-Z0-9_-]+)=["']([^"']*)["']""")
    private val unquotedAttrRegex = Regex("""([a-zA-Z0-9_-]+)=([^\s,"']+)""")
    private val yearRegex = Regex("""\b(19\d{2}|20\d{2})\b""")
    private val vodExtensions = setOf(".mp4", ".mkv", ".avi", ".mov", ".m4v", ".wmv", ".flv", ".webm")

    fun parse(
        inputStream: InputStream,
        profileId: Long,
        defaultUserAgent: String = ""
    ): M3uParseResult {
        val channels = mutableListOf<Channel>()
        val vodMovies = mutableListOf<VodMovie>()
        val summary = parseStreaming(
            inputStream = inputStream,
            profileId = profileId,
            defaultUserAgent = defaultUserAgent,
            batchSize = 500,
            onChannelsBatch = { channels.addAll(it) },
            onVodBatch = { vodMovies.addAll(it) }
        )
        return M3uParseResult(
            detectedEpgUrl = summary.detectedEpgUrl,
            channels = channels,
            vodMovies = vodMovies
        )
    }

    /**
     * Universal low-RAM streaming M3U & M3U8 parser:
     * - Strips UTF-8 BOM (`\uFEFF`) and handles CRLF/LF playlists
     * - Parses `#EXTM3U` EPG headers (`x-tvg-url`, `url-tvg`, `tvg-url`)
     * - Parses `#EXTINF`, `#EXTGRP`, `#EXTVLCOPT` (User-Agent, Referer, Origin),
     *   `#KODIPROP:inputstream.adaptive.stream_headers=...`, and inline pipe headers (`url|User-Agent=...&Referer=...`)
     * - Handles direct HLS master `.m3u8` files containing `#EXT-X-STREAM-INF` variants
     * - Accurately distinguishes live HLS/MPEG-TS (including query-param formats like `output=m3u8` / `output=ts`) from VOD
     */
    inline fun parseStreaming(
        inputStream: InputStream,
        profileId: Long,
        defaultUserAgent: String = "",
        batchSize: Int = 400,
        onChannelsBatch: (List<Channel>) -> Unit,
        onVodBatch: (List<VodMovie>) -> Unit
    ): M3uStreamSummary {
        val channelBuffer = ArrayList<Channel>(batchSize)
        val vodBuffer = ArrayList<VodMovie>(batchSize)
        var detectedEpgUrl = ""
        var channelsCount = 0
        var vodCount = 0

        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8), 32 * 1024).use { reader ->
            var pendingName = ""
            var pendingTvgId = ""
            var pendingLogo = ""
            var pendingGroup = "Generale"
            var pendingUserAgent = ""
            var pendingReferer = ""
            var pendingExtraPipeHeaders = ""
            var pendingCatchupDays = 0
            var hasPendingExtInf = false
            var channelCounter = 0
            var isFirstLine = true

            var line = reader.readLine()
            while (line != null) {
                val cleanedLine = if (isFirstLine) {
                    isFirstLine = false
                    line.removePrefix("\uFEFF")
                } else {
                    line
                }
                val trimmed = cleanedLine.trim()
                if (trimmed.isEmpty()) {
                    line = reader.readLine()
                    continue
                }

                when {
                    trimmed.startsWith("#EXTM3U", ignoreCase = true) -> {
                        val attrs = parseAttributesInternal(trimmed)
                        detectedEpgUrl = attrs["x-tvg-url"]
                            ?: attrs["url-tvg"]
                            ?: attrs["tvg-url"]
                            ?: detectedEpgUrl
                    }

                    trimmed.startsWith("#EXTINF:", ignoreCase = true) -> {
                        val commaIdx = trimmed.lastIndexOf(',')
                        val metadataPart = if (commaIdx >= 0) trimmed.substring(0, commaIdx) else trimmed
                        val titlePart = if (commaIdx >= 0 && commaIdx + 1 < trimmed.length) {
                            trimmed.substring(commaIdx + 1).trim()
                        } else {
                            ""
                        }

                        val attrs = parseAttributesInternal(metadataPart)
                        pendingTvgId = attrs["tvg-id"].orEmpty()
                        pendingLogo = attrs["tvg-logo"].orEmpty()
                        pendingGroup = attrs["group-title"].orEmpty().ifBlank { "Generale" }
                        pendingCatchupDays = attrs["catchup-days"]?.toIntOrNull() ?: 0
                        pendingName = titlePart.ifBlank { attrs["tvg-name"].orEmpty() }
                        hasPendingExtInf = true
                    }

                    trimmed.startsWith("#EXT-X-STREAM-INF:", ignoreCase = true) -> {
                        // Direct HLS master .m3u8 playlist imported as a source
                        val attrs = parseAttributesInternal(trimmed)
                        val res = attrs["resolution"].orEmpty()
                        val nameAttr = attrs["name"].orEmpty()
                        val bw = attrs["bandwidth"]?.toLongOrNull()?.let { "${it / 1000} kbps" }.orEmpty()
                        pendingName = when {
                            nameAttr.isNotBlank() -> nameAttr
                            res.isNotBlank() && bw.isNotBlank() -> "Stream HLS $res ($bw)"
                            res.isNotBlank() -> "Stream HLS $res"
                            bw.isNotBlank() -> "Stream HLS ($bw)"
                            else -> "Stream HLS ${channelCounter + 1}"
                        }
                        if (pendingGroup == "Generale") pendingGroup = "Live HLS"
                        hasPendingExtInf = true
                    }

                    trimmed.startsWith("#EXTGRP:", ignoreCase = true) -> {
                        val grp = trimmed.substringAfter(":").trim()
                        if (grp.isNotBlank()) pendingGroup = grp
                    }

                    trimmed.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                        val opt = trimmed.substringAfter(":").trim()
                        when {
                            opt.startsWith("http-user-agent=", ignoreCase = true) -> {
                                pendingUserAgent = opt.substringAfter("=").trim()
                            }
                            opt.startsWith("http-referrer=", ignoreCase = true) ||
                                opt.startsWith("http-referer=", ignoreCase = true) -> {
                                pendingReferer = opt.substringAfter("=").trim()
                            }
                            opt.startsWith("http-origin=", ignoreCase = true) -> {
                                val origin = opt.substringAfter("=").trim()
                                if (origin.isNotBlank()) {
                                    pendingExtraPipeHeaders = appendPipeHeaderInternal(pendingExtraPipeHeaders, "Origin", origin)
                                }
                            }
                        }
                    }

                    trimmed.startsWith("#KODIPROP:", ignoreCase = true) -> {
                        val prop = trimmed.substringAfter(":").trim()
                        if (prop.startsWith("inputstream.adaptive.stream_headers=", ignoreCase = true)) {
                            val hdrs = prop.substringAfter("=").trim()
                            if (hdrs.isNotBlank()) {
                                val parsed = StreamUrlHeaderParser.parse("http://placeholder|$hdrs")
                                if (parsed.userAgent.isNotBlank()) pendingUserAgent = parsed.userAgent
                                if (parsed.referer.isNotBlank()) pendingReferer = parsed.referer
                                parsed.extraHeaders.forEach { (k, v) ->
                                    if (!k.equals("Referer", ignoreCase = true)) {
                                        pendingExtraPipeHeaders = appendPipeHeaderInternal(pendingExtraPipeHeaders, k, v)
                                    }
                                }
                            }
                        }
                    }

                    !trimmed.startsWith("#") -> {
                        if (hasPendingExtInf || trimmed.contains("://")) {
                            channelCounter++
                            val parsedTarget = StreamUrlHeaderParser.parse(
                                rawUrl = trimmed,
                                explicitUserAgent = pendingUserAgent,
                                explicitReferer = pendingReferer
                            )
                            val effectiveUa = parsedTarget.userAgent.ifBlank { defaultUserAgent }
                            val effectiveRef = parsedTarget.referer
                            // Preserve non-UA/Referer inline headers (Origin, Cookie, Authorization) in pipe suffix
                            var extraSuffix = pendingExtraPipeHeaders
                            parsedTarget.extraHeaders.forEach { (k, v) ->
                                if (!k.equals("Referer", ignoreCase = true)) {
                                    extraSuffix = appendPipeHeaderInternal(extraSuffix, k, v)
                                }
                            }
                            val storedStreamUrl = if (extraSuffix.isNotBlank()) {
                                "${parsedTarget.cleanUrl}|$extraSuffix"
                            } else {
                                parsedTarget.cleanUrl
                            }

                            val cleanName = pendingName.ifBlank { "Stream $channelCounter" }
                            val streamId = "m3u_${channelCounter}_${storedStreamUrl.hashCode()}"
                            val lowerFullUrl = parsedTarget.cleanUrl.lowercase()
                            val lowerPathUrl = lowerFullUrl.substringBefore("?").substringBefore("#")
                            val isExplicitLiveProtocol = lowerPathUrl.endsWith(".m3u8") ||
                                lowerPathUrl.endsWith(".m3u") ||
                                lowerPathUrl.endsWith(".ts") ||
                                lowerFullUrl.contains("output=m3u8") ||
                                lowerFullUrl.contains("output=hls") ||
                                lowerFullUrl.contains("output=ts") ||
                                lowerFullUrl.contains("output=mpegts") ||
                                lowerFullUrl.contains("type=m3u8")
                            val isVodFile = isVodStreamInternal(lowerPathUrl, pendingGroup)

                            if (isVodFile && !isExplicitLiveProtocol) {
                                val ext = lowerPathUrl.substringAfterLast('.', "mp4").take(5)
                                val extractedYear = extractYearInternal(cleanName)
                                vodBuffer.add(
                                    VodMovie(
                                        profileId = profileId,
                                        streamId = streamId,
                                        title = cleanName,
                                        streamUrl = storedStreamUrl,
                                        posterUrl = pendingLogo,
                                        categoryId = pendingGroup,
                                        categoryName = pendingGroup,
                                        releaseYear = extractedYear,
                                        containerExtension = ext,
                                        customUserAgent = effectiveUa,
                                        addedAtSec = channelCounter.toLong()
                                    )
                                )
                                vodCount++
                                if (vodBuffer.size >= batchSize) {
                                    onVodBatch(vodBuffer)
                                    vodBuffer.clear()
                                }
                            } else {
                                channelBuffer.add(
                                    Channel(
                                        profileId = profileId,
                                        streamId = streamId,
                                        name = cleanName,
                                        streamUrl = storedStreamUrl,
                                        logoUrl = pendingLogo,
                                        categoryId = pendingGroup,
                                        categoryName = pendingGroup,
                                        epgChannelId = pendingTvgId.ifBlank { cleanName },
                                        customUserAgent = effectiveUa,
                                        customReferer = effectiveRef,
                                        catchupDays = pendingCatchupDays,
                                        channelNumber = channelCounter
                                    )
                                )
                                channelsCount++
                                if (channelBuffer.size >= batchSize) {
                                    onChannelsBatch(channelBuffer)
                                    channelBuffer.clear()
                                }
                            }
                        }
                        pendingName = ""
                        pendingTvgId = ""
                        pendingLogo = ""
                        pendingGroup = "Generale"
                        pendingUserAgent = ""
                        pendingReferer = ""
                        pendingExtraPipeHeaders = ""
                        pendingCatchupDays = 0
                        hasPendingExtInf = false
                    }
                }
                line = reader.readLine()
            }
        }

        if (channelBuffer.isNotEmpty()) {
            onChannelsBatch(channelBuffer)
            channelBuffer.clear()
        }
        if (vodBuffer.isNotEmpty()) {
            onVodBatch(vodBuffer)
            vodBuffer.clear()
        }

        return M3uStreamSummary(
            detectedEpgUrl = detectedEpgUrl,
            channelsCount = channelsCount,
            vodCount = vodCount
        )
    }

    /**
     * Background-safe suspending streaming parser that runs CPU-bound M3U/M3U8 line & regex
     * parsing on [Dispatchers.Default] in bounded async chunks, checking cooperative coroutine
     * cancellation and yielding between batches so massive playlists never block or starve UI.
     */
    suspend fun parseStreamingSuspend(
        inputStream: InputStream,
        profileId: Long,
        defaultUserAgent: String = "",
        batchSize: Int = 800,
        onChannelsBatch: suspend (List<Channel>) -> Unit,
        onVodBatch: suspend (List<VodMovie>) -> Unit
    ): M3uStreamSummary = withContext(Dispatchers.Default) {
        val channelBuffer = ArrayList<Channel>(batchSize)
        val vodBuffer = ArrayList<VodMovie>(batchSize)
        var detectedEpgUrl = ""
        var channelsCount = 0
        var vodCount = 0

        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8), 64 * 1024).use { reader ->
            var pendingName = ""
            var pendingTvgId = ""
            var pendingLogo = ""
            var pendingGroup = "Generale"
            var pendingUserAgent = ""
            var pendingReferer = ""
            var pendingExtraPipeHeaders = ""
            var pendingCatchupDays = 0
            var hasPendingExtInf = false
            var channelCounter = 0
            var lineCounter = 0
            var isFirstLine = true

            var line = reader.readLine()
            while (line != null) {
                lineCounter++
                if ((lineCounter and 511) == 0) {
                    currentCoroutineContext().ensureActive()
                }
                val cleanedLine = if (isFirstLine) {
                    isFirstLine = false
                    line.removePrefix("\uFEFF")
                } else {
                    line
                }
                val trimmed = cleanedLine.trim()
                if (trimmed.isEmpty()) {
                    line = reader.readLine()
                    continue
                }

                when {
                    trimmed.startsWith("#EXTM3U", ignoreCase = true) -> {
                        val attrs = parseAttributesInternal(trimmed)
                        detectedEpgUrl = attrs["x-tvg-url"]
                            ?: attrs["url-tvg"]
                            ?: attrs["tvg-url"]
                            ?: detectedEpgUrl
                    }

                    trimmed.startsWith("#EXTINF:", ignoreCase = true) -> {
                        val commaIdx = trimmed.lastIndexOf(',')
                        val metadataPart = if (commaIdx >= 0) trimmed.substring(0, commaIdx) else trimmed
                        val titlePart = if (commaIdx >= 0 && commaIdx + 1 < trimmed.length) {
                            trimmed.substring(commaIdx + 1).trim()
                        } else {
                            ""
                        }

                        val attrs = parseAttributesInternal(metadataPart)
                        pendingTvgId = attrs["tvg-id"].orEmpty()
                        pendingLogo = attrs["tvg-logo"].orEmpty()
                        pendingGroup = attrs["group-title"].orEmpty().ifBlank { "Generale" }
                        pendingCatchupDays = attrs["catchup-days"]?.toIntOrNull() ?: 0
                        pendingName = titlePart.ifBlank { attrs["tvg-name"].orEmpty() }
                        hasPendingExtInf = true
                    }

                    trimmed.startsWith("#EXT-X-STREAM-INF:", ignoreCase = true) -> {
                        val attrs = parseAttributesInternal(trimmed)
                        val res = attrs["resolution"].orEmpty()
                        val nameAttr = attrs["name"].orEmpty()
                        val bw = attrs["bandwidth"]?.toLongOrNull()?.let { "${it / 1000} kbps" }.orEmpty()
                        pendingName = when {
                            nameAttr.isNotBlank() -> nameAttr
                            res.isNotBlank() && bw.isNotBlank() -> "Stream HLS $res ($bw)"
                            res.isNotBlank() -> "Stream HLS $res"
                            bw.isNotBlank() -> "Stream HLS ($bw)"
                            else -> "Stream HLS ${channelCounter + 1}"
                        }
                        if (pendingGroup == "Generale") pendingGroup = "Live HLS"
                        hasPendingExtInf = true
                    }

                    trimmed.startsWith("#EXTGRP:", ignoreCase = true) -> {
                        val grp = trimmed.substringAfter(":").trim()
                        if (grp.isNotBlank()) pendingGroup = grp
                    }

                    trimmed.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                        val opt = trimmed.substringAfter(":").trim()
                        when {
                            opt.startsWith("http-user-agent=", ignoreCase = true) -> {
                                pendingUserAgent = opt.substringAfter("=").trim()
                            }
                            opt.startsWith("http-referrer=", ignoreCase = true) ||
                                opt.startsWith("http-referer=", ignoreCase = true) -> {
                                pendingReferer = opt.substringAfter("=").trim()
                            }
                            opt.startsWith("http-origin=", ignoreCase = true) -> {
                                val origin = opt.substringAfter("=").trim()
                                if (origin.isNotBlank()) {
                                    pendingExtraPipeHeaders = appendPipeHeaderInternal(pendingExtraPipeHeaders, "Origin", origin)
                                }
                            }
                        }
                    }

                    trimmed.startsWith("#KODIPROP:", ignoreCase = true) -> {
                        val prop = trimmed.substringAfter(":").trim()
                        if (prop.startsWith("inputstream.adaptive.stream_headers=", ignoreCase = true)) {
                            val hdrs = prop.substringAfter("=").trim()
                            if (hdrs.isNotBlank()) {
                                val parsed = StreamUrlHeaderParser.parse("http://placeholder|$hdrs")
                                if (parsed.userAgent.isNotBlank()) pendingUserAgent = parsed.userAgent
                                if (parsed.referer.isNotBlank()) pendingReferer = parsed.referer
                                parsed.extraHeaders.forEach { (k, v) ->
                                    if (!k.equals("Referer", ignoreCase = true)) {
                                        pendingExtraPipeHeaders = appendPipeHeaderInternal(pendingExtraPipeHeaders, k, v)
                                    }
                                }
                            }
                        }
                    }

                    !trimmed.startsWith("#") -> {
                        if (hasPendingExtInf || trimmed.contains("://")) {
                            channelCounter++
                            val parsedTarget = StreamUrlHeaderParser.parse(
                                rawUrl = trimmed,
                                explicitUserAgent = pendingUserAgent,
                                explicitReferer = pendingReferer
                            )
                            val effectiveUa = parsedTarget.userAgent.ifBlank { defaultUserAgent }
                            val effectiveRef = parsedTarget.referer
                            var extraSuffix = pendingExtraPipeHeaders
                            parsedTarget.extraHeaders.forEach { (k, v) ->
                                if (!k.equals("Referer", ignoreCase = true)) {
                                    extraSuffix = appendPipeHeaderInternal(extraSuffix, k, v)
                                }
                            }
                            val storedStreamUrl = if (extraSuffix.isNotBlank()) {
                                "${parsedTarget.cleanUrl}|$extraSuffix"
                            } else {
                                parsedTarget.cleanUrl
                            }

                            val cleanName = pendingName.ifBlank { "Stream $channelCounter" }
                            val streamId = "m3u_${channelCounter}_${storedStreamUrl.hashCode()}"
                            val lowerFullUrl = parsedTarget.cleanUrl.lowercase()
                            val lowerPathUrl = lowerFullUrl.substringBefore("?").substringBefore("#")
                            val isExplicitLiveProtocol = lowerPathUrl.endsWith(".m3u8") ||
                                lowerPathUrl.endsWith(".m3u") ||
                                lowerPathUrl.endsWith(".ts") ||
                                lowerFullUrl.contains("output=m3u8") ||
                                lowerFullUrl.contains("output=hls") ||
                                lowerFullUrl.contains("output=ts") ||
                                lowerFullUrl.contains("output=mpegts") ||
                                lowerFullUrl.contains("type=m3u8")
                            val isVodFile = isVodStreamInternal(lowerPathUrl, pendingGroup)

                            if (isVodFile && !isExplicitLiveProtocol) {
                                val ext = lowerPathUrl.substringAfterLast('.', "mp4").take(5)
                                val extractedYear = extractYearInternal(cleanName)
                                vodBuffer.add(
                                    VodMovie(
                                        profileId = profileId,
                                        streamId = streamId,
                                        title = cleanName,
                                        streamUrl = storedStreamUrl,
                                        posterUrl = pendingLogo,
                                        categoryId = pendingGroup,
                                        categoryName = pendingGroup,
                                        releaseYear = extractedYear,
                                        containerExtension = ext,
                                        customUserAgent = effectiveUa,
                                        addedAtSec = channelCounter.toLong()
                                    )
                                )
                                vodCount++
                                if (vodBuffer.size >= batchSize) {
                                    onVodBatch(ArrayList(vodBuffer))
                                    vodBuffer.clear()
                                    yield()
                                }
                            } else {
                                channelBuffer.add(
                                    Channel(
                                        profileId = profileId,
                                        streamId = streamId,
                                        name = cleanName,
                                        streamUrl = storedStreamUrl,
                                        logoUrl = pendingLogo,
                                        categoryId = pendingGroup,
                                        categoryName = pendingGroup,
                                        epgChannelId = pendingTvgId.ifBlank { cleanName },
                                        customUserAgent = effectiveUa,
                                        customReferer = effectiveRef,
                                        catchupDays = pendingCatchupDays,
                                        channelNumber = channelCounter
                                    )
                                )
                                channelsCount++
                                if (channelBuffer.size >= batchSize) {
                                    onChannelsBatch(ArrayList(channelBuffer))
                                    channelBuffer.clear()
                                    yield()
                                }
                            }
                        }
                        pendingName = ""
                        pendingTvgId = ""
                        pendingLogo = ""
                        pendingGroup = "Generale"
                        pendingUserAgent = ""
                        pendingReferer = ""
                        pendingExtraPipeHeaders = ""
                        pendingCatchupDays = 0
                        hasPendingExtInf = false
                    }
                }
                line = reader.readLine()
            }
        }

        if (channelBuffer.isNotEmpty()) {
            onChannelsBatch(ArrayList(channelBuffer))
            channelBuffer.clear()
        }
        if (vodBuffer.isNotEmpty()) {
            onVodBatch(ArrayList(vodBuffer))
            vodBuffer.clear()
        }

        M3uStreamSummary(
            detectedEpgUrl = detectedEpgUrl,
            channelsCount = channelsCount,
            vodCount = vodCount
        )
    }

    @PublishedApi
    internal fun appendPipeHeaderInternal(existing: String, key: String, value: String): String {
        if (existing.contains("$key=", ignoreCase = true)) return existing
        return if (existing.isBlank()) "$key=$value" else "$existing&$key=$value"
    }

    @PublishedApi
    internal fun isVodStreamInternal(lowerUrl: String, group: String): Boolean {
        return vodExtensions.any { lowerUrl.endsWith(it) } ||
            group.contains("vod", ignoreCase = true) ||
            group.contains("movie", ignoreCase = true) ||
            group.contains("film", ignoreCase = true)
    }

    @PublishedApi
    internal fun extractYearInternal(cleanName: String): String {
        return yearRegex.findAll(cleanName).lastOrNull()?.value.orEmpty()
    }

    @PublishedApi
    internal fun parseAttributesInternal(headerLine: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        unquotedAttrRegex.findAll(headerLine).forEach { match ->
            val key = match.groupValues[1].lowercase()
            val value = match.groupValues[2].trim()
            if (value.isNotEmpty()) {
                map[key] = value
            }
        }
        attributeRegex.findAll(headerLine).forEach { match ->
            val key = match.groupValues[1].lowercase()
            val value = match.groupValues[2].trim()
            if (value.isNotEmpty()) {
                map[key] = value
            }
        }
        return map
    }
}
