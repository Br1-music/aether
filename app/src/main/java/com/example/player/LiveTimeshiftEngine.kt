package com.example.player

import android.content.Context
import android.net.Uri
import com.example.data.remote.NetworkModule
import com.example.domain.model.Channel
import com.example.domain.model.Profile
import com.example.domain.model.ProfileType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Real-time Live TV Timeshift & Sky-Restart state exposed to the Player HUD.
 */
data class LiveTimeshiftState(
    val isLiveChannel: Boolean = false,
    val isPaused: Boolean = false,
    val isTimeshifted: Boolean = false,
    val isRestartFromBeginning: Boolean = false,
    val isDiskBufferActive: Boolean = false,
    /** Milliseconds currently behind live edge (0 when watching live). */
    val liveOffsetMs: Long = 0L,
    /** Total rewindable duration available in either ExoPlayer's live window or local disk buffer. */
    val bufferedWindowMs: Long = 0L,
    /** Current playback position inside the seekable live/timeshift window. */
    val windowPositionMs: Long = 0L,
    /** True when Xtream catch-up is available for the active channel & program. */
    val hasServerRestart: Boolean = false
)

/**
 * Pure URL & HLS playlist helpers used by [LiveTimeshiftDiskBuffer].
 */
object LiveTimeshiftUrlBuilder {

    /**
     * Builds a standard Xtream Codes Timeshift / Catch-up URL to restart the currently airing
     * program from minute 00:00 (Sky Restart), when the active profile is Xtream and the channel
     * advertises catch-up archive support (`catchupDays > 0`).
     */
    fun buildXtreamRestartUrl(
        profile: Profile?,
        channel: Channel?,
        programStartMs: Long,
        programEndMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): String? {
        if (profile == null || channel == null) return null
        if (profile.type != ProfileType.XTREAM) return null
        if (channel.catchupDays <= 0) return null
        val base = profile.serverUrl.trim().trimEnd('/')
        val user = profile.username.trim()
        val pass = profile.password.trim()
        val streamId = channel.streamId.trim()
        if (base.isBlank() || user.isBlank() || pass.isBlank() || streamId.isBlank()) return null
        if (programStartMs <= 0L || programStartMs > nowMs) return null

        val effectiveEnd = if (programEndMs > programStartMs) programEndMs else nowMs + 60 * 60_000L
        val durationMinutes = ((effectiveEnd - programStartMs) / 60_000L).coerceIn(5L, 360L)

        val fmt = SimpleDateFormat("yyyy-MM-dd:HH-mm", Locale.US).apply {
            timeZone = TimeZone.getDefault()
        }
        val startFormatted = fmt.format(Date(programStartMs))
        return "$base/timeshift/${Uri.encode(user)}/${Uri.encode(pass)}/$durationMinutes/$startFormatted/${Uri.encode(streamId)}.ts"
    }

    fun isHlsPlaylistUrl(url: String): Boolean {
        val clean = url.substringBefore("?").substringBefore("#").lowercase(Locale.US)
        return clean.endsWith(".m3u8") || clean.endsWith(".m3u")
    }

