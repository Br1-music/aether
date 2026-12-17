/**
 * Aether Web — Multi-Sport TheSportsDB API v1 & ESPN Official Artwork / Live Events Engine
 * Mirrors & extends Android's SportMatchParser.kt & SportsMatchArtworkClient.kt:
 *  - Primary engine: TheSportsDB API v1 (`www.thesportsdb.com/api/v1/json/{key}/...`, default public
 *    free key `123`, optional Patreon override via `window.__AETHER_THESPORTSDB_KEY__`) covering
 *    league-wide rosters (`search_all_teams.php`), direct worldwide team search (`searchteams.php`),
 *    official competition badges (`all_leagues.php` + `lookupleague.php`), and daily events
 *    (`eventsday.php`) with strict `strSport` isolation.
 *  - Secondary zero-quota fallback: ESPN Public CDN (`site.api.espn.com` + `a.espncdn.com`) for
 *    live scoreboards, dark-mode league variants, and backup rosters.
 *  - On-demand async artwork resolver (`resolveSportCardArtwork`) with 24h localStorage caching
 *    and automatic league-logo inheritance from matched teams.
 *  - Strict EPG live matching + Sky Sport 251–259 channel & no-programming detection.
 */

const STORAGE_THESPORTSDB_KEY = 'aether_web_thesportsdb_key_v1';
const DEFAULT_THESPORTSDB_KEY = '123';
const STORAGE_ARTWORK_CACHE_KEY = 'aether_web_sports_artwork_v5';
const LIVE_CACHE_TTL_MS = 2 * 60 * 1000;
const DAILY_CACHE_TTL_MS = 12 * 60 * 1000;
const ARTWORK_CACHE_TTL_MS = 24 * 60 * 60 * 1000;
const MAX_PERSISTED_ARTWORK = 600;

/// ── Broadcaster, Sport, Free-to-Air, Sky 251-259 & Exclusion Regexes ────────
export const GENERALIST_TV_CHANNEL_RE =
  /\b(rai\s*[12345]|rai\s*uno|rai\s*due|rai\s*tre|rai\s*quattro|rai\s*cinque|rai\s*news(?:\s*24)?|rai\s*storia|rai\s*scuola|rai\s*gulp|rai\s*yoyo|rai\s*movie|rai\s*premium|canale\s*5|italia\s*1|italia\s*2|italia\s*due|rete\s*4|la\s*7|la7d?|tv\s*8|tv8|nove|canale\s*9|9\s*hd|20\s*mediaset|mediaset\s*20|mediaset\s*extra|cielo|real\s*time|dmax|focus|giallo|top\s*crime|food\s*network|hgtv|motor\s*trend|iris|cine\s*34|twentyseven|la\s*5|tgcom\s*24?|sky\s*tg\s*24|sky\s*uno|sky\s*atlantic|sky\s*serie|sky\s*cinema|sky\s*arte|sky\s*nature|sky\s*documentaries|sky\s*investigation|sky\s*comedy|sky\s*crime|class\s*cnbc|generalist[ai]?|nazional[ei]|digitale\s*terrestre|\bdtt\b|regional[ei]|lazio\s*tv|telenorba|telelombardia|antenna\s*3|canale\s*italia|7\s*gold|cusano|byoblu|tv\s*2000|padre\s*pio|rsi\s*la\s*[12]|tf1|france\s*[2345]|zdf|ard|das\s*erste|bbc\s*(?:one|two|1|2)|itv\s*[1234]?|channel\s*[45])\b/i;

export const CINEMA_ENTERTAINMENT_RE =
  /\b(cinema|cine\s*\d*|movie|movies|film|films|serie\s*tv|series|intrattenimento|entertainment|primafila|prima\s*fila|sky\s*uno|sky\s*atlantic|sky\s*serie|sky\s*cinema|sky\s*arte|sky\s*nature|sky\s*documentaries|sky\s*investigation|comedy|crime|drama|action|thriller|horror|romance|family|cult|suspense|kids|bambini|cartoni|cartoon|boing|cartoonito|k2|frisbee|super!|nick|disney|pixar|anime|documentar[iy]|discovery|nat\s*geo|national\s*geographic|history|focus|giallo|top\s*crime|real\s*time|food\s*network|hgtv|dmax|motor\s*trend|nove|canale\s*9|9\s*hd|cielo|rete\s*4|la\s*7|la7d?|rai\s*4|rai\s*5|rai\s*movie|rai\s*premium|iris|twentyseven|la\s*5|mediaset\s*extra|italia\s*due|tgcom|news|notizie|informazione|musica|music|mtv|vh1|radio|shopping|qvc|adult|xxx|18\+|erotic|playboy|brazzers|hustler|vod|on\s*demand)\b/i;

const PURE_NON_SPORT_CHANNEL_RE =
  /\b(cinema|cine\s*\d*|movie|movies|film|films|primafila|prima\s*fila|sky\s*cinema|sky\s*serie|sky\s*arte|sky\s*documentaries|sky\s*investigation|sky\s*comedy|sky\s*crime|kids|bambini|cartoni|cartoon|boing|cartoonito|k2|frisbee|super!|nick|disney|pixar|anime|rai\s*gulp|rai\s*yoyo|rai\s*movie|rai\s*premium|iris|cine\s*34|tgcom\s*24?|sky\s*tg\s*24|rainews|rai\s*news|class\s*cnbc|musica|music|mtv|vh1|radio|shopping|qvc|adult|xxx|18\+|erotic|playboy|brazzers|hustler|vod|on\s*demand)\b/i;

/// All Italian & major international generalist TV channels capable of airing live sport events
const GENERALIST_LIVE_SPORT_CAPABLE_RE =
  /\b(rai\s*[12345]|rai\s*uno|rai\s*due|rai\s*tre|rai\s*sport|raisport|canale\s*5|canale\s*20|italia\s*1|italia\s*2|italia\s*due|rete\s*4|20\s*mediaset|mediaset\s*20|mediaset\s*extra|tv\s*8|tv8|nove|canale\s*9|la\s*7|la7d?|cielo|dmax|focus|real\s*time|sportitalia|supertennis|rsi\s*la\s*[12]|srf\s*(?:1|2|zwei)|rts\s*(?:un|deux)|tf1|france\s*[2345]|m6|zdf|ard|das\s*erste|rtl|sat\.?1|prosieben|bbc\s*(?:one|two|1|2)|itv\s*[1234]?|channel\s*[45]|la\s*1|la\s*2|teledeporte|rtp\s*[12])\b/i;

export const FREE_TO_AIR_CHANNEL_RE = GENERALIST_LIVE_SPORT_CAPABLE_RE;

export const SPORT_CHANNEL_RE =
  /\b(sport|sports|calcio|football|soccer|dazn|eurosport|raisport|rai\s*sport|sportitalia|supertennis|skysport|sky\s*sports?|sky\s*calcio|now\s*sport|prime\s*video\s*(?:sport|calcio|champions|live|eventi|ppv|\d)|amazon\s*prime\s*(?:sport|live|\d)|apple\s*tv\+?\s*(?:mls|sport|live|\d)|mls\s*(?:season\s*pass|pass|live|\d)?|como\s*tv|comotv|mola\s*tv|inter\s*tv|milan\s*tv|juventus\s*tv|roma\s*tv|lazio\s*(?:style|channel)|f1\s*(?:tv|hd|fhd|4k|uhd)?|formula\s*1|motogp|nba\s*tv|nfl\s*network|nhl\s*network|mlb\s*network|golf\s*channel|tennis\s*channel|espn|bein|tnt\s*sports?|bt\s*sport|fox\s*sports?|paramount\+?\s*sport|peacock\s*sport|movistar\s*(?:deportes|liga|campeones)|m\+\s*(?:liga|campeones|deportes)|laliga\s*tv|canal\+?\s*(?:sport|foot)|eleven\s*sports?|gol\s*tv|ziggo\s*sport|arena\s*sport|cosmote\s*sport|nova\s*sports?|polsat\s*sport|viaplay\s*sport|supersport|optus\s*sport|stan\s*sport|setanta|tsn\d*|sportsnet|sport\s*tv\s*\d*|ufc\s*(?:fight|tv|network)|volley|pallavolo|rugby|basket|hockey|padel|snooker)\b/i;

