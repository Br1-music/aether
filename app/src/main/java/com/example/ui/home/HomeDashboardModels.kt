package com.example.ui.home

import com.example.data.remote.sports.SportMatchParser
import com.example.domain.model.Channel
import com.example.domain.model.ChannelEpgNowNext
import com.example.domain.model.EpgProgram
import com.example.domain.model.MediaContentType
import com.example.domain.model.TmdbEnrichedDetails
import com.example.domain.model.TmdbOnlineItem
import com.example.domain.model.TvSeries
import com.example.domain.model.VodMovie
import com.example.domain.model.WatchHistoryItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class HomeTvTimeSlot(val label: String) {
    NOW("In onda ora"),
    PRIME_TIME("Stasera"),
    TODAY("Oggi")
}

data class HomeTvProgramCardModel(
    val id: String,
    val channel: Channel,
    val program: EpgProgram?,
    val nextProgram: EpgProgram?,
    val isLiveNow: Boolean,
    val isSport: Boolean,
    val sportDiscipline: String?,
    val timeLabel: String,
    val progress: Float,
    val isSkyStandby: Boolean = false,
    val skyStandbyChannelNumber: Int? = null
)

sealed interface HomeRecommendationTarget {
    data class Movie(val movie: VodMovie) : HomeRecommendationTarget
    data class Series(val series: TvSeries) : HomeRecommendationTarget
    data class WatchlistOnline(val item: TmdbOnlineItem) : HomeRecommendationTarget
}

data class HomeRecommendationCardModel(
    val id: String,
    val title: String,
    val subtitle: String,
    val posterUrl: String,
    val backdropUrl: String,
    val officialLogoUrl: String = "",
    val rating: Double,
    val releaseYear: String,
    val reasonBadge: String,
    val typeLabel: String,
    val isFavorite: Boolean,
    val target: HomeRecommendationTarget
)

sealed interface HomeTipAction {
    data class ResumeWatching(val item: WatchHistoryItem) : HomeTipAction
    data class PlayChannel(val channel: Channel) : HomeTipAction
    data class OpenMovie(val streamId: String) : HomeTipAction
    data class OpenSeries(val seriesId: String) : HomeTipAction
    data class OpenLiveCategory(val categoryName: String) : HomeTipAction
    data class SwitchTab(val tab: HomeTab) : HomeTipAction
    data object SyncEpg : HomeTipAction
    data object SyncProfile : HomeTipAction
}

enum class HomeTipCategory(val badge: String) {
    LIVE_TONIGHT("STASERA IN TV"),
    SPORT("SPORT LIVE"),
    RESUME("RIPRENDI"),
    FOR_YOU("CONSIGLIO"),
    EXPLORE("SCOPRI"),
    SETUP("GUIDA TV")
}

data class HomeSmartTip(
    val id: String,
    val category: HomeTipCategory,
    val title: String,
    val description: String,
    val actionLabel: String,
    val action: HomeTipAction
)

data class HomeHeroSpotlight(
    val badge: String,
    val isLive: Boolean,
    val title: String,
    val subtitle: String,
    val description: String,
    val imageUrl: String,
    val logoUrl: String = "",
    val progress: Float? = null,
    val primaryActionLabel: String,
    val primaryAction: HomeTipAction,
    val secondaryActionLabel: String? = null,
    val secondaryAction: HomeTipAction? = null
)

sealed interface HomeFeaturedCarouselItem {
    val id: String

    data class LiveChannel(
        val model: HomeTvProgramCardModel
    ) : HomeFeaturedCarouselItem {
        override val id: String = "carousel_ch_${model.channel.streamId}"
    }

    data class Movie(
        val movie: VodMovie,
        val backdropUrl: String,
        val posterUrl: String,
        val rating: Double,
        val releaseYear: String,
        val subtitle: String,
        val officialLogoUrl: String = "",
        val overview: String = ""
    ) : HomeFeaturedCarouselItem {
        override val id: String = "carousel_vod_${movie.streamId}"
    }

    data class Series(
        val series: TvSeries,
        val backdropUrl: String,
        val posterUrl: String,
        val rating: Double,
        val releaseYear: String,
        val subtitle: String,
        val officialLogoUrl: String = "",
        val overview: String = ""
    ) : HomeFeaturedCarouselItem {
        override val id: String = "carousel_ser_${series.seriesId}"
    }
}

data class HomeDashboardState(
    val heroSpotlight: HomeHeroSpotlight? = null,
    val liveOnAirCarouselItems: List<HomeTvProgramCardModel> = emptyList(),
    val featuredCarouselItems: List<HomeFeaturedCarouselItem> = emptyList(),
    val tvNowItems: List<HomeTvProgramCardModel> = emptyList(),
    val tvPrimeTimeItems: List<HomeTvProgramCardModel> = emptyList(),
    val tvTodayItems: List<HomeTvProgramCardModel> = emptyList(),
    val tvFallbackChannels: List<Channel> = emptyList(),
    val sportsLiveNow: List<HomeTvProgramCardModel> = emptyList(),
    val sportsTodayLater: List<HomeTvProgramCardModel> = emptyList(),
    val sportsFallbackChannels: List<Channel> = emptyList(),
    val primarySportCategoryName: String? = null,
    val hasEpgData: Boolean = false,
    val continueWatching: List<WatchHistoryItem> = emptyList(),
    val favoriteChannels: List<Channel> = emptyList(),
    val favoriteMovies: List<VodMovie> = emptyList(),
    val favoriteSeries: List<TvSeries> = emptyList(),
    val personalizedPicks: List<HomeRecommendationCardModel> = emptyList(),
    val curatedHighlights: List<HomeRecommendationCardModel> = emptyList(),
    val smartTips: List<HomeSmartTip> = emptyList(),
    val totalChannelsCount: Int = 0,
    val totalMoviesCount: Int = 0,
    val totalSeriesCount: Int = 0
) {
    val totalFavoritesCount: Int
        get() = favoriteChannels.size + favoriteMovies.size + favoriteSeries.size

    val allSportsItems: List<HomeTvProgramCardModel>
        get() = sportsLiveNow + sportsTodayLater

    val allRecommendations: List<HomeRecommendationCardModel>
        get() = (personalizedPicks + curatedHighlights).distinctBy { it.id }
}

/**
 * Pure, deterministic aggregator powering the Aether Home Dashboard ("Cosa c'è in TV oggi",
 * "Sport in onda oggi", "I tuoi Preferiti", "Suggerimenti e Consigli").
 */
object HomeDashboardAggregator {

    /**
     * Session-stable random seed so the Home carousel picks fresh random movies & series
     * each app session without jittering or reshuffling during EPG/focus updates.
     */
    private val sessionRandomSeed: Long = kotlin.random.Random.nextLong()

    private val sportChannelRegex = Regex(
        pattern = "\\b(sport|sports|calcio|football|soccer|dazn|eurosport|raisport|rai\\s*sport|sportitalia|supertennis|skysport|sky\\s*sports?|sky\\s*calcio|now\\s*sport|prime\\s*video\\s*(?:sport|calcio|champions|live|eventi|ppv|\\d)|amazon\\s*prime\\s*(?:sport|live|\\d)|apple\\s*tv\\+?\\s*(?:mls|sport|live|\\d)|mls\\s*(?:season\\s*pass|pass|live|\\d)?|como\\s*tv|comotv|mola\\s*tv|inter\\s*tv|milan\\s*tv|juventus|roma\\s*tv|lazio|f1|formula\\s*1|motogp|tennis|nba|espn|bein|tnt\\s*sports?|bt\\s*sport|fox\\s*sports?|paramount\\+?\\s*sport|peacock\\s*sport|movistar\\s*(?:deportes|liga|campeones)|m\\+\\s*(?:liga|campeones|deportes)|laliga\\s*tv|canal\\+?\\s*(?:sport|foot)|eleven|gol\\s*tv|ziggo\\s*sport|arena\\s*sport|cosmote\\s*sport|nova\\s*sports?|polsat\\s*sport|viaplay\\s*sport|supersport|optus\\s*sport|stan\\s*sport|setanta|tsn\\d*|sportsnet|sport\\s*tv\\s*\\d*|combat|ufc|boxe|golf|ciclismo)\\b",
        option = RegexOption.IGNORE_CASE
    )

