package com.example.player

import android.content.Context
import android.net.Uri
import android.os.Build
import android.view.SurfaceHolder
import androidx.annotation.OptIn
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer as VlcMediaPlayer
import org.videolan.libvlc.interfaces.IMedia
import org.videolan.libvlc.interfaces.IVLCVout
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.extractor.ts.TsExtractor
import com.example.data.remote.NetworkModule
import com.example.domain.model.BufferPreset
import com.example.domain.model.ExternalPlayerOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileInputStream

data class MediaTrackInfo(
    val groupIndex: Int,
    val trackIndex: Int,
    val trackType: Int,
    val label: String,
    val language: String,
    val isSelected: Boolean
)

data class PlayerPlaybackState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val currentPositionMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val isMuted: Boolean = false,
    val volume: Float = 1.0f,
    val errorMessage: String? = null,
    val audioTracks: List<MediaTrackInfo> = emptyList(),
    val subtitleTracks: List<MediaTrackInfo> = emptyList(),
    val subtitlesDisabled: Boolean = false,
    val isEnded: Boolean = false,
    val isCurrentMediaItemLive: Boolean = false,
    val isCurrentMediaItemSeekable: Boolean = false,
    val liveOffsetMs: Long = 0L,
    val liveWindowDurationMs: Long = 0L
)

/**
 * Unified dual-engine in-app playback manager engineered for ultra-fast Live TV zapping
 * and universal M3U / M3U8 / MPEG-TS / DASH / MKV / VOD compatibility using exclusively
 * AndroidX Media3 (ExoPlayer) and libVLC:
 * 1. INTERNAL           — Media3 ExoPlayer (Hardware MediaCodec + Async Queueing + Chunkless HLS)
 * 2. MEDIA3_COMPAT      — Media3 ExoPlayer (Software/Compatibility fallback + lenient TS/MKV extractors)
 * 3. MEDIA3_LOW_LATENCY — Media3 ExoPlayer (Ultra-fast zapping tuning)
 * 4. LIBVLC             — Integrated libVLC (libvlc.so) bound to an in-app SurfaceView
 */
@OptIn(UnstableApi::class)
class AetherPlayerManager(private val context: Context) {

    private var exoPlayer: ExoPlayer? = null
    private var activePlayerListener: Player.Listener? = null
    private val playbackSessionId = java.util.concurrent.atomic.AtomicLong(0L)
    private var currentHeadersKey: String = ""
    private var currentDataSourceFactory: DefaultDataSource.Factory? = null

    private var libVlc: LibVLC? = null
    private var vlcPlayer: VlcMediaPlayer? = null
    private var vlcSurfaceHolder: SurfaceHolder? = null
    private var vlcSurfaceWidth: Int = 0
    private var vlcSurfaceHeight: Int = 0
    private var vlcPendingStartPositionMs: Long = 0L
    private var vlcInitialSeekApplied: Boolean = false

    private var activeStreamUrl: String = ""
    private var activeUserAgent: String = ""
    private var activeReferer: String = ""
    private var activeExtraHeaders: Map<String, String> = emptyMap()
    private var activeBufferPreset: BufferPreset = BufferPreset.BALANCED
    private var activeStartPositionMs: Long = 0L
    private var activeExternalSubtitleUri: Uri? = null
    private var activeMimeHint: String? = null

    private var protocolFallbackAttempted: Boolean = false
    private var uaFallbackIndex: Int = 0
    private var decoderFallbackAttempted: Boolean = false
    private var libVlcFallbackAttempted: Boolean = false

    private val _activeEngine = MutableStateFlow(ExternalPlayerOption.INTERNAL)
    val activeEngine: StateFlow<ExternalPlayerOption> = _activeEngine.asStateFlow()

    private val _activePlayer = MutableStateFlow<ExoPlayer?>(null)
    val activePlayer: StateFlow<ExoPlayer?> = _activePlayer.asStateFlow()

    private val _vlcVideoSize = MutableStateFlow(0 to 0)
    val vlcVideoSize: StateFlow<Pair<Int, Int>> = _vlcVideoSize.asStateFlow()

    private val _state = MutableStateFlow(PlayerPlaybackState())
    val state: StateFlow<PlayerPlaybackState> = _state.asStateFlow()

    private val vlcLayoutListener = IVLCVout.OnNewVideoLayoutListener { _, width, height, visibleWidth, visibleHeight, _, _ ->
        val effectiveW = if (visibleWidth > 0) visibleWidth else width
        val effectiveH = if (visibleHeight > 0) visibleHeight else height
        if (effectiveW > 0 && effectiveH > 0) {
            _vlcVideoSize.value = effectiveW to effectiveH
        }
    }

    fun attachVlcSurface(holder: SurfaceHolder?, width: Int = 0, height: Int = 0) {
        vlcSurfaceHolder = holder
        if (width > 0 && height > 0) {
            vlcSurfaceWidth = width
            vlcSurfaceHeight = height
        }
        val vp = vlcPlayer ?: return
        runCatching {
            val vout = vp.vlcVout
            if (holder == null) {
                if (vout.areViewsAttached()) {
                    vout.detachViews()
                }
            } else {
                if (vout.areViewsAttached()) {
                    vout.detachViews()
                }
                vout.setVideoSurface(holder.surface, holder)
                if (vlcSurfaceWidth > 0 && vlcSurfaceHeight > 0) {
                    vout.setWindowSize(vlcSurfaceWidth, vlcSurfaceHeight)
                }
                vout.attachViews(vlcLayoutListener)
            }
        }
    }

    fun updateVlcWindowSize(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        vlcSurfaceWidth = width
        vlcSurfaceHeight = height
        val vp = vlcPlayer ?: return
        runCatching {
            if (vp.vlcVout.areViewsAttached()) {
                vp.vlcVout.setWindowSize(width, height)
            }
        }
    }

