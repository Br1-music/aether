package com.example.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.ui.home.HomeTab
import java.util.Locale

/**
 * Supported UI languages in Aether.
 *
 * [SYSTEM] is intentionally placed FIRST in the enum so every language picker always presents
 * the currently active OS/system language at the very top of the list, followed by 42 explicit
 * world languages covering Europe, Americas, Middle East, and Asia (including RTL support).
 */
enum class AetherLanguage(
    val tag: String,
    val nativeName: String,
    val englishName: String,
    val tmdbLocale: String,
    val isRtl: Boolean = false
) {
    SYSTEM("system", "Sistema", "System default", ""),
    ITALIAN("it", "Italiano", "Italian", "it-IT"),
    ENGLISH("en", "English", "English", "en-US"),
    SPANISH("es", "Español", "Spanish", "es-ES"),
    FRENCH("fr", "Français", "French", "fr-FR"),
    GERMAN("de", "Deutsch", "German", "de-DE"),
    PORTUGUESE("pt", "Português", "Portuguese", "pt-PT"),
    PORTUGUESE_BR("pt-BR", "Português (Brasil)", "Portuguese (Brazil)", "pt-BR"),
    DUTCH("nl", "Nederlands", "Dutch", "nl-NL"),
    POLISH("pl", "Polski", "Polish", "pl-PL"),
    ROMANIAN("ro", "Română", "Romanian", "ro-RO"),
    TURKISH("tr", "Türkçe", "Turkish", "tr-TR"),
    RUSSIAN("ru", "Русский", "Russian", "ru-RU"),
    UKRAINIAN("uk", "Українська", "Ukrainian", "uk-UA"),
    GREEK("el", "Ελληνικά", "Greek", "el-GR"),
    ARABIC("ar", "العربية", "Arabic", "ar-SA", isRtl = true),
    HEBREW("he", "עברית", "Hebrew", "he-IL", isRtl = true),
    HINDI("hi", "हिन्दी", "Hindi", "hi-IN"),
    JAPANESE("ja", "日本語", "Japanese", "ja-JP"),
    KOREAN("ko", "한국어", "Korean", "ko-KR"),
    CHINESE_SIMPLIFIED("zh-CN", "中文 (简体)", "Chinese (Simplified)", "zh-CN"),
    CHINESE_TRADITIONAL("zh-TW", "中文 (繁體)", "Chinese (Traditional)", "zh-TW"),
    SWEDISH("sv", "Svenska", "Swedish", "sv-SE"),
    NORWEGIAN("nb", "Norsk", "Norwegian", "nb-NO"),
    DANISH("da", "Dansk", "Danish", "da-DK"),
    FINNISH("fi", "Suomi", "Finnish", "fi-FI"),
    CZECH("cs", "Čeština", "Czech", "cs-CZ"),
    SLOVAK("sk", "Slovenčina", "Slovak", "sk-SK"),
    HUNGARIAN("hu", "Magyar", "Hungarian", "hu-HU"),
    CROATIAN("hr", "Hrvatski", "Croatian", "hr-HR"),
    SERBIAN("sr", "Srpski", "Serbian", "sr-RS"),
    BULGARIAN("bg", "Български", "Bulgarian", "bg-BG"),
    ALBANIAN("sq", "Shqip", "Albanian", "sq-AL"),
    CATALAN("ca", "Català", "Catalan", "ca-ES"),
    SLOVENIAN("sl", "Slovenščina", "Slovenian", "sl-SI"),
    INDONESIAN("id", "Bahasa Indonesia", "Indonesian", "id-ID"),
    MALAY("ms", "Bahasa Melayu", "Malay", "ms-MY"),
    VIETNAMESE("vi", "Tiếng Việt", "Vietnamese", "vi-VN"),
    THAI("th", "ไทย", "Thai", "th-TH"),
    FILIPINO("fil", "Filipino", "Filipino", "tl-PH"),
    ESTONIAN("et", "Eesti", "Estonian", "et-EE"),
    LATVIAN("lv", "Latviešu", "Latvian", "lv-LV"),
    LITHUANIAN("lt", "Lietuvių", "Lithuanian", "lt-LT");

    /**
     * Resolves [SYSTEM] to the concrete [AetherLanguage] matching [systemLocale],
     * or returns `this` for any explicitly selected language.
     */
    fun resolveEffective(systemLocale: Locale = Locale.getDefault()): AetherLanguage {
        if (this != SYSTEM) return this
        return matchSystemLocale(systemLocale)
    }

    fun toJavaLocale(systemLocale: Locale = Locale.getDefault()): Locale {
        val effective = resolveEffective(systemLocale)
        return when (effective) {
            PORTUGUESE_BR -> Locale("pt", "BR")
            CHINESE_SIMPLIFIED -> Locale.SIMPLIFIED_CHINESE
            CHINESE_TRADITIONAL -> Locale.TRADITIONAL_CHINESE
            else -> Locale(effective.tag)
        }
    }

    fun resolveTmdbLocale(systemLocale: Locale = Locale.getDefault()): String {
        val effective = resolveEffective(systemLocale)
        return effective.tmdbLocale.ifBlank { "en-US" }
    }

    companion object {
        fun fromTag(rawTag: String?): AetherLanguage {
            val cleaned = rawTag?.trim().orEmpty()
            if (cleaned.isEmpty() || cleaned.equals(SYSTEM.tag, ignoreCase = true)) {
                return SYSTEM
            }
            entries.firstOrNull { it.tag.equals(cleaned, ignoreCase = true) }?.let { return it }
            val primary = cleaned.substringBefore('-').substringBefore('_').lowercase(Locale.ROOT)
            return entries.firstOrNull { it != SYSTEM && it.tag.lowercase(Locale.ROOT) == primary }
                ?: SYSTEM
        }

        fun matchSystemLocale(locale: Locale = Locale.getDefault()): AetherLanguage {
            val lang = locale.language.lowercase(Locale.ROOT)
            val country = locale.country.uppercase(Locale.ROOT)
            val script = locale.script.lowercase(Locale.ROOT)
            return when (lang) {
                "it" -> ITALIAN
                "en" -> ENGLISH
                "es" -> SPANISH
                "fr" -> FRENCH
                "de" -> GERMAN
                "pt" -> if (country == "BR") PORTUGUESE_BR else PORTUGUESE
                "nl" -> DUTCH
                "pl" -> POLISH
                "ro", "mo" -> ROMANIAN
                "tr" -> TURKISH
                "ru" -> RUSSIAN
                "uk" -> UKRAINIAN
                "el" -> GREEK
                "ar" -> ARABIC
                "he", "iw" -> HEBREW
                "hi" -> HINDI
                "ja" -> JAPANESE
                "ko" -> KOREAN
                "zh" -> if (country in setOf("TW", "HK", "MO") || script == "hant") {
                    CHINESE_TRADITIONAL
                } else {
                    CHINESE_SIMPLIFIED
                }
                "sv" -> SWEDISH
                "nb", "nn", "no" -> NORWEGIAN
                "da" -> DANISH
                "fi" -> FINNISH
                "cs" -> CZECH
                "sk" -> SLOVAK
                "hu" -> HUNGARIAN
                "hr" -> CROATIAN
                "sr" -> SERBIAN
                "bg" -> BULGARIAN
                "sq" -> ALBANIAN
                "ca" -> CATALAN
                "sl" -> SLOVENIAN
                "id", "in" -> INDONESIAN
                "ms" -> MALAY
                "vi" -> VIETNAMESE
                "th" -> THAI
                "fil", "tl" -> FILIPINO
                "et" -> ESTONIAN
                "lv" -> LATVIAN
                "lt" -> LITHUANIAN
                else -> ENGLISH
            }
        }

        fun systemDisplayName(systemLocale: Locale = Locale.getDefault()): String {
            val matched = matchSystemLocale(systemLocale)
            val raw = systemLocale.getDisplayLanguage(systemLocale)
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(systemLocale) else it.toString() }
            return matched.nativeName.ifBlank { raw.ifBlank { "English" } }
        }
    }
}

