package com.example.domain.model

import com.squareup.moshi.JsonClass

enum class MediaServerType(val label: String, val defaultPortHint: String) {
    JELLYFIN("Jellyfin", "http://192.168.1.10:8096"),
    EMBY("Emby", "http://192.168.1.10:8096"),
    PLEX("Plex", "http://192.168.1.10:32400")
}

@JsonClass(generateAdapter = true)
data class PersonalMediaServerConfig(
    val id: String,
    val name: String,
    val type: MediaServerType = MediaServerType.JELLYFIN,
    val serverUrl: String,
    val apiToken: String,
    val userId: String = "",
    val enabled: Boolean = true
)

data class PersonalServerTestResult(
    val success: Boolean,
    val serverName: String = "",
    val resolvedUserId: String = "",
    val message: String
)

data class PersonalMediaItem(
    val id: String,
    val serverId: String,
    val serverName: String,
    val serverType: MediaServerType,
    val title: String,
    val subtitle: String = "",
    val overview: String = "",
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val releaseYear: String = "",
    val rating: Double = 0.0,
    val runtimeMinutes: Int = 0,
    val mediaType: String = "movie", // "movie" or "series"
    val streamUrl: String = "",
    val isSeries: Boolean = false
) {
    val uniqueKey: String get() = "${serverId}_${mediaType}_$id"
}

data class PersonalMediaEpisode(
    val id: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val overview: String = "",
    val thumbnailUrl: String = "",
    val runtimeMinutes: Int = 0,
    val streamUrl: String
)

enum class ArchiveCategoryFilter(val label: String, val collectionClause: String) {
    ALL(
        "Tutti i classici",
        "collection:(feature_films OR classic_tv OR animationandcartoons OR sci_fi_horror OR comedy_films OR documentaryfilms)"
    ),
    FEATURE_FILMS("Film", "collection:(feature_films)"),
    SCI_FI("Sci-Fi & Horror", "collection:(sci_fi_horror)"),
    COMEDY("Commedia", "collection:(comedy_films)"),
    ANIMATION("Animazione", "collection:(animationandcartoons)"),
    DOCUMENTARIES("Documentari", "collection:(documentaryfilms)")
}

data class PublicDomainItem(
    val identifier: String,
    val title: String,
    val creator: String = "",
    val year: String = "",
    val description: String = "",
    val downloads: Long = 0L,
    val runtime: String = "",
    val posterUrl: String = "",
    val collectionLabel: String = "Pubblico Dominio"
)

data class PublicDomainStreamInfo(
    val identifier: String,
    val title: String,
    val streamUrl: String,
    val formatLabel: String = "MP4",
    val durationLabel: String = "",
    val fileSizeMb: Int = 0
)

data class TmdbGenreOption(
    val id: Int,
    val name: String
) {
    companion object {
        val DEFAULT_MOVIE_GENRES = listOf(
            TmdbGenreOption(28, "Azione"),
            TmdbGenreOption(12, "Avventura"),
            TmdbGenreOption(16, "Animazione"),
            TmdbGenreOption(35, "Commedia"),
            TmdbGenreOption(80, "Crime"),
            TmdbGenreOption(99, "Documentario"),
            TmdbGenreOption(18, "Dramma"),
            TmdbGenreOption(14, "Fantasy"),
            TmdbGenreOption(27, "Horror"),
            TmdbGenreOption(878, "Fantascienza"),
            TmdbGenreOption(53, "Thriller")
        )

        val DEFAULT_TV_GENRES = listOf(
            TmdbGenreOption(10759, "Azione & Avventura"),
            TmdbGenreOption(16, "Animazione"),
            TmdbGenreOption(35, "Commedia"),
            TmdbGenreOption(80, "Crime"),
            TmdbGenreOption(99, "Documentario"),
            TmdbGenreOption(18, "Dramma"),
            TmdbGenreOption(9648, "Mistero"),
            TmdbGenreOption(10765, "Sci-Fi & Fantasy")
        )
    }
}

enum class OnlineSortOption(
    val label: String,
    val movieSortParam: String,
    val tvSortParam: String
) {
    TRENDING("Tendenze", "popularity.desc", "popularity.desc"),
    POPULAR("Più popolari", "popularity.desc", "popularity.desc"),
    TOP_RATED("Voto più alto", "vote_average.desc", "vote_average.desc"),
    NEWEST("Più recenti", "primary_release_date.desc", "first_air_date.desc")
}

enum class OnlineYearOption(
    val label: String,
    val exactYear: Int? = null,
    val minDate: String? = null,
    val maxDate: String? = null
) {
    ALL("Tutti gli anni"),
    Y_2026("2026", exactYear = 2026),
    Y_2025("2025", exactYear = 2025),
    Y_2024("2024", exactYear = 2024),
    DECADE_2020("2020–2026", minDate = "2020-01-01", maxDate = "2026-12-31"),
    DECADE_2010("2010–2019", minDate = "2010-01-01", maxDate = "2019-12-31"),
    DECADE_2000("2000–2009", minDate = "2000-01-01", maxDate = "2009-12-31"),
    CLASSIC("Prima del 2000", maxDate = "1999-12-31")
}

data class OnlineDiscoverFilters(
    val genreId: Int? = null,
    val yearOption: OnlineYearOption = OnlineYearOption.ALL,
    val sortOption: OnlineSortOption = OnlineSortOption.TRENDING,
    val selectedPersonId: Int? = null,
    val selectedPersonName: String = ""
) {
    val hasActiveDiscoverCriteria: Boolean
        get() = genreId != null ||
            yearOption != OnlineYearOption.ALL ||
            sortOption != OnlineSortOption.TRENDING ||
            selectedPersonId != null
}

data class TmdbPersonSummary(
    val personId: Int,
    val name: String,
    val profileUrl: String = "",
    val knownForDepartment: String = "",
    val knownForTitles: List<String> = emptyList(),
    val popularity: Double = 0.0
)