    private val sportProgramRegex = Regex(
        pattern = "\\b(calcio|serie\\s*[abc]|champions\\s*league|europa\\s*league|conference\\s*league|coppa\\s*italia|supercoppa|premier\\s*league|championship|fa\\s*cup|carabao\\s*cup|la\\s*liga|laliga|copa\\s*del\\s*rey|bundesliga|dfb\\s*pokal|ligue\\s*1|eredivisie|scottish\\s*prem|premiership|liga\\s*portugal|jupiler|pro\\s*league|super\\s*lig|super\\s*league|mls|major\\s*league\\s*soccer|libertadores|sudamericana|saudi\\s*pro|mondiali|europei|nations\\s*league|diretta\\s*gol|post\\s*partita|pre\\s*partita|formula\\s*1|f1|gran\\s*premio|qualifiche|motogp|moto\\s*2|moto\\s*3|superbike|tennis|atp|wta|wimbledon|roland\\s*garros|us\\s*open|australian\\s*open|davis\\s*cup|basket|nba|eurolega|euroleague|pallacanestro|volley|pallavolo|superlega|ciclismo|giro\\s*d['’]?italia|tour\\s*de\\s*france|vuelta|rugby|sei\\s*nazioni|boxe|pugilato|ufc|mma|wrestling|wwe|golf|ryder\\s*cup|sci\\s*alpino|slalom|biathlon|coppa\\s*del\\s*mondo|atletica|nuoto|olimpiadi|pallanuoto|scherma|match|partita|derby|semifinale|finale|playoff|nfl|nhl|mlb)\\b",
        option = RegexOption.IGNORE_CASE
    )

    private val winterSportRegex = Regex(
        "\\b(sci\\s*alpino|sci\\s*di\\s*fondo|slalom|gigante|super\\s*g|discesa\\s*libera|biathlon|snowboard|pattinaggio|bob|slittino|curling|salto\\s+con\\s+gli\\s+sci|combinata\\s+nordica|coppa\\s+del\\s+mondo\\s+di\\s+sci)\\b",
        RegexOption.IGNORE_CASE
    )
    private val footballRegex = Regex(
        "\\b(calcio|serie\\s*[abc]|champions|europa\\s*league|conference|coppa\\s*italia|premier\\s*league|championship|la\\s*liga|laliga|bundesliga|ligue\\s*[12]|eredivisie|scottish|mls|libertadores|sudamericana|saudi\\s*pro|super\\s*lig|gol|partita|derby|football|soccer)\\b",
        RegexOption.IGNORE_CASE
    )
    private val motorsportRegex = Regex(
        "\\b(f1|formula\\s*1|motogp|moto\\s*2|moto\\s*3|superbike|gran\\s*premio|qualifiche|motori|rally|ferrari|ducati)\\b",
        RegexOption.IGNORE_CASE
    )
    private val tennisRegex = Regex(
        "\\b(tennis|atp|wta|wimbledon|roland\\s*garros|supertennis|davis|us\\s*open|australian\\s*open)\\b",
        RegexOption.IGNORE_CASE
    )
    private val basketRegex = Regex(
        "\\b(basket|nba|wnba|eurolega|euroleague|eurocup|lba|pallacanestro)\\b",
        RegexOption.IGNORE_CASE
    )
    private val volleyRegex = Regex(
        "\\b(volley|pallavolo|superlega|serie\\s*a1\\s*tigot)\\b",
        RegexOption.IGNORE_CASE
    )
    private val rugbyRegex = Regex(
        "\\b(rugby|sei\\s*nazioni|six\\s*nations|urc|top\\s*14)\\b",
        RegexOption.IGNORE_CASE
    )
    private val cyclingRegex = Regex(
        "\\b(ciclismo|giro\\s*d['’]?italia|tour\\s*de\\s*france|vuelta)\\b",
        RegexOption.IGNORE_CASE
    )
    private val combatRegex = Regex(
        "\\b(boxe|pugilato|ufc|mma|wrestling|wwe|combat)\\b",
        RegexOption.IGNORE_CASE
    )

    private val cinemaEntertainmentRegex = Regex(
        pattern = "\\b(cinema|film|movie|movies|intrattenimento|entertainment|serie\\s*tv|fiction|soap|sitcom|comedy|drama|horror|thriller|action|crime|sci-?fi|fantasy|documentar[ioy]|reality|kids|bambini|cartoni|anime|musica|music|mtv|sky\\s*uno|sky\\s*atlantic|sky\\s*serie|sky\\s*cinema|sky\\s*arte|sky\\s*nature|sky\\s*documentaries|fox\\s*life|real\\s*time|giallo|focus|food\\s*network|hgtv|discovery|national\\s*geographic|nat\\s*geo|history|comedy\\s*central|paramount\\s*network|cine\\s*34|iris|twenty\\s*seven|rai\\s*movie|rai\\s*premium|rai\\s*gulp|rai\\s*yoyo|rai\\s*storia|rai\\s*scuola|boing|cartoonito|frisbee|k2|super!|top\\s*crime|la\\s*5|mediaset\\s*extra|mediaset\\s*italia\\s*2|tg\\s*24|tgcom|rai\\s*news|euronews|news|meteo|shopping|qvc|televendit)\\b",
        option = RegexOption.IGNORE_CASE
    )

    private val freeToAirChannelRegex = Regex(
        pattern = "\\b(rai\\s*[123]|rai\\s*uno|rai\\s*due|rai\\s*tre|rai\\s*sport|canale\\s*5|italia\\s*1|20\\s*mediaset|mediaset\\s*20|tv\\s*8|tv8|sportitalia|supertennis|bbc\\s*(?:one|two|1|2)|itv\\s*[124]|channel\\s*[45]|tf1|france\\s*[234]|m6|zdf|ard|das\\s*erste|rtl|sat\\.?1|prosieben|la\\s*1|teledeporte|rtp\\s*1|srf|rsi\\s*la\\s*[12])\\b",
        option = RegexOption.IGNORE_CASE
    )

    private val strictFtaSportProgramRegex = Regex(
        pattern = "\\b(calcio|serie\\s*[ab]|champions\\s*league|europa\\s*league|conference\\s*league|coppa\\s*italia|supercoppa|premier\\s*league|fa\\s*cup|la\\s*liga|laliga|bundesliga|ligue\\s*1|nations\\s*league|mondiali\\s+di|europei\\s+di|coppa\\s+del\\s+mondo|formula\\s*1|\\bf1\\b|gran\\s*premio|motogp|moto\\s*2|moto\\s*3|superbike|tennis|\\batp\\b|\\bwta\\b|wimbledon|roland\\s*garros|us\\s*open|australian\\s*open|davis\\s*cup|coppa\\s*davis|basket|pallacanestro|\\bnba\\b|eurolega|volley|pallavolo|superlega|ciclismo|giro\\s*d['’]?italia|tour\\s*de\\s*france|vuelta|milano[\\s-]sanremo|rugby|sei\\s*nazioni|six\\s*nations|pugilato|boxe|sci\\s*alpino|slalom|biathlon|atletica|nuoto|pallanuoto|scherma|olimpiadi|nfl|super\\s*bowl)\\b",
        option = RegexOption.IGNORE_CASE
    )

    private val nonLiveOrNonSportProgramRegex = Regex(
        pattern = "\\b(replica|repliche|sintesi|highlights|speciale|magazine|rubrica|talk|studio|tg\\s*\\d*|telegiornale|meteo|notiziario|news|giornale|film|cinema|telefilm|serie\\s*tv|fiction|sitcom|reality|documentario|cartoni|animazione|musicale|concerto|cucina|ricette|quiz|game\\s*show|gioco|concorso|grande\\s*fratello|isola\\s*dei\\s*famosi|amici|uomini\\s*e\\s*donne|c['’]?e\\s*posta\\s*per\\s*te|striscia\\s*la\\s*notizia|le\\s*iene|pomeriggio\\s*5|mattino\\s*5|chi\\s*l['’]?ha\\s*visto|report|porta\\s*a\\s*porta|ballando|sanremo|eredit[aà]|affari\\s*tuoi|reazione\\s*a\\s*catena|avanti\\s*un\\s*altro|caduta\\s*libera|la\\s*ruota\\s*della\\s*fortuna|chi\\s*vuol\\s*essere\\s*milionario|cash\\s*or\\s*trash|don['’]?t\\s*forget\\s*the\\s*lyrics|chiss[aà]\\s*chi\\s*[eè]|the\\s*cage|little\\s*big\\s*italy|la\\s*corrida|che\\s*tempo\\s*che\\s*fa|fratelli\\s*di\\s*crozza|only\\s*fun|comedy\\s*match|4\\s*hotel|100%\\s*italia|guess\\s*my\\s*age|forum|beautiful|terra\\s*amara|endless\\s*love|un\\s*posto\\s*al\\s*sole|paradiso\\s*delle\\s*signore|don\\s*matteo|montalbano|mare\\s*fuori|masterchef|x\\s*factor|4\\s*ristoranti|cucine\\s*da\\s*incubo|pechino\\s*express|televendit)\\b",
        option = RegexOption.IGNORE_CASE
    )