export const SPORT_PROGRAM_RE =
  /\b(calcio|serie\s*[abc]|primavera\s*1|champions\s*league|europa\s*league|conference\s*league|uefa\s*super\s*cup|club\s*world\s*cup|coppa\s*italia|supercoppa|premier\s*league|championship|league\s*one|league\s*two|fa\s*cup|carabao\s*cup|efl\s*cup|efl\s*trophy|community\s*shield|la\s*liga|laliga|copa\s*del\s*rey|supercopa\s*de\s*espa[nñ]a|bundesliga|dfb\s*pokal|dfl[\s-]*supercup|ligue\s*[12]|coupe\s*de\s*france|coupe\s*de\s*la\s*ligue|troph[eé]e\s*des\s*champions|eredivisie|knvb\s*beker|johan\s*cru(?:y|ij)ff|scottish\s*prem|scottish\s*(?:league\s*cup|cup|challenge\s*cup)|viaplay\s*cup|premier\s*sports\s*cup|premiership|liga\s*portugal|ta[cç]a\s*da\s*liga|ta[cç]a\s*de\s*portugal|superta[cç]a|allianz\s*cup|jupiler|pro\s*league|croky\s*cup|belgian\s*cup|[oö]fb[\s-]*cup|swiss\s*cup|puchar\s*polski|polish\s*cup|dbu\s*pokalen|oddset\s*pokalen|danish\s*cup|nm\s*cupen|norwegian\s*cup|svenska\s*cupen|swedish\s*cup|greek\s*cup|turkish\s*cup|t[uü]rkiye\s*kupas[iı]|czech\s*cup|mol\s*cup|croatian\s*cup|serbian\s*cup|romanian\s*cup|cupa\s*rom[aâ]niei|hungarian\s*cup|magyar\s*kupa|ukrainian\s*cup|super\s*lig|s[uü]per\s*lig|mls|major\s*league\s*soccer|leagues\s*cup|us\s*open\s*cup|canadian\s*championship|libertadores|sudamericana|copa\s*do\s*brasil|copa\s*argentina|copa\s*de\s*la\s*liga|copa\s*mx|copa\s*colombia|copa\s*chile|saudi\s*pro|king['’]?s?\s*cup|j\.?\s*league\s*cup|levain\s*cup|emperor['’]?s?\s*cup|korea\s*cup|australia\s*cup|brasileirao|liga\s*mx|mondiali|europei|copa\s*america|nations\s*league|gold\s*cup|afc\s*champions|caf\s*champions|concacaf\s*champions|diretta\s*gol|formula\s*[123e]|\bf1\b|gran\s*premio|\bgp\b|qualifiche|gara\s*(?:sprint|f1|motogp)|motogp|moto\s*2|moto\s*3|moto\s*e|superbike|\bsbk\b|wrc|rally|indycar|nascar|wec|le\s*mans|tennis|atp|wta|wimbledon|roland\s*garros|us\s*open|australian\s*open|davis\s*cup|coppa\s*davis|billie\s*jean|internazionali|masters\s*1000|basket|nba|wnba|eurolega|euroleague|eurocup|pallacanestro|lba|acb|bcl|volley|pallavolo|superlega|cev\b|vnl|serie\s*a1|ciclismo|giro\s*d['’]?italia|tour\s*de\s*france|vuelta|classica|milano[\s-]sanremo|parigi[\s-]roubaix|strade\s*bianche|tirreno[\s-]adriatico|rugby|sei\s*nazioni|six\s*nations|urc|top\s*14|champions\s*cup|boxe|pugilato|ufc|mma|oktagon|bellator|golf|pga\s*tour|dp\s*world\s*tour|european\s*tour|ryder\s*cup|masters\s*golf|augusta|the\s*open|lpga|liv\s*golf|open\s*d['’]?italia|sci\s*alpino|sci\s*di\s*fondo|biathlon|salto\s*con\s*gli\s*sci|coppa\s*del\s+mondo|atletica|diamond\s*league|maratona|nuoto|tuffi|olimpiadi|giochi\s*olimpici|paralimpiadi|pallanuoto|pallamano|handball|ehf\b|scherma|ginnastica|canottaggio|vela|america['’]?s\s*cup|snooker|darts|padel|partita|derby|semifinale|finale|quarti\s*di\s*finale|ottavi|sedicesimi|playoff|nfl|nhl|mlb|hockey|baseball|afl)\b/i;

// Live competitive non-team event sessions across ALL disciplines
const LIVE_COMPETITIVE_SPORT_SESSION_RE =
  /\b(diretta\s*gol|zona\s*gol|simulcast|multiplex|(?:formula\s*[123e]|\bf[123]\b|motogp|moto\s*2|moto\s*3|moto\s*e|superbike|\bsbk\b|indycar|nascar|\bwrc\b|rally|\bwec\b)[^|]{0,48}\b(?:gran\s*premio|\bgp\b|gara|race|qualifiche|qualifying|sprint|prove\s*libere|fp[123]|warm\s*up|shootout)|gran\s*premio\s+(?:d[ei']|del|della|dell['’]|di\s+)|(?:atp|wta)\s*(?:1000|500|250|finals|tour|masters|challenger)|wimbledon|roland\s*garros|us\s*open\s+tennis|australian\s*open|coppa\s*davis|davis\s*cup|billie\s*jean\s*king|internazionali\s+(?:bnl|d['’]?italia)|giro\s+d['’]?italia|tour\s+de\s+france|vuelta\s+a\s+espa[nñ]a|milano[\s-]sanremo|parigi[\s-]roubaix|giro\s+delle\s+fiandre|liegi[\s-]bastogne|strade\s+bianche|tirreno[\s-]adriatico|\btappa\s+\d+\b|cronometro|slalom(?:\s+(?:gigante|speciale))?|discesa\s+libera|super[\s-]*g\b|biathlon|salto\s+con\s+gli\s+sci|combinata\s+nordica|coppa\s+del\s+mondo\s+di\s+(?:sci|biathlon|nuoto|atletica|scherma)|ufc\s*\d+|fight\s+night|main\s+card|oktagon|riunione\s+di\s+pugilato|diamond\s+league|maratona\s+di|ryder\s+cup|(?:pga\s+tour|dp\s+world\s+tour|the\s+masters|open\s+championship|lpga|liv\s+golf)[^|]{0,40}\b(?:round\s*\d|giro\s*\d|giornata\s*\d|finale|day\s*\d)|mondiali\s+di\s+(?:nuoto|atletica|sci|ciclismo|scherma|ginnastica|pallavolo|basket|rugby|calcio|pallanuoto|canottaggio|vela)|europei\s+di\s+(?:nuoto|atletica|scherma|ginnastica|pallavolo|basket|calcio|pallanuoto|ciclismo)|coppa\s+italia(?:\s+frecciarossa)?|supercoppa(?:\s+italiana|\s+europea)?|premier\s*padel|world\s+padel|world\s+snooker|world\s+darts|pdc\s+world|america['’]?s\s*cup|giochi\s+olimpici|olimpiadi|paralimpiadi)\b/i;

// Unmistakable LIVE sporting events allowed on generalist FTA channels (Rai, Mediaset, TV8, Nove, La7, Cielo, DMAX, RSI, international FTA)
// NEVER matches quiz/game/talk/news/magazine shows or random hyphenated film/TV titles!
const STRICT_FTA_SPORT_PROGRAM_RE =
  /\b(champions\s+league|europa\s+league|conference\s+league|coppa\s+italia(?:\s+frecciarossa)?|supercoppa(?:\s+italiana|\s+europea)?|serie\s*[abc]\b|fa\s+cup|carabao\s+cup|efl\s+cup|copa\s+del\s+rey|dfb[\s-]*pokal|coupe\s+de\s+france|coupe\s+de\s+la\s*ligue|ta[cç]a\s+da\s+liga|ta[cç]a\s+de\s+portugal|scottish\s+(?:league\s+)?cup|nations\s+league|qualificazioni\s+(?:mondiali|europei)|mondiali\s+di\s+(?:calcio|nuoto|atletica|sci|ciclismo|scherma|ginnastica|pallavolo|basket|rugby|pallanuoto|canottaggio|vela)|europei\s+di\s+(?:calcio|nuoto|atletica|scherma|ginnastica|pallavolo|basket|nuoto|ciclismo)|uefa\s+euro|olimpiadi|giochi\s+olimpici|paralimpiadi|(?:formula\s*[123e]|\bf1\b|motogp|moto\s*2|moto\s*3|moto\s*e|superbike|\bsbk\b|rally|\bwrc\b)[^|]{0,48}\b(?:gran\s*premio|\bgp\b|gara|race|qualifiche|qualifying|sprint|prove\s*libere)|gran\s*premio\s+(?:d[ei']|del|della|dell['’]|di\s+)|wimbledon|roland\s*garros|us\s*open\s+tennis|australian\s*open|coppa\s*davis|davis\s*cup|billie\s*jean\s*king|atp\s+finals|internazionali\s+(?:bnl|d['’]?italia)|atp\s*(?:1000|500|250|masters)|wta\s*(?:1000|500|finals)|giro\s+d['’]?italia|tour\s+de\s+france|vuelta\s+a\s+espa[nñ]a|milano[\s-]sanremo|parigi[\s-]roubaix|giro\s+delle\s+fiandre|strade\s+bianche|tirreno[\s-]adriatico|sei\s+nazioni|six\s+nations|rugby\b|sci\s+alpino|sci\s+di\s+fondo|slalom(?:\s+(?:gigante|speciale))?|discesa\s+libera|biathlon|coppa\s+del\s+mondo\s+di\s+(?:sci|biathlon|nuoto|atletica|scherma)|diamond\s+league|super\s*bowl|america['’]?s\s*cup|vela\s*:\s*|pallavolo\b|volley\b|superlega\b|pallacanestro\b|basket\b|eurolega\b|ciclismo\b|pallanuoto\b|nuoto\s*:\s*|atletica\s*:\s*|scherma\s*:\s*|ginnastica\s*:\s*|boxe\s*:\s*|pugilato\s*:\s*|ufc\b|nba\b|diretta\s*gol|calcio\s*:\s*[^\n]{3,}|sport\s*:\s*[^\n]{3,})\b/i;

const NON_LIVE_OR_NON_SPORT_PROGRAM_RE =
  /\b(replica|repliche|re-?run|encore|highlights?|sintesi|differita|archivio|classic[si]?|vintage|retro|amarcord|memorie|leggend[ae]|legends?|documentari[oy]?|docufilm|docuserie|telegiornale|\btg\s*[12345]?\b|notiziario|edizione|rassegna\s*stampa|breaking\s*news|sport\s*news|meteo|oroscopo|film|fiction|soap|telenovela|quiz|game\s*show|gioco|concorso|variet[aà]|talk\s*show|striscia\s*la\s*notizia|affari\s*tuoi|l['’]eredit[aà]|reazione\s*a\s*catena|avanti\s*un\s*altro|caduta\s*libera|la\s*ruota\s*della\s*fortuna|chi\s*vuol\s*essere\s*milionario|cash\s*or\s*trash|don['’]?t\s*forget\s*the\s*lyrics|chiss[aà]\s*chi\s*[eè]|the\s*cage|little\s*big\s*italy|la\s*corrida|che\s*tempo\s*che\s*fa|fratelli\s*di\s*crozza|only\s*fun|comedy\s*match|4\s*hotel|100%\s*italia|guess\s*my\s*age|uomini\s*e\s*donne|amici|grande\s*fratello|isola\s*dei\s*famosi|chi\s*l['’]ha\s*visto|le\s*iene|report|porta\s*a\s*porta|mattino|pomeriggio|piazza\s*pulita|dimarted[iì]|cartabianca|propaganda\s*live|masterchef|x\s*factor|pechino\s*express|4\s*ristoranti|cucine\s*da\s*incubo|tg\s*sport|calciomercato|mercato|l['’]originale|gli\s*speciali|magazine|rubrica|studio\s*calcio|sport\s*24|sky\s*sport\s*24|sky\s*calcio\s*(?:club|show)|paddock\s*live|race\s*anatomy|f1\s*show|nba\s*(?:action|today)|sportscenter|match\s*of\s*the\s*day|la\s*casa\s*dello\s*sport|pre[\s-]*partita|post[\s-]*partita|pre[\s-]*gara|post[\s-]*gara|bordocam|gol\s*collection|tutti\s*i\s*gol|intervist[ae]|conferenza|approfondiment[oi]|racconti|storie|la\s*storia|dietro\s*le\s*quinte|inside|preview|review|recap|countdown|analisi|pagelle|moviola|classifica|top\s*10|top\s*ten|best\s*of|episodio|puntata|stagione|pressing|domenica\s*sportiva|novantesimo|90°\s*minuto|open\s*var|fuoriclasse|supertele|tutti\s*bravi|dazn\s*(?:heroes|talks|club|show)|solo\s*calcio|televendita|promo|trailer|studio\s*aperto|pomeriggio\s*cinque|mattino\s*cinque|verissimo|domenica\s*in|la\s*vita\s*in\s*diretta|tiki\s*taka)\b/i;

const NEWS_MAGAZINE_SHOW_WITHOUT_MATCH_RE =
  /\b(sport\s*mediaset|studio\s*sport|special[ei]|sport\s*weekend|xxl)\b/i;

const NO_PROGRAMMING_EPG_RE =
  /^(?:nessuna\s+programmazione|nessun\s+(?:programma|evento)(?:\s+in\s+(?:onda|programma))?|programmazione\s+(?:non\s+disponibile|sospesa|terminata|assente)|programma\s+non\s+disponibile|non\s+(?:ci\s+sono|sono\s+previsti)\s+programmi|(?:i\s+programmi|le\s+trasmissioni|la\s+programmazione)\s+(?:riprenderanno|riprendono|sono\s+sospes[ei]|terminano).*|riprenderanno\s+alle.*|fine\s+(?:delle\s+)?trasmissioni|trasmissioni\s+sospese|canale\s+(?:non\s+attivo|spento|chiuso|in\s+attesa|dedicato).*|non\s+in\s+onda|off[\s-]*air|no\s+(?:epg|info|information|program(?:ming)?|data|signal|event)|in\s+attesa\s+di\s+(?:programmazione|trasmissione|evento)|attesa\s+(?:evento|programmazione)|evento\s+non\s+disponibile|informazion[ei]\s+non\s+disponibil[ei]|guida\s+tv\s+non\s+disponibile|stand[\s-]*by|cartello(?:\s+.*)?|test(?:\s+card)?|chiuso|non\s+disponibile|la\s+casa\s+dello\s+sport|n\/a|-+|\.+)$/i;

const SKY_SPORT_25X_RE = /\bsky\s*(?:sport(?:s)?|calcio)?(?:\s*[-–—:|.]?\s*(?:calcio|hd|fhd|uhd|4k|sd|it|ita|plus|\+|extra|ch\.?|canale|eventi|live))*\s*[-–—:|.]?\s*(25[1-9])\b/i;

const DARK_MONOCHROME_CREST_RE =
  /\b(juventus|juve|udinese|newcastle|spezia|siena|ascoli|cesena|freiburg|friburgo|st\.?\s*pauli|virtus\s*bologna|besiktas|boavista|partizan|paok|botafogo|vasco|atletico\s*mineiro|santos|corinthians|derby\s*county|fulham|swansea|notts\s*county|sturm\s*graz|lask|angers|brooklyn\s*nets|san\s*antonio\s*spurs|las\s*vegas\s*raiders|los\s*angeles\s*kings|all\s*blacks)\b/i;

const WINTER_RE =
  /\b(sci\s*alpino|sci\s*di\s*fondo|sci\s*nordico|\bsci\b|\bski\b|skiing|slalom|gigante|super[\s-]*g\b|discesa\s*libera|biathlon|salto\s*con\s*gli\s*sci|combinata\s*nordica|snowboard|pattinaggio|figure\s*skating|speed\s*skating|curling|\bbob\b|bobsleigh|slittino|luge|skeleton|\bfis\b|cortina|kitzb[uü]hel|wengen|val\s*gardena|alta\s*badia|madonna\s*di\s*campiglio|bormio|schladming|adelboden|kranjska\s*gora|chamonix|st\.?\s*moritz)\b/i;
const SWIMMING_RE = /\b(nuoto|swimming|tuffi|diving|pallanuoto|water\s*polo|nuoto\s*sincronizzato|\bfina\b|world\s*aquatics)\b/i;
const ATHLETICS_RE = /\b(atletica|athletics|diamond\s*league|maratona|marathon|mezza\s*maratona|triathlon|scherma|fencing|ginnastica|gymnastics|canottaggio|rowing|vela|sailing|america['’]?s\s*cup|equitazione|equestrian|sollevamento\s*pesi|tiro\s*con\s*l['’]?arco)\b/i;
const OTHER_DISCIPLINE_RE = /\b(snooker|biliardo|darts|freccette|padel|ping\s*pong|tennistavolo|table\s*tennis|badminton|squash|cricket|olimpiadi|olympics|giochi\s*olimpici|paralimpiadi)\b/i;
const MOTORSPORT_RE =
  /\b(f1|formula\s*[123e]|motogp|moto\s*2|moto\s*3|moto\s*e|superbike|\bsbk\b|gran\s*premio|qualifiche|prove\s*libere|motori|rally|\bwrc\b|indycar|nascar|wec|le\s*mans|dakar|ferrari|ducati)\b/i;
const TENNIS_RE = /\b(tennis|\batp\b|\bwta\b|wimbledon|roland\s*garros|french\s*open|us\s*open\s*tennis|australian\s*open|supertennis|davis\s*cup|coppa\s*davis|billie\s*jean|internazionali\s*d['’]?italia|masters\s*1000|grand\s*slam)\b/i;
const GOLF_RE = /\b(golf|pga\s*tour|pga\s*championship|dp\s*world\s*tour|european\s*tour|ryder\s*cup|the\s*masters|augusta\s*masters|masters\s*golf|the\s*open\s*championship|british\s*open|\blpga\b|\bliv\s*golf\b|open\s*d['’]?italia|solheim\s*cup|presidents\s*cup)\b/i;
const BASKET_RE = /\b(basket|basketball|\bnba\b|\bwnba\b|eurolega|euroleague|eurocup|pallacanestro|\blba\b|unipolsai|serie\s*a\s*basket|liga\s*endesa|\bacb\b|\bbcl\b|fiba|olimpia\s*milano|ea7\s*milano|virtus\s*(?:segafredo\s*)?bologna|reyer\s*venezia|dinamo\s*sassari|germani\s*brescia|dolomiti\s*energia|aquila\s*trento|derthona|trapani\s*shark|openjobmetis\s*varese|vanoli\s*cremona|scafati\s*basket|pistoia\s*basket)\b/i;
const VOLLEY_RE = /\b(volley|volleyball|pallavolo|superlega|credem\s*banca|\bcev\s*(?:champions|cup|challenge)|\btigot[aà]\b|serie\s*a1\s*(?:tigot[aà]|femminile|volley)|plusliga|\bvnl\b|volleyball\s*nations\s*league|sir\s*(?:susa|safety)\s*(?:vim\s*)?perugia|lube\s*civitanova|itas\s*trentino|trentino\s*volley|modena\s*volley|powervolley|vero\s*volley|imoco\s*conegliano|savino\s*del\s*bene|scandicci|rana\s*verona|gas\s*sales\s*piacenza)\b/i;
const CYCLING_RE = /\b(ciclismo|cycling|giro\s*d['’]?italia|tour\s*de\s*france|vuelta|milano[\s-]sanremo|parigi[\s-]roubaix|giro\s*delle\s*fiandre|liegi[\s-]bastogne|strade\s*bianche|tirreno[\s-]adriatico|tappa|cronometro|\buci\b)\b/i;
const COMBAT_RE = /\b(boxe|boxing|pugilato|\bufc\b|\bmma\b|wrestling|\bwwe\b|combat|bellator|\bpfl\b|oktagon|kickboxing|muay\s*thai|judo|karate|taekwondo)\b/i;
const RUGBY_RE = /\b(rugby|sei\s*nazioni|six\s*nations|nations\s*championship|top\s*14|\burc\b|united\s*rugby|premiership\s*rugby|investec\s*champions\s*cup|rugby\s*champions|rugby\s*world\s*cup|benetton\s*(?:rugby|treviso)|zebre\s*parma)\b/i;
const HOCKEY_RE = /\b(hockey|\bnhl\b|\bkhl\b|\bshl\b|\bicehl\b|del\s*hockey|stanley\s*cup|ghiaccio)\b/i;
const NFL_RE = /\b(\bnfl\b|super\s*bowl|football\s*americano|ncaa\s*football)\b/i;
const BASEBALL_RE = /\b(\bmlb\b|baseball|world\s*series|\bnpb\b|\bkbo\b)\b/i;
const HANDBALL_RE = /\b(handball|pallamano|\behf\s*(?:champions|european|cup)|serie\s*a\s*gold)\b/i;
const AFL_RE = /\b(\bafl\b|australian\s*football)\b/i;
// Strict Football detector — checked AFTER Basket, Volley, Winter, Cycling, Golf, Tennis, Rugby, Hockey, NFL, Baseball, Handball, Motorsport, Combat!
// Plain "Serie A" and Italian/European clubs are safe here because Basket/Volley/etc. are matched first.
const FOOTBALL_RE =
  /\b(calcio|football|soccer|serie\s*a(?:\s*(?:enilive|tim|calcio|femminile))?|serie\s*b(?:kt)?|serie\s*c\s*(?:now|sky)?|lega\s*pro|primavera\s*[12]|coppa\s*italia|supercoppa|champions\s*league|europa\s*league|conference\s*league|uefa\s*(?:super\s*cup|euro|nations)|club\s*world\s*cup|premier\s*league|efl\s*championship|league\s*one|league\s*two|fa\s*cup|carabao\s*cup|efl\s*cup|efl\s*trophy|community\s*shield|la\s*liga|laliga|copa\s*del\s*rey|supercopa\s*de\s*espa[nñ]a|dfb[\s-]*pokal|dfl[\s-]*supercup|ligue\s*[12]|coupe\s*de\s*france|coupe\s*de\s*la\s*ligue|troph[eé]e\s*des\s*champions|eredivisie|eerste\s*divisie|knvb\s*beker|johan\s*cru(?:y|ij)ff|scottish\s*prem|scottish\s*(?:league\s*cup|cup|challenge\s*cup)|premier\s*sports\s*cup|\bspfl\b|liga\s*portugal|primeira\s*liga|ta[cç]a\s*da\s*liga|ta[cç]a\s*de\s*portugal|superta[cç]a|allianz\s*cup|jupiler|belgian\s*(?:pro\s*league|cup|supercup)|croky\s*cup|[oö]fb[\s-]*cup|swiss\s*cup|puchar\s*polski|polish\s*cup|dbu\s*pokalen|oddset\s*pokalen|danish\s*cup|nm\s*cupen|norwegian\s*cup|svenska\s*cupen|swedish\s*cup|greek\s*cup|turkish\s*cup|t[uü]rkiye\s*kupas[iı]|czech\s*cup|mol\s*cup|croatian\s*cup|serbian\s*cup|romanian\s+cup|cupa\s*rom[aâ]niei|hungarian\s*cup|magyar\s*kupa|ukrainian\s*cup|\bmls\b|major\s*league\s*soccer|leagues\s*cup|us\s*open\s*cup|canadian\s*championship|libertadores|sudamericana|copa\s*do\s*brasil|copa\s*argentina|copa\s*de\s*la\s*liga|copa\s*mx|copa\s*colombia|copa\s*chile|saudi\s*pro|king['’]?s?\s*cup|s[uü]per\s*lig|brasileir[aã]o|liga\s*mx|j\.?\s*league\s*cup|levain\s*cup|emperor['’]?s?\s*cup|korea\s*cup|australia\s*cup|afc\s*champions|caf\s*champions|concacaf\s*champions|gold\s*cup|diretta\s*gol|sky\s*sport\s*calcio|sky\s*calcio|como\s*tv|inter\s*tv|milan\s*tv|juventus|juve\b|inter\b|milan\b|roma\b|lazio\b|napoli\b|atalanta|fiorentina|bologna|torino|udinese|genoa|cagliari|verona|empoli|lecce|parma|como\b|venezia|monza|sassuolo|sampdoria|palermo|bari|spezia|cremonese|pisa|salernitana|frosinone|modena|cesena|catanzaro|manchester\s*(?:city|united|utd)|arsenal|liverpool|chelsea|tottenham|newcastle|aston\s*villa|brighton|west\s*ham|everton|fulham|crystal\s*palace|brentford|bournemouth|nottingham\s*forest|wolverhampton|leicester|leeds|sunderland|real\s*madrid|barcellona|barcelona|atletico\s*madrid|siviglia|sevilla|valencia|villarreal|real\s*sociedad|athletic\s*(?:bilbao|club)|real\s*betis|girona|bayern\s*(?:munich|monaco|munchen)|borussia\s*dortmund|dortmund|leverkusen|rb\s*leipzig|lipsia|stuttgart|stoccarda|eintracht\s*frankfurt|francoforte|paris\s*saint[\s-]*germain|\bpsg\b|marseille|marsiglia|lyon|lione|monaco|lille|ajax|psv|feyenoord|benfica|fc\s*porto|sporting\s*cp|celtic|rangers|galatasaray|fenerbahce|besiktas)\b/i;

// ── Strictly Sport-Scoped Competition Rules ──────────────────────────────────
// Each rule is scoped to its EXACT sport so "Serie A" in Basketball NEVER matches Football Serie A,
// and "Coppa del Mondo" in Skiing/Winter Sports NEVER matches FIFA World Cup!
const BASKETBALL_COMPETITION_RULES = [
  [/\bwnba\b/i, 'WNBA'],
  [/\bnba\b/i, 'NBA'],
  [/eurolega|euroleague/i, 'EUROLEGA'],
  [/eurocup/i, 'EUROCUP BASKET'],
  [/basketball\s+champions\s+league|\bbcl\b/i, 'BCL BASKET'],
  [/liga\s+endesa|\bacb\b/i, 'ACB BASKET'],
  [/serie\s+a\b|\blba\b|unipolsai|campionato\s+italiano/i, 'LBA BASKET'],
];

const VOLLEYBALL_COMPETITION_RULES = [
  [/cev\s+champions\s+league|champions\s+league/i, 'CEV VOLLEY'],
  [/cev\s+cup/i, 'CEV CUP VOLLEY'],
  [/volleyball\s+nations\s+league|\bvnl\b/i, 'VNL VOLLEY'],
  [/serie\s+a1|\btigot[aà]\b|femminile/i, 'SERIE A1 VOLLEY'],
  [/plusliga/i, 'PLUSLIGA VOLLEY'],
  [/superlega|credem\s+banca|serie\s+a\b/i, 'SUPERLEGA VOLLEY'],
];

const RUGBY_COMPETITION_RULES = [
  [/nations\s+championship/i, 'NATIONS CHAMPIONSHIP'],
  [/rugby\s+world\s+cup|coppa\s+del\s+mondo|mondiali/i, 'RUGBY WORLD CUP'],
  [/rugby\s+champions\s+cup|investec\s+champions\s+cup|champions\s+cup/i, 'RUGBY CHAMPIONS'],
  [/rugby\s+challenge\s+cup|challenge\s+cup/i, 'RUGBY CHALLENGE'],
  [/united\s+rugby|\burc\b/i, 'URC RUGBY'],
  [/top\s*14/i, 'TOP 14 RUGBY'],
  [/premiership/i, 'PREMIERSHIP RUGBY'],
  [/sei\s+nazioni|six\s+nations/i, '6 NAZIONI'],
];

const GOLF_COMPETITION_RULES = [
  [/ryder\s+cup/i, 'RYDER CUP'],
  [/the\s+masters|augusta\s+masters|masters\s+golf/i, 'THE MASTERS GOLF'],
  [/dp\s+world\s+tour|european\s+tour/i, 'DP WORLD TOUR'],
  [/\blpga\b/i, 'LPGA GOLF'],
  [/\bliv\s+golf\b/i, 'LIV GOLF'],
  [/the\s+open\s+championship|british\s+open/i, 'THE OPEN GOLF'],
  [/pga\s+championship/i, 'PGA CHAMPIONSHIP'],
  [/pga\s+tour/i, 'PGA TOUR GOLF'],
];

const TENNIS_COMPETITION_RULES = [
  [/wimbledon/i, 'WIMBLEDON'],
  [/roland\s+garros|french\s+open/i, 'ROLAND GARROS'],
  [/australian\s+open/i, 'AUSTRALIAN OPEN'],
  [/us\s+open/i, 'US OPEN TENNIS'],
  [/davis\s+cup|coppa\s+davis/i, 'DAVIS CUP'],
  [/atp\s+finals/i, 'ATP FINALS'],
  [/\bwta\b/i, 'WTA TENNIS'],
  [/\batp\b|masters\s*1000|internazionali/i, 'ATP TENNIS'],
];

const MOTORSPORT_COMPETITION_RULES = [
  [/formula\s*1|\bf1\b/i, 'F1'],
  [/formula\s*2|\bf2\b/i, 'F2'],
  [/formula\s*3|\bf3\b/i, 'F3'],
  [/formula\s*e\b/i, 'FORMULA E'],
  [/motogp|moto\s*2|moto\s*3|moto\s*e/i, 'MOTOGP'],
  [/superbike|\bsbk\b/i, 'SUPERBIKE'],
  [/\bwrc\b|world\s+rally/i, 'WRC RALLY'],
  [/indycar/i, 'INDYCAR'],
  [/nascar/i, 'NASCAR'],
  [/\bdtm\b/i, 'DTM'],
];

const CYCLING_COMPETITION_RULES = [
  [/giro\s+d['’]?italia/i, "GIRO D'ITALIA"],
  [/tour\s+de\s+france/i, 'TOUR DE FRANCE'],
  [/vuelta/i, 'VUELTA'],
  [/\buci\b|ciclismo|cycling|milano[\s-]sanremo|parigi[\s-]roubaix|strade\s+bianche/i, 'UCI CYCLING'],
];

const WINTER_COMPETITION_RULES = [
  [/biathlon/i, 'BIATHLON'],
  [/coppa\s+del\s+mondo|world\s+cup|\bfis\b/i, 'COPPA DEL MONDO SCI'],
  [/sci\s+alpino/i, 'SCI ALPINO'],
  [/sci\s+di\s+fondo/i, 'SCI DI FONDO'],
  [/snowboard/i, 'SNOWBOARD'],
  [/pattinaggio/i, 'PATTINAGGIO'],
];

const FOOTBALL_COMPETITION_RULES = [
  [/uefa\s+super\s*cup|supercoppa\s+europea/i, 'UEFA SUPER CUP'],
  [/afc\s+champions\s+league/i, 'AFC CHAMPIONS'],
  [/caf\s+champions\s+league/i, 'CAF CHAMPIONS'],
  [/concacaf\s+champions/i, 'CONCACAF CHAMPIONS'],
  [/champions\s+league|liga\s+de\s+campeones/i, 'CHAMPIONS LEAGUE'],
  [/europa\s+league/i, 'EUROPA LEAGUE'],
  [/conference\s+league/i, 'CONFERENCE LEAGUE'],
  [/club\s+world\s+cup|mondiale\s+per\s+club/i, 'CLUB WORLD CUP'],
  [/copa\s+america/i, 'COPA AMERICA'],
  [/coppa\s+d['’]?africa|africa\s+cup|\bafcon\b/i, 'AFCON'],
  [/concacaf\s+gold\s+cup|gold\s+cup/i, 'GOLD CUP'],
  [/nations\s+league/i, 'NATIONS LEAGUE'],
  [/fifa\s+world\s+cup|mondiali\s+(?:di\s+calcio|fifa|20\d{2})|coppa\s+del\s+mondo\s+(?:di\s+calcio|fifa)/i, 'MONDIALI'],
  [/\buefa\s+euro\b|\beuro\s*20\d{2}\b|europei\s+di\s+calcio/i, 'EURO'],
  [/leagues\s+cup/i, 'LEAGUES CUP'],
  [/u\.?s\.?\s+open\s+cup|us\s+open\s+cup/i, 'US OPEN CUP'],
  [/canadian\s+championship/i, 'CANADIAN CHAMP'],
  [/major\s+league\s+soccer|\bmls\b/i, 'MLS'],
  [/copa\s+libertadores|libertadores/i, 'LIBERTADORES'],
  [/copa\s+sudamericana|sudamericana/i, 'SUDAMERICANA'],
  [/saudi\s+king['’]?s?\s+cup|king['’]?s?\s+cup\s+of\s+champions|custodian\s+of\s+the\s+two\s+holy\s+mosques/i, 'SAUDI KINGS CUP'],
  [/saudi\s+pro|roshn\s+saudi/i, 'SAUDI PRO'],
  [/copa\s+do\s+brasil/i, 'COPA DO BRASIL'],
  [/brasileir[aã]o|serie\s+a\s+brasile/i, 'BRASILEIRAO'],
  [/copa\s+de\s+la\s+liga/i, 'COPA DE LA LIGA'],
  [/copa\s+argentina/i, 'COPA ARGENTINA'],
  [/liga\s+profesional|superliga\s+argentina|primera\s+argentina/i, 'ARGENTINA'],
  [/copa\s+mx/i, 'COPA MX'],
  [/liga\s+mx/i, 'LIGA MX'],
  [/copa\s+colombia/i, 'COPA COLOMBIA'],
  [/copa\s+chile/i, 'COPA CHILE'],
  [/j[\s.-]?league\s+cup|levain\s+cup/i, 'J LEAGUE CUP'],
  [/emperor['’]?s?\s+cup/i, 'EMPERORS CUP'],
  [/j1\s+league|j[\s-]?league/i, 'J1 LEAGUE'],
  [/korea\s+cup|korean\s+fa\s+cup/i, 'KOREA CUP'],
  [/australia\s+cup/i, 'AUSTRALIA CUP'],
  [/a[\s-]league/i, 'A-LEAGUE'],
  [/johan\s+cru(?:y|ij)ff\s+(?:shield|schaal)|dutch\s+super\s*cup/i, 'DUTCH SUPERCUP'],
  [/knvb\s+beker/i, 'KNVB BEKER'],
  [/eerste\s+divisie/i, 'EERSTE DIVISIE'],
  [/eredivisie|campionato\s+olandese/i, 'EREDIVISIE'],
  [/croky\s+cup|belgian\s+cup|coupe\s+de\s+belgique|beker\s+van\s+belgi[eë]/i, 'CROKY CUP'],
  [/belgian\s+super\s*cup|supercup\s+belg/i, 'BELGIAN SUPERCUP'],
  [/challenger\s+pro\s+league/i, 'CHALLENGER PRO'],
  [/jupiler|belgian\s+pro\s+league|campionato\s+belga|\bpro\s+league\b/i, 'PRO LEAGUE'],
  [/scottish\s+league\s+cup|viaplay\s+cup|premier\s+sports\s+cup|betfred\s+cup/i, 'SCOTTISH LEAGUE CUP'],
  [/scottish\s+challenge\s+cup|spfl\s+trust\s+trophy/i, 'SCOTTISH CHALLENGE'],
  [/scottish\s+(?:fa\s+)?cup/i, 'SCOTTISH CUP'],
  [/scottish\s+prem|premiership|\bspfl\b/i, 'SCOTTISH PREM'],
  [/ta[cç]a\s+da\s+liga|allianz\s+cup|portuguese\s+league\s+cup/i, 'TACA DA LIGA'],
  [/ta[cç]a\s+de\s+portugal|portuguese\s+cup/i, 'TACA DE PORTUGAL'],
  [/superta[cç]a(?:\s+c[aâ]ndido)?/i, 'SUPERTACA PORTUGAL'],
  [/liga\s+portugal|primeira\s+liga/i, 'LIGA PORTUGAL'],
  [/t[uü]rkiye\s+kupas[iı]|turkish\s+cup|coppa\s+di\s+turchia/i, 'TURKISH CUP'],
  [/turkish\s+super\s*cup/i, 'TURKISH SUPERCUP'],
  [/s[uü]per\s*lig\b/i, 'SUPER LIG'],
  [/swiss\s+cup|schweizer\s+cup|coppa\s+svizzera/i, 'SWISS CUP'],
  [/swiss\s+super\s+league|super\s+league\s+svizzera/i, 'SWISS SUPER LEAGUE'],
  [/greek\s+(?:football\s+)?cup|coppa\s+di\s+grecia/i, 'GREEK CUP'],
  [/greek\s+super\s+league|super\s+league\s+grecia/i, 'GREEK SUPER LEAGUE'],
  [/[oö]fb[\s-]*cup|austrian\s+cup/i, 'OFB CUP'],
  [/austrian\s+bundesliga|bundesliga\s+austria/i, 'AUSTRIAN BUNDESLIGA'],
  [/danish\s+cup|dbu\s+pokalen|oddset\s+pokalen/i, 'DANISH CUP'],
  [/danish\s+superliga|superliga\s+danimarca/i, 'DANISH SUPERLIGA'],
  [/polish\s+cup|puchar\s+polski/i, 'POLISH CUP'],
  [/ekstraklasa/i, 'EKSTRAKLASA'],
  [/norwegian\s+(?:football\s+)?cup|nm\s+cupen/i, 'NORWEGIAN CUP'],
  [/eliteserien/i, 'ELITESERIEN'],
  [/svenska\s+cupen|swedish\s+cup/i, 'SWEDISH CUP'],
  [/allsvenskan/i, 'ALLSVENSKAN'],
  [/czech\s+cup|mol\s+cup/i, 'CZECH CUP'],
  [/croatian\s+(?:football\s+)?cup/i, 'CROATIAN CUP'],
  [/serbian\s+cup|kup\s+srbije/i, 'SERBIAN CUP'],
  [/romanian\s+cup|cupa\s+rom[aâ]niei/i, 'ROMANIAN CUP'],
  [/hungarian\s+cup|magyar\s+kupa/i, 'HUNGARIAN CUP'],
  [/ukrainian\s+cup/i, 'UKRAINIAN CUP'],
  [/coppa\s+italia(?:\s+serie\s*c)?/i, 'COPPA ITALIA'],
  [/supercoppa/i, 'SUPERCOPPA'],
  [/serie\s+a\s+femminile/i, 'SERIE A FEMMINILE'],
  [/primavera\s*1/i, 'PRIMAVERA 1'],
  [/serie\s+b(?:kt)?\b/i, 'SERIE B'],
  [/serie\s+c\b|lega\s+pro/i, 'SERIE C'],
  [/serie\s+a\b/i, 'SERIE A'],
  [/premier\s+league/i, 'PREMIER LEAGUE'],
  [/(?<!nations\s)(?<!world\s)(?<!european\s)(?<!rugby\s)(?<!tour\s)(?<!pga\s)(?<!open\s)(?<!players\s)\bchampionship\b/i, 'CHAMPIONSHIP'],
  [/league\s+one/i, 'LEAGUE ONE'],
  [/league\s+two/i, 'LEAGUE TWO'],
  [/community\s+shield/i, 'COMMUNITY SHIELD'],
  [/efl\s+trophy|vertu\s+trophy|bristol\s+street\s+motors/i, 'EFL TROPHY'],
  [/fa\s+cup/i, 'FA CUP'],
  [/carabao\s+cup|efl\s+cup|english\s+league\s+cup/i, 'CARABAO CUP'],
  [/supercopa\s+(?:de\s+)?espa[nñ]a|spanish\s+super\s*cup/i, 'SUPERCOPA ESPANA'],
  [/la\s*liga\s*2|laliga\s+hypermotion|segunda\s+divisi[oó]n/i, 'LALIGA 2'],
  [/la\s*liga/i, 'LALIGA'],
  [/copa\s+del\s+rey/i, 'COPA DEL REY'],
  [/dfl[\s-]*supercup|german\s+super\s*cup/i, 'DFL SUPERCUP'],
  [/2\.\s*bundesliga|bundesliga\s*2/i, '2. BUNDESLIGA'],
  [/bundesliga/i, 'BUNDESLIGA'],
  [/dfb[\s-]*pokal/i, 'DFB POKAL'],
  [/troph[eé]e\s+des\s+champions|french\s+super\s*cup/i, 'TROPHEE DES CHAMPIONS'],
  [/coupe\s+de\s+la\s+ligue|french\s+league\s+cup/i, 'COUPE DE LA LIGUE'],
  [/ligue\s+2/i, 'LIGUE 2'],
  [/ligue\s+1/i, 'LIGUE 1'],
  [/coupe\s+de\s+france/i, 'COUPE DE FRANCE'],
];

// Official Club Color Palette (Italian, European, World Football + Basket + Volley + Rugby + US Sports)
const CLUB_COLORS = {
  'inter': ['#010E80', '#111318'],
  'inter milan': ['#010E80', '#111318'],
  'internazionale': ['#010E80', '#111318'],
  'ac milan': ['#B90E1E', '#151518'],
  'milan': ['#B90E1E', '#151518'],
  'juventus': ['#141518', '#EAECEF'],
  'as roma': ['#8B122A', '#F3B21B'],
  'roma': ['#8B122A', '#F3B21B'],
  'lazio': ['#87C6EA', '#1E4C7A'],
  'napoli': ['#12A0D7', '#0B3C74'],
  'atalanta': ['#1D6FB8', '#12161D'],
  'fiorentina': ['#4B2896', '#EDEAF7'],
  'bologna': ['#9F1B2B', '#1A2A52'],
  'torino': ['#881D2A', '#F1ECEE'],
  'udinese': ['#1C1E22', '#E8ECF0'],
  'genoa': ['#9E1624', '#102A54'],
  'cagliari': ['#0E234A', '#B41B29'],
  'hellas verona': ['#0A2E75', '#F4C41B'],
  'verona': ['#0A2E75', '#F4C41B'],
  'empoli': ['#0D5EBA', '#E9F1FC'],
  'lecce': ['#D11F26', '#F4C41B'],
  'parma': ['#F4C61A', '#123E88'],
  'como': ['#0057B8', '#E7F0FA'],
  'venezia': ['#141619', '#008A52'],
  'monza': ['#D11622', '#F5F5F7'],
  'sassuolo': ['#008E46', '#151719'],
  'salernitana': ['#7D1B2C', '#F2ECEE'],
  'sampdoria': ['#0B58A8', '#CC1F2E'],
  'palermo': ['#E98BB5', '#1A1A1E'],
  'bari': ['#D41724', '#F5F5F7'],
  'cremonese': ['#8C8E94', '#C61D28'],
  'pisa': ['#0C4A9E', '#16181E'],
  'spezia': ['#1A1C20', '#ECEEF2'],
  'brescia': ['#00529F', '#EBF2FA'],
  'frosinone': ['#F5C400', '#0D4A9C'],
  'modena': ['#F2C511', '#0F3478'],
  'cesena': ['#181A1F', '#EAECEF'],
  'catanzaro': ['#D11F26', '#F5C400'],
  'cosenza': ['#0E2D6B', '#C91D29'],
  'reggiana': ['#7C1C2A', '#F2ECEE'],
  'mantova': ['#C8102E', '#F4F4F6'],
  'juve stabia': ['#F2C511', '#0D3B82'],
  'sudtirol': ['#D41920', '#F5F5F7'],
  'cittadella': ['#7E1929', '#F0ECEE'],
  'carrarese': ['#0D4A9C', '#F2C511'],
  'arsenal': ['#DA020E', '#0E2952'],
  'liverpool': ['#C8102E', '#00B2A9'],
  'manchester city': ['#6CABDD', '#1C2C5B'],
  'manchester united': ['#DA291C', '#17171A'],
  'chelsea': ['#034694', '#DBE6F7'],
  'tottenham': ['#132257', '#EBF0F7'],
  'tottenham hotspur': ['#132257', '#EBF0F7'],
  'newcastle': ['#181A1E', '#E9ECEF'],
  'newcastle united': ['#181A1E', '#E9ECEF'],
  'aston villa': ['#670E36', '#95BFE5'],
  'brighton': ['#0057B8', '#EAF2FC'],
  'west ham': ['#7A263A', '#1BB1E7'],
  'everton': ['#003399', '#E9F0FA'],
  'nottingham forest': ['#DD0000', '#F5F5F7'],
  'sunderland': ['#EB172B', '#16171A'],
  'burnley': ['#6C1D45', '#99D6EA'],
  'wolverhampton': ['#FDB913', '#1A1A1D'],
  'wolves': ['#FDB913', '#1A1A1D'],
  'leeds': ['#1D428A', '#F5C400'],
  'real madrid': ['#163B82', '#F0B90B'],
  'barcelona': ['#A50044', '#004D98'],
  'atletico madrid': ['#CB3524', '#1B3A76'],
  'sevilla': ['#D40E1C', '#F5F5F7'],
  'valencia': ['#18191C', '#F28500'],
  'villarreal': ['#E8BE00', '#0B3F85'],
  'real sociedad': ['#0067B1', '#EAF3FA'],
  'athletic club': ['#EE2523', '#1A1B1E'],
  'athletic bilbao': ['#EE2523', '#1A1B1E'],
  'real betis': ['#00954C', '#EDF7F1'],
  'girona': ['#CD122D', '#F5F5F7'],
  'bayern munich': ['#DC052D', '#0066B2'],
  'bayern munchen': ['#DC052D', '#0066B2'],
  'borussia dortmund': ['#E5C600', '#151618'],
  'rb leipzig': ['#DD0741', '#0C2043'],
  'bayer leverkusen': ['#E32221', '#141518'],
  'stuttgart': ['#E32219', '#F4F4F6'],
  'eintracht frankfurt': ['#E1000F', '#16171A'],
  'paris saint germain': ['#004170', '#DA291C'],
  'paris sg': ['#004170', '#DA291C'],
  'marseille': ['#2FAEE0', '#0B3C74'],
  'lyon': ['#14387F', '#DA291C'],
  'monaco': ['#E21B24', '#F4F4F6'],
  'lille': ['#E01E13', '#15244C'],
  'benfica': ['#E83030', '#F4F4F6'],
  'fc porto': ['#00428C', '#E8F1FC'],
  'porto': ['#00428C', '#E8F1FC'],
  'sporting cp': ['#008057', '#ECF7F2'],
  'ajax': ['#D2122E', '#F5F5F7'],
  'psv': ['#ED1C24', '#16181B'],
  'psv eindhoven': ['#ED1C24', '#16181B'],
  'feyenoord': ['#EE1C25', '#17181B'],
  'club brugge': ['#0066B3', '#14161A'],
  'anderlecht': ['#4F2683', '#F4F1FA'],
  'celtic': ['#018749', '#EDF7F1'],
  'rangers': ['#0E45A4', '#CC1F2E'],
  'galatasaray': ['#A90432', '#FDB912'],
  'fenerbahce': ['#002D72', '#FCE300'],
  'inter miami': ['#E583A8', '#17181C'],
  'al hilal': ['#004BA0', '#EAF2FC'],
  'al nassr': ['#E5B800', '#003B8E'],
  'flamengo': ['#C8102E', '#141518'],
  'boca juniors': ['#003876', '#F7C910'],
  'river plate': ['#D91926', '#16181B'],
  'italy': ['#0064B7', '#0A2756'],
  'france': ['#002654', '#ED2939'],
  'spain': ['#AA151B', '#F1BF00'],
  'germany': ['#1A1C20', '#DD0000'],
  'england': ['#0B2249', '#C8102E'],
  'argentina': ['#5BA1DC', '#13335C'],
  'brazil': ['#009C3B', '#FEDC00'],
  'olimpia milano': ['#CE1126', '#16181B'],
  'virtus bologna': ['#17181C', '#434957'],
  'los angeles lakers': ['#552583', '#FDB927'],
  'boston celtics': ['#007A33', '#16281F'],
  'golden state warriors': ['#1D428A', '#FFC72C'],
  'chicago bulls': ['#CE1141', '#16161A'],
  'miami heat': ['#98002E', '#151618'],
  'new york knicks': ['#006BB6', '#F58426'],
  'denver nuggets': ['#0E2240', '#FEC524'],
  'milwaukee bucks': ['#00471B', '#233D2D'],
  'dallas mavericks': ['#00538C', '#0B254A'],
  'perugia': ['#191B22', '#D41724'],
  'civitanova': ['#C8102E', '#121520'],
  'trentino': ['#0D47A1', '#F5C400'],
  'modena volley': ['#F5C400', '#0D3B82'],
  'conegliano': ['#0C4DA2', '#F5C400'],
};

const FALLBACK_TEAM_PALETTE = [
  ['#15458C', '#0D2854'],
  ['#9E182B', '#5C0D1A'],
  ['#0E7A50', '#084B31'],
  ['#5A2A96', '#331659'],
  ['#1476A8', '#0A4362'],
  ['#C25811', '#753208'],
  ['#1B2336', '#3A4B6E'],
  ['#B51F46', '#6B1028'],
];

// Strictly sport-scoped Italian / colloquial EPG aliases -> canonical search terms for API-Sports & ESPN
// NEVER leaks football club names into Basketball/Volleyball/Rugby or vice versa!
const TEAM_SEARCH_ALIASES_BY_SPORT = {
  football: {
    'inter': ['Inter', 'Internazionale', 'Inter Milan'],
    'inter milan': ['Inter', 'Internazionale'],
    'internazionale': ['Inter', 'Internazionale'],
    'milan': ['AC Milan', 'Milan'],
    'ac milan': ['AC Milan', 'Milan'],
    'roma': ['Roma', 'AS Roma'],
    'as roma': ['Roma', 'AS Roma'],
    'lazio': ['Lazio', 'SS Lazio'],
    'napoli': ['Napoli', 'SSC Napoli'],
    'juve': ['Juventus'],
    'verona': ['Verona', 'Hellas Verona'],
    'hellas verona': ['Verona', 'Hellas Verona'],
    'barcellona': ['Barcelona'],
    'siviglia': ['Sevilla'],
    'bayern monaco': ['Bayern Munich', 'Bayern'],
    'bayern': ['Bayern Munich', 'Bayern'],
    'stella rossa': ['Crvena Zvezda', 'Red Star Belgrade'],
    'psg': ['Paris Saint Germain', 'Paris SG'],
    'man utd': ['Manchester United'],
    'manchester utd': ['Manchester United'],
    'man city': ['Manchester City'],
    'spurs': ['Tottenham Hotspur', 'Tottenham'],
    'wolves': ['Wolverhampton Wanderers', 'Wolves'],
    'atletico': ['Atletico Madrid'],
    'atletico bilbao': ['Athletic Club', 'Athletic Bilbao'],
    'bilbao': ['Athletic Club'],
    'betis': ['Real Betis'],
    'sociedad': ['Real Sociedad'],
    'dortmund': ['Borussia Dortmund'],
    'gladbach': ['Borussia Monchengladbach'],
    'leverkusen': ['Bayer Leverkusen'],
    'lipsia': ['RB Leipzig'],
    'stoccarda': ['VfB Stuttgart', 'Stuttgart'],
    'francoforte': ['Eintracht Frankfurt'],
    'friburgo': ['SC Freiburg', 'Freiburg'],
    'marsiglia': ['Olympique Marseille', 'Marseille'],
    'lione': ['Olympique Lyonnais', 'Lyon'],
    'nizza': ['OGC Nice', 'Nice'],
    'sporting lisbona': ['Sporting CP'],
    'bruges': ['Club Brugge'],
    'gand': ['KAA Gent', 'Gent'],
    'anversa': ['Royal Antwerp', 'Antwerp'],
    'italia': ['Italy'],
    'francia': ['France'],
    'spagna': ['Spain'],
    'germania': ['Germany'],
    'inghilterra': ['England'],
    'portogallo': ['Portugal'],
    'olanda': ['Netherlands'],
    'paesi bassi': ['Netherlands'],
    'belgio': ['Belgium'],
    'croazia': ['Croatia'],
    'svizzera': ['Switzerland'],
    'brasile': ['Brazil'],
  },
  basketball: {
    'olimpia': ['Olimpia Milano', 'EA7 Emporio Armani Milan'],
    'olimpia milano': ['Olimpia Milano', 'EA7 Emporio Armani Milan'],
    'ea7 milano': ['Olimpia Milano', 'EA7 Emporio Armani Milan'],
    'milano': ['Olimpia Milano', 'EA7 Emporio Armani Milan'],
    'virtus': ['Virtus Bologna'],
    'virtus bologna': ['Virtus Bologna'],
    'bologna': ['Virtus Bologna'],
    'reyer': ['Reyer Venezia'],
    'venezia': ['Reyer Venezia'],
    'sassari': ['Dinamo Sassari'],
    'brescia': ['Brescia', 'Germani Brescia'],
    'trento': ['Trento', 'Aquila Basket Trento'],
    'tortona': ['Derthona Basket', 'Tortona'],
    'reggio emilia': ['Reggiana', 'Pallacanestro Reggiana'],
    'trieste': ['Trieste', 'Pallacanestro Trieste'],
    'varese': ['Varese', 'Pallacanestro Varese'],
    'cremona': ['Vanoli Cremona', 'Cremona'],
    'treviso': ['Treviso', 'Universo Treviso'],
    'napoli': ['Napoli Basket', 'Napoli'],
    'lakers': ['Los Angeles Lakers'],
    'celtics': ['Boston Celtics'],
    'warriors': ['Golden State Warriors'],
    'knicks': ['New York Knicks'],
    'heat': ['Miami Heat'],
    'bulls': ['Chicago Bulls'],
    'nuggets': ['Denver Nuggets'],
    'bucks': ['Milwaukee Bucks'],
    'mavericks': ['Dallas Mavericks'],
    'spurs': ['San Antonio Spurs'],
  },
  volleyball: {
    'perugia': ['Perugia', 'Sir Safety Perugia'],
    'lube': ['Lube Civitanova', 'Civitanova'],
    'civitanova': ['Lube Civitanova', 'Civitanova'],
    'trento': ['Trentino', 'Itas Trentino'],
    'trentino': ['Trentino', 'Itas Trentino'],
    'modena': ['Modena'],
    'piacenza': ['Piacenza'],
    'milano': ['Milano', 'Powervolley Milano'],
    'verona': ['Verona'],
    'monza': ['Monza', 'Vero Volley Monza'],
    'conegliano': ['Conegliano', 'Imoco Volley'],
    'scandicci': ['Scandicci'],
    'novara': ['Novara'],
  },
  rugby: {
    'benetton': ['Benetton', 'Benetton Rugby'],
    'zebre': ['Zebre', 'Zebre Parma'],
    'italia': ['Italy'],
    'francia': ['France'],
    'inghilterra': ['England'],
    'irlanda': ['Ireland'],
    'galles': ['Wales'],
    'scozia': ['Scotland'],
  },
};

function getSportTeamAliases(sportSlug, norm, stripped) {
  const dict = TEAM_SEARCH_ALIASES_BY_SPORT[sportSlug];
  if (!dict) return [];
  return dict[norm] || dict[stripped] || [];
}

// Only truly generic club prefixes/types — NEVER club names like "inter", "milan", "roma", "paris"!
const GENERIC_AMBIGUOUS_TOKENS = new Set([
  'fc', 'ac', 'as', 'ss', 'sc', 'us', 'cf', 'cd', 'rb', 'real', 'city', 'united', 'club',
  'sport', 'sports', 'sporting', 'atletico', 'athletic', 'olympique', 'dinamo', 'dynamo',
  'racing', 'union', 'manchester', 'madrid', 'london',
]);

// Official TheSportsDB v1 League Directory (canonical strLeague names + verified idLeague fast-paths)
const THESPORTSDB_LEAGUE_DIRECTORY = {
  football: [
    { label: 'SERIE A', id: '4332', leagueName: 'Italian Serie A', espnSlug: 'ita.1', priority: 100 },
    { label: 'SERIE B', id: '4394', leagueName: 'Italian Serie B', espnSlug: 'ita.2', priority: 84 },
    { label: 'COPPA ITALIA', id: '4506', leagueName: 'Coppa Italia', espnSlug: 'ita.coppa_italia', priority: 82 },
    { label: 'SUPERCOPPA', id: '4507', leagueName: 'Supercoppa Italiana', espnSlug: '', priority: 78 },
    { label: 'SERIE C', id: '4398', leagueName: 'Italian Serie C Girone C', espnSlug: '', priority: 64 },
    { label: 'UEFA SUPER CUP', id: '', leagueName: 'UEFA Super Cup', aliases: ['UEFA Super Cup'], espnSlug: 'uefa.super_cup', country: '', priority: 88 },
    { label: 'CLUB WORLD CUP', id: '', leagueName: 'FIFA Club World Cup', aliases: ['Club World Cup', 'FIFA Club World Cup'], espnSlug: 'fifa.cwc', country: '', priority: 86 },
    { label: 'AFC CHAMPIONS', id: '', leagueName: 'AFC Champions League', aliases: ['AFC Champions League Elite'], espnSlug: 'afc.champions', priority: 72 },
    { label: 'CAF CHAMPIONS', id: '', leagueName: 'CAF Champions League', aliases: ['CAF Champions League'], espnSlug: 'caf.champions', priority: 68 },
    { label: 'CONCACAF CHAMPIONS', id: '', leagueName: 'CONCACAF Champions Cup', aliases: ['CONCACAF Champions League'], espnSlug: 'concacaf.champions', priority: 68 },
    { label: 'CHAMPIONS', id: '4480', leagueName: 'UEFA Champions League', espnSlug: 'uefa.champions', priority: 98 },
    { label: 'EUROPA LEAGUE', id: '4481', leagueName: 'UEFA Europa League', espnSlug: 'uefa.europa', priority: 94 },
    { label: 'CONFERENCE', id: '5071', leagueName: 'UEFA Europa Conference League', espnSlug: 'uefa.europa.conf', priority: 90 },
    { label: 'PREMIER LEAGUE', id: '4328', leagueName: 'English Premier League', espnSlug: 'eng.1', priority: 92 },
    { label: 'CHAMPIONSHIP', id: '4329', leagueName: 'English League Championship', espnSlug: 'eng.2', priority: 72 },
    { label: 'LEAGUE ONE', id: '4396', leagueName: 'English League 1', espnSlug: 'eng.3', priority: 52 },
    { label: 'LEAGUE TWO', id: '4397', leagueName: 'English League 2', espnSlug: 'eng.4', priority: 50 },
    { label: 'COMMUNITY SHIELD', id: '', leagueName: 'FA Community Shield', aliases: ['English Community Shield', 'Community Shield'], espnSlug: 'eng.charity', country: 'England', priority: 70 },
    { label: 'EFL TROPHY', id: '4847', leagueName: 'EFL Trophy', espnSlug: 'eng.trophy', country: 'England', priority: 52 },
    { label: 'FA CUP', id: '4482', leagueName: 'FA Cup', espnSlug: 'eng.fa', country: 'England', priority: 74 },
    { label: 'CARABAO CUP', id: '4570', leagueName: 'EFL Cup', aliases: ['Carabao Cup', 'English League Cup'], espnSlug: 'eng.league_cup', country: 'England', priority: 66 },
    { label: 'SUPERCOPA ESPANA', id: '', leagueName: 'Supercopa de Espana', aliases: ['Spanish Super Cup'], espnSlug: 'esp.super_cup', country: 'Spain', priority: 70 },
    { label: 'LALIGA 2', id: '4400', leagueName: 'Spanish La Liga 2', espnSlug: 'esp.2', priority: 60 },
    { label: 'LALIGA', id: '4335', leagueName: 'Spanish La Liga', espnSlug: 'esp.1', priority: 88 },
    { label: 'COPA DEL REY', id: '4483', leagueName: 'Copa del Rey', espnSlug: 'esp.copa_del_rey', country: 'Spain', priority: 68 },
    { label: 'DFL SUPERCUP', id: '', leagueName: 'DFL-Supercup', aliases: ['German Super Cup', 'DFL Supercup'], espnSlug: 'ger.super_cup', country: 'Germany', priority: 68 },
    { label: '2. BUNDESLIGA', id: '4399', leagueName: 'German 2. Bundesliga', espnSlug: 'ger.2', priority: 58 },
    { label: 'OFB CUP', id: '', leagueName: 'Austrian Cup', aliases: ['OFB-Cup', 'OFB Cup', 'Uniqa OFB Cup'], country: 'Austria', priority: 52 },
    { label: 'AUSTRIAN BUNDESLIGA', id: '4621', leagueName: 'Austrian Football Bundesliga', espnSlug: 'aut.1', priority: 56 },
    { label: 'BUNDESLIGA', id: '4331', leagueName: 'German Bundesliga', espnSlug: 'ger.1', priority: 86 },
    { label: 'DFB POKAL', id: '4488', leagueName: 'DFB-Pokal', espnSlug: 'ger.dfb_pokal', country: 'Germany', priority: 66 },
    { label: 'TROPHEE DES CHAMPIONS', id: '', leagueName: 'Trophee des Champions', aliases: ['French Super Cup'], country: 'France', priority: 66 },
    { label: 'COUPE DE LA LIGUE', id: '', leagueName: 'Coupe de la Ligue', aliases: ['French League Cup'], espnSlug: 'fra.coupe_de_la_ligue', country: 'France', priority: 60 },
    { label: 'LIGUE 2', id: '4401', leagueName: 'French Ligue 2', espnSlug: 'fra.2', priority: 54 },
    { label: 'LIGUE 1', id: '4334', leagueName: 'French Ligue 1', espnSlug: 'fra.1', priority: 84 },
    { label: 'COUPE DE FRANCE', id: '4484', leagueName: 'Coupe de France', espnSlug: 'fra.coupe_de_france', country: 'France', priority: 62 },
    { label: 'DUTCH SUPERCUP', id: '', leagueName: 'Johan Cruyff Shield', aliases: ['Johan Cruijff Schaal', 'Dutch Super Cup'], country: 'Netherlands', priority: 60 },
    { label: 'KNVB BEKER', id: '4902', leagueName: 'Dutch KNVB Cup', espnSlug: 'ned.cup', country: 'Netherlands', priority: 62 },
    { label: 'EREDIVISIE', id: '4337', leagueName: 'Dutch Eredivisie', espnSlug: 'ned.1', priority: 76 },
    { label: 'EERSTE DIVISIE', id: '4641', leagueName: 'Dutch Eerste Divisie', espnSlug: 'ned.2', priority: 50 },
    { label: 'BELGIAN SUPERCUP', id: '', leagueName: 'Belgian Super Cup', country: 'Belgium', priority: 56 },
    { label: 'CROKY CUP', id: '', leagueName: 'Belgian Cup', aliases: ['Croky Cup', 'Beker van Belgie'], espnSlug: 'bel.cup', country: 'Belgium', priority: 58 },
    { label: 'CHALLENGER PRO', id: '4623', leagueName: 'Belgian Challenger Pro League', country: 'Belgium', priority: 50 },
    { label: 'PRO LEAGUE', id: '4338', leagueName: 'Belgian Pro League', espnSlug: 'bel.1', priority: 74 },
    { label: 'TACA DA LIGA', id: '', leagueName: 'Portuguese League Cup', aliases: ['Taca da Liga', 'Allianz Cup'], espnSlug: 'por.taca.portugal', country: 'Portugal', priority: 64 },
    { label: 'SUPERTACA PORTUGAL', id: '', leagueName: 'Supertaca Candido de Oliveira', aliases: ['Portuguese Super Cup'], country: 'Portugal', priority: 60 },
    { label: 'TACA DE PORTUGAL', id: '', leagueName: 'Taca de Portugal', aliases: ['Portuguese Cup'], espnSlug: 'por.taca.portugal', country: 'Portugal', priority: 64 },
    { label: 'LIGA PORTUGAL', id: '4344', leagueName: 'Portuguese Primeira Liga', espnSlug: 'por.1', priority: 72 },
    { label: 'SCOTTISH LEAGUE CUP', id: '', leagueName: 'Scottish League Cup', aliases: ['Premier Sports Cup', 'Scottish Cup League'], espnSlug: 'sco.cis', country: 'Scotland', priority: 62 },
    { label: 'SCOTTISH CHALLENGE', id: '', leagueName: 'Scottish Challenge Cup', country: 'Scotland', priority: 52 },
    { label: 'SCOTTISH CUP', id: '4723', leagueName: 'Scottish FA Cup', espnSlug: 'sco.tennents', country: 'Scotland', priority: 64 },
    { label: 'SCOTTISH PREM', id: '4330', leagueName: 'Scottish Premier League', espnSlug: 'sco.1', priority: 68 },
    { label: 'TURKISH SUPERCUP', id: '', leagueName: 'Turkish Super Cup', country: 'Turkey', priority: 58 },
    { label: 'TURKISH CUP', id: '', leagueName: 'Turkish Cup', aliases: ['Turkiye Kupasi'], espnSlug: 'tur.cup', country: 'Turkey', priority: 60 },
    { label: 'SUPER LIG', id: '4339', leagueName: 'Turkish Super Lig', espnSlug: 'tur.1', priority: 64 },
    { label: 'GREEK CUP', id: '', leagueName: 'Greek Football Cup', aliases: ['Greek Cup'], country: 'Greece', priority: 54 },
    { label: 'GREEK SUPER LEAGUE', id: '4336', leagueName: 'Greek Superleague Greece', espnSlug: 'gre.1', priority: 60 },
    { label: 'SWISS CUP', id: '', leagueName: 'Swiss Cup', aliases: ['Schweizer Cup'], country: 'Switzerland', priority: 52 },
    { label: 'SWISS SUPER LEAGUE', id: '4675', leagueName: 'Swiss Super League', espnSlug: 'sui.1', priority: 58 },
    { label: 'POLISH CUP', id: '', leagueName: 'Polish Cup', aliases: ['Puchar Polski'], country: 'Poland', priority: 52 },
    { label: 'EKSTRAKLASA', id: '4422', leagueName: 'Polish Ekstraklasa', country: 'Poland', priority: 56 },
    { label: 'DANISH CUP', id: '', leagueName: 'Danish Cup', aliases: ['DBU Pokalen', 'Oddset Pokalen'], country: 'Denmark', priority: 52 },
    { label: 'DANISH SUPERLIGA', id: '4340', leagueName: 'Danish Superliga', country: 'Denmark', priority: 56 },
    { label: 'NORWEGIAN CUP', id: '', leagueName: 'Norwegian Football Cup', aliases: ['NM Cupen', 'Norwegian Cup'], country: 'Norway', priority: 50 },
    { label: 'ELITESERIEN', id: '4358', leagueName: 'Norwegian Eliteserien', country: 'Norway', priority: 54 },
    { label: 'SWEDISH CUP', id: '', leagueName: 'Svenska Cupen', aliases: ['Swedish Cup'], country: 'Sweden', priority: 50 },
    { label: 'ALLSVENSKAN', id: '4347', leagueName: 'Swedish Allsvenskan', country: 'Sweden', priority: 54 },
    { label: 'CZECH CUP', id: '', leagueName: 'Czech Cup', aliases: ['MOL Cup'], country: 'Czech Republic', priority: 48 },
    { label: 'CROATIAN CUP', id: '', leagueName: 'Croatian Football Cup', aliases: ['Croatian Cup'], country: 'Croatia', priority: 48 },
    { label: 'SERBIAN CUP', id: '', leagueName: 'Serbian Cup', aliases: ['Kup Srbije'], country: 'Serbia', priority: 48 },
    { label: 'ROMANIAN CUP', id: '', leagueName: 'Cupa Romaniei', aliases: ['Romanian Cup'], country: 'Romania', priority: 48 },
    { label: 'HUNGARIAN CUP', id: '', leagueName: 'Magyar Kupa', aliases: ['Hungarian Cup'], country: 'Hungary', priority: 48 },
    { label: 'UKRAINIAN CUP', id: '', leagueName: 'Ukrainian Cup', country: 'Ukraine', priority: 48 },
    { label: 'LEAGUES CUP', id: '', leagueName: 'Leagues Cup', espnSlug: 'concacaf.leagues_cup', country: 'USA', priority: 64 },
    { label: 'US OPEN CUP', id: '', leagueName: 'US Open Cup', espnSlug: 'usa.open', country: 'USA', priority: 56 },
    { label: 'CANADIAN CHAMP', id: '', leagueName: 'Canadian Championship', country: 'Canada', priority: 52 },
    { label: 'MLS', id: '4346', leagueName: 'American Major League Soccer', espnSlug: 'usa.1', priority: 70 },
    { label: 'SAUDI KINGS CUP', id: '', leagueName: 'King Cup of Champions', aliases: ['Saudi King Cup', 'Kings Cup'], country: 'Saudi Arabia', priority: 60 },
    { label: 'SAUDI PRO', id: '4668', leagueName: 'Saudi-Arabian Pro League', espnSlug: 'ksa.1', priority: 64 },
    { label: 'COPA DO BRASIL', id: '', leagueName: 'Copa do Brasil', espnSlug: 'bra.copa_do_brasil', country: 'Brazil', priority: 62 },
    { label: 'BRASILEIRAO', id: '4351', leagueName: 'Brazilian Serie A', espnSlug: 'bra.1', priority: 62 },
    { label: 'COPA DE LA LIGA', id: '', leagueName: 'Copa de la Liga Profesional', aliases: ['Copa de la Liga'], country: 'Argentina', priority: 58 },
    { label: 'COPA ARGENTINA', id: '', leagueName: 'Copa Argentina', espnSlug: 'arg.copa', country: 'Argentina', priority: 58 },
    { label: 'ARGENTINA', id: '4406', leagueName: 'Argentinian Primera Division', espnSlug: 'arg.1', priority: 60 },
    { label: 'COPA MX', id: '', leagueName: 'Copa MX', country: 'Mexico', priority: 52 },
    { label: 'LIGA MX', id: '4350', leagueName: 'Mexican Primera League', espnSlug: 'mex.1', priority: 58 },
    { label: 'COPA COLOMBIA', id: '', leagueName: 'Copa Colombia', country: 'Colombia', priority: 48 },
    { label: 'COPA CHILE', id: '', leagueName: 'Copa Chile', country: 'Chile', priority: 48 },
    { label: 'J LEAGUE CUP', id: '', leagueName: 'J.League Cup', aliases: ['J League Cup', 'Levain Cup', 'YBC Levain Cup'], country: 'Japan', priority: 54 },
    { label: 'EMPERORS CUP', id: '', leagueName: 'Emperor Cup', aliases: ['Emperors Cup'], country: 'Japan', priority: 54 },
    { label: 'KOREA CUP', id: '', leagueName: 'Korean FA Cup', aliases: ['Korea Cup'], country: 'South Korea', priority: 50 },
    { label: 'AUSTRALIA CUP', id: '', leagueName: 'Australia Cup', country: 'Australia', priority: 50 },
    { label: 'LIBERTADORES', id: '4724', leagueName: 'Copa Libertadores', espnSlug: 'conmebol.libertadores', priority: 70 },
    { label: 'SUDAMERICANA', id: '4725', leagueName: 'Copa Sudamericana', espnSlug: 'conmebol.sudamericana', priority: 62 },
    { label: 'GOLD CUP', id: '', leagueName: 'CONCACAF Gold Cup', espnSlug: 'concacaf.gold', priority: 68 },
    { label: 'COPA AMERICA', id: '', leagueName: 'Copa America', espnSlug: 'conmebol.america', priority: 84 },
    { label: 'AFCON', id: '', leagueName: 'Africa Cup of Nations', aliases: ['AFCON'], espnSlug: 'caf.nations', priority: 76 },
    { label: 'NATIONS LEAGUE', id: '4490', leagueName: 'UEFA Nations League', espnSlug: 'uefa.nations', priority: 86 },
    { label: 'MONDIALI', id: '4429', leagueName: 'FIFA World Cup', espnSlug: 'fifa.world', priority: 99 },
    { label: 'EURO', id: '4502', leagueName: 'UEFA European Championships', espnSlug: 'uefa.euro', priority: 97 },
  ],
  basketball: [
    { label: 'WNBA', id: '4516', leagueName: 'WNBA', espnSlug: 'wnba', priority: 78 },
    { label: 'NBA', id: '4387', leagueName: 'NBA', espnSlug: 'nba', priority: 92 },
    { label: 'EUROLEGA', id: '4546', leagueName: 'EuroLeague Basketball', espnSlug: '', priority: 88 },
    { label: 'EUROLEAGUE', id: '4546', leagueName: 'EuroLeague Basketball', espnSlug: '', priority: 88 },
    { label: 'EUROCUP', id: '4547', leagueName: 'EuroCup Basketball', espnSlug: '', priority: 74 },
    { label: 'LBA', id: '4433', leagueName: 'Italian Lega Basket Serie A', espnSlug: '', priority: 86 },
    { label: 'ACB', id: '4408', leagueName: 'Spanish Liga ACB', espnSlug: '', priority: 76 },
  ],
  volleyball: [
    { label: 'SUPERLEGA', id: '4544', leagueName: 'Italian Volleyball League', espnSlug: '', priority: 82 },
    { label: 'SERIE A1', id: '4584', leagueName: 'Italian Womens Volleyball League', espnSlug: '', priority: 76 },
    { label: 'CEV', id: '5614', leagueName: 'CEV Challenge Cup', espnSlug: '', priority: 80 },
    { label: 'VOLLEY EURO', id: '5613', leagueName: 'European Volleyball Championship', espnSlug: '', priority: 78 },
    { label: 'VNL', id: '5613', leagueName: 'European Volleyball Championship', espnSlug: '', priority: 76 },
  ],
  rugby: [
    { label: '6 NAZIONI', id: '4714', leagueName: 'Six Nations Championship', espnSlug: '', priority: 88 },
    { label: 'SIX NATIONS', id: '4714', leagueName: 'Six Nations Championship', espnSlug: '', priority: 88 },
    { label: 'URC', id: '4446', leagueName: 'United Rugby Championship', espnSlug: '', priority: 82 },
    { label: 'TOP 14', id: '4430', leagueName: 'French Top 14', espnSlug: '', priority: 78 },
    { label: 'PREMIERSHIP', id: '4414', leagueName: 'English Premiership Rugby', espnSlug: '', priority: 76 },
    { label: 'RUGBY CHAMPIONS', id: '4550', leagueName: 'European Rugby Champions Cup', espnSlug: '', priority: 80 },
  ],
  hockey: [
    { label: 'NHL', id: '4380', leagueName: 'NHL', espnSlug: 'nhl', priority: 84 },
  ],
  'american-football': [
    { label: 'NFL', id: '4391', leagueName: 'NFL', espnSlug: 'nfl', priority: 88 },
  ],
  baseball: [
    { label: 'MLB', id: '4424', leagueName: 'MLB', espnSlug: 'mlb', priority: 80 },
  ],
  handball: [
    { label: 'EHF', id: '4980', leagueName: 'EHF Champions League', espnSlug: '', priority: 74 },
    { label: 'HANDBALL', id: '4980', leagueName: 'EHF Champions League', espnSlug: '', priority: 72 },
  ],
  motorsport: [
    { label: 'F1', id: '4370', leagueName: 'Formula 1', espnSlug: '', priority: 94 },
    { label: 'FORMULA 1', id: '4370', leagueName: 'Formula 1', espnSlug: '', priority: 94 },
    { label: 'F2', id: '4486', leagueName: 'Formula 2', espnSlug: '', priority: 82 },
    { label: 'MOTOGP', id: '4407', leagueName: 'MotoGP', espnSlug: '', priority: 92 },
    { label: 'WRC', id: '4409', leagueName: 'WRC', espnSlug: '', priority: 76 },
    { label: 'INDYCAR', id: '4373', leagueName: 'IndyCar Series', espnSlug: '', priority: 74 },
    { label: 'NASCAR', id: '4393', leagueName: 'NASCAR Cup Series', espnSlug: '', priority: 74 },
    { label: 'SUPERBIKE', id: '5873', leagueName: 'Superbike World Championship', espnSlug: '', priority: 78 },
    { label: 'DTM', id: '4438', leagueName: 'DTM', espnSlug: '', priority: 72 },
  ],
  tennis: [
    { label: 'ATP', id: '4464', leagueName: 'ATP World Tour', espnSlug: '', priority: 84 },
    { label: 'WTA', id: '4517', leagueName: 'WTA Tour', espnSlug: '', priority: 82 },
    { label: 'DAVIS CUP', id: '5347', leagueName: 'Davis Cup', espnSlug: '', priority: 80 },
  ],
  golf: [
    { label: 'PGA', id: '4425', leagueName: 'PGA Tour', espnSlug: '', priority: 80 },
    { label: 'DP WORLD', id: '4426', leagueName: 'European Tour', espnSlug: '', priority: 78 },
    { label: 'LPGA', id: '4563', leagueName: 'LPGA Tour', espnSlug: '', priority: 74 },
  ],
  cycling: [
    { label: 'UCI', id: '4465', leagueName: 'UCI World Tour', espnSlug: '', priority: 78 },
  ],
  mma: [
    { label: 'UFC', id: '4443', leagueName: 'UFC', espnSlug: '', priority: 84 },
    { label: 'BELLATOR', id: '4467', leagueName: 'Bellator', espnSlug: '', priority: 78 },
    { label: 'BOXING', id: '4445', leagueName: 'Boxing', espnSlug: '', priority: 80 },
    { label: 'OKTAGON', id: '5702', leagueName: 'Oktagon MMA', espnSlug: '', priority: 76 },
  ],
};

// Complete ESPN Zero-Quota Secondary Fallback Directory (Football leagues)
const ESPN_FOOTBALL_LEAGUES = [
  { slug: 'ita.1', label: 'SERIE A' },
  { slug: 'ita.2', label: 'SERIE B' },
  { slug: 'eng.1', label: 'PREMIER LEAGUE' },
  { slug: 'eng.2', label: 'CHAMPIONSHIP' },
  { slug: 'esp.1', label: 'LALIGA' },
  { slug: 'esp.2', label: 'LALIGA 2' },
  { slug: 'ger.1', label: 'BUNDESLIGA' },
  { slug: 'ger.2', label: '2. BUNDESLIGA' },
  { slug: 'fra.1', label: 'LIGUE 1' },
  { slug: 'fra.2', label: 'LIGUE 2' },
  { slug: 'ned.1', label: 'EREDIVISIE' },
  { slug: 'bel.1', label: 'PRO LEAGUE' },
  { slug: 'por.1', label: 'LIGA PORTUGAL' },
  { slug: 'sco.1', label: 'SCOTTISH PREM' },
  { slug: 'tur.1', label: 'SUPER LIG' },
  { slug: 'gre.1', label: 'GREEK SUPER LEAGUE' },
  { slug: 'sui.1', label: 'SWISS SUPER LEAGUE' },
  { slug: 'aut.1', label: 'AUSTRIAN BUNDESLIGA' },
  { slug: 'uefa.champions', label: 'CHAMPIONS LEAGUE' },
  { slug: 'uefa.europa', label: 'EUROPA LEAGUE' },
  { slug: 'uefa.europa.conf', label: 'CONFERENCE LEAGUE' },
  { slug: 'usa.1', label: 'MLS' },
  { slug: 'ksa.1', label: 'SAUDI PRO' },
  { slug: 'bra.1', label: 'BRASILEIRAO' },
  { slug: 'arg.1', label: 'ARGENTINA' },
  { slug: 'mex.1', label: 'LIGA MX' },
  { slug: 'eng.3', label: 'LEAGUE ONE' },
  { slug: 'eng.4', label: 'LEAGUE TWO' },
  { slug: 'ned.2', label: 'EERSTE DIVISIE' },
  { slug: 'conmebol.libertadores', label: 'LIBERTADORES' },
  { slug: 'conmebol.sudamericana', label: 'SUDAMERICANA' },
  { slug: 'fifa.world', label: 'MONDIALI' },
  { slug: 'uefa.euro', label: 'EURO' },
  { slug: 'uefa.nations', label: 'NATIONS LEAGUE' },
];

// Broadcaster studio themes (1:1 with Android SportMatchCardStage.kt)
export const NETWORK_THEMES = {
  SKY: {
    label: 'Sky Sport',
    bg: 'linear-gradient(135deg, #061334 0%, #0E3078 60%, #15409C 100%)',
    beamPrimary: 'rgba(34, 166, 255, 0.34)',
    beamSecondary: 'rgba(229, 25, 55, 0.16)',
    topLine: 'linear-gradient(90deg, #E51937 0%, #22A6FF 100%)',
    border: 'rgba(34, 166, 255, 0.42)',
    progress: 'linear-gradient(90deg, #E51937 0%, #22A6FF 100%)',
  },
  DAZN: {
    label: 'DAZN',
    bg: 'linear-gradient(135deg, #141B19 0%, #090C0D 100%)',
    beamPrimary: 'rgba(225, 255, 0, 0.24)',
    beamSecondary: 'rgba(225, 255, 0, 0.08)',
    topLine: 'linear-gradient(90deg, #E1FF00 0%, #B4FF2A 100%)',
    border: 'rgba(225, 255, 0, 0.42)',
    progress: 'linear-gradient(90deg, #E1FF00 0%, #B4FF2A 100%)',
  },
  PRIME_VIDEO: {
    label: 'Prime Video',
    bg: 'linear-gradient(135deg, #071B2E 0%, #0D3559 100%)',
    beamPrimary: 'rgba(0, 168, 225, 0.34)',
    beamSecondary: 'rgba(86, 217, 255, 0.12)',
    topLine: 'linear-gradient(90deg, #00A8E1 0%, #56D9FF 100%)',
    border: 'rgba(0, 168, 225, 0.44)',
    progress: 'linear-gradient(90deg, #00A8E1 0%, #56D9FF 100%)',
  },
  EUROSPORT: {
    label: 'Eurosport',
    bg: 'linear-gradient(135deg, #142159 0%, #0C153A 100%)',
    beamPrimary: 'rgba(229, 0, 78, 0.34)',
    beamSecondary: 'rgba(255, 106, 136, 0.14)',
    topLine: 'linear-gradient(90deg, #E5004E 0%, #FF6A88 100%)',
    border: 'rgba(229, 0, 78, 0.45)',
    progress: 'linear-gradient(90deg, #E5004E 0%, #FF6A88 100%)',
  },
  RAI_SPORT: {
    label: 'Rai Sport',
    bg: 'linear-gradient(135deg, #13367A 0%, #0B1F4A 100%)',
    beamPrimary: 'rgba(27, 117, 255, 0.34)',
    beamSecondary: 'rgba(104, 179, 255, 0.14)',
    topLine: 'linear-gradient(90deg, #1B75FF 0%, #68B3FF 100%)',
    border: 'rgba(27, 117, 255, 0.45)',
    progress: 'linear-gradient(90deg, #1B75FF 0%, #26DDF5 100%)',
  },
  APPLE_TV_MLS: {
    label: 'Apple TV+ MLS',
    bg: 'linear-gradient(135deg, #121526 0%, #1F2642 100%)',
    beamPrimary: 'rgba(213, 0, 50, 0.30)',
    beamSecondary: 'rgba(255, 255, 255, 0.10)',
    topLine: 'linear-gradient(90deg, #D50032 0%, #FFFFFF 100%)',
    border: 'rgba(255, 255, 255, 0.28)',
    progress: 'linear-gradient(90deg, #D50032 0%, #FFFFFF 100%)',
  },
  ESPN: {
    label: 'ESPN',
    bg: 'linear-gradient(135deg, #2D090E 0%, #16070B 100%)',
    beamPrimary: 'rgba(255, 36, 56, 0.32)',
    beamSecondary: 'rgba(255, 138, 128, 0.14)',
    topLine: 'linear-gradient(90deg, #FF2438 0%, #FF8A80 100%)',
    border: 'rgba(255, 36, 56, 0.42)',
    progress: 'linear-gradient(90deg, #FF2438 0%, #FF8A80 100%)',
  },
  COMO_TV: {
    label: 'Como TV',
    bg: 'linear-gradient(135deg, #F1F5FA 0%, #E4ECF8 58%, #ECF1F9 100%)',
    beamPrimary: 'rgba(0, 87, 184, 0.08)',
    beamSecondary: 'rgba(44, 181, 255, 0.05)',
    topLine: 'linear-gradient(90deg, #0057B8 0%, #2CB5FF 100%)',
    border: 'rgba(0, 87, 184, 0.34)',
    progress: 'linear-gradient(90deg, #0057B8 0%, #2CB5FF 100%)',
    isLight: true,
  },
  MEDIASET: {
    label: 'Mediaset',
    bg: 'linear-gradient(135deg, #061A4A 0%, #0A378A 58%, #1060C8 100%)',
    beamPrimary: 'rgba(52, 168, 255, 0.34)',
    beamSecondary: 'rgba(255, 196, 0, 0.16)',
    topLine: 'linear-gradient(90deg, #22A6FF 0%, #FFFFFF 55%, #22A6FF 100%)',
    border: 'rgba(52, 168, 255, 0.44)',
    progress: 'linear-gradient(90deg, #22A6FF 0%, #00E5FF 100%)',
  },
  OTHER: {
    label: 'Sport',
    bg: 'linear-gradient(180deg, #352F8D 0%, #241F68 100%)',
    beamPrimary: 'rgba(131, 120, 255, 0.26)',
    beamSecondary: 'rgba(38, 221, 245, 0.14)',
    topLine: 'linear-gradient(90deg, #5D50FF 0%, #26DDF5 100%)',
    border: 'rgba(138, 128, 255, 0.28)',
    progress: 'linear-gradient(90deg, #5D50FF 0%, #26DDF5 100%)',
  },
};

// ── Key & Persistent Cache Management (TheSportsDB API v1) ──────────────────
export function getTheSportsDbKey() {
  try {
    const runtimeKey =
      typeof window !== 'undefined' && typeof window.__AETHER_THESPORTSDB_KEY__ === 'string'
        ? window.__AETHER_THESPORTSDB_KEY__.trim()
        : '';
    if (runtimeKey && !/^YOUR_THESPORTSDB_KEY$/i.test(runtimeKey)) return runtimeKey;
    const stored = (localStorage.getItem(STORAGE_THESPORTSDB_KEY) || '').trim();
    if (stored && !/^YOUR_THESPORTSDB_KEY$/i.test(stored)) return stored;
    return DEFAULT_THESPORTSDB_KEY;
  } catch {
    return DEFAULT_THESPORTSDB_KEY;
  }
}

export function saveTheSportsDbKey(key) {
  try {
    const clean = String(key || '').trim();
    if (clean && !/^YOUR_THESPORTSDB_KEY$/i.test(clean)) {
      localStorage.setItem(STORAGE_THESPORTSDB_KEY, clean);
    } else {
      localStorage.removeItem(STORAGE_THESPORTSDB_KEY);
    }
  } catch {}
}

// Backwards-compatible aliases kept for app.js sync code compatibility
export function getApiSportsKey() {
  return getTheSportsDbKey();
}

export function saveApiSportsKey(key) {
  // Ignore legacy 32-char hex API-Sports keys if present in older sync links
  const clean = String(key || '').trim();
  if (!clean || /^[0-9a-f]{32}$/i.test(clean)) return;
  saveTheSportsDbKey(clean);
}

let liveEventsCache = { keyHash: '', timestamp: 0, result: null };

// teamCacheKey ("sport:normalized") -> { logo, leagueLogo, leagueDarkLogo, leagueName, leagueId, primaryColor, secondaryColor, ts }
const teamArtworkCache = new Map();
// leagueCacheKey ("sport:normalized") -> { light, dark, name, ts }
const leagueArtworkCache = new Map();
const loadedEspnRosters = new Set();
const inFlightEspnRosters = new Map();
const loadedTheSportsDbRosters = new Set();
const inFlightTheSportsDbRosters = new Map();
const theSportsDbLeagueByIdCache = new Map();
const inFlightTheSportsDbLeagueById = new Map();
const theSportsDbCountryLeaguesCache = new Map();
const inFlightTheSportsDbCountryLeagues = new Map();
let allTheSportsDbLeaguesCache = null;
let inFlightAllTheSportsDbLeagues = null;
const inFlightTeamLookups = new Map();
const inFlightLeagueLookups = new Map();
const inFlightCardResolvers = new Map();
let artworkCacheHydrated = false;
let persistArtworkTimer = null;

function hydrateArtworkCache() {
  if (artworkCacheHydrated) return;
  artworkCacheHydrated = true;
  try {
    const raw = localStorage.getItem(STORAGE_ARTWORK_CACHE_KEY);
    if (!raw) return;
    const parsed = JSON.parse(raw);
    const now = Date.now();
    if (parsed && parsed.teams && typeof parsed.teams === 'object') {
      for (const [k, v] of Object.entries(parsed.teams)) {
        if (v && v.logo && now - (v.ts || 0) < ARTWORK_CACHE_TTL_MS) {
          teamArtworkCache.set(k, v);
        }
      }
    }
    if (parsed && parsed.leagues && typeof parsed.leagues === 'object') {
      for (const [k, v] of Object.entries(parsed.leagues)) {
        if (v && (v.light || v.dark) && now - (v.ts || 0) < ARTWORK_CACHE_TTL_MS) {
          leagueArtworkCache.set(k, v);
        }
      }
    }
  } catch {
    // Ignore corrupted storage
  }
}

function schedulePersistArtworkCache() {
  if (persistArtworkTimer) return;
  persistArtworkTimer = setTimeout(() => {
    persistArtworkTimer = null;
    try {
      const teams = {};
      const teamEntries = Array.from(teamArtworkCache.entries())
        .filter(([, v]) => v && v.logo)
        .sort((a, b) => (b[1].ts || 0) - (a[1].ts || 0))
        .slice(0, MAX_PERSISTED_ARTWORK);
      for (let i = 0; i < teamEntries.length; i++) teams[teamEntries[i][0]] = teamEntries[i][1];

      const leagues = {};
      const leagueEntries = Array.from(leagueArtworkCache.entries())
        .filter(([, v]) => v && (v.light || v.dark))
        .sort((a, b) => (b[1].ts || 0) - (a[1].ts || 0))
        .slice(0, 160);
      for (let i = 0; i < leagueEntries.length; i++) leagues[leagueEntries[i][0]] = leagueEntries[i][1];

      localStorage.setItem(STORAGE_ARTWORK_CACHE_KEY, JSON.stringify({ teams, leagues }));
    } catch {
      // Ignore quota errors
    }
  }, 800);
}

export function clearSportsCache() {
  liveEventsCache = { keyHash: '', timestamp: 0, result: null };
  teamArtworkCache.clear();
  leagueArtworkCache.clear();
  loadedEspnRosters.clear();
  loadedTheSportsDbRosters.clear();
  theSportsDbLeagueByIdCache.clear();
  theSportsDbCountryLeaguesCache.clear();
  allTheSportsDbLeaguesCache = null;
  try {
    localStorage.removeItem(STORAGE_ARTWORK_CACHE_KEY);
  } catch {}
}

// ── Sky Sport 251–259 & Strict Live Sports Filtering Helpers ────────────────
const TEAM_SPORT_SLUGS = new Set([
  'football',
  'basketball',
  'volleyball',
  'rugby',
  'hockey',
  'american-football',
  'baseball',
  'handball',
  'afl',
]);

const UNSUPPORTED_LOGO_SPORTS = new Set([
  'winter',
  'cycling',
  'swimming',
  'athletics',
  'other',
]);

export function parseSkySport25xChannel(channel) {
  if (!channel) return null;
  const title = String(channel.title || '');
  const cat = String(channel.category || '');
  const m = title.match(SKY_SPORT_25X_RE);
  if (m && m[1] && (/\bsky\b/i.test(title) || /\bsky\b/i.test(cat))) {
    return { isSky25x: true, channelNumber: Number(m[1]) };
  }
  if (/\bsky\s*(?:sport|calcio)/i.test(cat) || /\bsky\s*(?:sport|calcio)/i.test(title)) {
    const m2 = title.match(/\b(25[1-9])\b/);
    if (m2 && m2[1]) {
      return { isSky25x: true, channelNumber: Number(m2[1]) };
    }
  }
  return null;
}

export function isNoProgrammingEpgTitle(epgTitle = '', channelTitle = '') {
  const clean = String(epgTitle || '').trim();
  if (!clean) return true;
  if (NO_PROGRAMMING_EPG_RE.test(clean)) return true;
  if (
    /\b(?:nessuna\s+programmazione|programmazione\s+non\s+disponibile|programma\s+non\s+disponibile|nessun\s+programma|nessun\s+evento|i\s+programmi\s+riprenderanno|le\s+trasmissioni\s+riprenderanno|la\s+programmazione\s+riprender|trasmissioni\s+sospese|fine\s+(?:delle\s+)?trasmissioni|canale\s+non\s+attivo|canale\s+spento|non\s+in\s+onda|off[\s-]*air|in\s+attesa\s+di\s+programmazione|no\s+programming|no\s+epg)\b/i.test(
      clean
    )
  ) {
    return true;
  }
  // Bare channel identity or generic placeholder (e.g. "Sky Sport 251", "Programmazione", "Evento live")
  if (
    /^(?:(?:it|ita)\s*[:|\-]\s*)?(?:sky\s*(?:sport(?:s)?|calcio)(?:\s*(?:calcio|eventi|live|hd|fhd|4k|uhd|sd))?\s*)?(?:ch\.?\s*|canale\s*)?(?:25[1-9])(?:\s*(?:hd|fhd|4k|uhd|sd|it|ita))?$/i.test(
      clean
    )
  ) {
    return true;
  }
  if (/^(?:sky\s*sport(?:s)?(?:\s*calcio)?|sky\s*calcio|programmazione|evento\s+live|diretta\s+sport)(?:\s*(?:hd|fhd|4k|uhd))?$/i.test(clean)) {
    return true;
  }
  // EPG title literally equals or only repeats the channel name (e.g. "Sky Sport 251 - Programmazione")
  const normEpg = normalizeTeamKey(clean.replace(/\b(hd|fhd|4k|uhd|sd|it|ita|hevc|raw)\b/gi, ' '));
  const normCh = normalizeTeamKey(String(channelTitle || '').replace(/\b(hd|fhd|4k|uhd|sd|it|ita|hevc|raw)\b/gi, ' '));
  if (normEpg && normCh && (normEpg === normCh || normCh.endsWith(normEpg) || normEpg.endsWith(normCh)) && /25[1-9]/.test(normCh)) {
    return true;
  }
  // Sky Sport 251-259 generic channel promo title with no actual matchup or named event
  if (/25[1-9]/.test(normCh) && /^(?:programmazione\s+di\s+)?sky\s*(?:sport|calcio)/i.test(clean)) {
    const afterSky = clean
      .replace(/^(?:programmazione\s+di\s+)?sky\s*(?:sport(?:s)?|calcio)(?:\s*(?:calcio|hd|fhd|4k|uhd))?\s*(?:25[1-9])?\s*[:|\-–—]?\s*/i, '')
      .trim();
    if (!afterSky || NO_PROGRAMMING_EPG_RE.test(afterSky) || /^(?:programmazione|live|diretta|evento|eventi|sport)$/i.test(afterSky) || (!parseMatchTeamsOnly(afterSky) && !SPORT_PROGRAM_RE.test(afterSky))) {
      return true;
    }
  }
  return false;
}

export function isExcludedEntertainmentOrCinema(item) {
  if (!item) return true;
  const cat = String(item.category || '');
  const title = String(item.title || '');
  const isDedicatedSportTitle = SPORT_CHANNEL_RE.test(title) || /\b(rai\s*sport|raisport|sportitalia|supertennis|sky\s*sports?|sky\s*calcio|dazn|eurosport)\b/i.test(title);
  // Never exclude a dedicated sports channel (e.g. Rai Sport) just because a playlist puts it in Intrattenimento/Generalisti
  if (isDedicatedSportTitle) return false;
  // ALWAYS reject generalist TV channels by title (e.g. Rai 1/2/3, Canale 5, Italia 1, Rete 4, La7, TV8, Nove, Canale 9, 20 Mediaset, Sky Uno, Sky TG24, Lazio TV)
  if (GENERALIST_TV_CHANNEL_RE.test(title)) {
    return true;
  }
  if (GENERALIST_TV_CHANNEL_RE.test(cat)) {
    return true;
  }
  if (CINEMA_ENTERTAINMENT_RE.test(cat)) {
    return !/\b(sport|sports|calcio|dazn|eurosport)\b/i.test(cat);
  }
  if (CINEMA_ENTERTAINMENT_RE.test(title)) {
    return !/\b(sport|sports|calcio|dazn|eurosport)\b/i.test(title);
  }
  return false;
}

// Broad generalist FTA channels (Mediaset, Rai, TV8, Nove, La7, Cielo, DMAX, RSI, international FTA)
const FTA_LIVE_SPORT_CAPABLE_RE = GENERALIST_LIVE_SPORT_CAPABLE_RE;

export function isFreeToAirChannel(item) {
  if (!item || !item.streamUrl) return false;
  const title = String(item.title || '');
  const cat = String(item.category || '');
  // Exclude pure cinema/kids/news/adult channels by title or non-generalist pure-movie folder,
  // while keeping Rete 4, Italia 2, Mediaset Extra, La7, Nove, Cielo, DMAX eligible for live sport detection!
  if (PURE_NON_SPORT_CHANNEL_RE.test(title)) return false;
  if (PURE_NON_SPORT_CHANNEL_RE.test(cat) && !FTA_LIVE_SPORT_CAPABLE_RE.test(title)) return false;
  return FTA_LIVE_SPORT_CAPABLE_RE.test(title);
}

export function isSportsChannel(item) {
  if (!item || !item.streamUrl) return false;
  if (isExcludedEntertainmentOrCinema(item)) return false;
  const title = String(item.title || '');
  const cat = String(item.category || '');
  // Reject news/24h sports talk channels from live sporting events if titled Sky Sport 24 / TG Sport
  if (/\bsky\s*sport\s*24\b/i.test(title)) return false;
  // Require either the channel TITLE itself to match a sports network/channel OR the CATEGORY to be a sports folder (and not generalist)
  if (SPORT_CHANNEL_RE.test(title)) return true;
  if (SPORT_CHANNEL_RE.test(cat) && !GENERALIST_TV_CHANNEL_RE.test(title)) return true;
  return false;
}

function isKnownTeamPairOnGeneralist(parsedTeams, rawTitle, channelTitle, epgCategory = '') {
  if (!parsedTeams) return false;
  const sportFromContext = detectSportSlug(`${rawTitle} ${epgCategory}`);
  if (sportFromContext !== 'other' && !UNSUPPORTED_LOGO_SPORTS.has(sportFromContext)) {
    return true;
  }
  const hNorm = normalizeTeamKey(parsedTeams.homeTeam);
  const aNorm = normalizeTeamKey(parsedTeams.awayTeam);
  const hStrip = stripClubAffixes(hNorm);
  const aStrip = stripClubAffixes(aNorm);
  const sportsToCheck = ['football', 'basketball', 'volleyball', 'rugby'];
  for (let i = 0; i < sportsToCheck.length; i++) {
    const sp = sportsToCheck[i];
    const aliases = TEAM_SEARCH_ALIASES_BY_SPORT[sp] || {};
    const hKnown = Boolean(aliases[hNorm] || aliases[hStrip] || CLUB_COLORS[hNorm] || CLUB_COLORS[hStrip]);
    const aKnown = Boolean(aliases[aNorm] || aliases[aStrip] || CLUB_COLORS[aNorm] || CLUB_COLORS[aStrip]);
    if (hKnown && aKnown) return true;
    if ((hKnown || aKnown) && sp === 'football' && (aliases[hNorm] || aliases[hStrip] || aliases[aNorm] || aliases[aStrip])) {
      // Allow Italian/European top club vs lesser opponent (e.g. Coppa Italia lower-league opponent!)
      return true;
    }
  }
  // Check cached API team crests too
  if (lookupCachedTeamRecord(parsedTeams.homeTeam, 'football') || lookupCachedTeamRecord(parsedTeams.awayTeam, 'football')) {
    return true;
  }
  return false;
}

export function isLiveSportProgram(epgTitle = '', epgDesc = '', isSportCategoryChannel = false, channelTitle = '', epgCategory = '') {
  const title = String(epgTitle || '').trim();
  const desc = String(epgDesc || '').trim();
  const cat = String(epgCategory || '').trim();
  if (!title || isNoProgrammingEpgTitle(title, channelTitle)) return false;
  if (PURE_NON_SPORT_CHANNEL_RE.test(title) || /\b(?:film|fiction|soap|telenovela|quiz|game\s*show|variet[aà]|talk\s*show|telegiornale)\b/i.test(title)) {
    return false;
  }
  if (NON_LIVE_OR_NON_SPORT_PROGRAM_RE.test(title)) return false;

  const parsedTeams = parseMatchTeamsOnly(title, channelTitle);
  const hasExplicitLiveMatchOrCup = Boolean(parsedTeams || LIVE_COMPETITIVE_SPORT_SESSION_RE.test(title) || STRICT_FTA_SPORT_PROGRAM_RE.test(title));

  // Block sports-news/studio magazines like "Sport Mediaset", "Speciale" unless an actual live match or tournament session is inside
  if (NEWS_MAGAZINE_SHOW_WITHOUT_MATCH_RE.test(title) && !hasExplicitLiveMatchOrCup) {
    return false;
  }

  if (isSportCategoryChannel) {
    // Dedicated sports channels: accept ALL genuine live sporting events across any sport
    // (2-team matchups, competitive non-team sessions, or named live sport programs not blocked as news/replay/talk)
    if (parsedTeams) return true;
    if (LIVE_COMPETITIVE_SPORT_SESSION_RE.test(title)) return true;
    if (SPORT_PROGRAM_RE.test(title)) return true;
    if (cat && /\b(?:sport|calcio|football|basket|volley|tennis|motori|golf|rugby|cycling)\b/i.test(cat)) return true;
    return false;
  }

  // Generalist TV channels (Mediaset, Rai, TV8, Nove, La7, Cielo, DMAX, RSI, international FTA):
  // Accept unmistakable live sport events, OR EPG tagged Sport/Calcio with non-excluded title,
  // OR known sports matchup (e.g. "Napoli - Fiorentina", "Italia - Francia", "Coppa Italia: ...")
  if (channelTitle && !FTA_LIVE_SPORT_CAPABLE_RE.test(channelTitle) && !SPORT_CHANNEL_RE.test(channelTitle)) return false;
  if (STRICT_FTA_SPORT_PROGRAM_RE.test(title)) return true;
  if (LIVE_COMPETITIVE_SPORT_SESSION_RE.test(title)) return true;
  if (cat && /\b(?:sport|calcio|football|soccer|basket|volley|tennis|motori|ciclismo|rugby)\b/i.test(cat)) return true;
  if (parsedTeams && isKnownTeamPairOnGeneralist(parsedTeams, title, channelTitle, cat)) return true;
  // Secondary guard: only check description for unmistakable Coppa Italia / Champions / MotoGP / F1 when title contains a sport word or broadcaster event prefix
  if (desc && /\b(coppa\s+italia|champions\s+league|europa\s+league|conference\s+league|sei\s+nazioni)\b/i.test(desc) && (SPORT_PROGRAM_RE.test(title) || /\bdiretta\b/i.test(title))) {
    return true;
  }
  return false;
}

export function detectSportSlug(text = '') {
  const t = String(text || '');
  if (!t.trim()) return 'other';
  // Check explicit non-football disciplines FIRST so "Serie A Basket", "Coppa del Mondo di Sci",
  // "Europei di Nuoto", etc. NEVER fall through into Football!
  if (WINTER_RE.test(t)) return 'winter';
  if (SWIMMING_RE.test(t)) return 'swimming';
  if (ATHLETICS_RE.test(t)) return 'athletics';
  if (OTHER_DISCIPLINE_RE.test(t)) return 'other';
  if (VOLLEY_RE.test(t)) return 'volleyball';
  if (BASKET_RE.test(t)) return 'basketball';
  if (GOLF_RE.test(t)) return 'golf';
  if (TENNIS_RE.test(t)) return 'tennis';
  if (RUGBY_RE.test(t)) return 'rugby';
  if (HOCKEY_RE.test(t)) return 'hockey';
  if (NFL_RE.test(t)) return 'american-football';
  if (BASEBALL_RE.test(t)) return 'baseball';
  if (HANDBALL_RE.test(t)) return 'handball';
  if (AFL_RE.test(t)) return 'afl';
  if (MOTORSPORT_RE.test(t)) return 'motorsport';
  if (COMBAT_RE.test(t)) return 'mma';
  if (CYCLING_RE.test(t)) return 'cycling';
  if (FOOTBALL_RE.test(t)) return 'football';
  return 'other';
}

export function detectSportDiscipline(item, programTitle = '') {
  if (isExcludedEntertainmentOrCinema(item)) return null;
  const combined = `${programTitle || ''} ${item?.title || ''} ${item?.category || ''}`;
  if (!SPORT_CHANNEL_RE.test(combined) && !SPORT_PROGRAM_RE.test(programTitle || '')) return null;
  const slug = detectSportSlug(combined);
  switch (slug) {
    case 'volleyball': return 'Volley';
    case 'basketball': return 'Basket';
    case 'golf': return 'Golf';
    case 'tennis': return 'Tennis';
    case 'motorsport': return 'Motori';
    case 'rugby': return 'Rugby';
    case 'hockey': return 'Hockey';
    case 'american-football': return 'NFL';
    case 'baseball': return 'Baseball';
    case 'handball': return 'Handball';
    case 'cycling': return 'Ciclismo';
    case 'mma': return 'Combat';
    case 'winter': return 'Sci';
    case 'swimming': return 'Nuoto';
    case 'athletics': return 'Atletica';
    case 'football': return 'Calcio';
    default: return 'Sport';
  }
}

export function detectBroadcaster(channelName = '', categoryName = '', programTitle = '') {
  const txt = `${channelName} ${categoryName} ${programTitle}`.toLowerCase();
  if (/\bdazn\b/.test(txt)) return 'DAZN';
  if (/\bsky\s*(?:sport|calcio)|\bnow\s*sport/.test(txt)) return 'SKY';
  if (/prime\s*video|amazon\s*prime/.test(txt)) return 'PRIME_VIDEO';
  if (/apple\s*tv|\bmls\b/.test(txt)) return 'APPLE_TV_MLS';
  if (/eurosport/.test(txt)) return 'EUROSPORT';
  if (/rai\s*sport|raisport/.test(txt)) return 'RAI_SPORT';
  if (/\b(?:canale\s*5|italia\s*[12]|italia\s*due|rete\s*4|20\s*mediaset|mediaset\s*20|mediaset\s*extra|mediaset)\b/.test(txt)) return 'MEDIASET';
  if (/\brai\s*[123]|rai\s*(?:uno|due|tre)\b/.test(txt)) return 'RAI_SPORT';
  if (/\bcomo\s*tv\b|\bcomotv\b|\bmola\s*tv\b/.test(txt)) return 'COMO_TV';
  if (/\bespn\b/.test(txt)) return 'ESPN';
  return 'OTHER';
}

export function detectCompetition(text = '', sportSlug = '') {
  if (!text) return '';
  const sport = sportSlug || detectSportSlug(text);
  const runRules = (rules) => {
    for (let i = 0; i < rules.length; i++) {
      if (rules[i][0].test(text)) return rules[i][1];
    }
    return '';
  };

  switch (sport) {
    case 'basketball':
      return runRules(BASKETBALL_COMPETITION_RULES);
    case 'volleyball':
      return runRules(VOLLEYBALL_COMPETITION_RULES);
    case 'rugby':
      return runRules(RUGBY_COMPETITION_RULES);
    case 'golf':
      return runRules(GOLF_COMPETITION_RULES);
    case 'tennis':
      return runRules(TENNIS_COMPETITION_RULES);
    case 'motorsport':
    case 'formula-1':
      return runRules(MOTORSPORT_COMPETITION_RULES);
    case 'cycling':
      return runRules(CYCLING_COMPETITION_RULES);
    case 'winter':
      return runRules(WINTER_COMPETITION_RULES);
    case 'american-football':
      return /\bnfl\b|super\s*bowl/i.test(text) ? 'NFL' : '';
    case 'hockey':
      return /\bnhl\b|stanley\s*cup/i.test(text) ? 'NHL' : '';
    case 'baseball':
      return /\bmlb\b|world\s*series/i.test(text) ? 'MLB' : '';
    case 'handball':
      return /\behf\b|handball|pallamano/i.test(text) ? 'HANDBALL' : '';
    case 'afl':
      return /\bafl\b/i.test(text) ? 'AFL' : '';
    case 'mma':
      if (/\bufc\b/i.test(text)) return 'UFC';
      if (/bellator/i.test(text)) return 'BELLATOR';
      if (/\bpfl\b/i.test(text)) return 'PFL';
      if (/oktagon/i.test(text)) return 'OKTAGON MMA';
      if (/boxe|boxing|pugilato/i.test(text)) return 'BOXING';
      return '';
    case 'football':
      return runRules(FOOTBALL_COMPETITION_RULES);
    case 'swimming':
    case 'athletics':
    case 'other':
    default:
      // NEVER run Football rules on Skiing/Swimming/Athletics/Unknown sports!
      return '';
  }
}

const LEADING_PREFIX_RE =
  /^\s*(?:diretta|live|in\s+diretta|calcio|basket|pallacanestro|volley|pallavolo|rugby|hockey|baseball|handball|pallamano|tennis|golf|sport\s*mediaset|studio\s*sport|sport|serie\s*a\s*(?:enilive|tim|unipolsai|basket|calcio|femminile)?|serie\s*a1(?:\s*tigot[aà]|\s*femminile|\s*volley)?|serie\s*b(?:kt)?|serie\s*c(?:\s*now)?|superlega(?:\s*credem\s*banca)?|lba(?:\s*serie\s*a)?|uefa\s*(?:champions\s*league|europa\s*league|conference\s*league|super\s*cup)|champions\s*league|europa\s*league|conference\s*league|club\s*world\s*cup|premier\s*league|efl\s*(?:championship|cup|trophy)|championship|la\s*liga(?:\s*ea\s*sports)?|laliga(?:\s*2)?|2\.\s*bundesliga|bundesliga|ligue\s*[12]|eredivisie|knvb\s*beker|coppa\s*italia(?:\s*frecciarossa)?|supercoppa(?:\s*italiana)?|fa\s*(?:cup|community\s*shield)|community\s*shield|carabao\s*cup|copa\s*del\s*rey|supercopa(?:\s*de)?\s*espa[nñ]a|dfb\s*pokal|dfl[\s-]*supercup|coupe\s*de\s*france|coupe\s*de\s*la\s*ligue|troph[eé]e\s*des\s*champions|ta[cç]a\s*da\s*liga|ta[cç]a\s*de\s*portugal|superta[cç]a|allianz\s*cup|scottish\s*(?:league\s*cup|cup|challenge\s*cup)|croky\s*cup|[oö]fb[\s-]*cup|swiss\s*cup|puchar\s*polski|polish\s*cup|dbu\s*pokalen|danish\s*cup|nm\s*cupen|norwegian\s*cup|svenska\s*cupen|swedish\s*cup|greek\s*cup|turkish\s*cup|t[uü]rkiye\s*kupas[iı]|czech\s*cup|mol\s*cup|croatian\s*cup|serbian\s*cup|romanian\s*cup|cupa\s*rom[aâ]niei|hungarian\s*cup|magyar\s*kupa|ukrainian\s*cup|copa\s*do\s*brasil|copa\s*argentina|copa\s*de\s*la\s*liga|copa\s*mx|leagues\s*cup|us\s*open\s*cup|canadian\s*championship|j[\s.-]?league\s*cup|levain\s*cup|emperor['’]?s?\s*cup|korea\s*cup|saudi\s*king['’]?s?\s*cup|australia\s*cup|nba|wnba|eurolega|euroleague|eurocup|liga\s*endesa|acb|cev\s*champions\s*league|vnl|plusliga|sei\s*nazioni|six\s*nations|urc|top\s*14|nhl|nfl|mlb|dazn(?:\s*\d+)?|sky\s*sport(?:\s*(?:uno|calcio|arena|max|action|nba|tennis|f1|motogp|golf|24|25[1-9]))?|sky\s*calcio(?:\s*\d+)?|prime\s*video(?:\s*sport)?|eurosport(?:\s*\d+)?|rai\s*sport(?:\s*\+?\s*hd)?|canale\s*5|italia\s*1|20\s*mediaset|mediaset)\s*(?:[:|]|[-–—]\s+)/i;

const TRAILING_COMP_SUFFIX_RE =
  /\s*(?:[,|·•\-–—]\s*|\s+)(?:serie\s*a\s*(?:enilive|tim|unipolsai|basket|calcio|femminile)?|serie\s*a1(?:\s*tigot[aà]|\s*femminile|\s*volley)?|serie\s*b(?:kt)?|serie\s*c(?:\s*now)?|superlega(?:\s*credem\s*banca)?|lba(?:\s*serie\s*a)?|uefa\s*(?:champions\s*league|europa\s*league|conference\s*league|super\s*cup)|champions\s*league|europa\s*league|conference\s*league|premier\s*league|efl\s*(?:championship|cup|trophy)|championship|la\s*liga(?:\s*ea\s*sports)?|laliga(?:\s*2)?|2\.\s*bundesliga|bundesliga|ligue\s*[12]|eredivisie|knvb\s*beker|pro\s*league|coppa\s*italia(?:\s*frecciarossa)?|supercoppa(?:\s*italiana)?|fa\s*cup|carabao\s*cup|copa\s*del\s*rey|dfb\s*pokal|coupe\s*de\s*france|coupe\s*de\s*la\s*ligue|ta[cç]a\s*da\s*liga|ta[cç]a\s*de\s*portugal|scottish\s*(?:league\s*cup|cup)|croky\s*cup|[oö]fb[\s-]*cup|swiss\s*cup|svenska\s*cupen|copa\s*do\s*brasil|copa\s*argentina|leagues\s*cup|us\s*open\s*cup|nba|wnba|eurolega|euroleague|eurocup|liga\s*endesa|acb|cev\s*champions\s*league|vnl|sei\s*nazioni|six\s*nations|urc|top\s*14|nhl|nfl|mlb|mls|diretta|live|hd|4k|fhd|uhd|replica|differita|giornata\s*\d+|\d+[ª°]?\s*giornata)\s*$/i;

function cleanMatchTeamToken(raw) {
  let out = String(raw || '').trim();
  for (let i = 0; i < 3; i++) {
    const next = out.replace(LEADING_PREFIX_RE, '').replace(TRAILING_COMP_SUFFIX_RE, '').trim();
    if (next === out) break;
    out = next;
  }
  return out
    .replace(/\s*\((?:diretta|live|hd|4k|fhd|uhd|it|ita|eng|es|fr|de)\)\s*/gi, ' ')
    .replace(/\s*\b(?:diretta|live|hd|4k|fhd|uhd)\b\s*$/i, '')
    .replace(/\s+/g, ' ')
    .trim();
}

// Reject any hyphenated left/right segment that is a sport, competition, broadcaster, show, session, or episode (NEVER a team!)
const NON_TEAM_SIDE_RE =
  /\b(memory|memorie|amarcord|archivio|leggend[ae]|eroi|dribbling|domenica\s*sportiva|novantesimo|pressing|diretta|live|studio|prepartita|postpartita|pre[\s-]*partita|post[\s-]*partita|speciale|rubrica|canale|sport|sports|calcio|football|soccer|basket|basketball|pallacanestro|volley|volleyball|pallavolo|rugby|hockey|baseball|handball|pallamano|tennis|golf|ciclismo|cycling|motogp|moto\s*[23e]|formula\s*[123e]|\bf1\b|superbike|\bsbk\b|rally|\bwrc\b|indycar|nascar|motori|sci|ski|skiing|slalom|gigante|discesa|biathlon|snowboard|pattinaggio|curling|nuoto|tuffi|atletica|scherma|ginnastica|canottaggio|vela|boxe|pugilato|\bufc\b|\bmma\b|wrestling|\bwwe\b|snooker|darts|padel|olimpiadi|olympics|tg\s*sport|\btg\b|news|notiziario|rassegna|giornata|turno|round|week|day\s*\d+|gara\s*\d*|qualifiche|prove\s*libere|sprint|warm\s*up|tappa|cronometro|quarti|semifinale|finale|playoff|playout|edizione|puntata|episodio|stagione|\bep\.?\s*\d+|\bs\d+e\d+|parte\s*\d+|anteprima|sintesi|highlights|replica|repliche|replay|differita|conferenza|intervista|storia|storie|racconti|documentario|docufilm|magazine|paddock|show|bordocam|calciomercato|mercato|pagelle|classifica|originale|cerimonia|serie\s*[abc]\d?|champions|championship|europa\s*league|conference|premier\s*league|bundesliga|laliga|la\s*liga|ligue\s*[12]|eredivisie|coppa|supercoppa|mondiali|europei|gran\s*premio|\bgp\b|masters|open|tour|trophy|superlega|eurolega|euroleague|eurocup|giro\s*d|vuelta|\batp\b|\bwta\b|\bpga\b|\bnba\b|\bnfl\b|\bnhl\b|\bmlb\b|dazn|sky\s*sport|sky\s*calcio|sky\b|eurosport|rai\s*sport|raisport|rai\s*[123]|como\s*tv|prime\s*video|sportitalia|supertennis|mediaset|now\s*sport|canale\s*5|italia\s*1|tv\s*8|tv8|nove|la\s*7|dmax|cielo|programmazione|nessuna\s+programmazione|multiplex|simulcast|diretta\s*gol|zona\s*gol)\b/i;

// Real club names that legitimately start with an article/preposition
const ALLOWED_ARTICLE_CLUB_RE =
  /^(?:la\s+(?:spezia|coru[nñ]a|galaxy|clippers|lakers|fc|equidad|serena|paz)|le\s+(?:havre|mans|puy)|l['’]aquila|los\s+angeles|las\s+palmas|el\s+(?:che|che\s+cf|fsborg)|de\s+graafschap|il\s+ves)\b/i;

// Sentence/show openers that NEVER start a team name (e.g. "Inter - La storia", "Juve - Verso la finale", "Cash or Trash - Chi offre")
const NON_TEAM_PHRASE_START_RE =
  /^(?:il|lo|la|le|i|gli|un|uno|una|l['’]|chi|che|come|quando|dove|perch[eé]|tutto|tutti|tutte|verso|aspettando|alla|allo|agli|alle|nel|nello|nella|sul|sullo|sulla|con|per|tra|fra|senza|dopo|prima|best\s+of|road\s+to|inside|behind|focus|analisi|commento|mondo|pianeta|ora|oggi|stasera|domani|qui|ecco|cos[iì]|sfida|big\s+match|andata|ritorno)\s+/i;

const NON_TEAM_SPORT_SLUGS = new Set([
  'motorsport',
  'formula-1',
  'winter',
  'cycling',
  'golf',
  'swimming',
  'athletics',
  'tennis',
  'mma',
]);

function isPlausibleTeamSide(side) {
  if (!side || side.length < 2 || side.length > 34) return false;
  if (!/[A-Za-zÀ-ÿ]/.test(side)) return false;
  if (/^\d+(?:\s*[-/:.]\s*\d+)*$/.test(side)) return false;
  const words = side.split(/\s+/).filter(Boolean);
  if (words.length === 0 || words.length > 4) return false;
  if (NON_TEAM_SIDE_RE.test(side)) return false;
  if (!ALLOWED_ARTICLE_CLUB_RE.test(side) && NON_TEAM_PHRASE_START_RE.test(side)) return false;
  if (/[?!]/.test(side)) return false;
  return true;
}

function normalizeChannelForRejection(channelName = '') {
  return normalizeTeamKey(channelName)
    .replace(/\b(?:hd|fhd|uhd|4k|sd|it|ita|plus|tv|live|channel|canale|ch)\b/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

function parseMatchTeamsOnly(rawText = '', channelName = '') {
  let stripped = String(rawText || '')
    .replace(/\[[^\]]*\]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
  if (!stripped) return null;

  // Reject outright if the raw text is clearly a non-team sport or studio/magazine/archive show
  if (
    /\b(memory|memorie|amarcord|archivio|motogp|moto\s*[23e]|formula\s*[123e]|\bf1\b|superbike|\bsbk\b|gran\s*premio|qualifiche|prove\s*libere|sci\s*alpino|slalom|biathlon|ciclismo|giro\s*d['’]?italia|tour\s*de\s*france|vuelta|golf|pga\s*tour|nuoto|atletica|calciomercato|bordocam|highlights|sintesi|conferenza|intervista|paddock|documentario|docufilm|magazine|rubrica|notiziario|rassegna|tg\s*sport|sky\s*sport\s*24|diretta\s*gol|zona\s*gol|l['’]originale|episodio\s*\d|puntata\s*\d|stagione\s*\d)\b/i.test(
      stripped
    )
  ) {
    return null;
  }

  // Strip up to 3 leading competition/channel/sport prefixes delimited by ':', '|', or ' - '
  for (let i = 0; i < 3; i++) {
    const before = stripped;
    stripped = stripped.replace(LEADING_PREFIX_RE, '').trim();
    if (stripped === before) {
      // Also handle generic "Category: Team A - Team B" or "Category | Team A - Team B"
      const colonIdx = stripped.indexOf(':');
      if (colonIdx > 1 && colonIdx < 48) {
        const afterColon = stripped.slice(colonIdx + 1).trim();
        if (/(?:\s+(?:vs\.?|v\.?|–|—|-)\s+|[A-Za-zÀ-ÿ0-9]-[A-Za-zÀ-ÿ])/i.test(afterColon)) {
          stripped = afterColon;
          continue;
        }
      }
      const pipeIdx = stripped.indexOf('|');
      if (pipeIdx > 1 && pipeIdx < 48) {
        const afterPipe = stripped.slice(pipeIdx + 1).trim();
        if (/(?:\s+(?:vs\.?|v\.?|–|—|-)\s+|[A-Za-zÀ-ÿ0-9]-[A-Za-zÀ-ÿ])/i.test(afterPipe)) {
          stripped = afterPipe;
          continue;
        }
      }
      break;
    }
  }
  if (!stripped) return null;

  let sepMatch = stripped.match(/^([A-Za-zÀ-ÿ0-9.'&\s]{2,34}?)\s+(?:vs\.?|v\.?|–|—|-)\s+([A-Za-zÀ-ÿ0-9.'&\s]{2,34}?)(?:\s*[\(\[|·•,].*)?$/i);
  if (!sepMatch) {
    // Support compact hyphen e.g. "Napoli-Fiorentina" while protecting Saint-Germain / St-Etienne
    const compact = stripped.match(/^([A-Za-zÀ-ÿ0-9.'&\s]{3,28}?)[-–—]([A-Za-zÀ-ÿ0-9.'&\s]{3,28}?)(?:\s*[\(\[|·•,].*)?$/);
    if (compact && !/\b(?:saint|st|al|el|sub|under|u)$/i.test(compact[1].trim())) {
      sepMatch = compact;
    }
  }
  if (!sepMatch) return null;
  const home = cleanMatchTeamToken(sepMatch[1]);
  const away = cleanMatchTeamToken(sepMatch[2]);
  if (!isPlausibleTeamSide(home) || !isPlausibleTeamSide(away)) return null;
  if (home.toLowerCase() === away.toLowerCase()) return null;

  // Reject if either side matches or contains the channel name (e.g. "Memory - Rai Sport")
  const normCh = normalizeChannelForRejection(channelName);
  if (normCh.length >= 4) {
    const hNorm = normalizeTeamKey(home);
    const aNorm = normalizeTeamKey(away);
    if (hNorm === normCh || aNorm === normCh || hNorm.includes(normCh) || aNorm.includes(normCh)) {
      return null;
    }
  }
  return { homeTeam: home, awayTeam: away };
}

export function parseSportMatchFromText(programTitle = '', channelName = '', categoryName = '') {
  if (isNoProgrammingEpgTitle(programTitle, channelName)) return null;
  const titleFirst = `${programTitle} ${channelName}`;
  const combined = `${programTitle} ${channelName} ${categoryName}`;

  // Never split non-team sports (F1, MotoGP, Skiing, Cycling, Golf, Swimming, Athletics, Tennis, Combat) into 2-team club cards!
  let sportSlug = detectSportSlug(programTitle);
  if (NON_TEAM_SPORT_SLUGS.has(sportSlug)) return null;

  const teams = parseMatchTeamsOnly(programTitle, channelName) || parseMatchTeamsOnly(channelName, channelName);
  if (!teams) return null;

  const broadcaster = detectBroadcaster(channelName, categoryName, programTitle);
  if (sportSlug === 'other') {
    sportSlug = detectSportSlug(titleFirst);
  }
  if (NON_TEAM_SPORT_SLUGS.has(sportSlug)) return null;
  if (sportSlug === 'other') {
    sportSlug = detectSportSlug(combined);
  }
  if (NON_TEAM_SPORT_SLUGS.has(sportSlug)) return null;

  if (sportSlug === 'other') {
    const hNorm = normalizeTeamKey(teams.homeTeam);
    const aNorm = normalizeTeamKey(teams.awayTeam);
    const fbAliases = TEAM_SEARCH_ALIASES_BY_SPORT.football || {};
    const hStrip = stripClubAffixes(hNorm);
    const aStrip = stripClubAffixes(aNorm);
    const bAliases = TEAM_SEARCH_ALIASES_BY_SPORT.basketball || {};
    const vAliases = TEAM_SEARCH_ALIASES_BY_SPORT.volleyball || {};
    const rAliases = TEAM_SEARCH_ALIASES_BY_SPORT.rugby || {};
    if ((bAliases[hNorm] || bAliases[hStrip]) && (bAliases[aNorm] || bAliases[aStrip])) {
      sportSlug = 'basketball';
    } else if ((vAliases[hNorm] || vAliases[hStrip]) && (vAliases[aNorm] || vAliases[aStrip])) {
      sportSlug = 'volleyball';
    } else if ((rAliases[hNorm] || rAliases[hStrip]) && (rAliases[aNorm] || rAliases[aStrip])) {
      sportSlug = 'rugby';
    } else if (
      (fbAliases[hNorm] || fbAliases[hStrip] || CLUB_COLORS[hNorm] || CLUB_COLORS[hStrip]) ||
      (fbAliases[aNorm] || fbAliases[aStrip] || CLUB_COLORS[aNorm] || CLUB_COLORS[aStrip])
    ) {
      sportSlug = 'football';
    } else if (
      broadcaster === 'DAZN' ||
      broadcaster === 'SKY' ||
      broadcaster === 'COMO_TV' ||
      broadcaster === 'PRIME_VIDEO' ||
      broadcaster === 'APPLE_TV_MLS' ||
      isSportsChannel({ title: channelName, category: categoryName, streamUrl: 'x' })
    ) {
      // Validated 2-team matchup on a dedicated sports channel with no non-football sport markers -> Football
      sportSlug = 'football';
    }
  }

  const competitionLabel = detectCompetition(titleFirst, sportSlug) || detectCompetition(combined, sportSlug);
  const stageStyle =
    broadcaster === 'SKY' ||
    broadcaster === 'PRIME_VIDEO' ||
    broadcaster === 'APPLE_TV_MLS' ||
    broadcaster === 'COMO_TV' ||
    broadcaster === 'ESPN'
      ? 'network'
      : 'split';
  return {
    homeTeam: teams.homeTeam,
    awayTeam: teams.awayTeam,
    broadcaster,
    competitionLabel,
    sportSlug,
    stageStyle,
  };
}

/**
 * Strictly sport-scoped zero-latency official competition badges (ESPN CDN dark/light assets).
 * All other competitions (Serie A, Serie B, Coppa Italia, Europa/Conference, Eredivisie, Pro League,
 * LBA Basket, EuroLeague, SuperLega Volley, MotoGP, Rugby 6 Nations/URC/Top 14, etc.) are resolved
 * dynamically from TheSportsDB (`lookupleague.php` / `all_leagues.php`) with strict `strSport` checks.
 * ZERO cross-sport contamination & ZERO `api-sports.io` URLs.
 */
export function instantCompetitionBadges(competitionLabel = '', broadcaster = 'OTHER', sportSlug = '') {
  const upper = String(competitionLabel || '').toUpperCase().trim();
  const s = String(sportSlug || '').toLowerCase().trim();

  if (!upper || UNSUPPORTED_LOGO_SPORTS.has(s)) {
    return { light: '', dark: '' };
  }

  // Check cached TheSportsDB resolved league badges first
  hydrateArtworkCache();
  const cachedLeague = leagueArtworkCache.get(`${s}:${normalizeTeamKey(upper)}`);
  if (cachedLeague && (cachedLeague.light || cachedLeague.dark)) {
    return { light: cachedLeague.light || '', dark: cachedLeague.dark || '' };
  }

  // Basketball ONLY (live-verified HTTP 200 URLs)
  if (s === 'basketball') {
    if (upper.includes('WNBA')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/wnba.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/wnba.png' };
    if (upper.includes('NBA')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/nba.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/nba.png' };
    if (upper.includes('EUROLEGA') || upper.includes('EUROLEAGUE')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/7xjtuy1554397263.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/7xjtuy1554397263.png' };
    if (upper.includes('EUROCUP')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/w54nor1554757326.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/w54nor1554757326.png' };
    if (upper.includes('LBA') || upper.includes('SERIE A')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/zenfi61667129026.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/zenfi61667129026.png' };
    if (upper.includes('ACB') || upper.includes('ENDESA')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/4n3h6z1572778356.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/4n3h6z1572778356.png' };
    return { light: '', dark: '' };
  }

  // Volleyball ONLY (live-verified HTTP 200 URLs)
  if (s === 'volleyball') {
    if (upper.includes('SERIE A1')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/y0k0rw1555615564.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/y0k0rw1555615564.png' };
    if (upper.includes('CEV')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/9rc3jm1746458666.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/9rc3jm1746458666.png' };
    if (upper.includes('EURO') || upper.includes('VNL')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/osy9q41746710845.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/osy9q41746710845.png' };
    if (upper.includes('SUPERLEGA') || upper.includes('VOLLEY')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/vydgs81785498499.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/vydgs81785498499.png' };
    return { light: '', dark: '' };
  }

  // Rugby ONLY (Nations Championship intentionally empty -> falls back to channel logo, NEVER Champions League)
  if (s === 'rugby') {
    if (upper.includes('NATIONS CHAMPIONSHIP')) return { light: '', dark: '' };
    if (upper.includes('6 NAZIONI') || upper.includes('SIX NATIONS')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/7h1wr91738670253.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/7h1wr91738670253.png' };
    if (upper.includes('URC')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/o6dhfo1716481482.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/o6dhfo1716481482.png' };
    if (upper.includes('TOP 14')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/xrsqtw1452903237.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/xrsqtw1452903237.png' };
    if (upper.includes('PREMIERSHIP')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/r59qxy1755025703.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/r59qxy1755025703.png' };
    if (upper.includes('CHAMPIONS')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/kohne11716546580.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/kohne11716546580.png' };
    return { light: '', dark: '' };
  }

  // Handball ONLY
  if (s === 'handball') {
    if (upper.includes('EHF') || upper.includes('HANDBALL')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/px6tl61704207123.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/px6tl61704207123.png' };
    return { light: '', dark: '' };
  }

  // Golf ONLY (live-verified HTTP 200 URLs)
  if (s === 'golf') {
    if (upper.includes('LPGA')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/lpga.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/lpga.png' };
    if (upper.includes('LIV GOLF')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/livgolf.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500-dark/livgolf.png' };
    if (upper.includes('DP WORLD') || upper.includes('EUROPEAN TOUR')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/3cj95h1778512316.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/3cj95h1778512316.png' };
    if (upper.includes('PGA') || upper.includes('MASTERS') || upper.includes('RYDER') || upper.includes('THE OPEN')) {
      return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/pgatour.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500-dark/pgatour.png' };
    }
    return { light: '', dark: '' };
  }

  // Tennis ONLY (live-verified HTTP 200 URLs)
  if (s === 'tennis') {
    if (upper.includes('DAVIS')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/i0qscy1672325773.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/i0qscy1672325773.png' };
    if (upper.includes('WTA')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/bddhun1768230678.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/bddhun1768230678.png' };
    if (upper.includes('ATP') || upper.includes('WIMBLEDON') || upper.includes('ROLAND GARROS') || upper.includes('AUSTRALIAN OPEN') || upper.includes('US OPEN')) {
      return { light: 'https://r2.thesportsdb.com/images/media/league/badge/q7aej51769857150.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/q7aej51769857150.png' };
    }
    return { light: '', dark: '' };
  }

  // Cycling ONLY
  if (s === 'cycling') {
    return { light: 'https://r2.thesportsdb.com/images/media/league/badge/igahc11535183469.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/igahc11535183469.png' };
  }

  // American Sports & Hockey ONLY
  if (s === 'american-football') {
    return upper.includes('NFL')
      ? { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/nfl.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/nfl.png' }
      : { light: '', dark: '' };
  }
  if (s === 'hockey') {
    return upper.includes('NHL')
      ? { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/nhl.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/nhl.png' }
      : { light: '', dark: '' };
  }
  if (s === 'baseball') {
    return upper.includes('MLB')
      ? { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/mlb.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/mlb.png' }
      : { light: '', dark: '' };
  }

  // Motorsport ONLY (live-verified HTTP 200 URLs; NEVER show F1 logo for MotoGP / Superbike / Rally!)
  if (s === 'motorsport' || s === 'formula-1') {
    if (upper === 'F1' || upper.includes('FORMULA 1')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/f1.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/f1.png' };
    if (upper === 'F2' || upper.includes('FORMULA 2')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/6pfj0e1768918080.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/6pfj0e1768918080.png' };
    if (upper.includes('MOTOGP')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/gg3c201768486075.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/gg3c201768486075.png' };
    if (upper.includes('SUPERBIKE') || upper.includes('SBK')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/1adg221775893214.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/1adg221775893214.png' };
    if (upper.includes('WRC') || upper.includes('RALLY')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/xj0p1n1534589660.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/xj0p1n1534589660.png' };
    if (upper.includes('NASCAR')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/spqryk1581101437.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/spqryk1581101437.png' };
    if (upper.includes('INDYCAR')) return { light: 'https://a.espncdn.com/i/espn/teamlogos/500/indycar_series.png', dark: 'https://a.espncdn.com/i/espn/teamlogos/500/indycar_series.png' };
    if (upper.includes('DTM')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/35fmui1790517422.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/35fmui1790517422.png' };
    return { light: '', dark: '' };
  }

  // Combat ONLY (live-verified HTTP 200 URLs)
  if (s === 'mma') {
    if (upper.includes('UFC')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/ufc.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/ufc.png' };
    if (upper.includes('PFL')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/pfl.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/pfl.png' };
    if (upper.includes('BELLATOR')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/jky7bu1534579838.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/jky7bu1534579838.png' };
    if (upper.includes('OKTAGON')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/4fqdkd1759141220.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/4fqdkd1759141220.png' };
    if (upper.includes('BOXING')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/n1cbms1796722370.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/n1cbms1796722370.png' };
    return { light: '', dark: '' };
  }

  // Football ONLY (verified high-res CDN badges; modern crystal-A Serie A, Serie B, Coppa Italia)
  if (s !== 'football') return { light: '', dark: '' };

  if (upper.includes('SERIE A')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/67q3q21679951383.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/67q3q21679951383.png' };
  if (upper.includes('SERIE B')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/uf5kph1598011132.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/uf5kph1598011132.png' };
  if (upper.includes('COPPA ITALIA')) return { light: 'https://r2.thesportsdb.com/images/media/league/badge/hrm1vo1692679408.png', dark: 'https://r2.thesportsdb.com/images/media/league/badge/hrm1vo1692679408.png' };
  if (upper.includes('PREMIER')) return { light: 'https://a.espncdn.com/i/leaguelogos/soccer/500/23.png', dark: 'https://a.espncdn.com/i/leaguelogos/soccer/500-dark/23.png' };
  if (upper.includes('CHAMPIONS') && !upper.includes('CHAMPIONSHIP')) return { light: 'https://a.espncdn.com/i/leaguelogos/soccer/500/2.png', dark: 'https://a.espncdn.com/i/leaguelogos/soccer/500-dark/2.png' };
  if (upper.includes('LALIGA') && !upper.includes('LALIGA 2')) return { light: 'https://a.espncdn.com/i/leaguelogos/soccer/500/15.png', dark: 'https://a.espncdn.com/i/leaguelogos/soccer/500-dark/15.png' };
  if (upper.includes('BUNDESLIGA') && !upper.includes('2.') && !upper.includes('AUSTRIAN')) return { light: 'https://a.espncdn.com/i/leaguelogos/soccer/500/10.png', dark: 'https://a.espncdn.com/i/leaguelogos/soccer/500-dark/10.png' };
  if (upper.includes('LIGUE 1')) return { light: 'https://a.espncdn.com/i/leaguelogos/soccer/500/9.png', dark: 'https://a.espncdn.com/i/leaguelogos/soccer/500-dark/9.png' };
  if (upper.includes('MLS') || broadcaster === 'APPLE_TV_MLS') return { light: 'https://a.espncdn.com/i/leaguelogos/soccer/500/19.png', dark: 'https://a.espncdn.com/i/leaguelogos/soccer/500-dark/19.png' };

  return { light: '', dark: '' };
}

function normalizeTeamKey(raw) {
  return String(raw || '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9\s]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

function stripClubAffixes(norm) {
  return String(norm || '')
    .replace(/^(?:ac|as|fc|ss|ssc|us|sc|cf|uc|acf|ud|rcd|cd|ca|sd|rc|fk|sk|nk|sv|vfl|vfb|tsg|rb|bsc|fsv|afc|kv|krc|rsc|kaa|kvc|fcv|ksv|bc|bk|kk|vc|hc)\s+/i, '')
    .replace(/\s+(?:fc|cf|sc|ac|bc|afc|ksv|kv|vv|sv|calcio|basket|volley|rugby|1907|1909|1919|1893|1899|1900|1904|1913|04|05|98|96)$/i, '')
    .trim();
}

function hashString(str) {
  let h = 0;
  for (let i = 0; i < str.length; i++) h = (h * 31 + str.charCodeAt(i)) | 0;
  return Math.abs(h);
}

export function resolveTeamColors(teamName) {
  const norm = normalizeTeamKey(teamName);
  if (CLUB_COLORS[norm]) return CLUB_COLORS[norm];
  const stripped = stripClubAffixes(norm);
  if (CLUB_COLORS[stripped]) return CLUB_COLORS[stripped];
  const cached = lookupCachedTeamRecord(teamName);
  if (cached && cached.primaryColor) {
    return [cached.primaryColor, cached.secondaryColor || '#121520'];
  }
  return FALLBACK_TEAM_PALETTE[hashString(norm || 'sport') % FALLBACK_TEAM_PALETTE.length];
}

function hexToRgb(hex) {
  const clean = String(hex || '#15458C').replace('#', '');
  const n = parseInt(clean.length === 3 ? clean.split('').map((c) => c + c).join('') : clean, 16);
  return [(n >> 16) & 255, (n >> 8) & 255, n & 255];
}

export function hexLuminance(hex) {
  const [r, g, b] = hexToRgb(hex).map((v) => {
    const s = v / 255;
    return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
  });
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

export function isDarkHexColor(hex) {
  return hexLuminance(hex) < 0.28;
}

export function isKnownDarkCrestTeam(teamName = '') {
  return DARK_MONOCHROME_CREST_RE.test(normalizeTeamKey(teamName));
}

function colorDistance(hexA, hexB) {
  const [r1, g1, b1] = hexToRgb(hexA);
  const [r2, g2, b2] = hexToRgb(hexB);
  return Math.hypot(r1 - r2, g1 - g2, b1 - b2);
}

export function pickContrastingClubColors(homeName, awayName) {
  const [homePrimary] = resolveTeamColors(homeName);
  const [awayPrimary, awaySecondary] = resolveTeamColors(awayName);
  const awayBg = colorDistance(homePrimary, awayPrimary) < 88 ? awaySecondary : awayPrimary;
  return { homeBg: homePrimary, awayBg };
}

export function buildTeamMonogram(teamName) {
  const cleaned = String(teamName || '').trim().replace(/[^A-Za-zÀ-ÿ0-9\s]/g, '');
  const words = cleaned.split(/\s+/).filter(Boolean);
  if (words.length === 0) return 'VS';
  if (words.length === 1) return words[0].slice(0, 3).toUpperCase();
  const skip = new Set(['fc', 'ac', 'as', 'ss', 'ssc', 'us', 'cd', 'cf', 'rb', 'sc', 'kv', 'krc', 'rsc']);
  const significant = words.filter((w) => !skip.has(w.toLowerCase()));
  const list = significant.length ? significant : words;
  if (list.length === 1) return list[0].slice(0, 3).toUpperCase();
  return (list[0].slice(0, 1) + list[1].slice(0, 2)).toUpperCase();
}

export function currentSportSeasonLabel() {
  const now = new Date();
  const y = now.getFullYear();
  const m = now.getMonth();
  const start = m >= 6 ? y : y - 1;
  return `${start}-${start + 1}`;
}

function extractSignificantTeamTokens(teamName) {
  const stop = new Set([
    'club', 'city', 'united', 'real', 'sport', 'calcio', 'athletic', 'atletico',
    'fc', 'ac', 'as', 'ss', 'ssc', 'sc', 'us', 'cf', 'cd', 'rb', 'afc', 'de', 'la', 'el', 'the',
  ]);
  const tokens = normalizeTeamKey(teamName)
    .split(' ')
    .filter((w) => w.length >= 3 && !stop.has(w));
  return tokens.length > 0 ? tokens : normalizeTeamKey(teamName).split(' ').filter((w) => w.length >= 3);
}

// ── Strict Team Scoring & Caching (Zero Random Logos) ───────────────────────
function isYouthOrReserveOrWomen(rawName) {
  return /\b(u\d{2}|under\s*\d{2}|women|femminile|femenino|frauen|ladies|primavera|reserves?|ii|iii|\bb\b)\b/i.test(String(rawName || ''));
}

function scoreTeamCandidate(queryRaw, candidateRaw) {
  const qNorm = normalizeTeamKey(queryRaw);
  const cNorm = normalizeTeamKey(candidateRaw);
  if (!qNorm || !cNorm) return 0;

  const queryWantsYouthOrWomen = isYouthOrReserveOrWomen(queryRaw);
  if (!queryWantsYouthOrWomen && isYouthOrReserveOrWomen(candidateRaw)) {
    return 0;
  }

  if (qNorm === cNorm) return 120;
  const qStrip = stripClubAffixes(qNorm);
  const cStrip = stripClubAffixes(cNorm);
  // Protect Milan vs Inter Milan cross-matching
  if ((qStrip === 'milan' && cNorm.includes('inter')) || (cStrip === 'milan' && qNorm.includes('inter'))) {
    return 0;
  }
  if (qStrip && cStrip && qStrip === cStrip) return 112;

  // Whole-word containment (prevents "inter" matching "internacional" or "milan" matching "inter milan" loosely)
  const qWords = qStrip.split(' ').filter((w) => w.length >= 2);
  const cWords = cStrip.split(' ').filter((w) => w.length >= 2);
  if (qWords.length > 0 && cWords.length > 0) {
    const allQInC = qWords.every((w) => cWords.includes(w));
    const allCInQ = cWords.every((w) => qWords.includes(w));
    if (allQInC && allCInQ) return 108;
    if (allQInC && qStrip.length >= 4 && !GENERIC_AMBIGUOUS_TOKENS.has(qStrip)) {
      return cWords.length === qWords.length + 1 ? 96 : 90;
    }
    if (allCInQ && cStrip.length >= 4 && !GENERIC_AMBIGUOUS_TOKENS.has(cStrip)) {
      return qWords.length === cWords.length + 1 ? 94 : 88;
    }
  }
  return 0;
}

function storeTeamRecord(sportSlug, names, record) {
  hydrateArtworkCache();
  if (!record || !record.logo || !sportSlug || !TEAM_SPORT_SLUGS.has(sportSlug)) return;
  const s = sportSlug;
  const entry = {
    logo: record.logo,
    leagueLogo: record.leagueLogo || '',
    leagueDarkLogo: record.leagueDarkLogo || '',
    leagueName: record.leagueName || '',
    leagueId: record.leagueId || '',
    primaryColor: record.primaryColor || '',
    secondaryColor: record.secondaryColor || '',
    displayName: record.displayName || names[0] || '',
    ts: Date.now(),
  };

  for (let i = 0; i < names.length; i++) {
    const raw = names[i];
    if (!raw || isYouthOrReserveOrWomen(raw)) continue;
    const norm = normalizeTeamKey(raw);
    if (norm.length >= 2 && !GENERIC_AMBIGUOUS_TOKENS.has(norm)) {
      teamArtworkCache.set(`${s}:${norm}`, entry);
      const stripped = stripClubAffixes(norm);
      if (stripped.length >= 3 && !GENERIC_AMBIGUOUS_TOKENS.has(stripped)) {
        teamArtworkCache.set(`${s}:${stripped}`, entry);
      }
    }
  }
  schedulePersistArtworkCache();
}

function lookupCachedTeamRecord(teamName = '', sportSlug = '') {
  hydrateArtworkCache();
  if (!sportSlug || !TEAM_SPORT_SLUGS.has(sportSlug)) return null;
  const norm = normalizeTeamKey(teamName);
  if (!norm) return null;
  const stripped = stripClubAffixes(norm);
  const aliases = getSportTeamAliases(sportSlug, norm, stripped);
  const candidateKeys = [
    norm,
    stripped,
    ...aliases.map(normalizeTeamKey),
    ...aliases.map((a) => stripClubAffixes(normalizeTeamKey(a))),
  ].filter((k) => k && k.length >= 2);

  // Strictly scoped to THAT exact sport — NEVER cross-lookup another sport's crest!
  for (let i = 0; i < candidateKeys.length; i++) {
    const hit = teamArtworkCache.get(`${sportSlug}:${candidateKeys[i]}`);
    if (hit && hit.logo) return hit;
  }
  return null;
}

export function lookupCachedTeamCrest(teamName = '', sportSlug = '') {
  const rec = lookupCachedTeamRecord(teamName, sportSlug);
  return rec ? rec.logo : '';
}

// ── EPG & Channel Matching ──────────────────────────────────────────────────
export function matchEventToChannel(event, candidateChannels, epgMap = null) {
  if (!event || !Array.isArray(candidateChannels) || candidateChannels.length === 0) return null;
  const homeTokens = extractSignificantTeamTokens(event.homeTeam);
  const awayTokens = extractSignificantTeamTokens(event.awayTeam);
  if (homeTokens.length === 0 && awayTokens.length === 0) return null;
  const leagueNorm = normalizeTeamKey(event.leagueName || event.competitionLabel || '');
  const eventSport = event.sportSlug || 'football';

  let bestChannel = null;
  let bestScore = 0;

  for (let i = 0; i < candidateChannels.length; i++) {
    const ch = candidateChannels[i];
    if (!ch || !ch.streamUrl) continue;
    const isSportCh = isSportsChannel(ch);
    const isGeneralistCh = !isSportCh && isFreeToAirChannel(ch);
    if (!isSportCh && !isGeneralistCh) continue;

    const epg = epgMap ? epgMap.get(ch.id) : null;
    const hasLiveEpg = Boolean(epg && epg.nowTitle && epg.isLive === true && !isNoProgrammingEpgTitle(epg.nowTitle, ch.title));
    // Generalist channels ONLY match when they have live EPG verifying the broadcast!
    if (isGeneralistCh && !hasLiveEpg) continue;

    // Verify sport compatibility so a Football event NEVER attaches to a Basket/Volley/Ski/Tennis channel!
    const channelSport = isSportCh
      ? detectSportSlug(`${hasLiveEpg ? epg.nowTitle : ''} ${ch.title} ${ch.category}`)
      : detectSportSlug(hasLiveEpg ? epg.nowTitle : '');
    if (channelSport !== 'other' && channelSport !== eventSport) continue;

    const epgHay = hasLiveEpg ? normalizeTeamKey(epg.nowTitle) : '';
    const chHay = normalizeTeamKey(`${ch.title} ${ch.category}`);
    let score = 0;

    if (hasLiveEpg && epgHay) {
      const epgHome = homeTokens.some((t) => epgHay.includes(t));
      const epgAway = awayTokens.some((t) => epgHay.includes(t));
      if (epgHome && epgAway && isLiveSportProgram(epg.nowTitle, epg.description, isSportCh, ch.title, epg.category)) {
        score += 240;
      } else if ((epgHome || epgAway) && leagueNorm && epgHay.includes(leagueNorm) && isLiveSportProgram(epg.nowTitle, epg.description, isSportCh, ch.title, epg.category)) {
        score += 130;
      }
    }

    const chHome = homeTokens.some((t) => chHay.includes(t));
    const chAway = awayTokens.some((t) => chHay.includes(t));
    if (chHome && chAway && isSportCh) {
      score += 180;
    }

    if (score > bestScore) {
      bestScore = score;
      bestChannel = ch;
    }
  }

  return bestScore >= 130 ? bestChannel : null;
}

export function findMatchingApiSportsEvent(homeTeam, awayTeam, apiEvents = [], sportSlug = '') {
  if (!homeTeam || !awayTeam || !Array.isArray(apiEvents) || apiEvents.length === 0) return null;
  if (sportSlug && !TEAM_SPORT_SLUGS.has(sportSlug)) return null;
  const hTokens = extractSignificantTeamTokens(homeTeam);
  const aTokens = extractSignificantTeamTokens(awayTeam);
  if (hTokens.length === 0 || aTokens.length === 0) return null;

  for (let i = 0; i < apiEvents.length; i++) {
    const ev = apiEvents[i];
    if (sportSlug && ev.sportSlug && ev.sportSlug !== sportSlug) continue;
    const eh = normalizeTeamKey(ev.homeTeam);
    const ea = normalizeTeamKey(ev.awayTeam);
    const directHit = hTokens.some((t) => eh.includes(t)) && aTokens.some((t) => ea.includes(t));
    const swappedHit = hTokens.some((t) => ea.includes(t)) && aTokens.some((t) => eh.includes(t));
    if (directHit || swappedHit) return ev;
  }
  return null;
}

// ── TheSportsDB API v1 Fetch & Strict Sport-Scoping Helpers ─────────────────
let tsdbCooldownUntil = 0;
let tsdbInFlightCount = 0;
const tsdbQueue = [];

function getTheSportsDbBaseUrl() {
  const key = encodeURIComponent(getTheSportsDbKey() || DEFAULT_THESPORTSDB_KEY);
  return `https://www.thesportsdb.com/api/v1/json/${key}`;
}

export function matchesExpectedTheSportsDbSport(rawStrSport = '', expectedSportSlug = '') {
  const sp = String(rawStrSport || '').trim().toLowerCase();
  const expected = String(expectedSportSlug || '').trim().toLowerCase();
  if (!sp || !expected) return false;
  switch (expected) {
    case 'football':
      return sp === 'soccer' || sp === 'football';
    case 'basketball':
      return sp === 'basketball';
    case 'volleyball':
      return sp === 'volleyball';
    case 'rugby':
      return sp === 'rugby' || sp.includes('rugby');
    case 'hockey':
      return sp === 'ice hockey' || sp === 'hockey';
    case 'american-football':
      return sp === 'american football';
    case 'baseball':
      return sp === 'baseball';
    case 'handball':
      return sp === 'handball';
    case 'afl':
      return sp === 'australian football' || sp === 'afl';
    case 'motorsport':
    case 'formula-1':
      return sp === 'motorsport';
    case 'tennis':
      return sp === 'tennis';
    case 'golf':
      return sp === 'golf';
    case 'mma':
      return sp === 'fighting' || sp === 'mma' || sp === 'boxing';
    case 'cycling':
      return sp === 'cycling';
    default:
      return false;
  }
}

function theSportsDbSportQueryParam(sportSlug) {
  switch (sportSlug) {
    case 'football': return 'Soccer';
    case 'basketball': return 'Basketball';
    case 'volleyball': return 'Volleyball';
    case 'rugby': return 'Rugby';
    case 'hockey': return 'Ice Hockey';
    case 'american-football': return 'American Football';
    case 'baseball': return 'Baseball';
    case 'handball': return 'Handball';
    case 'motorsport': return 'Motorsport';
    case 'tennis': return 'Tennis';
    case 'golf': return 'Golf';
    case 'mma': return 'Fighting';
    default: return '';
  }
}

function enqueueTheSportsDbTask(fn) {
  return new Promise((resolve, reject) => {
    const run = async () => {
      tsdbInFlightCount++;
      try {
        resolve(await fn());
      } catch (e) {
        reject(e);
      } finally {
        tsdbInFlightCount--;
        if (tsdbQueue.length > 0 && tsdbInFlightCount < 3) {
          const next = tsdbQueue.shift();
          next();
        }
      }
    };
    if (tsdbInFlightCount < 3) {
      run();
    } else {
      tsdbQueue.push(run);
    }
  });
}

async function fetchTheSportsDbJson(relativePath) {
  if (Date.now() < tsdbCooldownUntil) return null;
  return enqueueTheSportsDbTask(async () => {
    if (Date.now() < tsdbCooldownUntil) return null;
    const resp = await fetch(`${getTheSportsDbBaseUrl()}/${relativePath}`);
    if (resp.status === 429) {
      tsdbCooldownUntil = Date.now() + 25_000;
      return null;
    }
    if (!resp.ok) return null;
    return await resp.json();
  });
}

function formatTimeHHMM(isoOrTimestamp) {
  try {
    if (typeof isoOrTimestamp === 'string' && /^\d{2}:\d{2}(:\d{2})?$/.test(isoOrTimestamp.trim())) {
      return isoOrTimestamp.trim().slice(0, 5);
    }
    const d = typeof isoOrTimestamp === 'number' ? new Date(isoOrTimestamp * 1000) : new Date(isoOrTimestamp);
    if (Number.isNaN(d.getTime())) return '';
    return d.toLocaleTimeString('it-IT', { hour: '2-digit', minute: '2-digit' });
  } catch {
    return '';
  }
}

function formatTodayIsoLocal() {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  const d = String(now.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

function extractTheSportsDbTeamBadge(teamObj) {
  if (!teamObj || typeof teamObj !== 'object') return '';
  const candidates = [teamObj.strBadge, teamObj.strTeamBadge, teamObj.strLogo];
  for (let i = 0; i < candidates.length; i++) {
    const u = String(candidates[i] || '').trim();
    if (u.startsWith('http://') || u.startsWith('https://')) return u;
  }
  return '';
}

function extractTheSportsDbAlternates(teamObj) {
  const names = [];
  if (teamObj.strTeam) names.push(String(teamObj.strTeam).trim());
  if (teamObj.strTeamShort && String(teamObj.strTeamShort).trim().length >= 3) {
    names.push(String(teamObj.strTeamShort).trim());
  }
  if (teamObj.strTeamAlternate) {
    String(teamObj.strTeamAlternate)
      .split(/[,;/]/)
      .map((s) => s.trim())
      .filter((s) => s.length >= 2)
      .forEach((s) => names.push(s));
  }
  return Array.from(new Set(names));
}

function normalizeTheSportsDbHexColor(raw) {
  const clean = String(raw || '').trim();
  if (/^#[0-9a-f]{6}$/i.test(clean)) return clean;
  if (/^[0-9a-f]{6}$/i.test(clean)) return `#${clean}`;
  return '';
}

/**
 * Parses a TheSportsDB `teams` array (`search_all_teams.php` or `searchteams.php`)
 * strictly scoped to `expectedSportSlug`, indexing every valid club crest (`strBadge`),
 * alternate name (`strTeamAlternate`), club colors, and league ID.
 */
export function parseTheSportsDbTeamsList(teams, expectedSportSlug, fallbackLeagueLogo = '', fallbackLeagueName = '') {
  if (!Array.isArray(teams) || !TEAM_SPORT_SLUGS.has(expectedSportSlug)) return 0;
  let count = 0;
  for (let i = 0; i < teams.length; i++) {
    const t = teams[i];
    if (!t || !t.strTeam) continue;
    if (!matchesExpectedTheSportsDbSport(t.strSport, expectedSportSlug)) continue;
    if (isYouthOrReserveOrWomen(t.strTeam)) continue;
    const logo = extractTheSportsDbTeamBadge(t);
    if (!logo) continue;
    const names = extractTheSportsDbAlternates(t);
    storeTeamRecord(expectedSportSlug, names, {
      logo,
      leagueLogo: fallbackLeagueLogo || '',
      leagueName: fallbackLeagueName || String(t.strLeague || '').trim(),
      leagueId: String(t.idLeague || '').trim(),
      primaryColor: normalizeTheSportsDbHexColor(t.strColour1),
      secondaryColor: normalizeTheSportsDbHexColor(t.strColour2),
      displayName: String(t.strTeam).trim(),
    });
    count++;
  }
  return count;
}

/**
 * Normalizes a TheSportsDB `eventsday.php` event strictly scoped to its sport.
 */
export function normalizeTheSportsDbEvent(ev, sportSlug, sportDisplay) {
  if (!ev || !ev.strHomeTeam || !ev.strAwayTeam) return null;
  if (ev.strSport && !matchesExpectedTheSportsDbSport(ev.strSport, sportSlug)) return null;

  const statusRaw = String(ev.strStatus || '').trim().toUpperCase();
  const finishedSet = new Set(['FT', 'AET', 'PEN', 'AOT', 'MATCH FINISHED', 'FINISHED', 'POSTPONED', 'CANCELLED', 'CANC']);
  const isFinished = finishedSet.has(statusRaw);
  const liveSet = new Set(['1H', '2H', 'HT', 'ET', 'LIVE', 'IN PLAY', 'Q1', 'Q2', 'Q3', 'Q4', 'OT', 'S1', 'S2', 'S3', 'S4', 'S5', 'P1', 'P2', 'P3']);
  const isLive = !isFinished && (liveSet.has(statusRaw) || /^\d{1,3}'$/.test(statusRaw));

  const homeName = String(ev.strHomeTeam).trim();
  const awayName = String(ev.strAwayTeam).trim();
  const homeLogo = String(ev.strHomeTeamBadge || '').trim().startsWith('http') ? String(ev.strHomeTeamBadge).trim() : '';
  const awayLogo = String(ev.strAwayTeamBadge || '').trim().startsWith('http') ? String(ev.strAwayTeamBadge).trim() : '';
  const leagueName = String(ev.strLeague || sportDisplay).trim();
  const leagueId = String(ev.idLeague || '').trim();
  const leagueLogo = String(ev.strLeagueBadge || '').trim().startsWith('http') ? String(ev.strLeagueBadge).trim() : '';
  const kickoffTime = formatTimeHHMM(ev.strTimestamp || ev.strTime || '');

  const hasScore =
    ev.intHomeScore !== null && ev.intHomeScore !== undefined && String(ev.intHomeScore).trim() !== '' &&
    ev.intAwayScore !== null && ev.intAwayScore !== undefined && String(ev.intAwayScore).trim() !== '';

  const dirList = THESPORTSDB_LEAGUE_DIRECTORY[sportSlug] || [];
  const dirEntry = dirList.find((d) => (leagueId && d.id === leagueId) || normalizeTeamKey(d.leagueName) === normalizeTeamKey(leagueName));
  const priority = (isLive ? 500 : isFinished ? 0 : 120) + (dirEntry?.priority || 20);
  const isSkyHint = leagueId === '4480' || leagueId === '4328' || leagueId === '4331' || leagueId === '4387';

  return {
    id: `tsdb_${sportSlug}_${ev.idEvent || `${homeName}_${awayName}`}`,
    source: 'thesportsdb',
    sport: sportDisplay,
    sportSlug,
    leagueId,
    leagueName,
    competitionLabel: (dirEntry?.label || leagueName).toUpperCase(),
    leagueCountry: String(ev.strCountry || ''),
    leagueLogo,
    homeTeam: homeName,
    awayTeam: awayName,
    homeLogo,
    awayLogo,
    isLive,
    isFinished,
    statusLabel: isLive ? (statusRaw || 'LIVE') : (kickoffTime || 'OGGI'),
    kickoffTime,
    scoreText: hasScore && (isLive || isFinished) ? `${ev.intHomeScore} - ${ev.intAwayScore}` : '',
    progress: isLive ? 0.52 : isFinished ? 1 : 0,
    stageStyle: isSkyHint || sportSlug !== 'football' ? 'network' : 'split',
    broadcasterHint: isSkyHint ? 'SKY' : leagueId === '4332' ? 'DAZN' : 'OTHER',
    priority,
  };
}

function indexTeamCrestsFromEvents(events = []) {
  for (let i = 0; i < events.length; i++) {
    const ev = events[i];
    if (!ev) continue;
    const sport = ev.sportSlug || 'football';
    if (ev.homeTeam && ev.homeLogo) {
      storeTeamRecord(sport, [ev.homeTeam], {
        logo: ev.homeLogo,
        leagueLogo: ev.leagueLogo || '',
        leagueName: ev.leagueName || '',
        leagueId: ev.leagueId || '',
        displayName: ev.homeTeam,
      });
    }
    if (ev.awayTeam && ev.awayLogo) {
      storeTeamRecord(sport, [ev.awayTeam], {
        logo: ev.awayLogo,
        leagueLogo: ev.leagueLogo || '',
        leagueName: ev.leagueName || '',
        leagueId: ev.leagueId || '',
        displayName: ev.awayTeam,
      });
    }
    if (ev.leagueName && ev.leagueLogo) {
      const lk = `${sport}:${normalizeTeamKey(ev.leagueName)}`;
      if (!leagueArtworkCache.has(lk)) {
        leagueArtworkCache.set(lk, { light: ev.leagueLogo, dark: '', name: ev.leagueName, ts: Date.now() });
      }
      if (ev.competitionLabel) {
        const ck = `${sport}:${normalizeTeamKey(ev.competitionLabel)}`;
        if (!leagueArtworkCache.has(ck)) {
          leagueArtworkCache.set(ck, { light: ev.leagueLogo, dark: '', name: ev.leagueName, ts: Date.now() });
        }
      }
    }
  }
}

// ── TheSportsDB League Badge & Roster Loaders (Strictly Sport-Scoped) ───────
async function ensureTheSportsDbAllLeaguesLoaded() {
  if (Array.isArray(allTheSportsDbLeaguesCache)) return allTheSportsDbLeaguesCache;
  if (inFlightAllTheSportsDbLeagues) return await inFlightAllTheSportsDbLeagues;

  inFlightAllTheSportsDbLeagues = (async () => {
    try {
      const json = await fetchTheSportsDbJson('all_leagues.php').catch(() => null);
      const list = Array.isArray(json?.leagues) ? json.leagues : [];
      if (list.length > 0) {
        allTheSportsDbLeaguesCache = list;
      }
      return allTheSportsDbLeaguesCache || [];
    } finally {
      inFlightAllTheSportsDbLeagues = null;
    }
  })();

  return await inFlightAllTheSportsDbLeagues;
}

async function lookupTheSportsDbLeagueBadgeById(idLeague, expectedSportSlug) {
  const id = String(idLeague || '').trim();
  if (!id) return null;
  const cacheKey = `${expectedSportSlug}:${id}`;
  if (theSportsDbLeagueByIdCache.has(cacheKey)) return theSportsDbLeagueByIdCache.get(cacheKey);
  if (inFlightTheSportsDbLeagueById.has(cacheKey)) return await inFlightTheSportsDbLeagueById.get(cacheKey);

  const p = (async () => {
    try {
      const json = await fetchTheSportsDbJson(`lookupleague.php?id=${encodeURIComponent(id)}`).catch(() => null);
      const lg = Array.isArray(json?.leagues) ? json.leagues[0] : null;
      if (!lg) return null;
      if (expectedSportSlug && lg.strSport && !matchesExpectedTheSportsDbSport(lg.strSport, expectedSportSlug)) {
        return null;
      }
      const badge = [lg.strBadge, lg.strLogo]
        .map((u) => String(u || '').trim())
        .find((u) => u.startsWith('http://') || u.startsWith('https://')) || '';
      if (!badge) return null;
      const entry = {
        light: badge,
        dark: '',
        name: String(lg.strLeague || '').trim(),
        id,
        ts: Date.now(),
      };
      theSportsDbLeagueByIdCache.set(cacheKey, entry);
      if (entry.name && expectedSportSlug) {
        leagueArtworkCache.set(`${expectedSportSlug}:${normalizeTeamKey(entry.name)}`, entry);
        schedulePersistArtworkCache();
      }
      return entry;
    } finally {
      inFlightTheSportsDbLeagueById.delete(cacheKey);
    }
  })();

  inFlightTheSportsDbLeagueById.set(cacheKey, p);
  return await p;
}

function inferCountryHintForCompetition(label = '', dirCountry = '') {
  if (dirCountry) return dirCountry;
  const norm = normalizeTeamKey(label);
  if (norm.includes('serie') || norm.includes('coppa italia') || norm.includes('supercoppa')) return 'Italy';
  if (norm.includes('carabao') || norm.includes('efl') || norm.includes('fa cup') || norm.includes('community shield') || norm.includes('premier league') || norm.includes('championship')) return 'England';
  if (norm.includes('laliga') || norm.includes('copa del rey') || norm.includes('supercopa espana')) return 'Spain';
  if (norm.includes('austrian') || norm.includes('ofb')) return 'Austria';
  if (norm.includes('bundesliga') || norm.includes('dfb') || norm.includes('dfl')) return 'Germany';
  if (norm.includes('ligue') || norm.includes('coupe de france') || norm.includes('coupe de la ligue') || norm.includes('trophee')) return 'France';
  if (norm.includes('eredivisie') || norm.includes('eerste') || norm.includes('knvb') || norm.includes('dutch')) return 'Netherlands';
  if (norm.includes('pro league') || norm.includes('challenger') || norm.includes('croky') || norm.includes('belgian')) return 'Belgium';
  if (norm.includes('portugal') || norm.includes('taca') || norm.includes('supertaca')) return 'Portugal';
  if (norm.includes('scottish') || norm.includes('spfl')) return 'Scotland';
  if (norm.includes('swiss')) return 'Switzerland';
  if (norm.includes('super lig') || norm.includes('turkish')) return 'Turkey';
  if (norm.includes('greek')) return 'Greece';
  if (norm.includes('ekstraklasa') || norm.includes('polish')) return 'Poland';
  if (norm.includes('danish')) return 'Denmark';
  if (norm.includes('eliteserien') || norm.includes('norwegian')) return 'Norway';
  if (norm.includes('allsvenskan') || norm.includes('swedish')) return 'Sweden';
  if (norm.includes('czech')) return 'Czech Republic';
  if (norm.includes('croatian')) return 'Croatia';
  if (norm.includes('serbian')) return 'Serbia';
  if (norm.includes('romanian')) return 'Romania';
  if (norm.includes('hungarian')) return 'Hungary';
  if (norm.includes('ukrainian')) return 'Ukraine';
  if (norm.includes('brasil')) return 'Brazil';
  if (norm.includes('argentina') || norm.includes('copa de la liga')) return 'Argentina';
  if (norm.includes('liga mx') || norm.includes('copa mx')) return 'Mexico';
  if (norm.includes('colombia')) return 'Colombia';
  if (norm.includes('chile')) return 'Chile';
  if (norm.includes('mls') || norm.includes('us open cup') || norm.includes('leagues cup')) return 'USA';
  if (norm.includes('canadian')) return 'Canada';
  if (norm.includes('j league') || norm.includes('emperor')) return 'Japan';
  if (norm.includes('korea')) return 'South Korea';
  if (norm.includes('saudi')) return 'Saudi Arabia';
  if (norm.includes('australia')) return 'Australia';
  return '';
}

function indexTheSportsDbLeaguesList(list, expectedSportSlug = '') {
  for (let i = 0; i < list.length; i++) {
    const lg = list[i];
    if (!lg || !lg.idLeague) continue;
    const badge = [lg.strBadge, lg.strLogo]
      .map((u) => String(u || '').trim())
      .find((u) => u.startsWith('http://') || u.startsWith('https://')) || '';
    if (!badge) continue;
    const sportKey = expectedSportSlug || (lg.strSport && matchesExpectedTheSportsDbSport(lg.strSport, 'football') ? 'football' : '');
    if (sportKey) {
      const idKey = `${sportKey}:${String(lg.idLeague).trim()}`;
      if (!theSportsDbLeagueByIdCache.has(idKey)) {
        theSportsDbLeagueByIdCache.set(idKey, {
          light: badge,
          dark: '',
          name: String(lg.strLeague || '').trim(),
          id: String(lg.idLeague).trim(),
          ts: Date.now(),
        });
      }
    }
  }
}

async function ensureTheSportsDbCountryLeaguesLoaded(country, sportSlug) {
  const sportParam = theSportsDbSportQueryParam(sportSlug);
  if (!country || !sportParam) return [];
  const key = `${country.toLowerCase()}:${sportSlug}`;
  if (theSportsDbCountryLeaguesCache.has(key)) return theSportsDbCountryLeaguesCache.get(key);
  if (inFlightTheSportsDbCountryLeagues.has(key)) return await inFlightTheSportsDbCountryLeagues.get(key);

  const p = (async () => {
    try {
      const json = await fetchTheSportsDbJson(
        `search_all_leagues.php?c=${encodeURIComponent(country)}&s=${encodeURIComponent(sportParam)}`
      ).catch(() => null);
      const list = Array.isArray(json?.countries) ? json.countries : (Array.isArray(json?.leagues) ? json.leagues : []);
      if (list.length > 0) {
        indexTheSportsDbLeaguesList(list, sportSlug);
        theSportsDbCountryLeaguesCache.set(key, list);
      }
      return list;
    } finally {
      inFlightTheSportsDbCountryLeagues.delete(key);
    }
  })();

  inFlightTheSportsDbCountryLeagues.set(key, p);
  return await p;
}

function resolveTheSportsDbDirectoryEntry(competitionLabel = '', sportSlug = '') {
  const upper = String(competitionLabel || '').toUpperCase().trim();
  const list = THESPORTSDB_LEAGUE_DIRECTORY[sportSlug] || [];
  if (!upper || list.length === 0) return null;
  for (let i = 0; i < list.length; i++) {
    if (upper.includes(list[i].label)) return list[i];
  }
  return null;
}

function scoreLeagueCandidate(queryRaw, candidateRaw, wantsWomen = false, wantsYouth = false) {
  const qNorm = normalizeTeamKey(queryRaw);
  const cNorm = normalizeTeamKey(candidateRaw);
  if (!qNorm || !cNorm) return 0;
  let score = 0;
  if (qNorm === cNorm) score = 120;
  else if (cNorm.includes(qNorm) && qNorm.length >= 4) score = 90;
  else if (qNorm.includes(cNorm) && cNorm.length >= 5) score = 82;
  else {
    const qWords = qNorm.split(' ').filter((w) => w.length >= 2);
    const cWords = new Set(cNorm.split(' ').filter((w) => w.length >= 2));
    if (qWords.length >= 2 && qWords.every((w) => cWords.has(w))) score = 84;
  }
  if (score > 0) {
    const isWomen = /\b(women|femmin|frauen|feminino|femenino)\b/i.test(cNorm);
    const isYouth = /\b(u19|u20|u21|youth|primavera)\b/i.test(cNorm);
    if (isWomen && !wantsWomen) score -= 55;
    if (isYouth && !wantsYouth) score -= 55;
  }
  return score;
}

async function searchLeagueViaTheSportsDb(competitionLabel, sportSlug) {
  if (!competitionLabel || competitionLabel.length < 2 || UNSUPPORTED_LOGO_SPORTS.has(sportSlug)) return null;
  const lk = `${sportSlug}:${normalizeTeamKey(competitionLabel)}`;
  if (leagueArtworkCache.has(lk)) return leagueArtworkCache.get(lk);
  if (inFlightLeagueLookups.has(lk)) return await inFlightLeagueLookups.get(lk);

  const p = (async () => {
    try {
      // 1) Fast-path curated TheSportsDB league ID
      const dirEntry = resolveTheSportsDbDirectoryEntry(competitionLabel, sportSlug);
      if (dirEntry?.id) {
        const direct = await lookupTheSportsDbLeagueBadgeById(dirEntry.id, sportSlug);
        if (direct && direct.light) {
          leagueArtworkCache.set(lk, direct);
          schedulePersistArtworkCache();
          return direct;
        }
      }

      // 2) Country-scoped search_all_leagues.php (often includes strBadge directly) + full all_leagues.php directory
      const countryHint = inferCountryHintForCompetition(competitionLabel, dirEntry?.country || '');
      const [countryLeagues, allLeagues] = await Promise.all([
        countryHint ? ensureTheSportsDbCountryLeaguesLoaded(countryHint, sportSlug) : Promise.resolve([]),
        ensureTheSportsDbAllLeaguesLoaded(),
      ]);
      const combined = [...countryLeagues, ...allLeagues];
      const targetNames = Array.from(
        new Set([dirEntry?.leagueName, ...(dirEntry?.aliases || []), competitionLabel].filter(Boolean))
      );
      const joinedTargets = targetNames.join(' ').toLowerCase();
      const wantsWomen = /\b(women|femminile|wsl|frauen)\b/.test(joinedTargets);
      const wantsYouth = /\b(primavera|youth|u19|u20|u21)\b/.test(joinedTargets);

      let bestLeagueId = '';
      let bestDirectBadge = '';
      let bestLeagueTitle = '';
      let bestScore = 0;

      for (let i = 0; i < combined.length; i++) {
        const lg = combined[i];
        if (!lg || !lg.idLeague || !matchesExpectedTheSportsDbSport(lg.strSport, sportSlug)) continue;
        const candidates = [lg.strLeague, ...(String(lg.strLeagueAlternate || '').split(/[,;/]/))]
          .map((s) => s.trim())
          .filter(Boolean);
        let sc = 0;
        for (let t = 0; t < targetNames.length; t++) {
          for (let c = 0; c < candidates.length; c++) {
            sc = Math.max(sc, scoreLeagueCandidate(targetNames[t], candidates[c], wantsWomen, wantsYouth));
          }
        }
        if (sc > bestScore) {
          bestScore = sc;
          bestLeagueId = String(lg.idLeague).trim();
          bestDirectBadge = [lg.strBadge, lg.strLogo]
            .map((u) => String(u || '').trim())
            .find((u) => u.startsWith('http://') || u.startsWith('https://')) || '';
          bestLeagueTitle = String(lg.strLeague || '').trim();
        }
      }

      if (bestDirectBadge && bestScore >= 75) {
        const directFromSearch = {
          light: bestDirectBadge,
          dark: '',
          name: bestLeagueTitle || competitionLabel,
          id: bestLeagueId,
          ts: Date.now(),
        };
        leagueArtworkCache.set(lk, directFromSearch);
        schedulePersistArtworkCache();
        return directFromSearch;
      }

      if (bestLeagueId && bestScore >= 75) {
        const lookedUp = await lookupTheSportsDbLeagueBadgeById(bestLeagueId, sportSlug);
        if (lookedUp && lookedUp.light) {
          leagueArtworkCache.set(lk, lookedUp);
          schedulePersistArtworkCache();
          return lookedUp;
        }
      }
      return null;
    } finally {
      inFlightLeagueLookups.delete(lk);
    }
  })();

  inFlightLeagueLookups.set(lk, p);
  return await p;
}

async function ensureTheSportsDbLeagueRosterLoaded(sportSlug, leagueName, leagueId = '') {
  if (!leagueName || !TEAM_SPORT_SLUGS.has(sportSlug)) return;
  const cacheKey = `${sportSlug}:${normalizeTeamKey(leagueName)}`;
  if (loadedTheSportsDbRosters.has(cacheKey)) return;
  if (inFlightTheSportsDbRosters.has(cacheKey)) return await inFlightTheSportsDbRosters.get(cacheKey);

  const p = (async () => {
    try {
      const [teamsJson, leagueBadgeInfo] = await Promise.all([
        fetchTheSportsDbJson(`search_all_teams.php?l=${encodeURIComponent(leagueName)}`).catch(() => null),
        leagueId ? lookupTheSportsDbLeagueBadgeById(leagueId, sportSlug).catch(() => null) : Promise.resolve(null),
      ]);
      const teams = Array.isArray(teamsJson?.teams) ? teamsJson.teams : [];
      if (teams.length > 0) {
        parseTheSportsDbTeamsList(
          teams,
          sportSlug,
          leagueBadgeInfo?.light || '',
          leagueBadgeInfo?.name || leagueName
        );
        loadedTheSportsDbRosters.add(cacheKey);
      }
    } catch {
      // Ignore single roster fetch failure
    } finally {
      inFlightTheSportsDbRosters.delete(cacheKey);
    }
  })();

  inFlightTheSportsDbRosters.set(cacheKey, p);
  return await p;
}

async function searchTeamViaTheSportsDb(teamName, sportSlug) {
  if (!teamName || teamName.length < 2 || !TEAM_SPORT_SLUGS.has(sportSlug)) return null;

  const norm = normalizeTeamKey(teamName);
  const stripped = stripClubAffixes(norm);
  const aliasList = getSportTeamAliases(sportSlug, norm, stripped);
  const queries = Array.from(
    new Set([teamName.trim(), ...aliasList, stripped, norm].filter((q) => q && q.length >= 2))
  ).slice(0, 3);

  for (let qi = 0; qi < queries.length; qi++) {
    const q = queries[qi];
    const json = await fetchTheSportsDbJson(`searchteams.php?t=${encodeURIComponent(q)}`).catch(() => null);
    const list = Array.isArray(json?.teams) ? json.teams : [];
    if (list.length === 0) continue;

    let best = null;
    let bestScore = 0;
    for (let i = 0; i < list.length; i++) {
      const t = list[i];
      if (!t || !t.strTeam) continue;
      // STRICT sport isolation: Soccer NEVER matches Basketball/Volleyball/Rugby/etc.!
      if (!matchesExpectedTheSportsDbSport(t.strSport, sportSlug)) continue;
      const logo = extractTheSportsDbTeamBadge(t);
      if (!logo) continue;

      const candidateNames = extractTheSportsDbAlternates(t);
      let sc = 0;
      for (let c = 0; c < candidateNames.length; c++) {
        sc = Math.max(
          sc,
          scoreTeamCandidate(teamName, candidateNames[c]),
          scoreTeamCandidate(q, candidateNames[c]),
          ...aliasList.map((a) => scoreTeamCandidate(a, candidateNames[c]))
        );
      }
      if (sc > bestScore) {
        bestScore = sc;
        best = {
          logo,
          displayName: String(t.strTeam).trim(),
          leagueLogo: '',
          leagueName: String(t.strLeague || '').trim(),
          leagueId: String(t.idLeague || '').trim(),
          primaryColor: normalizeTheSportsDbHexColor(t.strColour1),
          secondaryColor: normalizeTheSportsDbHexColor(t.strColour2),
          alternates: candidateNames,
        };
      }
    }

    if (best && bestScore >= 86) {
      if (best.leagueId) {
        const lgInfo = await lookupTheSportsDbLeagueBadgeById(best.leagueId, sportSlug).catch(() => null);
        if (lgInfo?.light) best.leagueLogo = lgInfo.light;
      }
      storeTeamRecord(sportSlug, [teamName, q, best.displayName, ...(best.alternates || [])], best);
      return best;
    }
  }
  return null;
}

async function fetchTheSportsDbDailyEvents() {
  const today = formatTodayIsoLocal();
  const sportsToQuery = [
    { slug: 'football', param: 'Soccer', display: 'Calcio' },
    { slug: 'basketball', param: 'Basketball', display: 'Basket' },
    { slug: 'volleyball', param: 'Volleyball', display: 'Volley' },
    { slug: 'rugby', param: 'Rugby', display: 'Rugby' },
  ];

  const collected = [];
  await Promise.all(
    sportsToQuery.map(async ({ slug, param, display }) => {
      try {
        const json = await fetchTheSportsDbJson(`eventsday.php?d=${encodeURIComponent(today)}&s=${encodeURIComponent(param)}`);
        const list = Array.isArray(json?.events) ? json.events : [];
        for (let i = 0; i < list.length; i++) {
          const item = normalizeTheSportsDbEvent(list[i], slug, display);
          if (item && !item.isFinished) collected.push(item);
        }
      } catch {
        // Ignore single sport error
      }
    })
  );
  collected.sort((a, b) => b.priority - a.priority);
  return collected;
}

// ── ESPN Zero-Quota Secondary Fallback Directory & Live Scoreboards ─────────
async function ensureEspnLeagueRosterLoaded(sportPath, slug, sportSlug = 'football', officialLeagueLogo = '', officialLeagueName = '') {
  const key = `${sportPath}/${slug}`;
  if (loadedEspnRosters.has(key)) return;
  if (inFlightEspnRosters.has(key)) return await inFlightEspnRosters.get(key);

  const p = (async () => {
    try {
      const url = `https://site.api.espn.com/apis/site/v2/sports/${sportPath}/${slug}/teams?limit=100`;
      const resp = await fetch(url);
      if (!resp.ok) return;
      const json = await resp.json();
      const leagueNode = json?.sports?.[0]?.leagues?.[0];
      const leagueName = officialLeagueName || String(leagueNode?.name || '').trim();
      const rawEspnLeagueLogo = (Array.isArray(leagueNode?.logos) && leagueNode.logos[0]?.href) || '';
      const espnLeagueLogo = /\/leaguelogos\/soccer\/500(?:-dark)?\/12\.png/i.test(rawEspnLeagueLogo)
        ? 'https://r2.thesportsdb.com/images/media/league/badge/67q3q21679951383.png'
        : rawEspnLeagueLogo;
      const leagueLogo = officialLeagueLogo || espnLeagueLogo;
      const teams = Array.isArray(leagueNode?.teams) ? leagueNode.teams : [];

      for (let i = 0; i < teams.length; i++) {
        const t = teams[i]?.team || teams[i];
        if (!t) continue;
        const logo = (Array.isArray(t.logos) && t.logos[0]?.href) || '';
        if (!logo) continue;
        const primary = t.color && /^[0-9a-f]{6}$/i.test(t.color) ? `#${t.color}` : '';
        const secondary = t.alternateColor && /^[0-9a-f]{6}$/i.test(t.alternateColor) ? `#${t.alternateColor}` : '';
        const names = [t.displayName, t.shortDisplayName, t.name].filter(Boolean);
        storeTeamRecord(sportSlug, names, {
          logo,
          leagueLogo,
          leagueName,
          primaryColor: primary,
          secondaryColor: secondary,
          displayName: t.displayName || t.shortDisplayName || '',
        });
      }
      if (leagueName && leagueLogo) {
        const lk = `${sportSlug}:${normalizeTeamKey(leagueName)}`;
        if (!leagueArtworkCache.has(lk)) {
          leagueArtworkCache.set(lk, { light: leagueLogo, dark: '', name: leagueName, ts: Date.now() });
        }
      }
      loadedEspnRosters.add(key);
    } catch {
      // Ignore network/CORS error on single ESPN directory
    } finally {
      inFlightEspnRosters.delete(key);
    }
  })();

  inFlightEspnRosters.set(key, p);
  return await p;
}

async function fetchEspnPublicLiveFallback() {
  const endpoints = [
    { url: 'https://site.api.espn.com/apis/site/v2/sports/soccer/all/scoreboard', sport: 'Calcio', sportSlug: 'football' },
    { url: 'https://site.api.espn.com/apis/site/v2/sports/soccer/ita.coppa_italia/scoreboard', sport: 'Calcio', sportSlug: 'football' },
    { url: 'https://site.api.espn.com/apis/site/v2/sports/basketball/nba/scoreboard', sport: 'Basket', sportSlug: 'basketball' },
    { url: 'https://site.api.espn.com/apis/site/v2/sports/basketball/wnba/scoreboard', sport: 'Basket', sportSlug: 'basketball' },
    { url: 'https://site.api.espn.com/apis/site/v2/sports/football/nfl/scoreboard', sport: 'NFL', sportSlug: 'american-football' },
    { url: 'https://site.api.espn.com/apis/site/v2/sports/hockey/nhl/scoreboard', sport: 'Hockey', sportSlug: 'hockey' },
    { url: 'https://site.api.espn.com/apis/site/v2/sports/baseball/mlb/scoreboard', sport: 'Baseball', sportSlug: 'baseball' },
  ];

  const collected = [];
  await Promise.all(
    endpoints.map(async ({ url, sport, sportSlug }) => {
      try {
        const resp = await fetch(url);
        if (!resp.ok) return;
        const json = await resp.json();
        const leagues = Array.isArray(json.leagues) ? json.leagues : [];
        const defaultLeague = leagues[0] || {};
        const events = Array.isArray(json.events) ? json.events : [];

        for (let i = 0; i < events.length; i++) {
          const ev = events[i];
          const comp = Array.isArray(ev.competitions) ? ev.competitions[0] : null;
          if (!comp || !Array.isArray(comp.competitors) || comp.competitors.length < 2) continue;

          const stateType = String(comp.status?.type?.state || ev.status?.type?.state || '').toLowerCase();
          const isLive = stateType === 'in';
          const isPost = stateType === 'post';
          if (isPost) continue;

          const homeComp = comp.competitors.find((c) => c.homeAway === 'home') || comp.competitors[0];
          const awayComp = comp.competitors.find((c) => c.homeAway === 'away') || comp.competitors[1];
          const homeName = String(homeComp.team?.shortDisplayName || homeComp.team?.displayName || '').trim();
          const awayName = String(awayComp.team?.shortDisplayName || awayComp.team?.displayName || '').trim();
          if (!homeName || !awayName) continue;

          const leagueName = String(
            ev.league?.name || comp.league?.name || defaultLeague.name || sport
          ).trim();
          const badges = instantCompetitionBadges(leagueName, 'OTHER', sportSlug);
          const espnLeagueLogo = (Array.isArray(defaultLeague.logos) && defaultLeague.logos[0]?.href) || '';
          const leagueLogo = badges.light || espnLeagueLogo;
          const kickoffTime = formatTimeHHMM(ev.date);

          collected.push({
            id: `espn_${sportSlug}_${ev.id}`,
            source: 'espn-fallback',
            sport,
            sportSlug,
            leagueId: '',
            leagueName,
            competitionLabel: leagueName.toUpperCase(),
            leagueCountry: '',
            leagueLogo,
            homeTeam: homeName,
            awayTeam: awayName,
            homeLogo: String(homeComp.team?.logo || ''),
            awayLogo: String(awayComp.team?.logo || ''),
            isLive,
            isFinished: false,
            statusLabel: isLive ? 'LIVE' : kickoffTime || 'OGGI',
            kickoffTime,
            scoreText: '',
            progress: isLive ? 0.52 : 0,
            stageStyle: sportSlug === 'football' ? 'split' : 'network',
            broadcasterHint: sportSlug === 'football' ? 'DAZN' : 'SKY',
            priority: (isLive ? 450 : 100) + (leagueName.toLowerCase().includes('serie a') || leagueName.toLowerCase().includes('champions') ? 90 : 30),
          });
        }
      } catch {
        // Ignore single endpoint error
      }
    })
  );

  collected.sort((a, b) => b.priority - a.priority);
  return collected;
}

function preferredEspnLeaguesForCard(competitionLabel = '', sportSlug = '') {
  if (sportSlug === 'basketball') {
    const upper = String(competitionLabel || '').toUpperCase();
    if (upper.includes('LBA') || upper.includes('EUROLEGA') || upper.includes('EUROLEAGUE') || upper.includes('ACB') || upper.includes('EUROCUP')) {
      return [];
    }
    return [
      { sportPath: 'basketball', slug: 'nba', sportSlug: 'basketball', logo: 'https://a.espncdn.com/i/teamlogos/leagues/500/nba.png', name: 'NBA' },
      { sportPath: 'basketball', slug: 'wnba', sportSlug: 'basketball', logo: 'https://a.espncdn.com/i/teamlogos/leagues/500/wnba.png', name: 'WNBA' },
    ];
  }
  if (sportSlug === 'american-football') {
    return [{ sportPath: 'football', slug: 'nfl', sportSlug: 'american-football', logo: 'https://a.espncdn.com/i/teamlogos/leagues/500/nfl.png', name: 'NFL' }];
  }
  if (sportSlug === 'hockey') {
    return [{ sportPath: 'hockey', slug: 'nhl', sportSlug: 'hockey', logo: 'https://a.espncdn.com/i/teamlogos/leagues/500/nhl.png', name: 'NHL' }];
  }
  if (sportSlug === 'baseball') {
    return [{ sportPath: 'baseball', slug: 'mlb', sportSlug: 'baseball', logo: 'https://a.espncdn.com/i/teamlogos/leagues/500/mlb.png', name: 'MLB' }];
  }
  if (sportSlug !== 'football') return [];

  const upper = String(competitionLabel || '').toUpperCase();
  const ordered = [];
  const added = new Set();
  const pushLeague = (l) => {
    if (!l || added.has(l.slug)) return;
    added.add(l.slug);
    ordered.push({
      sportPath: 'soccer',
      slug: l.slug,
      sportSlug: 'football',
      logo: '',
      name: l.label,
    });
  };

  for (let i = 0; i < ESPN_FOOTBALL_LEAGUES.length; i++) {
    const l = ESPN_FOOTBALL_LEAGUES[i];
    if (upper && upper.includes(l.label)) pushLeague(l);
  }
  for (let i = 0; i < ESPN_FOOTBALL_LEAGUES.length; i++) {
    pushLeague(ESPN_FOOTBALL_LEAGUES[i]);
  }
  return ordered;
}

async function resolveTeamArtworkOnDemand(teamName, competitionLabel = '', sportSlug = '') {
  hydrateArtworkCache();
  if (!teamName || teamName.length < 2 || !TEAM_SPORT_SLUGS.has(sportSlug)) return null;

  const existing = lookupCachedTeamRecord(teamName, sportSlug);
  if (existing && existing.logo) return existing;

  const key = `${sportSlug}:${normalizeTeamKey(teamName)}`;
  if (inFlightTeamLookups.has(key)) return await inFlightTeamLookups.get(key);

  const p = (async () => {
    try {
      // 1) PRIMARY (Full-Roster, Zero-Quota): ESPN league directories strictly for THAT exact sport
      //    (returns ALL 20-30 clubs per division with ZERO 10-team truncation and ZERO HTTP 429)
      const espnQueue = preferredEspnLeaguesForCard(competitionLabel, sportSlug);
      const BATCH = 4;
      for (let i = 0; i < Math.min(espnQueue.length, 16); i += BATCH) {
        const chunk = espnQueue.slice(i, i + BATCH).filter((l) => !loadedEspnRosters.has(`${l.sportPath}/${l.slug}`));
        if (chunk.length > 0) {
          await Promise.all(
            chunk.map((l) => ensureEspnLeagueRosterLoaded(l.sportPath, l.slug, l.sportSlug, l.logo, l.name))
          );
        }
        const hit = lookupCachedTeamRecord(teamName, sportSlug);
        if (hit && hit.logo) return hit;
      }

      // 2) WORLDWIDE FALLBACK: TheSportsDB league roster & direct worldwide search (`searchteams.php?t=...`)
      const dirEntry = resolveTheSportsDbDirectoryEntry(competitionLabel, sportSlug);
      if (dirEntry?.leagueName) {
        await ensureTheSportsDbLeagueRosterLoaded(sportSlug, dirEntry.leagueName, dirEntry.id);
        const rosterHit = lookupCachedTeamRecord(teamName, sportSlug);
        if (rosterHit && rosterHit.logo) return rosterHit;
      }

      const directTsdb = await searchTeamViaTheSportsDb(teamName, sportSlug);
      if (directTsdb && directTsdb.logo) return directTsdb;

      // STRICT ZERO CROSS-SPORT FALLBACK: if team not found in THAT exact sport, return null!
      return null;
    } finally {
      inFlightTeamLookups.delete(key);
    }
  })();

  inFlightTeamLookups.set(key, p);
  return await p;
}

/**
 * Strictly sport-scoped on-demand async artwork resolver for ANY live sport card.
 * Powered by TheSportsDB API v1 (team crests + competition badges) with ESPN CDN fallback.
 * If a sport has no official team/competition logos (e.g. Skiing/Winter, Swimming, Athletics, Cycling),
 * returns empty logos rather than risking wrong cross-sport badges!
 */
export async function resolveSportCardArtwork(card) {
  hydrateArtworkCache();
  if (!card) return null;

  const sportSlug =
    card.sportSlug ||
    detectSportSlug(`${card.title || ''} ${card.competitionLabel || ''} ${card.matchedChannel?.title || ''} ${card.matchedChannel?.category || ''}`);
  const compLabel = card.competitionLabel || '';
  const broadcaster = card.broadcasterHint || 'OTHER';

  if (UNSUPPORTED_LOGO_SPORTS.has(sportSlug)) {
    return {
      homeLogo: '',
      awayLogo: '',
      leagueLogo: '',
      leagueDarkLogo: '',
      leagueName: compLabel || card.leagueName || '',
    };
  }

  const cardKey = `${sportSlug}|${normalizeTeamKey(card.homeTeam || '')}|${normalizeTeamKey(card.awayTeam || '')}|${normalizeTeamKey(compLabel)}`;
  if (inFlightCardResolvers.has(cardKey)) return await inFlightCardResolvers.get(cardKey);

  const p = (async () => {
    try {
      const instantBadges = instantCompetitionBadges(compLabel, broadcaster, sportSlug);

      let homeRec = card.homeLogo ? { logo: card.homeLogo } : null;
      let awayRec = card.awayLogo ? { logo: card.awayLogo } : null;

      const compPromise =
        (!card.leagueLogo || /COPPA ITALIA/i.test(compLabel)) && compLabel
          ? searchLeagueViaTheSportsDb(compLabel, sportSlug).catch(() => null)
          : Promise.resolve(null);

      const teamPromises =
        card.homeTeam && card.awayTeam && TEAM_SPORT_SLUGS.has(sportSlug)
          ? [
              homeRec ? Promise.resolve(homeRec) : resolveTeamArtworkOnDemand(card.homeTeam, compLabel, sportSlug),
              awayRec ? Promise.resolve(awayRec) : resolveTeamArtworkOnDemand(card.awayTeam, compLabel, sportSlug),
            ]
          : [Promise.resolve(homeRec), Promise.resolve(awayRec)];

      const [hRes, aRes, tsdbComp] = await Promise.all([teamPromises[0], teamPromises[1], compPromise]);
      homeRec = hRes || homeRec;
      awayRec = aRes || awayRec;

      let leagueLogo = tsdbComp?.light || card.leagueLogo || instantBadges.light || '';
      let leagueDarkLogo = tsdbComp?.dark || instantBadges.dark || '';
      let leagueName = card.leagueName || tsdbComp?.name || '';

      // Secondary ESPN competition metadata fallback (for league cups & supercups with an ESPN slug)
      if (!leagueLogo && compLabel && sportSlug === 'football') {
        const dirEntry = resolveTheSportsDbDirectoryEntry(compLabel, sportSlug);
        if (dirEntry?.espnSlug) {
          await ensureEspnLeagueRosterLoaded('soccer', dirEntry.espnSlug, 'football', '', dirEntry.leagueName).catch(() => null);
          const espnCached = leagueArtworkCache.get(`football:${normalizeTeamKey(dirEntry.leagueName)}`);
          if (espnCached?.light) {
            leagueLogo = espnCached.light;
            leagueName = leagueName || dirEntry.leagueName;
          }
        }
      }

      // Inherit competition logo when BOTH matched teams belong to the SAME league in the SAME sport
      if (!leagueLogo && homeRec?.leagueLogo && awayRec?.leagueLogo && homeRec.leagueLogo === awayRec.leagueLogo) {
        leagueLogo = homeRec.leagueLogo;
        leagueName = leagueName || homeRec.leagueName || '';
      } else if (!leagueLogo && homeRec?.leagueId && awayRec?.leagueId && homeRec.leagueId === awayRec.leagueId) {
        const lgInfo = await lookupTheSportsDbLeagueBadgeById(homeRec.leagueId, sportSlug).catch(() => null);
        if (lgInfo?.light) {
          leagueLogo = lgInfo.light;
          leagueName = leagueName || lgInfo.name || '';
        }
      }

      return {
        homeLogo: homeRec?.logo || card.homeLogo || '',
        awayLogo: awayRec?.logo || card.awayLogo || '',
        leagueLogo,
        leagueDarkLogo,
        leagueName: leagueName || compLabel,
      };
    } finally {
      inFlightCardResolvers.delete(cardKey);
    }
  })();

  inFlightCardResolvers.set(cardKey, p);
  return await p;
}

/**
 * Fetch LIVE/today sports events & warm core league rosters via TheSportsDB API v1 (PRIMARY)
 * + ESPN Public Scoreboards (secondary live fallback). ZERO API-Sports calls!
 */
export async function fetchLiveSportEvents({ forceRefresh = false } = {}) {
  hydrateArtworkCache();
  const apiKey = getTheSportsDbKey();
  const now = Date.now();
  const keyHash = `tsdb_${apiKey.slice(0, 6)}_${apiKey.length}`;
  const ttl = LIVE_CACHE_TTL_MS;

  if (!forceRefresh && liveEventsCache.result && liveEventsCache.keyHash === keyHash && now - liveEventsCache.timestamp < ttl) {
    return liveEventsCache.result;
  }

  let events = [];
  let catalogEvents = [];
  let source = 'thesportsdb';
  let error = '';

  const [tsdbEvents, espnEvents, coppaItaliaBadge] = await Promise.all([
    fetchTheSportsDbDailyEvents().catch((e) => {
      error = e?.message || '';
      return [];
    }),
    fetchEspnPublicLiveFallback().catch(() => []),
    lookupTheSportsDbLeagueBadgeById('4506', 'football').catch(() => null),
    // Warm core Italian & top European TheSportsDB rosters (1 call per league -> every team crest + league badge!)
    ensureTheSportsDbLeagueRosterLoaded('football', 'Italian Serie A', '4332'),
    ensureTheSportsDbLeagueRosterLoaded('football', 'Italian Serie B', '4394'),
    ensureTheSportsDbLeagueRosterLoaded('football', 'English Premier League', '4328'),
    ensureTheSportsDbLeagueRosterLoaded('football', 'Spanish La Liga', '4335'),
    ensureTheSportsDbLeagueRosterLoaded('football', 'German Bundesliga', '4331'),
    ensureTheSportsDbLeagueRosterLoaded('football', 'French Ligue 1', '4334'),
    ensureTheSportsDbLeagueRosterLoaded('football', 'Dutch Eredivisie', '4337'),
    ensureTheSportsDbLeagueRosterLoaded('football', 'Belgian Pro League', '4338'),
    ensureTheSportsDbLeagueRosterLoaded('basketball', 'Italian Lega Basket Serie A', '4433'),
    ensureTheSportsDbLeagueRosterLoaded('basketball', 'NBA', '4387'),
  ]);

  if (coppaItaliaBadge?.light) {
    leagueArtworkCache.set('football:coppa italia', {
      light: coppaItaliaBadge.light,
      dark: coppaItaliaBadge.dark || coppaItaliaBadge.light,
      name: coppaItaliaBadge.name || 'Coppa Italia',
      ts: Date.now(),
    });
    schedulePersistArtworkCache();
  }

  indexTeamCrestsFromEvents(tsdbEvents);
  indexTeamCrestsFromEvents(espnEvents);

  const byMatchKey = new Set();
  const mergedCatalog = [];
  const pushUnique = (list) => {
    for (let i = 0; i < list.length; i++) {
      const ev = list[i];
      const k = `${ev.sportSlug}_${normalizeTeamKey(ev.homeTeam)}_${normalizeTeamKey(ev.awayTeam)}`;
      if (!byMatchKey.has(k)) {
        byMatchKey.add(k);
        mergedCatalog.push(ev);
      }
    }
  };
  pushUnique(tsdbEvents);
  pushUnique(espnEvents);

  catalogEvents = mergedCatalog.sort((a, b) => b.priority - a.priority);
  events = catalogEvents.filter((e) => e.isLive);
  if (tsdbEvents.length === 0 && espnEvents.length > 0) {
    source = 'espn-fallback';
  }

  const result = {
    events,
    catalogEvents,
    liveCount: events.length,
    source,
    hasApiSportsKey: true,
    error,
  };

  liveEventsCache = { keyHash, timestamp: now, result };
  return result;
}
