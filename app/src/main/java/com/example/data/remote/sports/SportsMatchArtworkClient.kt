package com.example.data.remote.sports

import com.example.BuildConfig
import com.example.data.remote.NetworkModule
import com.example.domain.model.ParsedSportMatch
import com.example.domain.model.SportBroadcaster
import com.example.domain.model.SportCategory
import com.example.domain.model.SportMatchArtwork
import com.example.domain.model.SportTeamArtwork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Multi-sport dual-engine official sports artwork resolver for Live & Scheduled Match Cards:
 *
 * 1. **TheSportsDB API v1 (`https://www.thesportsdb.com/api/v1/json/{key}/...`, built-in free key `123`,
 *    optional override via `BuildConfig.THESPORTSDB_API_KEY`) — PRIMARY**:
 *    - Daily world events (`eventsday.php?d=YYYY-MM-DD&s={strSport}`): indexes BOTH home/away team
 *      crests (`strHomeTeamBadge`/`strAwayTeamBadge`) AND official competition badges (`strLeagueBadge`)
 *      in 1 request per sport.
 *    - League-wide team rosters (`search_all_teams.php?l={strLeague}`): indexes every club's crest
 *      (`strBadge`/`strTeamBadge`/`strLogo`), alternate names (`strTeamAlternate`), stadium backdrop
 *      (`strStadiumThumb`), and club colors (`strColour1`/`strColour2`).
 *    - Worldwide direct team lookup (`searchteams.php?t={team}`): resolves any club worldwide with
 *      strict `strSport` verification and strict normalized whole-word matching.
 *    - Official competition badges (`all_leagues.php` + `lookupleague.php?id={idLeague}` -> `strBadge`/`strLogo`).
 *
 * 2. **ESPN Official Public CDN (`site.api.espn.com` + `a.espncdn.com`) — SECONDARY FALLBACK**:
 *    - Zero-quota fallback covering 20+ soccer leagues plus NBA, WNBA, NFL, NHL, MLB, F1, UFC,
 *      providing instant dark-mode competition variants and backup rosters.
 *
 * **Zero-Cross-Sport & Zero-Random-Logo Policy**:
 * Every TheSportsDB team, league, and daily event strictly verifies `strSport` against the
 * requested [SportCategory] and rejects youth/women/reserve squads unless explicitly queried.
 */