    private val liveMatchupSeparatorRegex = Regex(
        pattern = "\\bvs\\.?\\b|\\s+[-–—]\\s+",
        option = RegexOption.IGNORE_CASE
    )

    private val explicitLiveKeywordRegex = Regex(
        pattern = "\\b(diretta|live)\\b",
        option = RegexOption.IGNORE_CASE
    )

    fun isExcludedEntertainmentOrCinema(channel: Channel): Boolean {
        if (cinemaEntertainmentRegex.containsMatchIn(channel.categoryName)) return true
        if (cinemaEntertainmentRegex.containsMatchIn(channel.name) &&
            !sportChannelRegex.containsMatchIn(channel.name)
        ) {
            return true
        }
        return false
    }

    fun isFreeToAirChannel(channel: Channel): Boolean {
        if (channel.streamUrl.isBlank()) return false
        if (isExcludedEntertainmentOrCinema(channel)) return false
        return freeToAirChannelRegex.containsMatchIn("${channel.categoryName} ${channel.name}")
    }

    fun isLiveSportProgram(
        program: EpgProgram?,
        isSportCat: Boolean,
        channelName: String = ""
    ): Boolean {
        if (program == null || program.title.isBlank()) return false
        if (SportMatchParser.isNoProgrammingEpgTitle(program.title, channelName)) return false

        val isSky25x = SportMatchParser.parseSkySport25xNumber(channelName) != null
        val titleOnly = program.title
        val titleAndCat = "${program.category} ${program.title}"
        val hasTitleSportKeyword = sportProgramRegex.containsMatchIn(titleOnly)
        val hasStrictFtaSportKeyword = strictFtaSportProgramRegex.containsMatchIn(titleOnly)
        val hasSportKeyword = hasTitleSportKeyword ||
            (!isSky25x && program.category.contains("sport", ignoreCase = true))
        val hasMatchup = liveMatchupSeparatorRegex.containsMatchIn(titleOnly)
        val isExplicitLive = explicitLiveKeywordRegex.containsMatchIn(titleOnly)

        if (nonLiveOrNonSportProgramRegex.containsMatchIn(titleAndCat)) {
            if (!(isSportCat && isExplicitLive && (hasTitleSportKeyword || hasMatchup))) return false
        }

        if (isSky25x) {
            return hasMatchup || hasTitleSportKeyword || isExplicitLive
        }

        return if (isSportCat) {
            hasSportKeyword || hasMatchup || isExplicitLive
        } else {
            // Free-to-Air TV ("TV in chiaro"): strictly require an unmistakable live sport competition/discipline in the title
            hasStrictFtaSportKeyword
        }
    }

    fun detectSportDiscipline(channel: Channel, program: EpgProgram?): String? {
        if (isExcludedEntertainmentOrCinema(channel)) return null
        val isSportChannel = sportChannelRegex.containsMatchIn("${channel.categoryName} ${channel.name}")
        val isSportProgram = isLiveSportProgram(program, isSportChannel, channel.name)
        if (!isSportChannel && !isSportProgram) return null
        if (program != null && !isSportProgram) return null

        // Inspect program title first (never generic channel promo boilerplate in program.description!)
        val combined = buildString {
            if (program != null) {
                append(program.title).append(' ')
                append(program.category).append(' ')
            }
            append(channel.name).append(' ')
            append(channel.categoryName)
        }

        return when {
            winterSportRegex.containsMatchIn(combined) -> "Sport"
            basketRegex.containsMatchIn(combined) -> "Basket"
            volleyRegex.containsMatchIn(combined) -> "Volley"
            rugbyRegex.containsMatchIn(combined) -> "Rugby"
            motorsportRegex.containsMatchIn(combined) -> "Motori"
            tennisRegex.containsMatchIn(combined) -> "Tennis"
            cyclingRegex.containsMatchIn(combined) -> "Ciclismo"
            combatRegex.containsMatchIn(combined) -> "Combat"
            footballRegex.containsMatchIn(combined) -> "Calcio"
            else -> "Sport"
        }
    }

    fun isSportsChannel(channel: Channel): Boolean {
        if (channel.streamUrl.isBlank()) return false
        if (isExcludedEntertainmentOrCinema(channel)) return false
        return sportChannelRegex.containsMatchIn("${channel.categoryName} ${channel.name}")
    }