    /**
     * Immediately stops and flushes any active ExoPlayer or libVLC stream,
     * invalidates pending async callbacks, and emits a clean loading state before a channel switch.
     * Prevents audio overlap and stale decoder buffers during rapid zapping.
     */
    fun prepareForChannelSwitch() {
        playbackSessionId.incrementAndGet()
        releaseVlcInternal()
        exoPlayer?.let { player ->
            runCatching {
                player.playWhenReady = false
                player.stop()
                player.clearMediaItems()
            }
        }
        _state.value = _state.value.copy(
            isPlaying = false,
            isBuffering = true,
            isEnded = false,
            currentPositionMs = 0L,
            bufferedPositionMs = 0L,
            durationMs = 0L,
            errorMessage = null,
            audioTracks = emptyList(),
            subtitleTracks = emptyList()
        )
    }

    fun getOrCreatePlayer(
        userAgent: String,
        referer: String = "",
        bufferPreset: BufferPreset = BufferPreset.BALANCED,
        engine: ExternalPlayerOption = ExternalPlayerOption.INTERNAL,
        extraHeaders: Map<String, String> = emptyMap()
    ): ExoPlayer {
        val effectiveEngine = if (engine == ExternalPlayerOption.LIBVLC) {
            ExternalPlayerOption.INTERNAL
        } else {
            engine
        }
        val mergedHeaders = buildMap {
            putAll(extraHeaders)
            if (referer.isNotBlank()) put("Referer", referer)
        }
        val headersSig = mergedHeaders.entries.sortedBy { it.key }.joinToString(";") { "${it.key}=${it.value}" }
        val key = "${effectiveEngine.name}|$userAgent|$headersSig|${bufferPreset.name}"
        val existing = exoPlayer
        if (existing != null && currentHeadersKey == key) {
            return existing
        }

        // Safely detach and stop prior instances before rebuilding so hardware codecs never deadlock
        releaseVlcInternal()
        releaseInternal(existing)
        currentHeadersKey = key

        val httpDataSourceFactory = OkHttpDataSource.Factory(NetworkModule.playerOkHttpClient)
            .setUserAgent(userAgent.ifBlank { "AetherIPTV/2.2 (Android; Media3)" })
            .apply {
                if (mergedHeaders.isNotEmpty()) {
                    setDefaultRequestProperties(mergedHeaders)
                }
            }
        // Wrap OkHttp inside DefaultDataSource so both HTTP/HTTPS streams AND local file://
        // timeshift buffers play cleanly through the exact same player.
        val dataSourceFactory = DefaultDataSource.Factory(context, httpDataSourceFactory)
        currentDataSourceFactory = dataSourceFactory

        val (minBuf, maxBuf, startBuf, rebuf) = when (effectiveEngine) {
            ExternalPlayerOption.MEDIA3_LOW_LATENCY -> intArrayOf(1_500, 6_000, 450, 1_000)
            ExternalPlayerOption.MEDIA3_COMPAT -> intArrayOf(
                bufferPreset.minBufferMs.coerceAtLeast(5_000),
                bufferPreset.maxBufferMs.coerceAtLeast(24_000),
                bufferPreset.bufferForPlaybackMs.coerceAtLeast(1_500),
                bufferPreset.bufferForRebufferMs.coerceAtLeast(3_000)
            )
            else -> intArrayOf(
                bufferPreset.minBufferMs.coerceIn(2_500, 10_000),
                bufferPreset.maxBufferMs.coerceIn(10_000, 28_000),
                bufferPreset.bufferForPlaybackMs.coerceIn(550, 2_000),
                bufferPreset.bufferForRebufferMs.coerceIn(1_200, 3_500)
            )
        }

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(minBuf, maxBuf, startBuf, rebuf)
            // Keep 90s of keyframe back-buffer for instant Live TV pause/resume while keeping
            // Fire TV Stick RAM lean and channel-zapping start time sub-second.
            .setBackBuffer(90_000, true)
            .setTargetBufferBytes(20 * 1024 * 1024)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val renderersFactory = DefaultRenderersFactory(context).apply {
            setEnableDecoderFallback(true)
            // Async MediaCodec buffer queueing substantially reduces frame drops on Fire TV Stick
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                forceEnableMediaCodecAsynchronousQueueing()
            }
            setExtensionRendererMode(
                when (effectiveEngine) {
                    ExternalPlayerOption.MEDIA3_COMPAT -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                    else -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                }
            )
        }

