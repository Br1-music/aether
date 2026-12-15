package com.example.data.remote.parser

import android.util.Xml
import com.example.domain.model.EpgProgram
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedInputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.zip.GZIPInputStream

class XmltvEpgParser {

    fun parse(inputStream: InputStream, profileId: Long, maxPrograms: Int = 8_000): List<EpgProgram> {
        val programs = ArrayList<EpgProgram>(1024)
        parseStreaming(
            inputStream = inputStream,
            profileId = profileId,
            maxPrograms = maxPrograms,
            batchSize = 400
        ) { batch ->
            programs.addAll(batch)
        }
        return programs
    }

    /**
     * Low-RAM streaming XMLTV parser: filters to an active 16-hour broadcast window
     * (capped at 8,000 programs) and flushes 400-item chunks directly into Room so
     * giant 100MB XMLTV feeds never trigger OOM / Fire TV LMK crashes.
     */
    inline fun parseStreaming(
        inputStream: InputStream,
        profileId: Long,
        maxPrograms: Int = 8_000,
        batchSize: Int = 400,
        onBatch: (List<EpgProgram>) -> Unit
    ): Int {
        val buffered = BufferedInputStream(inputStream, 16 * 1024)
        buffered.mark(2)
        val b0 = buffered.read()
        val b1 = buffered.read()
        buffered.reset()

        val streamToParse: InputStream = if (b0 == 0x1f && b1 == 0x8b) {
            GZIPInputStream(buffered)
        } else {
            buffered
        }

        val batch = ArrayList<EpgProgram>(batchSize)
        var totalParsed = 0

        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(streamToParse, null)
        }

        val nowMs = System.currentTimeMillis()
        val nowMinus2h = nowMs - 2L * 3600L * 1000L
        val nowPlus14h = nowMs + 14L * 3600L * 1000L

        var currentChannelId = ""
        var currentStartMs = 0L
        var currentStopMs = 0L
        var currentTitle = ""
        var currentDesc = ""
        var currentCategory = ""
        var inProgramme = false
        var currentTag = ""

        val dateFormatWithTz = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US)
        val dateFormatUtc = SimpleDateFormat("yyyyMMddHHmmss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

        runCatching {
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT && totalParsed < maxPrograms) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val name = parser.name
                        if (name.equals("programme", ignoreCase = true)) {
                            inProgramme = true
                            currentChannelId = parser.getAttributeValue(null, "channel").orEmpty()
                            currentStartMs = parseXmltvTimeInternal(
                                parser.getAttributeValue(null, "start"),
                                dateFormatWithTz,
                                dateFormatUtc
                            )
                            currentStopMs = parseXmltvTimeInternal(
                                parser.getAttributeValue(null, "stop"),
                                dateFormatWithTz,
                                dateFormatUtc
                            )
                            currentTitle = ""
                            currentDesc = ""
                            currentCategory = ""
                        } else if (inProgramme) {
                            currentTag = name.lowercase()
                        }
                    }

                    XmlPullParser.TEXT -> {
                        if (inProgramme && currentTag.isNotEmpty()) {
                            val text = parser.text?.trim().orEmpty()
                            if (text.isNotEmpty()) {
                                when (currentTag) {
                                    "title" -> if (currentTitle.isEmpty()) currentTitle = text.take(180)
                                    "desc" -> if (currentDesc.isEmpty()) currentDesc = text.take(280)
                                    "category" -> if (currentCategory.isEmpty()) currentCategory = text.take(64)
                                }
                            }
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        if (parser.name.equals("programme", ignoreCase = true) && inProgramme) {
                            if (
                                currentChannelId.isNotBlank() &&
                                currentTitle.isNotBlank() &&
                                currentStopMs > currentStartMs &&
                                currentStopMs >= nowMinus2h &&
                                currentStartMs <= nowPlus14h
                            ) {
                                batch.add(
                                    EpgProgram(
                                        profileId = profileId,
                                        channelEpgId = currentChannelId,
                                        title = currentTitle,
                                        description = currentDesc,
                                        category = currentCategory,
                                        startTimeMs = currentStartMs,
                                        endTimeMs = currentStopMs
                                    )
                                )
                                totalParsed++
                                if (batch.size >= batchSize) {
                                    onBatch(batch)
                                    batch.clear()
                                }
                            }
                            inProgramme = false
                            currentTag = ""
                        } else {
                            currentTag = ""
                        }
                    }
                }
                eventType = parser.next()
            }
        }

        if (batch.isNotEmpty()) {
            onBatch(batch)
            batch.clear()
        }

        return totalParsed
    }

    @PublishedApi
    internal fun parseXmltvTimeInternal(
        raw: String?,
        withTz: SimpleDateFormat,
        utc: SimpleDateFormat
    ): Long {
        if (raw.isNullOrBlank()) return 0L
        val cleaned = raw.trim()
        return runCatching {
            if (cleaned.length > 14 && (cleaned.contains("+") || cleaned.contains("-"))) {
                withTz.parse(cleaned)?.time ?: 0L
            } else {
                utc.parse(cleaned.take(14))?.time ?: 0L
            }
        }.getOrDefault(0L)
    }
}