    fun isHttpStreamUrl(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.US)
        return lower.startsWith("http://") || lower.startsWith("https://")
    }

    /**
     * Resolves a potentially relative HLS segment or variant URI against its playlist URL.
     */
    fun resolveRelativeUri(playlistUrl: String, entry: String): String {
        val trimmed = entry.trim()
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed
        }
        return runCatching {
            URI(playlistUrl).resolve(trimmed).toString()
        }.getOrDefault(trimmed)
    }

    /**
     * Parses an HLS playlist text.
     * - If it is a master playlist (`#EXT-X-STREAM-INF`), returns the highest-bandwidth VIDEO variant URL
     *   (avoiding audio-only variants so recordings always contain both video and audio).
     * - If it is a media playlist (`#EXTINF`), returns the ordered list of media segment URLs,
     *   any `#EXT-X-MAP` initialization segment URI (for fMP4/CMAF streams), and target duration.
     */
    fun parseHlsPlaylist(playlistUrl: String, body: String): HlsParseResult {
        val lines = body.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        var bestVideoVariantUrl: String? = null
        var bestVideoBandwidth = -1L
        var bestFallbackVariantUrl: String? = null
        var bestFallbackBandwidth = -1L
        var pendingBandwidth: Long? = null
        var pendingIsVideo = true
        var targetDurationSec = 4
        var hasEncryptionKey = false
        var initMapUrl: String? = null
        val segments = mutableListOf<String>()

        for (line in lines) {
            when {
                line.startsWith("#EXT-X-KEY", ignoreCase = true) -> {
                    if (!line.contains("METHOD=NONE", ignoreCase = true)) {
                        hasEncryptionKey = true
                    }
                }
                line.startsWith("#EXT-X-MAP:", ignoreCase = true) -> {
                    val uriMatch = Regex("""URI="([^"]+)"""").find(line)
                    val rawUri = uriMatch?.groupValues?.getOrNull(1)?.trim()
                    if (!rawUri.isNullOrBlank() && initMapUrl == null) {
                        initMapUrl = resolveRelativeUri(playlistUrl, rawUri)
                    }
                }
                line.startsWith("#EXT-X-TARGETDURATION:", ignoreCase = true) -> {
                    val parsed = line.substringAfter(":").trim().toIntOrNull()
                    if (parsed != null && parsed in 1..30) {
                        targetDurationSec = parsed
                    }
                }
                line.startsWith("#EXT-X-STREAM-INF:", ignoreCase = true) -> {
                    val bwMatch = Regex("BANDWIDTH=(\\d+)").find(line)
                    pendingBandwidth = bwMatch?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
                    val hasResolution = line.contains("RESOLUTION=", ignoreCase = true)
                    val codecsMatch = Regex("""CODECS="([^"]+)"""").find(line)
                    val codecsLower = codecsMatch?.groupValues?.getOrNull(1)?.lowercase(Locale.US).orEmpty()
                    val hasVideoCodec = codecsLower.contains("avc") ||
                        codecsLower.contains("hvc") ||
                        codecsLower.contains("hev") ||
                        codecsLower.contains("vp0") ||
                        codecsLower.contains("vp9") ||
                        codecsLower.contains("av01") ||
                        codecsLower.contains("mp4v") ||
                        codecsLower.contains("dvh")
                    // A variant is considered video unless it explicitly lists only audio codecs and no resolution
                    pendingIsVideo = hasResolution || codecsLower.isBlank() || hasVideoCodec
                }
                line.startsWith("#") -> Unit
                else -> {
                    val resolved = resolveRelativeUri(playlistUrl, line)
                    if (pendingBandwidth != null) {
                        if (pendingIsVideo && pendingBandwidth > bestVideoBandwidth) {
                            bestVideoBandwidth = pendingBandwidth
                            bestVideoVariantUrl = resolved
                        }
                        if (pendingBandwidth > bestFallbackBandwidth) {
                            bestFallbackBandwidth = pendingBandwidth
                            bestFallbackVariantUrl = resolved
                        }
                        pendingBandwidth = null
                        pendingIsVideo = true
                    } else {
                        segments.add(resolved)
                    }
                }
            }
        }

        return HlsParseResult(
            variantUrl = bestVideoVariantUrl ?: bestFallbackVariantUrl,
            segments = segments,
            targetDurationSec = targetDurationSec,
            isEncrypted = hasEncryptionKey,
            initMapUrl = initMapUrl
        )
    }

    fun formatOffsetBadge(offsetMs: Long): String {
        val totalSec = (offsetMs / 1000L).coerceAtLeast(0L)
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return if (h > 0L) {
            String.format(Locale.US, "-%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "-%02d:%02d", m, s)
        }
    }
}

data class HlsParseResult(
    val variantUrl: String?,
    val segments: List<String>,
    val targetDurationSec: Int,
    val isEncrypted: Boolean,
    val initMapUrl: String? = null
)

/**
 * Aligns incoming live MPEG-TS stream chunks onto strict 188-byte (`0x47`) packet boundaries
 * and waits for the first PAT (`PID 0x0000`) packet before emitting output bytes.
 *
 * Why this is essential for video+audio DVR recordings:
 * - Direct HTTP IPTV streams frequently start mid-packet (not on `0x47`) and mid-GOP (before PAT/PMT).
 * - Without clean `0x47` alignment + initial PAT, Media3's `DefaultExtractorsFactory` fails
 *   `TsExtractor.sniff()` and falls through to `AdtsExtractor` / `Mp3Extractor`, playing AUDIO ONLY
 *   with a completely black screen.
 * - Non-TS formats (such as fMP4 `ftyp` or Matroska) are automatically detected and passed through
 *   untouched so CMAF/fMP4 HLS streams remain 100% intact.
 */
class MpegTsPacketSynchronizer {

    companion object {
        const val TS_PACKET_SIZE = 188
        const val TS_SYNC_BYTE: Byte = 0x47
        private const val SYNC_CONSECUTIVE_PACKETS = 5
        private const val SYNC_WINDOW_BYTES = TS_PACKET_SIZE * SYNC_CONSECUTIVE_PACKETS
        private const val NON_TS_PASSTHROUGH_THRESHOLD = 32 * 1024
        private const val MAX_PACKETS_WITHOUT_PAT = 4096
    }

    private enum class Mode {
        DETECTING_SYNC,
        WAITING_FOR_PAT,
        STREAMING_TS,
        PASSTHROUGH
    }

    private var mode: Mode = Mode.DETECTING_SYNC
    private var carry = ByteArray(0)
    private var packetsScannedBeforePat = 0
    private var patFallbackBuffer = ByteArray(0)

    fun processChunk(
        data: ByteArray,
        length: Int,
        out: java.io.OutputStream,
        maxBytesToWrite: Long = Long.MAX_VALUE
    ): Long {
        if (length <= 0 || maxBytesToWrite <= 0L) return 0L

        if (mode == Mode.PASSTHROUGH) {
            val allowed = minOf(length.toLong(), maxBytesToWrite).toInt()
            if (allowed > 0) out.write(data, 0, allowed)
            return allowed.toLong()
        }

        val combined = if (carry.isEmpty()) {
            data.copyOf(length)
        } else {
            ByteArray(carry.size + length).also { buf ->
                System.arraycopy(carry, 0, buf, 0, carry.size)
                System.arraycopy(data, 0, buf, carry.size, length)
            }
        }
        carry = ByteArray(0)

        var offset = 0
        var written = 0L

        if (mode == Mode.DETECTING_SYNC) {
            // Fast-path: detect MP4/fMP4 (`ftyp`/`styp`/`moov`/`moof`) or Matroska (`1A 45 DF A3`)
            if (isKnownNonTsHeader(combined)) {
                mode = Mode.PASSTHROUGH
                val allowed = minOf(combined.size.toLong(), maxBytesToWrite).toInt()
                if (allowed > 0) out.write(combined, 0, allowed)
                return allowed.toLong()
            }

            val syncPos = findSyncOffset(combined, 0)
            if (syncPos >= 0) {
                offset = syncPos
                mode = Mode.WAITING_FOR_PAT
            } else {
                if (combined.size >= NON_TS_PASSTHROUGH_THRESHOLD) {
                    // Stream is not standard 188-byte MPEG-TS; fall back to lossless passthrough
                    mode = Mode.PASSTHROUGH
                    val allowed = minOf(combined.size.toLong(), maxBytesToWrite).toInt()
                    if (allowed > 0) out.write(combined, 0, allowed)
                    return allowed.toLong()
                }
                carry = combined
                return 0L
            }
        }

        while (offset + TS_PACKET_SIZE <= combined.size && written < maxBytesToWrite) {
            // Verify packet sync byte; if lost mid-stream (e.g., corrupted segment), re-sync
            if (combined[offset] != TS_SYNC_BYTE) {
                val resync = findSyncOffset(combined, offset)
                if (resync >= 0) {
                    offset = resync
                    continue
                } else {
                    break
                }
            }

            if (mode == Mode.WAITING_FOR_PAT) {
                val pid = ((combined[offset + 1].toInt() and 0x1F) shl 8) or
                    (combined[offset + 2].toInt() and 0xFF)
                if (pid == 0x0000) {
                    mode = Mode.STREAMING_TS
                    patFallbackBuffer = ByteArray(0)
                    // Emit this PAT packet and all subsequent aligned 188-byte packets
                    if (written + TS_PACKET_SIZE <= maxBytesToWrite) {
                        out.write(combined, offset, TS_PACKET_SIZE)
                        written += TS_PACKET_SIZE
                    }
                    offset += TS_PACKET_SIZE
                } else {
                    packetsScannedBeforePat++
                    // Keep a rolling tail of recent clean packets in case a non-standard stream omits PAT
                    if (packetsScannedBeforePat >= MAX_PACKETS_WITHOUT_PAT) {
                        mode = Mode.STREAMING_TS
                        val fallbackLen = minOf(patFallbackBuffer.size.toLong(), maxBytesToWrite - written).toInt()
                        val alignedFallback = (fallbackLen / TS_PACKET_SIZE) * TS_PACKET_SIZE
                        if (alignedFallback > 0) {
                            out.write(patFallbackBuffer, 0, alignedFallback)
                            written += alignedFallback
                        }
                        patFallbackBuffer = ByteArray(0)
                        if (written + TS_PACKET_SIZE <= maxBytesToWrite) {
                            out.write(combined, offset, TS_PACKET_SIZE)
                            written += TS_PACKET_SIZE
                        }
                    } else if (patFallbackBuffer.size < TS_PACKET_SIZE * 64) {
                        val next = ByteArray(patFallbackBuffer.size + TS_PACKET_SIZE)
                        System.arraycopy(patFallbackBuffer, 0, next, 0, patFallbackBuffer.size)
                        System.arraycopy(combined, offset, next, patFallbackBuffer.size, TS_PACKET_SIZE)
                        patFallbackBuffer = next
                    }
                    offset += TS_PACKET_SIZE
                }
            } else {
                // Mode.STREAMING_TS: write strictly complete 188-byte packets
                if (written + TS_PACKET_SIZE > maxBytesToWrite) break
                out.write(combined, offset, TS_PACKET_SIZE)
                written += TS_PACKET_SIZE
                offset += TS_PACKET_SIZE
            }
        }

        if (offset < combined.size && written < maxBytesToWrite) {
            carry = combined.copyOfRange(offset, combined.size)
        }
        return written
    }

    /**
     * Discards any partial trailing packet bytes between discrete HLS `.ts` segments so the next
     * segment always begins cleanly on a `0x47` packet boundary while preserving PAT-locked state.
     */
    fun resetSegmentBoundary() {
        if (mode == Mode.STREAMING_TS || mode == Mode.WAITING_FOR_PAT) {
            carry = ByteArray(0)
        }
    }

    private fun isKnownNonTsHeader(buf: ByteArray): Boolean {
        if (buf.size >= 8) {
            val b4 = buf[4].toInt().toChar()
            val b5 = buf[5].toInt().toChar()
            val b6 = buf[6].toInt().toChar()
            val b7 = buf[7].toInt().toChar()
            val box = "$b4$b5$b6$b7"
            if (box == "ftyp" || box == "styp" || box == "moov" || box == "moof") {
                return true
            }
        }
        if (buf.size >= 4 &&
            buf[0] == 0x1A.toByte() &&
            buf[1] == 0x45.toByte() &&
            buf[2] == 0xDF.toByte() &&
            buf[3] == 0xA3.toByte()
        ) {
            return true
        }
        return false
    }

    private fun findSyncOffset(buf: ByteArray, start: Int): Int {
        if (buf.size - start < SYNC_WINDOW_BYTES) return -1
        val limit = buf.size - SYNC_WINDOW_BYTES
        for (i in start..limit) {
            if (buf[i] == TS_SYNC_BYTE &&
                buf[i + TS_PACKET_SIZE] == TS_SYNC_BYTE &&
                buf[i + TS_PACKET_SIZE * 2] == TS_SYNC_BYTE &&
                buf[i + TS_PACKET_SIZE * 3] == TS_SYNC_BYTE &&
                buf[i + TS_PACKET_SIZE * 4] == TS_SYNC_BYTE
            ) {
                return i
            }
        }
        return -1
    }
}

/**
 * Shared live stream byte-capture helper supporting both continuous HTTP MPEG-TS streams
 * and live HLS (`.m3u8`) segment playlists, writing cleanly aligned packets into an output `.ts` file.
 */
internal object LiveStreamCapturePump {

    private val streamClient: OkHttpClient by lazy {
        NetworkModule.playerOkHttpClient.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Captures a live stream starting from its CURRENT live edge into [outputFile] until
     * the calling coroutine is cancelled, [maxBytes] is reached, or a fatal error occurs.
     */
    suspend fun pumpLiveStreamToFile(
        streamUrl: String,
        userAgent: String,
        referer: String,
        outputFile: File,
        maxBytes: Long = Long.MAX_VALUE,
        onProgress: (bytesWritten: Long) -> Unit
    ) {
        if (!LiveTimeshiftUrlBuilder.isHttpStreamUrl(streamUrl)) {
            throw IllegalArgumentException("URL stream non valido per la cattura live")
        }
        outputFile.parentFile?.mkdirs()

        val effectiveUa = userAgent.ifBlank { "AetherIPTV/1.0 (Android; DVR)" }
        if (LiveTimeshiftUrlBuilder.isHlsPlaylistUrl(streamUrl)) {
            pumpHlsLiveStream(
                initialUrl = streamUrl,
                userAgent = effectiveUa,
                referer = referer,
                outputFile = outputFile,
                maxBytes = maxBytes,
                onProgress = onProgress
            )
        } else {
            pumpDirectHttpStream(
                streamUrl = streamUrl,
                userAgent = effectiveUa,
                referer = referer,
                outputFile = outputFile,
                maxBytes = maxBytes,
                onProgress = onProgress
            )
        }
    }

    private fun buildRequest(url: String, userAgent: String, referer: String): Request {
        return Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .apply {
                if (referer.isNotBlank()) header("Referer", referer)
            }
            .build()
    }

    private suspend fun pumpDirectHttpStream(
        streamUrl: String,
        userAgent: String,
        referer: String,
        outputFile: File,
        maxBytes: Long,
        onProgress: (Long) -> Unit
    ) {
        val request = buildRequest(streamUrl, userAgent, referer)
        val call = streamClient.newCall(request)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Server stream HTTP ${response.code}")
                }
                val contentType = response.header("Content-Type").orEmpty().lowercase(Locale.US)
                // Some IPTV URLs lack .m3u8 extension yet serve an HLS manifest
                if (contentType.contains("mpegurl") || contentType.contains("vnd.apple")) {
                    val manifestText = response.body?.string().orEmpty()
                    if (manifestText.contains("#EXTM3U", ignoreCase = true)) {
                        pumpHlsLiveStream(
                            initialUrl = response.request.url.toString(),
                            userAgent = userAgent,
                            referer = referer,
                            outputFile = outputFile,
                            maxBytes = maxBytes,
                            onProgress = onProgress
                        )
                        return
                    }
                }
                val input = response.body?.byteStream()
                    ?: throw IllegalStateException("Flusso video vuoto")
                var totalBytes = 0L
                val buffer = ByteArray(32 * 1024)
                val tsSync = MpegTsPacketSynchronizer()
                BufferedOutputStream(FileOutputStream(outputFile, false), 64 * 1024).use { out ->
                    var lastNotifyMs = 0L
                    while (kotlinx.coroutines.currentCoroutineContext().isActive && totalBytes < maxBytes) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        val written = tsSync.processChunk(
                            data = buffer,
                            length = read,
                            out = out,
                            maxBytesToWrite = maxBytes - totalBytes
                        )
                        totalBytes += written
                        val now = System.currentTimeMillis()
                        if (now - lastNotifyMs >= 400L) {
                            out.flush()
                            onProgress(totalBytes)
                            lastNotifyMs = now
                        }
                    }
                    out.flush()
                    onProgress(totalBytes)
                }
            }
        } catch (ce: CancellationException) {
            runCatching { call.cancel() }
            throw ce
        }
    }

    private suspend fun pumpHlsLiveStream(
        initialUrl: String,
        userAgent: String,
        referer: String,
        outputFile: File,
        maxBytes: Long,
        onProgress: (Long) -> Unit
    ) {
        var mediaPlaylistUrl = initialUrl
        val seenSegments = LinkedHashSet<String>()
        var isFirstPoll = true
        var totalBytes = 0L
        var initMapWritten = false
        var isFmp4Stream = false
        val tsSync = MpegTsPacketSynchronizer()

        BufferedOutputStream(FileOutputStream(outputFile, false), 64 * 1024).use { out ->
            while (kotlinx.coroutines.currentCoroutineContext().isActive && totalBytes < maxBytes) {
                val manifestCall = streamClient.newCall(buildRequest(mediaPlaylistUrl, userAgent, referer))
                val manifestText = try {
                    manifestCall.execute().use { resp ->
                        if (!resp.isSuccessful) {
                            throw IllegalStateException("Playlist HLS HTTP ${resp.code}")
                        }
                        mediaPlaylistUrl = resp.request.url.toString()
                        resp.body?.string().orEmpty()
                    }
                } catch (ce: CancellationException) {
                    runCatching { manifestCall.cancel() }
                    throw ce
                }

                val parsed = LiveTimeshiftUrlBuilder.parseHlsPlaylist(mediaPlaylistUrl, manifestText)
                if (parsed.variantUrl != null && parsed.segments.isEmpty()) {
                    mediaPlaylistUrl = parsed.variantUrl
                    continue
                }
                if (parsed.isEncrypted) {
                    throw IllegalStateException("Flusso protetto/criptato non registrabile localmente")
                }

                // For fMP4/CMAF HLS streams, write the #EXT-X-MAP initialization segment FIRST
                // so the video+audio decoder has the `ftyp` + `moov` track headers.
                val initUrl = parsed.initMapUrl
                if (initUrl != null && !initMapWritten) {
                    val initCall = streamClient.newCall(buildRequest(initUrl, userAgent, referer))
                    try {
                        initCall.execute().use { initResp ->
                            if (initResp.isSuccessful) {
                                val initBytes = initResp.body?.bytes()
                                if (initBytes != null && initBytes.isNotEmpty()) {
                                    val allowed = minOf(initBytes.size.toLong(), maxBytes - totalBytes).toInt()
                                    if (allowed > 0) {
                                        out.write(initBytes, 0, allowed)
                                        totalBytes += allowed
                                        out.flush()
                                        initMapWritten = true
                                        isFmp4Stream = true
                                    }
                                }
                            }
                        }
                    } catch (ce: CancellationException) {
                        runCatching { initCall.cancel() }
                        throw ce
                    } catch (_: Throwable) {
                        // Continue and attempt normal capture
                    }
                }

                // On first poll, start RIGHT FROM THE LIVE EDGE (last segment) so recording begins
                // from the exact point in the live broadcast where the user pressed Record!
                val candidateSegments = if (isFirstPoll) {
                    isFirstPoll = false
                    parsed.segments.dropLast(1).forEach { seenSegments.add(it) }
                    parsed.segments.takeLast(1)
                } else {
                    parsed.segments
                }

                for (segUrl in candidateSegments) {
                    if (!kotlinx.coroutines.currentCoroutineContext().isActive || totalBytes >= maxBytes) break
                    if (!seenSegments.add(segUrl)) continue
                    // Cap deduplication set size so multi-hour recordings stay O(1) RAM
                    if (seenSegments.size > 400) {
                        val iter = seenSegments.iterator()
                        repeat(100) {
                            if (iter.hasNext()) {
                                iter.next()
                                iter.remove()
                            }
                        }
                    }

                    val segCall = streamClient.newCall(buildRequest(segUrl, userAgent, referer))
                    try {
                        segCall.execute().use { segResp ->
                            if (segResp.isSuccessful) {
                                val bytes = segResp.body?.byteStream() ?: return@use
                                val buf = ByteArray(32 * 1024)
                                if (!isFmp4Stream) {
                                    tsSync.resetSegmentBoundary()
                                }
                                while (kotlinx.coroutines.currentCoroutineContext().isActive && totalBytes < maxBytes) {
                                    val r = bytes.read(buf)
                                    if (r <= 0) break
                                    if (isFmp4Stream) {
                                        val allowed = minOf(r.toLong(), maxBytes - totalBytes).toInt()
                                        out.write(buf, 0, allowed)
                                        totalBytes += allowed
                                    } else {
                                        val written = tsSync.processChunk(
                                            data = buf,
                                            length = r,
                                            out = out,
                                            maxBytesToWrite = maxBytes - totalBytes
                                        )
                                        totalBytes += written
                                    }
                                }
                                out.flush()
                                onProgress(totalBytes)
                            }
                        }
                    } catch (ce: CancellationException) {
                        runCatching { segCall.cancel() }
                        throw ce
                    } catch (_: Throwable) {
                        // Skip single dropped live segment and continue capturing
                    }
                }

                val pollDelayMs = (parsed.targetDurationSec * 500L).coerceIn(1200L, 4500L)
                delay(pollDelayMs)
            }
        }
    }
}

