package com.example.data.remote.sports

import com.example.domain.model.ParsedSportMatch
import com.example.domain.model.SportBroadcaster
import com.example.domain.model.SportCategory
import java.util.Locale

/**
 * Pure, deterministic parser that detects the sports broadcaster (DAZN, Sky Sport, Prime Video,
 * Apple TV+ MLS, Como TV, TNT Sports, beIN Sports, Movistar+, Canal+, ESPN, Fox Sports,
 * Paramount+, Eurosport, Rai Sport, Mediaset, Sportitalia, or foreign sports networks), the
 * sport category (Football, Basketball, Volleyball, Rugby, Hockey, American Football, Baseball,
 * Handball, Motorsport, Tennis, Combat), and extracts competing teams, league/competition labels,
 * and official club colors from live or scheduled EPG titles, event-named IPTV channels, or EPG
 * descriptions.
 */
object SportMatchParser {

    private val whitespaceRegex = Regex("\\s+")
    private val bracketNoiseRegex = Regex(
        """\[[^\]]*]|\((?:hd|fhd|4k|uhd|sd|hevc|raw|50fps|ita|it|uk|us|es|de|fr|nl|pt|be|live|diretta|replica|d|r|\d{1,2}[:.]\d{2})\)""",
        RegexOption.IGNORE_CASE
    )
    private val qualitySuffixRegex = Regex(
        """\b(?:fhd|uhd|4k|hd|sd|hevc|h265|raw|50fps|60fps|vip|backup|bak|italia|ita)\b""",
        RegexOption.IGNORE_CASE
    )
    private val leadingChannelPrefixRegex = Regex(
        """^(?:(?:it|ita|uk|us|usa|es|de|fr|nl|pt|tr|gr|be|ca|au|ar|br|ch|at|pl|hr|rs|int)\s*[:|\-]\s*)*(?:zona\s+dazn|dazn(?:\s+(?:serie\s+[ab]|laliga|calcio|boxe|basket|volley|eventi|ch|canale|de|es|fr|ca|it|be))?(?:\s*\d{0,3})?|sky\s+sports?(?:\s+(?:uno|calcio|arena|max|action|tennis|nba|f1|motogp|golf|24|football|premier\s+league|main\s+event|bundesliga|plus|eventi|mix|top\s+event|basket|volley|rugby))?(?:\s*\d{0,3})?|sky\s+calcio(?:\s*\d{0,3})?|prime\s+video(?:\s+(?:sport|calcio|champions|live|eventi|ppv))?(?:\s*\d{0,2})?|amazon\s+prime(?:\s+sport)?(?:\s*\d{0,2})?|apple\s*tv\+?(?:\s+(?:mls|season\s+pass|sport|live))?(?:\s*\d{0,2})?|mls(?:\s+season\s+pass|\s+pass|\s+live)?(?:\s*\d{0,2})?|como\s*tv(?:\s*\d{0,2})?|mola\s*tv(?:\s*\d{0,2})?|tnt\s+sports?(?:\s*\d{0,2})?|bt\s+sport(?:\s*\d{0,2})?|bein\s+sports?(?:\s+(?:max|xtra|premium|mena|fr|es|us|en))?(?:\s*\d{0,2})?|m\+\s*(?:laliga|liga\s+de\s+campeones|campeones|deportes)(?:\s*\d{0,2})?|movistar(?:\s+(?:laliga|liga\s+de\s+campeones|deportes|plus))?(?:\s*\d{0,2})?|canal\+?\s*(?:sport|foot|live)?(?:\s*\d{0,2})?|espn(?:\+|plus|\s+deportes)?(?:\s*\d{0,2})?|fox\s+sports?(?:\s*\d{0,2})?|paramount\+?(?:\s+sport)?(?:\s*\d{0,2})?|peacock(?:\s+sport)?(?:\s*\d{0,2})?|eurosport(?:\s*\d{0,2})?|rai\s*sport(?:\s*hd|\s*\+?\s*hd)?|sportitalia(?:\s*(?:solo\s+calcio|plus|hd))?|canale\s*5|italia\s*1|ziggo\s+sport(?:\s*\d{0,2})?|sport\s*tv(?:\s*\d{0,2})?|arena\s+sport(?:\s*\d{0,2})?|cosmote\s+sport(?:\s*\d{0,2})?|nova\s+sports?(?:\s*\d{0,2})?|polsat\s+sport(?:\s*\d{0,2})?|supersport(?:\s+(?:premier\s+league|football|laliga|variety|psl))?(?:\s*\d{0,2})?|viaplay(?:\s+sport)?(?:\s*\d{0,2})?|eleven\s+sports?(?:\s*\d{0,2})?|setanta\s+sports?(?:\s*\d{0,2})?|tsn(?:\s*\d{0,2})?|sportsnet(?:\s*\d{0,2})?|play\s+sports(?:\s*\d{0,2})?|voo\s+sport(?:\s*\d{0,2})?)\s*[:|\-–—]\s*""",
        RegexOption.IGNORE_CASE
    )
    private val leadingBroadcastNoiseRegex = Regex(
        """^(?:(?:diretta|live|in\s+diretta|calcio|basket|pallacanestro|volley|pallavolo|rugby|hockey|baseball|football\s+americano|pallamano|handball|tennis|sport|football|soccer|partita|match|big\s+match|posticipo|anticipo|sfida|derby|replica|differita|sintesi|en\s+direct|en\s+vivo)\s*[:|\-–—]\s*)+""",
        RegexOption.IGNORE_CASE
    )
    private val leadingCompetitionPrefixRegex = Regex(
        """^(?:(?:uefa\s+)?champions\s+league|(?:uefa\s+)?europa\s+league|(?:uefa\s+)?conference\s+league|serie\s+a\s+basket|lba(?:\s+serie\s+a(?:\s+unipolsai)?)?|serie\s+a1(?:\s+tigot[aà]|\s+femminile)?|superlega(?:\s+credem\s+banca)?|cev\s+champions\s+league|serie\s+a(?:\s+enilive|\s+tim|\s+unipolsai)?|serie\s+b(?:kt)?|serie\s+c(?:\s+now|\s+sky\s+wifi)?|coppa\s+italia(?:\s+frecciarossa)?|supercoppa(?:\s+italiana|\s+europea)?|premier\s+league|efl\s+championship|championship|la\s*liga(?:\s+ea\s+sports|\s+hypermotion|\s*2)?|copa\s+del\s+rey|2\.\s*bundesliga|bundesliga|dfb\s*pokal|ligue\s+[12](?:\s+mcdonald's)?|coupe\s+de\s+france|eredivisie|eerste\s+divisie|knvb\s+beker|campionato\s+olandese|scottish\s+premiership|premiership\s+rugby|premiership|liga\s+portugal|jupiler\s+pro\s+league|belgian\s+pro\s+league|challenger\s+pro\s+league|campionato\s+belga|pro\s+league|s[uü]per\s*lig|super\s+league(?:\s+greece|\s+swiss)?|swiss\s+super\s+league|austrian\s+bundesliga|brasileir[aã]o|liga\s+profesional|liga\s+mx|major\s+league\s+soccer|mls(?:\s+cup)?|copa\s+libertadores|libertadores|copa\s+sudamericana|sudamericana|saudi\s+pro\s+league|roshn\s+saudi\s+league|fa\s+cup|carabao\s+cup|nations\s+league|qualificazioni\s+(?:mondiali|europei)|mondiali(?:\s+\d{4})?|euro\s*\d{4}|nba|wnba|(?:turkish\s+airlines\s+)?eurolega|(?:turkish\s+airlines\s+)?euroleague|eurocup|liga\s+endesa|acb|nfl|nhl|mlb|sei\s+nazioni|six\s+nations|united\s+rugby\s+championship|urc|top\s*14|rugby\s+champions\s+cup|ehf\s+champions\s+league|atp|wta)(?:\s+(?:20)?\d{2}\s*[/\-]\s*(?:20)?\d{2})?(?:\s*[-•·]?\s*(?:\d{1,2}[ª°^]?\s*giornata|giornata\s*\d{1,2}|round\s*\d+|week\s*\d+|gara\s*\d+))?\s*[:|\-–—]\s*""",
        RegexOption.IGNORE_CASE
    )
    private val leadingRoundPrefixRegex = Regex(
        """^(?:\d{1,2}[ª°^]?\s*giornata|giornata\s*\d{1,2}|matchday\s*\d+|round\s*\d+|week\s*\d+|gara\s*\d+|playoff|play-off|quarti(?:\s+di\s+finale)?|semifinale|finale)\s*[:|\-–—]\s*""",
        RegexOption.IGNORE_CASE
    )
    private val trailingNoiseRegex = Regex(
        """(?:\s*[\-|•·(]\s*(?:diretta|live|replica|sintesi|andata|ritorno|quarti(?:\s+di\s+finale)?|semifinale|finale|playoff|play-off|playout|play-out|\d{1,2}[ª°^]?\s*giornata|giornata\s*\d{1,2}|gara\s*\d|matchday\s*\d+|week\s*\d+|round\s*\d+|day\s*\d+|\d{1,2}[:.]\d{2}|\d{1,2}/\d{1,2}(?:/\d{2,4})?)\)?)+$""",
        RegexOption.IGNORE_CASE
    )
    private val scoreInlineRegex = Regex("""\b\d{1,2}\s*[-:]\s*\d{1,2}\b""")
    private val timeInlineRegex = Regex("""\b(?:ore\s+)?\d{1,2}[:.]\d{2}\b""", RegexOption.IGNORE_CASE)

    private val spacedVsRegex = Regex("""\s+(?:vs\.?|v\.?|@)\s+""", RegexOption.IGNORE_CASE)
    private val spacedDashRegex = Regex("""\s+[-–—]\s+""")
    private val spacedSlashRegex = Regex("""\s+/\s+""")

    private val nonMatchBlocklist = listOf(
        "sky sport 24", "tg sport", "sport mediaset", "notiziario", "edizione",
        "calciomercato", "l'originale", "studio ", "prepartita", "pre-partita",
        "postpartita", "post-partita", "pre gara", "post gara", "highlights",
        "gol collection", "racconti", "speciale ", "speciali", "approfondimento",
        "intervista", "conferenza", "paddock", "bordocam", "episodio", "puntata",
        "stagione", "la storia", "storie di", "dietro le quinte", "best of",
        "top 10", "top ten", "classifica", "pagelle", "moviola", "race anatomy",
        "formula 1", "formula1", "f1 ", "motogp", "moto2", "moto3", "superbike", "sbk",
        "prove libere", "qualifiche", "gran premio", "sprint race", "warm up",
        "wrestling", "wwe", "smackdown", "monday night raw", "ufc",
        "ciclismo", "giro d'italia", "tour de france", "vuelta", "tappa ", "golf",
        "pga tour", "dp world tour", "ryder cup",
        "sci alpino", "sci di fondo", "slalom", "discesa libera", "biathlon", "snowboard",
        "documentario", "magazine", "rubrica", "zona gol", "diretta gol",
        "tutti i gol", "giornata di serie", "la casa dello sport", "sportscenter",
        "match of the day", "multiplex", "simulcast", "cash or trash", "chi offre"
    )

    private val invalidSideTokens = setOf(
        "diretta", "live", "replica", "repliche", "sintesi", "speciale", "speciali",
        "studio", "oggi", "domani", "calcio", "sport", "sports", "dazn", "sky",
        "sky sport", "serie a", "serie b", "serie c", "champions league", "europa league",
        "coppa italia", "premier league", "mls", "como tv", "prime video", "apple tv",
        "prepartita", "postpartita", "pre partita", "post partita", "highlights",
        "andata", "ritorno", "finale", "semifinale", "quarti", "giornata", "edizione",
        "tg", "news", "24", "hd", "fhd", "4k", "football", "soccer", "basket", "volley",
        "rugby", "hockey", "nfl", "nhl", "mlb", "nba", "eredivisie", "pro league",
        "jupiler pro league", "show", "club", "talk", "magazine", "rubrica", "storia",
        "la storia", "episodio", "puntata", "qualifiche", "prove libere", "gara",
        "sprint", "slalom", "slalom gigante", "slalom speciale", "discesa libera",
        "tappa", "round", "pga tour", "bordocam", "serie a show", "calcio show"
    )

    private val nonTeamSidePhraseRegex = Regex(
        """\b(?:episodio|ep\.?\s*\d|stagione|puntata|show|(?:sky\s+)?calcio\s+club|dazn\s+club|magazine|rubrica|speciale|speciali|storia|storie|racconti|intervista|conferenza|approfondimento|highlights?|sintesi|replica|repliche|differita|archivio|documentario|pre[\s-]*partita|post[\s-]*partita|pre[\s-]*gara|post[\s-]*gara|qualifiche|qualifying|prove\s*libere|fp[123]|warm\s*up|sprint|slalom|discesa|tappa\s*\d*|round\s*\d+|giro\s*\d+|chi\s+offre|cosa\s+succede|tutti\s+i\s+gol|gol\s+collection|bordocam|paddock|race\s+anatomy|calciomercato|mercato|notiziario|telegiornale)\b""",
        RegexOption.IGNORE_CASE
    )
    private val nonTeamPhraseStartRegex = Regex(
        """^(?:la|il|lo|le|gli|un|una|uno|chi|come|quando|dove|perch[eé]|tutto|tutti|tutte|alla|dalla|nella|sulla|verso|dentro|dietro|prima|dopo|storia|storie|il\s+meglio|gli\s+speciali)\s+""",
        RegexOption.IGNORE_CASE
    )
    private val allowedArticleClubRegex = Regex(
        """^(?:la\s+(?:spezia|coru[nñ]a|louvi[eè]re|gantoise|galaxy|lakers|clippers|dodgers|kings|rams|chargers|equidad|serena|paz)|le\s+(?:havre|mans|puy)|los\s+angeles|las\s+palmas|il\s+vesuvio|l['’]aquila)\b""",
        RegexOption.IGNORE_CASE
    )

    private val protectedHyphenTerms = listOf(
        "saint-germain", "paris saint-germain", "saint-etienne", "saint-étienne",
        "clermont-ferrand", "al-hilal", "al-nassr", "al-ittihad", "al-ahli",
        "al-shabab", "al-ettifaq", "al-taawoun", "al-fateh", "al-qadsiah",
        "al-sadd", "al-ain", "al-raed", "al-fayha", "al-riyadh", "al-okhdood",
        "pre-partita", "post-partita", "play-off", "play-out",
        "under-21", "under-20", "under-19", "under-23", "st-etienne",
        "saint-gilloise", "sint-truiden", "st-truiden", "oh-leuven",
        "st-pauli", "st-mirren", "st-johnstone", "athletico-pr", "atletico-mg",
        "rb-leipzig", "trento-volley"
    )

