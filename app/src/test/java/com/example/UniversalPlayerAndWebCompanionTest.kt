package com.example

import androidx.media3.common.MimeTypes
import com.example.data.remote.parser.M3uParser
import com.example.domain.model.Profile
import com.example.domain.model.ProfileType
import com.example.player.StreamUrlHeaderParser
import com.example.web.AetherWebSyncCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UniversalPlayerAndWebCompanionTest {

    @Test
    fun `stream url header parser extracts pipe headers and detects universal mime types`() {
        val raw = "https://cdn.example.tv/live/stream?output=m3u8|User-Agent=VLC%2F3.0.20&Referer=https%3A%2F%2Fportal.example.tv%2F&Origin=https://portal.example.tv&Cookie=sid=abc123"
        val parsed = StreamUrlHeaderParser.parse(raw)

        assertEquals("https://cdn.example.tv/live/stream?output=m3u8", parsed.cleanUrl)
        assertEquals("VLC/3.0.20", parsed.userAgent)
        assertEquals("https://portal.example.tv/", parsed.referer)
        assertEquals("https://portal.example.tv", parsed.extraHeaders["Origin"])
        assertEquals("sid=abc123", parsed.extraHeaders["Cookie"])
        assertEquals(MimeTypes.APPLICATION_M3U8, parsed.initialMimeType)

        assertEquals(
            MimeTypes.APPLICATION_M3U8,
            StreamUrlHeaderParser.detectInitialMimeType("https://iptv.example.com/get.php?type=m3u8&id=42")
        )
        assertEquals(
            MimeTypes.VIDEO_MP2T,
            StreamUrlHeaderParser.detectInitialMimeType("https://iptv.example.com/live/user/pass/101?output=mpegts")
        )
        assertEquals(
            MimeTypes.APPLICATION_MPD,
            StreamUrlHeaderParser.detectInitialMimeType("https://cdn.example.com/channel/manifest.mpd")
        )
        assertNull(
            StreamUrlHeaderParser.detectInitialMimeType("https://cdn.example.com/live/101")
        )

        assertEquals(MimeTypes.VIDEO_MP2T, StreamUrlHeaderParser.nextFallbackMimeType(MimeTypes.APPLICATION_M3U8))
        assertEquals(MimeTypes.APPLICATION_M3U8, StreamUrlHeaderParser.nextFallbackMimeType(MimeTypes.VIDEO_MP2T))
        assertEquals(MimeTypes.APPLICATION_M3U8, StreamUrlHeaderParser.nextFallbackMimeType(null))
    }

    @Test
    fun `m3u parser supports utf8 bom, pipe headers, kodiprop, extvlcopt, and query-param live streams`() {
        val m3u = "\uFEFF#EXTM3U x-tvg-url=\"https://epg.example.tv/guide.xml\"\r\n" +
            "#EXTINF:-1 tvg-id=\"rai1.it\" group-title=\"Intrattenimento\",Rai 1 HD\r\n" +
            "#EXTVLCOPT:http-user-agent=CustomTV/1.0\r\n" +
            "#EXTVLCOPT:http-referrer=https://rai.example.tv/\r\n" +
            "#EXTVLCOPT:http-origin=https://rai.example.tv\r\n" +
            "https://stream.example.tv/live/rai1?output=m3u8\r\n" +
            "#EXTINF:-1 tvg-id=\"sport1\" group-title=\"Sport\",Sport 1\r\n" +
            "#KODIPROP:inputstream.adaptive.stream_headers=User-Agent=KodiUA&Referer=https://sport.example.tv\r\n" +
            "https://stream.example.tv/live/sport1?output=mpegts\r\n" +
            "#EXTINF:-1 group-title=\"News\",News 24\r\n" +
            "https://stream.example.tv/news24.m3u8|User-Agent=PipeUA&Cookie=token=xyz\r\n"

        val result = M3uParser().parse(
            inputStream = ByteArrayInputStream(m3u.toByteArray(Charsets.UTF_8)),
            profileId = 7L,
            defaultUserAgent = "DefaultUA"
        )

        assertEquals("https://epg.example.tv/guide.xml", result.detectedEpgUrl)
        assertEquals(3, result.channels.size)
        assertTrue("Live query-param streams must not be misclassified as VOD", result.vodMovies.isEmpty())

        val rai1 = result.channels[0]
        assertEquals("Rai 1 HD", rai1.name)
        assertEquals("CustomTV/1.0", rai1.customUserAgent)
        assertEquals("https://rai.example.tv/", rai1.customReferer)
        assertTrue(rai1.streamUrl.contains("Origin="))

        val sport1 = result.channels[1]
        assertEquals("Sport 1", sport1.name)
        assertEquals("KodiUA", sport1.customUserAgent)
        assertEquals("https://sport.example.tv", sport1.customReferer)

        val news24 = result.channels[2]
        assertEquals("News 24", news24.name)
        assertEquals("PipeUA", news24.customUserAgent)
        assertTrue(news24.streamUrl.contains("Cookie=token=xyz"))
    }

    @Test
    fun `m3u parser supports direct hls master m3u8 playlists with ext-x-stream-inf`() {
        val hlsMaster = """
            #EXTM3U
            #EXT-X-VERSION:3
            #EXT-X-STREAM-INF:BANDWIDTH=4500000,RESOLUTION=1920x1080,NAME="Full HD Feed"
            https://cdn.example.tv/hls/1080p/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=1800000,RESOLUTION=1280x720
            https://cdn.example.tv/hls/720p/index.m3u8
        """.trimIndent()

        val result = M3uParser().parse(
            inputStream = ByteArrayInputStream(hlsMaster.toByteArray(Charsets.UTF_8)),
            profileId = 9L
        )

        assertEquals(2, result.channels.size)
        assertTrue(result.channels[0].name.contains("Full HD Feed"))
        assertEquals("https://cdn.example.tv/hls/1080p/index.m3u8", result.channels[0].streamUrl)
        assertTrue(result.channels[1].name.contains("1280x720"))
        assertEquals("https://cdn.example.tv/hls/720p/index.m3u8", result.channels[1].streamUrl)
    }

    @Test
    fun `aether web sync codec round-trips xtream and m3u profiles cleanly`() {
        val xtream = Profile(
            id = 1L,
            name = "TV Casa",
            type = ProfileType.XTREAM,
            serverUrl = "http://iptv.example.tv:8080",
            username = "mario",
            password = "secret-password",
            epgUrl = "https://epg.example.tv/guide.xml"
        )
        assertTrue(AetherWebSyncCodec.canSyncToWeb(xtream))
        val xtCode = AetherWebSyncCodec.encode(xtream)
        assertNotNull(xtCode)
        assertTrue(xtCode!!.startsWith("AETHER1-"))

        val xtUrl = AetherWebSyncCodec.buildDirectSyncUrl(xtream)
        assertTrue(xtUrl.startsWith("${AetherWebSyncCodec.AETHER_WEB_URL}#sync=AETHER1-"))

        val decodedXt = AetherWebSyncCodec.decode(xtUrl)
        assertNotNull(decodedXt)
        assertEquals("TV Casa", decodedXt!!.name)
        assertEquals("XTREAM", decodedXt.type)
        assertEquals("http://iptv.example.tv:8080", decodedXt.serverUrl)
        assertEquals("mario", decodedXt.username)
        assertEquals("secret-password", decodedXt.password)
        assertEquals("https://epg.example.tv/guide.xml", decodedXt.epgUrl)

        val m3u = Profile(
            id = 2L,
            name = "Lista M3U",
            type = ProfileType.M3U_URL,
            m3uSource = "https://cdn.example.tv/list.m3u8",
            customUserAgent = "VLC/3.0.20"
        )
        val m3uCode = AetherWebSyncCodec.encode(m3u)
        assertNotNull(m3uCode)
        val decodedM3u = AetherWebSyncCodec.decode(m3uCode!!)
        assertNotNull(decodedM3u)
        assertEquals("M3U_URL", decodedM3u!!.type)
        assertEquals("https://cdn.example.tv/list.m3u8", decodedM3u.m3uUrl)
        assertEquals("VLC/3.0.20", decodedM3u.userAgent)

        val localFile = Profile(
            id = 3L,
            name = "Locale",
            type = ProfileType.M3U_FILE,
            m3uSource = "content://downloads/list.m3u"
        )
        assertFalse(AetherWebSyncCodec.canSyncToWeb(localFile))
        assertNull(AetherWebSyncCodec.encode(localFile))
        assertEquals(AetherWebSyncCodec.AETHER_WEB_URL, AetherWebSyncCodec.buildDirectSyncUrl(localFile))
        assertNull(AetherWebSyncCodec.decode("INVALID_CODE"))
    }
}
