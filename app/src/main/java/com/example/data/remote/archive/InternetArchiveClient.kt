package com.example.data.remote.archive

import android.net.Uri
import com.example.data.remote.NetworkModule
import com.example.domain.model.ArchiveCategoryFilter
import com.example.domain.model.PublicDomainItem
import com.example.domain.model.PublicDomainStreamInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Locale

/**
 * Real API client for Internet Archive's open/public-domain cinema, classic animation,
 * and documentary collections (no API key required).
 */
class InternetArchiveClient(
    private val httpClient: OkHttpClient = NetworkModule.okHttpClient
) {
    companion object {
        private const val ADVANCED_SEARCH_URL = "https://archive.org/advancedsearch.php"
        private const val METADATA_URL_PREFIX = "https://archive.org/metadata/"
        private const val DOWNLOAD_URL_PREFIX = "https://archive.org/download/"
        private const val THUMB_URL_PREFIX = "https://archive.org/services/img/"
        private const val DEFAULT_ROWS = 36
    }

    suspend fun searchCatalog(
        query: String,
        category: ArchiveCategoryFilter = ArchiveCategoryFilter.ALL,
        rows: Int = DEFAULT_ROWS
    ): Result<List<PublicDomainItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val luceneQuery = buildLuceneQuery(query, category)
            val url = Uri.parse(ADVANCED_SEARCH_URL).buildUpon()
                .appendQueryParameter("q", luceneQuery)
                .appendQueryParameter("fl[]", "identifier")
                .appendQueryParameter("fl[]", "title")
                .appendQueryParameter("fl[]", "description")
                .appendQueryParameter("fl[]", "year")
                .appendQueryParameter("fl[]", "creator")
                .appendQueryParameter("fl[]", "downloads")
                .appendQueryParameter("fl[]", "runtime")
                .appendQueryParameter("fl[]", "collection")
                .appendQueryParameter("sort[]", "downloads desc")
                .appendQueryParameter("rows", rows.toString())
                .appendQueryParameter("page", "1")
                .appendQueryParameter("output", "json")
                .build()
                .toString()

            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "AetherPlayer/1.0 (Android TV)")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Internet Archive HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                parseSearchResponse(body)
            }
        }
    }

    suspend fun resolvePlayableStream(item: PublicDomainItem): Result<PublicDomainStreamInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeId = Uri.encode(item.identifier)
                val url = "$METADATA_URL_PREFIX$safeId"
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("User-Agent", "AetherPlayer/1.0 (Android TV)")
                    .get()
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("Metadata Internet Archive HTTP ${response.code}")
                    }
                    val body = response.body?.string().orEmpty()
                    val best = parseBestPlayableFile(item.identifier, item.title, body)
                        ?: throw IOException("Nessun flusso video compatibile (MP4/MKV/WebM) trovato per questo titolo.")
                    best
                }
            }
        }

    internal fun buildLuceneQuery(query: String, category: ArchiveCategoryFilter): String {
        val cleaned = query
            .replace(Regex("[\"'()\\[\\]{}:\\\\^~*?!]"), " ")
            .trim()
        val base = "mediatype:(movies) AND ${category.collectionClause} AND format:(MPEG4 OR h.264 OR Matroska)"
        if (cleaned.isBlank()) return base
        val escaped = cleaned.split(Regex("\\s+"))
            .filter { it.length >= 2 }
            .joinToString(" AND ") { term -> "(title:$term OR description:$term OR creator:$term)" }
        return if (escaped.isBlank()) base else "$base AND ($escaped)"
    }

    internal fun parseSearchResponse(jsonBody: String): List<PublicDomainItem> {
        val root = JSONObject(jsonBody)
        val docs = root.optJSONObject("response")?.optJSONArray("docs") ?: return emptyList()
        val results = ArrayList<PublicDomainItem>(docs.length())
        for (i in 0 until docs.length()) {
            val doc = docs.optJSONObject(i) ?: continue
            val identifier = doc.optString("identifier").trim()
            val title = extractStringOrFirst(doc, "title").trim()
            if (identifier.isBlank() || title.isBlank()) continue
            val creator = extractStringOrFirst(doc, "creator").trim()
            val year = extractStringOrFirst(doc, "year").trim().take(4)
            val rawDesc = extractStringOrFirst(doc, "description")
            val cleanDesc = stripHtmlTags(rawDesc).trim()
            val runtime = extractStringOrFirst(doc, "runtime").trim()
            val downloads = doc.optLong("downloads", 0L)
            val collectionLabel = resolveCollectionLabel(doc.opt("collection"))

            results.add(
                PublicDomainItem(
                    identifier = identifier,
                    title = title,
                    creator = creator,
                    year = year,
                    description = cleanDesc,
                    downloads = downloads,
                    runtime = runtime,
                    posterUrl = "$THUMB_URL_PREFIX${Uri.encode(identifier)}",
                    collectionLabel = collectionLabel
                )
            )
        }
        return results
    }

    internal fun parseBestPlayableFile(
        identifier: String,
        title: String,
        metadataJson: String
    ): PublicDomainStreamInfo? {
        val root = JSONObject(metadataJson)
        val files = root.optJSONArray("files") ?: return null
        val server = root.optString("d1").ifBlank { root.optString("server") }
        val dir = root.optString("dir")

        data class Candidate(
            val name: String,
            val format: String,
            val sizeBytes: Long,
            val lengthLabel: String,
            val score: Int
        )

        val candidates = mutableListOf<Candidate>()
        for (i in 0 until files.length()) {
            val fileObj = files.optJSONObject(i) ?: continue
            val name = fileObj.optString("name").trim()
            if (name.isBlank()) continue
            val lower = name.lowercase(Locale.ROOT)
            val format = fileObj.optString("format").trim()
            val lowerFormat = format.lowercase(Locale.ROOT)

            val isVideoExt = lower.endsWith(".mp4") ||
                lower.endsWith(".m4v") ||
                lower.endsWith(".mkv") ||
                lower.endsWith(".webm")
            if (!isVideoExt) continue
            // Skip tiny storyboard/thumb videos
            if (lower.contains(".thumbs/") || lower.endsWith("_thumb.mp4")) continue

            val sizeBytes = fileObj.optString("size").toLongOrNull() ?: fileObj.optLong("size", 0L)
            val length = fileObj.optString("length").trim()

            var score = 0
            if (lower.endsWith(".mp4")) score += 100
            else if (lower.endsWith(".m4v")) score += 85
            else if (lower.endsWith(".mkv")) score += 70
            else if (lower.endsWith(".webm")) score += 55

            if (lowerFormat.contains("h.264") || lowerFormat.contains("mpeg4")) score += 40
            if (lower.endsWith(".ia.mp4")) score -= 20 // prefer full original/derivative over low-res ia preview
            if (lower.contains("512kb")) score -= 35
            if (sizeBytes > 10_000_000L) score += 25 // prefer full-length video over short trailer clip

            candidates.add(
                Candidate(
                    name = name,
                    format = format.ifBlank { lower.substringAfterLast('.').uppercase(Locale.ROOT) },
                    sizeBytes = sizeBytes,
                    lengthLabel = formatRuntimeSeconds(length),
                    score = score
                )
            )
        }

        val best = candidates.maxWithOrNull(
            compareBy<Candidate> { it.score }.thenBy { it.sizeBytes }
        ) ?: return null

        val encodedPath = best.name.split("/").joinToString("/") { Uri.encode(it) }
        val streamUrl = if (server.isNotBlank() && dir.isNotBlank()) {
            "https://$server$dir/$encodedPath"
        } else {
            "$DOWNLOAD_URL_PREFIX${Uri.encode(identifier)}/$encodedPath"
        }

        return PublicDomainStreamInfo(
            identifier = identifier,
            title = title,
            streamUrl = streamUrl,
            formatLabel = best.format,
            durationLabel = best.lengthLabel,
            fileSizeMb = (best.sizeBytes / (1024L * 1024L)).toInt().coerceAtLeast(0)
        )
    }

    private fun extractStringOrFirst(obj: JSONObject, key: String): String {
        val raw = obj.opt(key) ?: return ""
        return when (raw) {
            is String -> raw
            is Number -> raw.toString()
            is JSONArray -> if (raw.length() > 0) raw.optString(0).orEmpty() else ""
            else -> ""
        }
    }

    private fun resolveCollectionLabel(raw: Any?): String {
        val names = when (raw) {
            is String -> listOf(raw)
            is JSONArray -> (0 until raw.length()).mapNotNull { raw.optString(it) }
            else -> emptyList()
        }.map { it.lowercase(Locale.ROOT) }
        return when {
            names.any { it.contains("sci_fi") || it.contains("horror") } -> "Sci-Fi & Horror"
            names.any { it.contains("animation") || it.contains("cartoon") } -> "Animazione"
            names.any { it.contains("documentary") } -> "Documentario"
            names.any { it.contains("comedy") } -> "Commedia"
            names.any { it.contains("classic_tv") } -> "TV Classica"
            else -> "Film Classico"
        }
    }

    private fun stripHtmlTags(raw: String): String {
        return raw
            .replace(Regex("<[^>]*>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("\\s+"), " ")
    }

    private fun formatRuntimeSeconds(raw: String): String {
        if (raw.isBlank()) return ""
        if (raw.contains(":")) return raw
        val totalSeconds = raw.toDoubleOrNull()?.toInt() ?: return ""
        if (totalSeconds <= 0) return ""
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        return if (hours > 0) "${hours}h ${minutes}m" else "${minutes} min"
    }
}