        // Lenient MPEG-TS flags for universal DVB-T / IPTV H.264 / HEVC / AAC / AC3 streams
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setTsExtractorFlags(
                if (effectiveEngine == ExternalPlayerOption.MEDIA3_COMPAT) {
                    DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                        DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS or
                        DefaultTsPayloadReaderFactory.FLAG_IGNORE_SPLICE_INFO_STREAM
                } else {
                    DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                        DefaultTsPayloadReaderFactory.FLAG_IGNORE_SPLICE_INFO_STREAM
                }
            )
            .setTsExtractorTimestampSearchBytes(TsExtractor.DEFAULT_TIMESTAMP_SEARCH_BYTES * 8)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)

        val player = ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setSeekBackIncrementMs(10_000L)
            .setSeekForwardIncrementMs(10_000L)
            .setReleaseTimeoutMs(500L)
            .build()

        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (exoPlayer !== player) return
                _state.value = _state.value.copy(isPlaying = isPlaying)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (exoPlayer !== player) return
                val safeDuration = runCatching { player.duration.coerceAtLeast(0L) }.getOrDefault(0L)
                _state.value = _state.value.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    isEnded = playbackState == Player.STATE_ENDED,
                    durationMs = safeDuration
                )
            }

            override fun onTracksChanged(tracks: Tracks) {
                if (exoPlayer !== player) return
                runCatching { extractTracks(tracks) }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (exoPlayer !== player) return
                if (tryUniversalAutoRecovery(error)) {
                    return
                }
                _state.value = _state.value.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = error.localizedMessage ?: "Errore riproduzione stream"
                )
            }
        }
        player.playWhenReady = true
        player.addListener(listener)

        exoPlayer = player
        activePlayerListener = listener
        _activePlayer.value = player
        _activeEngine.value = effectiveEngine
        return player
    }

    /**
     * Universal automatic stream recovery chain for heterogeneous M3U/M3U8/IPTV providers:
     * 1) Protocol mismatch (HLS <-> MPEG-TS / auto-sniff)
     * 2) HTTP 401/403/406 or connection block -> compatible IPTV User-Agent rotation (VLC / Lavf)
     * 3) Hardware decoder failure -> MEDIA3_COMPAT software/lenient fallback
     */
    private fun tryUniversalAutoRecovery(error: PlaybackException): Boolean {
        if (activeStreamUrl.isBlank()) return false
        val code = error.errorCode
        val msg = error.message.orEmpty()
        val isLocal = activeStreamUrl.startsWith("file://", ignoreCase = true)

        val isDecoderErr = code == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
            code == PlaybackException.ERROR_CODE_DECODING_FAILED ||
            code == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ||
            msg.contains("MediaCodec", ignoreCase = true)

        if (isDecoderErr && !decoderFallbackAttempted && _activeEngine.value != ExternalPlayerOption.MEDIA3_COMPAT) {
            decoderFallbackAttempted = true
            playMediaInternal(
                cleanUrl = activeStreamUrl,
                userAgent = activeUserAgent,
                referer = activeReferer,
                extraHeaders = activeExtraHeaders,
                bufferPreset = activeBufferPreset,
                startPositionMs = activeStartPositionMs,
                externalSubtitleUri = activeExternalSubtitleUri,
                engine = ExternalPlayerOption.MEDIA3_COMPAT,
                forcedMimeType = activeMimeHint
            )
            return true
        }

        if (isLocal) return false

        val isFormatOrManifestErr = code == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
            code == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
            code == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ||
            code == PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ||
            msg.contains("UnrecognizedInputFormat", ignoreCase = true) ||
            msg.contains("EXTM3U", ignoreCase = true)

        if (isFormatOrManifestErr && !protocolFallbackAttempted) {
            protocolFallbackAttempted = true
            val altMime = StreamUrlHeaderParser.nextFallbackMimeType(activeMimeHint)
            activeMimeHint = altMime
            playMediaInternal(
                cleanUrl = activeStreamUrl,
                userAgent = activeUserAgent,
                referer = activeReferer,
                extraHeaders = activeExtraHeaders,
                bufferPreset = activeBufferPreset,
                startPositionMs = activeStartPositionMs,
                externalSubtitleUri = activeExternalSubtitleUri,
                engine = _activeEngine.value,
                forcedMimeType = altMime
            )
            return true
        }

        val isHttpOrNetworkErr = code == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
            code == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
            code == PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE ||
            code == PlaybackException.ERROR_CODE_IO_UNSPECIFIED

        if (isHttpOrNetworkErr && uaFallbackIndex < StreamUrlHeaderParser.FALLBACK_USER_AGENTS.size) {
            val nextUa = StreamUrlHeaderParser.FALLBACK_USER_AGENTS[uaFallbackIndex++]
            if (!nextUa.equals(activeUserAgent, ignoreCase = true)) {
                activeUserAgent = nextUa
                playMediaInternal(
                    cleanUrl = activeStreamUrl,
                    userAgent = nextUa,
                    referer = activeReferer,
                    extraHeaders = activeExtraHeaders,
                    bufferPreset = activeBufferPreset,
                    startPositionMs = activeStartPositionMs,
                    externalSubtitleUri = activeExternalSubtitleUri,
                    engine = _activeEngine.value,
                    forcedMimeType = activeMimeHint
                )
                return true
            }
        }

        if ((isDecoderErr || isFormatOrManifestErr) && !libVlcFallbackAttempted && _activeEngine.value != ExternalPlayerOption.LIBVLC) {
            libVlcFallbackAttempted = true
            playMediaInternal(
                cleanUrl = activeStreamUrl,
                userAgent = activeUserAgent,
                referer = activeReferer,
                extraHeaders = activeExtraHeaders,
                bufferPreset = activeBufferPreset,
                startPositionMs = activeStartPositionMs,
                externalSubtitleUri = activeExternalSubtitleUri,
                engine = ExternalPlayerOption.LIBVLC,
                forcedMimeType = activeMimeHint
            )
            return true
        }

        return false
    }

    fun playMedia(
        streamUrl: String,
        userAgent: String,
        referer: String = "",
        bufferPreset: BufferPreset = BufferPreset.BALANCED,
        startPositionMs: Long = 0L,
        externalSubtitleUri: Uri? = null,
        engine: ExternalPlayerOption = ExternalPlayerOption.INTERNAL
    ): ExoPlayer? {
        val parsed = StreamUrlHeaderParser.parse(
            rawUrl = streamUrl,
            explicitUserAgent = userAgent,
            explicitReferer = referer
        )
        if (parsed.cleanUrl != activeStreamUrl) {
            protocolFallbackAttempted = false
            uaFallbackIndex = 0
            decoderFallbackAttempted = false
            libVlcFallbackAttempted = false
        }
        activeStreamUrl = parsed.cleanUrl
        activeUserAgent = parsed.userAgent
        activeReferer = parsed.referer
        activeExtraHeaders = parsed.extraHeaders
        activeBufferPreset = bufferPreset
        activeStartPositionMs = startPositionMs
        activeExternalSubtitleUri = externalSubtitleUri
        activeMimeHint = parsed.initialMimeType

        return playMediaInternal(
            cleanUrl = parsed.cleanUrl,
            userAgent = parsed.userAgent,
            referer = parsed.referer,
            extraHeaders = parsed.extraHeaders,
            bufferPreset = bufferPreset,
            startPositionMs = startPositionMs,
            externalSubtitleUri = externalSubtitleUri,
            engine = engine,
            forcedMimeType = parsed.initialMimeType
        )
    }

    private fun playMediaInternal(
        cleanUrl: String,
        userAgent: String,
        referer: String,
        extraHeaders: Map<String, String>,
        bufferPreset: BufferPreset,
        startPositionMs: Long,
        externalSubtitleUri: Uri?,
        engine: ExternalPlayerOption,
        forcedMimeType: String?
    ): ExoPlayer? {
        val isLocalFile = cleanUrl.startsWith("file://", ignoreCase = true)
        val sessionId = playbackSessionId.incrementAndGet()
        if (engine == ExternalPlayerOption.LIBVLC) {
            playWithLibVlcEngine(
                streamUrl = cleanUrl,
                userAgent = userAgent,
                referer = referer,
                bufferPreset = bufferPreset,
                startPositionMs = startPositionMs,
                externalSubtitleUri = externalSubtitleUri,
                sessionId = sessionId
            )
            return null
        }

        // Always stop & release any libVLC instance and flush previous ExoPlayer stream/buffers first
        releaseVlcInternal()
        val player = getOrCreatePlayer(
            userAgent = userAgent,
            referer = referer,
            bufferPreset = bufferPreset,
            engine = engine,
            extraHeaders = extraHeaders
        )
        runCatching {
            player.playWhenReady = false
            player.stop()
            player.clearMediaItems()
        }
        _state.value = _state.value.copy(
            isPlaying = false,
            errorMessage = null,
            isBuffering = true,
            isEnded = false,
            currentPositionMs = startPositionMs.coerceAtLeast(0L),
            bufferedPositionMs = startPositionMs.coerceAtLeast(0L),
            durationMs = 0L,
            audioTracks = emptyList(),
            subtitleTracks = emptyList()
        )

        val builder = MediaItem.Builder()
            .setUri(cleanUrl)
            .setLiveConfiguration(
                MediaItem.LiveConfiguration.Builder()
                    .setMinPlaybackSpeed(0.98f)
                    .setMaxPlaybackSpeed(1.02f)
                    .build()
            )

        val lower = cleanUrl.substringBefore("?").lowercase()
        val effectiveMime = if (isLocalFile) {
            detectLocalMediaMimeType(cleanUrl, lower) ?: forcedMimeType
        } else {
            forcedMimeType
        }
        if (effectiveMime != null) {
            builder.setMimeType(effectiveMime)
        }

        if (externalSubtitleUri != null) {
            val subMime = if (externalSubtitleUri.toString().lowercase().endsWith(".vtt")) {
                MimeTypes.TEXT_VTT
            } else {
                MimeTypes.APPLICATION_SUBRIP
            }
            val subConfig = MediaItem.SubtitleConfiguration.Builder(externalSubtitleUri)
                .setMimeType(subMime)
                .setLanguage("it")
                .setLabel("Sottotitolo Esterno")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            builder.setSubtitleConfigurations(listOf(subConfig))
        }

        val mediaItem = builder.build()

        runCatching {
            val dsf = currentDataSourceFactory
            if (effectiveMime == MimeTypes.APPLICATION_M3U8 && externalSubtitleUri == null && dsf != null && !isLocalFile) {
                // Chunkless HLS preparation starts Live TV playback substantially faster on Fire TV
                val hlsSource = HlsMediaSource.Factory(dsf)
                    .setAllowChunklessPreparation(true)
                    .createMediaSource(mediaItem)
                player.setMediaSource(hlsSource)
            } else {
                player.setMediaItem(mediaItem)
            }
            if (startPositionMs > 0L) {
                player.seekTo(startPositionMs)
            }
            player.prepare()
            player.play()
        }.onFailure { err ->
            _state.value = _state.value.copy(
                isPlaying = false,
                isBuffering = false,
                errorMessage = err.localizedMessage ?: "Impossibile avviare la riproduzione"
            )
        }
        return player
    }

    /**
     * Plays a local MPEG-TS file directly via Media3 ExoPlayer with full seek support.
     */
    fun playLocalFile(
        filePath: String,
        startPositionMs: Long = 0L,
        userAgent: String = "",
        bufferPreset: BufferPreset = BufferPreset.BALANCED,
        engine: ExternalPlayerOption = ExternalPlayerOption.INTERNAL
    ): ExoPlayer? {
        val localUri = Uri.fromFile(File(filePath)).toString()
        return playMedia(
            streamUrl = localUri,
            userAgent = userAgent,
            referer = "",
            bufferPreset = bufferPreset,
            startPositionMs = startPositionMs,
            externalSubtitleUri = null,
            engine = engine
        )
    }

    private fun detectLocalMediaMimeType(streamUrl: String, lowerUrl: String): String? {
        val path = runCatching { Uri.parse(streamUrl).path }.getOrNull()
        val file = if (!path.isNullOrBlank()) File(path) else null
        if (file != null && file.exists() && file.length() >= 8L) {
            val header = ByteArray(12)
            val read = runCatching {
                FileInputStream(file).use { it.read(header) }
            }.getOrDefault(0)
            if (read >= 8) {
                val box = String(header, 4, 4, Charsets.US_ASCII)
                if (box == "ftyp" || box == "styp" || box == "moov" || box == "moof") {
                    return MimeTypes.VIDEO_MP4
                }
            }
            if (read >= 1 && header[0] == MpegTsPacketSynchronizer.TS_SYNC_BYTE) {
                return MimeTypes.VIDEO_MP2T
            }
        }
        return when {
            lowerUrl.endsWith(".ts") -> MimeTypes.VIDEO_MP2T
            lowerUrl.endsWith(".mp4") || lowerUrl.endsWith(".m4s") -> MimeTypes.VIDEO_MP4
            else -> null
        }
    }

    private fun playWithLibVlcEngine(
        streamUrl: String,
        userAgent: String,
        referer: String,
        bufferPreset: BufferPreset,
        startPositionMs: Long,
        externalSubtitleUri: Uri?,
        sessionId: Long = playbackSessionId.incrementAndGet()
    ) {
        // Release any ExoPlayer instance so hardware codecs are completely free
        val priorExo = exoPlayer
        exoPlayer = null
        _activePlayer.value = null
        currentHeadersKey = ""
        releaseInternal(priorExo)
        releaseVlcInternal()

        _activeEngine.value = ExternalPlayerOption.LIBVLC
        _vlcVideoSize.value = 0 to 0
        vlcPendingStartPositionMs = startPositionMs.coerceAtLeast(0L)
        vlcInitialSeekApplied = false
        _state.value = PlayerPlaybackState(
            isPlaying = false,
            isBuffering = true,
            currentPositionMs = startPositionMs.coerceAtLeast(0L),
            bufferedPositionMs = startPositionMs.coerceAtLeast(0L),
            durationMs = 0L,
            volume = _state.value.volume,
            isMuted = _state.value.isMuted,
            playbackSpeed = 1.0f,
            errorMessage = null,
            isEnded = false
        )

        val cachingMs = when (bufferPreset) {
            BufferPreset.LOW_LATENCY -> 800
            BufferPreset.BALANCED -> 1500
            BufferPreset.HIGH_STABILITY -> 3000
        }
        val effectiveUa = userAgent.ifBlank { "AetherIPTV/2.2 (Android; LibVLC)" }

        runCatching {
            val vlcOptions = arrayListOf(
                "--no-drop-late-frames",
                "--no-skip-frames",
                "--rtsp-tcp",
                "--network-caching=$cachingMs",
                "--live-caching=$cachingMs",
                "--file-caching=$cachingMs",
                "--http-reconnect"
            )
            val vlcInstance = LibVLC(context.applicationContext, vlcOptions)
            val player = VlcMediaPlayer(vlcInstance)
            libVlc = vlcInstance
            vlcPlayer = player

            vlcSurfaceHolder?.let { holder ->
                val vout = player.vlcVout
                vout.setVideoSurface(holder.surface, holder)
                if (vlcSurfaceWidth > 0 && vlcSurfaceHeight > 0) {
                    vout.setWindowSize(vlcSurfaceWidth, vlcSurfaceHeight)
                }
                vout.attachViews(vlcLayoutListener)
            }

            val media = Media(vlcInstance, Uri.parse(streamUrl)).apply {
                setHWDecoderEnabled(true, false)
                addOption(":network-caching=$cachingMs")
                addOption(":live-caching=$cachingMs")
                addOption(":http-user-agent=$effectiveUa")
                if (referer.isNotBlank()) {
                    addOption(":http-referrer=$referer")
                }
            }
            player.media = media
            media.release()

            if (externalSubtitleUri != null) {
                runCatching {
                    player.addSlave(IMedia.Slave.Type.Subtitle, externalSubtitleUri, true)
                }
            }

            val targetVolume = if (_state.value.isMuted) 0 else (_state.value.volume * 100f).toInt().coerceIn(0, 100)
            runCatching { player.volume = targetVolume }

            player.setEventListener { event ->
                if (playbackSessionId.get() != sessionId || vlcPlayer !== player) return@setEventListener
                when (event.type) {
                    VlcMediaPlayer.Event.Opening -> {
                        _state.value = _state.value.copy(isBuffering = true, errorMessage = null)
                    }
                    VlcMediaPlayer.Event.Buffering -> {
                        val buffering = event.buffering < 99.5f
                        _state.value = _state.value.copy(isBuffering = buffering)
                    }
                    VlcMediaPlayer.Event.Playing -> {
                        if (!vlcInitialSeekApplied && vlcPendingStartPositionMs > 0L && player.isSeekable) {
                            vlcInitialSeekApplied = true
                            runCatching { player.time = vlcPendingStartPositionMs }
                        }
                        val dur = runCatching { player.length.coerceAtLeast(0L) }.getOrDefault(0L)
                        extractVlcTracks(player)
                        _state.value = _state.value.copy(
                            isPlaying = true,
                            isBuffering = false,
                            isEnded = false,
                            durationMs = dur,
                            isCurrentMediaItemSeekable = runCatching { player.isSeekable }.getOrDefault(false),
                            isCurrentMediaItemLive = dur <= 0L,
                            errorMessage = null
                        )
                    }
                    VlcMediaPlayer.Event.Paused -> {
                        _state.value = _state.value.copy(isPlaying = false, isBuffering = false)
                    }
                    VlcMediaPlayer.Event.EndReached -> {
                        _state.value = _state.value.copy(
                            isPlaying = false,
                            isBuffering = false,
                            isEnded = true
                        )
                    }
                    VlcMediaPlayer.Event.EncounteredError -> {
                        _state.value = _state.value.copy(
                            isPlaying = false,
                            isBuffering = false,
                            errorMessage = "libVLC: impossibile riprodurre lo stream. Verifica la connessione o prova Aether Media3."
                        )
                    }
                    VlcMediaPlayer.Event.TimeChanged -> {
                        val pos = event.timeChanged.coerceAtLeast(0L)
                        val dur = runCatching { player.length.coerceAtLeast(0L) }.getOrDefault(_state.value.durationMs)
                        val cur = _state.value
                        if (cur.currentPositionMs != pos || cur.durationMs != dur) {
                            _state.value = cur.copy(
                                currentPositionMs = pos,
                                bufferedPositionMs = pos,
                                durationMs = dur
                            )
                        }
                    }
                    VlcMediaPlayer.Event.LengthChanged -> {
                        val dur = event.lengthChanged.coerceAtLeast(0L)
                        _state.value = _state.value.copy(
                            durationMs = dur,
                            isCurrentMediaItemLive = dur <= 0L
                        )
                    }
                    VlcMediaPlayer.Event.ESAdded,
                    VlcMediaPlayer.Event.ESSelected -> {
                        extractVlcTracks(player)
                    }
                }
            }

            player.play()
        }.onFailure { err ->
            releaseVlcInternal()
            _state.value = _state.value.copy(
                isPlaying = false,
                isBuffering = false,
                errorMessage = err.localizedMessage ?: "Impossibile avviare libVLC"
            )
        }
    }

    private fun extractVlcTracks(player: VlcMediaPlayer) {
        runCatching {
            val selectedAudio = player.audioTrack
            val selectedSpu = player.spuTrack

            val audioList = player.audioTracks
                .orEmpty()
                .filter { it.id >= 0 }
                .mapIndexed { idx, desc ->
                    val cleanName = desc.name?.trim().orEmpty().ifBlank { "Audio ${idx + 1}" }
                    MediaTrackInfo(
                        groupIndex = 0,
                        trackIndex = desc.id,
                        trackType = C.TRACK_TYPE_AUDIO,
                        label = cleanName,
                        language = cleanName.take(3).uppercase(),
                        isSelected = desc.id == selectedAudio
                    )
                }

            val subList = player.spuTracks
                .orEmpty()
                .filter { it.id >= 0 }
                .mapIndexed { idx, desc ->
                    val cleanName = desc.name?.trim().orEmpty().ifBlank { "Sottotitoli ${idx + 1}" }
                    MediaTrackInfo(
                        groupIndex = 0,
                        trackIndex = desc.id,
                        trackType = C.TRACK_TYPE_TEXT,
                        label = cleanName,
                        language = cleanName.take(3).uppercase(),
                        isSelected = desc.id == selectedSpu
                    )
                }

            _state.value = _state.value.copy(
                audioTracks = audioList,
                subtitleTracks = subList,
                subtitlesDisabled = selectedSpu < 0
            )
        }
    }

    fun attachExternalSubtitle(
        streamUrl: String,
        subtitleUri: Uri,
        userAgent: String,
        referer: String = "",
        bufferPreset: BufferPreset = BufferPreset.BALANCED,
        engine: ExternalPlayerOption = _activeEngine.value
    ) {
        if (engine == ExternalPlayerOption.LIBVLC) {
            val vp = vlcPlayer
            if (vp != null) {
                runCatching {
                    vp.addSlave(IMedia.Slave.Type.Subtitle, subtitleUri, true)
                    extractVlcTracks(vp)
                }
                return
            }
        }
        val pos = currentPositionSafe()
        playMedia(
            streamUrl = streamUrl,
            userAgent = userAgent,
            referer = referer,
            bufferPreset = bufferPreset,
            startPositionMs = pos,
            externalSubtitleUri = subtitleUri,
            engine = engine
        )
    }

    fun selectTrack(track: MediaTrackInfo) {
        if (_activeEngine.value == ExternalPlayerOption.LIBVLC) {
            val vp = vlcPlayer ?: return
            runCatching {
                when (track.trackType) {
                    C.TRACK_TYPE_AUDIO -> vp.audioTrack = track.trackIndex
                    C.TRACK_TYPE_TEXT -> vp.spuTrack = track.trackIndex
                }
                extractVlcTracks(vp)
            }
            return
        }
        val player = exoPlayer ?: return
        runCatching {
            val group = player.currentTracks.groups.getOrNull(track.groupIndex) ?: return
            val override = TrackSelectionOverride(group.mediaTrackGroup, listOf(track.trackIndex))
            val paramsBuilder = player.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(track.trackType, false)
                .clearOverridesOfType(track.trackType)
                .addOverride(override)
            player.trackSelectionParameters = paramsBuilder.build()
        }
    }

    fun disableSubtitles() {
        if (_activeEngine.value == ExternalPlayerOption.LIBVLC) {
            val vp = vlcPlayer ?: return
            runCatching {
                vp.spuTrack = -1
                _state.value = _state.value.copy(subtitlesDisabled = true)
            }
            return
        }
        val player = exoPlayer ?: return
        runCatching {
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
            _state.value = _state.value.copy(subtitlesDisabled = true)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        if (_activeEngine.value == ExternalPlayerOption.LIBVLC) {
            val vp = vlcPlayer ?: return
            runCatching {
                vp.rate = speed
                _state.value = _state.value.copy(playbackSpeed = speed)
            }
            return
        }
        runCatching {
            exoPlayer?.setPlaybackSpeed(speed)
            _state.value = _state.value.copy(playbackSpeed = speed)
        }
    }

    fun refreshProgress() {
        if (_activeEngine.value == ExternalPlayerOption.LIBVLC) {
            val vp = vlcPlayer ?: return
            runCatching {
                val pos = vp.time.coerceAtLeast(0L)
                val dur = vp.length.coerceAtLeast(0L)
                val playing = vp.isPlaying
                val seekable = vp.isSeekable
                val cur = _state.value
                if (cur.currentPositionMs != pos ||
                    cur.durationMs != dur ||
                    cur.isPlaying != playing ||
                    cur.isCurrentMediaItemSeekable != seekable
                ) {
                    _state.value = cur.copy(
                        isPlaying = playing,
                        currentPositionMs = pos,
                        bufferedPositionMs = pos,
                        durationMs = dur,
                        isCurrentMediaItemSeekable = seekable,
                        isCurrentMediaItemLive = dur <= 0L
                    )
                }
            }
            return
        }
        val player = exoPlayer ?: return
        runCatching {
            val pos = player.currentPosition.coerceAtLeast(0L)
            val buf = player.bufferedPosition.coerceAtLeast(pos)
            val rawDur = player.duration
            val dur = if (rawDur != C.TIME_UNSET && rawDur > 0L) rawDur else 0L
            val isItemLive = player.isCurrentMediaItemLive
            val isSeekable = player.isCurrentMediaItemSeekable
            val rawLiveOffset = player.currentLiveOffset
            val liveOffset = if (rawLiveOffset != C.TIME_UNSET && rawLiveOffset > 0L) {
                rawLiveOffset
            } else if (isItemLive && dur > 0L && pos < dur) {
                (dur - pos).coerceAtLeast(0L)
            } else {
                0L
            }
            val liveWindowDur = if (isItemLive && dur > 0L) dur else 0L
            val cur = _state.value
            if (cur.currentPositionMs != pos ||
                cur.bufferedPositionMs != buf ||
                cur.durationMs != dur ||
                cur.isCurrentMediaItemLive != isItemLive ||
                cur.isCurrentMediaItemSeekable != isSeekable ||
                cur.liveOffsetMs != liveOffset ||
                cur.liveWindowDurationMs != liveWindowDur
            ) {
                _state.value = cur.copy(
                    currentPositionMs = pos,
                    bufferedPositionMs = buf,
                    durationMs = dur,
                    isCurrentMediaItemLive = isItemLive,
                    isCurrentMediaItemSeekable = isSeekable,
                    liveOffsetMs = liveOffset,
                    liveWindowDurationMs = liveWindowDur
                )
            }
        }
    }

    private fun currentPositionSafe(): Long {
        if (_activeEngine.value == ExternalPlayerOption.LIBVLC) {
            return runCatching { vlcPlayer?.time?.coerceAtLeast(0L) ?: 0L }.getOrDefault(0L)
        }
        return runCatching { exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L }.getOrDefault(0L)
    }

    fun pause() {
        if (_activeEngine.value == ExternalPlayerOption.LIBVLC) {
            val vp = vlcPlayer ?: return
            runCatching {
                if (vp.isPlaying) vp.pause()
                _state.value = _state.value.copy(isPlaying = false)
            }
            return
        }
        runCatching { exoPlayer?.pause() }
    }

    fun play() {
        if (_activeEngine.value == ExternalPlayerOption.LIBVLC) {
            val vp = vlcPlayer ?: return
            runCatching {
                if (!vp.isPlaying) vp.play()
                _state.value = _state.value.copy(isPlaying = true, isEnded = false)
            }
            return
        }
        runCatching { exoPlayer?.play() }
    }

    fun togglePlayPause() {
        if (_activeEngine.value == ExternalPlayerOption.LIBVLC) {
            val vp = vlcPlayer ?: return
            runCatching {
                if (vp.isPlaying) {
                    vp.pause()
                    _state.value = _state.value.copy(isPlaying = false)
                } else {
                    vp.play()
                    _state.value = _state.value.copy(isPlaying = true, isEnded = false)
                }
            }
            return
        }
        val player = exoPlayer ?: return
        runCatching {
            if (player.isPlaying) player.pause() else player.play()
        }
    }

    fun seekBy(deltaMs: Long) {
        val target = (currentPositionSafe() + deltaMs).coerceAtLeast(0L)
        seekTo(target)
    }

    /**
     * Seeks within the active ExoPlayer or libVLC live window / back-buffer.
     * Returns `true` if the current stream has a seekable window (e.g. HLS DVR or buffered stream),
     * or `false` if it is a continuous un-seekable stream so the caller can engage disk timeshift.
     */
    fun seekWithinCurrentWindowBy(deltaMs: Long): Boolean {
        if (_activeEngine.value == ExternalPlayerOption.LIBVLC) {
            val vp = vlcPlayer ?: return false
            val dur = runCatching { vp.length.coerceAtLeast(0L) }.getOrDefault(0L)
            if (!runCatching { vp.isSeekable }.getOrDefault(false) || dur <= 4_000L) return false
            val target = (currentPositionSafe() + deltaMs).coerceIn(0L, dur)
            seekTo(target)
            return true
        }
        val player = exoPlayer ?: return false
        return runCatching {
            val rawDur = player.duration
            val dur = if (rawDur != C.TIME_UNSET && rawDur > 0L) rawDur else 0L
            val curPos = player.currentPosition.coerceAtLeast(0L)
            val canSeek = player.isCurrentMediaItemSeekable && (dur > 4_000L || curPos > 3_000L)
            if (!canSeek) return false
            val maxPos = if (dur > 0L) dur else (curPos + 10_000L)
            val target = (curPos + deltaMs).coerceIn(0L, maxPos)
            player.seekTo(target)
            _state.value = _state.value.copy(currentPositionMs = target)
            true
        }.getOrDefault(false)
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        if (_activeEngine.value == ExternalPlayerOption.LIBVLC) {
            val vp = vlcPlayer ?: return
            runCatching {
                if (vp.isSeekable) {
                    vp.time = clamped
                    _state.value = _state.value.copy(currentPositionMs = clamped)
                }
            }
            return
        }
        runCatching {
            exoPlayer?.seekTo(clamped)
            _state.value = _state.value.copy(currentPositionMs = clamped)
        }
    }

    fun toggleMute() {
        if (_activeEngine.value == ExternalPlayerOption.LIBVLC) {
            val vp = vlcPlayer ?: return
            runCatching {
                val currentlyMuted = _state.value.isMuted
                if (currentlyMuted) {
                    val restored = _state.value.volume.takeIf { it > 0.05f } ?: 1.0f
                    vp.volume = (restored * 100f).toInt().coerceIn(0, 100)
                    _state.value = _state.value.copy(isMuted = false, volume = restored)
                } else {
                    vp.volume = 0
                    _state.value = _state.value.copy(isMuted = true)
                }
            }
            return
        }
        val player = exoPlayer ?: return
        runCatching {
            val currentlyMuted = _state.value.isMuted || player.volume <= 0.001f
            if (currentlyMuted) {
                val restored = _state.value.volume.takeIf { it > 0.05f } ?: 1.0f
                player.volume = restored
                _state.value = _state.value.copy(isMuted = false, volume = restored)
            } else {
                val previous = player.volume.takeIf { it > 0.05f } ?: 1.0f
                player.volume = 0f
                _state.value = _state.value.copy(isMuted = true, volume = previous)
            }
        }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        if (_activeEngine.value == ExternalPlayerOption.LIBVLC) {
            runCatching {
                vlcPlayer?.volume = (clamped * 100f).toInt().coerceIn(0, 100)
                _state.value = _state.value.copy(
                    isMuted = clamped <= 0.001f,
                    volume = if (clamped > 0.001f) clamped else _state.value.volume
                )
            }
            return
        }
        runCatching {
            exoPlayer?.volume = clamped
            _state.value = _state.value.copy(
                isMuted = clamped <= 0.001f,
                volume = if (clamped > 0.001f) clamped else _state.value.volume
            )
        }
    }

    fun restartCurrentProgram() {
        if (_activeEngine.value == ExternalPlayerOption.LIBVLC) {
            seekTo(0L)
            play()
            return
        }
        val player = exoPlayer ?: return
        runCatching {
            player.seekTo(0L)
            if (!player.isPlaying) {
                player.play()
            }
        }
    }

    fun seekToLiveEdge() {
        if (_activeEngine.value == ExternalPlayerOption.LIBVLC) {
            play()
            return
        }
        val player = exoPlayer ?: return
        runCatching {
            player.seekToDefaultPosition()
            if (!player.isPlaying) {
                player.play()
            }
        }
    }

    /**
     * Non-blocking, instant playback teardown called immediately before popping PlayerScreen.
     * Clears media items and video surface first so paused VOD/MKV hardware codecs and HTTP
     * sockets release cleanly without deadlocking the Main Thread.
     */
    fun stopForExit() {
        releaseVlcInternal()
        val player = exoPlayer
        if (player != null) {
            runCatching {
                player.playWhenReady = false
                player.pause()
                player.stop()
                player.clearMediaItems()
                player.clearVideoSurface()
            }
        }
        _state.value = _state.value.copy(isPlaying = false, isBuffering = false)
    }

    fun release() {
        playbackSessionId.incrementAndGet()
        releaseVlcInternal()
        val player = exoPlayer
        exoPlayer = null
        _activePlayer.value = null
        currentHeadersKey = ""
        releaseInternal(player)
    }

    private fun releaseVlcInternal() {
        val vp = vlcPlayer
        vlcPlayer = null
        val vlc = libVlc
        libVlc = null
        vlcInitialSeekApplied = false
        if (vp != null) {
            runCatching { vp.setEventListener(null) }
            runCatching {
                if (vp.vlcVout.areViewsAttached()) {
                    vp.vlcVout.detachViews()
                }
            }
            runCatching { vp.stop() }
            runCatching { vp.release() }
        }
        if (vlc != null) {
            runCatching { vlc.release() }
        }
    }

    private fun releaseInternal(player: ExoPlayer?) {
        if (player == null) return
        val listener = activePlayerListener
        activePlayerListener = null
        runCatching {
            if (listener != null) {
                player.removeListener(listener)
            }
            player.playWhenReady = false
            player.stop()
            player.clearMediaItems()
            player.clearVideoSurface()
            player.release()
        }
    }

    private fun extractTracks(tracks: Tracks) {
        val audioList = mutableListOf<MediaTrackInfo>()
        val subList = mutableListOf<MediaTrackInfo>()

        tracks.groups.forEachIndexed { gIndex, group ->
            val type = group.type
            if (type == C.TRACK_TYPE_AUDIO || type == C.TRACK_TYPE_TEXT) {
                for (tIndex in 0 until group.length) {
                    val format = group.getTrackFormat(tIndex)
                    val lang = format.language?.uppercase() ?: "UND"
                    val baseLabel = format.label ?: when (type) {
                        C.TRACK_TYPE_AUDIO -> "Audio ${audioList.size + 1} ($lang)"
                        else -> "Sottotitoli ${subList.size + 1} ($lang)"
                    }
                    val info = MediaTrackInfo(
                        groupIndex = gIndex,
                        trackIndex = tIndex,
                        trackType = type,
                        label = baseLabel,
                        language = lang,
                        isSelected = group.isTrackSelected(tIndex)
                    )
                    if (type == C.TRACK_TYPE_AUDIO) audioList.add(info) else subList.add(info)
                }
            }
        }

        val disabledText = exoPlayer?.trackSelectionParameters?.disabledTrackTypes?.contains(C.TRACK_TYPE_TEXT) == true
        _state.value = _state.value.copy(
            audioTracks = audioList,
            subtitleTracks = subList,
            subtitlesDisabled = disabledText
        )
    }
}