/**
 * Complete localized UI string dictionary for Aether.
 * Every field has an Italian default matching Aether's original copy and authentic translations
 * for all 42 supported world languages in [AetherTranslations].
 */
data class AetherStrings(
    val language: AetherLanguage = AetherLanguage.ITALIAN,
    // Navigation & Sidebar
    val navHome: String = "Home",
    val navLive: String = "TV in diretta",
    val navVod: String = "Film",
    val navSeries: String = "Serie TV",
    val navDiscover: String = "Cerca online",
    val navEpg: String = "Guida TV",
    val navFavorites: String = "La mia lista",
    val navRecents: String = "Recenti",
    val settings: String = "Impostazioni",
    val sync: String = "Sincronizza",
    val changePlaylist: String = "Cambia playlist",
    val profiles: String = "Profili",
    // Common Actions
    val back: String = "Indietro",
    val close: String = "Chiudi",
    val search: String = "Cerca",
    val cancel: String = "Annulla",
    val save: String = "Salva",
    val all: String = "Tutto",
    val allChannels: String = "Tutti",
    val favorites: String = "Preferiti",
    val categories: String = "Categorie",
    val sortAndFilter: String = "Ordina e filtra",
    val resetFilters: String = "Azzera filtri",
    val openDetails: String = "Apri dettagli",
    val play: String = "Riproduci",
    val resume: String = "Riprendi",
    val restart: String = "Ricomincia",
    val trailer: String = "Trailer",
    val watchTrailer: String = "Guarda Trailer",
    val searchInMovies: String = "Cerca nei tuoi Film",
    val searchInSeries: String = "Cerca nelle tue Serie",
    val saveToCollection: String = "Salva nella Raccolta",
    val savedInCollection: String = "Nella Raccolta",
    val testConnection: String = "Testa connessione",
    val retry: String = "Riprova",
    // Home & Catalog
    val whatsOnTvToday: String = "Cosa c'è in TV oggi",
    val sportsOnAirToday: String = "Sport in onda oggi",
    val yourFavorites: String = "I tuoi Preferiti",
    val suggestionsAndTips: String = "Suggerimenti e Consigli",
    val continueWatching: String = "Continua a guardare",
    val episodes: String = "Episodi",
    val similar: String = "Simili",
    val details: String = "Dettagli",
    // Live TV, EPG & Player
    val onAir: String = "IN ONDA",
    val upNext: String = "A SEGUIRE",
    val after: String = "DOPO",
    val paused: String = "IN PAUSA",
    val timeshifted: String = "IN DIFFERITA",
    val fromBeginning: String = "DALL'INIZIO",
    val liveNow: String = "Diretta",
    val syncEpg: String = "Aggiorna EPG",
    val channels: String = "Canali",
    val audioAndSubtitles: String = "Audio / Sub",
    val speed: String = "Velocità",
    val sleepTimer: String = "Timer",
    val aspectRatio: String = "Formato",
    val returnToTitle: String = "Torna al titolo",
    val nextEpisode: String = "Prossimo episodio",
    // Profiles & Onboarding
    val whoIsWatching: String = "Chi sta guardando?",
    val addSourceTitle: String = "Aggiungi la tua sorgente",
    val xtreamLogin: String = "Accedi con Xtream",
    val importM3u: String = "Importa playlist M3U",
    // Settings
    val languageSectionTitle: String = "Lingua dell'interfaccia",
    val languageSectionSubtitle: String = "Scegli la lingua dell'app o usa automaticamente quella del sistema",
    val systemLanguageOption: String = "Lingua di sistema",
    val chooseLanguage: String = "Cambia lingua",
    val languagePickerTitle: String = "Seleziona lingua",
    val languageSystemBadge: String = "Sistema in uso",
    val activeProfileSingular: String = "profilo attivo",
    val activeProfilesPlural: String = "profili configurati",
    val tapToSwitchOrManage: String = "Tocca per cambiare o gestire",
    val autoSyncTitle: String = "Aggiornamento Automatico Playlist & EPG",
    val autoSyncStartup: String = "Aggiorna all'apertura dell'app",
    val autoSyncStartupSub: String = "Sincronizza automaticamente playlist ed EPG ogni volta che apri Aether",
    val autoSync6h: String = "Aggiorna ogni 6 ore in background",
    val autoSync6hSub: String = "Mantiene canali, VOD ed EPG sempre aggiornati ogni 6 ore",
    val syncNow: String = "Aggiorna Playlist & EPG Ora",
    val syncingNow: String = "Sincronizzazione in corso…",
    val appUpdateTitle: String = "Aggiornamento App",
    val installedVersionPrefix: String = "Versione installata",
    val checkUpdates: String = "Controlla Aggiornamenti",
    val checkingUpdates: String = "Verifica in corso…",
    val webCompanionTitle: String = "Aether Web (Browser)",
    val webCompanionToggle: String = "Web App indipendente per browser",
    val webCompanionSubtitle: String = "Apri il link da qualsiasi browser su PC, Mac, tablet o smartphone e importa la tua playlist con un clic o codice di collegamento.",
    val webCompanionHint: String = "Indirizzo della Web App indipendente:",
    val webCompanionOnline: String = "WEB APP",
    val webCompanionOffline: String = "LINK",
    val storageCacheTitle: String = "Archiviazione e Cache",
    val clearCacheButton: String = "Pulisci cache dell'app",
    val clearingCache: String = "Pulizia in corso…",
    val playerEngineTitle: String = "Motore Player Integrato",
    val networkBufferTitle: String = "Buffer di Rete",
    val defaultAspectTitle: String = "Formato Video Predefinito",
    val backgroundPlaybackTitle: String = "Riproduzione in background",
    val parentalControlTitle: String = "Controllo Parentale"
) {
    fun tabLabel(tab: HomeTab): String = when (tab) {
        HomeTab.HOME -> navHome
        HomeTab.LIVE -> navLive
        HomeTab.VOD -> navVod
        HomeTab.SERIES -> navSeries
        HomeTab.DISCOVER -> navDiscover
        HomeTab.EPG -> navEpg
        HomeTab.FAVORITES -> navFavorites
        HomeTab.RECENTS -> navRecents
    }
}

val LocalAetherStrings = staticCompositionLocalOf { AetherTranslations.forLanguage(AetherLanguage.ITALIAN) }

@Composable
@ReadOnlyComposable
fun aetherStrings(): AetherStrings = LocalAetherStrings.current