class SportsMatchArtworkClient(
    private val httpClient: OkHttpClient = NetworkModule.imageOkHttpClient,
    private val theSportsDbKeyProvider: () -> String = { resolveConfiguredTheSportsDbKey() }
) {
    private data class CachedTeamEntry(val artwork: SportTeamArtwork?)

    data class CompetitionBadges(
        val lightBgUrl: String = "",
        val darkBgUrl: String = ""
    )

    internal data class TheSportsDbLeagueSpec(
        val sport: SportCategory,
        val leagueId: String,
        val leagueName: String,
        val alternateSearchNames: List<String> = emptyList()
    )

    internal data class TheSportsDbAllLeagueRow(
        val idLeague: String,
        val strLeague: String,
        val strSport: String,
        val strLeagueAlternate: String
    )

    internal data class EspnLeagueSpec(
        val sportPath: String,
        val slug: String,
        val sportCategory: SportCategory = SportCategory.FOOTBALL,
        val directLightLogoUrl: String = "",
        val directDarkLogoUrl: String = ""
    )

    internal data class IndexedTeamRecord(
        val displayName: String,
        val shortDisplayName: String,
        val location: String,
        val nickname: String,
        val abbreviation: String,
        val alternateNames: List<String> = emptyList(),
        val badgeUrl: String,
        val stadiumUrl: String = "",
        val primaryColorArgb: Long?,
        val secondaryColorArgb: Long?,
        val sportCategory: SportCategory = SportCategory.FOOTBALL,
        val leagueId: String = "",
        val leagueBadgeUrl: String = "",
        val leagueDarkBadgeUrl: String = ""
    ) {
        val searchKeys: Set<String> by lazy {
            buildSet {
                val allNames = buildList {
                    add(displayName)
                    add(shortDisplayName)
                    addAll(alternateNames)
                }
                allNames.forEach { raw ->
                    val norm = normalizeName(raw)
                    if (norm.length >= 2 && norm !in GENERIC_AMBIGUOUS_TOKENS) {
                        add(norm)
                        val stripped = stripClubAffixes(norm)
                        if (stripped.length >= 3 && stripped !in GENERIC_AMBIGUOUS_TOKENS) {
                            add(stripped)
                        }
                    }
                }
            }
        }
    }

    private class SportTeamIndex {
        val teamsByKey = ConcurrentHashMap<String, IndexedTeamRecord>()
        val allIndexedTeams = ConcurrentHashMap<String, IndexedTeamRecord>()
    }

    private val teamCache = ConcurrentHashMap<String, CachedTeamEntry>()
    private val competitionCache = ConcurrentHashMap<String, CompetitionBadges>()
    private val tsdbLeagueBadgeByIdCache = ConcurrentHashMap<String, String>()
    private val teamIndicesBySport = ConcurrentHashMap<SportCategory, SportTeamIndex>()
    private val loadedEspnLeagues = ConcurrentHashMap<String, Boolean>()
    private val loadedTsdbLeagues = ConcurrentHashMap<String, Boolean>()
    private val leagueLocks = ConcurrentHashMap<String, Mutex>()
    private val tsdbLeagueLocks = ConcurrentHashMap<String, Mutex>()
    private val dailyEventsLocks = ConcurrentHashMap<SportCategory, Mutex>()
    private val dailyEventsLoaded = ConcurrentHashMap<SportCategory, Boolean>()
    private val allLeaguesMutex = Mutex()
    @Volatile
    private var allLeaguesDirectory: List<TheSportsDbAllLeagueRow>? = null
    private val globalScoreboardMutex = Mutex()
    @Volatile
    private var globalScoreboardLoaded = false
    @Volatile
    private var tsdbCooldownUntilMs = 0L

    private val espnSemaphore = Semaphore(permits = 4)
    private val tsdbSemaphore = Semaphore(permits = 2)

    private fun indexFor(sport: SportCategory): SportTeamIndex {
        return teamIndicesBySport.computeIfAbsent(sport) { SportTeamIndex() }
    }

    internal fun activeTheSportsDbKey(): String {
        val raw = theSportsDbKeyProvider().trim()
        if (raw.isBlank() ||
            raw.equals("null", ignoreCase = true) ||
            raw.equals("YOUR_THESPORTSDB_API_KEY", ignoreCase = true) ||
            raw.equals("YOUR_API_SPORTS_KEY", ignoreCase = true)
        ) {
            return DEFAULT_THESPORTSDB_KEY
        }
        return raw
    }

    private fun tsdbUrl(pathAndQuery: String): String {
        val key = URLEncoder.encode(activeTheSportsDbKey(), "UTF-8")
        return "https://www.thesportsdb.com/api/v1/json/$key/$pathAndQuery"
    }

    suspend fun resolveMatchArtwork(
        matchKey: String,
        match: ParsedSportMatch
    ): SportMatchArtwork = coroutineScope {
        val sport = match.sportCategory
        val hasTeams = match.homeTeam.isNotBlank() && match.awayTeam.isNotBlank()
        val supportsTeamBadges = hasTeams && sport !in setOf(
            SportCategory.OTHER,
            SportCategory.MOTORSPORT,
            SportCategory.TENNIS,
            SportCategory.COMBAT
        )
        val primaryTsdbSpec = resolveTheSportsDbLeagueSpec(match.competitionLabel, match.broadcaster, sport)
        val primaryEspnLeague = resolveEspnLeagueSpec(match.competitionLabel, match.broadcaster, sport)

        // Warm TheSportsDB daily events & league roster (PRIMARY) + ESPN scoreboard (SECONDARY) in parallel
        val warmJobs = buildList {
            if (supportsTeamBadges) {
                add(async(Dispatchers.IO) { ensureTheSportsDbDailyEventsLoaded(sport) })
                if (primaryTsdbSpec != null) {
                    add(async(Dispatchers.IO) { ensureTheSportsDbLeagueSpecLoaded(primaryTsdbSpec) })
                }
                if (primaryEspnLeague != null) {
                    add(async(Dispatchers.IO) { ensureEspnLeagueLoaded(primaryEspnLeague) })
                }
            }
            if (hasTeams && sport == SportCategory.FOOTBALL) {
                add(async(Dispatchers.IO) { ensureGlobalSoccerScoreboardLoaded() })
            }
        }
        warmJobs.forEach { it.await() }

        val homeDeferred = if (supportsTeamBadges) {
            async(Dispatchers.IO) {
                fetchTeamArtwork(match.homeSearchQuery, match.homeTeam, primaryEspnLeague, primaryTsdbSpec, sport)
            }
        } else null
        val awayDeferred = if (supportsTeamBadges) {
            async(Dispatchers.IO) {
                fetchTeamArtwork(match.awaySearchQuery, match.awayTeam, primaryEspnLeague, primaryTsdbSpec, sport)
            }
        } else null
        val compDeferred = async(Dispatchers.IO) {
            fetchCompetitionBadges(match.competitionLabel, match.broadcaster, sport)
        }

        val home = homeDeferred?.await()
        val away = awayDeferred?.await()
        val compBadges = compDeferred.await()

        // Automatically inherit official competition logo from matched teams' league if EPG omitted it
        var derivedLightBadge = compBadges.lightBgUrl.ifBlank {
            when {
                home?.leagueBadgeUrl?.isNotBlank() == true &&
                    home.leagueBadgeUrl == away?.leagueBadgeUrl -> home.leagueBadgeUrl
                home?.leagueBadgeUrl?.isNotBlank() == true -> home.leagueBadgeUrl
                away?.leagueBadgeUrl?.isNotBlank() == true -> away.leagueBadgeUrl
                else -> ""
            }
        }
        if (derivedLightBadge.isBlank() && supportsTeamBadges) {
            val homeRec = findInTeamIndex(match.homeSearchQuery, match.homeTeam, sport)
            val awayRec = findInTeamIndex(match.awaySearchQuery, match.awayTeam, sport)
            val sharedLeagueId = when {
                homeRec?.leagueId?.isNotBlank() == true && homeRec.leagueId == awayRec?.leagueId -> homeRec.leagueId
                homeRec?.leagueId?.isNotBlank() == true -> homeRec.leagueId
                awayRec?.leagueId?.isNotBlank() == true -> awayRec.leagueId
                else -> ""
            }
            if (sharedLeagueId.isNotBlank()) {
                derivedLightBadge = lookupTheSportsDbLeagueBadgeById(sharedLeagueId, sport)
            }
        }

        val derivedDarkBadge = compBadges.darkBgUrl.ifBlank {
            when {
                home?.leagueDarkBadgeUrl?.isNotBlank() == true &&
                    home.leagueDarkBadgeUrl == away?.leagueDarkBadgeUrl -> home.leagueDarkBadgeUrl
                home?.leagueDarkBadgeUrl?.isNotBlank() == true -> home.leagueDarkBadgeUrl
                away?.leagueDarkBadgeUrl?.isNotBlank() == true -> away.leagueDarkBadgeUrl
                else -> ""
            }
        }

        val stadiumUrl = home?.stadiumUrl?.ifBlank { away?.stadiumUrl.orEmpty() }
            ?: away?.stadiumUrl.orEmpty()

        SportMatchArtwork(
            matchKey = matchKey,
            match = match,
            homeBadgeUrl = home?.badgeUrl.orEmpty(),
            awayBadgeUrl = away?.badgeUrl.orEmpty(),
            competitionBadgeUrl = derivedLightBadge,
            competitionDarkBadgeUrl = derivedDarkBadge,
            stadiumBackdropUrl = stadiumUrl,
            homePrimaryColorArgb = home?.primaryColorArgb,
            homeSecondaryColorArgb = home?.secondaryColorArgb,
            awayPrimaryColorArgb = away?.primaryColorArgb,
            awaySecondaryColorArgb = away?.secondaryColorArgb
        )
    }

    internal suspend fun fetchTeamArtwork(
        teamQuery: String,
        rawTeamName: String = "",
        preferredLeague: EspnLeagueSpec? = null,
        preferredTsdbSpec: TheSportsDbLeagueSpec? = null,
        sportCategory: SportCategory = SportCategory.FOOTBALL
    ): SportTeamArtwork? = withContext(Dispatchers.IO) {
        if (sportCategory in setOf(
                SportCategory.OTHER,
                SportCategory.MOTORSPORT,
                SportCategory.TENNIS,
                SportCategory.COMBAT
            )
        ) {
            return@withContext null
        }
        val normalized = teamQuery.trim()
        if (normalized.length < 2) return@withContext null
        val cacheKey = "${sportCategory.name}:${normalizeName(normalized)}"
        teamCache[cacheKey]?.let { return@withContext it.artwork }

        if (preferredTsdbSpec != null) {
            ensureTheSportsDbLeagueSpecLoaded(preferredTsdbSpec)
        }
        if (preferredLeague != null) {
            ensureEspnLeagueLoaded(preferredLeague)
        }

        // 1) Fast exact / strict whole-word match in the sport's unified team index (TheSportsDB + ESPN)
        findInTeamIndex(normalized, rawTeamName, sportCategory)?.let { matched ->
            val art = matched.toSportTeamArtwork(normalized)
            teamCache[cacheKey] = CachedTeamEntry(art)
            return@withContext art
        }

        // 2) For Football, ensure global today scoreboard is loaded, then re-check
        if (sportCategory == SportCategory.FOOTBALL) {
            ensureGlobalSoccerScoreboardLoaded()
            findInTeamIndex(normalized, rawTeamName, sportCategory)?.let { matched ->
                val art = matched.toSportTeamArtwork(normalized)
                teamCache[cacheKey] = CachedTeamEntry(art)
                return@withContext art
            }
        }

        // 3) Check companion division immediately for promoted/relegated clubs
        val companionTsdb = companionTheSportsDbLeagueFor(preferredTsdbSpec)
        if (companionTsdb != null) {
            ensureTheSportsDbLeagueSpecLoaded(companionTsdb)
            findInTeamIndex(normalized, rawTeamName, sportCategory)?.let { matched ->
                val art = matched.toSportTeamArtwork(normalized)
                teamCache[cacheKey] = CachedTeamEntry(art)
                return@withContext art
            }
        }
        val companionEspn = companionEspnLeagueFor(preferredLeague?.slug)
        if (companionEspn != null && !loadedEspnLeagues.containsKey(companionEspn.slug)) {
            ensureEspnLeagueLoaded(companionEspn)
            findInTeamIndex(normalized, rawTeamName, sportCategory)?.let { matched ->
                val art = matched.toSportTeamArtwork(normalized)
                teamCache[cacheKey] = CachedTeamEntry(art)
                return@withContext art
            }
        }

        // 4) PRIMARY: Direct strict worldwide per-team lookup via TheSportsDB `searchteams.php?t=...`
        //    with strict `strSport` verification (resolves ANY club across Football, Basket, Volley,
        //    Rugby, Hockey, NFL, MLB, Handball with ZERO season restrictions!).
        val tsdbMatch = fetchTeamArtworkFromTheSportsDb(normalized, rawTeamName, sportCategory)
        if (tsdbMatch != null) {
            teamCache[cacheKey] = CachedTeamEntry(tsdbMatch)
            return@withContext tsdbMatch
        }

        // 5) SECONDARY FALLBACK: Zero-quota ESPN league directories strictly for THAT sport
        val fallbackLeagues = espnFallbackLeaguesFor(sportCategory)
        for (fallbackLeague in fallbackLeagues) {
            if (loadedEspnLeagues.containsKey(fallbackLeague.slug)) continue
            ensureEspnLeagueLoaded(fallbackLeague)
            findInTeamIndex(normalized, rawTeamName, sportCategory)?.let { matched ->
                val art = matched.toSportTeamArtwork(normalized)
                teamCache[cacheKey] = CachedTeamEntry(art)
                return@withContext art
            }
        }

        // Strictly sport-scoped: NEVER fall back to another sport's team index.
        if (loadedTsdbLeagues.isNotEmpty() || loadedEspnLeagues.isNotEmpty()) {
            teamCache[cacheKey] = CachedTeamEntry(null)
        }
        null
    }

    suspend fun fetchCompetitionBadges(
        competitionLabel: String,
        broadcaster: SportBroadcaster = SportBroadcaster.OTHER,
        sportCategory: SportCategory = SportCategory.FOOTBALL
    ): CompetitionBadges = withContext(Dispatchers.IO) {
        val normalizedLabel = competitionLabel.trim().uppercase(Locale.ROOT)
        if (normalizedLabel.isBlank() && broadcaster != SportBroadcaster.APPLE_TV_MLS) {
            return@withContext CompetitionBadges()
        }
        val cacheKey = "${sportCategory.name}_${normalizedLabel}_${broadcaster.name}"
        competitionCache[cacheKey]?.let { return@withContext it }

        // 1) Instant verified CDN badges (ESPN dark/light + previously resolved TheSportsDB cache)
        val instant = instantCompetitionBadges(competitionLabel, broadcaster, sportCategory)
        var lightUrl = instant.lightBgUrl
        var darkUrl = instant.darkBgUrl

        // 2) PRIMARY: TheSportsDB `lookupleague.php?id=...` (direct ID fast path) or `all_leagues.php` discovery
        val tsdbSpec = resolveTheSportsDbLeagueSpec(competitionLabel, broadcaster, sportCategory)
        if (tsdbSpec != null && tsdbSpec.leagueId.isNotBlank()) {
            val badge = lookupTheSportsDbLeagueBadgeById(tsdbSpec.leagueId, sportCategory)
            if (badge.isNotBlank()) {
                if (lightUrl.isBlank() || shouldPreferTheSportsDbLeagueLogo(normalizedLabel, sportCategory)) {
                    lightUrl = badge
                }
            }
        }
        if (lightUrl.isBlank() && normalizedLabel.isNotBlank()) {
            val discoveredId = discoverTheSportsDbLeagueId(competitionLabel, sportCategory)
            if (discoveredId.isNotBlank()) {
                val badge = lookupTheSportsDbLeagueBadgeById(discoveredId, sportCategory)
                if (badge.isNotBlank()) {
                    lightUrl = badge
                }
            }
        }

        // 3) SECONDARY FALLBACK: ESPN league metadata logos (especially dark-mode variants for Sky/Network cards)
        val espnSpec = resolveEspnLeagueSpec(competitionLabel, broadcaster, sportCategory)
        if (espnSpec != null) {
            ensureEspnLeagueLoaded(espnSpec)
            competitionCache[espnSpec.slug]?.let { loaded ->
                if (lightUrl.isBlank() && !shouldSuppressEspnLegacyLogo(normalizedLabel)) {
                    lightUrl = loaded.lightBgUrl
                }
                if (darkUrl.isBlank() && !shouldSuppressEspnLegacyLogo(normalizedLabel)) {
                    darkUrl = loaded.darkBgUrl
                }
            }
            if (lightUrl.isBlank() && !shouldSuppressEspnLegacyLogo(normalizedLabel)) {
                lightUrl = espnSpec.directLightLogoUrl
            }
            if (darkUrl.isBlank() && !shouldSuppressEspnLegacyLogo(normalizedLabel)) {
                darkUrl = espnSpec.directDarkLogoUrl
            }
        }

        val resolved = CompetitionBadges(
            lightBgUrl = lightUrl,
            darkBgUrl = darkUrl
        )
        if (resolved.lightBgUrl.isNotBlank() || resolved.darkBgUrl.isNotBlank()) {
            competitionCache[cacheKey] = resolved
            if (normalizedLabel.isNotBlank()) {
                SESSION_RESOLVED_COMPETITION_CACHE["${sportCategory.name}_$normalizedLabel"] = resolved
            }
        }
        resolved
    }

    private fun shouldPreferTheSportsDbLeagueLogo(upperComp: String, sport: SportCategory): Boolean {
        if (sport != SportCategory.FOOTBALL) return true
        return upperComp.contains("SERIE A") ||
            upperComp.contains("SERIE B") ||
            upperComp.contains("SERIE C") ||
            upperComp.contains("COPPA ITALIA") ||
            upperComp.contains("SUPERCOPPA") ||
            upperComp.contains("PRO LEAGUE") ||
            upperComp.contains("EREDIVISIE") ||
            upperComp.contains("EERSTE") ||
            upperComp.contains("KNVB")
    }

    private fun shouldSuppressEspnLegacyLogo(upperComp: String): Boolean {
        // Avoid ESPN's outdated Serie A 12.png logo
        return upperComp.contains("SERIE A") || upperComp.contains("SERIE B") || upperComp.contains("COPPA ITALIA")
    }

    /**
     * Loads ALL matches playing worldwide today for [sport] in 1 single TheSportsDB call
     * (`eventsday.php?d=YYYY-MM-DD&s={strSport}`), indexing BOTH home/away team crests AND
     * official competition badges.
     */
    private suspend fun ensureTheSportsDbDailyEventsLoaded(sport: SportCategory) {
        val tsdbSport = theSportsDbSportParamFor(sport) ?: return
        if (dailyEventsLoaded[sport] == true) return

        val lock = dailyEventsLocks.computeIfAbsent(sport) { Mutex() }
        lock.withLock {
            if (dailyEventsLoaded[sport] == true) return
            val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val encodedSport = URLEncoder.encode(tsdbSport, "UTF-8")
            val url = tsdbUrl("eventsday.php?d=$todayIso&s=$encodedSport")
            val body = executeJsonGet(url, tsdbSemaphore, isTheSportsDb = true) ?: return
            parseTheSportsDbDailyEventsJson(body, sport)
            dailyEventsLoaded[sport] = true
        }
    }

    private suspend fun ensureTheSportsDbLeagueSpecLoaded(spec: TheSportsDbLeagueSpec) {
        val leagueKey = "${spec.sport.name}:${spec.leagueName.lowercase(Locale.ROOT)}"
        if (loadedTsdbLeagues.containsKey(leagueKey)) return

        val lock = tsdbLeagueLocks.computeIfAbsent(leagueKey) { Mutex() }
        lock.withLock {
            if (loadedTsdbLeagues.containsKey(leagueKey)) return
            val leagueBadgeUrl = if (spec.leagueId.isNotBlank()) {
                lookupTheSportsDbLeagueBadgeById(spec.leagueId, spec.sport)
            } else {
                ""
            }
            val encodedLeague = URLEncoder.encode(spec.leagueName, "UTF-8")
            val url = tsdbUrl("search_all_teams.php?l=$encodedLeague")
            val body = executeJsonGet(url, tsdbSemaphore, isTheSportsDb = true)
            if (body != null) {
                val parsedCount = parseTheSportsDbTeamsJson(
                    jsonBody = body,
                    sport = spec.sport,
                    leagueBadgeUrl = leagueBadgeUrl,
                    fallbackLeagueId = spec.leagueId
                )
                if (parsedCount > 0) {
                    loadedTsdbLeagues[leagueKey] = true
                }
            }
        }
    }

    private suspend fun lookupTheSportsDbLeagueBadgeById(
        leagueId: String,
        expectedSport: SportCategory
    ): String {
        val cleanId = leagueId.trim()
        if (cleanId.isBlank()) return ""
        val cacheKey = "${expectedSport.name}:$cleanId"
        tsdbLeagueBadgeByIdCache[cacheKey]?.let { return it }

        val url = tsdbUrl("lookupleague.php?id=${URLEncoder.encode(cleanId, "UTF-8")}")
        val body = executeJsonGet(url, tsdbSemaphore, isTheSportsDb = true) ?: return ""
        val parsed = parseTheSportsDbLeagueBadgeInfo(body, expectedSport)
        val badgeUrl = parsed?.second.orEmpty()
        if (badgeUrl.isNotBlank()) {
            tsdbLeagueBadgeByIdCache[cacheKey] = badgeUrl
        }
        return badgeUrl
    }

    private suspend fun ensureTheSportsDbAllLeaguesLoaded(): List<TheSportsDbAllLeagueRow> {
        allLeaguesDirectory?.let { return it }
        return allLeaguesMutex.withLock {
            allLeaguesDirectory?.let { return@withLock it }
            val body = executeJsonGet(tsdbUrl("all_leagues.php"), tsdbSemaphore, isTheSportsDb = true)
                ?: return@withLock emptyList()
            val parsed = parseTheSportsDbAllLeaguesJson(body)
            if (parsed.isNotEmpty()) {
                allLeaguesDirectory = parsed
            }
            parsed
        }
    }

    private suspend fun discoverTheSportsDbLeagueId(
        competitionLabel: String,
        sport: SportCategory
    ): String {
        val rows = ensureTheSportsDbAllLeaguesLoaded()
        if (rows.isEmpty()) return ""
        val target = normalizeName(competitionLabel)
        if (target.length < 3) return ""

        var bestId = ""
        var bestScore = 0
        for (row in rows) {
            if (!matchesExpectedTheSportsDbSport(row.strSport, sport)) continue
            val names = buildList {
                add(row.strLeague)
                if (row.strLeagueAlternate.isNotBlank()) {
                    addAll(row.strLeagueAlternate.split(',', ';'))
                }
            }
            for (rawName in names) {
                val norm = normalizeName(rawName)
                if (norm.isBlank()) continue
                var score = when {
                    norm == target -> 120
                    norm.contains(target) && target.length >= 4 -> 85
                    target.contains(norm) && norm.length >= 5 -> 75
                    else -> 0
                }
                if (score > 0 && (norm.contains("women") || norm.contains("u19") || norm.contains("u21"))) {
                    if (!target.contains("women") && !target.contains("femminile")) score -= 50
                }
                if (score > bestScore) {
                    bestScore = score
                    bestId = row.idLeague
                }
            }
        }
        return if (bestScore >= 75) bestId else ""
    }

    internal fun parseTheSportsDbAllLeaguesJson(jsonBody: String): List<TheSportsDbAllLeagueRow> {
        val root = runCatching { JSONObject(jsonBody) }.getOrNull() ?: return emptyList()
        val arr = root.optJSONArray("leagues") ?: return emptyList()
        val out = ArrayList<TheSportsDbAllLeagueRow>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("idLeague").trim()
            val name = obj.optString("strLeague").trim()
            val sport = obj.optString("strSport").trim()
            val alt = obj.optString("strLeagueAlternate").trim().takeUnless { it.equals("null", true) }.orEmpty()
            if (id.isNotBlank() && name.isNotBlank() && sport.isNotBlank()) {
                out.add(TheSportsDbAllLeagueRow(id, name, sport, alt))
            }
        }
        return out
    }

    /**
     * Parses TheSportsDB `lookupleague.php?id=...` JSON response with strict `strSport` check.
     * Returns `(idLeague, badgeUrl)` or `null` if sport mismatches or no valid badge exists.
     */
    internal fun parseTheSportsDbLeagueBadgeInfo(
        jsonBody: String,
        expectedSport: SportCategory
    ): Pair<String, String>? {
        val root = runCatching { JSONObject(jsonBody) }.getOrNull() ?: return null
        val leagues = root.optJSONArray("leagues") ?: return null
        if (leagues.length() == 0) return null

        for (i in 0 until leagues.length()) {
            val leagueObj = leagues.optJSONObject(i) ?: continue
            val rawSport = leagueObj.optString("strSport").trim()
            if (rawSport.isNotBlank() && !matchesExpectedTheSportsDbSport(rawSport, expectedSport)) {
                continue
            }
            val id = leagueObj.optString("idLeague").trim()
            val badge = extractValidHttpUrl(
                leagueObj.optString("strBadge"),
                leagueObj.optString("strLogo")
            )
            if (badge.isNotBlank()) {
                return id to badge
            }
        }
        return null
    }

    /**
     * Parses TheSportsDB `eventsday.php?d=YYYY-MM-DD&s={strSport}` JSON response,
     * indexing BOTH home/away team crests (`strHomeTeamBadge`/`strAwayTeamBadge`) AND
     * competition badges (`strLeagueBadge`) with strict `strSport` isolation.
     */
    internal fun parseTheSportsDbDailyEventsJson(
        jsonBody: String,
        expectedSport: SportCategory = SportCategory.FOOTBALL
    ): Int {
        val root = runCatching { JSONObject(jsonBody) }.getOrNull() ?: return 0
        val events = root.optJSONArray("events") ?: return 0
        var count = 0
        for (i in 0 until events.length()) {
            val ev = events.optJSONObject(i) ?: continue
            val rawSport = ev.optString("strSport").trim()
            if (rawSport.isNotBlank() && !matchesExpectedTheSportsDbSport(rawSport, expectedSport)) {
                continue
            }
            val leagueId = ev.optString("idLeague").trim().takeUnless { it.equals("null", true) }.orEmpty()
            val leagueName = ev.optString("strLeague").trim().takeUnless { it.equals("null", true) }.orEmpty()
            val leagueBadge = extractValidHttpUrl(ev.optString("strLeagueBadge"))
            if (leagueBadge.isNotBlank()) {
                if (leagueId.isNotBlank()) {
                    tsdbLeagueBadgeByIdCache["${expectedSport.name}:$leagueId"] = leagueBadge
                }
                if (leagueName.isNotBlank()) {
                    competitionCache["${expectedSport.name}_${leagueName.uppercase(Locale.ROOT)}_OTHER"] =
                        CompetitionBadges(lightBgUrl = leagueBadge)
                }
            }

            val sides = listOf(
                ev.optString("strHomeTeam").trim() to extractValidHttpUrl(ev.optString("strHomeTeamBadge")),
                ev.optString("strAwayTeam").trim() to extractValidHttpUrl(ev.optString("strAwayTeamBadge"))
            )
            for ((name, badge) in sides) {
                if (name.isBlank() || name.equals("null", true) || badge.isBlank()) continue
                indexTeamRecord(
                    IndexedTeamRecord(
                        displayName = name,
                        shortDisplayName = name,
                        location = "",
                        nickname = "",
                        abbreviation = "",
                        badgeUrl = badge,
                        primaryColorArgb = null,
                        secondaryColorArgb = null,
                        sportCategory = expectedSport,
                        leagueId = leagueId,
                        leagueBadgeUrl = leagueBadge
                    ),
                    preferIncomingBadge = true
                )
                count++
            }
        }
        return count
    }

    /**
     * Parses TheSportsDB `search_all_teams.php?l=...` JSON response (`teams` array).
     * Strictly verifies `strSport`, indexes `strBadge` / `strTeamBadge` / `strLogo`, splits
     * `strTeamAlternate`, and extracts `strStadiumThumb` & club colors.
     */
    internal fun parseTheSportsDbTeamsJson(
        jsonBody: String,
        sport: SportCategory = SportCategory.FOOTBALL,
        leagueBadgeUrl: String = "",
        fallbackLeagueId: String = ""
    ): Int {
        val root = runCatching { JSONObject(jsonBody) }.getOrNull() ?: return 0
        val teams = root.optJSONArray("teams") ?: return 0
        var count = 0
        for (i in 0 until teams.length()) {
            val teamObj = teams.optJSONObject(i) ?: continue
            val rawSport = teamObj.optString("strSport").trim()
            if (rawSport.isNotBlank() && !matchesExpectedTheSportsDbSport(rawSport, sport)) {
                continue
            }
            val name = teamObj.optString("strTeam").trim()
            if (name.isBlank() || name.equals("null", ignoreCase = true)) continue
            val badge = extractValidHttpUrl(
                teamObj.optString("strBadge"),
                teamObj.optString("strTeamBadge"),
                teamObj.optString("strLogo")
            )
            if (badge.isBlank()) continue

            val shortName = teamObj.optString("strTeamShort").trim()
                .takeUnless { it.equals("null", true) }.orEmpty()
            val alternates = teamObj.optString("strTeamAlternate").trim()
                .takeUnless { it.equals("null", true) }
                .orEmpty()
                .split(',', ';')
                .map { it.trim() }
                .filter { it.length >= 3 }
            val stadium = extractValidHttpUrl(
                teamObj.optString("strStadiumThumb"),
                teamObj.optString("strFanart1")
            )
            val idLeague = teamObj.optString("idLeague").trim()
                .takeUnless { it.equals("null", true) }
                .orEmpty()
                .ifBlank { fallbackLeagueId }
            val primaryColor = parseHexColorArgb(teamObj.optString("strColour1"))
            val secondaryColor = parseHexColorArgb(teamObj.optString("strColour2"))

            val record = IndexedTeamRecord(
                displayName = name,
                shortDisplayName = name,
                location = "",
                nickname = "",
                abbreviation = shortName,
                alternateNames = alternates,
                badgeUrl = badge,
                stadiumUrl = stadium,
                primaryColorArgb = primaryColor,
                secondaryColorArgb = secondaryColor,
                sportCategory = sport,
                leagueId = idLeague,
                leagueBadgeUrl = leagueBadgeUrl
            )
            indexTeamRecord(record, preferIncomingBadge = true)
            count++
        }
        return count
    }

    /**
     * Parses TheSportsDB `searchteams.php?t=...` JSON response (`teams` array) with strict
     * `strSport` verification, youth/women/reserve filtering, and exact/whole-word name matching.
     */
    internal fun parseTheSportsDbTeamSearchMatch(
        query: String,
        jsonBody: String,
        sport: SportCategory = SportCategory.FOOTBALL
    ): SportTeamArtwork? {
        val root = runCatching { JSONObject(jsonBody) }.getOrNull() ?: return null
        val teams = root.optJSONArray("teams") ?: return null
        if (teams.length() == 0) return null

        val queryKeys = buildLinkedSearchKeys(query, "")
        if (queryKeys.isEmpty()) return null
        val qLower = normalizeName(query)

        var bestTotalScore = Int.MIN_VALUE
        var bestArtwork: SportTeamArtwork? = null
        var bestLeagueId = ""
        var bestAlternates: List<String> = emptyList()

        for (i in 0 until teams.length()) {
            val teamObj = teams.optJSONObject(i) ?: continue
            val rawSport = teamObj.optString("strSport").trim()
            // Strict cross-sport isolation: NEVER accept a team from a different sport!
            if (rawSport.isNotBlank() && !matchesExpectedTheSportsDbSport(rawSport, sport)) {
                continue
            }

            val name = teamObj.optString("strTeam").trim()
            if (name.isBlank() || name.equals("null", ignoreCase = true)) continue
            val badge = extractValidHttpUrl(
                teamObj.optString("strBadge"),
                teamObj.optString("strTeamBadge"),
                teamObj.optString("strLogo")
            )
            if (badge.isBlank()) continue

            val normName = normalizeName(name)
            if (hasUnrequestedSquadQualifier(qLower, normName)) continue

            val alternates = teamObj.optString("strTeamAlternate").trim()
                .takeUnless { it.equals("null", true) }
                .orEmpty()
                .split(',', ';')
                .map { it.trim() }
                .filter { it.length >= 3 }

            val candidateNames = buildList {
                add(normName)
                val stripped = stripClubAffixes(normName)
                if (stripped.length >= 3) add(stripped)
                alternates.forEach { alt ->
                    val normAlt = normalizeName(alt)
                    if (normAlt.length >= 3 && !hasUnrequestedSquadQualifier(qLower, normAlt)) {
                        add(normAlt)
                        val strippedAlt = stripClubAffixes(normAlt)
                        if (strippedAlt.length >= 3) add(strippedAlt)
                    }
                }
            }

            var bestNameScore = 0
            for (qKey in queryKeys) {
                for (cName in candidateNames) {
                    val s = strictTeamNameMatchScore(qKey, cName)
                    if (s > bestNameScore) bestNameScore = s
                }
            }

            // Zero-random-logo guarantee: reject any club whose name does not strictly match
            if (bestNameScore < STRICT_MATCH_MIN_SCORE) continue

            val stadium = extractValidHttpUrl(
                teamObj.optString("strStadiumThumb"),
                teamObj.optString("strFanart1")
            )
            val idLeague = teamObj.optString("idLeague").trim()
                .takeUnless { it.equals("null", true) }.orEmpty()
            val primaryColor = parseHexColorArgb(teamObj.optString("strColour1"))
            val secondaryColor = parseHexColorArgb(teamObj.optString("strColour2"))

            var totalScore = bestNameScore
            if (stadium.isNotBlank()) totalScore += 6
            if (idLeague.isNotBlank()) totalScore += 4

            if (totalScore > bestTotalScore) {
                bestTotalScore = totalScore
                bestLeagueId = idLeague
                bestAlternates = alternates
                bestArtwork = SportTeamArtwork(
                    query = query,
                    badgeUrl = badge,
                    stadiumUrl = stadium,
                    teamName = name.ifBlank { query },
                    primaryColorArgb = primaryColor,
                    secondaryColorArgb = secondaryColor
                )
            }
        }

        // Cache valid matched team into the sport index for immediate reuse by other cards
        bestArtwork?.let { art ->
            indexTeamRecord(
                IndexedTeamRecord(
                    displayName = art.teamName,
                    shortDisplayName = art.teamName,
                    location = "",
                    nickname = "",
                    abbreviation = "",
                    alternateNames = (bestAlternates + query).distinct(),
                    badgeUrl = art.badgeUrl,
                    stadiumUrl = art.stadiumUrl,
                    primaryColorArgb = art.primaryColorArgb,
                    secondaryColorArgb = art.secondaryColorArgb,
                    sportCategory = sport,
                    leagueId = bestLeagueId
                ),
                preferIncomingBadge = true
            )
        }

        return bestArtwork
    }

    private suspend fun fetchTeamArtworkFromTheSportsDb(
        normalized: String,
        rawTeamName: String = "",
        sportCategory: SportCategory = SportCategory.FOOTBALL
    ): SportTeamArtwork? {
        if (theSportsDbSportParamFor(sportCategory) == null) return null
        val candidates = buildTeamQueryCandidates(normalized, rawTeamName)
        for (candidate in candidates) {
            if (candidate.length < 3) continue
            val encoded = URLEncoder.encode(candidate, "UTF-8")
            val url = tsdbUrl("searchteams.php?t=$encoded")
            val body = executeJsonGet(url, tsdbSemaphore, isTheSportsDb = true) ?: continue
            val parsed = parseTheSportsDbTeamSearchMatch(normalized, body, sportCategory)
                ?: parseTheSportsDbTeamSearchMatch(candidate, body, sportCategory)
            if (parsed != null) return parsed
        }
        return null
    }

    private suspend fun ensureGlobalSoccerScoreboardLoaded() {
        if (globalScoreboardLoaded) return
        globalScoreboardMutex.withLock {
            if (globalScoreboardLoaded) return
            val url = "https://site.api.espn.com/apis/site/v2/sports/soccer/all/scoreboard"
            val body = executeJsonGet(url, espnSemaphore)
            if (body != null) {
                parseEspnScoreboardJson(body)
                globalScoreboardLoaded = true
            }
        }
    }

    private suspend fun ensureEspnLeagueLoaded(spec: EspnLeagueSpec) {
        if (loadedEspnLeagues.containsKey(spec.slug)) return
        val lock = leagueLocks.computeIfAbsent(spec.slug) { Mutex() }
        lock.withLock {
            if (loadedEspnLeagues.containsKey(spec.slug)) return
            coroutineScope {
                val teamsDeferred = async(Dispatchers.IO) {
                    val teamsUrl = "https://site.api.espn.com/apis/site/v2/sports/${spec.sportPath}/${spec.slug}/teams?limit=100"
                    executeJsonGet(teamsUrl, espnSemaphore)
                }
                val scoreboardDeferred = async(Dispatchers.IO) {
                    val sbUrl = "https://site.api.espn.com/apis/site/v2/sports/${spec.sportPath}/${spec.slug}/scoreboard"
                    executeJsonGet(sbUrl, espnSemaphore)
                }
                val teamsBody = teamsDeferred.await()
                val sbBody = scoreboardDeferred.await()

                val fallbackLeagueLight = espnSlugOfficialLeagueLogo(spec.slug).ifBlank { spec.directLightLogoUrl }
                val fallbackLeagueDark = spec.directDarkLogoUrl

                var teamsLoadedCount = 0
                if (teamsBody != null) {
                    teamsLoadedCount = parseEspnTeamsJson(
                        leagueSlug = spec.slug,
                        jsonBody = teamsBody,
                        sportCategory = spec.sportCategory,
                        fallbackLeagueLightUrl = fallbackLeagueLight,
                        fallbackLeagueDarkUrl = fallbackLeagueDark
                    )
                }
                if (sbBody != null) {
                    parseEspnScoreboardJson(
                        jsonBody = sbBody,
                        fallbackSlug = spec.slug,
                        sportCategory = spec.sportCategory
                    )
                }
                if (teamsLoadedCount > 0) {
                    loadedEspnLeagues[spec.slug] = true
                }
            }
        }
    }

    internal fun parseEspnTeamsJson(
        leagueSlug: String,
        jsonBody: String,
        sportCategory: SportCategory = SportCategory.FOOTBALL,
        fallbackLeagueLightUrl: String = "",
        fallbackLeagueDarkUrl: String = ""
    ): Int {
        val root = runCatching { JSONObject(jsonBody) }.getOrNull() ?: return 0
        val sports = root.optJSONArray("sports") ?: return 0
        var count = 0
        for (s in 0 until sports.length()) {
            val leagues = sports.optJSONObject(s)?.optJSONArray("leagues") ?: continue
            for (l in 0 until leagues.length()) {
                val leagueObj = leagues.optJSONObject(l) ?: continue
                val resolvedSlug = leagueObj.optString("slug").ifBlank { leagueSlug }
                val parsedBadges = extractEspnLogos(leagueObj.optJSONArray("logos"))
                if (parsedBadges != null) {
                    competitionCache[resolvedSlug] = parsedBadges
                    if (leagueSlug.isNotBlank()) competitionCache[leagueSlug] = parsedBadges
                }
                val leagueLight = fallbackLeagueLightUrl.ifBlank { parsedBadges?.lightBgUrl.orEmpty() }
                val leagueDark = fallbackLeagueDarkUrl.ifBlank { parsedBadges?.darkBgUrl.orEmpty() }
                val teams = leagueObj.optJSONArray("teams") ?: continue
                for (t in 0 until teams.length()) {
                    val wrapper = teams.optJSONObject(t) ?: continue
                    val teamObj = wrapper.optJSONObject("team") ?: wrapper
                    val record = parseEspnTeamObject(
                        teamObj = teamObj,
                        sportCategory = sportCategory,
                        leagueLightUrl = leagueLight,
                        leagueDarkUrl = leagueDark
                    ) ?: continue
                    indexTeamRecord(record, preferIncomingBadge = false)
                    count++
                }
            }
        }
        return count
    }

    internal fun parseEspnScoreboardJson(
        jsonBody: String,
        fallbackSlug: String = "",
        sportCategory: SportCategory = SportCategory.FOOTBALL
    ): Boolean {
        val root = runCatching { JSONObject(jsonBody) }.getOrNull() ?: return false
        var parsedAny = false
        var leagueLight = espnSlugOfficialLeagueLogo(fallbackSlug)
        var leagueDark = ""

        val leagues = root.optJSONArray("leagues")
        if (leagues != null) {
            for (i in 0 until leagues.length()) {
                val leagueObj = leagues.optJSONObject(i) ?: continue
                val slug = leagueObj.optString("slug").ifBlank { fallbackSlug }
                val badges = extractEspnLogos(leagueObj.optJSONArray("logos"))
                if (badges != null && slug.isNotBlank()) {
                    competitionCache[slug] = badges
                    if (fallbackSlug.isNotBlank()) competitionCache[fallbackSlug] = badges
                    if (leagueLight.isBlank()) leagueLight = badges.lightBgUrl
                    if (leagueDark.isBlank()) leagueDark = badges.darkBgUrl
                    parsedAny = true
                }
            }
        }

        val events = root.optJSONArray("events")
        if (events != null) {
            for (e in 0 until events.length()) {
                val event = events.optJSONObject(e) ?: continue
                val competitions = event.optJSONArray("competitions") ?: continue
                for (c in 0 until competitions.length()) {
                    val comp = competitions.optJSONObject(c) ?: continue
                    val competitors = comp.optJSONArray("competitors") ?: continue
                    for (k in 0 until competitors.length()) {
                        val teamObj = competitors.optJSONObject(k)?.optJSONObject("team") ?: continue
                        val record = parseEspnTeamObject(
                            teamObj = teamObj,
                            sportCategory = sportCategory,
                            leagueLightUrl = leagueLight,
                            leagueDarkUrl = leagueDark
                        ) ?: continue
                        indexTeamRecord(record, preferIncomingBadge = false)
                        parsedAny = true
                    }
                }
            }
        }
        return parsedAny
    }

    private fun parseEspnTeamObject(
        teamObj: JSONObject,
        sportCategory: SportCategory = SportCategory.FOOTBALL,
        leagueLightUrl: String = "",
        leagueDarkUrl: String = ""
    ): IndexedTeamRecord? {
        val displayName = teamObj.optString("displayName").trim()
        val shortDisplayName = teamObj.optString("shortDisplayName").trim()
        val location = teamObj.optString("location").trim()
        val nickname = teamObj.optString("name").trim()
        val abbreviation = teamObj.optString("abbreviation").trim()

        val directLogo = teamObj.optString("logo")
            .trim()
            .takeIf { it.startsWith("http", ignoreCase = true) }
        val logosBadge = extractEspnLogos(teamObj.optJSONArray("logos"))?.lightBgUrl
        val badgeUrl = logosBadge?.ifBlank { directLogo.orEmpty() } ?: directLogo.orEmpty()
        if (badgeUrl.isBlank()) return null

        val primaryColor = parseHexColorArgb(teamObj.optString("color"))
        val secondaryColor = parseHexColorArgb(teamObj.optString("alternateColor"))

        return IndexedTeamRecord(
            displayName = displayName.ifBlank { shortDisplayName },
            shortDisplayName = shortDisplayName,
            location = location,
            nickname = nickname,
            abbreviation = abbreviation,
            badgeUrl = badgeUrl,
            primaryColorArgb = primaryColor,
            secondaryColorArgb = secondaryColor,
            sportCategory = sportCategory,
            leagueBadgeUrl = leagueLightUrl,
            leagueDarkBadgeUrl = leagueDarkUrl
        )
    }

    private fun extractEspnLogos(logos: JSONArray?): CompetitionBadges? {
        if (logos == null || logos.length() == 0) return null
        var defaultUrl = ""
        var darkUrl = ""
        var firstUrl = ""

        for (i in 0 until logos.length()) {
            val logoObj = logos.optJSONObject(i) ?: continue
            val href = logoObj.optString("href").trim()
            if (!href.startsWith("http", ignoreCase = true)) continue
            if (firstUrl.isBlank()) firstUrl = href

            val relArray = logoObj.optJSONArray("rel")
            val rels = buildSet {
                if (relArray != null) {
                    for (r in 0 until relArray.length()) {
                        add(relArray.optString(r).lowercase(Locale.ROOT))
                    }
                }
            }
            val isDark = "dark" in rels || href.contains("-dark/", ignoreCase = true)
            val isDefault = "default" in rels && !isDark
            val isFull = "full" in rels

            if (isDark && (darkUrl.isBlank() || isFull)) {
                darkUrl = href
            } else if ((isDefault || !isDark) && (defaultUrl.isBlank() || isFull)) {
                defaultUrl = href
            }
        }

        val light = defaultUrl.ifBlank { firstUrl }
        if (light.isBlank() && darkUrl.isBlank()) return null
        return CompetitionBadges(
            lightBgUrl = light.ifBlank { darkUrl },
            darkBgUrl = darkUrl
        )
    }

    private fun indexTeamRecord(record: IndexedTeamRecord, preferIncomingBadge: Boolean) {
        val index = indexFor(record.sportCategory)
        val canonicalKey = normalizeName(record.displayName)
        val merged = if (canonicalKey.isNotBlank()) {
            val existing = index.allIndexedTeams[canonicalKey]
            if (existing != null) {
                existing.copy(
                    badgeUrl = if (preferIncomingBadge && record.badgeUrl.isNotBlank()) {
                        record.badgeUrl
                    } else {
                        existing.badgeUrl.ifBlank { record.badgeUrl }
                    },
                    stadiumUrl = existing.stadiumUrl.ifBlank { record.stadiumUrl },
                    primaryColorArgb = existing.primaryColorArgb ?: record.primaryColorArgb,
                    secondaryColorArgb = existing.secondaryColorArgb ?: record.secondaryColorArgb,
                    alternateNames = (existing.alternateNames + record.alternateNames).distinct(),
                    leagueId = existing.leagueId.ifBlank { record.leagueId },
                    leagueBadgeUrl = existing.leagueBadgeUrl.ifBlank { record.leagueBadgeUrl },
                    leagueDarkBadgeUrl = existing.leagueDarkBadgeUrl.ifBlank { record.leagueDarkBadgeUrl }
                )
            } else {
                record
            }.also { index.allIndexedTeams[canonicalKey] = it }
        } else {
            record
        }
        merged.searchKeys.forEach { key ->
            val current = index.teamsByKey[key]
            if (current == null) {
                index.teamsByKey[key] = merged
            } else if (preferIncomingBadge && merged.badgeUrl.isNotBlank() && current.badgeUrl != merged.badgeUrl) {
                index.teamsByKey[key] = merged.copy(
                    primaryColorArgb = merged.primaryColorArgb ?: current.primaryColorArgb,
                    secondaryColorArgb = merged.secondaryColorArgb ?: current.secondaryColorArgb,
                    leagueId = merged.leagueId.ifBlank { current.leagueId },
                    leagueBadgeUrl = merged.leagueBadgeUrl.ifBlank { current.leagueBadgeUrl },
                    leagueDarkBadgeUrl = merged.leagueDarkBadgeUrl.ifBlank { current.leagueDarkBadgeUrl }
                )
            } else if (current.stadiumUrl.isBlank() && merged.stadiumUrl.isNotBlank()) {
                index.teamsByKey[key] = current.copy(
                    stadiumUrl = merged.stadiumUrl,
                    primaryColorArgb = current.primaryColorArgb ?: merged.primaryColorArgb,
                    secondaryColorArgb = current.secondaryColorArgb ?: merged.secondaryColorArgb,
                    leagueId = current.leagueId.ifBlank { merged.leagueId },
                    leagueBadgeUrl = current.leagueBadgeUrl.ifBlank { merged.leagueBadgeUrl },
                    leagueDarkBadgeUrl = current.leagueDarkBadgeUrl.ifBlank { merged.leagueDarkBadgeUrl }
                )
            }
        }
    }

    internal fun findInTeamIndex(
        teamQuery: String,
        rawTeamName: String = "",
        sportCategory: SportCategory = SportCategory.FOOTBALL
    ): IndexedTeamRecord? {
        val index = indexFor(sportCategory)
        val queryCandidates = buildLinkedSearchKeys(teamQuery, rawTeamName)
        for (key in queryCandidates) {
            index.teamsByKey[key]?.let { return it }
        }

        // Strict whole-word token match across loaded TheSportsDB + ESPN teams.
        // NEVER allows partial substring `.contains()` matching, preventing random crests.
        var bestRecord: IndexedTeamRecord? = null
        var bestScore = 0
        for (record in index.allIndexedTeams.values) {
            for (cand in queryCandidates) {
                if (cand.length < 3 || cand in GENERIC_AMBIGUOUS_TOKENS) continue
                for (teamKey in record.searchKeys) {
                    val score = strictTeamNameMatchScore(cand, teamKey)
                    if (score > bestScore) {
                        bestScore = score
                        bestRecord = record
                    }
                }
            }
        }
        return if (bestScore >= STRICT_MATCH_MIN_SCORE) bestRecord else null
    }

    private fun buildLinkedSearchKeys(teamQuery: String, rawTeamName: String): List<String> {
        val keys = LinkedHashSet<String>()
        val inputs = listOf(teamQuery, rawTeamName).filter { it.isNotBlank() }
        for (input in inputs) {
            val norm = normalizeName(input)
            if (norm.length >= 2) {
                if (norm !in GENERIC_AMBIGUOUS_TOKENS) keys += norm
                TEAM_SEARCH_FALLBACKS[norm]?.forEach { keys += normalizeName(it) }
                val stripped = stripClubAffixes(norm)
                if (stripped.length >= 3) {
                    if (stripped !in GENERIC_AMBIGUOUS_TOKENS) keys += stripped
                    TEAM_SEARCH_FALLBACKS[stripped]?.forEach { keys += normalizeName(it) }
                }
            }
        }
        return keys.toList()
    }

    private fun IndexedTeamRecord.toSportTeamArtwork(query: String): SportTeamArtwork = SportTeamArtwork(
        query = query,
        badgeUrl = badgeUrl,
        stadiumUrl = stadiumUrl,
        teamName = displayName.ifBlank { query },
        primaryColorArgb = primaryColorArgb,
        secondaryColorArgb = secondaryColorArgb,
        leagueBadgeUrl = leagueBadgeUrl,
        leagueDarkBadgeUrl = leagueDarkBadgeUrl
    )

    private suspend fun executeJsonGet(
        url: String,
        semaphore: Semaphore,
        isTheSportsDb: Boolean = false
    ): String? {
        if (isTheSportsDb && System.currentTimeMillis() < tsdbCooldownUntilMs) {
            return null
        }
        return semaphore.withPermit {
            if (isTheSportsDb && System.currentTimeMillis() < tsdbCooldownUntilMs) {
                return@withPermit null
            }
            runCatching {
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("User-Agent", "Mozilla/5.0 (Android; Mobile) AetherPlayer/2.2")
                    .get()
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (response.code == 429 && isTheSportsDb) {
                        tsdbCooldownUntilMs = System.currentTimeMillis() + 30_000L
                        return@runCatching null
                    }
                    if (!response.isSuccessful) return@runCatching null
                    response.body?.string()?.takeIf { it.isNotBlank() }
                }
            }.getOrNull()
        }
    }

    private fun companionEspnLeagueFor(slug: String?): EspnLeagueSpec? = when (slug) {
        "eng.1" -> EspnLeagueSpec("soccer", "eng.2")
        "eng.2" -> EspnLeagueSpec("soccer", "eng.1")
        "ita.1" -> EspnLeagueSpec("soccer", "ita.2")
        "ita.2" -> EspnLeagueSpec("soccer", "ita.1")
        "esp.1" -> EspnLeagueSpec("soccer", "esp.2")
        "esp.2" -> EspnLeagueSpec("soccer", "esp.1")
        "ger.1" -> EspnLeagueSpec("soccer", "ger.2")
        "ger.2" -> EspnLeagueSpec("soccer", "ger.1")
        "fra.1" -> EspnLeagueSpec("soccer", "fra.2")
        "fra.2" -> EspnLeagueSpec("soccer", "fra.1")
        else -> null
    }

    private fun companionTheSportsDbLeagueFor(spec: TheSportsDbLeagueSpec?): TheSportsDbLeagueSpec? {
        if (spec == null || spec.sport != SportCategory.FOOTBALL) return null
        return when (spec.leagueId) {
            "4332" -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4394", "Italian Serie B")
            "4394" -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4332", "Italian Serie A")
            "4328" -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4329", "English League Championship")
            "4329" -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4328", "English Premier League")
            "4335" -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4400", "Spanish La Liga 2")
            "4400" -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4335", "Spanish La Liga")
            "4331" -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4399", "German 2. Bundesliga")
            "4399" -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4331", "German Bundesliga")
            "4334" -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4401", "French Ligue 2")
            "4401" -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4334", "French Ligue 1")
            else -> null
        }
    }

    private fun espnFallbackLeaguesFor(sportCategory: SportCategory): List<EspnLeagueSpec> = when (sportCategory) {
        SportCategory.BASKETBALL -> listOf(
            EspnLeagueSpec("basketball", "nba", SportCategory.BASKETBALL),
            EspnLeagueSpec("basketball", "wnba", SportCategory.BASKETBALL)
        )
        SportCategory.AMERICAN_FOOTBALL -> listOf(
            EspnLeagueSpec("football", "nfl", SportCategory.AMERICAN_FOOTBALL)
        )
        SportCategory.HOCKEY -> listOf(
            EspnLeagueSpec("hockey", "nhl", SportCategory.HOCKEY)
        )
        SportCategory.BASEBALL -> listOf(
            EspnLeagueSpec("baseball", "mlb", SportCategory.BASEBALL)
        )
        SportCategory.FOOTBALL -> CORE_FALLBACK_ESPN_SOCCER_LEAGUES
        else -> emptyList()
    }

    internal fun resolveTheSportsDbLeagueSpec(
        competitionLabel: String,
        broadcaster: SportBroadcaster = SportBroadcaster.OTHER,
        sportCategory: SportCategory = SportCategory.FOOTBALL
    ): TheSportsDbLeagueSpec? {
        val upper = competitionLabel.trim().uppercase(Locale.ROOT)
        return when (sportCategory) {
            SportCategory.BASKETBALL -> when {
                upper.contains("WNBA") -> TheSportsDbLeagueSpec(SportCategory.BASKETBALL, "4516", "WNBA")
                upper.contains("NBA") -> TheSportsDbLeagueSpec(SportCategory.BASKETBALL, "4387", "NBA")
                upper.contains("EUROLEGA") || upper.contains("EUROLEAGUE") ->
                    TheSportsDbLeagueSpec(SportCategory.BASKETBALL, "4546", "Euroleague Basketball")
                upper.contains("EUROCUP") ->
                    TheSportsDbLeagueSpec(SportCategory.BASKETBALL, "4547", "EuroCup Basketball")
                upper.contains("LBA") || upper.contains("SERIE A") ->
                    TheSportsDbLeagueSpec(SportCategory.BASKETBALL, "4433", "Italian Lega Basket Serie A")
                upper.contains("ACB") || upper.contains("ENDESA") ->
                    TheSportsDbLeagueSpec(SportCategory.BASKETBALL, "4408", "Spanish Liga ACB")
                else -> null
            }
            SportCategory.VOLLEYBALL -> when {
                upper.contains("CEV") -> TheSportsDbLeagueSpec(SportCategory.VOLLEYBALL, "", "CEV Champions League")
                upper.contains("SUPERLEGA") || upper.contains("SERIE A") ->
                    TheSportsDbLeagueSpec(SportCategory.VOLLEYBALL, "", "Italian Volleyball League")
                else -> null
            }
            SportCategory.RUGBY -> when {
                upper.contains("6 NAZIONI") || upper.contains("SIX NATIONS") ->
                    TheSportsDbLeagueSpec(SportCategory.RUGBY, "4714", "Six Nations Championship")
                upper.contains("URC") || upper.contains("UNITED RUGBY") ->
                    TheSportsDbLeagueSpec(SportCategory.RUGBY, "4446", "United Rugby Championship")
                upper.contains("TOP 14") ->
                    TheSportsDbLeagueSpec(SportCategory.RUGBY, "4430", "French Top 14")
                upper.contains("PREMIERSHIP") ->
                    TheSportsDbLeagueSpec(SportCategory.RUGBY, "4414", "English Premiership Rugby")
                upper.contains("RUGBY CHAMPIONS") || upper.contains("INVESTEC") ->
                    TheSportsDbLeagueSpec(SportCategory.RUGBY, "4550", "European Rugby Champions Cup")
                else -> null
            }
            SportCategory.HOCKEY -> if (upper.contains("NHL")) {
                TheSportsDbLeagueSpec(SportCategory.HOCKEY, "4380", "NHL")
            } else null
            SportCategory.AMERICAN_FOOTBALL -> if (upper.contains("NFL")) {
                TheSportsDbLeagueSpec(SportCategory.AMERICAN_FOOTBALL, "4391", "NFL")
            } else null
            SportCategory.BASEBALL -> if (upper.contains("MLB")) {
                TheSportsDbLeagueSpec(SportCategory.BASEBALL, "4424", "MLB")
            } else null
            SportCategory.HANDBALL -> if (upper.contains("HANDBALL") || upper.contains("EHF")) {
                TheSportsDbLeagueSpec(SportCategory.HANDBALL, "4973", "EHF Champions League")
            } else null
            SportCategory.MOTORSPORT -> when {
                upper == "F1" || upper.contains("FORMULA 1") ->
                    TheSportsDbLeagueSpec(SportCategory.MOTORSPORT, "4370", "Formula 1")
                upper.contains("MOTOGP") ->
                    TheSportsDbLeagueSpec(SportCategory.MOTORSPORT, "4407", "MotoGP")
                upper.contains("SBK") || upper.contains("SUPERBIKE") ->
                    TheSportsDbLeagueSpec(SportCategory.MOTORSPORT, "4486", "Superbike World Championship")
                else -> null
            }
            SportCategory.TENNIS -> when {
                upper.contains("ATP") -> TheSportsDbLeagueSpec(SportCategory.TENNIS, "4464", "ATP World Tour")
                upper.contains("WTA") -> TheSportsDbLeagueSpec(SportCategory.TENNIS, "4517", "WTA Tour")
                else -> null
            }
            SportCategory.COMBAT -> if (upper.contains("UFC") || upper.contains("MMA")) {
                TheSportsDbLeagueSpec(SportCategory.COMBAT, "4443", "UFC")
            } else null
            SportCategory.FOOTBALL -> when {
                upper.contains("SERIE A") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4332", "Italian Serie A")
                upper.contains("SERIE B") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4394", "Italian Serie B")
                upper.contains("COPPA ITALIA") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4506", "Coppa Italia")
                upper.contains("SERIE C") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4621", "Italian Serie C")
                upper.contains("PREMIER") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4328", "English Premier League")
                upper.contains("CHAMPIONSHIP") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4329", "English League Championship")
                upper.contains("FA CUP") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4482", "FA Cup")
                upper.contains("CARABAO") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4570", "EFL Cup")
                upper.contains("CHAMPIONS") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4480", "UEFA Champions League")
                upper.contains("EUROPA") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4481", "UEFA Europa League")
                upper.contains("CONFERENCE") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "5071", "UEFA Europa Conference League")
                upper.contains("LALIGA 2") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4400", "Spanish La Liga 2")
                upper.contains("LALIGA") || upper.contains("LA LIGA") ->
                    TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4335", "Spanish La Liga")
                upper.contains("COPA DEL REY") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4483", "Copa del Rey")
                upper.contains("2. BUNDESLIGA") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4399", "German 2. Bundesliga")
                upper.contains("AUSTRIAN BUNDESLIGA") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4621", "Austrian Football Bundesliga")
                upper.contains("BUNDESLIGA") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4331", "German Bundesliga")
                upper.contains("DFB POKAL") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4488", "DFB-Pokal")
                upper.contains("LIGUE 2") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4401", "French Ligue 2")
                upper.contains("LIGUE 1") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4334", "French Ligue 1")
                upper.contains("COUPE DE FRANCE") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4484", "Coupe de France")
                upper.contains("EREDIVISIE") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4337", "Dutch Eredivisie")
                upper.contains("EERSTE DIVISIE") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4639", "Dutch Eerste Divisie")
                upper.contains("PRO LEAGUE") || upper.contains("CHALLENGER PRO") ->
                    TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4338", "Belgian Pro League")
                upper.contains("SCOTTISH") || upper.contains("SPFL") ->
                    TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4330", "Scottish Premier League")
                upper.contains("PORTUGAL") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4344", "Portuguese Primeira Liga")
                upper.contains("SUPER LIG") || upper.contains("SÜPER") ->
                    TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4339", "Turkish Super Lig")
                upper.contains("SWISS SUPER") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4675", "Swiss Super League")
                upper.contains("SUPER LEAGUE") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4336", "Greek Superleague Greece")
                upper.contains("BRASILEIRAO") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4351", "Brazilian Serie A")
                upper.contains("ARGENTINA") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4406", "Argentinian Primera Division")
                upper.contains("LIGA MX") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4350", "Mexican Primera League")
                upper.contains("MLS") || broadcaster == SportBroadcaster.APPLE_TV_MLS ->
                    TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4346", "American Major League Soccer")
                upper.contains("SAUDI") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4668", "Saudi-Arabian Pro League")
                upper.contains("LIBERTADORES") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4724", "Copa Libertadores")
                upper.contains("SUDAMERICANA") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4725", "Copa Sudamericana")
                upper.contains("NATIONS LEAGUE") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4490", "UEFA Nations League")
                upper.contains("MONDIALI") -> TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4429", "FIFA World Cup")
                upper == "EURO" || upper.startsWith("EURO ") || upper.contains("UEFA EURO") ->
                    TheSportsDbLeagueSpec(SportCategory.FOOTBALL, "4502", "UEFA European Championships")
                else -> null
            }
            SportCategory.OTHER -> null
        }
    }

    internal fun resolveEspnLeagueSpec(
        competitionLabel: String,
        broadcaster: SportBroadcaster = SportBroadcaster.OTHER,
        sportCategory: SportCategory = SportCategory.FOOTBALL
    ): EspnLeagueSpec? {
        val upper = competitionLabel.uppercase(Locale.ROOT)
        return when (sportCategory) {
            SportCategory.BASKETBALL -> when {
                upper.contains("WNBA") -> EspnLeagueSpec(
                    sportPath = "basketball",
                    slug = "wnba",
                    sportCategory = SportCategory.BASKETBALL,
                    directLightLogoUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/wnba.png",
                    directDarkLogoUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/wnba.png"
                )
                upper.contains("NBA") -> EspnLeagueSpec(
                    sportPath = "basketball",
                    slug = "nba",
                    sportCategory = SportCategory.BASKETBALL,
                    directLightLogoUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/nba.png",
                    directDarkLogoUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/nba.png"
                )
                else -> null
            }
            SportCategory.AMERICAN_FOOTBALL -> if (upper.contains("NFL")) {
                EspnLeagueSpec(
                    sportPath = "football",
                    slug = "nfl",
                    sportCategory = SportCategory.AMERICAN_FOOTBALL,
                    directLightLogoUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/nfl.png",
                    directDarkLogoUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/nfl.png"
                )
            } else null
            SportCategory.HOCKEY -> if (upper.contains("NHL")) {
                EspnLeagueSpec(
                    sportPath = "hockey",
                    slug = "nhl",
                    sportCategory = SportCategory.HOCKEY,
                    directLightLogoUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/nhl.png",
                    directDarkLogoUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/nhl.png"
                )
            } else null
            SportCategory.BASEBALL -> if (upper.contains("MLB")) {
                EspnLeagueSpec(
                    sportPath = "baseball",
                    slug = "mlb",
                    sportCategory = SportCategory.BASEBALL,
                    directLightLogoUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/mlb.png",
                    directDarkLogoUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/mlb.png"
                )
            } else null
            SportCategory.FOOTBALL -> when {
                upper.contains("SERIE A") -> EspnLeagueSpec("soccer", "ita.1")
                upper.contains("SERIE B") -> EspnLeagueSpec("soccer", "ita.2")
                upper.contains("COPPA ITALIA") -> EspnLeagueSpec("soccer", "ita.coppa_italia")
                upper.contains("PREMIER") -> EspnLeagueSpec(
                    sportPath = "soccer",
                    slug = "eng.1",
                    directLightLogoUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500/23.png",
                    directDarkLogoUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500-dark/23.png"
                )
                upper.contains("CHAMPIONSHIP") -> EspnLeagueSpec("soccer", "eng.2")
                upper.contains("FA CUP") -> EspnLeagueSpec("soccer", "eng.fa")
                upper.contains("CARABAO") -> EspnLeagueSpec("soccer", "eng.league_cup")
                upper.contains("CHAMPIONS") -> EspnLeagueSpec(
                    sportPath = "soccer",
                    slug = "uefa.champions",
                    directLightLogoUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500/2.png",
                    directDarkLogoUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500-dark/2.png"
                )
                upper.contains("EUROPA") -> EspnLeagueSpec("soccer", "uefa.europa")
                upper.contains("CONFERENCE") -> EspnLeagueSpec("soccer", "uefa.europa.conf")
                upper.contains("LALIGA 2") -> EspnLeagueSpec("soccer", "esp.2")
                upper.contains("LALIGA") || upper.contains("LA LIGA") -> EspnLeagueSpec(
                    sportPath = "soccer",
                    slug = "esp.1",
                    directLightLogoUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500/15.png",
                    directDarkLogoUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500-dark/15.png"
                )
                upper.contains("COPA DEL REY") -> EspnLeagueSpec("soccer", "esp.copa_del_rey")
                upper.contains("2. BUNDESLIGA") -> EspnLeagueSpec("soccer", "ger.2")
                upper.contains("AUSTRIAN BUNDESLIGA") -> EspnLeagueSpec("soccer", "aut.1")
                upper.contains("BUNDESLIGA") -> EspnLeagueSpec(
                    sportPath = "soccer",
                    slug = "ger.1",
                    directLightLogoUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500/10.png",
                    directDarkLogoUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500-dark/10.png"
                )
                upper.contains("DFB POKAL") -> EspnLeagueSpec("soccer", "ger.dfb_pokal")
                upper.contains("LIGUE 2") -> EspnLeagueSpec("soccer", "fra.2")
                upper.contains("LIGUE 1") -> EspnLeagueSpec(
                    sportPath = "soccer",
                    slug = "fra.1",
                    directLightLogoUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500/9.png",
                    directDarkLogoUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500-dark/9.png"
                )
                upper.contains("EREDIVISIE") -> EspnLeagueSpec("soccer", "ned.1")
                upper.contains("SCOTTISH") || upper.contains("SPFL") -> EspnLeagueSpec("soccer", "sco.1")
                upper.contains("PORTUGAL") -> EspnLeagueSpec("soccer", "por.1")
                upper.contains("PRO LEAGUE") || upper.contains("CHALLENGER PRO") -> EspnLeagueSpec("soccer", "bel.1")
                upper.contains("SUPER LIG") || upper.contains("SÜPER") -> EspnLeagueSpec("soccer", "tur.1")
                upper.contains("SWISS SUPER") -> EspnLeagueSpec("soccer", "sui.1")
                upper.contains("SUPER LEAGUE") -> EspnLeagueSpec("soccer", "gre.1")
                upper.contains("BRASILEIRAO") -> EspnLeagueSpec("soccer", "bra.1")
                upper.contains("ARGENTINA") -> EspnLeagueSpec("soccer", "arg.1")
                upper.contains("LIGA MX") -> EspnLeagueSpec("soccer", "mex.1")
                upper.contains("MLS") || broadcaster == SportBroadcaster.APPLE_TV_MLS -> EspnLeagueSpec(
                    sportPath = "soccer",
                    slug = "usa.1",
                    directLightLogoUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500/19.png",
                    directDarkLogoUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500-dark/19.png"
                )
                upper.contains("SAUDI") -> EspnLeagueSpec("soccer", "ksa.1")
                upper.contains("LIBERTADORES") -> EspnLeagueSpec("soccer", "conmebol.libertadores")
                upper.contains("SUDAMERICANA") -> EspnLeagueSpec("soccer", "conmebol.sudamericana")
                upper.contains("NATIONS LEAGUE") -> EspnLeagueSpec("soccer", "uefa.nations")
                else -> null
            }
            else -> null
        }
    }

    internal fun buildTeamQueryCandidates(query: String, rawTeamName: String = ""): List<String> {
        val trimmed = query.trim()
        val lower = normalizeName(trimmed)
        val candidates = LinkedHashSet<String>()
        candidates += trimmed

        TEAM_SEARCH_FALLBACKS[lower]?.forEach { candidates += it }
        if (rawTeamName.isNotBlank() && !rawTeamName.equals(trimmed, ignoreCase = true)) {
            candidates += rawTeamName.trim()
        }

        val stripped = stripClubAffixes(trimmed)
        if (stripped.length >= 3 && !stripped.equals(trimmed, ignoreCase = true)) {
            candidates += stripped
        }

        return candidates.toList().take(3)
    }

    private fun extractValidHttpUrl(vararg candidates: String?): String {
        for (raw in candidates) {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                return trimmed
            }
        }
        return ""
    }

    private fun parseHexColorArgb(raw: String?): Long? {
        val hex = raw?.trim()?.removePrefix("#").orEmpty()
        if (hex.length != 6) return null
        val rgb = hex.toLongOrNull(16) ?: return null
        return 0xFF000000L or rgb
    }

    companion object {
        private const val DEFAULT_THESPORTSDB_KEY = "123"
        private const val STRICT_MATCH_MIN_SCORE = 90

        private val SESSION_RESOLVED_COMPETITION_CACHE = ConcurrentHashMap<String, CompetitionBadges>()

        private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
        private val NON_ALNUM_REGEX = Regex("[^a-z0-9\\s]")
        private val MULTI_SPACE_REGEX = Regex("\\s+")
        private val LEADING_CLUB_PREFIX_REGEX = Regex(
            "^(?i)(ac|as|fc|ss|ssc|us|sc|cf|uc|acf|ud|rcd|cd|ca|sd|rc|fk|sk|nk|sv|vfl|vfb|tsg|rb|bsc|fsv|afc|kv|krc|rsc|kaa|kvc|fcv|ksv|bc|bk|kk|vc|hc)\\s+"
        )
        private val TRAILING_CLUB_SUFFIX_REGEX = Regex(
            "\\s+(?i)(fc|cf|sc|ac|bc|afc|ksv|kv|vv|sv|basket|volley|rugby|1907|1909|1919|1893|1899|1900|1904|1913|04|05|98|96)$"
        )

        private fun resolveConfiguredTheSportsDbKey(): String = runCatching {
            BuildConfig.THESPORTSDB_API_KEY
        }.getOrDefault(DEFAULT_THESPORTSDB_KEY).ifBlank { DEFAULT_THESPORTSDB_KEY }

        internal fun theSportsDbSportParamFor(sport: SportCategory): String? = when (sport) {
            SportCategory.FOOTBALL -> "Soccer"
            SportCategory.BASKETBALL -> "Basketball"
            SportCategory.VOLLEYBALL -> "Volleyball"
            SportCategory.RUGBY -> "Rugby"
            SportCategory.HOCKEY -> "Ice Hockey"
            SportCategory.AMERICAN_FOOTBALL -> "American Football"
            SportCategory.BASEBALL -> "Baseball"
            SportCategory.HANDBALL -> "Handball"
            SportCategory.MOTORSPORT -> "Motorsport"
            SportCategory.TENNIS -> "Tennis"
            SportCategory.COMBAT -> "Fighting"
            SportCategory.OTHER -> null
        }

        /**
         * Strictly verifies that a TheSportsDB `strSport` value matches the expected [SportCategory]
         * so Soccer NEVER contaminates Basketball, Volleyball, Rugby, Hockey, etc.
         */
        internal fun matchesExpectedTheSportsDbSport(
            rawStrSport: String,
            expected: SportCategory
        ): Boolean {
            val s = rawStrSport.trim().lowercase(Locale.ROOT)
            if (s.isBlank()) return false
            return when (expected) {
                SportCategory.FOOTBALL -> s == "soccer"
                SportCategory.BASKETBALL -> s == "basketball"
                SportCategory.VOLLEYBALL -> s == "volleyball"
                SportCategory.RUGBY -> s == "rugby" || s.contains("rugby")
                SportCategory.HOCKEY -> s == "ice hockey"
                SportCategory.AMERICAN_FOOTBALL -> s == "american football"
                SportCategory.BASEBALL -> s == "baseball"
                SportCategory.HANDBALL -> s == "handball"
                SportCategory.MOTORSPORT -> s == "motorsport"
                SportCategory.TENNIS -> s == "tennis"
                SportCategory.COMBAT -> s == "fighting" || s == "mma" || s == "boxing"
                SportCategory.OTHER -> false
            }
        }

        private fun espnSlugOfficialLeagueLogo(slug: String): String = when (slug) {
            "eng.1" -> "https://a.espncdn.com/i/leaguelogos/soccer/500/23.png"
            "esp.1" -> "https://a.espncdn.com/i/leaguelogos/soccer/500/15.png"
            "ger.1" -> "https://a.espncdn.com/i/leaguelogos/soccer/500/10.png"
            "fra.1" -> "https://a.espncdn.com/i/leaguelogos/soccer/500/9.png"
            "usa.1" -> "https://a.espncdn.com/i/leaguelogos/soccer/500/19.png"
            "uefa.champions" -> "https://a.espncdn.com/i/leaguelogos/soccer/500/2.png"
            "nba" -> "https://a.espncdn.com/i/teamlogos/leagues/500/nba.png"
            "wnba" -> "https://a.espncdn.com/i/teamlogos/leagues/500/wnba.png"
            "nfl" -> "https://a.espncdn.com/i/teamlogos/leagues/500/nfl.png"
            "nhl" -> "https://a.espncdn.com/i/teamlogos/leagues/500/nhl.png"
            "mlb" -> "https://a.espncdn.com/i/teamlogos/leagues/500/mlb.png"
            else -> ""
        }

        private val CORE_FALLBACK_ESPN_SOCCER_LEAGUES = listOf(
            EspnLeagueSpec("soccer", "ita.1"),
            EspnLeagueSpec("soccer", "ita.2"),
            EspnLeagueSpec("soccer", "eng.1"),
            EspnLeagueSpec("soccer", "eng.2"),
            EspnLeagueSpec("soccer", "bel.1"),
            EspnLeagueSpec("soccer", "ned.1"),
            EspnLeagueSpec("soccer", "esp.1"),
            EspnLeagueSpec("soccer", "ger.1"),
            EspnLeagueSpec("soccer", "fra.1"),
            EspnLeagueSpec("soccer", "por.1"),
            EspnLeagueSpec("soccer", "sco.1"),
            EspnLeagueSpec("soccer", "usa.1"),
            EspnLeagueSpec("soccer", "tur.1"),
            EspnLeagueSpec("soccer", "gre.1"),
            EspnLeagueSpec("soccer", "sui.1"),
            EspnLeagueSpec("soccer", "aut.1"),
            EspnLeagueSpec("soccer", "esp.2"),
            EspnLeagueSpec("soccer", "ger.2"),
            EspnLeagueSpec("soccer", "fra.2"),
            EspnLeagueSpec("soccer", "bra.1"),
            EspnLeagueSpec("soccer", "arg.1"),
            EspnLeagueSpec("soccer", "ksa.1")
        )

        private val GENERIC_AMBIGUOUS_TOKENS = setOf(
            "fc", "ac", "as", "ss", "ssc", "us", "sc", "cf", "uc", "afc", "bc", "cd", "ca", "sd",
            "rc", "fk", "sk", "nk", "sv", "vfl", "vfb", "tsg", "rb", "bsc", "fsv", "rcd", "ud",
            "kv", "krc", "rsc", "kaa", "kvc", "fcv", "ksv",
            "city", "united", "utd", "real", "club", "sport", "sports", "sporting", "athletic",
            "atletico", "union", "albion", "rovers", "wanderers", "town", "county", "olympique",
            "dynamo", "racing", "nacional", "central", "metropolitano", "calcio", "football",
            "soccer", "basket", "volley", "rugby", "hockey",
            "de", "la", "el", "al", "st", "saint", "san", "new", "los", "las", "del",
            "di", "da", "manchester", "london", "madrid", "paris", "turin"
        )

        private val SQUAD_QUALIFIER_TOKENS = setOf(
            "u17", "u18", "u19", "u20", "u21", "u23", "women", "woman", "femminile",
            "feminino", "femenino", "feminin", "ladies", "primavera", "reserves", "reserve",
            "b", "ii", "iii", "w", "youth"
        )

        internal fun hasUnrequestedSquadQualifier(normQuery: String, normCandidate: String): Boolean {
            val qTokens = normQuery.split(' ').filter { it.isNotBlank() }.toSet()
            val cTokens = normCandidate.split(' ').filter { it.isNotBlank() }
            return cTokens.any { token -> token in SQUAD_QUALIFIER_TOKENS && token !in qTokens }
        }

        internal fun strictTeamNameMatchScore(normQuery: String, normCandidate: String): Int {
            if (normQuery.isBlank() || normCandidate.isBlank()) return 0
            val strippedQ = stripClubAffixes(normQuery)
            val strippedC = stripClubAffixes(normCandidate)
            // Explicit Milan vs Inter Milan cross-match protection
            if ((strippedQ == "milan" && (normCandidate.contains("inter") || normCandidate.contains("internazionale"))) ||
                (strippedC == "milan" && (normQuery.contains("inter") || normQuery.contains("internazionale")))
            ) {
                return 0
            }
            if (normQuery == normCandidate) return 120
            if (strippedQ.length >= 3 && strippedQ == strippedC && strippedQ !in GENERIC_AMBIGUOUS_TOKENS) {
                return 112
            }
            if (hasUnrequestedSquadQualifier(normQuery, normCandidate)) return 0

            val qWords = normQuery.split(' ').filter { it.isNotBlank() }
            val cWords = normCandidate.split(' ').filter { it.isNotBlank() }
            if (qWords.isEmpty() || cWords.isEmpty()) return 0

            val qDistinctive = qWords.filter { it.length >= 3 && it !in GENERIC_AMBIGUOUS_TOKENS }
            val cDistinctive = cWords.filter { it.length >= 3 && it !in GENERIC_AMBIGUOUS_TOKENS }
            if (qDistinctive.isEmpty() || cDistinctive.isEmpty()) return 0

            val qSet = qWords.toSet()
            val cSet = cWords.toSet()

            if (qWords.all { it in cSet } && qDistinctive.all { it in cSet }) {
                val coverage = qWords.size.toFloat() / cWords.size.toFloat()
                if (coverage >= 0.5f) return 96
            }
            if (cWords.all { it in qSet } && cDistinctive.all { it in qSet }) {
                val coverage = cWords.size.toFloat() / qWords.size.toFloat()
                if (coverage >= 0.5f) return 92
            }
            return 0
        }

        /**
         * Immediate zero-latency official competition logos for frame 0:
         * - Checks session-resolved TheSportsDB badges first,
         * - Falls back to verified ESPN Public CDN dark/light badges (Premier League, Champions League,
         *   LaLiga, Bundesliga, Ligue 1, MLS, NBA, WNBA, NFL, NHL, MLB, Formula 1, UFC).
         * All other leagues resolve asynchronously via TheSportsDB `lookupleague.php` / `all_leagues.php`.
         */
        fun instantCompetitionBadges(
            competitionLabel: String,
            broadcaster: SportBroadcaster = SportBroadcaster.OTHER,
            sportCategory: SportCategory = SportCategory.FOOTBALL
        ): CompetitionBadges {
            val upper = competitionLabel.trim().uppercase(Locale.ROOT)
            if (upper.isBlank() && broadcaster != SportBroadcaster.APPLE_TV_MLS) {
                return CompetitionBadges()
            }

            SESSION_RESOLVED_COMPETITION_CACHE["${sportCategory.name}_$upper"]?.let { return it }

            return when (sportCategory) {
                SportCategory.BASKETBALL -> when {
                    upper.contains("WNBA") -> CompetitionBadges(
                        lightBgUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/wnba.png",
                        darkBgUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/wnba.png"
                    )
                    upper.contains("NBA") -> CompetitionBadges(
                        lightBgUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/nba.png",
                        darkBgUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/nba.png"
                    )
                    else -> CompetitionBadges()
                }

                SportCategory.AMERICAN_FOOTBALL -> if (upper.contains("NFL")) {
                    CompetitionBadges(
                        lightBgUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/nfl.png",
                        darkBgUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/nfl.png"
                    )
                } else CompetitionBadges()

                SportCategory.HOCKEY -> if (upper.contains("NHL")) {
                    CompetitionBadges(
                        lightBgUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/nhl.png",
                        darkBgUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/nhl.png"
                    )
                } else CompetitionBadges()

                SportCategory.BASEBALL -> if (upper.contains("MLB")) {
                    CompetitionBadges(
                        lightBgUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/mlb.png",
                        darkBgUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/mlb.png"
                    )
                } else CompetitionBadges()

                SportCategory.MOTORSPORT -> if (upper == "F1" || upper.contains("FORMULA 1")) {
                    CompetitionBadges(
                        lightBgUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/f1.png",
                        darkBgUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/f1.png"
                    )
                } else CompetitionBadges()

                SportCategory.COMBAT -> if (upper.contains("UFC")) {
                    CompetitionBadges(
                        lightBgUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/ufc.png",
                        darkBgUrl = "https://a.espncdn.com/i/teamlogos/leagues/500/ufc.png"
                    )
                } else CompetitionBadges()

                SportCategory.FOOTBALL -> when {
                    upper.contains("PREMIER") -> CompetitionBadges(
                        lightBgUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500/23.png",
                        darkBgUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500-dark/23.png"
                    )
                    upper.contains("CHAMPIONS") -> CompetitionBadges(
                        lightBgUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500/2.png",
                        darkBgUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500-dark/2.png"
                    )
                    upper.contains("LALIGA") && !upper.contains("LALIGA 2") || upper.contains("LA LIGA") -> CompetitionBadges(
                        lightBgUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500/15.png",
                        darkBgUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500-dark/15.png"
                    )
                    upper.contains("BUNDESLIGA") && !upper.contains("2. BUNDESLIGA") && !upper.contains("AUSTRIAN") -> CompetitionBadges(
                        lightBgUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500/10.png",
                        darkBgUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500-dark/10.png"
                    )
                    upper.contains("LIGUE 1") -> CompetitionBadges(
                        lightBgUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500/9.png",
                        darkBgUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500-dark/9.png"
                    )
                    upper.contains("MLS") || broadcaster == SportBroadcaster.APPLE_TV_MLS -> CompetitionBadges(
                        lightBgUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500/19.png",
                        darkBgUrl = "https://a.espncdn.com/i/leaguelogos/soccer/500-dark/19.png"
                    )
                    else -> CompetitionBadges()
                }

                else -> CompetitionBadges()
            }
        }

        internal fun normalizeName(raw: String): String {
            val decomposed = Normalizer.normalize(raw.trim(), Normalizer.Form.NFD)
            val ascii = DIACRITICS_REGEX.replace(decomposed, "")
            return MULTI_SPACE_REGEX.replace(
                NON_ALNUM_REGEX.replace(ascii.lowercase(Locale.ROOT), " "),
                " "
            ).trim()
        }

        internal fun stripClubAffixes(value: String): String {
            return value
                .replace(LEADING_CLUB_PREFIX_REGEX, "")
                .replace(TRAILING_CLUB_SUFFIX_REGEX, "")
                .trim()
        }

        val TEAM_SEARCH_FALLBACKS: Map<String, List<String>> = mapOf(
            "inter" to listOf("internazionale", "inter milan"),
            "inter milan" to listOf("internazionale", "inter", "fc internazionale milano"),
            "internazionale" to listOf("inter milan", "inter", "fc internazionale milano"),
            "ac milan" to listOf("milan"),
            "milan" to listOf("ac milan"),
            "as roma" to listOf("roma"),
            "roma" to listOf("as roma"),
            "ss lazio" to listOf("lazio"),
            "torino" to listOf("torino fc", "torino calcio"),
            "torino fc" to listOf("torino"),
            "hellas verona" to listOf("verona"),
            "verona" to listOf("hellas verona"),
            "como" to listOf("como 1907"),
            "como 1907" to listOf("como"),
            "sudtirol" to listOf("fc sudtirol", "suedtirol"),
            "juve stabia" to listOf("ss juve stabia"),
            "virtus entella" to listOf("entella"),
            "paris sg" to listOf("paris saint germain", "psg"),
            "psg" to listOf("paris saint germain", "paris sg"),
            "bayern munich" to listOf("bayern", "fc bayern munich", "bayern munchen"),
            "bayern" to listOf("bayern munich"),
            "atletico madrid" to listOf("atletico de madrid", "club atletico de madrid"),
            "athletic bilbao" to listOf("athletic club"),
            "manchester united" to listOf("man united", "man utd"),
            "manchester city" to listOf("man city"),
            "tottenham" to listOf("tottenham hotspur", "spurs"),
            "wolves" to listOf("wolverhampton wanderers", "wolverhampton"),
            "wolverhampton" to listOf("wolverhampton wanderers", "wolves"),
            "nottingham forest" to listOf("nottm forest", "nott m forest", "nottingham forest fc", "forest"),
            "nottm forest" to listOf("nottingham forest"),
            "nott m forest" to listOf("nottingham forest"),
            "forest" to listOf("nottingham forest"),
            "brighton" to listOf("brighton hove albion", "brighton and hove albion"),
            "west ham" to listOf("west ham united"),
            "newcastle" to listOf("newcastle united"),
            "leicester" to listOf("leicester city"),
            "ipswich" to listOf("ipswich town"),
            "leeds" to listOf("leeds united"),
            "sunderland" to listOf("sunderland afc"),
            "sunderland afc" to listOf("sunderland"),
            "burnley" to listOf("burnley fc"),
            "ajax" to listOf("ajax amsterdam", "afc ajax"),
            "psv" to listOf("psv eindhoven"),
            "az" to listOf("az alkmaar"),
            "az alkmaar" to listOf("az"),
            "nec nijmegen" to listOf("nec"),
            "pec zwolle" to listOf("zwolle"),
            "nac breda" to listOf("nac"),
            "rkc waalwijk" to listOf("waalwijk"),
            "club brugge" to listOf("club brugge kv"),
            "cercle brugge" to listOf("cercle brugge ksv"),
            "anderlecht" to listOf("rsc anderlecht"),
            "genk" to listOf("krc genk"),
            "gent" to listOf("kaa gent"),
            "union saint gilloise" to listOf("union st gilloise", "royale union saint gilloise", "union sg"),
            "royal antwerp" to listOf("antwerp", "royal antwerp fc"),
            "standard liege" to listOf("standard de liege"),
            "oh leuven" to listOf("oud heverlee leuven"),
            "sint truiden" to listOf("st truiden", "stvv"),
            "sporting cp" to listOf("sporting lisbon", "sporting clube de portugal"),
            "inter miami" to listOf("inter miami cf"),
            "los angeles fc" to listOf("lafc"),
            "lafc" to listOf("los angeles fc"),
            "la galaxy" to listOf("los angeles galaxy"),
            "nyc fc" to listOf("new york city fc"),
            "ny red bulls" to listOf("new york red bulls"),
            "olimpia milano" to listOf("armani milano", "milano"),
            "virtus bologna" to listOf("virtus segafredo bologna", "bologna"),
            "reyer venezia" to listOf("umana reyer venezia", "venezia"),
            "dinamo sassari" to listOf("sassari"),
            "aquila trento" to listOf("dolomiti energia trentino", "trento"),
            "derthona basket" to listOf("tortona", "bertram derthona"),
            "perugia volley" to listOf("sir safety perugia", "perugia"),
            "trentino volley" to listOf("itas trentino", "trentino"),
            "lube civitanova" to listOf("civitanova"),
            "imoco conegliano" to listOf("conegliano")
        )
    }
}