/**
 * Manages a temporary local disk timeshift buffer (`cacheDir/aether_timeshift/`) so users can
 * pause a Live TV program for as long as they want, resume from the exact paused moment, rewind,
 * fast-forward, or restart from the beginning of the buffered session even on continuous MPEG-TS
 * streams that do not support native server seeking.
 */
class LiveTimeshiftDiskBuffer(private val context: Context) {

    companion object {
        private const val MAX_TIMESHIFT_BYTES = 256L * 1024L * 1024L // 256 MB cap (safe for Fire TV)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var captureJob: Job? = null

    private var activeFile: File? = null
    private var startedAtMs: Long = 0L

    private val _isCapturing = MutableStateFlow(false)
    val isCapturing: StateFlow<Boolean> = _isCapturing.asStateFlow()

    private val _bytesBuffered = MutableStateFlow(0L)
    val bytesBuffered: StateFlow<Long> = _bytesBuffered.asStateFlow()

    val bufferFile: File?
        get() = activeFile

    val captureStartedAtMs: Long
        get() = startedAtMs

    fun bufferedDurationMs(nowMs: Long = System.currentTimeMillis()): Long {
        if (!_isCapturing.value || startedAtMs <= 0L) return 0L
        return (nowMs - startedAtMs).coerceAtLeast(0L)
    }

    fun startCapturing(
        streamUrl: String,
        userAgent: String,
        referer: String
    ): File? {
        if (!LiveTimeshiftUrlBuilder.isHttpStreamUrl(streamUrl)) return null
        stopAndDelete()

        val dir = File(context.cacheDir, "aether_timeshift").apply { mkdirs() }
        // Clean any orphaned temp files from earlier crashes
        dir.listFiles()?.forEach { runCatching { it.delete() } }

        val targetFile = File(dir, "timeshift_${System.currentTimeMillis()}.ts")
        activeFile = targetFile
        startedAtMs = System.currentTimeMillis()
        _bytesBuffered.value = 0L
        _isCapturing.value = true

        captureJob = scope.launch {
            try {
                LiveStreamCapturePump.pumpLiveStreamToFile(
                    streamUrl = streamUrl,
                    userAgent = userAgent,
                    referer = referer,
                    outputFile = targetFile,
                    maxBytes = MAX_TIMESHIFT_BYTES,
                    onProgress = { bytes ->
                        _bytesBuffered.value = bytes
                    }
                )
            } catch (_: CancellationException) {
                // Normal teardown
            } catch (_: Throwable) {
                // Keep whatever bytes were already captured playable
            } finally {
                _isCapturing.value = false
            }
        }
        return targetFile
    }

    fun stopAndDelete() {
        captureJob?.cancel()
        captureJob = null
        _isCapturing.value = false
        _bytesBuffered.value = 0L
        startedAtMs = 0L
        val file = activeFile
        activeFile = null
        if (file != null) {
            runCatching { file.delete() }
        }
    }
}
