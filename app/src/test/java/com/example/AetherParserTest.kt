package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.remote.parser.M3uParser
import com.example.data.remote.parser.XmltvEpgParser
import com.example.data.remote.xtream.XtreamClient
import com.example.ui.components.TvDeviceUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBuild

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AetherParserTest {

    @Test
    fun `m3u parser extracts epg url, user-agent, live channels and vod movies`() {
        val sampleM3u = """
            #EXTM3U x-tvg-url="https://epg.example.com/guide.xml"
            #EXTINF:-1 tvg-id="rai1.it" tvg-logo="https://img.example.com/rai1.png" group-title="Italia",Rai 1 HD
            #EXTVLCOPT:http-user-agent=CustomAgent/2.0
            http://stream.example.com/live/rai1.m3u8
            #EXTINF:-1 tvg-logo="https://img.example.com/movie.jpg" group-title="Film VOD",Matrix
            http://stream.example.com/movies/matrix.mp4
        """.trimIndent()

        val parser = M3uParser()
        val result = parser.parse(sampleM3u.byteInputStream(), profileId = 1L)

        assertEquals("https://epg.example.com/guide.xml", result.detectedEpgUrl)
        assertEquals(1, result.channels.size)
        assertEquals(1, result.vodMovies.size)

        val ch = result.channels.first()
        assertEquals("Rai 1 HD", ch.name)
        assertEquals("rai1.it", ch.epgChannelId)
        assertEquals("Italia", ch.categoryName)
        assertEquals("CustomAgent/2.0", ch.customUserAgent)

        val movie = result.vodMovies.first()
        assertEquals("Matrix", movie.title)
        assertEquals("mp4", movie.containerExtension)
    }

    @Test
    fun `xmltv parser parses programme tags accurately`() {
        val nowSec = System.currentTimeMillis() / 1000L
        val fmt = java.text.SimpleDateFormat("yyyyMMddHHmmss", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        val startStr = fmt.format(java.util.Date((nowSec - 600) * 1000L)) + " +0000"
        val stopStr = fmt.format(java.util.Date((nowSec + 1800) * 1000L)) + " +0000"

        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <tv>
              <programme start="$startStr" stop="$stopStr" channel="rai1.it">
                <title>Telegiornale</title>
                <desc>Edizione serale</desc>
                <category>News</category>
              </programme>
            </tv>
        """.trimIndent()

        val parser = XmltvEpgParser()
        val programs = parser.parse(xml.byteInputStream(), profileId = 1L)

        assertEquals(1, programs.size)
        assertEquals("Telegiornale", programs.first().title)
        assertEquals("rai1.it", programs.first().channelEpgId)
        assertTrue(programs.first().isLiveAt())
    }

    @Test
    fun `xtream client builds normalized live, vod and episode urls`() {
        val client = XtreamClient()
        assertEquals("http://iptv.host:8080", client.normalizeServerUrl("iptv.host:8080/"))
        assertEquals(
            "http://iptv.host:8080/live/user/pass/42.m3u8",
            client.buildLiveStreamUrl("iptv.host:8080", "user", "pass", "42", "m3u8")
        )
        assertEquals(
            "https://iptv.host/movie/user/pass/101.mkv",
            client.buildVodStreamUrl("https://iptv.host/", "user", "pass", "101", "mkv")
        )
        assertEquals(
            "http://iptv.host/series/user/pass/999.mp4",
            client.buildEpisodeStreamUrl("http://iptv.host", "user", "pass", "999", "mp4")
        )
    }

    @Test
    fun `tv device utils detects amazon fire tv stick models`() {
        ShadowBuild.setManufacturer("Amazon")
        ShadowBuild.setModel("AFTMM")
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        assertTrue(TvDeviceUtils.isTvDevice(context))
    }
}
