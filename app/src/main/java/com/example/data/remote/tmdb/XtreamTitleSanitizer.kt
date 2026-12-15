package com.example.data.remote.tmdb

/**
 * Cleans messy Xtream Codes / IPTV stream names before searching TMDB.
 *
 * Examples:
 * - "IT | Dune: Part Two (2024) 4K HEVC" -> SanitizedTitle("Dune: Part Two", 2024, ["4K", "HEVC"])
 * - "[MULTI] EN - Oppenheimer [2023] FHD 1080p H265" -> SanitizedTitle("Oppenheimer", 2023, ["MULTI", "FHD", "1080P", "H265"])
 * - "SKY CINEMA | 1917 (2019) [SUB ITA]" -> SanitizedTitle("1917", 2019, ["SUB ITA"])
 */
object XtreamTitleSanitizer {

    data class SanitizedTitle(
        val cleanTitle: String,
        val year: Int?,
        val detectedTags: List<String> = emptyList()
    )

    // Match uppercase 2-3 letter country/region codes (e.g., "IT |", "EN -", "US:", "IT-TOP |")
    // Intentionally case-sensitive so normal title words like "Dune:" are never stripped.
    private val leadingCountryPrefixRegex = Regex(
        pattern = """^\s*(?:[\[(]?[A-Z]{2,3}(?:[-_][A-Z0-9]{2,6})?[\])]?\s*[|:\-–—/]\s*)+"""
    )

    // Match common IPTV provider/bouquet prefixes before a separator (e.g., "SKY CINEMA |", "PRIMAFILA -")
    private val leadingProviderPrefixRegex = Regex(
        pattern = """^\s*(?:(?:SKY|PRIMAFILA|TOP|VIP|NEW|NOW|CINEMA|VOD|SERIE|SERIES|MOVIES|FILM)(?:\s+[A-Z0-9]{1,12}){0,2}\s*[|\-–—]\s*)+""",
        option = RegexOption.IGNORE_CASE
    )

    private val bracketedTagRegex = Regex(
        pattern = """[\[\(]\s*(?:MULTI|SUB[\s\-_]*[A-Z]{2,4}|ITA|ENG|EN|IT|FR|DE|ES|DUAL|AUDIO|4K|UHD|FHD|HD|SD|HEVC|H\.?265|H\.?264|X265|X264|HDR10\+?|HDR|DV|DOLBY\s*VISION|1080P|720P|2160P|480P|BLURAY|BLU-RAY|WEB-?DL|WEBRIP|REMUX|CAM|TS|BDRIP|DVDRIP|3D|EXTENDED|DIRECTORS?\s*CUT|UNRATED|COMPLETE|S\d{1,2})\s*[\]\)]""",
        option = RegexOption.IGNORE_CASE
    )

    private val parenthesizedYearRegex = Regex("""[\(\[]\s*((?:19|20)\d{2})\s*[\)\]]""")
    private val trailingYearRegex = Regex(
        """(?:^|\s|[-–—|])((?:19|20)\d{2})(?:\s*$|\s+(?:4K|UHD|FHD|HD|SD|1080p|720p|2160p|HEVC|H\.?265|H\.?264|x265|x264|HDR|BluRay|WEB-?DL|MULTI|ITA|ENG|SUB).*)""",
        RegexOption.IGNORE_CASE
    )

    private val standaloneQualityRegex = Regex(
        pattern = """(?i)(?:^|\s)(?:4K|UHD|FHD|FULL[\s\-]?HD|HD|SD|2160P|1080P|720P|480P|HEVC|H\.?265|H\.?264|X265|X264|HDR10\+?|HDR|DOLBY[\s\-]?VISION|DV|ATMOS|DTS|AAC|AC3|5\.1|7\.1|BLURAY|BLU[\s\-]?RAY|BDRIP|BRRIP|WEB[\s\-]?DL|WEBRIP|REMUX|DVDRIP|HDTV|MULTI[\s\-]?AUDIO|MULTI|DUAL[\s\-]?AUDIO|SUB[\s\-]?ITA|SUB[\s\-]?ENG|ITA[\s\-]?ENG|VOSTFR|VF|VO)(?=$|\s|[|/\-.,])"""
    )

