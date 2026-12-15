package com.example.player

import androidx.media3.common.MimeTypes
import java.net.URLDecoder

/**
 * Result of parsing any IPTV / M3U / M3U8 stream URL, extracting inline pipe-delimited
 * HTTP headers (`url|User-Agent=...&Referer=...&Origin=...&Cookie=...&Authorization=...`)
 * and classifying the optimal initial Media3 MIME type hint.
 */
data class ParsedStreamTarget(
    val cleanUrl: String,
    val userAgent: String,
    val referer: String,
    val extraHeaders: Map<String, String>,
    val initialMimeType: String?
)

object StreamUrlHeaderParser {

    val FALLBACK_USER_AGENTS: List<String> = listOf(
        "VLC/3.0.20 LibVLC/3.0.20",
        "Lavf/60.16.100",
        "Mozilla/5.0 (Linux; Android 14; AFTMM) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
    )

    fun parse(
        rawUrl: String,
        explicitUserAgent: String = "",
        explicitReferer: String = ""
    ): ParsedStreamTarget {
        val trimmed = rawUrl.trim()
        val pipeIdx = trimmed.indexOf('|')
        val cleanUrl = if (pipeIdx >= 0) trimmed.substring(0, pipeIdx).trim() else trimmed
        val headerSegment = if (pipeIdx >= 0 && pipeIdx + 1 < trimmed.length) {
            trimmed.substring(pipeIdx + 1).trim()
        } else {
            ""
        }

        val parsedHeaders = linkedMapOf<String, String>()
        var inlineUa = ""
        var inlineReferer = ""

        if (headerSegment.isNotBlank()) {
            val pairs = headerSegment.split('&', ';')
            for (pair in pairs) {
                val eq = pair.indexOf('=')
                if (eq <= 0) continue
                val rawKey = pair.substring(0, eq).trim()
                val rawVal = pair.substring(eq + 1).trim()
                if (rawKey.isBlank() || rawVal.isBlank()) continue
                val decodedVal = runCatching {
                    URLDecoder.decode(rawVal, Charsets.UTF_8.name())
                }.getOrDefault(rawVal)
                when (rawKey.lowercase()) {
                    "user-agent", "useragent", "ua" -> inlineUa = decodedVal
                    "referer", "referrer" -> inlineReferer = decodedVal
                    "origin" -> parsedHeaders["Origin"] = decodedVal
                    "cookie" -> parsedHeaders["Cookie"] = decodedVal
                    "authorization", "auth" -> parsedHeaders["Authorization"] = decodedVal
                    "x-forwarded-for" -> parsedHeaders["X-Forwarded-For"] = decodedVal
                    else -> parsedHeaders[rawKey] = decodedVal
                }
            }
        }

        val resolvedUa = explicitUserAgent.ifBlank { inlineUa }
        val resolvedRef = explicitReferer.ifBlank { inlineReferer }
        if (resolvedRef.isNotBlank()) {
            parsedHeaders["Referer"] = resolvedRef
        }

        return ParsedStreamTarget(
            cleanUrl = cleanUrl,
            userAgent = resolvedUa,
            referer = resolvedRef,
            extraHeaders = parsedHeaders,
            initialMimeType = detectInitialMimeType(cleanUrl)
        )
    }

    /**
     * Detects the best initial Media3 MIME hint for any M3U / M3U8 / MPEG-TS / DASH / VOD URL,
     * including query-parameter formats (`output=m3u8`, `output=ts`, `output=mpegts`, `type=m3u8`).
     */
    fun detectInitialMimeType(url: String): String? {
        val lowerFull = url.trim().lowercase()
        val pathOnly = lowerFull.substringBefore('?').substringBefore('#')
        val queryOnly = lowerFull.substringAfter('?', "").substringBefore('#')

        return when {
            pathOnly.endsWith(".m3u8") ||
                pathOnly.endsWith(".m3u") ||
                queryOnly.contains("output=m3u8") ||
                queryOnly.contains("output=hls") ||
                queryOnly.contains("format=m3u8") ||
                queryOnly.contains("type=m3u8") ||
                queryOnly.contains("ext=m3u8") ||
                queryOnly.contains(".m3u8") ||
                pathOnly.contains("/hls/") -> MimeTypes.APPLICATION_M3U8

            pathOnly.endsWith(".mpd") ||
                queryOnly.contains("output=dash") ||
                queryOnly.contains("format=mpd") ||
                queryOnly.contains(".mpd") -> MimeTypes.APPLICATION_MPD

            pathOnly.endsWith(".ts") ||
                pathOnly.endsWith(".m2ts") ||
                queryOnly.contains("output=ts") ||
                queryOnly.contains("output=mpegts") ||
                queryOnly.contains("type=ts") -> MimeTypes.VIDEO_MP2T

            else -> null
        }
    }

    /**
     * Returns the alternate protocol MIME type to try when an IPTV server lies about its extension
     * (e.g. a `.ts` or extensionless URL actually returning an HLS `#EXTM3U` manifest, or a `.m3u8`
     * URL returning raw MPEG-TS packets).
     */
    fun nextFallbackMimeType(currentMime: String?): String? = when (currentMime) {
        MimeTypes.APPLICATION_M3U8 -> MimeTypes.VIDEO_MP2T
        MimeTypes.VIDEO_MP2T -> MimeTypes.APPLICATION_M3U8
        null -> MimeTypes.APPLICATION_M3U8
        else -> null
    }
}
