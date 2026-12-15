package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.requestFocus
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AetherDatabase
import com.example.data.local.entity.RecordedProgramEntity
import com.example.domain.model.Channel
import com.example.domain.model.ChannelEpgNowNext
import com.example.domain.model.EpgProgram
import com.example.domain.model.MediaContentType
import com.example.domain.model.Profile
import com.example.domain.model.ProfileType
import com.example.domain.model.VideoAspectMode
import com.example.domain.model.ViewerProfile
import com.example.player.LiveTimeshiftState
import com.example.player.LiveTimeshiftUrlBuilder
import com.example.player.MpegTsPacketSynchronizer
import com.example.player.PlayerPlaybackState
import com.example.ui.home.RecentsTab
import com.example.ui.player.ActiveMediaDescriptor
import com.example.ui.player.PlayerBottomOsd
import com.example.ui.player.PrimeVideoVodOsd
import com.example.ui.player.SleepTimerPreset
import com.example.ui.theme.AetherTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LiveTimeshiftAndRecordingTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `xtream restart URL builds valid timeshift endpoint only for catchup-enabled Xtream channels`() {
        val xtreamProfile = Profile(
            id = 1L,
            name = "My Xtream",
            type = ProfileType.XTREAM,
            serverUrl = "https://tv.example.com/",
            username = "alice",
            password = "secret"
        )
        val m3uProfile = xtreamProfile.copy(type = ProfileType.M3U_URL)
        val catchupChannel = Channel(
            id = 10L,
            profileId = 1L,
            streamId = "4201",
            name = "Sky Cinema Uno",
            streamUrl = "https://tv.example.com/live/alice/secret/4201.ts",
            catchupDays = 7
        )
        val noCatchupChannel = catchupChannel.copy(catchupDays = 0)

        val now = 1_735_000_000_000L
        val start = now - 30 * 60_000L
        val end = now + 60 * 60_000L

        val url = LiveTimeshiftUrlBuilder.buildXtreamRestartUrl(
            profile = xtreamProfile,
            channel = catchupChannel,
            programStartMs = start,
            programEndMs = end,
            nowMs = now
        )
        assertNotNull(url)
        assertTrue(url!!.startsWith("https://tv.example.com/timeshift/alice/secret/90/"))
        assertTrue(url.endsWith("/4201.ts"))

        assertNull(
            LiveTimeshiftUrlBuilder.buildXtreamRestartUrl(
                profile = m3uProfile,
                channel = catchupChannel,
                programStartMs = start,
                programEndMs = end,
                nowMs = now
            )
        )
        assertNull(
            LiveTimeshiftUrlBuilder.buildXtreamRestartUrl(
                profile = xtreamProfile,
                channel = noCatchupChannel,
                programStartMs = start,
                programEndMs = end,
                nowMs = now
            )
        )
    }

    @Test
    fun `hls playlist parser resolves highest bandwidth master variant and relative media segments`() {
        val master = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=1500000,RESOLUTION=1280x720
            720p/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=4500000,RESOLUTION=1920x1080
            1080p/index.m3u8
        """.trimIndent()
        val masterParsed = LiveTimeshiftUrlBuilder.parseHlsPlaylist(
            "https://cdn.example.com/live/channel1/master.m3u8",
            master
        )
        assertEquals("https://cdn.example.com/live/channel1/1080p/index.m3u8", masterParsed.variantUrl)
        assertTrue(masterParsed.segments.isEmpty())
        assertFalse(masterParsed.isEncrypted)

        val media = """
            #EXTM3U
            #EXT-X-VERSION:3
            #EXT-X-TARGETDURATION:6
            #EXTINF:6.0,
            seg_101.ts
            #EXTINF:6.0,
            seg_102.ts
            #EXTINF:6.0,
            https://edge.example.com/seg_103.ts
        """.trimIndent()
        val mediaParsed = LiveTimeshiftUrlBuilder.parseHlsPlaylist(
            "https://cdn.example.com/live/channel1/1080p/index.m3u8",
            media
        )
        assertNull(mediaParsed.variantUrl)
        assertEquals(6, mediaParsed.targetDurationSec)
        assertEquals(3, mediaParsed.segments.size)
        assertEquals("https://cdn.example.com/live/channel1/1080p/seg_101.ts", mediaParsed.segments[0])
        assertEquals("https://edge.example.com/seg_103.ts", mediaParsed.segments[2])
    }

    @Test
    fun `offset badge formatting works accurately`() {
        assertEquals("-00:45", LiveTimeshiftUrlBuilder.formatOffsetBadge(45_000L))
        assertEquals("-1:05:12", LiveTimeshiftUrlBuilder.formatOffsetBadge(3_912_000L))
    }

    @Test
    fun `room schema keeps recordingDao table intact for safe upgrade continuity`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AetherDatabase::class.java
        ).allowMainThreadQueries().build()

        try {
            val dao = db.recordingDao()
            val id = dao.insert(
                RecordedProgramEntity(
                    profileId = 1L,
                    viewerProfileId = ViewerProfile.DEFAULT_PROFILE_ID,
                    channelStreamId = "ch_501",
                    channelName = "Sky Sport Uno",
                    programTitle = "Champions League Live",
                    filePath = "/tmp/test_rec.ts",
                    startedAtMs = 1_735_000_000_000L,
                    durationMs = 120_000L,
                    fileSizeBytes = 24_000_000L
                )
            )
            assertTrue(id > 0L)

            val list = dao.observeRecordingsForViewer(ViewerProfile.DEFAULT_PROFILE_ID).first()
            assertEquals(1, list.size)

            dao.deleteById(id)
            assertTrue(dao.observeRecordingsForViewer(ViewerProfile.DEFAULT_PROFILE_ID).first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun `live TV PlayerBottomOsd exposes timeshift actions and omits removed recording button`() {
        var playPauseClicks = 0
        var restartClicks = 0
        var jumpLiveClicks = 0
        val seekDeltas = mutableListOf<Long>()

        val now = System.currentTimeMillis()
        val epg = ChannelEpgNowNext(
            now = EpgProgram(
                id = 1L,
                profileId = 1L,
                channelEpgId = "sky1",
                title = "Gran Premio Live",
                description = "Gara in diretta",
                startTimeMs = now - 20 * 60_000L,
                endTimeMs = now + 70 * 60_000L
            ),
            next = null
        )

        composeRule.setContent {
            AetherTheme {
                PlayerBottomOsd(
                    media = ActiveMediaDescriptor(
                        profileId = 1L,
                        contentType = MediaContentType.LIVE,
                        contentId = "sky1",
                        title = "Sky Sport F1",
                        streamUrl = "https://example.com/live/sky1.ts",
                        categoryName = "Sport"
                    ),
                    playbackState = PlayerPlaybackState(isPlaying = false, isBuffering = false),
                    currentEpg = epg,
                    isLive = true,
                    aspectMode = VideoAspectMode.FIT,
                    isEpgOverlayOpen = false,
                    sleepTimerPreset = SleepTimerPreset.OFF,
                    sleepTimerRemainingMs = null,
                    showSleepTimerPopover = false,
                    showMoreMenu = false,
                    playPauseFocusRequester = FocusRequester(),
                    onToggleMoreMenu = {},
                    onToggleSleepTimerPopover = {},
                    onSelectSleepTimer = {},
                    onTogglePlayPause = { playPauseClicks++ },
                    onToggleMute = {},
                    onRestartProgram = { restartClicks++ },
                    onJumpToLive = { jumpLiveClicks++ },
                    onSeekBy = { seekDeltas.add(it) },
                    onSeekTo = {},
                    onOpenTracks = {},
                    onOpenSpeed = {},
                    onToggleEpgOverlay = {},
                    onToggleFullscreen = {},
                    onOpenExternal = {},
                    onUserInteraction = {},
                    liveTimeshiftState = LiveTimeshiftState(
                        isLiveChannel = true,
                        isPaused = true,
                        isTimeshifted = true,
                        liveOffsetMs = 65_000L,
                        bufferedWindowMs = 120_000L,
                        windowPositionMs = 55_000L
                    )
                )
            }
        }

        composeRule.onNodeWithTag("player_live_badge").assertIsDisplayed()
        composeRule.onNodeWithText("IN PAUSA · -01:05").assertIsDisplayed()
        composeRule.onNodeWithTag("player_live_restart_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("player_live_rewind_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("player_live_play_pause_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("player_live_forward_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("player_live_jump_live_button").performScrollTo().performClick()
        // Live recording feature has been removed
        composeRule.onNodeWithTag("player_live_record_button").assertDoesNotExist()

        assertEquals(1, restartClicks)
        assertEquals(1, playPauseClicks)
        assertEquals(1, jumpLiveClicks)
        assertEquals(listOf(-10_000L, 10_000L), seekDeltas)
    }

    @Test
    fun `recents tab no longer exposes removed Registrazioni filter`() {
        composeRule.setContent {
            AetherTheme {
                RecentsTab(
                    watchHistory = emptyList(),
                    onResumeHistory = {}
                )
            }
        }

        composeRule.onNodeWithTag("recents_filter_ALL").assertIsDisplayed()
        composeRule.onNodeWithTag("recents_filter_RECORDINGS").assertDoesNotExist()
    }

    @Test
    fun `mpegTs synchronizer strips misaligned leading bytes and starts cleanly on PAT 188-byte packets`() {
        fun makeTsPacket(pid: Int, fillByte: Byte): ByteArray {
            val pkt = ByteArray(188) { fillByte }
            pkt[0] = 0x47
            pkt[1] = ((pid shr 8) and 0x1F).toByte()
            pkt[2] = (pid and 0xFF).toByte()
            return pkt
        }

        val stream = ByteArrayOutputStream().apply {
            write(ByteArray(73) { 0x11 })
            repeat(3) { write(makeTsPacket(0x0100, 0x22)) }
            write(makeTsPacket(0x0000, 0x33)) // PAT -> output must start HERE
            write(makeTsPacket(0x1000, 0x44)) // PMT
            repeat(3) { write(makeTsPacket(0x0101, 0x55)) } // Video PES
            write(ByteArray(41) { 0x66 }) // Trailing partial packet held in carry
        }.toByteArray()

        val sync = MpegTsPacketSynchronizer()
        val output = ByteArrayOutputStream()
        var pos = 0
        while (pos < stream.size) {
            val chunkLen = minOf(137, stream.size - pos)
            val chunk = stream.copyOfRange(pos, pos + chunkLen)
            sync.processChunk(chunk, chunk.size, output)
            pos += chunkLen
        }

        val result = output.toByteArray()
        assertEquals(5 * 188, result.size)
        assertEquals(0x47.toByte(), result[0])
        val firstPid = ((result[1].toInt() and 0x1F) shl 8) or (result[2].toInt() and 0xFF)
        assertEquals(0x0000, firstPid)
        for (i in 0 until 5) {
            assertEquals(0x47.toByte(), result[i * 188])
        }
    }

    @Test
    fun `mpegTs synchronizer passes fMP4 ftyp data through untouched`() {
        val fmp4 = byteArrayOf(
            0x00, 0x00, 0x00, 0x18,
            'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(),
            'i'.code.toByte(), 's'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte(),
            0x00, 0x00, 0x02, 0x00
        )
        val sync = MpegTsPacketSynchronizer()
        val out = ByteArrayOutputStream()
        val written = sync.processChunk(fmp4, fmp4.size, out)
        assertEquals(fmp4.size.toLong(), written)
        assertArrayEquals(fmp4, out.toByteArray())
    }

    @Test
    fun `hls parser prefers video variant over audio-only variant and resolves EXT-X-MAP init segment`() {
        val master = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=6000000,CODECS="mp4a.40.2"
            audio_only/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=3200000,RESOLUTION=1920x1080,CODECS="avc1.640028,mp4a.40.2"
            video_1080p/index.m3u8
        """.trimIndent()
        val parsedMaster = LiveTimeshiftUrlBuilder.parseHlsPlaylist(
            "https://cdn.example.com/live/master.m3u8",
            master
        )
        assertEquals("https://cdn.example.com/live/video_1080p/index.m3u8", parsedMaster.variantUrl)

        val fmp4Media = """
            #EXTM3U
            #EXT-X-VERSION:7
            #EXT-X-TARGETDURATION:4
            #EXT-X-MAP:URI="init.mp4"
            #EXTINF:4.0,
            chunk_001.m4s
        """.trimIndent()
        val parsedMedia = LiveTimeshiftUrlBuilder.parseHlsPlaylist(
            "https://cdn.example.com/live/video_1080p/index.m3u8",
            fmp4Media
        )
        assertEquals("https://cdn.example.com/live/video_1080p/init.mp4", parsedMedia.initMapUrl)
        assertEquals(listOf("https://cdn.example.com/live/video_1080p/chunk_001.m4s"), parsedMedia.segments)
    }

    @Test
    fun `live TV PlayerBottomOsd shows IN ONDA and hides Diretta during normal live playback even with stream latency`() {
        composeRule.setContent {
            AetherTheme {
                PlayerBottomOsd(
                    media = ActiveMediaDescriptor(
                        profileId = 1L,
                        contentType = MediaContentType.LIVE,
                        contentId = "rai1",
                        title = "Rai 1 HD",
                        streamUrl = "https://example.com/live/rai1.m3u8",
                        categoryName = "Nazionali"
                    ),
                    playbackState = PlayerPlaybackState(
                        isPlaying = true,
                        isBuffering = false,
                        isCurrentMediaItemLive = true,
                        liveOffsetMs = 22_000L
                    ),
                    currentEpg = null,
                    isLive = true,
                    aspectMode = VideoAspectMode.FIT,
                    isEpgOverlayOpen = false,
                    sleepTimerPreset = SleepTimerPreset.OFF,
                    sleepTimerRemainingMs = null,
                    showSleepTimerPopover = false,
                    showMoreMenu = false,
                    playPauseFocusRequester = FocusRequester(),
                    onToggleMoreMenu = {},
                    onToggleSleepTimerPopover = {},
                    onSelectSleepTimer = {},
                    onTogglePlayPause = {},
                    onToggleMute = {},
                    onRestartProgram = {},
                    onJumpToLive = {},
                    onSeekBy = {},
                    onSeekTo = {},
                    onOpenTracks = {},
                    onOpenSpeed = {},
                    onToggleEpgOverlay = {},
                    onToggleFullscreen = {},
                    onOpenExternal = {},
                    onUserInteraction = {},
                    liveTimeshiftState = LiveTimeshiftState(
                        isLiveChannel = true,
                        isPaused = false,
                        isTimeshifted = false,
                        liveOffsetMs = 0L
                    )
                )
            }
        }

        composeRule.onNodeWithTag("player_live_badge").assertIsDisplayed()
        composeRule.onNodeWithText("IN ONDA").assertIsDisplayed()
        composeRule.onNodeWithTag("player_live_jump_live_button").assertDoesNotExist()
        composeRule.onNodeWithTag("player_live_record_button").assertDoesNotExist()
        // All player action buttons must be compact icon-only (no word labels)
        composeRule.onNodeWithText("Canali").assertDoesNotExist()
        composeRule.onNodeWithText("Qualità").assertDoesNotExist()
        composeRule.onNodeWithText("Altro").assertDoesNotExist()
        composeRule.onNodeWithText("Ricomincia").assertDoesNotExist()
        composeRule.onNodeWithText("REC").assertDoesNotExist()
    }

    @Test
    fun `vod PrimeVideoVodOsd renders compact icon-only action buttons without text labels`() {
        var backClicks = 0
        var trackClicks = 0
        var nextClicks = 0
        composeRule.setContent {
            AetherTheme {
                PrimeVideoVodOsd(
                    media = ActiveMediaDescriptor(
                        profileId = 1L,
                        contentType = MediaContentType.EPISODE,
                        contentId = "ep_1",
                        parentSeriesId = "s_1",
                        seriesTitle = "Dark",
                        episodeBadge = "S1E1",
                        title = "Segreti",
                        streamUrl = "https://example.com/ep1.mp4"
                    ),
                    playbackState = PlayerPlaybackState(
                        isPlaying = true,
                        currentPositionMs = 30_000L,
                        durationMs = 3_000_000L
                    ),
                    aspectMode = VideoAspectMode.FIT,
                    showPipButton = false,
                    sleepTimerPreset = SleepTimerPreset.OFF,
                    sleepTimerRemainingMs = null,
                    showSleepTimerPopover = false,
                    isSeriesEpisode = true,
                    hasNextEpisode = true,
                    nextEpisodeTitle = "Bugie",
                    playPauseFocusRequester = FocusRequester(),
                    onBack = { backClicks++ },
                    onEnterPip = {},
                    onTogglePlayPause = {},
                    onSeekBy = {},
                    onSeekTo = {},
                    onRestartProgram = {},
                    onPlayNextEpisode = { nextClicks++ },
                    onOpenTracks = { trackClicks++ },
                    onOpenSpeed = {},
                    onToggleMute = {},
                    onToggleSleepTimerPopover = {},
                    onSelectSleepTimer = {},
                    onToggleFullscreen = {},
                    onOpenExternal = {},
                    onUserInteraction = {},
                    isTv = true
                )
            }
        }

        composeRule.onNodeWithText("Torna al titolo").assertDoesNotExist()
        composeRule.onNodeWithText("Qualità").assertDoesNotExist()
        composeRule.onNodeWithText("Info").assertDoesNotExist()
        composeRule.onNodeWithText("Prossimo").assertDoesNotExist()

        composeRule.onNodeWithTag("player_back_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("player_tracks_button").performClick()
        composeRule.onNodeWithTag("player_osd_next_episode_button").performScrollTo().performClick()
        assertEquals(1, backClicks)
        assertEquals(1, trackClicks)
        assertEquals(1, nextClicks)
    }

    @Test
    fun `clicking Torna in diretta on TV keeps D-Pad focus on Play-Pause instead of losing cursor`() {
        var timeshiftState by androidx.compose.runtime.mutableStateOf(
            LiveTimeshiftState(
                isLiveChannel = true,
                isPaused = false,
                isTimeshifted = true,
                liveOffsetMs = 45_000L,
                bufferedWindowMs = 120_000L,
                windowPositionMs = 75_000L
            )
        )

        composeRule.setContent {
            AetherTheme {
                PlayerBottomOsd(
                    media = ActiveMediaDescriptor(
                        profileId = 1L,
                        contentType = MediaContentType.LIVE,
                        contentId = "sky1",
                        title = "Sky Sport F1",
                        streamUrl = "https://example.com/live/sky1.ts",
                        categoryName = "Sport"
                    ),
                    playbackState = PlayerPlaybackState(isPlaying = true),
                    currentEpg = null,
                    isLive = true,
                    aspectMode = VideoAspectMode.FIT,
                    isEpgOverlayOpen = false,
                    sleepTimerPreset = SleepTimerPreset.OFF,
                    sleepTimerRemainingMs = null,
                    showSleepTimerPopover = false,
                    showMoreMenu = false,
                    playPauseFocusRequester = FocusRequester(),
                    onToggleMoreMenu = {},
                    onToggleSleepTimerPopover = {},
                    onSelectSleepTimer = {},
                    onTogglePlayPause = {},
                    onToggleMute = {},
                    onRestartProgram = {},
                    onJumpToLive = {
                        timeshiftState = timeshiftState.copy(
                            isPaused = false,
                            isTimeshifted = false,
                            liveOffsetMs = 0L
                        )
                    },
                    onSeekBy = {},
                    onSeekTo = {},
                    onOpenTracks = {},
                    onOpenSpeed = {},
                    onToggleEpgOverlay = {},
                    onToggleFullscreen = {},
                    onOpenExternal = {},
                    onUserInteraction = {},
                    liveTimeshiftState = timeshiftState
                )
            }
        }

        // Move TV cursor to "Torna in diretta" and activate it
        composeRule.onNodeWithTag("player_live_jump_live_button")
            .performScrollTo()
            .requestFocus()
            .assertIsFocused()
            .performClick()

        composeRule.waitForIdle()

        // Button disappears upon returning to live edge, and TV cursor MUST remain active on Play/Pause
        composeRule.onNodeWithTag("player_live_jump_live_button").assertDoesNotExist()
        composeRule.onNodeWithTag("player_live_play_pause_button").assertIsFocused()
    }
}