    private val badgeDetectionRegex = Regex(
        pattern = """(?i)\b(4K|UHD|FHD|1080p|2160p|HEVC|H\.?265|HDR10\+?|HDR|Dolby\s*Vision|DV|Atmos|MULTI|DUAL|SUB\s*ITA|ITA|ENG)\b"""
    )

    private val fileExtensionRegex = Regex("""\.(mkv|mp4|avi|mov|m4v|ts|m3u8)$""", RegexOption.IGNORE_CASE)
    private val multiSpacesRegex = Regex("""\s{2,}""")
    private val trailingSeparatorsRegex = Regex("""[\s|\-–—:/•_]+$""")
    private val leadingSeparatorsRegex = Regex("""^[\s|\-–—:/•_]+""")

    fun sanitize(rawTitle: String, fallbackYear: String = ""): SanitizedTitle {
        if (rawTitle.isBlank()) {
            return SanitizedTitle(cleanTitle = "", year = parseValidYear(fallbackYear))
        }

        val detectedBadges = badgeDetectionRegex.findAll(rawTitle)
            .map { it.groupValues[1].uppercase().replace(Regex("\\s+"), " ") }
            .distinct()
            .take(5)
            .toList()

        var working = rawTitle
            .replace(fileExtensionRegex, "")
            .replace('_', ' ')
            .trim()

        // 1. Remove bracketed metadata tags first (e.g. [MULTI], (SUB ITA), [4K])
        working = working.replace(bracketedTagRegex, " ").trim()

        // 2. Strip leading country & provider prefixes iteratively (e.g. "IT | ", "EN - ", "SKY CINEMA | ")
        var previous: String
        do {
            previous = working
            working = working
                .replace(leadingCountryPrefixRegex, "")
                .replace(leadingProviderPrefixRegex, "")
                .trim()
        } while (working != previous)

        // Handle remaining short bouquet prefix before a pipe (e.g. "PRIMAFILA | Movie")
        if (working.contains('|')) {
            val parts = working.split('|').map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size >= 2 && parts.first().length <= 16) {
                working = parts.drop(1).joinToString(" ")
            }
        }

        // 3. Extract year enclosed in () or [] — prefer the last valid year so titles like "1917 (2019)" keep "1917"
        var extractedYear: Int? = null
        val parenMatches = parenthesizedYearRegex.findAll(working).toList()
        if (parenMatches.isNotEmpty()) {
            val lastMatch = parenMatches.last()
            val candidate = lastMatch.groupValues[1].toIntOrNull()
            if (candidate != null && candidate in 1900..2035) {
                extractedYear = candidate
                working = working.removeRange(lastMatch.range)
            }
        }

        // 4. Remove standalone quality/codec/language tokens (loop handles consecutive tokens cleanly)
        do {
            previous = working
            working = working.replace(standaloneQualityRegex, " ")
        } while (working != previous)

        // 5. If no parenthesized year was found, check for a trailing release year (only when text precedes it)
        if (extractedYear == null) {
            val trailingMatch = trailingYearRegex.find(working)
            if (trailingMatch != null) {
                val yearStr = trailingMatch.groupValues[1]
                val candidate = yearStr.toIntOrNull()
                val prefixBeforeYear = working.substring(0, trailingMatch.range.first).trim()
                if (candidate != null && candidate in 1900..2035 && prefixBeforeYear.length >= 2) {
                    extractedYear = candidate
                    working = prefixBeforeYear
                }
            }
        }

        // 6. Clean empty brackets and stray punctuation
        working = working
            .replace(Regex("""\(\s*\)|\[\s*]"""), " ")
            .replace(leadingSeparatorsRegex, "")
            .replace(trailingSeparatorsRegex, "")
            .replace(multiSpacesRegex, " ")
            .trim()

        val finalYear = extractedYear ?: parseValidYear(fallbackYear)
        return SanitizedTitle(
            cleanTitle = working.ifBlank { rawTitle.trim() },
            year = finalYear,
            detectedTags = detectedBadges
        )
    }

    private fun parseValidYear(raw: String): Int? {
        val candidate = raw.trim().take(4).toIntOrNull() ?: return null
        return if (candidate in 1900..2035) candidate else null
    }
}
