package com.example.domain.model

enum class SportBroadcaster {
    DAZN,
    SKY,
    PRIME_VIDEO,
    APPLE_TV_MLS,
    COMO_TV,
    TNT_SPORTS,
    BEIN_SPORTS,
    MOVISTAR,
    CANAL_PLUS,
    ESPN,
    FOX_SPORTS,
    PARAMOUNT,
    EUROSPORT,
    RAI_SPORT,
    MEDIASET,
    SPORTITALIA,
    FOREIGN_SPORT,
    OTHER
}

enum class SportCategory {
    FOOTBALL,
    BASKETBALL,
    VOLLEYBALL,
    RUGBY,
    HOCKEY,
    AMERICAN_FOOTBALL,
    BASEBALL,
    HANDBALL,
    MOTORSPORT,
    TENNIS,
    COMBAT,
    OTHER
}

data class ParsedSportMatch(
    val homeTeam: String,
    val awayTeam: String,
    val homeSearchQuery: String,
    val awaySearchQuery: String,
    val competitionLabel: String,
    val broadcaster: SportBroadcaster,
    val broadcasterLabel: String = "",
    val homePrimaryColorArgb: Long,
    val homeSecondaryColorArgb: Long,
    val awayPrimaryColorArgb: Long,
    val awaySecondaryColorArgb: Long,
    val sportCategory: SportCategory = SportCategory.FOOTBALL
)

data class SportTeamArtwork(
    val query: String,
    val badgeUrl: String,
    val stadiumUrl: String = "",
    val teamName: String = "",
    val primaryColorArgb: Long? = null,
    val secondaryColorArgb: Long? = null,
    val leagueBadgeUrl: String = "",
    val leagueDarkBadgeUrl: String = ""
)

data class SportMatchArtwork(
    val matchKey: String,
    val match: ParsedSportMatch,
    val homeBadgeUrl: String = "",
    val awayBadgeUrl: String = "",
    val competitionBadgeUrl: String = "",
    val competitionDarkBadgeUrl: String = "",
    val stadiumBackdropUrl: String = "",
    val homePrimaryColorArgb: Long? = null,
    val homeSecondaryColorArgb: Long? = null,
    val awayPrimaryColorArgb: Long? = null,
    val awaySecondaryColorArgb: Long? = null
)