    private val skySport25xRegex = Regex(
        """\bsky\s*sports?\s*(25[1-9])\b""",
        RegexOption.IGNORE_CASE
    )
    private val sky25xLooseRegex = Regex(
        """\bsky\b[^\d]{0,16}(25[1-9])\b""",
        RegexOption.IGNORE_CASE
    )
    private val noProgrammingEpgRegex = Regex(
        """^\s*(?:nessuna\s+programmazione|nessun\s+programma(?:\s+disponibile)?|programmazione\s+(?:non\s+disponibile|assente|terminata|sospesa)|programma\s+non\s+disponibile|palinsesto\s+non\s+disponibile|trasmissioni\s+(?:terminate|sospese|chiuse)|fine\s+(?:delle\s+)?trasmissioni|inizio\s+trasmissioni|i\s+programmi\s+riprenderanno.*|riprenderanno\s+le\s+trasmissioni.*|non\s+in\s+onda|canale\s+(?:non\s+attivo|spento|chiuso|inattivo|off\s*air|senza\s+programmazione)|off[\s\-]?air|no\s+(?:programming|program(?:me)?|broadcast|epg|info|information|data|signal|events?)|not\s+broadcasting|to\s+be\s+announced|tba|tbd|stand[\s\-]?by|cartello|test\s*card|nessun\s+evento(?:\s+in\s+onda)?|nessuna\s+info(?:rmazione)?|informazioni\s+non\s+disponibili|epg\s+non\s+disponibile|info\s+non\s+disponibili|in\s+attesa\s+di\s+programmazione|[-–—.\s]*)\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val sky25xTitleOnlyRegex = Regex(
        """^(?:it\s*[:|\-]\s*)?sky\s*sports?\s*(?:25[1-9])(?:\s*(?:hd|fhd|uhd|4k|sd|hevc|raw|50fps|ita|it|ch|canale|\+))*\s*(?:[-–—:|•·]\s*(?:sky\s*sports?\s*25[1-9]|nessuna\s+programmazione|programmazione\s+non\s+disponibile|non\s+in\s+onda|off[\s\-]?air|canale\s+non\s+attivo|i\s+programmi\s+riprenderanno.*|diretta|hd|fhd|4k|uhd)?)?$""",
        RegexOption.IGNORE_CASE
    )

    fun parseSkySport25xNumber(channelName: String, categoryName: String = ""): Int? {
        val m = skySport25xRegex.find(channelName)
            ?: sky25xLooseRegex.find(channelName)
            ?: skySport25xRegex.find("$categoryName $channelName")
            ?: return null
        val num = m.groupValues.getOrNull(1)?.toIntOrNull() ?: return null
        return if (num in 251..259) num else null
    }

    fun isNoProgrammingEpgTitle(epgTitle: String?, channelName: String = ""): Boolean {
        val raw = epgTitle?.trim().orEmpty()
        if (raw.isEmpty()) return true
        val cleaned = raw
            .replace(bracketNoiseRegex, " ")
            .replace(whitespaceRegex, " ")
            .trim()
        if (cleaned.isEmpty()) return true
        if (noProgrammingEpgRegex.matches(cleaned)) return true
        if (sky25xTitleOnlyRegex.matches(cleaned)) return true

        val normTitle = cleaned
            .replace(qualitySuffixRegex, " ")
            .replace(Regex("""[^a-zA-Z0-9]+"""), " ")
            .trim()
            .lowercase(Locale.ROOT)
        if (normTitle.isEmpty()) return true
        if (channelName.isNotBlank()) {
            val normChan = channelName
                .replace(bracketNoiseRegex, " ")
                .replace(qualitySuffixRegex, " ")
                .replace(Regex("""^(?:it|ita|uk|us|es|de|fr)\s*[:|\-]\s*""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""[^a-zA-Z0-9]+"""), " ")
                .trim()
                .lowercase(Locale.ROOT)
            if (normChan.isNotEmpty() && normTitle == normChan) return true
        }
        val skyNum = parseSkySport25xNumber(channelName)
        if (skyNum != null && Regex("""^(?:sky\s*sports?\s*$skyNum|ch\s*$skyNum|canale\s*$skyNum)$""").matches(normTitle)) {
            return true
        }
        return false
    }

    private val winterSportRegex = Regex(
        """\b(sci\s*alpino|sci\s*di\s*fondo|sci\s*nordico|salto\s+con\s+gli\s+sci|combinata\s+nordica|slalom(?:\s+gigante|\s+speciale)?|discesa\s+libera|super[\s\-]?g\b|biathlon|snowboard|freestyle\s+ski|pattinaggio(?:\s+di\s+figura|\s+di\s+velocit[aà]|\s+artistico)?|short\s+track|bob\b|slittino|skeleton|curling|alpine\s+ski|cross[\s\-]?country\s+ski|ski\s+jumping|fis\s+(?:world\s+cup|ski)|coppa\s+del\s+mondo\s+di\s+sci)\b""",
        RegexOption.IGNORE_CASE
    )
    private val swimmingSportRegex = Regex(
        """\b(nuoto|pallanuoto|water\s*polo|tuffi|diving|nuoto\s+artistico|nuoto\s+sincronizzato|swimming|aquatics|fina\b|world\s+aquatics|len\s+euro)\b""",
        RegexOption.IGNORE_CASE
    )
    private val athleticsSportRegex = Regex(
        """\b(atletica(?:\s+leggera)?|diamond\s+league|maratona|marathon|track\s+and\s+field|world\s+athletics|corsa\s+campestre|mezza\s+maratona)\b""",
        RegexOption.IGNORE_CASE
    )
    private val otherDisciplineRegex = Regex(
        """\b(scherma|fencing|ginnastica|gymnastics|canottaggio|rowing|vela|sailing|america['’]?s\s+cup|equitazione|ippica|sollevamento\s+pesi|tiro\s+a\s+(?:volo|segno|arco)|arrampicata|triathlon|snooker|biliardo|freccette|darts|pdc\b|padel|premier\s+padel|badminton|ping\s+pong|tennistavolo|table\s+tennis|cricket|olimpiadi|olympics|giochi\s+olimpici|paralimpiadi)\b""",
        RegexOption.IGNORE_CASE
    )
    private val cyclingSportRegex = Regex(
        """\b(ciclismo|cycling|giro\s+d['’]?italia|tour\s+de\s+france|vuelta(?:\s+a\s+espa[nñ]a)?|milano[\s\-]?sanremo|parigi[\s\-]?roubaix|giro\s+delle\s+fiandre|liegi[\s\-]?bastogne|strade\s+bianche|uci\s+world\s*tour|ciclocross|tappa\s+\d+)\b""",
        RegexOption.IGNORE_CASE
    )
    private val golfSportRegex = Regex(
        """\b(golf|pga\s+tour|dp\s+world\s+tour|ryder\s+cup|masters\s+augusta|liv\s+golf|lpga|open\s+championship)\b""",
        RegexOption.IGNORE_CASE
    )
    private val basketballSportRegex = Regex(
        """\b(basket|basketball|pallacanestro|nba|wnba|eurolega|euroleague|eurocup|lba\b|serie\s+a\s+(?:basket|unipolsai)|liga\s+endesa|\bacb\b|fiba)\b""",
        RegexOption.IGNORE_CASE
    )
    private val volleyballSportRegex = Regex(
        """\b(volley|volleyball|pallavolo|superlega|credem\s+banca|serie\s+a1\s+(?:tigot[aà]|femminile|volley)|cev\s+(?:champions|cup)|vnl\b|nations\s+league\s+volley)\b""",
        RegexOption.IGNORE_CASE
    )
    private val rugbySportRegex = Regex(
        """\b(rugby|sei\s+nazioni|six\s+nations|united\s+rugby|\burc\b|top\s*14|premiership\s+rugby|gallagher\s+premiership|investec\s+champions|heineken\s+champions|super\s+rugby)\b""",
        RegexOption.IGNORE_CASE
    )
    private val hockeySportRegex = Regex(
        """\b(nhl|ice\s+hockey|hockey\s+su\s+ghiaccio|icehl|khl|stanley\s+cup)\b""",
        RegexOption.IGNORE_CASE
    )
    private val americanFootballSportRegex = Regex(
        """\b(nfl|football\s+americano|american\s+football|super\s+bowl|ncaa\s+football)\b""",
        RegexOption.IGNORE_CASE
    )
    private val baseballSportRegex = Regex(
        """\b(mlb|baseball|world\s+series)\b""",
        RegexOption.IGNORE_CASE
    )
    private val handballSportRegex = Regex(
        """\b(handball|pallamano|ehf\s+(?:champions|euro|cup))\b""",
        RegexOption.IGNORE_CASE
    )
    private val motorsportSportRegex = Regex(
        """\b(formula\s*1|\bf1\b|formula\s*2|formula\s*3|formula\s*e|motogp|moto\s*2|moto\s*3|superbike|\bsbk\b|gran\s+premio|grand\s+prix|rally|wrc\b|nascar|indycar|wec\b|le\s+mans|prove\s+libere|qualifiche\s+f1|sprint\s+race)\b""",
        RegexOption.IGNORE_CASE
    )
    private val tennisSportRegex = Regex(
        """\b(tennis|atp\b|wta\b|wimbledon|roland\s+garros|us\s+open\s+tennis|australian\s+open|coppa\s+davis|davis\s+cup|billie\s+jean\s+king|internazionali\s+bnl|masters\s+1000|supertennis)\b""",
        RegexOption.IGNORE_CASE
    )
    private val combatSportRegex = Regex(
        """\b(ufc\b|mma\b|boxe|boxing|pugilato|wrestling|wwe\b|smackdown|monday\s+night\s+raw|kickboxing|muay\s+thai|bellator|pfl\b)\b""",
        RegexOption.IGNORE_CASE
    )
    private val footballSportRegex = Regex(
        """\b(calcio|soccer|football|serie\s+[abc]\b|champions\s+league|europa\s+league|conference\s+league|coppa\s+italia|supercoppa|premier\s+league|efl\s+championship|la\s*liga|copa\s+del\s+rey|bundesliga|dfb\s*pokal|ligue\s+[12]|coupe\s+de\s+france|eredivisie|eerste\s+divisie|knvb\s+beker|jupiler|pro\s+league|scottish\s+prem|liga\s+portugal|s[uü]per\s*lig|brasileir[aã]o|liga\s+profesional|liga\s+mx|major\s+league\s+soccer|\bmls\b|libertadores|sudamericana|saudi\s+pro|fa\s+cup|carabao\s+cup|nations\s+league|uefa|fifa|mondiali\s+di\s+calcio|europei\s+di\s+calcio|euro\s*20\d{2}|dazn\s+calcio|sky\s+sport\s+calcio|sky\s+calcio)\b""",
        RegexOption.IGNORE_CASE
    )

    // Strictly sport-scoped competition rules so e.g. Basketball "Serie A" NEVER matches Football "Serie A"
    // and Skiing "Coppa del Mondo" NEVER matches FIFA World Cup ("MONDIALI").
    private val basketballCompetitionRules: List<Pair<Regex, String>> = listOf(
        Regex("""\bwnba\b""", RegexOption.IGNORE_CASE) to "WNBA",
        Regex("""\bnba\b""", RegexOption.IGNORE_CASE) to "NBA",
        Regex("""eurolega|euroleague""", RegexOption.IGNORE_CASE) to "EUROLEGA",
        Regex("""eurocup""", RegexOption.IGNORE_CASE) to "EUROCUP BASKET",
        Regex("""liga\s+endesa|\bacb\b""", RegexOption.IGNORE_CASE) to "ACB BASKET",
        Regex("""serie\s+a(?:\s+(?:basket|unipolsai))?|\blba\b|campionato\s+italiano\s+basket""", RegexOption.IGNORE_CASE) to "LBA BASKET"
    )
    private val volleyballCompetitionRules: List<Pair<Regex, String>> = listOf(
        Regex("""cev\s+champions\s+league""", RegexOption.IGNORE_CASE) to "CEV VOLLEY",
        Regex("""superlega|credem\s+banca|serie\s+a1(?:\s+(?:tigot[aà]|femminile|volley))?|serie\s+a\s+volley""", RegexOption.IGNORE_CASE) to "SUPERLEGA VOLLEY"
    )
    private val rugbyCompetitionRules: List<Pair<Regex, String>> = listOf(
        Regex("""rugby\s+champions\s+cup|investec\s+champions\s+cup""", RegexOption.IGNORE_CASE) to "RUGBY CHAMPIONS",
        Regex("""united\s+rugby|\burc\b""", RegexOption.IGNORE_CASE) to "URC RUGBY",
        Regex("""top\s*14""", RegexOption.IGNORE_CASE) to "TOP 14 RUGBY",
        Regex("""premiership\s+rugby|gallagher\s+premiership""", RegexOption.IGNORE_CASE) to "PREMIERSHIP RUGBY",
        Regex("""sei\s+nazioni|six\s+nations""", RegexOption.IGNORE_CASE) to "6 NAZIONI"
    )
    private val hockeyCompetitionRules: List<Pair<Regex, String>> = listOf(
        Regex("""\bnhl\b|stanley\s+cup""", RegexOption.IGNORE_CASE) to "NHL"
    )
    private val americanFootballCompetitionRules: List<Pair<Regex, String>> = listOf(
        Regex("""\bnfl\b|super\s+bowl""", RegexOption.IGNORE_CASE) to "NFL"
    )
    private val baseballCompetitionRules: List<Pair<Regex, String>> = listOf(
        Regex("""\bmlb\b|world\s+series""", RegexOption.IGNORE_CASE) to "MLB"
    )
    private val handballCompetitionRules: List<Pair<Regex, String>> = listOf(
        Regex("""ehf\s+champions\s+league|pallamano|handball""", RegexOption.IGNORE_CASE) to "HANDBALL"
    )
    private val motorsportCompetitionRules: List<Pair<Regex, String>> = listOf(
        Regex("""formula\s*1|\bf1\b""", RegexOption.IGNORE_CASE) to "F1",
        Regex("""motogp|moto\s*2|moto\s*3""", RegexOption.IGNORE_CASE) to "MOTOGP",
        Regex("""superbike|\bsbk\b""", RegexOption.IGNORE_CASE) to "SBK"
    )
    private val tennisCompetitionRules: List<Pair<Regex, String>> = listOf(
        Regex("""wimbledon""", RegexOption.IGNORE_CASE) to "WIMBLEDON",
        Regex("""roland\s+garros|french\s+open""", RegexOption.IGNORE_CASE) to "ROLAND GARROS",
        Regex("""australian\s+open""", RegexOption.IGNORE_CASE) to "AUSTRALIAN OPEN",
        Regex("""us\s+open(?:\s+tennis)?""", RegexOption.IGNORE_CASE) to "US OPEN TENNIS",
        Regex("""davis\s+cup|coppa\s+davis""", RegexOption.IGNORE_CASE) to "DAVIS CUP",
        Regex("""atp\s+finals""", RegexOption.IGNORE_CASE) to "ATP FINALS",
        Regex("""\bwta\b""", RegexOption.IGNORE_CASE) to "WTA",
        Regex("""\batp\b|masters\s*1000|internazionali""", RegexOption.IGNORE_CASE) to "ATP"
    )
    private val combatCompetitionRules: List<Pair<Regex, String>> = listOf(
        Regex("""\bufc\b|\bmma\b""", RegexOption.IGNORE_CASE) to "UFC"
    )
    private val footballCompetitionRules: List<Pair<Regex, String>> = listOf(
        Regex("""(?:uefa\s+)?champions\s+league|liga\s+de\s+campeones""", RegexOption.IGNORE_CASE) to "CHAMPIONS",
        Regex("""europa\s+league""", RegexOption.IGNORE_CASE) to "EUROPA LEAGUE",
        Regex("""conference\s+league""", RegexOption.IGNORE_CASE) to "CONFERENCE",
        Regex("""major\s+league\s+soccer|\bmls\b""", RegexOption.IGNORE_CASE) to "MLS",
        Regex("""copa\s+libertadores|libertadores""", RegexOption.IGNORE_CASE) to "LIBERTADORES",
        Regex("""copa\s+sudamericana|sudamericana""", RegexOption.IGNORE_CASE) to "SUDAMERICANA",
        Regex("""saudi\s+pro|roshn\s+saudi""", RegexOption.IGNORE_CASE) to "SAUDI PRO",
        Regex("""eredivisie|campionato\s+olandese""", RegexOption.IGNORE_CASE) to "EREDIVISIE",
        Regex("""eerste\s+divisie""", RegexOption.IGNORE_CASE) to "EERSTE DIVISIE",
        Regex("""knvb\s+beker""", RegexOption.IGNORE_CASE) to "KNVB BEKER",
        Regex("""jupiler|belgian\s+pro\s+league|campionato\s+belga|eerste\s+klasse\s+a|\bpro\s+league\b""", RegexOption.IGNORE_CASE) to "PRO LEAGUE",
        Regex("""challenger\s+pro\s+league""", RegexOption.IGNORE_CASE) to "CHALLENGER PRO",
        Regex("""scottish\s+prem|spfl""", RegexOption.IGNORE_CASE) to "SCOTTISH PREM",
        Regex("""liga\s+portugal""", RegexOption.IGNORE_CASE) to "LIGA PORTUGAL",
        Regex("""s[uü]per\s*lig\b""", RegexOption.IGNORE_CASE) to "SUPER LIG",
        Regex("""super\s+league\s+greece|greek\s+super\s+league""", RegexOption.IGNORE_CASE) to "SUPER LEAGUE",
        Regex("""swiss\s+super\s+league|super\s+league\s+svizzera""", RegexOption.IGNORE_CASE) to "SWISS SUPER LEAGUE",
        Regex("""austrian\s+bundesliga|bundesliga\s+austriaca""", RegexOption.IGNORE_CASE) to "AUSTRIAN BUNDESLIGA",
        Regex("""brasileir[aã]o|serie\s+a\s+brasile""", RegexOption.IGNORE_CASE) to "BRASILEIRAO",
        Regex("""liga\s+profesional|campionato\s+argentino""", RegexOption.IGNORE_CASE) to "ARGENTINA LIGA",
        Regex("""liga\s+mx""", RegexOption.IGNORE_CASE) to "LIGA MX",
        Regex("""serie\s+b(?:kt)?\b""", RegexOption.IGNORE_CASE) to "SERIE B",
        Regex("""serie\s+c\b""", RegexOption.IGNORE_CASE) to "SERIE C",
        Regex("""serie\s+a\b""", RegexOption.IGNORE_CASE) to "SERIE A",
        Regex("""coppa\s+italia""", RegexOption.IGNORE_CASE) to "COPPA ITALIA",
        Regex("""supercoppa""", RegexOption.IGNORE_CASE) to "SUPERCOPPA",
        Regex("""premier\s+league""", RegexOption.IGNORE_CASE) to "PREMIER LEAGUE",
        Regex("""efl\s+championship|\bchampionship\b""", RegexOption.IGNORE_CASE) to "CHAMPIONSHIP",
        Regex("""la\s*liga\s*2|laliga\s+hypermotion|segunda\s+divisi[oó]n""", RegexOption.IGNORE_CASE) to "LALIGA 2",
        Regex("""la\s*liga""", RegexOption.IGNORE_CASE) to "LALIGA",
        Regex("""copa\s+del\s+rey""", RegexOption.IGNORE_CASE) to "COPA DEL REY",
        Regex("""2\.\s*bundesliga|zweite\s+bundesliga""", RegexOption.IGNORE_CASE) to "2. BUNDESLIGA",
        Regex("""bundesliga""", RegexOption.IGNORE_CASE) to "BUNDESLIGA",
        Regex("""dfb\s*pokal""", RegexOption.IGNORE_CASE) to "DFB POKAL",
        Regex("""ligue\s+2""", RegexOption.IGNORE_CASE) to "LIGUE 2",
        Regex("""ligue\s+1""", RegexOption.IGNORE_CASE) to "LIGUE 1",
        Regex("""coupe\s+de\s+france""", RegexOption.IGNORE_CASE) to "COUPE DE FRANCE",
        Regex("""fa\s+cup""", RegexOption.IGNORE_CASE) to "FA CUP",
        Regex("""carabao\s+cup""", RegexOption.IGNORE_CASE) to "CARABAO CUP",
        Regex("""nations\s+league""", RegexOption.IGNORE_CASE) to "NATIONS LEAGUE",
        Regex("""fifa\s+world\s+cup|mondiali\s+(?:di\s+calcio|20\d{2})""", RegexOption.IGNORE_CASE) to "MONDIALI",
        Regex("""uefa\s+euro|\beuro\s*20\d{2}\b|europei\s+di\s+calcio""", RegexOption.IGNORE_CASE) to "EURO"
    )

    private val teamAliases: Map<String, String> = mapOf(
        // Serie A & Serie B
        "inter" to "Inter Milan",
        "fc inter" to "Inter Milan",
        "internazionale" to "Inter Milan",
        "inter milano" to "Inter Milan",
        "milan" to "AC Milan",
        "ac milan" to "AC Milan",
        "juve" to "Juventus",
        "juventus" to "Juventus",
        "roma" to "AS Roma",
        "as roma" to "AS Roma",
        "lazio" to "Lazio",
        "ss lazio" to "Lazio",
        "napoli" to "Napoli",
        "ssc napoli" to "Napoli",
        "atalanta" to "Atalanta",
        "fiorentina" to "Fiorentina",
        "bologna" to "Bologna",
        "torino" to "Torino",
        "torino fc" to "Torino",
        "toro" to "Torino",
        "udinese" to "Udinese",
        "genoa" to "Genoa",
        "cagliari" to "Cagliari",
        "verona" to "Hellas Verona",
        "hellas" to "Hellas Verona",
        "hellas verona" to "Hellas Verona",
        "empoli" to "Empoli",
        "lecce" to "Lecce",
        "parma" to "Parma",
        "como" to "Como",
        "como 1907" to "Como",
        "venezia" to "Venezia",
        "monza" to "Monza",
        "sassuolo" to "Sassuolo",
        "salernitana" to "Salernitana",
        "sampdoria" to "Sampdoria",
        "palermo" to "Palermo",
        "bari" to "Bari",
        "ssc bari" to "Bari",
        "brescia" to "Brescia",
        "cremonese" to "Cremonese",
        "frosinone" to "Frosinone",
        "pisa" to "Pisa",
        "spezia" to "Spezia",
        "modena" to "Modena",
        "cesena" to "Cesena",
        "catanzaro" to "Catanzaro",
        "mantova" to "Mantova",
        "cosenza" to "Cosenza",
        "reggiana" to "Reggiana",
        "sudtirol" to "Sudtirol",
        "südtirol" to "Sudtirol",
        "fc sudtirol" to "Sudtirol",
        "cittadella" to "Cittadella",
        "carrarese" to "Carrarese",
        "juve stabia" to "Juve Stabia",
        "avellino" to "Avellino",
        "padova" to "Padova",
        "pescara" to "Pescara",
        "virtus entella" to "Virtus Entella",
        "entella" to "Virtus Entella",
        "benevento" to "Benevento",
        "ascoli" to "Ascoli",
        "ternana" to "Ternana",
        "perugia" to "Perugia",
        "vicenza" to "Vicenza",
        "catania" to "Catania",
        "arezzo" to "Arezzo",

        // Premier League & Championship
        "arsenal" to "Arsenal",
        "liverpool" to "Liverpool",
        "man city" to "Manchester City",
        "man. city" to "Manchester City",
        "manchester city" to "Manchester City",
        "man utd" to "Manchester United",
        "man. utd" to "Manchester United",
        "man united" to "Manchester United",
        "man. united" to "Manchester United",
        "manchester utd" to "Manchester United",
        "manchester united" to "Manchester United",
        "chelsea" to "Chelsea",
        "tottenham" to "Tottenham",
        "tottenham hotspur" to "Tottenham",
        "newcastle" to "Newcastle",
        "newcastle united" to "Newcastle",
        "aston villa" to "Aston Villa",
        "brighton" to "Brighton",
        "brighton hove albion" to "Brighton",
        "brighton & hove albion" to "Brighton",
        "west ham" to "West Ham",
        "west ham united" to "West Ham",
        "everton" to "Everton",
        "fulham" to "Fulham",
        "crystal palace" to "Crystal Palace",
        "brentford" to "Brentford",
        "bournemouth" to "Bournemouth",
        "afc bournemouth" to "Bournemouth",
        "nottingham" to "Nottingham Forest",
        "forest" to "Nottingham Forest",
        "nottm forest" to "Nottingham Forest",
        "nott'm forest" to "Nottingham Forest",
        "nott m forest" to "Nottingham Forest",
        "n. forest" to "Nottingham Forest",
        "nottingham forest" to "Nottingham Forest",
        "sunderland" to "Sunderland",
        "sunderland afc" to "Sunderland",
        "burnley" to "Burnley",
        "wolves" to "Wolverhampton",
        "wolverhampton" to "Wolverhampton",
        "wolverhampton wanderers" to "Wolverhampton",
        "leicester" to "Leicester",
        "leicester city" to "Leicester",
        "ipswich" to "Ipswich",
        "ipswich town" to "Ipswich",
        "southampton" to "Southampton",
        "leeds" to "Leeds",
        "leeds united" to "Leeds",
        "sheffield united" to "Sheffield United",
        "sheffield utd" to "Sheffield United",
        "sheffield wednesday" to "Sheffield Wednesday",
        "coventry" to "Coventry City",
        "middlesbrough" to "Middlesbrough",
        "norwich" to "Norwich City",
        "watford" to "Watford",
        "west brom" to "West Bromwich Albion",
        "west bromwich" to "West Bromwich Albion",
        "blackburn" to "Blackburn Rovers",
        "bristol city" to "Bristol City",
        "millwall" to "Millwall",
        "stoke" to "Stoke City",
        "swansea" to "Swansea City",
        "hull" to "Hull City",
        "qpr" to "Queens Park Rangers",
        "preston" to "Preston North End",
        "derby" to "Derby County",
        "portsmouth" to "Portsmouth",
        "oxford united" to "Oxford United",
        "birmingham" to "Birmingham City",
        "wrexham" to "Wrexham",
        "charlton" to "Charlton Athletic",

        // LaLiga
        "real madrid" to "Real Madrid",
        "real" to "Real Madrid",
        "barcellona" to "Barcelona",
        "barcelona" to "Barcelona",
        "barca" to "Barcelona",
        "barça" to "Barcelona",
        "atletico madrid" to "Atletico Madrid",
        "atletico" to "Atletico Madrid",
        "atlético madrid" to "Atletico Madrid",
        "siviglia" to "Sevilla",
        "sevilla" to "Sevilla",
        "valencia" to "Valencia",
        "villarreal" to "Villarreal",
        "real sociedad" to "Real Sociedad",
        "athletic bilbao" to "Athletic Bilbao",
        "bilbao" to "Athletic Bilbao",
        "betis" to "Real Betis",
        "real betis" to "Real Betis",
        "girona" to "Girona",
        "celta vigo" to "Celta Vigo",
        "getafe" to "Getafe",
        "osasuna" to "Osasuna",
        "maiorca" to "Mallorca",
        "mallorca" to "Mallorca",
        "espanyol" to "Espanyol",
        "rayo vallecano" to "Rayo Vallecano",
        "las palmas" to "Las Palmas",
        "alaves" to "Alaves",
        "leganes" to "Leganes",
        "valladolid" to "Real Valladolid",
        "levante" to "Levante",
        "elche" to "Elche",
        "oviedo" to "Real Oviedo",

        // Bundesliga
        "bayern" to "Bayern Munich",
        "bayern monaco" to "Bayern Munich",
        "bayern munich" to "Bayern Munich",
        "dortmund" to "Borussia Dortmund",
        "borussia dortmund" to "Borussia Dortmund",
        "bvb" to "Borussia Dortmund",
        "lipsia" to "RB Leipzig",
        "rb lipsia" to "RB Leipzig",
        "leipzig" to "RB Leipzig",
        "leverkusen" to "Bayer Leverkusen",
        "bayer leverkusen" to "Bayer Leverkusen",
        "stoccarda" to "Stuttgart",
        "stuttgart" to "Stuttgart",
        "francoforte" to "Eintracht Frankfurt",
        "eintracht" to "Eintracht Frankfurt",
        "eintracht francoforte" to "Eintracht Frankfurt",
        "wolfsburg" to "Wolfsburg",
        "friburgo" to "Freiburg",
        "freiburg" to "Freiburg",
        "borussia monchengladbach" to "Borussia Monchengladbach",
        "gladbach" to "Borussia Monchengladbach",
        "werder brema" to "Werder Bremen",
        "werder bremen" to "Werder Bremen",
        "hoffenheim" to "Hoffenheim",
        "union berlino" to "Union Berlin",
        "mainz" to "Mainz",
        "augsburg" to "Augsburg",
        "st pauli" to "St. Pauli",
        "st-pauli" to "St. Pauli",
        "heidenheim" to "Heidenheim",
        "bochum" to "Bochum",
        "holstein kiel" to "Holstein Kiel",
        "colonia" to "FC Koln",
        "amburgo" to "Hamburger SV",

        // Ligue 1
        "psg" to "Paris SG",
        "paris sg" to "Paris SG",
        "paris saint germain" to "Paris SG",
        "paris saint-germain" to "Paris SG",
        "marsiglia" to "Marseille",
        "olympique marsiglia" to "Marseille",
        "om" to "Marseille",
        "lione" to "Lyon",
        "olympique lione" to "Lyon",
        "monaco" to "Monaco",
        "as monaco" to "Monaco",
        "lilla" to "Lille",
        "lille" to "Lille",
        "nizza" to "Nice",
        "nice" to "Nice",
        "rennes" to "Rennes",
        "lens" to "Lens",
        "brest" to "Brest",
        "strasburgo" to "Strasbourg",
        "tolosa" to "Toulouse",
        "nantes" to "Nantes",
        "auxerre" to "Auxerre",
        "reims" to "Reims",
        "angers" to "Angers",
        "le havre" to "Le Havre",
        "montpellier" to "Montpellier",
        "saint-etienne" to "Saint-Etienne",
        "saint etienne" to "Saint-Etienne",
        "paris fc" to "Paris FC",
        "lorient" to "Lorient",
        "metz" to "Metz",

        // Dutch Eredivisie (complete roster)
        "ajax" to "Ajax",
        "ajax amsterdam" to "Ajax",
        "psv" to "PSV",
        "psv eindhoven" to "PSV",
        "feyenoord" to "Feyenoord",
        "az" to "AZ Alkmaar",
        "az alkmaar" to "AZ Alkmaar",
        "twente" to "Twente",
        "fc twente" to "Twente",
        "utrecht" to "Utrecht",
        "fc utrecht" to "Utrecht",
        "nec" to "NEC Nijmegen",
        "nec nijmegen" to "NEC Nijmegen",
        "heerenveen" to "Heerenveen",
        "sc heerenveen" to "Heerenveen",
        "groningen" to "Groningen",
        "fc groningen" to "Groningen",
        "go ahead eagles" to "Go Ahead Eagles",
        "go ahead" to "Go Ahead Eagles",
        "sparta rotterdam" to "Sparta Rotterdam",
        "sparta" to "Sparta Rotterdam",
        "fortuna sittard" to "Fortuna Sittard",
        "heracles" to "Heracles Almelo",
        "heracles almelo" to "Heracles Almelo",
        "pec zwolle" to "PEC Zwolle",
        "zwolle" to "PEC Zwolle",
        "nac breda" to "NAC Breda",
        "nac" to "NAC Breda",
        "willem ii" to "Willem II",
        "rkc waalwijk" to "RKC Waalwijk",
        "waalwijk" to "RKC Waalwijk",
        "almere city" to "Almere City",
        "almere" to "Almere City",
        "excelsior" to "Excelsior",
        "volendam" to "FC Volendam",
        "fc volendam" to "FC Volendam",
        "telstar" to "Telstar",
        "ado den haag" to "ADO Den Haag",

        // Belgian Pro League (Jupiler Pro League - complete roster)
        "club brugge" to "Club Brugge",
        "brugge" to "Club Brugge",
        "bruges" to "Club Brugge",
        "cercle brugge" to "Cercle Brugge",
        "cercle brugges" to "Cercle Brugge",
        "anderlecht" to "Anderlecht",
        "rsc anderlecht" to "Anderlecht",
        "genk" to "Genk",
        "krc genk" to "Genk",
        "gent" to "Gent",
        "kaa gent" to "Gent",
        "la gantoise" to "Gent",
        "union sg" to "Union Saint-Gilloise",
        "union st gilloise" to "Union Saint-Gilloise",
        "union saint gilloise" to "Union Saint-Gilloise",
        "union saint-gilloise" to "Union Saint-Gilloise",
        "rusg" to "Union Saint-Gilloise",
        "antwerp" to "Royal Antwerp",
        "anversa" to "Royal Antwerp",
        "royal antwerp" to "Royal Antwerp",
        "standard liege" to "Standard Liege",
        "standard liegi" to "Standard Liege",
        "standard" to "Standard Liege",
        "charleroi" to "Charleroi",
        "sporting charleroi" to "Charleroi",
        "mechelen" to "Mechelen",
        "kv mechelen" to "Mechelen",
        "malines" to "Mechelen",
        "oh leuven" to "OH Leuven",
        "oud-heverlee leuven" to "OH Leuven",
        "leuven" to "OH Leuven",
        "westerlo" to "Westerlo",
        "kvc westerlo" to "Westerlo",
        "sint-truiden" to "Sint-Truiden",
        "sint truiden" to "Sint-Truiden",
        "st-truiden" to "Sint-Truiden",
        "stvv" to "Sint-Truiden",
        "kortrijk" to "Kortrijk",
        "kv kortrijk" to "Kortrijk",
        "dender" to "Dender",
        "fcv dender" to "Dender",
        "beerschot" to "Beerschot",
        "zulte waregem" to "Zulte Waregem",
        "la louviere" to "RAAL La Louviere",
        "raal la louviere" to "RAAL La Louviere",

        // Portugal, Scotland, Turkey, Greece, Switzerland, Austria, Rest of Europe, Saudi, South America
        "benfica" to "Benfica",
        "porto" to "FC Porto",
        "fc porto" to "FC Porto",
        "sporting" to "Sporting CP",
        "sporting lisbona" to "Sporting CP",
        "sporting cp" to "Sporting CP",
        "braga" to "Braga",
        "vitoria guimaraes" to "Vitoria Guimaraes",
        "celtic" to "Celtic",
        "rangers" to "Rangers",
        "hearts" to "Hearts",
        "hibernian" to "Hibernian",
        "aberdeen" to "Aberdeen",
        "dundee united" to "Dundee United",
        "kilmarnock" to "Kilmarnock",
        "motherwell" to "Motherwell",
        "st mirren" to "St. Mirren",
        "st-mirren" to "St. Mirren",
        "galatasaray" to "Galatasaray",
        "fenerbahce" to "Fenerbahce",
        "fenerbahçe" to "Fenerbahce",
        "besiktas" to "Besiktas",
        "beşiktaş" to "Besiktas",
        "trabzonspor" to "Trabzonspor",
        "basaksehir" to "Istanbul Basaksehir",
        "samsunspor" to "Samsunspor",
        "olympiacos" to "Olympiacos",
        "paok" to "PAOK",
        "panathinaikos" to "Panathinaikos",
        "aek" to "AEK Athens",
        "aek atene" to "AEK Athens",
        "aek athens" to "AEK Athens",
        "aris" to "Aris Thessaloniki",
        "stella rossa" to "Red Star Belgrade",
        "shakhtar" to "Shakhtar Donetsk",
        "shakhtar donetsk" to "Shakhtar Donetsk",
        "dinamo zagabria" to "Dinamo Zagreb",
        "dinamo zagreb" to "Dinamo Zagreb",
        "hajduk" to "Hajduk Split",
        "salisburgo" to "RB Salzburg",
        "red bull salzburg" to "RB Salzburg",
        "sturm graz" to "Sturm Graz",
        "rapid vienna" to "Rapid Vienna",
        "austria vienna" to "Austria Vienna",
        "lask" to "LASK",
        "sparta praga" to "Sparta Prague",
        "slavia praga" to "Slavia Prague",
        "slovan bratislava" to "Slovan Bratislava",
        "young boys" to "Young Boys",
        "basilea" to "Basel",
        "fc basel" to "Basel",
        "zurigo" to "FC Zurich",
        "lugano" to "FC Lugano",
        "servette" to "Servette",
        "al hilal" to "Al Hilal",
        "al-hilal" to "Al Hilal",
        "al nassr" to "Al Nassr",
        "al-nassr" to "Al Nassr",
        "al ittihad" to "Al Ittihad",
        "al-ittihad" to "Al Ittihad",
        "al ahli" to "Al Ahli",
        "al-ahli" to "Al Ahli",
        "al shabab" to "Al Shabab",
        "al-shabab" to "Al Shabab",
        "al ettifaq" to "Al Ettifaq",
        "al-ettifaq" to "Al Ettifaq",
        "al qadsiah" to "Al Qadsiah",
        "al-qadsiah" to "Al Qadsiah",
        "flamengo" to "Flamengo",
        "palmeiras" to "Palmeiras",
        "boca" to "Boca Juniors",
        "boca juniors" to "Boca Juniors",
        "river" to "River Plate",
        "river plate" to "River Plate",
        "sao paulo" to "Sao Paulo",
        "botafogo" to "Botafogo",
        "corinthians" to "Corinthians",
        "fluminense" to "Fluminense",
        "santos" to "Santos",
        "gremio" to "Gremio",
        "internacional" to "Internacional",
        "atletico mineiro" to "Atletico Mineiro",
        "cruzeiro" to "Cruzeiro",
        "racing" to "Racing Club",
        "racing club" to "Racing Club",
        "independiente" to "Independiente",
        "san lorenzo" to "San Lorenzo",
        "penarol" to "Penarol",

        // MLS (Apple TV+ MLS Season Pass)
        "inter miami" to "Inter Miami",
        "miami" to "Inter Miami",
        "lafc" to "Los Angeles FC",
        "los angeles fc" to "Los Angeles FC",
        "la galaxy" to "LA Galaxy",
        "galaxy" to "LA Galaxy",
        "nycfc" to "New York City FC",
        "new york city" to "New York City FC",
        "ny red bulls" to "New York Red Bulls",
        "new york red bulls" to "New York Red Bulls",
        "seattle" to "Seattle Sounders",
        "seattle sounders" to "Seattle Sounders",
        "atlanta united" to "Atlanta United",
        "columbus" to "Columbus Crew",
        "columbus crew" to "Columbus Crew",
        "cincinnati" to "FC Cincinnati",
        "fc cincinnati" to "FC Cincinnati",
        "orlando city" to "Orlando City",
        "philadelphia union" to "Philadelphia Union",
        "portland timbers" to "Portland Timbers",
        "toronto" to "Toronto FC",
        "toronto fc" to "Toronto FC",
        "cf montreal" to "CF Montreal",
        "montreal" to "CF Montreal",
        "vancouver" to "Vancouver Whitecaps",
        "vancouver whitecaps" to "Vancouver Whitecaps",
        "houston dynamo" to "Houston Dynamo",
        "fc dallas" to "FC Dallas",
        "austin fc" to "Austin FC",
        "chicago fire" to "Chicago Fire",
        "nashville" to "Nashville SC",
        "nashville sc" to "Nashville SC",
        "charlotte fc" to "Charlotte FC",
        "st louis city" to "St. Louis City SC",
        "st. louis city" to "St. Louis City SC",
        "san diego fc" to "San Diego FC",
        "sporting kc" to "Sporting Kansas City",
        "sporting kansas city" to "Sporting Kansas City",
        "minnesota united" to "Minnesota United",
        "real salt lake" to "Real Salt Lake",
        "colorado rapids" to "Colorado Rapids",
        "dc united" to "DC United",
        "new england revolution" to "New England Revolution",
        "san jose earthquakes" to "San Jose Earthquakes",

        // National teams (Italian -> English)
        "italia" to "Italy",
        "francia" to "France",
        "spagna" to "Spain",
        "germania" to "Germany",
        "inghilterra" to "England",
        "irlanda" to "Ireland",
        "galles" to "Wales",
        "portogallo" to "Portugal",
        "olanda" to "Netherlands",
        "paesi bassi" to "Netherlands",
        "belgio" to "Belgium",
        "croazia" to "Croatia",
        "svizzera" to "Switzerland",
        "austria" to "Austria",
        "polonia" to "Poland",
        "scozia" to "Scotland",
        "danimarca" to "Denmark",
        "svezia" to "Sweden",
        "norvegia" to "Norway",
        "turchia" to "Turkey",
        "grecia" to "Greece",
        "serbia" to "Serbia",
        "ucraina" to "Ukraine",
        "ungheria" to "Hungary",
        "repubblica ceca" to "Czech Republic",
        "argentina" to "Argentina",
        "brasile" to "Brazil",
        "uruguay" to "Uruguay",
        "colombia" to "Colombia",
        "messico" to "Mexico",
        "stati uniti" to "USA",
        "giappone" to "Japan",
        "marocco" to "Morocco",
        "nuova zelanda" to "New Zealand",
        "sudafrica" to "South Africa",
        "australia" to "Australia",

        // Basketball (Italy LBA, EuroLeague & ALL 30 NBA teams)
        "olimpia milano" to "Olimpia Milano",
        "ea7 milano" to "Olimpia Milano",
        "ea7 emporio armani milano" to "Olimpia Milano",
        "virtus bologna" to "Virtus Bologna",
        "virtus segafredo" to "Virtus Bologna",
        "virtus segafredo bologna" to "Virtus Bologna",
        "reyer venezia" to "Reyer Venezia",
        "umana reyer venezia" to "Reyer Venezia",
        "dinamo sassari" to "Dinamo Sassari",
        "banco di sardegna sassari" to "Dinamo Sassari",
        "germani brescia" to "Brescia Basket",
        "pallacanestro brescia" to "Brescia Basket",
        "dolomiti energia trentino" to "Aquila Trento",
        "aquila trento" to "Aquila Trento",
        "trento basket" to "Aquila Trento",
        "pallacanestro reggiana" to "Reggiana Basket",
        "unahotels reggio emilia" to "Reggiana Basket",
        "derthona" to "Derthona Basket",
        "bertram derthona" to "Derthona Basket",
        "tortona" to "Derthona Basket",
        "napoli basket" to "Napoli Basket",
        "pallacanestro trieste" to "Trieste Basket",
        "trapani shark" to "Trapani Shark",
        "nutribullet treviso" to "Treviso Basket",
        "treviso basket" to "Treviso Basket",
        "openjobmetis varese" to "Varese Basket",
        "varese" to "Varese Basket",
        "scafati" to "Scafati Basket",
        "pistoia" to "Pistoia Basket",
        "vanoli cremona" to "Vanoli Cremona",
        "anadolu efes" to "Anadolu Efes",
        "efes" to "Anadolu Efes",
        "maccabi tel aviv" to "Maccabi Tel Aviv",
        "partizan" to "Partizan",
        "partizan belgrado" to "Partizan",
        "crvena zvezda" to "Crvena Zvezda",
        "zalgiris" to "Zalgiris Kaunas",
        "zalgiris kaunas" to "Zalgiris Kaunas",
        "baskonia" to "Baskonia",
        "asvel" to "ASVEL",
        "paris basketball" to "Paris Basketball",
        "alba berlin" to "Alba Berlin",
        "alba berlino" to "Alba Berlin",
        "lakers" to "Los Angeles Lakers",
        "la lakers" to "Los Angeles Lakers",
        "celtics" to "Boston Celtics",
        "warriors" to "Golden State Warriors",
        "bulls" to "Chicago Bulls",
        "heat" to "Miami Heat",
        "knicks" to "New York Knicks",
        "nuggets" to "Denver Nuggets",
        "bucks" to "Milwaukee Bucks",
        "suns" to "Phoenix Suns",
        "mavericks" to "Dallas Mavericks",
        "mavs" to "Dallas Mavericks",
        "thunder" to "Oklahoma City Thunder",
        "okc" to "Oklahoma City Thunder",
        "76ers" to "Philadelphia 76ers",
        "sixers" to "Philadelphia 76ers",
        "clippers" to "Los Angeles Clippers",
        "la clippers" to "Los Angeles Clippers",
        "nets" to "Brooklyn Nets",
        "timberwolves" to "Minnesota Timberwolves",
        "wolves nba" to "Minnesota Timberwolves",
        "cavaliers" to "Cleveland Cavaliers",
        "cavs" to "Cleveland Cavaliers",
        "pacers" to "Indiana Pacers",
        "magic" to "Orlando Magic",
        "hawks" to "Atlanta Hawks",
        "rockets" to "Houston Rockets",
        "grizzlies" to "Memphis Grizzlies",
        "kings" to "Sacramento Kings",
        "pelicans" to "New Orleans Pelicans",
        "raptors" to "Toronto Raptors",
        "spurs" to "San Antonio Spurs",
        "san antonio spurs" to "San Antonio Spurs",
        "pistons" to "Detroit Pistons",
        "hornets" to "Charlotte Hornets",
        "wizards" to "Washington Wizards",
        "jazz" to "Utah Jazz",
        "trail blazers" to "Portland Trail Blazers",
        "blazers" to "Portland Trail Blazers",

        // Volleyball (Italy SuperLega & Serie A1 Femminile)
        "sir susa vim perugia" to "Perugia Volley",
        "sir safety perugia" to "Perugia Volley",
        "itas trentino" to "Trentino Volley",
        "trentino volley" to "Trentino Volley",
        "lube civitanova" to "Lube Civitanova",
        "cucine lube civitanova" to "Lube Civitanova",
        "gas sales piacenza" to "Piacenza Volley",
        "modena volley" to "Modena Volley",
        "valsa group modena" to "Modena Volley",
        "powervolley milano" to "Powervolley Milano",
        "allianz milano" to "Powervolley Milano",
        "rana verona" to "Verona Volley",
        "vero volley monza" to "Vero Volley Monza",
        "imoco conegliano" to "Imoco Conegliano",
        "prosecco doc imoco conegliano" to "Imoco Conegliano",
        "conegliano" to "Imoco Conegliano",
        "savino del bene scandicci" to "Scandicci",
        "scandicci" to "Scandicci",
        "igor gorgonzola novara" to "Novara Volley",
        "vero volley milano" to "Vero Volley Milano",
        "chieri" to "Chieri Volley",

        // Rugby (URC, Top 14, Premiership, Six Nations)
        "benetton" to "Benetton",
        "benetton treviso" to "Benetton",
        "benetton rugby" to "Benetton",
        "zebre" to "Zebre Parma",
        "zebre parma" to "Zebre Parma",
        "leinster" to "Leinster",
        "munster" to "Munster",
        "ulster" to "Ulster",
        "connacht" to "Connacht",
        "stade toulousain" to "Toulouse",
        "la rochelle" to "La Rochelle",
        "bordeaux begles" to "Bordeaux Begles",
        "racing 92" to "Racing 92",
        "stade francais" to "Stade Francais",
        "toulon" to "Toulon",
        "saracens" to "Saracens",
        "harlequins" to "Harlequins",
        "leicester tigers" to "Leicester Tigers",
        "northampton saints" to "Northampton Saints",
        "bath rugby" to "Bath",
        "glasgow warriors" to "Glasgow Warriors",
        "edinburgh rugby" to "Edinburgh",
        "bulls" to "Bulls",
        "stormers" to "Stormers",

        // NFL (key nicknames -> full official names)
        "chiefs" to "Kansas City Chiefs",
        "49ers" to "San Francisco 49ers",
        "eagles" to "Philadelphia Eagles",
        "cowboys" to "Dallas Cowboys",
        "bills" to "Buffalo Bills",
        "ravens" to "Baltimore Ravens",
        "bengals" to "Cincinnati Bengals",
        "lions" to "Detroit Lions",
        "packers" to "Green Bay Packers",
        "vikings" to "Minnesota Vikings",
        "dolphins" to "Miami Dolphins",
        "patriots" to "New England Patriots",
        "jets" to "New York Jets",
        "giants" to "New York Giants",
        "steelers" to "Pittsburgh Steelers",
        "texans" to "Houston Texans",
        "rams" to "Los Angeles Rams",
        "chargers" to "Los Angeles Chargers",
        "seahawks" to "Seattle Seahawks",
        "broncos" to "Denver Broncos",
        "raiders" to "Las Vegas Raiders",
        "buccaneers" to "Tampa Bay Buccaneers",
        "saints" to "New Orleans Saints",
        "falcons" to "Atlanta Falcons",
        "bears" to "Chicago Bears",
        "commanders" to "Washington Commanders",
        "colts" to "Indianapolis Colts",
        "jaguars" to "Jacksonville Jaguars",
        "titans" to "Tennessee Titans",
        "browns" to "Cleveland Browns",
        "panthers" to "Carolina Panthers",
        "cardinals" to "Arizona Cardinals",

        // NHL (key nicknames -> full official names)
        "bruins" to "Boston Bruins",
        "maple leafs" to "Toronto Maple Leafs",
        "canadiens" to "Montreal Canadiens",
        "ny rangers" to "New York Rangers",
        "islanders" to "New York Islanders",
        "penguins" to "Pittsburgh Penguins",
        "capitals" to "Washington Capitals",
        "oilers" to "Edmonton Oilers",
        "avalanche" to "Colorado Avalanche",
        "golden knights" to "Vegas Golden Knights",
        "lightning" to "Tampa Bay Lightning",
        "florida panthers" to "Florida Panthers",
        "hurricanes" to "Carolina Hurricanes",
        "blackhawks" to "Chicago Blackhawks",
        "red wings" to "Detroit Red Wings",
        "flyers" to "Philadelphia Flyers",
        "devils" to "New Jersey Devils",
        "canucks" to "Vancouver Canucks",
        "flames" to "Calgary Flames",
        "stars" to "Dallas Stars",
        "predators" to "Nashville Predators",
        "wild" to "Minnesota Wild",
        "blues" to "St. Louis Blues",
        "kraken" to "Seattle Kraken",
        "ducks" to "Anaheim Ducks",
        "sharks" to "San Jose Sharks",
        "la kings" to "Los Angeles Kings",
        "senators" to "Ottawa Senators",
        "sabres" to "Buffalo Sabres",
        "blue jackets" to "Columbus Blue Jackets",

        // MLB (key nicknames -> full official names)
        "yankees" to "New York Yankees",
        "dodgers" to "Los Angeles Dodgers",
        "red sox" to "Boston Red Sox",
        "cubs" to "Chicago Cubs",
        "astros" to "Houston Astros",
        "braves" to "Atlanta Braves",
        "phillies" to "Philadelphia Phillies",
        "mets" to "New York Mets",
        "padres" to "San Diego Padres",
        "orioles" to "Baltimore Orioles",
        "mariners" to "Seattle Mariners",
        "blue jays" to "Toronto Blue Jays",
        "guardians" to "Cleveland Guardians",
        "twins" to "Minnesota Twins",
        "brewers" to "Milwaukee Brewers",
        "diamondbacks" to "Arizona Diamondbacks",
        "tigers" to "Detroit Tigers",
        "royals" to "Kansas City Royals",
        "rays" to "Tampa Bay Rays",
        "reds" to "Cincinnati Reds",
        "pirates" to "Pittsburgh Pirates",
        "angels" to "Los Angeles Angels",
        "white sox" to "Chicago White Sox",
        "rockies" to "Colorado Rockies",
        "marlins" to "Miami Marlins",
        "nationals" to "Washington Nationals",
        "athletics" to "Athletics",
        "sf giants" to "San Francisco Giants",
        "st louis cardinals" to "St. Louis Cardinals",
        "texas rangers" to "Texas Rangers"
    )

    private val serieATeams = setOf(
        "inter milan", "ac milan", "juventus", "as roma", "lazio", "napoli", "atalanta",
        "fiorentina", "bologna", "torino", "udinese", "genoa", "cagliari", "hellas verona",
        "empoli", "lecce", "parma", "como", "venezia", "monza", "sassuolo", "pisa", "cremonese"
    )
    private val serieBTeams = setOf(
        "palermo", "bari", "sampdoria", "spezia", "modena", "cesena", "catanzaro", "mantova",
        "cosenza", "reggiana", "sudtirol", "cittadella", "carrarese", "juve stabia", "brescia",
        "salernitana", "frosinone", "sassuolo", "pisa", "cremonese", "avellino", "padova",
        "pescara", "virtus entella", "benevento", "ascoli", "ternana", "arezzo", "empoli",
        "venezia", "monza"
    )
    private val premierTeams = setOf(
        "arsenal", "liverpool", "manchester city", "manchester united", "chelsea", "tottenham",
        "newcastle", "aston villa", "brighton", "west ham", "everton", "fulham", "crystal palace",
        "brentford", "bournemouth", "nottingham forest", "sunderland", "burnley", "wolverhampton",
        "leicester", "ipswich", "southampton", "leeds"
    )
    private val championshipTeams = setOf(
        "sheffield united", "sheffield wednesday", "coventry city", "middlesbrough", "norwich city",
        "watford", "west bromwich albion", "blackburn rovers", "bristol city", "millwall",
        "stoke city", "swansea city", "hull city", "queens park rangers", "preston north end",
        "derby county", "portsmouth", "oxford united", "birmingham city", "wrexham",
        "charlton athletic", "sunderland", "burnley", "leeds", "leicester", "ipswich", "southampton"
    )
    private val laligaTeams = setOf(
        "real madrid", "barcelona", "atletico madrid", "sevilla", "valencia", "villarreal",
        "real sociedad", "athletic bilbao", "real betis", "girona", "celta vigo", "getafe",
        "osasuna", "mallorca", "espanyol", "rayo vallecano", "las palmas", "alaves", "leganes",
        "real valladolid", "levante", "elche", "real oviedo"
    )
    private val bundesligaTeams = setOf(
        "bayern munich", "borussia dortmund", "rb leipzig", "bayer leverkusen", "stuttgart",
        "eintracht frankfurt", "wolfsburg", "freiburg", "borussia monchengladbach", "werder bremen",
        "hoffenheim", "union berlin", "mainz", "augsburg", "st. pauli", "heidenheim", "bochum",
        "holstein kiel", "fc koln", "hamburger sv"
    )
    private val ligue1Teams = setOf(
        "paris sg", "marseille", "lyon", "monaco", "lille", "nice", "rennes", "lens", "brest",
        "strasbourg", "toulouse", "nantes", "auxerre", "reims", "angers", "le havre",
        "montpellier", "saint-etienne", "paris fc", "lorient", "metz"
    )
    private val mlsTeams = setOf(
        "inter miami", "los angeles fc", "la galaxy", "new york city fc", "new york red bulls",
        "seattle sounders", "atlanta united", "columbus crew", "fc cincinnati", "orlando city",
        "philadelphia union", "portland timbers", "toronto fc", "cf montreal", "vancouver whitecaps",
        "houston dynamo", "fc dallas", "austin fc", "chicago fire", "nashville sc", "charlotte fc",
        "st. louis city sc", "san diego fc", "sporting kansas city", "minnesota united",
        "real salt lake", "colorado rapids", "dc united", "new england revolution", "san jose earthquakes"
    )
    private val eredivisieTeams = setOf(
        "ajax", "psv", "feyenoord", "az alkmaar", "twente", "utrecht", "nec nijmegen",
        "heerenveen", "groningen", "go ahead eagles", "sparta rotterdam", "fortuna sittard",
        "heracles almelo", "pec zwolle", "nac breda", "willem ii", "rkc waalwijk", "almere city",
        "excelsior", "fc volendam", "telstar", "ado den haag"
    )
    private val belgianTeams = setOf(
        "club brugge", "cercle brugge", "anderlecht", "genk", "gent", "union saint-gilloise",
        "royal antwerp", "standard liege", "charleroi", "mechelen", "oh leuven", "westerlo",
        "sint-truiden", "kortrijk", "dender", "beerschot", "zulte waregem", "raal la louviere"
    )
    private val scottishTeams = setOf(
        "celtic", "rangers", "hearts", "hibernian", "aberdeen", "dundee united",
        "kilmarnock", "motherwell", "st. mirren"
    )
    private val portugalTeams = setOf("benfica", "fc porto", "sporting cp", "braga", "vitoria guimaraes")
    private val turkishTeams = setOf(
        "galatasaray", "fenerbahce", "besiktas", "trabzonspor", "istanbul basaksehir", "samsunspor"
    )
    private val greekTeams = setOf("olympiacos", "paok", "panathinaikos", "aek athens", "aris thessaloniki")
    private val swissTeams = setOf("young boys", "basel", "fc zurich", "fc lugano", "servette")
    private val austrianTeams = setOf("rb salzburg", "sturm graz", "rapid vienna", "austria vienna", "lask")
    private val saudiTeams = setOf("al hilal", "al nassr", "al ittihad", "al ahli", "al shabab", "al ettifaq", "al qadsiah")
    private val libertadoresTeams = setOf(
        "flamengo", "palmeiras", "boca juniors", "river plate", "sao paulo", "botafogo",
        "corinthians", "fluminense", "santos", "gremio", "internacional", "atletico mineiro",
        "cruzeiro", "racing club", "independiente", "san lorenzo", "penarol"
    )
    private val nbaTeams = setOf(
        "los angeles lakers", "boston celtics", "golden state warriors", "chicago bulls",
        "miami heat", "new york knicks", "denver nuggets", "milwaukee bucks", "phoenix suns",
        "dallas mavericks", "oklahoma city thunder", "philadelphia 76ers", "los angeles clippers",
        "brooklyn nets", "minnesota timberwolves", "cleveland cavaliers", "indiana pacers",
        "orlando magic", "atlanta hawks", "houston rockets", "memphis grizzlies",
        "sacramento kings", "new orleans pelicans", "toronto raptors", "san antonio spurs",
        "detroit pistons", "charlotte hornets", "washington wizards", "utah jazz",
        "portland trail blazers"
    )
    private val lbaBasketTeams = setOf(
        "olimpia milano", "virtus bologna", "reyer venezia", "dinamo sassari", "brescia basket",
        "aquila trento", "reggiana basket", "derthona basket", "napoli basket", "trieste basket",
        "trapani shark", "treviso basket", "varese basket", "scafati basket", "pistoia basket",
        "vanoli cremona"
    )
    private val euroleagueTeams = setOf(
        "olimpia milano", "virtus bologna", "anadolu efes", "maccabi tel aviv", "partizan",
        "crvena zvezda", "zalgiris kaunas", "baskonia", "asvel", "paris basketball", "alba berlin"
    )
    private val volleyTeams = setOf(
        "perugia volley", "trentino volley", "lube civitanova", "piacenza volley", "modena volley",
        "powervolley milano", "verona volley", "vero volley monza", "imoco conegliano",
        "scandicci", "novara volley", "vero volley milano", "chieri volley"
    )
    private val rugbyTeams = setOf(
        "benetton", "zebre parma", "leinster", "munster", "ulster", "connacht", "la rochelle",
        "bordeaux begles", "racing 92", "stade francais", "toulon", "saracens", "harlequins",
        "leicester tigers", "northampton saints", "bath", "glasgow warriors", "edinburgh",
        "stormers"
    )
    private val nflTeams = setOf(
        "kansas city chiefs", "san francisco 49ers", "philadelphia eagles", "dallas cowboys",
        "buffalo bills", "baltimore ravens", "cincinnati bengals", "detroit lions",
        "green bay packers", "minnesota vikings", "miami dolphins", "new england patriots",
        "new york jets", "new york giants", "pittsburgh steelers", "houston texans",
        "los angeles rams", "los angeles chargers", "seattle seahawks", "denver broncos",
        "las vegas raiders", "tampa bay buccaneers", "new orleans saints", "atlanta falcons",
        "chicago bears", "washington commanders", "indianapolis colts", "jacksonville jaguars",
        "tennessee titans", "cleveland browns", "carolina panthers", "arizona cardinals"
    )
    private val nhlTeams = setOf(
        "boston bruins", "toronto maple leafs", "montreal canadiens", "new york rangers",
        "new york islanders", "pittsburgh penguins", "washington capitals", "edmonton oilers",
        "colorado avalanche", "vegas golden knights", "tampa bay lightning", "florida panthers",
        "carolina hurricanes", "chicago blackhawks", "detroit red wings", "philadelphia flyers",
        "new jersey devils", "vancouver canucks", "calgary flames", "dallas stars",
        "nashville predators", "minnesota wild", "st. louis blues", "seattle kraken",
        "anaheim ducks", "san jose sharks", "los angeles kings", "ottawa senators",
        "buffalo sabres", "columbus blue jackets"
    )
    private val mlbTeams = setOf(
        "new york yankees", "los angeles dodgers", "boston red sox", "chicago cubs",
        "houston astros", "atlanta braves", "philadelphia phillies", "new york mets",
        "san diego padres", "baltimore orioles", "seattle mariners", "toronto blue jays",
        "cleveland guardians", "minnesota twins", "milwaukee brewers", "arizona diamondbacks",
        "detroit tigers", "kansas city royals", "tampa bay rays", "cincinnati reds",
        "pittsburgh pirates", "los angeles angels", "chicago white sox", "colorado rockies",
        "miami marlins", "washington nationals", "athletics", "san francisco giants",
        "st. louis cardinals", "texas rangers"
    )

    fun detectBroadcaster(
        channelName: String,
        categoryName: String = "",
        programTitle: String = ""
    ): SportBroadcaster {
        val chLower = channelName.lowercase(Locale.ROOT)
        val catLower = categoryName.lowercase(Locale.ROOT)
        val titleLower = programTitle.lowercase(Locale.ROOT)

        detectFromSingle(chLower)?.let { return it }
        detectFromSingle(catLower)?.let { return it }
        detectFromSingle(titleLower)?.let { return it }
        return SportBroadcaster.OTHER
    }

    private fun detectFromSingle(text: String): SportBroadcaster? {
        if (text.isBlank()) return null
        if (text.contains("dazn")) return SportBroadcaster.DAZN
        if (
            text.contains("sky sport") ||
            text.contains("sky calcio") ||
            text.contains("sky uno") ||
            text.contains("sky arena") ||
            text.contains("sky f1") ||
            text.contains("sky motogp") ||
            text.contains("sky tennis") ||
            text.contains("sky nba") ||
            text.contains("sky golf") ||
            text.contains("sky football") ||
            text.contains("sky 25") ||
            text.contains("now sport") ||
            text.contains("now tv") ||
            Regex("""\bsky\b.*\b(25\d|sport|sports|calcio|f1|nba|tennis|motogp|bundesliga|premier|basket|volley|rugby)\b""").containsMatchIn(text)
        ) {
            return SportBroadcaster.SKY
        }
        if (text.contains("prime video") || text.contains("amazon prime")) return SportBroadcaster.PRIME_VIDEO
        if (
            text.contains("apple tv") ||
            text.contains("appletv") ||
            text.contains("mls season pass") ||
            Regex("""\bmls\b""").containsMatchIn(text)
        ) {
            return SportBroadcaster.APPLE_TV_MLS
        }
        if (text.contains("como tv") || text.contains("comotv") || text.contains("mola tv") || text.contains("mola ")) {
            return SportBroadcaster.COMO_TV
        }
        if (text.contains("tnt sport") || text.contains("bt sport")) return SportBroadcaster.TNT_SPORTS
        if (text.contains("bein")) return SportBroadcaster.BEIN_SPORTS
        if (text.contains("movistar") || text.contains("m+ liga") || text.contains("m+ campeones") || text.contains("laliga tv")) {
            return SportBroadcaster.MOVISTAR
        }
        if (text.contains("canal+") || text.contains("canal plus") || text.contains("canal foot")) {
            return SportBroadcaster.CANAL_PLUS
        }
        if (text.contains("espn")) return SportBroadcaster.ESPN
        if (text.contains("fox sport")) return SportBroadcaster.FOX_SPORTS
        if (text.contains("paramount") || text.contains("cbs sport") || text.contains("peacock")) {
            return SportBroadcaster.PARAMOUNT
        }
        if (text.contains("eurosport")) return SportBroadcaster.EUROSPORT
        if (text.contains("rai sport") || text.contains("raisport")) return SportBroadcaster.RAI_SPORT
        if (text.contains("sportitalia")) return SportBroadcaster.SPORTITALIA
        if (text.contains("canale 5") || text.contains("italia 1") || text.contains("mediaset")) {
            return SportBroadcaster.MEDIASET
        }
        if (
            text.contains("ziggo") ||
            text.contains("sport tv") ||
            text.contains("sporttv") ||
            text.contains("arena sport") ||
            text.contains("cosmote") ||
            text.contains("nova sport") ||
            text.contains("polsat") ||
            text.contains("supersport") ||
            text.contains("viaplay") ||
            text.contains("eleven sport") ||
            text.contains("play sports") ||
            text.contains("voo sport") ||
            text.contains("setanta") ||
            text.contains("optus sport") ||
            text.contains("stan sport") ||
            text.contains("tsn") ||
            text.contains("sportsnet") ||
            text.contains("stranieri") ||
            Regex("""^(?:uk|us|usa|es|de|fr|nl|pt|tr|gr|be|ar|br|pl|hr|rs)\s*[:|\-]""").containsMatchIn(text)
        ) {
            return SportBroadcaster.FOREIGN_SPORT
        }
        return null
    }

    fun extractForeignNetworkLabel(channelName: String): String {
        val lower = channelName.lowercase(Locale.ROOT)
        return when {
            lower.contains("ziggo") -> "ZIGGO"
            lower.contains("sport tv") || lower.contains("sporttv") -> "SPORT TV"
            lower.contains("arena sport") -> "ARENA"
            lower.contains("cosmote") -> "COSMOTE"
            lower.contains("nova sport") -> "NOVA"
            lower.contains("polsat") -> "POLSAT"
            lower.contains("supersport") -> "SUPERSPORT"
            lower.contains("viaplay") -> "VIAPLAY"
            lower.contains("eleven") -> "ELEVEN"
            lower.contains("play sports") -> "PLAY SPORTS"
            lower.contains("voo sport") -> "VOO SPORT"
            lower.contains("setanta") -> "SETANTA"
            lower.contains("optus") -> "OPTUS"
            lower.contains("stan sport") -> "STAN"
            lower.contains("sportsnet") -> "SPORTSNET"
            lower.contains("tsn") -> "TSN"
            lower.contains("nbc") -> "NBC"
            else -> {
                val cleaned = channelName
                    .replace(bracketNoiseRegex, "")
                    .replace(qualitySuffixRegex, "")
                    .substringBefore('|')
                    .substringBefore(':')
                    .trim()
                cleaned.split(whitespaceRegex).take(2).joinToString(" ").take(11).uppercase(Locale.ROOT)
            }
        }
    }

    fun parseMatch(
        programTitle: String?,
        channelName: String,
        categoryName: String = "",
        programDescription: String = ""
    ): ParsedSportMatch? {
        // Reject idle / off-air / channel-name-only EPG titles immediately (e.g. Sky Sport 251–259 standby)
        if (!programTitle.isNullOrBlank() && isNoProgrammingEpgTitle(programTitle, channelName)) {
            return null
        }

        val broadcaster = detectBroadcaster(channelName, categoryName, programTitle.orEmpty())
        // NEVER include programDescription in competition/sport detection — Sky/DAZN channel promo
        // descriptions often list "UEFA Champions League, Serie A, F1, NBA..." even on unrelated events!
        val titleAndChannelContext = listOfNotNull(programTitle, channelName, categoryName)
            .joinToString(" ")

        fun buildMatch(home: String, away: String): ParsedSportMatch? {
            // 1. Detect sport FIRST from raw teams + title/channel context (before any football aliases!)
            val preliminarySport = detectSportCategory(
                competitionLabel = "",
                combinedContext = titleAndChannelContext,
                homeQuery = resolveCanonicalTeamQuery(home, SportCategory.OTHER, allowKnownMultiSport = true),
                awayQuery = resolveCanonicalTeamQuery(away, SportCategory.OTHER, allowKnownMultiSport = true)
            )
            // Non-team sports (Motorsport, Tennis, Combat, Winter/Cycling/Golf/Swimming/Athletics) MUST NEVER
            // become fake 2-team matchup cards when splitting hyphenated program titles!
            if (preliminarySport in setOf(SportCategory.MOTORSPORT, SportCategory.TENNIS, SportCategory.COMBAT)) {
                return null
            }
            val hasNonFootballSignal = winterSportRegex.containsMatchIn(titleAndChannelContext) ||
                swimmingSportRegex.containsMatchIn(titleAndChannelContext) ||
                athleticsSportRegex.containsMatchIn(titleAndChannelContext) ||
                otherDisciplineRegex.containsMatchIn(titleAndChannelContext) ||
                cyclingSportRegex.containsMatchIn(titleAndChannelContext) ||
                golfSportRegex.containsMatchIn(titleAndChannelContext)
            if (hasNonFootballSignal) {
                return null
            }

            // If sport is OTHER, check whether the two teams are known football clubs or airing on a dedicated sports broadcaster
            val sportCategory = if (preliminarySport == SportCategory.OTHER) {
                val fbHome = resolveCanonicalTeamQuery(home, SportCategory.FOOTBALL).lowercase(Locale.ROOT)
                val fbAway = resolveCanonicalTeamQuery(away, SportCategory.FOOTBALL).lowercase(Locale.ROOT)
                val dedicatedSportsBroadcaster = broadcaster in setOf(
                    SportBroadcaster.DAZN,
                    SportBroadcaster.SKY,
                    SportBroadcaster.COMO_TV,
                    SportBroadcaster.PRIME_VIDEO,
                    SportBroadcaster.APPLE_TV_MLS,
                    SportBroadcaster.TNT_SPORTS,
                    SportBroadcaster.BEIN_SPORTS,
                    SportBroadcaster.MOVISTAR,
                    SportBroadcaster.CANAL_PLUS,
                    SportBroadcaster.FOREIGN_SPORT
                )
                if (isKnownFootballTeam(fbHome) || isKnownFootballTeam(fbAway) || dedicatedSportsBroadcaster) {
                    SportCategory.FOOTBALL
                } else {
                    SportCategory.OTHER
                }
            } else {
                preliminarySport
            }

            // 2. Resolve team aliases STRICTLY within the detected sport!
            val homeQuery = resolveCanonicalTeamQuery(home, sportCategory)
            val awayQuery = resolveCanonicalTeamQuery(away, sportCategory)

            // 3. Detect competition STRICTLY scoped to the detected sport!
            val explicitCompetition = detectCompetition(titleAndChannelContext, sportCategory)
            val inferredCompetition = explicitCompetition.ifBlank {
                inferCompetitionFromTeams(homeQuery, awayQuery, broadcaster, sportCategory)
            }

            val (homePrimary, homeSecondary) = resolveTeamColors(homeQuery)
            val (awayPrimary, awaySecondary) = resolveTeamColors(awayQuery)
            val customLabel = if (broadcaster == SportBroadcaster.FOREIGN_SPORT) {
                extractForeignNetworkLabel(channelName)
            } else {
                ""
            }
            return ParsedSportMatch(
                homeTeam = home,
                awayTeam = away,
                homeSearchQuery = homeQuery,
                awaySearchQuery = awayQuery,
                competitionLabel = inferredCompetition,
                broadcaster = broadcaster,
                broadcasterLabel = customLabel,
                homePrimaryColorArgb = homePrimary,
                homeSecondaryColorArgb = homeSecondary,
                awayPrimaryColorArgb = awayPrimary,
                awaySecondaryColorArgb = awaySecondary,
                sportCategory = sportCategory
            )
        }

        // 1. Primary source: EPG program title (live or scheduled)
        if (!programTitle.isNullOrBlank()) {
            extractTeamsFromText(programTitle)?.let { (home, away) ->
                buildMatch(home, away)?.let { return it }
            }
        }

        // 2. Secondary source: event-named IPTV channels (e.g., "IT: DAZN 1 | Inter - Milan", "Apple TV MLS 2: Inter Miami - LAFC")
        if (channelName.isNotBlank() && parseSkySport25xNumber(channelName, categoryName) == null) {
            extractTeamsFromText(channelName)?.let { (home, away) ->
                buildMatch(home, away)?.let { return it }
            }
        }

        // 3. Tertiary source: short first sentence of EPG description (skip for Sky 251-259 promo boilerplate)
        if (programDescription.isNotBlank() && parseSkySport25xNumber(channelName, categoryName) == null) {
            val firstSegment = programDescription
                .substringBefore('.')
                .substringBefore('\n')
                .take(96)
            extractTeamsFromText(firstSegment)?.let { (home, away) ->
                buildMatch(home, away)?.let { return it }
            }
        }

        return null
    }

    fun detectSportCategory(
        competitionLabel: String,
        combinedContext: String = "",
        homeQuery: String = "",
        awayQuery: String = ""
    ): SportCategory {
        val compUpper = competitionLabel.uppercase(Locale.ROOT)
        val ctxLower = combinedContext.lowercase(Locale.ROOT)
        val h = homeQuery.lowercase(Locale.ROOT)
        val a = awayQuery.lowercase(Locale.ROOT)

        return when {
            // Non-team / Winter / Aquatic / Athletics / Cycling / Golf -> OTHER (NEVER Football!)
            winterSportRegex.containsMatchIn(ctxLower) ||
                swimmingSportRegex.containsMatchIn(ctxLower) ||
                athleticsSportRegex.containsMatchIn(ctxLower) ||
                otherDisciplineRegex.containsMatchIn(ctxLower) ||
                cyclingSportRegex.containsMatchIn(ctxLower) ||
                golfSportRegex.containsMatchIn(ctxLower) ->
                SportCategory.OTHER

            // Multi-sport team & individual categories checked strictly BEFORE Football
            compUpper in setOf("NBA", "WNBA", "EUROLEGA", "EUROCUP BASKET", "LBA BASKET", "ACB BASKET") ||
                h in nbaTeams || a in nbaTeams ||
                h in lbaBasketTeams || a in lbaBasketTeams ||
                (h in euroleagueTeams && a in euroleagueTeams) ||
                basketballSportRegex.containsMatchIn(ctxLower) ->
                SportCategory.BASKETBALL

            compUpper in setOf("SUPERLEGA VOLLEY", "CEV VOLLEY") ||
                h in volleyTeams || a in volleyTeams ||
                volleyballSportRegex.containsMatchIn(ctxLower) ->
                SportCategory.VOLLEYBALL

            compUpper in setOf("6 NAZIONI", "URC RUGBY", "TOP 14 RUGBY", "PREMIERSHIP RUGBY", "RUGBY CHAMPIONS") ||
                h in rugbyTeams || a in rugbyTeams ||
                rugbySportRegex.containsMatchIn(ctxLower) ->
                SportCategory.RUGBY

            compUpper == "NHL" || h in nhlTeams || a in nhlTeams ||
                hockeySportRegex.containsMatchIn(ctxLower) ->
                SportCategory.HOCKEY

            compUpper == "NFL" || h in nflTeams || a in nflTeams ||
                americanFootballSportRegex.containsMatchIn(ctxLower) ->
                SportCategory.AMERICAN_FOOTBALL

            compUpper == "MLB" || h in mlbTeams || a in mlbTeams ||
                baseballSportRegex.containsMatchIn(ctxLower) ->
                SportCategory.BASEBALL

            compUpper == "HANDBALL" ||
                handballSportRegex.containsMatchIn(ctxLower) ->
                SportCategory.HANDBALL

            compUpper in setOf("F1", "MOTOGP", "SBK") ||
                motorsportSportRegex.containsMatchIn(ctxLower) ->
                SportCategory.MOTORSPORT

            compUpper in setOf("ATP", "WTA", "ATP FINALS", "WIMBLEDON", "ROLAND GARROS", "AUSTRALIAN OPEN", "US OPEN TENNIS", "DAVIS CUP") ||
                tennisSportRegex.containsMatchIn(ctxLower) ->
                SportCategory.TENNIS

            compUpper == "UFC" ||
                combatSportRegex.containsMatchIn(ctxLower) ->
                SportCategory.COMBAT

            compUpper in FOOTBALL_COMPETITION_LABELS ||
                isKnownFootballTeam(h) || isKnownFootballTeam(a) ||
                footballSportRegex.containsMatchIn(ctxLower) ->
                SportCategory.FOOTBALL

            else -> SportCategory.OTHER
        }
    }

    private fun isKnownFootballTeam(teamLower: String): Boolean {
        if (teamLower.isBlank()) return false
        return teamLower in serieATeams ||
            teamLower in serieBTeams ||
            teamLower in premierTeams ||
            teamLower in championshipTeams ||
            teamLower in laligaTeams ||
            teamLower in bundesligaTeams ||
            teamLower in ligue1Teams ||
            teamLower in mlsTeams ||
            teamLower in eredivisieTeams ||
            teamLower in belgianTeams ||
            teamLower in scottishTeams ||
            teamLower in portugalTeams ||
            teamLower in turkishTeams ||
            teamLower in greekTeams ||
            teamLower in swissTeams ||
            teamLower in austrianTeams ||
            teamLower in saudiTeams ||
            teamLower in libertadoresTeams
    }

    private val FOOTBALL_COMPETITION_LABELS = setOf(
        "SERIE A", "SERIE B", "SERIE C", "COPPA ITALIA", "SUPERCOPPA",
        "PREMIER LEAGUE", "CHAMPIONSHIP", "FA CUP", "CARABAO CUP",
        "CHAMPIONS", "EUROPA LEAGUE", "CONFERENCE",
        "LALIGA", "LALIGA 2", "COPA DEL REY",
        "BUNDESLIGA", "2. BUNDESLIGA", "DFB POKAL", "AUSTRIAN BUNDESLIGA",
        "LIGUE 1", "LIGUE 2", "COUPE DE FRANCE",
        "EREDIVISIE", "EERSTE DIVISIE", "KNVB BEKER",
        "PRO LEAGUE", "CHALLENGER PRO",
        "SCOTTISH PREM", "LIGA PORTUGAL", "SUPER LIG", "SUPER LEAGUE",
        "SWISS SUPER LEAGUE", "BRASILEIRAO", "ARGENTINA LIGA", "LIGA MX",
        "MLS", "SAUDI PRO", "LIBERTADORES", "SUDAMERICANA",
        "NATIONS LEAGUE", "MONDIALI", "EURO"
    )

    private fun inferCompetitionFromTeams(
        homeQuery: String,
        awayQuery: String,
        broadcaster: SportBroadcaster,
        sportCategory: SportCategory = SportCategory.FOOTBALL
    ): String {
        val h = homeQuery.lowercase(Locale.ROOT)
        val a = awayQuery.lowercase(Locale.ROOT)
        return when (sportCategory) {
            SportCategory.BASKETBALL -> when {
                h in nbaTeams && a in nbaTeams -> "NBA"
                h in lbaBasketTeams && a in lbaBasketTeams -> "LBA BASKET"
                (h in euroleagueTeams || h in lbaBasketTeams) && (a in euroleagueTeams || a in lbaBasketTeams) -> "EUROLEGA"
                else -> ""
            }
            SportCategory.VOLLEYBALL -> if (h in volleyTeams && a in volleyTeams) "SUPERLEGA VOLLEY" else ""
            SportCategory.AMERICAN_FOOTBALL -> if (h in nflTeams && a in nflTeams) "NFL" else ""
            SportCategory.HOCKEY -> if (h in nhlTeams && a in nhlTeams) "NHL" else ""
            SportCategory.BASEBALL -> if (h in mlbTeams && a in mlbTeams) "MLB" else ""
            SportCategory.RUGBY -> if (h in rugbyTeams && a in rugbyTeams) "URC RUGBY" else ""
            SportCategory.FOOTBALL -> when {
                h in serieATeams && a in serieATeams -> "SERIE A"
                h in serieBTeams && a in serieBTeams -> "SERIE B"
                h in premierTeams && a in premierTeams -> "PREMIER LEAGUE"
                h in championshipTeams && a in championshipTeams -> "CHAMPIONSHIP"
                h in laligaTeams && a in laligaTeams -> "LALIGA"
                h in bundesligaTeams && a in bundesligaTeams -> "BUNDESLIGA"
                h in ligue1Teams && a in ligue1Teams -> "LIGUE 1"
                h in eredivisieTeams && a in eredivisieTeams -> "EREDIVISIE"
                h in belgianTeams && a in belgianTeams -> "PRO LEAGUE"
                h in mlsTeams || a in mlsTeams || broadcaster == SportBroadcaster.APPLE_TV_MLS -> "MLS"
                h in scottishTeams && a in scottishTeams -> "SCOTTISH PREM"
                h in portugalTeams && a in portugalTeams -> "LIGA PORTUGAL"
                h in turkishTeams && a in turkishTeams -> "SUPER LIG"
                h in greekTeams && a in greekTeams -> "SUPER LEAGUE"
                h in swissTeams && a in swissTeams -> "SWISS SUPER LEAGUE"
                h in austrianTeams && a in austrianTeams -> "AUSTRIAN BUNDESLIGA"
                h in saudiTeams && a in saudiTeams -> "SAUDI PRO"
                h in libertadoresTeams && a in libertadoresTeams -> "LIBERTADORES"
                isEuropeanTopClub(h) && isEuropeanTopClub(a) -> "CHAMPIONS"
                else -> ""
            }
            else -> ""
        }
    }

    private fun isEuropeanTopClub(team: String): Boolean {
        return team in serieATeams ||
            team in premierTeams ||
            team in laligaTeams ||
            team in bundesligaTeams ||
            team in ligue1Teams ||
            team in eredivisieTeams ||
            team in belgianTeams ||
            team in portugalTeams ||
            team in scottishTeams ||
            team in turkishTeams ||
            team in greekTeams ||
            team in swissTeams ||
            team in austrianTeams
    }

    private val clubColors: Map<String, Pair<Long, Long>> = mapOf(
        // Serie A & Serie B
        "inter milan" to (0xFF010E80L to 0xFF111318L),
        "ac milan" to (0xFFB90E1EL to 0xFF151518L),
        "juventus" to (0xFF141518L to 0xFFEAECEFL),
        "as roma" to (0xFF8B122AL to 0xFFF3B21BL),
        "lazio" to (0xFFB6D9EEL to 0xFF1E4C7AL),
        "napoli" to (0xFF12A0D7L to 0xFF0B3C74L),
        "atalanta" to (0xFF1D6FB8L to 0xFF12161DL),
        "fiorentina" to (0xFF4B2896L to 0xFFEDEAF7L),
        "bologna" to (0xFF9F1B2BL to 0xFF1A2A52L),
        "torino" to (0xFF881D2AL to 0xFFF1ECEEL),
        "udinese" to (0xFF1C1E22L to 0xFFE8ECF0L),
        "genoa" to (0xFF9E1624L to 0xFF102A54L),
        "cagliari" to (0xFF0E234AL to 0xFFB41B29L),
        "hellas verona" to (0xFF0A2E75L to 0xFFF4C41BL),
        "empoli" to (0xFF0D5EBAL to 0xFFE9F1FCL),
        "lecce" to (0xFFD11F26L to 0xFFF4C41BL),
        "parma" to (0xFFF4C61AL to 0xFF123E88L),
        "como" to (0xFF0057B8L to 0xFFE7F0FAL),
        "venezia" to (0xFF141619L to 0xFF008A52L),
        "monza" to (0xFFD11622L to 0xFFF5F5F7L),
        "sassuolo" to (0xFF008E46L to 0xFF151719L),
        "salernitana" to (0xFF7D1B2CL to 0xFFF2ECEEL),
        "sampdoria" to (0xFF0B58A8L to 0xFFCC1F2EL),
        "palermo" to (0xFFE98BB5L to 0xFF1A1A1EL),
        "bari" to (0xFFD41724L to 0xFFF5F5F7L),
        "brescia" to (0xFF0E56A8L to 0xFFEBF2FAL),
        "cremonese" to (0xFF8C8E94L to 0xFFC61D28L),
        "frosinone" to (0xFFF5C419L to 0xFF0B55A4L),
        "pisa" to (0xFF0C4A9EL to 0xFF16181EL),
        "spezia" to (0xFF1A1C20L to 0xFFECEEF2L),
        "modena" to (0xFFF5C400L to 0xFF0D3382L),
        "cesena" to (0xFF17181CL to 0xFFEFEFF2L),
        "catanzaro" to (0xFFC8102EL to 0xFFF7C600L),
        "mantova" to (0xFFC61D28L to 0xFFF5F5F7L),
        "reggiana" to (0xFF7F1926L to 0xFFF3EFEFL),
        "juve stabia" to (0xFFF4C400L to 0xFF0C3478L),
        "avellino" to (0xFF007A3DL to 0xFFECF7F1L),

        // Premier League & Championship
        "arsenal" to (0xFFDA020EL to 0xFF0E2952L),
        "liverpool" to (0xFFC8102EL to 0xFF00B2A9L),
        "manchester city" to (0xFF6CABDDL to 0xFF1C2C5BL),
        "manchester united" to (0xFFDA291CL to 0xFF17171AL),
        "chelsea" to (0xFF034694L to 0xFFDBE6F7L),
        "tottenham" to (0xFF132257L to 0xFFEBF0F7L),
        "newcastle" to (0xFF181A1EL to 0xFFE9ECEFL),
        "aston villa" to (0xFF670E36L to 0xFF95BFE5L),
        "brighton" to (0xFF0057B8L to 0xFFEAF2FCL),
        "west ham" to (0xFF7A263AL to 0xFF1BB1E7L),
        "everton" to (0xFF003399L to 0xFFE9F0FAL),
        "nottingham forest" to (0xFFDD0000L to 0xFFF5F5F7L),
        "sunderland" to (0xFFEB172BL to 0xFF16171AL),
        "burnley" to (0xFF6C1D45L to 0xFF99D6EAL),
        "wolverhampton" to (0xFFFDB913L to 0xFF1A1A1DL),
        "leeds" to (0xFFEDF1F7L to 0xFF1D428AL),

        // LaLiga
        "real madrid" to (0xFFEAF0F7L to 0xFF0D2C68L),
        "barcelona" to (0xFFA50044L to 0xFF004D98L),
        "atletico madrid" to (0xFFCB3524L to 0xFF1B3A76L),
        "sevilla" to (0xFFD40E1CL to 0xFFF5F5F7L),
        "valencia" to (0xFF18191CL to 0xFFF28500L),
        "villarreal" to (0xFFF6D215L to 0xFF0B3F85L),
        "real sociedad" to (0xFF0067B1L to 0xFFEAF3FAL),
        "athletic bilbao" to (0xFFEE2523L to 0xFF1A1B1EL),
        "real betis" to (0xFF00954CL to 0xFFEDF7F1L),
        "girona" to (0xFFCD122DL to 0xFFF5F5F7L),

        // Bundesliga
        "bayern munich" to (0xFFDC052DL to 0xFF0066B2L),
        "borussia dortmund" to (0xFFFDE100L to 0xFF151618L),
        "rb leipzig" to (0xFFDD0741L to 0xFF0C2043L),
        "bayer leverkusen" to (0xFFE32221L to 0xFF141518L),
        "stuttgart" to (0xFFE32219L to 0xFFF4F4F6L),
        "eintracht frankfurt" to (0xFFE1000FL to 0xFF16171AL),

        // Ligue 1, Eredivisie, Belgium & Europe
        "paris sg" to (0xFF004170L to 0xFFDA291CL),
        "marseille" to (0xFF2FAEE0L to 0xFFEBF6FCL),
        "lyon" to (0xFF14387FL to 0xFFDA291CL),
        "monaco" to (0xFFE21B24L to 0xFFF4F4F6L),
        "lille" to (0xFFE01E13L to 0xFF15244CL),
        "benfica" to (0xFFE83030L to 0xFFF4F4F6L),
        "fc porto" to (0xFF00428CL to 0xFFE8F1FCL),
        "sporting cp" to (0xFF008057L to 0xFFECF7F2L),
        "ajax" to (0xFFD2122EL to 0xFFF5F5F7L),
        "psv" to (0xFFED1C24L to 0xFF16181BL),
        "feyenoord" to (0xFFEE1C25L to 0xFF17181BL),
        "az alkmaar" to (0xFFDB0020L to 0xFFF5F5F7L),
        "twente" to (0xFFE11B22L to 0xFFF5F5F7L),
        "utrecht" to (0xFFD91920L to 0xFFF5F5F7L),
        "club brugge" to (0xFF0066B3L to 0xFF14161AL),
        "anderlecht" to (0xFF4F2683L to 0xFFF4F1FAL),
        "genk" to (0xFF005CA9L to 0xFFEBF3FAL),
        "gent" to (0xFF004F9FL to 0xFFEBF3FAL),
        "union saint-gilloise" to (0xFFF4C400L to 0xFF0B3574L),
        "royal antwerp" to (0xFFC8102EL to 0xFFF5F5F7L),
        "standard liege" to (0xFFD2122EL to 0xFFF5F5F7L),
        "celtic" to (0xFF018749L to 0xFFEDF7F1L),
        "rangers" to (0xFF0E45A4L to 0xFFCC1F2EL),
        "galatasaray" to (0xFFA90432L to 0xFFFDB912L),
        "fenerbahce" to (0xFF002D72L to 0xFFFCE300L),
        "olympiacos" to (0xFFD91A26L to 0xFFF5F5F7L),
        "panathinaikos" to (0xFF007A3DL to 0xFFECF7F1L),
        "paok" to (0xFF18191DL to 0xFFEBECEFL),

        // MLS & Saudi & South America
        "inter miami" to (0xFFF7B5CDL to 0xFF17181CL),
        "los angeles fc" to (0xFF141518L to 0xFFC39E6DL),
        "la galaxy" to (0xFF00245DL to 0xFFFFD200L),
        "new york city fc" to (0xFF6CABDDL to 0xFF041E42L),
        "new york red bulls" to (0xFFED1E36L to 0xFF0C1C3EL),
        "seattle sounders" to (0xFF5D9732L to 0xFF005595L),
        "atlanta united" to (0xFF80000AL to 0xFF151618L),
        "columbus crew" to (0xFFFEDB00L to 0xFF151618L),
        "fc cincinnati" to (0xFF003087L to 0xFFFE5000L),
        "orlando city" to (0xFF633492L to 0xFFFDE192L),
        "al hilal" to (0xFF004BA0L to 0xFFEAF2FCL),
        "al nassr" to (0xFFFBD016L to 0xFF003B8EL),
        "al ittihad" to (0xFF141518L to 0xFFF9C80EL),
        "al ahli" to (0xFF007A3DL to 0xFFECF7F1L),
        "flamengo" to (0xFFC8102EL to 0xFF141518L),
        "palmeiras" to (0xFF006437L to 0xFFECF7F1L),
        "boca juniors" to (0xFF003876L to 0xFFF7C910L),
        "river plate" to (0xFFEFF1F5L to 0xFFD91926L),

        // National teams
        "italy" to (0xFF0064B7L to 0xFF0A2756L),
        "france" to (0xFF002654L to 0xFFED2939L),
        "spain" to (0xFFAA151BL to 0xFFF1BF00L),
        "germany" to (0xFF1A1C20L to 0xFFDD0000L),
        "england" to (0xFFE8EEF5L to 0xFF0B2249L),
        "ireland" to (0xFF007A3DL to 0xFFECF7F1L),
        "wales" to (0xFFC8102EL to 0xFFF5F5F7L),
        "portugal" to (0xFF006600L to 0xFFCC0000L),
        "netherlands" to (0xFFF36C21L to 0xFF1D3E7AL),
        "belgium" to (0xFFE30613L to 0xFF1A1B1EL),
        "argentina" to (0xFF74ACDFL to 0xFF13335CL),
        "brazil" to (0xFFFEDC00L to 0xFF009C3BL),

        // Basketball, Volley, NFL, NHL, MLB
        "olimpia milano" to (0xFFCE1126L to 0xFFF4F4F6L),
        "virtus bologna" to (0xFF17181CL to 0xFFEAECEFL),
        "los angeles lakers" to (0xFF552583L to 0xFFFDB927L),
        "boston celtics" to (0xFF007A33L to 0xFFECF6EFL),
        "golden state warriors" to (0xFF1D428AL to 0xFFFFC72CL),
        "chicago bulls" to (0xFFCE1141L to 0xFF16161AL),
        "miami heat" to (0xFF98002EL to 0xFF151618L),
        "new york knicks" to (0xFF006BB6L to 0xFFF58426L),
        "denver nuggets" to (0xFF0E2240L to 0xFFFEC524L),
        "milwaukee bucks" to (0xFF00471BL to 0xFFEEE1C6L),
        "dallas mavericks" to (0xFF00538CL to 0xFF0B254AL),
        "phoenix suns" to (0xFF1D1160L to 0xFFE56020L),
        "kansas city chiefs" to (0xFFE31837L to 0xFFFFB81CL),
        "buffalo bills" to (0xFF00338DL to 0xFFC60C30L),
        "new york yankees" to (0xFF0C2340L to 0xFFEAECEFL),
        "los angeles dodgers" to (0xFF005A9CL to 0xFFEFF3F8L),
        "boston bruins" to (0xFFFFB81CL to 0xFF141518L),
        "toronto maple leafs" to (0xFF00205BL to 0xFFEFF3F8L),
        "perugia volley" to (0xFF16171BL to 0xFFC8102EL),
        "trentino volley" to (0xFF004E98L to 0xFFF4C400L),
        "imoco conegliano" to (0xFF0B2E74L to 0xFFF4C400L)
    )

    private val fallbackTeamPalette: List<Pair<Long, Long>> = listOf(
        0xFF15458CL to 0xFF0D2854L,
        0xFF9E182BL to 0xFF5C0D1AL,
        0xFF0E7A50L to 0xFF084B31L,
        0xFF5A2A96L to 0xFF331659L,
        0xFF1476A8L to 0xFF0A4362L,
        0xFFC25811L to 0xFF753208L,
        0xFF1B2336L to 0xFF3A4B6EL,
        0xFFB51F46L to 0xFF6B1028L
    )

    fun resolveTeamColors(canonicalTeamQuery: String): Pair<Long, Long> {
        val key = canonicalTeamQuery.trim().lowercase(Locale.ROOT)
        clubColors[key]?.let { return it }
        val idx = kotlin.math.abs(key.hashCode()) % fallbackTeamPalette.size
        return fallbackTeamPalette[idx]
    }

    fun buildMatchKey(channelId: String, match: ParsedSportMatch): String {
        return "${channelId}_${match.sportCategory.name.lowercase(Locale.ROOT)}_${match.homeSearchQuery.lowercase(Locale.ROOT)}_${match.awaySearchQuery.lowercase(Locale.ROOT)}"
    }

    private val basketballTeamAliases: Map<String, String> = mapOf(
        "olimpia milano" to "Olimpia Milano",
        "ea7 milano" to "Olimpia Milano",
        "ea7 emporio armani milano" to "Olimpia Milano",
        "armani milano" to "Olimpia Milano",
        "virtus bologna" to "Virtus Bologna",
        "virtus segafredo bologna" to "Virtus Bologna",
        "reyer venezia" to "Reyer Venezia",
        "umana reyer venezia" to "Reyer Venezia",
        "dinamo sassari" to "Dinamo Sassari",
        "germani brescia" to "Brescia Basket",
        "pallacanestro brescia" to "Brescia Basket",
        "dolomiti energia trentino" to "Aquila Trento",
        "aquila trento" to "Aquila Trento",
        "trento basket" to "Aquila Trento",
        "pallacanestro reggiana" to "Reggiana Basket",
        "unahotels reggio emilia" to "Reggiana Basket",
        "derthona" to "Derthona Basket",
        "bertram derthona" to "Derthona Basket",
        "tortona" to "Derthona Basket",
        "napoli basket" to "Napoli Basket",
        "pallacanestro trieste" to "Trieste Basket",
        "trapani shark" to "Trapani Shark",
        "nutribullet treviso" to "Treviso Basket",
        "treviso basket" to "Treviso Basket",
        "openjobmetis varese" to "Varese Basket",
        "varese" to "Varese Basket",
        "scafati" to "Scafati Basket",
        "pistoia" to "Pistoia Basket",
        "vanoli cremona" to "Vanoli Cremona",
        "anadolu efes" to "Anadolu Efes",
        "efes" to "Anadolu Efes",
        "maccabi tel aviv" to "Maccabi Tel Aviv",
        "partizan" to "Partizan",
        "partizan belgrado" to "Partizan",
        "crvena zvezda" to "Crvena Zvezda",
        "zalgiris" to "Zalgiris Kaunas",
        "zalgiris kaunas" to "Zalgiris Kaunas",
        "baskonia" to "Baskonia",
        "asvel" to "ASVEL",
        "paris basketball" to "Paris Basketball",
        "alba berlin" to "Alba Berlin",
        "alba berlino" to "Alba Berlin"
    )

    private val volleyballTeamAliases: Map<String, String> = mapOf(
        "perugia" to "Perugia Volley",
        "sir susa vim perugia" to "Perugia Volley",
        "sir safety perugia" to "Perugia Volley",
        "trentino" to "Trentino Volley",
        "itas trentino" to "Trentino Volley",
        "trentino volley" to "Trentino Volley",
        "lube civitanova" to "Lube Civitanova",
        "cucine lube civitanova" to "Lube Civitanova",
        "civitanova" to "Lube Civitanova",
        "piacenza" to "Piacenza Volley",
        "gas sales piacenza" to "Piacenza Volley",
        "modena" to "Modena Volley",
        "modena volley" to "Modena Volley",
        "valsa group modena" to "Modena Volley",
        "powervolley milano" to "Powervolley Milano",
        "allianz milano" to "Powervolley Milano",
        "rana verona" to "Verona Volley",
        "verona" to "Verona Volley",
        "vero volley monza" to "Vero Volley Monza",
        "monza" to "Vero Volley Monza",
        "imoco conegliano" to "Imoco Conegliano",
        "prosecco doc imoco conegliano" to "Imoco Conegliano",
        "conegliano" to "Imoco Conegliano",
        "savino del bene scandicci" to "Scandicci",
        "scandicci" to "Scandicci",
        "igor gorgonzola novara" to "Novara Volley",
        "novara" to "Novara Volley",
        "vero volley milano" to "Vero Volley Milano",
        "chieri" to "Chieri Volley"
    )

    fun resolveCanonicalTeamQuery(
        rawTeam: String,
        sportCategory: SportCategory = SportCategory.FOOTBALL,
        allowKnownMultiSport: Boolean = false
    ): String {
        val cleaned = rawTeam
            .trim()
            .replace(whitespaceRegex, " ")
            .lowercase(Locale.ROOT)

        when (sportCategory) {
            SportCategory.BASKETBALL -> {
                basketballTeamAliases[cleaned]?.let { return it }
                teamAliases[cleaned]?.takeIf { it.lowercase(Locale.ROOT) in nbaTeams || it.lowercase(Locale.ROOT) in lbaBasketTeams || it.lowercase(Locale.ROOT) in euroleagueTeams }?.let { return it }
                return rawTeam.trim().replace(whitespaceRegex, " ")
            }
            SportCategory.VOLLEYBALL -> {
                volleyballTeamAliases[cleaned]?.let { return it }
                return rawTeam.trim().replace(whitespaceRegex, " ")
            }
            SportCategory.RUGBY -> {
                teamAliases[cleaned]?.takeIf { it.lowercase(Locale.ROOT) in rugbyTeams }?.let { return it }
                return rawTeam.trim().replace(whitespaceRegex, " ")
            }
            SportCategory.AMERICAN_FOOTBALL -> {
                teamAliases[cleaned]?.takeIf { it.lowercase(Locale.ROOT) in nflTeams }?.let { return it }
                return rawTeam.trim().replace(whitespaceRegex, " ")
            }
            SportCategory.HOCKEY -> {
                teamAliases[cleaned]?.takeIf { it.lowercase(Locale.ROOT) in nhlTeams }?.let { return it }
                return rawTeam.trim().replace(whitespaceRegex, " ")
            }
            SportCategory.BASEBALL -> {
                teamAliases[cleaned]?.takeIf { it.lowercase(Locale.ROOT) in mlbTeams }?.let { return it }
                return rawTeam.trim().replace(whitespaceRegex, " ")
            }
            SportCategory.OTHER -> {
                if (allowKnownMultiSport) {
                    basketballTeamAliases[cleaned]?.let { return it }
                    val alias = teamAliases[cleaned]
                    if (alias != null) {
                        val lowerAlias = alias.lowercase(Locale.ROOT)
                        if (lowerAlias in nbaTeams || lowerAlias in lbaBasketTeams ||
                            lowerAlias in euroleagueTeams || lowerAlias in volleyTeams ||
                            lowerAlias in rugbyTeams || lowerAlias in nflTeams ||
                            lowerAlias in nhlTeams || lowerAlias in mlbTeams
                        ) {
                            return alias
                        }
                    }
                }
                return rawTeam.trim().replace(whitespaceRegex, " ")
            }
            SportCategory.HANDBALL,
            SportCategory.MOTORSPORT,
            SportCategory.TENNIS,
            SportCategory.COMBAT -> {
                return rawTeam.trim().replace(whitespaceRegex, " ")
            }
            SportCategory.FOOTBALL -> {
                teamAliases[cleaned]?.let { return it }
                val withoutPrefix = cleaned
                    .removePrefix("fc ")
                    .removePrefix("ac ")
                    .removePrefix("as ")
                    .removePrefix("ss ")
                    .removePrefix("ssc ")
                    .removePrefix("us ")
                    .removePrefix("uc ")
                    .removePrefix("kv ")
                    .removePrefix("krc ")
                    .removePrefix("rsc ")
                    .removePrefix("kaa ")
                    .removePrefix("kvc ")
                    .removePrefix("sc ")
                    .removePrefix("sv ")
                    .removePrefix("fcv ")
                    .removeSuffix(" fc")
                    .removeSuffix(" afc")
                    .removeSuffix(" sc")
                    .removeSuffix(" ksv")
                    .removeSuffix(" calcio")
                    .trim()
                teamAliases[withoutPrefix]?.let { return it }
                return rawTeam.trim().replace(whitespaceRegex, " ")
            }
        }
    }

    fun buildTeamMonogram(teamName: String): String {
        val cleaned = teamName.trim().replace(Regex("""[^A-Za-zÀ-ÿ0-9\s]"""), "")
        val words = cleaned.split(whitespaceRegex).filter { it.isNotBlank() }
        if (words.isEmpty()) return "VS"
        if (words.size == 1) {
            return words[0].take(3).uppercase(Locale.ROOT)
        }
        val significant = words.filterNot {
            it.lowercase(Locale.ROOT) in setOf("fc", "ac", "as", "ss", "ssc", "us", "cd", "cf", "rb", "sc", "kv", "krc", "rsc", "kaa")
        }.ifEmpty { words }
        return if (significant.size == 1) {
            significant[0].take(3).uppercase(Locale.ROOT)
        } else {
            (significant[0].take(1) + significant[1].take(2)).uppercase(Locale.ROOT)
        }
    }

    fun detectCompetition(
        text: String,
        sportCategory: SportCategory? = null
    ): String {
        if (text.isBlank()) return ""
        val effectiveSport = sportCategory ?: detectSportCategory("", text)
        val rules = when (effectiveSport) {
            SportCategory.BASKETBALL -> basketballCompetitionRules
            SportCategory.VOLLEYBALL -> volleyballCompetitionRules
            SportCategory.RUGBY -> rugbyCompetitionRules
            SportCategory.HOCKEY -> hockeyCompetitionRules
            SportCategory.AMERICAN_FOOTBALL -> americanFootballCompetitionRules
            SportCategory.BASEBALL -> baseballCompetitionRules
            SportCategory.HANDBALL -> handballCompetitionRules
            SportCategory.MOTORSPORT -> motorsportCompetitionRules
            SportCategory.TENNIS -> tennisCompetitionRules
            SportCategory.COMBAT -> combatCompetitionRules
            SportCategory.FOOTBALL -> footballCompetitionRules
            SportCategory.OTHER -> emptyList()
        }
        for ((regex, label) in rules) {
            if (regex.containsMatchIn(text)) return label
        }
        return ""
    }

    private fun extractTeamsFromText(raw: String): Pair<String, String>? {
        val lowerRaw = raw.lowercase(Locale.ROOT)
        if (nonMatchBlocklist.any { lowerRaw.contains(it) }) return null

        var cleaned = raw.trim()
        cleaned = bracketNoiseRegex.replace(cleaned, " ")
        cleaned = timeInlineRegex.replace(cleaned, " ")
        cleaned = scoreInlineRegex.replace(cleaned, " - ")
        cleaned = whitespaceRegex.replace(cleaned, " ").trim()

        repeat(4) {
            val before = cleaned
            cleaned = leadingChannelPrefixRegex.replace(cleaned, "").trim()
            cleaned = leadingBroadcastNoiseRegex.replace(cleaned, "").trim()
            cleaned = leadingCompetitionPrefixRegex.replace(cleaned, "").trim()
            cleaned = leadingRoundPrefixRegex.replace(cleaned, "").trim()
            if (cleaned == before) return@repeat
        }

        if (cleaned.contains('|')) {
            val parts = cleaned.split('|').map { it.trim() }.filter { it.isNotBlank() }
            val matchPart = parts.lastOrNull { part ->
                spacedVsRegex.containsMatchIn(part) ||
                    spacedDashRegex.containsMatchIn(part) ||
                    spacedSlashRegex.containsMatchIn(part) ||
                    hasCompactMatchHyphen(part)
            }
            if (matchPart != null) {
                cleaned = matchPart
            }
        }

        if (cleaned.contains(':')) {
            val afterColon = cleaned.substringAfter(':').trim()
            if (
                spacedVsRegex.containsMatchIn(afterColon) ||
                spacedDashRegex.containsMatchIn(afterColon) ||
                hasCompactMatchHyphen(afterColon)
            ) {
                cleaned = afterColon
            }
        }

        cleaned = trailingNoiseRegex.replace(cleaned, "").trim()
        cleaned = qualitySuffixRegex.replace(cleaned, " ")
        cleaned = whitespaceRegex.replace(cleaned, " ").trim(' ', '-', '–', '—', ':', '|', '/', '•', '·')
        if (cleaned.length < 5) return null

        val splitPair: Pair<String, String>? = splitOnce(cleaned, spacedVsRegex)
            ?: splitOnce(cleaned, spacedDashRegex)
            ?: splitOnce(cleaned, spacedSlashRegex)
            ?: splitCompactHyphen(cleaned)

        val (rawHome, rawAway) = splitPair ?: return null
        val home = sanitizeTeamSide(rawHome) ?: return null
        val away = sanitizeTeamSide(rawAway) ?: return null
        if (home.equals(away, ignoreCase = true)) return null
        return home to away
    }

    private fun splitOnce(text: String, regex: Regex): Pair<String, String>? {
        val matches = regex.findAll(text).toList()
        if (matches.isEmpty()) return null
        val center = text.length / 2
        val chosen = matches.minByOrNull { kotlin.math.abs(it.range.first - center) } ?: return null
        val left = text.substring(0, chosen.range.first).trim()
        val right = text.substring(chosen.range.last + 1).trim()
        if (left.isBlank() || right.isBlank()) return null
        return left to right
    }

    private fun hasCompactMatchHyphen(text: String): Boolean = splitCompactHyphen(text) != null

    private fun splitCompactHyphen(text: String): Pair<String, String>? {
        val lower = text.lowercase(Locale.ROOT)
        if (protectedHyphenTerms.any { lower.contains(it) }) {
            var masked = lower
            protectedHyphenTerms.forEach { term ->
                masked = masked.replace(term, term.replace('-', '_'))
            }
            val idx = masked.indexOf('-')
            if (idx <= 1 || idx >= text.lastIndex - 1) return null
            val left = text.substring(0, idx).trim()
            val right = text.substring(idx + 1).trim()
            if (left.length < 3 || right.length < 3) return null
            return left to right
        }
        val idx = text.indexOf('-')
        if (idx <= 1 || idx >= text.lastIndex - 1) return null
        if (text.indexOf('-', idx + 1) != -1) return null
        val left = text.substring(0, idx).trim()
        val right = text.substring(idx + 1).trim()
        if (left.length < 3 || right.length < 3) return null
        return left to right
    }

    private fun sanitizeTeamSide(raw: String): String? {
        var side = raw
            .replace(trailingNoiseRegex, "")
            .replace(qualitySuffixRegex, " ")
            .replace(Regex("""^\d+\s*[.):-]?\s*"""), "")
            .replace(whitespaceRegex, " ")
            .trim(' ', '-', '–', '—', ':', '|', '/', '(', ')', '•', '·', ',')

        side = leadingCompetitionPrefixRegex.replace(side, "").trim()
        side = leadingBroadcastNoiseRegex.replace(side, "").trim()
        side = leadingRoundPrefixRegex.replace(side, "").trim()

        if (side.length !in 2..42) return null
        if (!side.any { it.isLetter() }) return null
        val words = side.split(' ').filter { it.isNotBlank() }
        if (words.isEmpty() || words.size > 5) return null

        val lower = side.lowercase(Locale.ROOT)
        if (lower in invalidSideTokens) return null
        if (nonMatchBlocklist.any { lower.contains(it) }) return null
        if (nonTeamSidePhraseRegex.containsMatchIn(lower)) return null
        if (nonTeamPhraseStartRegex.containsMatchIn(lower) && !allowedArticleClubRegex.containsMatchIn(lower)) return null
        if (Regex("""^\d+$""").matches(lower)) return null

        return if (side == side.uppercase(Locale.ROOT) && side.length > 3) {
            side.lowercase(Locale.ROOT)
                .split(' ')
                .joinToString(" ") { w ->
                    if (w in setOf("fc", "ac", "as", "ss", "ssc", "psg", "rb", "okc", "usa", "lafc", "nycfc", "psv", "az", "nec", "nac", "pec", "rkc", "kv", "krc", "rsc", "kaa", "oh", "stvv")) {
                        w.uppercase(Locale.ROOT)
                    } else {
                        w.replaceFirstChar { ch -> ch.titlecase(Locale.ITALIAN) }
                    }
                }
        } else {
            side
        }
    }
}
