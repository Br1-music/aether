package com.example.data.remote.mediaserver

import android.net.Uri
import com.example.data.remote.NetworkModule
import com.example.domain.model.MediaServerType
import com.example.domain.model.PersonalMediaEpisode
import com.example.domain.model.PersonalMediaItem
import com.example.domain.model.PersonalMediaServerConfig
import com.example.domain.model.PersonalServerTestResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Locale

/**
 * Real REST API client for personal media servers:
 * - Jellyfin & Emby (MediaBrowser API with X-Emby-Token)
 * - Plex Media Server (Plex HTTP API with X-Plex-Token)
 */
class PersonalMediaServerClient(
    private val httpClient: OkHttpClient = NetworkModule.okHttpClient
) {

    suspend fun testConnection(config: PersonalMediaServerConfig): PersonalServerTestResult =
        withContext(Dispatchers.IO) {
            val baseUrl = normalizeBaseUrl(config.serverUrl)
            if (baseUrl.isBlank()) {
                return@withContext PersonalServerTestResult(
                    success = false,
                    message = "Inserisci un URL valido (es. http://192.168.1.10:8096)"
                )
            }
            if (config.apiToken.isBlank()) {
                return@withContext PersonalServerTestResult(
                    success = false,
                    message = "Inserisci API Key o Token del server"
                )
            }

            runCatching {
                when (config.type) {
                    MediaServerType.JELLYFIN, MediaServerType.EMBY -> testJellyfinEmby(baseUrl, config)
                    MediaServerType.PLEX -> testPlex(baseUrl, config)
                }
            }.getOrElse { err ->
                PersonalServerTestResult(
                    success = false,
                    message = err.localizedMessage ?: "Connessione al server non riuscita"
                )
            }
        }

    suspend fun searchAcrossServers(
        servers: List<PersonalMediaServerConfig>,
        query: String
    ): Result<List<PersonalMediaItem>> = withContext(Dispatchers.IO) {
        val active = servers.filter { it.enabled && it.serverUrl.isNotBlank() && it.apiToken.isNotBlank() }
        if (active.isEmpty()) return@withContext Result.success(emptyList())

        coroutineScope {
            val perServer = active.map { server ->
                async {
                    runCatching {
                        when (server.type) {
                            MediaServerType.JELLYFIN, MediaServerType.EMBY ->
                                queryJellyfinEmby(server, query)
                            MediaServerType.PLEX ->
                                queryPlex(server, query)
                        }
                    }
                }
            }.awaitAll()

            val items = perServer.flatMap { it.getOrDefault(emptyList()) }
            val firstError = perServer.firstOrNull { it.isFailure }?.exceptionOrNull()
            if (items.isEmpty() && firstError != null) {
                Result.failure(firstError)
            } else {
                Result.success(items)
            }
        }
    }

    suspend fun findTitleMatchesAcrossServers(
        servers: List<PersonalMediaServerConfig>,
        title: String,
        originalTitle: String = "",
        releaseYear: String = "",
        isMovie: Boolean
    ): List<PersonalMediaItem> = withContext(Dispatchers.IO) {
        val active = servers.filter { it.enabled && it.serverUrl.isNotBlank() && it.apiToken.isNotBlank() }
        if (active.isEmpty()) return@withContext emptyList()
        val queries = listOf(title.trim(), originalTitle.trim())
            .filter { it.length >= 2 }
            .distinct()
        if (queries.isEmpty()) return@withContext emptyList()

        val found = LinkedHashMap<String, PersonalMediaItem>()
        for (q in queries) {
            val hits = searchAcrossServers(active, q).getOrDefault(emptyList())
                .filter { item -> item.isSeries != isMovie }
                .filter { item ->
                    val normItem = item.title.lowercase(Locale.ROOT).trim()
                    val normQ = q.lowercase(Locale.ROOT).trim()
                    val titleMatch = normItem == normQ || normItem.contains(normQ) || normQ.contains(normItem)
                    val yearOk = releaseYear.isBlank() || item.releaseYear.isBlank() || item.releaseYear == releaseYear
                    titleMatch && yearOk
                }
            hits.forEach { found.putIfAbsent(it.uniqueKey, it) }
            if (found.isNotEmpty()) break
        }
        found.values.take(6)
    }

    suspend fun loadSeriesEpisodes(
        server: PersonalMediaServerConfig,
        seriesId: String
    ): Result<List<PersonalMediaEpisode>> = withContext(Dispatchers.IO) {
        runCatching {
            when (server.type) {
                MediaServerType.JELLYFIN, MediaServerType.EMBY ->
                    fetchJellyfinEmbyEpisodes(server, seriesId)
                MediaServerType.PLEX ->
                    fetchPlexEpisodes(server, seriesId)
            }
        }
    }

    suspend fun resolvePlayableStreamUrl(
        server: PersonalMediaServerConfig,
        item: PersonalMediaItem
    ): Result<String> = withContext(Dispatchers.IO) {
        if (item.streamUrl.isNotBlank()) return@withContext Result.success(item.streamUrl)
        runCatching {
            val baseUrl = normalizeBaseUrl(server.serverUrl)
            when (server.type) {
                MediaServerType.JELLYFIN, MediaServerType.EMBY -> {
                    "$baseUrl/Videos/${Uri.encode(item.id)}/stream?static=true&api_key=${Uri.encode(server.apiToken)}"
                }
                MediaServerType.PLEX -> {
                    val metaUrl = "$baseUrl/library/metadata/${Uri.encode(item.id)}?X-Plex-Token=${Uri.encode(server.apiToken)}"
                    val json = executeJsonGet(metaUrl, mapOf("Accept" to "application/json"))
                    val partKey = extractPlexPartKey(json)
                        ?: throw IOException("Impossibile risolvere il file stream dal server Plex.")
                    "$baseUrl$partKey?X-Plex-Token=${Uri.encode(server.apiToken)}"
                }
            }
        }
    }

    private fun testJellyfinEmby(
        baseUrl: String,
        config: PersonalMediaServerConfig
    ): PersonalServerTestResult {
        val infoJson = executeJsonGet(
            url = "$baseUrl/System/Info/Public",
            headers = jellyfinHeaders(config.apiToken)
        )
        val detectedName = infoJson.optString("ServerName").ifBlank { config.name.ifBlank { config.type.label } }

        // Verify token and resolve default userId if missing
        var resolvedUserId = config.userId.trim()
        val usersRequest = Request.Builder()
            .url("$baseUrl/Users")
            .apply {
                jellyfinHeaders(config.apiToken).forEach { (k, v) -> header(k, v) }
            }
            .get()
            .build()
        httpClient.newCall(usersRequest).execute().use { resp ->
            if (resp.code == 401 || resp.code == 403) {
                throw IOException("API Key non valida o non autorizzata (HTTP ${resp.code}).")
            }
            if (resp.isSuccessful && resolvedUserId.isBlank()) {
                val arr = runCatching { JSONArray(resp.body?.string().orEmpty()) }.getOrNull()
                if (arr != null && arr.length() > 0) {
                    resolvedUserId = arr.optJSONObject(0)?.optString("Id").orEmpty()
                }
            }
        }

        return PersonalServerTestResult(
            success = true,
            serverName = detectedName,
            resolvedUserId = resolvedUserId,
            message = "Connesso a $detectedName"
        )
    }

    private fun testPlex(
        baseUrl: String,
        config: PersonalMediaServerConfig
    ): PersonalServerTestResult {
        val sectionsJson = executeJsonGet(
            url = "$baseUrl/library/sections?X-Plex-Token=${Uri.encode(config.apiToken)}",
            headers = mapOf("Accept" to "application/json", "X-Plex-Token" to config.apiToken)
        )
        val container = sectionsJson.optJSONObject("MediaContainer")
            ?: throw IOException("Risposta Plex non valida.")
        val count = container.optJSONArray("Directory")?.length() ?: container.optInt("size", 0)
        val friendlyName = container.optString("title1").ifBlank { config.name.ifBlank { "Plex" } }
        return PersonalServerTestResult(
            success = true,
            serverName = friendlyName,
            message = "Connesso a $friendlyName ($count librerie)"
        )
    }

    private fun queryJellyfinEmby(
        server: PersonalMediaServerConfig,
        query: String
    ): List<PersonalMediaItem> {
        val baseUrl = normalizeBaseUrl(server.serverUrl)
        val path = if (server.userId.isNotBlank()) {
            "$baseUrl/Users/${Uri.encode(server.userId)}/Items"
        } else {
            "$baseUrl/Items"
        }
        val uriBuilder = Uri.parse(path).buildUpon()
            .appendQueryParameter("IncludeItemTypes", "Movie,Series")
            .appendQueryParameter("Recursive", "true")
            .appendQueryParameter("Fields", "Overview,ProductionYear,CommunityRating,RunTimeTicks")
            .appendQueryParameter("Limit", "36")
            .appendQueryParameter("ImageTypeLimit", "1")
        if (query.isNotBlank()) {
            uriBuilder.appendQueryParameter("SearchTerm", query.trim())
        } else {
            uriBuilder.appendQueryParameter("SortBy", "DateCreated,SortName")
            uriBuilder.appendQueryParameter("SortOrder", "Descending")
        }

        val json = executeJsonGet(uriBuilder.build().toString(), jellyfinHeaders(server.apiToken))
        val items = json.optJSONArray("Items") ?: return emptyList()
        val tokenEnc = Uri.encode(server.apiToken)

        return buildList(items.length()) {
            for (i in 0 until items.length()) {
                val obj = items.optJSONObject(i) ?: continue
                val id = obj.optString("Id").trim()
                val name = obj.optString("Name").trim()
                if (id.isBlank() || name.isBlank()) continue
                val type = obj.optString("Type").trim()
                val isSeries = type.equals("Series", ignoreCase = true)
                val year = obj.optInt("ProductionYear", 0).takeIf { it > 1900 }?.toString().orEmpty()
                val rating = obj.optDouble("CommunityRating", 0.0).takeIf { !it.isNaN() } ?: 0.0
                val runtimeTicks = obj.optLong("RunTimeTicks", 0L)
                val runtimeMinutes = if (runtimeTicks > 0L) (runtimeTicks / 600_000_000L).toInt() else 0
                val posterUrl = "$baseUrl/Items/${Uri.encode(id)}/Images/Primary?maxWidth=400&api_key=$tokenEnc"
                val backdropUrl = "$baseUrl/Items/${Uri.encode(id)}/Images/Backdrop/0?maxWidth=1280&api_key=$tokenEnc"
                val streamUrl = if (isSeries) {
                    ""
                } else {
                    "$baseUrl/Videos/${Uri.encode(id)}/stream?static=true&api_key=$tokenEnc"
                }

                add(
                    PersonalMediaItem(
                        id = id,
                        serverId = server.id,
                        serverName = server.name.ifBlank { server.type.label },
                        serverType = server.type,
                        title = name,
                        subtitle = server.name.ifBlank { server.type.label },
                        overview = obj.optString("Overview").trim(),
                        posterUrl = posterUrl,
                        backdropUrl = backdropUrl,
                        releaseYear = year,
                        rating = rating,
                        runtimeMinutes = runtimeMinutes,
                        mediaType = if (isSeries) "series" else "movie",
                        streamUrl = streamUrl,
                        isSeries = isSeries
                    )
                )
            }
        }
    }

    private fun fetchJellyfinEmbyEpisodes(
        server: PersonalMediaServerConfig,
        seriesId: String
    ): List<PersonalMediaEpisode> {
        val baseUrl = normalizeBaseUrl(server.serverUrl)
        val uriBuilder = Uri.parse("$baseUrl/Shows/${Uri.encode(seriesId)}/Episodes").buildUpon()
            .appendQueryParameter("Fields", "Overview,RunTimeTicks")
        if (server.userId.isNotBlank()) {
            uriBuilder.appendQueryParameter("UserId", server.userId)
        }
        val json = executeJsonGet(uriBuilder.build().toString(), jellyfinHeaders(server.apiToken))
        val items = json.optJSONArray("Items") ?: return emptyList()
        val tokenEnc = Uri.encode(server.apiToken)

        return buildList(items.length()) {
            for (i in 0 until items.length()) {
                val obj = items.optJSONObject(i) ?: continue
                val id = obj.optString("Id").trim()
                if (id.isBlank()) continue
                val seasonNum = obj.optInt("ParentIndexNumber", 1)
                val episodeNum = obj.optInt("IndexNumber", i + 1)
                val title = obj.optString("Name").ifBlank { "Episodio $episodeNum" }
                val runtimeTicks = obj.optLong("RunTimeTicks", 0L)
                val runtimeMinutes = if (runtimeTicks > 0L) (runtimeTicks / 600_000_000L).toInt() else 0
                add(
                    PersonalMediaEpisode(
                        id = id,
                        seasonNumber = seasonNum,
                        episodeNumber = episodeNum,
                        title = title,
                        overview = obj.optString("Overview").trim(),
                        thumbnailUrl = "$baseUrl/Items/${Uri.encode(id)}/Images/Primary?maxWidth=480&api_key=$tokenEnc",
                        runtimeMinutes = runtimeMinutes,
                        streamUrl = "$baseUrl/Videos/${Uri.encode(id)}/stream?static=true&api_key=$tokenEnc"
                    )
                )
            }
        }.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
    }

    private fun queryPlex(
        server: PersonalMediaServerConfig,
        query: String
    ): List<PersonalMediaItem> {
        val baseUrl = normalizeBaseUrl(server.serverUrl)
        val tokenEnc = Uri.encode(server.apiToken)
        val headers = mapOf("Accept" to "application/json", "X-Plex-Token" to server.apiToken)

        val rawMetadata = mutableListOf<JSONObject>()
        if (query.isNotBlank()) {
            val url = "$baseUrl/hubs/search?query=${Uri.encode(query.trim())}&limit=30&X-Plex-Token=$tokenEnc"
            val json = executeJsonGet(url, headers)
            val hubs = json.optJSONObject("MediaContainer")?.optJSONArray("Hub")
            if (hubs != null) {
                for (i in 0 until hubs.length()) {
                    val hub = hubs.optJSONObject(i) ?: continue
                    val hubType = hub.optString("type").lowercase(Locale.ROOT)
                    if (hubType != "movie" && hubType != "show") continue
                    val metadata = hub.optJSONArray("Metadata") ?: continue
                    for (j in 0 until metadata.length()) {
                        metadata.optJSONObject(j)?.let { rawMetadata.add(it) }
                    }
                }
            }
        } else {
            val url = "$baseUrl/library/recentlyAdded?X-Plex-Container-Start=0&X-Plex-Container-Size=36&X-Plex-Token=$tokenEnc"
            val json = executeJsonGet(url, headers)
            val metadata = json.optJSONObject("MediaContainer")?.optJSONArray("Metadata")
            if (metadata != null) {
                for (i in 0 until metadata.length()) {
                    metadata.optJSONObject(i)?.let { rawMetadata.add(it) }
                }
            }
        }

        val seen = mutableSetOf<String>()
        return rawMetadata.mapNotNull { obj ->
            val type = obj.optString("type").lowercase(Locale.ROOT)
            if (type != "movie" && type != "show") return@mapNotNull null
            val id = obj.optString("ratingKey").trim()
            val title = obj.optString("title").trim()
            if (id.isBlank() || title.isBlank() || !seen.add(id)) return@mapNotNull null
            val isSeries = type == "show"
            val thumb = obj.optString("thumb").trim()
            val art = obj.optString("art").trim()
            val year = obj.optInt("year", 0).takeIf { it > 1900 }?.toString().orEmpty()
            val rating = obj.optDouble("audienceRating", obj.optDouble("rating", 0.0))
                .takeIf { !it.isNaN() } ?: 0.0
            val durationMs = obj.optLong("duration", 0L)
            val runtimeMinutes = if (durationMs > 0L) (durationMs / 60_000L).toInt() else 0
            val partKey = if (isSeries) null else extractPlexPartKeyFromMetadata(obj)

            PersonalMediaItem(
                id = id,
                serverId = server.id,
                serverName = server.name.ifBlank { "Plex" },
                serverType = MediaServerType.PLEX,
                title = title,
                subtitle = server.name.ifBlank { "Plex" },
                overview = obj.optString("summary").trim(),
                posterUrl = if (thumb.isNotBlank()) "$baseUrl$thumb?X-Plex-Token=$tokenEnc" else "",
                backdropUrl = if (art.isNotBlank()) "$baseUrl$art?X-Plex-Token=$tokenEnc" else "",
                releaseYear = year,
                rating = rating,
                runtimeMinutes = runtimeMinutes,
                mediaType = if (isSeries) "series" else "movie",
                streamUrl = if (!partKey.isNullOrBlank()) "$baseUrl$partKey?X-Plex-Token=$tokenEnc" else "",
                isSeries = isSeries
            )
        }
    }

    private fun fetchPlexEpisodes(
        server: PersonalMediaServerConfig,
        seriesRatingKey: String
    ): List<PersonalMediaEpisode> {
        val baseUrl = normalizeBaseUrl(server.serverUrl)
        val tokenEnc = Uri.encode(server.apiToken)
        val url = "$baseUrl/library/metadata/${Uri.encode(seriesRatingKey)}/allLeaves?X-Plex-Token=$tokenEnc"
        val json = executeJsonGet(url, mapOf("Accept" to "application/json", "X-Plex-Token" to server.apiToken))
        val metadata = json.optJSONObject("MediaContainer")?.optJSONArray("Metadata") ?: return emptyList()

        return buildList(metadata.length()) {
            for (i in 0 until metadata.length()) {
                val obj = metadata.optJSONObject(i) ?: continue
                val id = obj.optString("ratingKey").trim()
                val partKey = extractPlexPartKeyFromMetadata(obj) ?: continue
                val seasonNum = obj.optInt("parentIndex", 1)
                val episodeNum = obj.optInt("index", i + 1)
                val title = obj.optString("title").ifBlank { "Episodio $episodeNum" }
                val thumb = obj.optString("thumb").trim()
                val durationMs = obj.optLong("duration", 0L)
                val runtimeMinutes = if (durationMs > 0L) (durationMs / 60_000L).toInt() else 0

                add(
                    PersonalMediaEpisode(
                        id = id,
                        seasonNumber = seasonNum,
                        episodeNumber = episodeNum,
                        title = title,
                        overview = obj.optString("summary").trim(),
                        thumbnailUrl = if (thumb.isNotBlank()) "$baseUrl$thumb?X-Plex-Token=$tokenEnc" else "",
                        runtimeMinutes = runtimeMinutes,
                        streamUrl = "$baseUrl$partKey?X-Plex-Token=$tokenEnc"
                    )
                )
            }
        }.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
    }

    private fun extractPlexPartKey(rootJson: JSONObject): String? {
        val metadata = rootJson.optJSONObject("MediaContainer")
            ?.optJSONArray("Metadata")
            ?.optJSONObject(0) ?: return null
        return extractPlexPartKeyFromMetadata(metadata)
    }

    private fun extractPlexPartKeyFromMetadata(metadata: JSONObject): String? {
        val media = metadata.optJSONArray("Media")?.optJSONObject(0) ?: return null
        val part = media.optJSONArray("Part")?.optJSONObject(0) ?: return null
        return part.optString("key").takeIf { it.isNotBlank() }
    }

    private fun jellyfinHeaders(token: String): Map<String, String> = mapOf(
        "Accept" to "application/json",
        "X-Emby-Token" to token,
        "X-MediaBrowser-Token" to token,
        "Authorization" to "MediaBrowser Client=\"Aether\", Device=\"AndroidTV\", DeviceId=\"aether-tv\", Version=\"1.8\", Token=\"$token\""
    )

    private fun executeJsonGet(url: String, headers: Map<String, String>): JSONObject {
        val builder = Request.Builder().url(url).get()
        headers.forEach { (k, v) -> builder.header(k, v) }
        httpClient.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Errore server HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            return JSONObject(body)
        }
    }

    internal fun normalizeBaseUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isBlank()) return ""
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "http://$trimmed"
        }
    }
}