    fun build(
        channels: List<Channel>,
        epgProgramsByChannel: Map<String, List<EpgProgram>>,
        nowNextEpg: Map<String, ChannelEpgNowNext>,
        favoriteChannels: List<Channel>,
        favoriteMovies: List<VodMovie>,
        favoriteSeries: List<TvSeries>,
        watchHistory: List<WatchHistoryItem>,
        candidateMovies: List<VodMovie>,
        candidateSeries: List<TvSeries>,
        watchlistItems: List<TmdbOnlineItem>,
        heroTmdbCache: Map<String, TmdbEnrichedDetails>,
        totalChannelsCount: Int,
        totalMoviesCount: Int,
        totalSeriesCount: Int,
        nowMs: Long = System.currentTimeMillis(),
        randomSeed: Long = sessionRandomSeed
    ): HomeDashboardState {
        val timeFmt = SimpleDateFormat("HH:mm", Locale.ITALIAN)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val endOfTodayMs = (cal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
        val primeTimeStartMs = (cal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 20)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val primeTimeEndMs = (cal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val favChannelIds = favoriteChannels.mapTo(HashSet()) { it.streamId }
        val recentLiveIds = watchHistory
            .filter { it.contentType == MediaContentType.LIVE }
            .mapTo(HashSet()) { it.contentId }

        val hasEpgData = epgProgramsByChannel.isNotEmpty() || nowNextEpg.isNotEmpty()

        // Deduplicated list of channels with priority score (favorites + recents first)
        fun channelPriority(channel: Channel): Int {
            var score = 0
            if (channel.isFavorite || channel.streamId in favChannelIds) score += 100
            if (channel.streamId in recentLiveIds) score += 50
            if (channel.logoUrl.isNotBlank()) score += 12
            if (channel.channelNumber in 1..99) score += 10
            return score
        }

        fun resolveEpgKey(channel: Channel): String {
            val direct = channel.epgChannelId.trim().lowercase()
            if (direct.isNotBlank() && (epgProgramsByChannel.containsKey(direct) || nowNextEpg.containsKey(direct))) {
                return direct
            }
            val byName = channel.name.trim().lowercase()
            if (byName.isNotBlank() && (epgProgramsByChannel.containsKey(byName) || nowNextEpg.containsKey(byName))) {
                return byName
            }
            return direct
        }

        val tvNowScored = ArrayList<Pair<Int, HomeTvProgramCardModel>>()
        val tvPrimeScored = ArrayList<Pair<Int, HomeTvProgramCardModel>>()
        val tvTodayScored = ArrayList<Pair<Int, HomeTvProgramCardModel>>()
        val sportsNowScored = ArrayList<Pair<Int, HomeTvProgramCardModel>>()
        val sportsLaterScored = ArrayList<Pair<Int, HomeTvProgramCardModel>>()
        val sportChannelsList = ArrayList<Channel>()

        val sortedChannels = channels.sortedByDescending { channelPriority(it) }

        for (channel in sortedChannels) {
            val isSportCh = isSportsChannel(channel)
            val isFtaCh = isFreeToAirChannel(channel)
            val isPlayableSportEligible = channel.streamUrl.isNotBlank() &&
                !isExcludedEntertainmentOrCinema(channel) &&
                (isSportCh || isFtaCh)

            if (isSportCh && sportChannelsList.size < 32) {
                sportChannelsList.add(channel)
            }

            val epgKey = resolveEpgKey(channel)
            val programs = epgProgramsByChannel[epgKey].orEmpty()
            val nowNext = nowNextEpg[epgKey]

            val liveNow = (nowNext?.now?.takeIf { it.isLiveAt(nowMs) })
                ?: programs.firstOrNull { nowMs in it.startTimeMs..it.endTimeMs }
            val nextUp = nowNext?.next ?: programs.firstOrNull { it.startTimeMs > nowMs }
            val baseScore = channelPriority(channel)

            if (liveNow != null) {
                val sportDiscipline = if (isPlayableSportEligible && isLiveSportProgram(liveNow, isSportCh, channel.name)) {
                    detectSportDiscipline(channel, liveNow)
                } else {
                    null
                }
                val isSport = sportDiscipline != null
                val timeLabel = "${timeFmt.format(Date(liveNow.startTimeMs))} – ${timeFmt.format(Date(liveNow.endTimeMs))}"
                val card = HomeTvProgramCardModel(
                    id = "now_${channel.streamId}_${liveNow.startTimeMs}",
                    channel = channel,
                    program = liveNow,
                    nextProgram = nextUp,
                    isLiveNow = true,
                    isSport = isSport,
                    sportDiscipline = sportDiscipline,
                    timeLabel = timeLabel,
                    progress = liveNow.progressAt(nowMs)
                )
                val richBonus = if (liveNow.description.isNotBlank()) 15 else 0
                tvNowScored.add((baseScore + richBonus) to card)
                if (isSport && isPlayableSportEligible) {
                    sportsNowScored.add((baseScore + richBonus + if (isSportCh) 20 else 5) to card)
                }
            }

            // Prime time (Stasera 20:00 - 23:30)
            val primeProgram = programs.firstOrNull { p ->
                p.startTimeMs in primeTimeStartMs..primeTimeEndMs && p.endTimeMs > nowMs
            } ?: programs.firstOrNull { p ->
                // Program that starts slightly before 20:00 and runs deep into prime time
                p.startTimeMs < primeTimeStartMs && p.endTimeMs >= primeTimeStartMs + 45 * 60_000L && p.endTimeMs > nowMs
            }

            if (primeProgram != null) {
                val sportDiscipline = detectSportDiscipline(channel, primeProgram)
                val isLive = primeProgram.isLiveAt(nowMs)
                val timeLabel = "${timeFmt.format(Date(primeProgram.startTimeMs))} – ${timeFmt.format(Date(primeProgram.endTimeMs))}"
                val nextAfterPrime = programs.firstOrNull { it.startTimeMs >= primeProgram.endTimeMs }
                val card = HomeTvProgramCardModel(
                    id = "prime_${channel.streamId}_${primeProgram.startTimeMs}",
                    channel = channel,
                    program = primeProgram,
                    nextProgram = nextAfterPrime,
                    isLiveNow = isLive,
                    isSport = sportDiscipline != null,
                    sportDiscipline = sportDiscipline,
                    timeLabel = timeLabel,
                    progress = if (isLive) primeProgram.progressAt(nowMs) else 0f
                )
                val richBonus = if (primeProgram.description.isNotBlank()) 15 else 0
                tvPrimeScored.add((baseScore + richBonus) to card)
            }

            // Upcoming today programs (excluding the one already airing now, for "Oggi" and "Sport più tardi oggi")
            val upcomingToday = programs.filter { p ->
                p.startTimeMs > nowMs && p.startTimeMs <= endOfTodayMs
            }
            val firstUpcoming = upcomingToday.firstOrNull()
            if (firstUpcoming != null) {
                val sportDisc = detectSportDiscipline(channel, firstUpcoming)
                val timeLabel = "${timeFmt.format(Date(firstUpcoming.startTimeMs))} – ${timeFmt.format(Date(firstUpcoming.endTimeMs))}"
                val card = HomeTvProgramCardModel(
                    id = "today_${channel.streamId}_${firstUpcoming.startTimeMs}",
                    channel = channel,
                    program = firstUpcoming,
                    nextProgram = upcomingToday.getOrNull(1),
                    isLiveNow = false,
                    isSport = sportDisc != null,
                    sportDiscipline = sportDisc,
                    timeLabel = timeLabel,
                    progress = 0f
                )
                tvTodayScored.add((baseScore + if (firstUpcoming.description.isNotBlank()) 10 else 0) to card)

                // Find up to 2 upcoming sports events today on this channel
                var addedSportForChannel = 0
                for (prog in upcomingToday) {
                    val disc = detectSportDiscipline(channel, prog)
                    if (disc != null) {
                        val sTimeLabel = "${timeFmt.format(Date(prog.startTimeMs))} – ${timeFmt.format(Date(prog.endTimeMs))}"
                        val sCard = HomeTvProgramCardModel(
                            id = "sport_later_${channel.streamId}_${prog.startTimeMs}",
                            channel = channel,
                            program = prog,
                            nextProgram = null,
                            isLiveNow = false,
                            isSport = true,
                            sportDiscipline = disc,
                            timeLabel = sTimeLabel,
                            progress = 0f
                        )
                        // Earlier upcoming events get slightly higher priority
                        val timeBonus = ((endOfTodayMs - prog.startTimeMs) / 3_600_000L).toInt().coerceIn(0, 24)
                        sportsLaterScored.add((baseScore + timeBonus + if (isSportCh) 20 else 5) to sCard)
                        addedSportForChannel += 1
                        if (addedSportForChannel >= 2) break
                    }
                }
            }
        }

        val tvNowItems = tvNowScored
            .sortedByDescending { it.first }
            .map { it.second }
            .distinctBy { it.id }
            .take(24)

        val tvPrimeTimeItems = tvPrimeScored
            .sortedByDescending { it.first }
            .map { it.second }
            .distinctBy { it.id }
            .take(24)

        val tvTodayItems = (tvNowItems.take(8) + tvTodayScored.sortedByDescending { it.first }.map { it.second })
            .distinctBy { it.id }
            .take(24)

        val activeSportsLiveNow = sportsNowScored
            .sortedByDescending { it.first }
            .map { it.second }
            .distinctBy { it.id }
            .take(16)

        // Sky Sport 251–259 channels without active live programming show the frameless transparent
        // Sky Sport standby card (NEVER a wrong Champions League logo from promo descriptions!).
        val activeSky25xNumbers = activeSportsLiveNow.mapNotNull { item ->
            SportMatchParser.parseSkySport25xNumber(item.channel.name, item.channel.categoryName)
        }.toHashSet()

        fun skyStandbyQualityScore(ch: Channel): Int {
            val upper = ch.name.uppercase(Locale.ROOT)
            var s = 0
            if (upper.contains("4K") || upper.contains("UHD")) s += 40
            else if (upper.contains("FHD")) s += 30
            else if (upper.contains("HD")) s += 20
            if (upper.contains("RAW") || upper.contains("50FPS")) s += 10
            if (upper.contains("BACKUP") || upper.contains("BAK")) s -= 15
            return s + channelPriority(ch)
        }

        val skyStandbyBestByNumber = LinkedHashMap<Int, Pair<Int, Channel>>()
        for (channel in sortedChannels) {
            if (channel.streamUrl.isBlank() || isExcludedEntertainmentOrCinema(channel)) continue
            val skyNum = SportMatchParser.parseSkySport25xNumber(channel.name, channel.categoryName) ?: continue
            if (skyNum in activeSky25xNumbers) continue
            val qScore = skyStandbyQualityScore(channel)
            val prev = skyStandbyBestByNumber[skyNum]
            if (prev == null || qScore > prev.first) {
                skyStandbyBestByNumber[skyNum] = qScore to channel
            }
        }

        val skyStandbyCards = skyStandbyBestByNumber.entries
            .sortedBy { it.key }
            .map { (skyNum, pair) ->
                val ch = pair.second
                HomeTvProgramCardModel(
                    id = "sky_standby_${skyNum}_${ch.streamId}",
                    channel = ch,
                    program = null,
                    nextProgram = null,
                    isLiveNow = false,
                    isSport = true,
                    sportDiscipline = null,
                    timeLabel = "",
                    progress = 0f,
                    isSkyStandby = true,
                    skyStandbyChannelNumber = skyNum
                )
            }

        val sportsLiveNow = activeSportsLiveNow + skyStandbyCards

        val sportsTodayLater = sportsLaterScored
            .sortedWith(
                compareBy<Pair<Int, HomeTvProgramCardModel>> { it.second.program?.startTimeMs ?: Long.MAX_VALUE }
                    .thenByDescending { it.first }
            )
            .map { it.second }
            .distinctBy { it.id }
            .take(18)

        val primarySportCategory = sportChannelsList
            .groupingBy { it.categoryName }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key

        val tvFallbackChannels = sortedChannels.distinctBy { it.id }.take(18)
        val distinctSportsFallback = sportChannelsList.distinctBy { it.id }
        val distinctFavChannels = favoriteChannels.distinctBy { it.id }
        val distinctFavMovies = favoriteMovies.distinctBy { it.id }
        val distinctFavSeries = favoriteSeries.distinctBy { it.id }

        // Continue Watching (unfinished VOD & Episodes, deduplicated per series)
        val continueWatching = buildContinueWatching(watchHistory)

        // Personalized Recommendations & Curated Highlights ("Suggerimenti e Consigli")
        val (personalizedPicks, curatedHighlights) = buildRecommendations(
            favoriteMovies = favoriteMovies,
            favoriteSeries = favoriteSeries,
            watchHistory = watchHistory,
            candidateMovies = candidateMovies,
            candidateSeries = candidateSeries,
            watchlistItems = watchlistItems,
            heroTmdbCache = heroTmdbCache
        )

        // Contextual Smart Tips ("Consigli di visione")
        val smartTips = buildSmartTips(
            continueWatching = continueWatching,
            tvNowItems = tvNowItems,
            tvPrimeTimeItems = tvPrimeTimeItems,
            sportsLiveNow = sportsLiveNow,
            sportsTodayLater = sportsTodayLater,
            sportsFallbackChannels = sportChannelsList,
            primarySportCategory = primarySportCategory,
            personalizedPicks = personalizedPicks,
            curatedHighlights = curatedHighlights,
            hasEpgData = hasEpgData,
            totalChannelsCount = totalChannelsCount,
            totalMoviesCount = totalMoviesCount,
            totalSeriesCount = totalSeriesCount
        )

        // Diverse "In onda adesso" carousel spanning all channel categories (not only sports)
        val liveOnAirCarouselItems = buildLiveOnAirCarousel(
            allLiveScored = tvNowScored,
            sortedChannels = sortedChannels,
            maxItems = 24
        )

        // Featured Home carousel: mixes diverse on-air live channels with random movies & TV series
        val featuredCarouselItems = buildFeaturedCarousel(
            liveChannels = liveOnAirCarouselItems,
            candidateMovies = candidateMovies,
            favoriteMovies = favoriteMovies,
            candidateSeries = candidateSeries,
            favoriteSeries = favoriteSeries,
            heroTmdbCache = heroTmdbCache,
            randomSeed = randomSeed,
            maxItems = 24
        )

        // Featured Hero Spotlight (kept in state for summary/tests)
        val heroSpotlight = buildHeroSpotlight(
            sportsLiveNow = sportsLiveNow,
            tvNowItems = tvNowItems,
            continueWatching = continueWatching,
            personalizedPicks = personalizedPicks,
            curatedHighlights = curatedHighlights,
            tvFallbackChannels = tvFallbackChannels,
            hasEpgData = hasEpgData
        )

        return HomeDashboardState(
            heroSpotlight = heroSpotlight,
            liveOnAirCarouselItems = liveOnAirCarouselItems.distinctBy { it.id },
            featuredCarouselItems = featuredCarouselItems.distinctBy { it.id },
            tvNowItems = tvNowItems,
            tvPrimeTimeItems = tvPrimeTimeItems,
            tvTodayItems = tvTodayItems,
            tvFallbackChannels = tvFallbackChannels,
            sportsLiveNow = sportsLiveNow,
            sportsTodayLater = sportsTodayLater,
            sportsFallbackChannels = distinctSportsFallback,
            primarySportCategoryName = primarySportCategory,
            hasEpgData = hasEpgData,
            continueWatching = continueWatching,
            favoriteChannels = distinctFavChannels,
            favoriteMovies = distinctFavMovies,
            favoriteSeries = distinctFavSeries,
            personalizedPicks = personalizedPicks.distinctBy { it.id },
            curatedHighlights = curatedHighlights.distinctBy { it.id },
            smartTips = smartTips.distinctBy { it.id },
            totalChannelsCount = totalChannelsCount,
            totalMoviesCount = totalMoviesCount,
            totalSeriesCount = totalSeriesCount
        )
    }

    private fun buildContinueWatching(watchHistory: List<WatchHistoryItem>): List<WatchHistoryItem> {
        val seenKeys = LinkedHashSet<String>()
        val result = ArrayList<WatchHistoryItem>()
        for (item in watchHistory) {
            if (item.contentType == MediaContentType.LIVE) continue
            // Only include titles where playback actually progressed past at least 1 second
            if (item.positionMs < 1_000L) continue
            // Skip effectively finished items (>= 96%)
            if (item.durationMs > 0L && item.progressFraction >= 0.96f) continue
            val dedupKey = if (item.contentType == MediaContentType.EPISODE) {
                "series_${item.parentSeriesId.ifBlank { item.contentId }}"
            } else {
                "vod_${item.contentId}"
            }
            if (seenKeys.add(dedupKey)) {
                result.add(item)
                if (result.size >= 12) break
            }
        }
        return result
    }

    private fun buildRecommendations(
        favoriteMovies: List<VodMovie>,
        favoriteSeries: List<TvSeries>,
        watchHistory: List<WatchHistoryItem>,
        candidateMovies: List<VodMovie>,
        candidateSeries: List<TvSeries>,
        watchlistItems: List<TmdbOnlineItem>,
        heroTmdbCache: Map<String, TmdbEnrichedDetails>
    ): Pair<List<HomeRecommendationCardModel>, List<HomeRecommendationCardModel>> {
        val favMovieIds = favoriteMovies.mapTo(HashSet()) { it.streamId }
        val favSeriesIds = favoriteSeries.mapTo(HashSet()) { it.seriesId }
        val watchedVodIds = watchHistory
            .filter { it.contentType == MediaContentType.VOD }
            .mapTo(HashSet()) { it.contentId }
        val watchedSeriesIds = watchHistory
            .filter { it.contentType == MediaContentType.EPISODE }
            .mapTo(HashSet()) { it.parentSeriesId.ifBlank { it.contentId } }

        // Extract user's preferred categories & genre tokens from favorites & watch history
        val preferredTokens = HashMap<String, Int>()
        fun addTasteToken(raw: String, weight: Int) {
            raw.split(",", "/", "|", "-", "•")
                .map { it.trim().lowercase() }
                .filter { it.length >= 3 && it != "tutti" && it != "film" && it != "serie" && it != "generale" }
                .forEach { token ->
                    preferredTokens[token] = (preferredTokens[token] ?: 0) + weight
                }
        }

        favoriteMovies.forEach { m ->
            addTasteToken(m.categoryName, 4)
            addTasteToken(m.genre, 5)
        }
        favoriteSeries.forEach { s ->
            addTasteToken(s.categoryName, 4)
            addTasteToken(s.genre, 5)
        }
        watchHistory.take(15).forEach { h ->
            addTasteToken(h.subtitle, 2)
        }

        val personalized = ArrayList<Pair<Double, HomeRecommendationCardModel>>()
        val curated = ArrayList<Pair<Double, HomeRecommendationCardModel>>()

        fun movieToCard(movie: VodMovie, reasonBadge: String): HomeRecommendationCardModel {
            val tmdb = heroTmdbCache["movie:${movie.profileId}:${movie.streamId}"]
            val rating = tmdb?.voteAverage?.takeIf { it > 0.0 } ?: movie.rating
            val year = tmdb?.releaseYear?.ifBlank { movie.releaseYear } ?: movie.releaseYear
            val subtitle = listOf(year, movie.genre.ifBlank { movie.categoryName })
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            return HomeRecommendationCardModel(
                id = "rec_vod_${movie.streamId}",
                title = movie.title,
                subtitle = subtitle,
                posterUrl = tmdb?.posterUrl?.ifBlank { movie.posterUrl } ?: movie.posterUrl,
                backdropUrl = tmdb?.backdropUrl?.ifBlank { movie.backdropUrl.ifBlank { movie.posterUrl } }
                    ?: movie.backdropUrl.ifBlank { movie.posterUrl },
                officialLogoUrl = tmdb?.officialLogoUrl.orEmpty(),
                rating = rating,
                releaseYear = year,
                reasonBadge = reasonBadge,
                typeLabel = "FILM",
                isFavorite = movie.isFavorite || movie.streamId in favMovieIds,
                target = HomeRecommendationTarget.Movie(movie)
            )
        }

        fun seriesToCard(series: TvSeries, reasonBadge: String): HomeRecommendationCardModel {
            val tmdb = heroTmdbCache["tv:${series.profileId}:${series.seriesId}"]
            val rating = tmdb?.voteAverage?.takeIf { it > 0.0 } ?: series.rating
            val year = tmdb?.releaseYear?.ifBlank { series.releaseYear } ?: series.releaseYear
            val subtitle = listOf(year, series.genre.ifBlank { series.categoryName })
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            return HomeRecommendationCardModel(
                id = "rec_ser_${series.seriesId}",
                title = series.title,
                subtitle = subtitle,
                posterUrl = tmdb?.posterUrl?.ifBlank { series.coverUrl } ?: series.coverUrl,
                backdropUrl = tmdb?.backdropUrl?.ifBlank { series.backdropUrl.ifBlank { series.coverUrl } }
                    ?: series.backdropUrl.ifBlank { series.coverUrl },
                officialLogoUrl = tmdb?.officialLogoUrl.orEmpty(),
                rating = rating,
                releaseYear = year,
                reasonBadge = reasonBadge,
                typeLabel = "SERIE TV",
                isFavorite = series.isFavorite || series.seriesId in favSeriesIds,
                target = HomeRecommendationTarget.Series(series)
            )
        }

        val uniqueMovies = candidateMovies.distinctBy { it.streamId }
        val uniqueSeries = candidateSeries.distinctBy { it.seriesId }

        for (movie in uniqueMovies) {
            val alreadySeen = movie.streamId in watchedVodIds
            val matchedToken = findBestTasteMatch(movie.genre, movie.categoryName, preferredTokens)
            val tasteScore = matchedToken?.second ?: 0
            val ratingScore = movie.rating.coerceIn(0.0, 10.0)
            val hasPosterBonus = if (movie.posterUrl.isNotBlank()) 2.0 else 0.0

            if (!alreadySeen && matchedToken != null && tasteScore > 0) {
                val badge = "Per te · ${matchedToken.first.replaceFirstChar { it.titlecase(Locale.ITALIAN) }}"
                personalized.add(
                    (tasteScore * 3.0 + ratingScore + hasPosterBonus) to movieToCard(movie, badge)
                )
            } else {
                val badge = when {
                    ratingScore >= 7.5 -> "Top ★ ${String.format(Locale.ITALIAN, "%.1f", ratingScore)}"
                    movie.addedAtSec > 0L -> "Novità"
                    else -> "Consigliato"
                }
                val freshnessBonus = if (movie.addedAtSec > 0L) 1.5 else 0.0
                val unseenBonus = if (!alreadySeen) 1.5 else 0.0
                curated.add((ratingScore * 2.0 + freshnessBonus + unseenBonus + hasPosterBonus) to movieToCard(movie, badge))
            }
        }

        for (series in uniqueSeries) {
            val alreadySeen = series.seriesId in watchedSeriesIds
            val matchedToken = findBestTasteMatch(series.genre, series.categoryName, preferredTokens)
            val tasteScore = matchedToken?.second ?: 0
            val ratingScore = series.rating.coerceIn(0.0, 10.0)
            val hasPosterBonus = if (series.coverUrl.isNotBlank()) 2.0 else 0.0

            if (!alreadySeen && matchedToken != null && tasteScore > 0) {
                val badge = "Per te · ${matchedToken.first.replaceFirstChar { it.titlecase(Locale.ITALIAN) }}"
                personalized.add(
                    (tasteScore * 3.0 + ratingScore + hasPosterBonus) to seriesToCard(series, badge)
                )
            } else {
                val badge = when {
                    ratingScore >= 7.5 -> "Serie ★ ${String.format(Locale.ITALIAN, "%.1f", ratingScore)}"
                    series.addedAtSec > 0L -> "Nuova Serie"
                    else -> "Da non perdere"
                }
                val freshnessBonus = if (series.addedAtSec > 0L) 1.5 else 0.0
                val unseenBonus = if (!alreadySeen) 1.5 else 0.0
                curated.add((ratingScore * 2.0 + freshnessBonus + unseenBonus + hasPosterBonus) to seriesToCard(series, badge))
            }
        }

        // Also surface saved TMDB watchlist items as "Da Vedere" suggestions
        watchlistItems.take(6).forEach { wl ->
            personalized.add(
                18.0 to HomeRecommendationCardModel(
                    id = "rec_wl_${wl.uniqueKey}",
                    title = wl.title,
                    subtitle = listOf(wl.releaseYear, if (wl.isMovie) "Film · Da vedere" else "Serie · Da vedere")
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    posterUrl = wl.posterUrl,
                    backdropUrl = wl.backdropUrl.ifBlank { wl.posterUrl },
                    rating = wl.voteAverage,
                    releaseYear = wl.releaseYear,
                    reasonBadge = "Da Vedere",
                    typeLabel = if (wl.isMovie) "FILM" else "SERIE TV",
                    isFavorite = false,
                    target = HomeRecommendationTarget.WatchlistOnline(wl)
                )
            )
        }

        val topPersonalized = personalized
            .sortedByDescending { it.first }
            .map { it.second }
            .distinctBy { it.id }
            .take(16)

        val personalizedIds = topPersonalized.mapTo(HashSet()) { it.id }
        val topCurated = curated
            .sortedByDescending { it.first }
            .map { it.second }
            .filterNot { it.id in personalizedIds }
            .distinctBy { it.id }
            .take(16)

        return topPersonalized to topCurated
    }

    private fun findBestTasteMatch(
        genre: String,
        category: String,
        preferredTokens: Map<String, Int>
    ): Pair<String, Int>? {
        if (preferredTokens.isEmpty()) return null
        val tokens = "$genre,$category"
            .split(",", "/", "|", "-", "•")
            .map { it.trim().lowercase() }
            .filter { it.length >= 3 }
        var best: Pair<String, Int>? = null
        for (token in tokens) {
            val weight = preferredTokens[token] ?: continue
            if (best == null || weight > best.second) {
                best = token to weight
            }
        }
        return best
    }

    private fun buildSmartTips(
        continueWatching: List<WatchHistoryItem>,
        tvNowItems: List<HomeTvProgramCardModel>,
        tvPrimeTimeItems: List<HomeTvProgramCardModel>,
        sportsLiveNow: List<HomeTvProgramCardModel>,
        sportsTodayLater: List<HomeTvProgramCardModel>,
        sportsFallbackChannels: List<Channel>,
        primarySportCategory: String?,
        personalizedPicks: List<HomeRecommendationCardModel>,
        curatedHighlights: List<HomeRecommendationCardModel>,
        hasEpgData: Boolean,
        totalChannelsCount: Int,
        totalMoviesCount: Int,
        totalSeriesCount: Int
    ): List<HomeSmartTip> {
        val tips = ArrayList<HomeSmartTip>()

        // 1. Resume watching tip
        continueWatching.firstOrNull()?.let { latest ->
            tips.add(
                HomeSmartTip(
                    id = "tip_resume_${latest.contentId}",
                    category = HomeTipCategory.RESUME,
                    title = "Riprendi \"${latest.title}\"",
                    description = "Torna esattamente al punto in cui ti eri fermato (${formatWatchProgressSummary(latest)}).",
                    actionLabel = "Riprendi ora",
                    action = HomeTipAction.ResumeWatching(latest)
                )
            )
        }

        // 2. Sports spotlight tip
        val topSport = sportsLiveNow.firstOrNull() ?: sportsTodayLater.firstOrNull()
        if (topSport != null && topSport.program != null) {
            val label = if (topSport.isLiveNow) "In diretta adesso" else "Oggi alle ${topSport.timeLabel.substringBefore(" –")}"
            tips.add(
                HomeSmartTip(
                    id = "tip_sport_${topSport.id}",
                    category = HomeTipCategory.SPORT,
                    title = topSport.program.title,
                    description = "$label su ${topSport.channel.name} · ${topSport.sportDiscipline ?: "Sport"}.",
                    actionLabel = if (topSport.isLiveNow) "Guarda live" else "Vai al canale",
                    action = HomeTipAction.PlayChannel(topSport.channel)
                )
            )
        } else if (!primarySportCategory.isNullOrBlank() && sportsFallbackChannels.isNotEmpty()) {
            tips.add(
                HomeSmartTip(
                    id = "tip_sport_cat",
                    category = HomeTipCategory.SPORT,
                    title = "Canali Sport pronti",
                    description = "Hai ${sportsFallbackChannels.size} canali sportivi nella categoria $primarySportCategory.",
                    actionLabel = "Apri Sport",
                    action = HomeTipAction.OpenLiveCategory(primarySportCategory)
                )
            )
        }

        // 3. Prime-time TV tip
        val primePick = tvPrimeTimeItems.firstOrNull { it.program != null } ?: tvNowItems.firstOrNull { it.program != null }
        if (primePick != null && primePick.program != null) {
            tips.add(
                HomeSmartTip(
                    id = "tip_prime_${primePick.id}",
                    category = HomeTipCategory.LIVE_TONIGHT,
                    title = primePick.program.title,
                    description = "Su ${primePick.channel.name} (${primePick.timeLabel}). Tocca per sintonizzarti subito.",
                    actionLabel = "Sintonizza",
                    action = HomeTipAction.PlayChannel(primePick.channel)
                )
            )
        }

        // 4. Top movie/series recommendation tip
        val topPick = personalizedPicks.firstOrNull { it.target !is HomeRecommendationTarget.WatchlistOnline }
            ?: curatedHighlights.firstOrNull()
        if (topPick != null) {
            val action = when (val t = topPick.target) {
                is HomeRecommendationTarget.Movie -> HomeTipAction.OpenMovie(t.movie.streamId)
                is HomeRecommendationTarget.Series -> HomeTipAction.OpenSeries(t.series.seriesId)
                is HomeRecommendationTarget.WatchlistOnline -> HomeTipAction.SwitchTab(HomeTab.DISCOVER)
            }
            tips.add(
                HomeSmartTip(
                    id = "tip_pick_${topPick.id}",
                    category = HomeTipCategory.FOR_YOU,
                    title = "Scelta consigliata: ${topPick.title}",
                    description = listOf(topPick.reasonBadge, topPick.subtitle)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    actionLabel = "Apri scheda",
                    action = action
                )
            )
        }

        // 5. EPG sync or TV Guide discovery tip
        if (!hasEpgData && totalChannelsCount > 0) {
            tips.add(
                HomeSmartTip(
                    id = "tip_sync_epg",
                    category = HomeTipCategory.SETUP,
                    title = "Attiva la Guida TV completa",
                    description = "Sincronizza l'EPG del tuo profilo per vedere tutti i programmi e gli eventi sportivi di oggi.",
                    actionLabel = "Aggiorna EPG",
                    action = HomeTipAction.SyncEpg
                )
            )
        } else if (hasEpgData) {
            tips.add(
                HomeSmartTip(
                    id = "tip_open_epg",
                    category = HomeTipCategory.EXPLORE,
                    title = "Palinsesto completo di oggi",
                    description = "Esplora la timeline interattiva di tutti i canali per pianificare la serata.",
                    actionLabel = "Apri Guida TV",
                    action = HomeTipAction.SwitchTab(HomeTab.EPG)
                )
            )
        }

        // 6. Online Discover / Sync tip if catalog is empty
        if (totalChannelsCount == 0 && totalMoviesCount == 0 && totalSeriesCount == 0) {
            tips.add(
                HomeSmartTip(
                    id = "tip_sync_profile",
                    category = HomeTipCategory.SETUP,
                    title = "Sincronizza la tua playlist",
                    description = "Scarica canali Live, Film e Serie TV dal profilo attivo per popolare la tua Home.",
                    actionLabel = "Sincronizza ora",
                    action = HomeTipAction.SyncProfile
                )
            )
        } else {
            tips.add(
                HomeSmartTip(
                    id = "tip_discover_online",
                    category = HomeTipCategory.EXPLORE,
                    title = "Scopri novità e classifiche",
                    description = "Cerca film, serie e attori su TMDB e controlla subito se sono nel tuo catalogo.",
                    actionLabel = "Cerca online",
                    action = HomeTipAction.SwitchTab(HomeTab.DISCOVER)
                )
            )
        }

        return tips.take(5)
    }

    private fun buildHeroSpotlight(
        sportsLiveNow: List<HomeTvProgramCardModel>,
        tvNowItems: List<HomeTvProgramCardModel>,
        continueWatching: List<WatchHistoryItem>,
        personalizedPicks: List<HomeRecommendationCardModel>,
        curatedHighlights: List<HomeRecommendationCardModel>,
        tvFallbackChannels: List<Channel>,
        hasEpgData: Boolean
    ): HomeHeroSpotlight? {
        // Priority 1: Live Sports event currently on air
        sportsLiveNow.firstOrNull()?.let { sport ->
            val prog = sport.program
            return HomeHeroSpotlight(
                badge = "SPORT IN DIRETTA · ${(sport.sportDiscipline ?: "LIVE").uppercase(Locale.ITALIAN)}",
                isLive = true,
                title = prog?.title?.ifBlank { sport.channel.name } ?: sport.channel.name,
                subtitle = "${sport.channel.name} · ${sport.timeLabel}",
                description = prog?.description?.ifBlank {
                    sport.nextProgram?.let { "A seguire: ${it.title}" }
                        ?: "Evento sportivo in onda adesso su ${sport.channel.name}."
                } ?: "Evento sportivo in onda adesso su ${sport.channel.name}.",
                imageUrl = "",
                logoUrl = sport.channel.logoUrl,
                progress = sport.progress,
                primaryActionLabel = "Guarda in diretta",
                primaryAction = HomeTipAction.PlayChannel(sport.channel),
                secondaryActionLabel = "Guida TV",
                secondaryAction = HomeTipAction.SwitchTab(HomeTab.EPG)
            )
        }

        // Priority 2: Most recent unfinished Movie/Episode
        continueWatching.firstOrNull()?.let { item ->
            return HomeHeroSpotlight(
                badge = "CONTINUA A GUARDARE",
                isLive = false,
                title = item.title,
                subtitle = listOf(item.subtitle, formatWatchProgressSummary(item))
                    .filter { it.isNotBlank() }
                    .joinToString(" · "),
                description = "Riprendi esattamente dal punto in cui avevi interrotto la visione.",
                imageUrl = item.posterUrl,
                progress = if (item.durationMs > 0L) item.progressFraction.coerceIn(0.03f, 1f) else null,
                primaryActionLabel = "Riprendi ora",
                primaryAction = HomeTipAction.ResumeWatching(item),
                secondaryActionLabel = "Visti di recente",
                secondaryAction = HomeTipAction.SwitchTab(HomeTab.RECENTS)
            )
        }

        // Priority 3: Top On-Air TV Program
        tvNowItems.firstOrNull()?.let { live ->
            val prog = live.program
            return HomeHeroSpotlight(
                badge = "IN ONDA ADESSO",
                isLive = true,
                title = prog?.title?.ifBlank { live.channel.name } ?: live.channel.name,
                subtitle = "${live.channel.name} · ${live.timeLabel}",
                description = prog?.description?.ifBlank {
                    live.nextProgram?.let { "A seguire: ${it.title}" }
                        ?: "Programma in diretta su ${live.channel.name}."
                } ?: "Programma in diretta su ${live.channel.name}.",
                imageUrl = "",
                logoUrl = live.channel.logoUrl,
                progress = live.progress,
                primaryActionLabel = "Guarda ora",
                primaryAction = HomeTipAction.PlayChannel(live.channel),
                secondaryActionLabel = "Guida TV",
                secondaryAction = HomeTipAction.SwitchTab(HomeTab.EPG)
            )
        }

        // Priority 4: Top Recommended Movie or Series
        val topRec = personalizedPicks.firstOrNull { it.target !is HomeRecommendationTarget.WatchlistOnline }
            ?: curatedHighlights.firstOrNull()
        if (topRec != null) {
            val action = when (val t = topRec.target) {
                is HomeRecommendationTarget.Movie -> HomeTipAction.OpenMovie(t.movie.streamId)
                is HomeRecommendationTarget.Series -> HomeTipAction.OpenSeries(t.series.seriesId)
                is HomeRecommendationTarget.WatchlistOnline -> HomeTipAction.SwitchTab(HomeTab.DISCOVER)
            }
            return HomeHeroSpotlight(
                badge = "${topRec.typeLabel} · ${topRec.reasonBadge.uppercase(Locale.ITALIAN)}",
                isLive = false,
                title = topRec.title,
                subtitle = topRec.subtitle,
                description = "Selezionato per te dal tuo catalogo personale.",
                imageUrl = topRec.backdropUrl.ifBlank { topRec.posterUrl },
                primaryActionLabel = "Apri scheda",
                primaryAction = action,
                secondaryActionLabel = if (!hasEpgData) "Aggiorna EPG" else "Esplora Film",
                secondaryAction = if (!hasEpgData) HomeTipAction.SyncEpg else HomeTipAction.SwitchTab(HomeTab.VOD)
            )
        }

        // Priority 5: First available live channel
        tvFallbackChannels.firstOrNull()?.let { ch ->
            return HomeHeroSpotlight(
                badge = "TV IN DIRETTA",
                isLive = true,
                title = ch.name,
                subtitle = ch.categoryName,
                description = "Sintonizzati subito sul canale o aggiorna la Guida TV per scoprire il palinsesto di oggi.",
                imageUrl = "",
                logoUrl = ch.logoUrl,
                primaryActionLabel = "Guarda canale",
                primaryAction = HomeTipAction.PlayChannel(ch),
                secondaryActionLabel = "Aggiorna EPG",
                secondaryAction = HomeTipAction.SyncEpg
            )
        }

        return null
    }

    /**
     * Builds a balanced, multi-category carousel of channels currently on air so that
     * Entertainment, Cinema, News, Documentaries, Series, Kids, and Sport all surface together
     * instead of sports channels dominating the top of the Home screen.
     */
    private fun buildLiveOnAirCarousel(
        allLiveScored: List<Pair<Int, HomeTvProgramCardModel>>,
        sortedChannels: List<Channel>,
        maxItems: Int = 24
    ): List<HomeTvProgramCardModel> {
        val result = ArrayList<HomeTvProgramCardModel>(maxItems)
        val seenStreamIds = HashSet<String>()

        fun bucketKey(channel: Channel, isSport: Boolean): String {
            if (isSport) return "__sport__"
            val normalized = channel.categoryName.trim().lowercase(Locale.ITALIAN)
            return normalized.ifBlank { "__generali__" }
        }

        fun interleaveBuckets(
            buckets: LinkedHashMap<String, ArrayDeque<HomeTvProgramCardModel>>,
            targetLimit: Int
        ) {
            if (buckets.isEmpty() || result.size >= targetLimit) return
            val orderedKeys = ArrayList<String>(buckets.size)
            val nonSportKeys = buckets.keys.filter { it != "__sport__" }
            val hasSport = buckets.containsKey("__sport__")

            // Show at least the top 2 non-sport categories first, then interleave sport naturally
            if (nonSportKeys.size >= 2 && hasSport) {
                orderedKeys.add(nonSportKeys[0])
                orderedKeys.add(nonSportKeys[1])
                orderedKeys.add("__sport__")
                for (i in 2 until nonSportKeys.size) {
                    orderedKeys.add(nonSportKeys[i])
                }
            } else {
                orderedKeys.addAll(nonSportKeys)
                if (hasSport) orderedKeys.add("__sport__")
            }

            var progressed = true
            while (progressed && result.size < targetLimit) {
                progressed = false
                for (key in orderedKeys) {
                    val queue = buckets[key] ?: continue
                    while (queue.isNotEmpty()) {
                        val candidate = queue.removeFirst()
                        if (seenStreamIds.add(candidate.channel.streamId)) {
                            result.add(candidate)
                            progressed = true
                            break
                        }
                    }
                    if (result.size >= targetLimit) break
                }
            }
        }

        // Phase 1: Interleave channels with live EPG programs currently airing across all categories
        if (allLiveScored.isNotEmpty()) {
            val epgBuckets = LinkedHashMap<String, ArrayDeque<HomeTvProgramCardModel>>()
            val sortedLive = allLiveScored.sortedByDescending { it.first }
            for ((_, card) in sortedLive) {
                val key = bucketKey(card.channel, card.isSport)
                epgBuckets.getOrPut(key) { ArrayDeque() }.addLast(card)
            }
            interleaveBuckets(epgBuckets, maxItems)
        }

        // Phase 2: If fewer than 16 channels had live EPG data (or EPG is not synced yet),
        // supplement with diverse live channels across categories so the carousel is always rich.
        if (result.size < minOf(16, maxItems) && sortedChannels.isNotEmpty()) {
            val fallbackBuckets = LinkedHashMap<String, ArrayDeque<HomeTvProgramCardModel>>()
            for (channel in sortedChannels) {
                if (channel.streamId in seenStreamIds) continue
                val isSport = isSportsChannel(channel)
                val key = bucketKey(channel, isSport)
                val queue = fallbackBuckets.getOrPut(key) { ArrayDeque() }
                if (queue.size >= 6) continue
                val card = HomeTvProgramCardModel(
                    id = "carousel_live_${channel.streamId}",
                    channel = channel,
                    program = null,
                    nextProgram = null,
                    isLiveNow = true,
                    isSport = isSport,
                    sportDiscipline = if (isSport) detectSportDiscipline(channel, null) else null,
                    timeLabel = channel.categoryName.ifBlank { "In diretta" },
                    progress = 0f
                )
                queue.addLast(card)
            }
            interleaveBuckets(fallbackBuckets, maxItems)
        }

        return result
    }

    /**
     * Interleaves the diverse on-air live channels with randomly selected Movies and TV Series
     * from the library (pattern: 2 live channels -> 1 movie -> 2 live channels -> 1 series ...).
     */
    private fun buildFeaturedCarousel(
        liveChannels: List<HomeTvProgramCardModel>,
        candidateMovies: List<VodMovie>,
        favoriteMovies: List<VodMovie>,
        candidateSeries: List<TvSeries>,
        favoriteSeries: List<TvSeries>,
        heroTmdbCache: Map<String, TmdbEnrichedDetails>,
        randomSeed: Long,
        maxItems: Int = 24
    ): List<HomeFeaturedCarouselItem> {
        val moviePool = (candidateMovies + favoriteMovies).distinctBy { it.streamId }
        val seriesPool = (candidateSeries + favoriteSeries).distinctBy { it.seriesId }

        val movieRnd = kotlin.random.Random(randomSeed)
        val seriesRnd = kotlin.random.Random(randomSeed xor 0x5DEECE66DL)

        val pickedMovies = moviePool
            .shuffled(movieRnd)
            .take(5)
            .map { movie ->
                val tmdb = heroTmdbCache["movie:${movie.profileId}:${movie.streamId}"]
                val rating = tmdb?.voteAverage?.takeIf { it > 0.0 } ?: movie.rating
                val year = tmdb?.releaseYear?.ifBlank { movie.releaseYear } ?: movie.releaseYear
                val poster = tmdb?.posterUrl?.ifBlank { movie.posterUrl } ?: movie.posterUrl
                val backdrop = tmdb?.backdropUrl?.ifBlank { movie.backdropUrl.ifBlank { poster } }
                    ?: movie.backdropUrl.ifBlank { poster }
                val subtitle = listOf(year, movie.genre.ifBlank { movie.categoryName })
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                    .ifBlank { "Film nel tuo catalogo" }
                HomeFeaturedCarouselItem.Movie(
                    movie = movie,
                    backdropUrl = backdrop,
                    posterUrl = poster,
                    rating = rating,
                    releaseYear = year,
                    subtitle = subtitle,
                    officialLogoUrl = tmdb?.officialLogoUrl.orEmpty(),
                    overview = tmdb?.overview?.ifBlank { movie.plot } ?: movie.plot
                )
            }

        val pickedSeries = seriesPool
            .shuffled(seriesRnd)
            .take(5)
            .map { series ->
                val tmdb = heroTmdbCache["tv:${series.profileId}:${series.seriesId}"]
                val rating = tmdb?.voteAverage?.takeIf { it > 0.0 } ?: series.rating
                val year = tmdb?.releaseYear?.ifBlank { series.releaseYear } ?: series.releaseYear
                val poster = tmdb?.posterUrl?.ifBlank { series.coverUrl } ?: series.coverUrl
                val backdrop = tmdb?.backdropUrl?.ifBlank { series.backdropUrl.ifBlank { poster } }
                    ?: series.backdropUrl.ifBlank { poster }
                val subtitle = listOf(year, series.genre.ifBlank { series.categoryName })
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                    .ifBlank { "Serie TV nel tuo catalogo" }
                HomeFeaturedCarouselItem.Series(
                    series = series,
                    backdropUrl = backdrop,
                    posterUrl = poster,
                    rating = rating,
                    releaseYear = year,
                    subtitle = subtitle,
                    officialLogoUrl = tmdb?.officialLogoUrl.orEmpty(),
                    overview = tmdb?.overview?.ifBlank { series.plot } ?: series.plot
                )
            }

        val mediaQueue = ArrayDeque<HomeFeaturedCarouselItem>(pickedMovies.size + pickedSeries.size)
        val maxMedia = maxOf(pickedMovies.size, pickedSeries.size)
        for (i in 0 until maxMedia) {
            pickedMovies.getOrNull(i)?.let { mediaQueue.addLast(it) }
            pickedSeries.getOrNull(i)?.let { mediaQueue.addLast(it) }
        }

        val liveQueue = ArrayDeque<HomeFeaturedCarouselItem>(liveChannels.size)
        liveChannels.forEach { liveQueue.addLast(HomeFeaturedCarouselItem.LiveChannel(it)) }

        val combined = ArrayList<HomeFeaturedCarouselItem>(maxItems)
        var liveBurst = 0
        while (combined.size < maxItems && (liveQueue.isNotEmpty() || mediaQueue.isNotEmpty())) {
            if (liveQueue.isNotEmpty() && (liveBurst < 2 || mediaQueue.isEmpty())) {
                combined.add(liveQueue.removeFirst())
                liveBurst += 1
            } else if (mediaQueue.isNotEmpty()) {
                combined.add(mediaQueue.removeFirst())
                liveBurst = 0
            }
        }

        return combined
    }
}
