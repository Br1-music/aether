/**
 * Aether Web — Multi-Sport API-Sports & ESPN Official Artwork / Live Events Engine
 * Mirrors & extends Android's SportMatchParser.kt & SportsMatchArtworkClient.kt:
 *  - Full API-Sports Multi-Sport Suite (Football v3, Basketball v1, Volleyball v1, Rugby v1,
 *    Hockey v1, American Football v1, Baseball v1, Handball v1, Formula 1 v1, MMA v1, AFL v1)
 *  - Co-primary zero-quota ESPN Public Directory (45+ worldwide football leagues + NBA, WNBA,
 *    NFL, NHL, MLB, Golf PGA/DP World/LPGA/LIV, Tennis ATP/WTA, F1, UFC, Rugby) so ALL football
 *    teams (none excluded), ALL competitions, and ALL sports resolve official PNG logos reliably
 *  - On-demand async artwork resolver (`resolveSportCardArtwork`) with 24h localStorage caching
 *    and automatic league-logo inheritance from matched teams
 *  - Strict EPG live matching + Sky Sport 251–259 channel & no-programming detection
 */

const STORAGE_APISPORTS_KEY = 'aether_web_apisports_key_v1';
const STORAGE_ARTWORK_CACHE_KEY = 'aether_web_sports_artwork_v3';
const LIVE_CACHE_TTL_MS = 2 * 60 * 1000;
const DAILY_CACHE_TTL_MS = 12 * 60 * 1000;
const ARTWORK_CACHE_TTL_MS = 24 * 60 * 60 * 1000;
const MAX_PERSISTED_ARTWORK = 600;

// ── Broadcaster, Sport, Free-to-Air, Sky 251-259 & Exclusion Regexes ────────
export const CINEMA_ENTERTAINMENT_RE =
  /\b(cinema|cine\s*\d*|movie|movies|film|films|serie\s*tv|series|intrattenimento|entertainment|primafila|prima\s*fila|sky\s*uno|sky\s*atlantic|sky\s*serie|sky\s*cinema|sky\s*arte|sky\s*nature|sky\s*documentaries|sky\s*investigation|comedy|crime|drama|action|thriller|horror|romance|family|cult|suspense|kids|cartoni|cartoon|boing|k2|frisbee|super!|nick|disney|pixar|anime|documentar[iy]|discovery|nat\s*geo|national\s*geographic|history|focus|giallo|top\s*crime|real\s*time|food\s*network|hgtv|dmax|motor\s*trend|nove|canale\s*9|9\s*hd|cielo|rete\s*4|la\s*7|la7d?|rai\s*4|rai\s*5|rai\s*movie|rai\s*premium|iris|twentyseven|la\s*5|mediaset\s*extra|italia\s*due|tgcom|musica|music|mtv|vh1|radio|shopping|qvc|adult|xxx|18\+|erotic|playboy|brazzers|hustler|vod|on\s*demand)\b/i;

export const FREE_TO_AIR_CHANNEL_RE =
  /\b(rai\s*[123]|rai\s*uno|rai\s*due|rai\s*tre|rai\s*sport|raisport|canale\s*5|italia\s*1|tv\s*8|tv8|20\s*mediaset|mediaset\s*20|sportitalia|supertennis)\b/i;

export const SPORT_CHANNEL_RE =
  /\b(sport|sports|calcio|football|soccer|dazn|eurosport|raisport|rai\s*sport|sportitalia|supertennis|skysport|sky\s*sports?|sky\s*calcio|now\s*sport|prime\s*video\s*(?:sport|calcio|champions|live|eventi|ppv|\d)|amazon\s*prime\s*(?:sport|live|\d)|apple\s*tv\+?\s*(?:mls|sport|live|\d)|mls\s*(?:season\s*pass|pass|live|\d)?|como\s*tv|comotv|mola\s*tv|inter\s*tv|milan\s*tv|juventus|roma\s*tv|lazio|f1|formula\s*1|motogp|tennis|nba|espn|bein|tnt\s*sports?|bt\s*sport|fox\s*sports?|paramount\+?\s*sport|peacock\s*sport|movistar\s*(?:deportes|liga|campeones)|m\+\s*(?:liga|campeones|deportes)|laliga\s*tv|canal\+?\s*(?:sport|foot)|eleven|gol\s*tv|ziggo\s*sport|arena\s*sport|cosmote\s*sport|nova\s*sports?|polsat\s*sport|viaplay\s*sport|supersport|optus\s*sport|stan\s*sport|setanta|tsn\d*|sportsnet|sport\s*tv\s*\d*|combat|ufc|boxe|golf|ciclismo|volley|pallavolo|rugby|basket|hockey|padel|snooker|darts)\b/i;

export const SPORT_PROGRAM_RE =
  /\b(calcio|serie\s*[abc]|champions\s*league|europa\s*league|conference\s*league|coppa\s*italia|supercoppa|premier\s*league|championship|league\s*one|league\s*two|fa\s*cup|carabao\s*cup|la\s*liga|laliga|copa\s*del\s*rey|bundesliga|dfb\s*pokal|ligue\s*[12]|coupe\s*de\s*france|eredivisie|scottish\s*prem|premiership|liga\s*portugal|jupiler|pro\s*league|super\s*lig|s[uü]per\s*lig|mls|major\s*league\s*soccer|libertadores|sudamericana|saudi\s*pro|brasileirao|liga\s*mx|mondiali|europei|copa\s*america|nations\s*league|diretta\s*gol|formula\s*1|\bf1\b|formula\s*[23]|gran\s*premio|\bgp\b|qualifiche|gara\s*(?:sprint|f1|motogp)|motogp|moto\s*2|moto\s*3|superbike|wrc|rally|indycar|nascar|tennis|atp|wta|wimbledon|roland\s*garros|us\s*open|australian\s*open|davis\s*cup|internazionali|masters\s*1000|basket|nba|wnba|eurolega|euroleague|eurocup|pallacanestro|lba|acb|volley|pallavolo|superlega|cev\b|serie\s*a1|ciclismo|giro\s*d['’]?italia|tour\s*de\s*france|vuelta|classica|milano[\s-]sanremo|parigi[\s-]roubaix|rugby|sei\s*nazioni|six\s*nations|urc|top\s*14|champions\s*cup|boxe|pugilato|ufc|mma|golf|pga\s*tour|dp\s*world\s*tour|european\s*tour|ryder\s*cup|masters\s*golf|augusta|the\s*open|lpga|liv\s*golf|open\s*d['’]?italia|sci\s*alpino|biathlon|coppa\s*del\s*mondo|atletica|nuoto|olimpiadi|pallanuoto|pallamano|handball|ehf\b|scherma|snooker|darts|padel|partita|derby|semifinale|finale|quarti\s*di\s*finale|ottavi|playoff|nfl|nhl|mlb|hockey|baseball|afl)\b/i;

// Unmistakable live sport events for Free-to-Air TV (never matches generic quiz/show words like "finale", "partita", "classica", or bare hyphens)
const STRICT_FTA_SPORT_PROGRAM_RE =
  /\b(calcio|serie\s*[ab]|champions\s*league|europa\s*league|conference\s*league|coppa\s*italia|supercoppa|premier\s*league|fa\s*cup|la\s*liga|laliga|bundesliga|ligue\s*1|nations\s*league|mondiali\s+di|europei\s+di|coppa\s+del\s+mondo|formula\s*1|\bf1\b|gran\s*premio|motogp|moto\s*2|moto\s*3|superbike|tennis|\batp\b|\bwta\b|wimbledon|roland\s*garros|us\s*open|australian\s*open|davis\s*cup|coppa\s*davis|basket|pallacanestro|\bnba\b|eurolega|volley|pallavolo|superlega|ciclismo|giro\s*d['’]?italia|tour\s*de\s*france|vuelta|milano[\s-]sanremo|rugby|sei\s*nazioni|six\s*nations|pugilato|boxe|sci\s*alpino|slalom|biathlon|atletica|nuoto|pallanuoto|scherma|olimpiadi|nfl|super\s*bowl)\b/i;

const NON_LIVE_OR_NON_SPORT_PROGRAM_RE =
  /\b(replica|repliche|highlights|sintesi|differita|archivio|documentario|docufilm|telegiornale|\btg\s*[12345]?\b|meteo|oroscopo|film|fiction|soap|telenovela|quiz|game\s*show|gioco|concorso|show|variet[aà]|talk\s*show|striscia\s*la\s*notizia|affari\s*tuoi|l['’]eredit[aà]|reazione\s*a\s*catena|avanti\s*un\s*altro|caduta\s*libera|la\s*ruota\s*della\s*fortuna|chi\s*vuol\s*essere\s*milionario|cash\s*or\s*trash|don['’]?t\s*forget\s*the\s*lyrics|chiss[aà]\s*chi\s*[eè]|the\s*cage|little\s*big\s*italy|la\s*corrida|che\s*tempo\s*che\s*fa|fratelli\s*di\s*crozza|only\s*fun|comedy\s*match|4\s*hotel|100%\s*italia|guess\s*my\s*age|uomini\s*e\s*donne|amici|grande\s*fratello|isola\s*dei\s*famosi|chi\s*l['’]ha\s*visto|le\s*iene|report|porta\s*a\s*porta|mattino|pomeriggio|piazza\s*pulita|dimarted[iì]|cartabianca|propaganda\s*live|masterchef|x\s*factor|pechino\s*express|4\s*ristoranti|cucine\s*da\s*incubo|tg\s*sport|rassegna\s*stampa|calciomercato|speciale|magazine|rubrica|studio\s*sport|sport\s*24|sky\s*sport\s*24|pre\s*partita|post\s*partita)\b/i;

const NO_PROGRAMMING_EPG_RE =
  /^(?:nessuna\s+programmazione|nessun\s+(?:programma|evento)(?:\s+in\s+(?:onda|programma))?|programmazione\s+(?:non\s+disponibile|sospesa|terminata|assente)|programma\s+non\s+disponibile|non\s+(?:ci\s+sono|sono\s+previsti)\s+programmi|(?:i\s+programmi|le\s+trasmissioni|la\s+programmazione)\s+(?:riprenderanno|riprendono|sono\s+sospes[ei]|terminano).*|riprenderanno\s+alle.*|fine\s+(?:delle\s+)?trasmissioni|trasmissioni\s+sospese|canale\s+(?:non\s+attivo|spento|chiuso|in\s+attesa|dedicato).*|non\s+in\s+onda|off[\s-]*air|no\s+(?:epg|info|information|program(?:ming)?|data|signal|event)|in\s+attesa\s+di\s+(?:programmazione|trasmissione|evento)|attesa\s+(?:evento|programmazione)|evento\s+non\s+disponibile|informazion[ei]\s+non\s+disponibil[ei]|guida\s+tv\s+non\s+disponibile|stand[\s-]*by|cartello(?:\s+.*)?|test(?:\s+card)?|chiuso|non\s+disponibile|la\s+casa\s+dello\s+sport|n\/a|-+|\.+)$/i;

const SKY_SPORT_25X_RE = /\bsky\s*(?:sport(?:s)?|calcio)?(?:\s*[-–—:|.]?\s*(?:calcio|hd|fhd|uhd|4k|sd|it|ita|plus|\+|extra|ch\.?|canale|eventi|live))*\s*[-–—:|.]?\s*(25[1-9])\b/i;

const DARK_MONOCHROME_CREST_RE =
  /\b(juventus|juve|udinese|newcastle|spezia|siena|ascoli|cesena|freiburg|friburgo|st\.?\s*pauli|virtus\s*bologna|besiktas|boavista|partizan|paok|botafogo|vasco|atletico\s*mineiro|santos|corinthians|derby\s*county|fulham|swansea|notts\s*county|sturm\s*graz|lask|angers|brooklyn\s*nets|san\s*antonio\s*spurs|las\s*vegas\s*raiders|los\s*angeles\s*kings|all\s*blacks)\b/i;

const WINTER_RE =
  /\b(sci\s*alpino|sci\s*di\s*fondo|sci\s*nordico|\bsci\b|\bski\b|skiing|slalom|gigante|super[\s-]*g\b|discesa\s*libera|biathlon|salto\s*con\s*gli\s*sci|combinata\s*nordica|snowboard|pattinaggio|figure\s*skating|speed\s*skating|curling|\bbob\b|bobsleigh|slittino|luge|skeleton|\bfis\b|cortina|kitzb[uü]hel|wengen|val\s*gardena|alta\s*badia|madonna\s*di\s*campiglio|bormio|schladming|adelboden|kranjska\s*gora|chamonix|st\.?\s*moritz)\b/i;
const SWIMMING_RE = /\b(nuoto|swimming|tuffi|diving|pallanuoto|water\s*polo|nuoto\s*sincronizzato|\bfina\b|world\s*aquatics)\b/i;
const ATHLETICS_RE = /\b(atletica|athletics|diamond\s*league|maratona|marathon|mezza\s*maratona|triathlon|scherma|fencing|ginnastica|gymnastics|canottaggio|rowing|vela|sailing|equitazione|equestrian|sollevamento\s*pesi|tiro\s*con\s*l['’]?arco)\b/i;
const OTHER_DISCIPLINE_RE = /\b(snooker|biliardo|darts|freccette|padel|ping\s*pong|tennistavolo|table\s*tennis|badminton|squash|cricket|olimpiadi|olympics|giochi\s*olimpici|paralimpiadi)\b/i;
const MOTORSPORT_RE =
  /\b(f1|formula\s*[123e]|motogp|moto\s*2|moto\s*3|moto\s*e|superbike|\bsbk\b|gran\s*premio|qualifiche|prove\s*libere|motori|rally|\bwrc\b|indycar|nascar|wec|le\s*mans|dakar|ferrari|ducati)\b/i;
const TENNIS_RE = /\b(tennis|\batp\b|\bwta\b|wimbledon|roland\s*garros|french\s*open|us\s*open\s*tennis|australian\s*open|supertennis|davis\s*cup|coppa\s*davis|billie\s*jean|internazionali\s*d['’]?italia|masters\s*1000|grand\s*slam)\b/i;
const GOLF_RE = /\b(golf|pga\s*tour|pga\s*championship|dp\s*world\s*tour|european\s*tour|ryder\s*cup|the\s*masters|augusta\s*masters|masters\s*golf|the\s*open\s*championship|british\s*open|\blpga\b|\bliv\s*golf\b|open\s*d['’]?italia|solheim\s*cup|presidents\s*cup)\b/i;
const BASKET_RE = /\b(basket|basketball|\bnba\b|\bwnba\b|eurolega|euroleague|eurocup|pallacanestro|\blba\b|unipolsai|serie\s*a\s*basket|liga\s*endesa|\bacb\b|\bbcl\b|fiba|olimpia\s*milano|ea7\s*milano|virtus\s*(?:segafredo\s*)?bologna|reyer\s*venezia|dinamo\s*sassari|germani\s*brescia|dolomiti\s*energia|aquila\s*trento|derthona|trapani\s*shark|openjobmetis\s*varese|vanoli\s*cremona|scafati\s*basket|pistoia\s*basket)\b/i;
const VOLLEY_RE = /\b(volley|volleyball|pallavolo|superlega|credem\s*banca|\bcev\s*(?:champions|cup|challenge)|\btigot[aà]\b|serie\s*a1\s*(?:tigot[aà]|femminile|volley)|plusliga|\bvnl\b|volleyball\s*nations\s*league|sir\s*(?:susa|safety)\s*(?:vim\s*)?perugia|lube\s*civitanova|itas\s*trentino|trentino\s*volley|modena\s*volley|powervolley|vero\s*volley|imoco\s*conegliano|savino\s*del\s*bene|scandicci|rana\s*verona|gas\s*sales\s*piacenza)\b/i;
const CYCLING_RE = /\b(ciclismo|cycling|giro\s*d['’]?italia|tour\s*de\s*france|vuelta|milano[\s-]sanremo|parigi[\s-]roubaix|giro\s*delle\s*fiandre|liegi[\s-]bastogne|strade\s*bianche|tirreno[\s-]adriatico|tappa|cronometro|\buci\b)\b/i;
const COMBAT_RE = /\b(boxe|boxing|pugilato|\bufc\b|\bmma\b|wrestling|\bwwe\b|combat|bellator|\bpfl\b|kickboxing|muay\s*thai|judo|karate|taekwondo)\b/i;
const RUGBY_RE = /\b(rugby|sei\s*nazioni|six\s*nations|top\s*14|\burc\b|united\s*rugby|premiership\s*rugby|investec\s*champions\s*cup|rugby\s*champions|rugby\s*world\s*cup|benetton\s*(?:rugby|treviso)|zebre\s*parma)\b/i;
const HOCKEY_RE = /\b(hockey|\bnhl\b|\bkhl\b|\bshl\b|\bicehl\b|del\s*hockey|stanley\s*cup|ghiaccio)\b/i;
const NFL_RE = /\b(\bnfl\b|super\s*bowl|football\s*americano|ncaa\s*football)\b/i;
const BASEBALL_RE = /\b(\bmlb\b|baseball|world\s*series|\bnpb\b|\bkbo\b)\b/i;
const HANDBALL_RE = /\b(handball|pallamano|\behf\s*(?:champions|european|cup)|serie\s*a\s*gold)\b/i;
const AFL_RE = /\b(\bafl\b|australian\s*football)\b/i;
// Strict Football detector — NEVER includes generic multi-sport broadcasters ("dazn") or generic terms ("serie a", "world cup") that belong to other sports!
const FOOTBALL_RE =
  /\b(calcio|football|soccer|serie\s*a\s*(?:enilive|tim|calcio)|serie\s*b(?:kt)?|serie\s*c\s*(?:now|sky)?|lega\s*pro|primavera\s*1|champions\s*league|europa\s*league|conference\s*league|uefa\s*(?:super\s*cup|euro|nations)|premier\s*league|efl\s*championship|league\s*one|league\s*two|fa\s*cup|carabao\s*cup|la\s*liga|laliga|copa\s*del\s*rey|dfb\s*pokal|ligue\s*[12]|coupe\s*de\s*france|eredivisie|eerste\s*divisie|knvb\s*beker|scottish\s*prem|\bspfl\b|liga\s*portugal|primeira\s*liga|jupiler|belgian\s*pro\s*league|\bmls\b|major\s*league\s*soccer|libertadores|sudamericana|saudi\s*pro|s[uü]per\s*lig|brasileir[aã]o|liga\s*mx|diretta\s*gol|sky\s*sport\s*calcio|sky\s*calcio|como\s*tv|inter\s*tv|milan\s*tv|juventus|inter\s+milan|ac\s+milan|as\s+roma|ss\s+lazio|ssc\s+napoli|atalanta|fiorentina|sampdoria|palermo|manchester\s*(?:city|united|utd)|arsenal|liverpool|chelsea|tottenham|bayern\s*(?:munich|monaco)|borussia\s*dortmund|paris\s*saint[\s-]*germain|\bpsg\b|atletico\s*madrid|ajax|feyenoord|benfica|sporting\s*cp|galatasaray|fenerbahce)\b/i;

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
];

const CYCLING_COMPETITION_RULES = [
  [/giro\s+d['’]?italia/i, "GIRO D'ITALIA"],
  [/tour\s+de\s+france/i, 'TOUR DE FRANCE'],
  [/vuelta/i, 'VUELTA'],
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
  [/champions\s+league|liga\s+de\s+campeones/i, 'CHAMPIONS LEAGUE'],
  [/europa\s+league/i, 'EUROPA LEAGUE'],
  [/conference\s+league/i, 'CONFERENCE LEAGUE'],
  [/club\s+world\s+cup|mondiale\s+per\s+club/i, 'CLUB WORLD CUP'],
  [/copa\s+america/i, 'COPA AMERICA'],
  [/coppa\s+d['’]?africa|africa\s+cup|\bafcon\b/i, 'AFCON'],
  [/nations\s+league/i, 'NATIONS LEAGUE'],
  [/fifa\s+world\s+cup|mondiali\s+(?:di\s+calcio|fifa|20\d{2})|coppa\s+del\s+mondo\s+(?:di\s+calcio|fifa)/i, 'MONDIALI'],
  [/\buefa\s+euro\b|\beuro\s*20\d{2}\b|europei\s+di\s+calcio/i, 'EURO'],
  [/major\s+league\s+soccer|\bmls\b/i, 'MLS'],
  [/copa\s+libertadores|libertadores/i, 'LIBERTADORES'],
  [/copa\s+sudamericana|sudamericana/i, 'SUDAMERICANA'],
  [/saudi\s+pro|roshn\s+saudi/i, 'SAUDI PRO'],
  [/brasileir[aã]o|serie\s+a\s+brasile/i, 'BRASILEIRAO'],
  [/liga\s+profesional|superliga\s+argentina|primera\s+argentina/i, 'ARGENTINA'],
  [/liga\s+mx/i, 'LIGA MX'],
  [/j1\s+league|j[\s-]?league/i, 'J1 LEAGUE'],
  [/a[\s-]league/i, 'A-LEAGUE'],
  [/knvb\s+beker/i, 'KNVB BEKER'],
  [/eerste\s+divisie/i, 'EERSTE DIVISIE'],
  [/eredivisie|campionato\s+olandese/i, 'EREDIVISIE'],
  [/challenger\s+pro\s+league/i, 'CHALLENGER PRO'],
  [/jupiler|belgian\s+pro\s+league|campionato\s+belga|\bpro\s+league\b/i, 'PRO LEAGUE'],
  [/scottish\s+prem|premiership|\bspfl\b/i, 'SCOTTISH PREM'],
  [/liga\s+portugal|primeira\s+liga/i, 'LIGA PORTUGAL'],
  [/s[uü]per\s*lig\b/i, 'SUPER LIG'],
  [/swiss\s+super\s+league|super\s+league\s+svizzera/i, 'SWISS SUPER LEAGUE'],
  [/greek\s+super\s+league|super\s+league\s+grecia/i, 'GREEK SUPER LEAGUE'],
  [/austrian\s+bundesliga|bundesliga\s+austria/i, 'AUSTRIAN BUNDESLIGA'],
  [/danish\s+superliga|superliga\s+danimarca/i, 'DANISH SUPERLIGA'],
  [/ekstraklasa/i, 'EKSTRAKLASA'],
  [/eliteserien/i, 'ELITESERIEN'],
  [/allsvenskan/i, 'ALLSVENSKAN'],
  [/serie\s+a\s+femminile/i, 'SERIE A FEMMINILE'],
  [/primavera\s*1/i, 'PRIMAVERA 1'],
  [/serie\s+b(?:kt)?\b/i, 'SERIE B'],
  [/serie\s+c\b|lega\s+pro/i, 'SERIE C'],
  [/serie\s+a\b/i, 'SERIE A'],
  [/coppa\s+italia/i, 'COPPA ITALIA'],
  [/supercoppa/i, 'SUPERCOPPA'],
  [/premier\s+league/i, 'PREMIER LEAGUE'],
  [/\bchampionship\b/i, 'CHAMPIONSHIP'],
  [/league\s+one/i, 'LEAGUE ONE'],
  [/league\s+two/i, 'LEAGUE TWO'],
  [/fa\s+cup/i, 'FA CUP'],
  [/carabao\s+cup|efl\s+cup/i, 'CARABAO CUP'],
  [/la\s*liga\s*2|laliga\s+hypermotion|segunda\s+divisi[oó]n/i, 'LALIGA 2'],
  [/la\s*liga/i, 'LALIGA'],
  [/copa\s+del\s+rey/i, 'COPA DEL REY'],
  [/2\.\s*bundesliga|bundesliga\s*2/i, '2. BUNDESLIGA'],
  [/bundesliga/i, 'BUNDESLIGA'],
  [/dfb\s*pokal/i, 'DFB POKAL'],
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
    'inter': ['Inter', 'Internazionale'],
    'milan': ['AC Milan', 'Milan'],
    'juve': ['Juventus'],
    'verona': ['Hellas Verona', 'Verona'],
    'bayern monaco': ['Bayern Munich', 'Bayern Munchen'],
    'bayern': ['Bayern Munich'],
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

const GENERIC_AMBIGUOUS_TOKENS = new Set([
  'fc', 'ac', 'as', 'ss', 'sc', 'us', 'cf', 'cd', 'rb', 'real', 'city', 'united', 'club',
  'sport', 'sporting', 'atletico', 'athletic', 'olympique', 'dinamo', 'dynamo', 'racing',
  'union', 'inter', 'milan', 'manchester', 'madrid', 'london', 'paris', 'rome', 'roma',
]);

const FEATURED_FOOTBALL_LEAGUE_PRIORITY = {
  135: 100, 2: 98, 3: 94, 848: 90, 39: 88, 140: 86, 78: 84, 61: 82,
  137: 80, 136: 78, 547: 76, 88: 72, 144: 70, 94: 68, 45: 66, 143: 65,
  81: 64, 253: 62, 307: 60, 13: 58, 203: 56, 179: 54, 1: 99, 4: 97, 5: 85,
};

// Complete ESPN Zero-Quota Multi-Sport & Worldwide Football Directory (45+ leagues)
const ESPN_FOOTBALL_LEAGUES = [
  { slug: 'ita.1', apiId: 135, label: 'SERIE A' },
  { slug: 'ita.2', apiId: 136, label: 'SERIE B' },
  { slug: 'eng.1', apiId: 39, label: 'PREMIER LEAGUE' },
  { slug: 'eng.2', apiId: 40, label: 'CHAMPIONSHIP' },
  { slug: 'esp.1', apiId: 140, label: 'LALIGA' },
  { slug: 'esp.2', apiId: 141, label: 'LALIGA 2' },
  { slug: 'ger.1', apiId: 78, label: 'BUNDESLIGA' },
  { slug: 'ger.2', apiId: 79, label: '2. BUNDESLIGA' },
  { slug: 'fra.1', apiId: 61, label: 'LIGUE 1' },
  { slug: 'fra.2', apiId: 62, label: 'LIGUE 2' },
  { slug: 'ned.1', apiId: 88, label: 'EREDIVISIE' },
  { slug: 'bel.1', apiId: 144, label: 'PRO LEAGUE' },
  { slug: 'por.1', apiId: 94, label: 'LIGA PORTUGAL' },
  { slug: 'sco.1', apiId: 179, label: 'SCOTTISH PREM' },
  { slug: 'tur.1', apiId: 203, label: 'SUPER LIG' },
  { slug: 'gre.1', apiId: 197, label: 'GREEK SUPER LEAGUE' },
  { slug: 'sui.1', apiId: 207, label: 'SWISS SUPER LEAGUE' },
  { slug: 'aut.1', apiId: 218, label: 'AUSTRIAN BUNDESLIGA' },
  { slug: 'uefa.champions', apiId: 2, label: 'CHAMPIONS LEAGUE' },
  { slug: 'uefa.europa', apiId: 3, label: 'EUROPA LEAGUE' },
  { slug: 'uefa.europa.conf', apiId: 848, label: 'CONFERENCE LEAGUE' },
  { slug: 'usa.1', apiId: 253, label: 'MLS' },
  { slug: 'ksa.1', apiId: 307, label: 'SAUDI PRO' },
  { slug: 'bra.1', apiId: 71, label: 'BRASILEIRAO' },
  { slug: 'arg.1', apiId: 128, label: 'ARGENTINA' },
  { slug: 'mex.1', apiId: 262, label: 'LIGA MX' },
  { slug: 'eng.3', apiId: 41, label: 'LEAGUE ONE' },
  { slug: 'eng.4', apiId: 42, label: 'LEAGUE TWO' },
  { slug: 'ned.2', apiId: 89, label: 'EERSTE DIVISIE' },
  { slug: 'den.1', apiId: 119, label: 'DANISH SUPERLIGA' },
  { slug: 'nor.1', apiId: 103, label: 'ELITESERIEN' },
  { slug: 'swe.1', apiId: 113, label: 'ALLSVENSKAN' },
  { slug: 'pol.1', apiId: 106, label: 'EKSTRAKLASA' },
  { slug: 'cze.1', apiId: 345, label: 'CZECH FIRST LEAGUE' },
  { slug: 'rou.1', apiId: 283, label: 'LIGA 1' },
  { slug: 'jpn.1', apiId: 98, label: 'J1 LEAGUE' },
  { slug: 'aus.1', apiId: 188, label: 'A-LEAGUE' },
  { slug: 'conmebol.libertadores', apiId: 13, label: 'LIBERTADORES' },
  { slug: 'conmebol.sudamericana', apiId: 11, label: 'SUDAMERICANA' },
  { slug: 'fifa.world', apiId: 1, label: 'MONDIALI' },
  { slug: 'uefa.euro', apiId: 4, label: 'EURO' },
  { slug: 'uefa.nations', apiId: 5, label: 'NATIONS LEAGUE' },
];

const API_SPORTS_BASE_URLS = {
  football: 'https://v3.football.api-sports.io',
  basketball: 'https://v1.basketball.api-sports.io',
  volleyball: 'https://v1.volleyball.api-sports.io',
  rugby: 'https://v1.rugby.api-sports.io',
  hockey: 'https://v1.hockey.api-sports.io',
  'american-football': 'https://v1.american-football.api-sports.io',
  baseball: 'https://v1.baseball.api-sports.io',
  handball: 'https://v1.handball.api-sports.io',
  'formula-1': 'https://v1.formula-1.api-sports.io',
  mma: 'https://v1.mma.api-sports.io',
  afl: 'https://v1.afl.api-sports.io',
};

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
    bg: 'linear-gradient(135deg, #FFFFFF 0%, #F4F8FF 58%, #FFFFFF 100%)',
    beamPrimary: 'rgba(0, 87, 184, 0.08)',
    beamSecondary: 'rgba(44, 181, 255, 0.05)',
    topLine: 'linear-gradient(90deg, #0057B8 0%, #2CB5FF 100%)',
    border: 'rgba(0, 87, 184, 0.34)',
    progress: 'linear-gradient(90deg, #0057B8 0%, #2CB5FF 100%)',
    isLight: true,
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

// ── Key & Persistent Cache Management ───────────────────────────────────────
export function getApiSportsKey() {
  try {
    const runtimeKey =
      typeof window !== 'undefined' && typeof window.__AETHER_API_SPORTS_KEY__ === 'string'
        ? window.__AETHER_API_SPORTS_KEY__.trim()
        : '';
    if (runtimeKey && !/^YOUR_API_SPORTS_KEY$/i.test(runtimeKey)) return runtimeKey;
    const stored = (localStorage.getItem(STORAGE_APISPORTS_KEY) || '').trim();
    if (stored && !/^YOUR_API_SPORTS_KEY$/i.test(stored)) return stored;
    return '';
  } catch {
    return '';
  }
}

export function saveApiSportsKey(key) {
  try {
    const clean = String(key || '').trim();
    if (clean && !/^YOUR_API_SPORTS_KEY$/i.test(clean)) {
      localStorage.setItem(STORAGE_APISPORTS_KEY, clean);
    } else {
      localStorage.removeItem(STORAGE_APISPORTS_KEY);
    }
  } catch {}
}

let liveEventsCache = { keyHash: '', timestamp: 0, result: null };

// teamCacheKey ("sport:normalized") -> { logo, leagueLogo, leagueDarkLogo, leagueName, primaryColor, secondaryColor, ts }
const teamArtworkCache = new Map();
// leagueCacheKey ("sport:normalized") -> { light, dark, name, ts }
const leagueArtworkCache = new Map();
const loadedEspnRosters = new Set();
const inFlightEspnRosters = new Map();
const loadedApiSportsRosters = new Set();
const inFlightApiSportsRosters = new Map();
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
  loadedApiSportsRosters.clear();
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
  // Bare channel identity (e.g. "Sky Sport 251", "Sky Sport 252 HD", "Sky Calcio 253", "Canale 251", "Sky Sport")
  if (
    /^(?:(?:it|ita)\s*[:|\-]\s*)?(?:sky\s*(?:sport(?:s)?|calcio)(?:\s*(?:calcio|eventi|live|hd|fhd|4k|uhd|sd))?\s*)?(?:ch\.?\s*|canale\s*)?(?:25[1-9])(?:\s*(?:hd|fhd|4k|uhd|sd|it|ita))?$/i.test(
      clean
    )
  ) {
    return true;
  }
  if (/^(?:sky\s*sport(?:s)?(?:\s*calcio)?|sky\s*calcio)(?:\s*(?:hd|fhd|4k|uhd))?$/i.test(clean)) {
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
    if (!afterSky || NO_PROGRAMMING_EPG_RE.test(afterSky) || (!parseMatchTeamsOnly(afterSky) && !SPORT_PROGRAM_RE.test(afterSky))) {
      return true;
    }
  }
  return false;
}

export function isExcludedEntertainmentOrCinema(item) {
  if (!item) return true;
  const cat = String(item.category || '');
  const title = String(item.title || '');
  if (CINEMA_ENTERTAINMENT_RE.test(cat)) {
    return !/\b(sport|sports|calcio|dazn|eurosport)\b/i.test(cat);
  }
  if (CINEMA_ENTERTAINMENT_RE.test(title)) {
    return !/\b(sport|sports|calcio|dazn|eurosport)\b/i.test(title);
  }
  return false;
}

export function isFreeToAirChannel(item) {
  if (!item) return false;
  if (isExcludedEntertainmentOrCinema(item)) return false;
  return FREE_TO_AIR_CHANNEL_RE.test(`${item.category || ''} ${item.title || ''}`);
}

export function isSportsChannel(item) {
  if (!item || !item.streamUrl) return false;
  if (isExcludedEntertainmentOrCinema(item)) return false;
  return SPORT_CHANNEL_RE.test(`${item.category || ''} ${item.title || ''}`);
}

export function isLiveSportProgram(epgTitle = '', epgDesc = '', isSportCategoryChannel = false, channelTitle = '') {
  const title = String(epgTitle || '').trim();
  if (!title || isNoProgrammingEpgTitle(title, channelTitle)) return false;
  if (CINEMA_ENTERTAINMENT_RE.test(title)) return false;
  if (NON_LIVE_OR_NON_SPORT_PROGRAM_RE.test(title)) return false;

  // Free-to-Air / generalist channels (NOT in a sports category):
  // STRICTLY require an unmistakable live sport competition/discipline in the EPG title.
  // NEVER treat a generic hyphenated TV show title ("Cash or Trash - Chi offre di più") as a matchup!
  if (!isSportCategoryChannel) {
    return STRICT_FTA_SPORT_PROGRAM_RE.test(title);
  }

  // Dedicated sports channels: check the EPG TITLE itself (never generic channel promo boilerplate in epgDesc).
  const hasMatchup = Boolean(parseMatchTeamsOnly(title));
  const hasSportKeywordInTitle = SPORT_PROGRAM_RE.test(title);
  if (hasMatchup) return true;
  if (hasSportKeywordInTitle) return true;

  // For Sky Sport 251-259 event channels, strictly require an actual matchup or explicit sport event in the TITLE
  if (parseSkySport25xChannel({ title: channelTitle || '', category: '' })) {
    return false;
  }

  return /\b(diretta|live)\b/i.test(title);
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
      return /\bufc\b/i.test(text) ? 'UFC' : '';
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
  /^\s*(?:diretta|live|in\s+diretta|calcio|basket|pallacanestro|volley|pallavolo|rugby|hockey|baseball|handball|pallamano|tennis|golf|sport|serie\s*a\s*(?:enilive|tim|unipolsai|basket|calcio|femminile)?|serie\s*a1(?:\s*tigot[aà]|\s*femminile|\s*volley)?|serie\s*b(?:kt)?|serie\s*c(?:\s*now)?|superlega(?:\s*credem\s*banca)?|lba(?:\s*serie\s*a)?|uefa\s*champions\s*league|champions\s*league|uefa\s*europa\s*league|europa\s*league|conference\s*league|premier\s*league|efl\s*championship|championship|la\s*liga(?:\s*ea\s*sports)?|laliga(?:\s*2)?|2\.\s*bundesliga|bundesliga|ligue\s*[12]|eredivisie|coppa\s*italia(?:\s*frecciarossa)?|supercoppa(?:\s*italiana)?|fa\s*cup|carabao\s*cup|copa\s*del\s*rey|dfb\s*pokal|coupe\s*de\s*france|nba|wnba|eurolega|euroleague|eurocup|liga\s*endesa|acb|cev\s*champions\s*league|vnl|plusliga|sei\s*nazioni|six\s*nations|urc|top\s*14|nhl|nfl|mlb|dazn(?:\s*\d+)?|sky\s*sport(?:\s*(?:uno|calcio|arena|max|action|nba|tennis|f1|motogp|golf|24|25[1-9]))?|sky\s*calcio(?:\s*\d+)?|prime\s*video(?:\s*sport)?|eurosport(?:\s*\d+)?|rai\s*sport(?:\s*\+?\s*hd)?)\s*(?:[:|]|[-–—]\s+)/i;

function cleanMatchTeamToken(raw) {
  let out = String(raw || '').trim();
  for (let i = 0; i < 3; i++) {
    const next = out.replace(LEADING_PREFIX_RE, '').trim();
    if (next === out) break;
    out = next;
  }
  return out
    .replace(/\s*\((?:diretta|live|hd|4k|fhd|uhd|it|ita|eng|es|fr|de)\)\s*/gi, ' ')
    .replace(/\s*\b(?:diretta|live|hd|4k|fhd|uhd)\b\s*$/i, '')
    .replace(/\s+/g, ' ')
    .trim();
}

function parseMatchTeamsOnly(rawText = '') {
  let stripped = String(rawText || '')
    .replace(/\[[^\]]*\]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
  if (!stripped) return null;

  // Strip up to 3 leading competition/channel/sport prefixes delimited by ':', '|', or ' - '
  for (let i = 0; i < 3; i++) {
    const before = stripped;
    stripped = stripped.replace(LEADING_PREFIX_RE, '').trim();
    if (stripped === before) {
      // Also handle generic "Category: Team A - Team B" or "Category | Team A - Team B"
      const colonIdx = stripped.indexOf(':');
      if (colonIdx > 1 && colonIdx < 48) {
        const afterColon = stripped.slice(colonIdx + 1).trim();
        if (/\s+(?:vs\.?|v\.?|–|—|-)\s+/i.test(afterColon)) {
          stripped = afterColon;
          continue;
        }
      }
      const pipeIdx = stripped.indexOf('|');
      if (pipeIdx > 1 && pipeIdx < 48) {
        const afterPipe = stripped.slice(pipeIdx + 1).trim();
        if (/\s+(?:vs\.?|v\.?|–|—|-)\s+/i.test(afterPipe)) {
          stripped = afterPipe;
          continue;
        }
      }
      break;
    }
  }
  if (!stripped) return null;

  const sepMatch = stripped.match(/^([A-Za-zÀ-ÿ0-9.'&\s]{2,34}?)\s+(?:vs\.?|v\.?|–|—|-)\s+([A-Za-zÀ-ÿ0-9.'&\s]{2,34}?)(?:\s*[\(\[|·•,].*)?$/i);
  if (!sepMatch) return null;
  const home = cleanMatchTeamToken(sepMatch[1]);
  const away = cleanMatchTeamToken(sepMatch[2]);
  if (home.length < 2 || away.length < 2) return null;
  if (/^(diretta|live|studio|pre|post|speciale|rubrica|canale|sport|calcio|basket|volley|tg|giornata|turno|serie\s*[abc]|sky\s*sport(?:\s*25[1-9])?|programmazione|nessuna\s+programmazione)$/i.test(home)) return null;
  if (/^(diretta|live|studio|pre|post|speciale|rubrica|canale|sport|calcio|basket|volley|tg|giornata|turno|serie\s*[abc]|sky\s*sport(?:\s*25[1-9])?|programmazione|nessuna\s+programmazione)$/i.test(away)) return null;
  if (home.toLowerCase() === away.toLowerCase()) return null;
  return { homeTeam: home, awayTeam: away };
}

export function parseSportMatchFromText(programTitle = '', channelName = '', categoryName = '') {
  if (isNoProgrammingEpgTitle(programTitle, channelName)) return null;
  const teams = parseMatchTeamsOnly(programTitle) || parseMatchTeamsOnly(channelName);
  if (!teams) return null;
  const titleFirst = `${programTitle} ${channelName}`;
  const combined = `${programTitle} ${channelName} ${categoryName}`;
  const broadcaster = detectBroadcaster(channelName, categoryName, programTitle);
  // Detect sportSlug FIRST from title+channel, falling back to category; infer football only if
  // both teams are unambiguous football clubs when sport is still 'other'.
  let sportSlug = detectSportSlug(titleFirst);
  if (sportSlug === 'other') {
    sportSlug = detectSportSlug(combined);
  }
  if (sportSlug === 'other') {
    const hNorm = normalizeTeamKey(teams.homeTeam);
    const aNorm = normalizeTeamKey(teams.awayTeam);
    const fbAliases = TEAM_SEARCH_ALIASES_BY_SPORT.football || {};
    const hStrip = stripClubAffixes(hNorm);
    const aStrip = stripClubAffixes(aNorm);
    const bAliases = TEAM_SEARCH_ALIASES_BY_SPORT.basketball || {};
    const vAliases = TEAM_SEARCH_ALIASES_BY_SPORT.volleyball || {};
    if ((bAliases[hNorm] || bAliases[hStrip]) && (bAliases[aNorm] || bAliases[aStrip])) {
      sportSlug = 'basketball';
    } else if ((vAliases[hNorm] || vAliases[hStrip]) && (vAliases[aNorm] || vAliases[aStrip])) {
      sportSlug = 'volleyball';
    } else if (
      (fbAliases[hNorm] || fbAliases[hStrip] || CLUB_COLORS[hNorm] || CLUB_COLORS[hStrip]) &&
      (fbAliases[aNorm] || fbAliases[aStrip] || CLUB_COLORS[aNorm] || CLUB_COLORS[aStrip])
    ) {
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
 * Strictly sport-scoped official competition badges.
 * ZERO cross-sport contamination:
 *  - Football badges ONLY resolve when `sportSlug === 'football'`
 *  - Winter / Skiing / Swimming / Athletics / Cycling / Unknown sports NEVER return Football/other logos
 *  - No default/guess league logos when the competition label doesn't explicitly match that league
 */
export function instantCompetitionBadges(competitionLabel = '', broadcaster = 'OTHER', sportSlug = '') {
  const upper = String(competitionLabel || '').toUpperCase().trim();
  const s = String(sportSlug || '').toLowerCase().trim();

  if (!upper || UNSUPPORTED_LOGO_SPORTS.has(s)) {
    return { light: '', dark: '' };
  }

  // Basketball ONLY
  if (s === 'basketball') {
    if (upper.includes('WNBA')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/wnba.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/wnba.png' };
    if (upper.includes('NBA')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/nba.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/nba.png' };
    if (upper.includes('EUROLEGA') || upper.includes('EUROLEAGUE')) return { light: 'https://media.api-sports.io/basketball/leagues/120.png', dark: '' };
    if (upper.includes('EUROCUP')) return { light: 'https://media.api-sports.io/basketball/leagues/194.png', dark: '' };
    if (upper.includes('LBA') || upper.includes('SERIE A')) return { light: 'https://media.api-sports.io/basketball/leagues/52.png', dark: '' };
    if (upper.includes('ACB')) return { light: 'https://media.api-sports.io/basketball/leagues/117.png', dark: '' };
    if (upper.includes('BCL')) return { light: 'https://media.api-sports.io/basketball/leagues/202.png', dark: '' };
    return { light: '', dark: '' };
  }

  // Volleyball ONLY
  if (s === 'volleyball') {
    if (upper.includes('CEV VOLLEY') || upper.includes('CEV CUP')) return { light: 'https://media.api-sports.io/volleyball/leagues/248.png', dark: '' };
    if (upper.includes('VNL')) return { light: 'https://media.api-sports.io/volleyball/leagues/180.png', dark: '' };
    if (upper.includes('SERIE A1')) return { light: 'https://media.api-sports.io/volleyball/leagues/98.png', dark: '' };
    if (upper.includes('PLUSLIGA')) return { light: 'https://media.api-sports.io/volleyball/leagues/113.png', dark: '' };
    if (upper.includes('SUPERLEGA') || upper.includes('SERIE A')) return { light: 'https://media.api-sports.io/volleyball/leagues/97.png', dark: '' };
    return { light: '', dark: '' };
  }

  // Golf ONLY
  if (s === 'golf') {
    if (upper.includes('LPGA')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/lpga.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/lpga.png' };
    if (upper.includes('LIV GOLF')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/liv.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/liv.png' };
    if (upper.includes('DP WORLD') || upper.includes('EUROPEAN TOUR')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/eur.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/eur.png' };
    if (upper.includes('PGA') || upper.includes('MASTERS') || upper.includes('RYDER') || upper.includes('THE OPEN')) {
      return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/pga.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/pga.png' };
    }
    return { light: '', dark: '' };
  }

  // Tennis ONLY
  if (s === 'tennis') {
    if (upper.includes('WTA')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/wta.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/wta.png' };
    if (upper.includes('ATP')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/atp.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/atp.png' };
    return { light: '', dark: '' };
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
  if (s === 'afl') {
    return upper.includes('AFL') ? { light: 'https://media.api-sports.io/afl/leagues/1.png', dark: '' } : { light: '', dark: '' };
  }

  // Rugby ONLY
  if (s === 'rugby') {
    if (upper.includes('6 NAZIONI') || upper.includes('SIX NATIONS')) return { light: 'https://media.api-sports.io/rugby/leagues/51.png', dark: '' };
    if (upper.includes('URC')) return { light: 'https://media.api-sports.io/rugby/leagues/76.png', dark: '' };
    if (upper.includes('TOP 14')) return { light: 'https://media.api-sports.io/rugby/leagues/16.png', dark: '' };
    if (upper.includes('PREMIERSHIP')) return { light: 'https://media.api-sports.io/rugby/leagues/13.png', dark: '' };
    if (upper.includes('RUGBY CHAMPIONS')) return { light: 'https://media.api-sports.io/rugby/leagues/54.png', dark: '' };
    if (upper.includes('RUGBY CHALLENGE')) return { light: 'https://media.api-sports.io/rugby/leagues/55.png', dark: '' };
    return { light: '', dark: '' };
  }

  // Handball ONLY
  if (s === 'handball') {
    return upper.includes('HANDBALL') || upper.includes('EHF')
      ? { light: 'https://media.api-sports.io/handball/leagues/39.png', dark: '' }
      : { light: '', dark: '' };
  }

  // Motorsport ONLY (NEVER show F1 logo for MotoGP / Superbike / Rally!)
  if (s === 'motorsport' || s === 'formula-1') {
    if (upper === 'F1' || upper.includes('FORMULA 1')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/f1.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/f1.png' };
    if (upper.includes('NASCAR')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/nascar.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/nascar.png' };
    if (upper.includes('INDYCAR')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/irl.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/irl.png' };
    return { light: '', dark: '' };
  }

  // Combat ONLY
  if (s === 'mma') {
    return upper.includes('UFC')
      ? { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/ufc.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/ufc.png' }
      : { light: '', dark: '' };
  }

  // Football ONLY (strictly gated so non-football events NEVER get Football competition badges!)
  if (s !== 'football') return { light: '', dark: '' };

  if (upper.includes('SERIE A FEMMINILE')) return { light: 'https://media.api-sports.io/football/leagues/139.png', dark: '' };
  if (upper.includes('PRIMAVERA')) return { light: 'https://media.api-sports.io/football/leagues/705.png', dark: '' };
  if (upper.includes('SERIE A')) return { light: 'https://media.api-sports.io/football/leagues/135.png', dark: '' };
  if (upper.includes('SERIE B')) return { light: 'https://media.api-sports.io/football/leagues/136.png', dark: '' };
  if (upper.includes('COPPA ITALIA')) return { light: 'https://media.api-sports.io/football/leagues/137.png', dark: '' };
  if (upper.includes('SERIE C')) return { light: 'https://media.api-sports.io/football/leagues/138.png', dark: '' };
  if (upper.includes('UEFA SUPER CUP')) return { light: 'https://media.api-sports.io/football/leagues/531.png', dark: '' };
  if (upper.includes('SUPERCOPPA')) return { light: 'https://media.api-sports.io/football/leagues/547.png', dark: '' };
  if (upper.includes('CHALLENGER PRO')) return { light: 'https://media.api-sports.io/football/leagues/145.png', dark: '' };
  if (upper.includes('PRO LEAGUE')) return { light: 'https://media.api-sports.io/football/leagues/144.png', dark: '' };
  if (upper.includes('EERSTE DIVISIE')) return { light: 'https://media.api-sports.io/football/leagues/89.png', dark: '' };
  if (upper.includes('KNVB BEKER')) return { light: 'https://media.api-sports.io/football/leagues/90.png', dark: '' };
  if (upper.includes('EREDIVISIE')) return { light: 'https://media.api-sports.io/football/leagues/88.png', dark: '' };
  if (upper.includes('PREMIER')) return { light: 'https://media.api-sports.io/football/leagues/39.png', dark: 'https://a.espncdn.com/i/leaguelogos/soccer/500-dark/23.png' };
  if (upper.includes('CHAMPIONSHIP')) return { light: 'https://media.api-sports.io/football/leagues/40.png', dark: '' };
  if (upper.includes('LEAGUE ONE')) return { light: 'https://media.api-sports.io/football/leagues/41.png', dark: '' };
  if (upper.includes('LEAGUE TWO')) return { light: 'https://media.api-sports.io/football/leagues/42.png', dark: '' };
  if (upper.includes('FA CUP')) return { light: 'https://media.api-sports.io/football/leagues/45.png', dark: '' };
  if (upper.includes('CARABAO')) return { light: 'https://media.api-sports.io/football/leagues/48.png', dark: '' };
  if (upper.includes('CHAMPIONS')) return { light: 'https://media.api-sports.io/football/leagues/2.png', dark: 'https://a.espncdn.com/i/leaguelogos/soccer/500-dark/2.png' };
  if (upper.includes('EUROPA')) return { light: 'https://media.api-sports.io/football/leagues/3.png', dark: '' };
  if (upper.includes('CONFERENCE')) return { light: 'https://media.api-sports.io/football/leagues/848.png', dark: '' };
  if (upper.includes('LALIGA 2')) return { light: 'https://media.api-sports.io/football/leagues/141.png', dark: '' };
  if (upper.includes('LALIGA') || upper.includes('LA LIGA')) return { light: 'https://media.api-sports.io/football/leagues/140.png', dark: 'https://a.espncdn.com/i/leaguelogos/soccer/500-dark/15.png' };
  if (upper.includes('COPA DEL REY')) return { light: 'https://media.api-sports.io/football/leagues/143.png', dark: '' };
  if (upper.includes('2. BUNDESLIGA')) return { light: 'https://media.api-sports.io/football/leagues/79.png', dark: '' };
  if (upper.includes('AUSTRIAN BUNDESLIGA')) return { light: 'https://media.api-sports.io/football/leagues/218.png', dark: '' };
  if (upper.includes('BUNDESLIGA')) return { light: 'https://media.api-sports.io/football/leagues/78.png', dark: 'https://a.espncdn.com/i/leaguelogos/soccer/500-dark/10.png' };
  if (upper.includes('DFB POKAL')) return { light: 'https://media.api-sports.io/football/leagues/81.png', dark: '' };
  if (upper.includes('LIGUE 2')) return { light: 'https://media.api-sports.io/football/leagues/62.png', dark: '' };
  if (upper.includes('LIGUE 1')) return { light: 'https://media.api-sports.io/football/leagues/61.png', dark: 'https://a.espncdn.com/i/leaguelogos/soccer/500-dark/9.png' };
  if (upper.includes('COUPE DE FRANCE')) return { light: 'https://media.api-sports.io/football/leagues/66.png', dark: '' };
  if (upper.includes('PORTUGAL')) return { light: 'https://media.api-sports.io/football/leagues/94.png', dark: '' };
  if (upper.includes('SCOTTISH')) return { light: 'https://media.api-sports.io/football/leagues/179.png', dark: '' };
  if (upper.includes('SUPER LIG')) return { light: 'https://media.api-sports.io/football/leagues/203.png', dark: '' };
  if (upper.includes('SWISS')) return { light: 'https://media.api-sports.io/football/leagues/207.png', dark: '' };
  if (upper.includes('GREEK')) return { light: 'https://media.api-sports.io/football/leagues/197.png', dark: '' };
  if (upper.includes('DANISH')) return { light: 'https://media.api-sports.io/football/leagues/119.png', dark: '' };
  if (upper.includes('EKSTRAKLASA')) return { light: 'https://media.api-sports.io/football/leagues/106.png', dark: '' };
  if (upper.includes('ELITESERIEN')) return { light: 'https://media.api-sports.io/football/leagues/103.png', dark: '' };
  if (upper.includes('ALLSVENSKAN')) return { light: 'https://media.api-sports.io/football/leagues/113.png', dark: '' };
  if (upper.includes('BRASILEIRAO')) return { light: 'https://media.api-sports.io/football/leagues/71.png', dark: '' };
  if (upper.includes('ARGENTINA')) return { light: 'https://media.api-sports.io/football/leagues/128.png', dark: '' };
  if (upper.includes('LIGA MX')) return { light: 'https://media.api-sports.io/football/leagues/262.png', dark: '' };
  if (upper.includes('J1 LEAGUE')) return { light: 'https://media.api-sports.io/football/leagues/98.png', dark: '' };
  if (upper.includes('A-LEAGUE')) return { light: 'https://media.api-sports.io/football/leagues/188.png', dark: '' };
  if (upper.includes('MLS') || broadcaster === 'APPLE_TV_MLS') return { light: 'https://media.api-sports.io/football/leagues/253.png', dark: 'https://a.espncdn.com/i/leaguelogos/soccer/500-dark/19.png' };
  if (upper.includes('SAUDI')) return { light: 'https://media.api-sports.io/football/leagues/307.png', dark: '' };
  if (upper.includes('LIBERTADORES')) return { light: 'https://media.api-sports.io/football/leagues/13.png', dark: '' };
  if (upper.includes('SUDAMERICANA')) return { light: 'https://media.api-sports.io/football/leagues/11.png', dark: '' };
  if (upper.includes('CLUB WORLD CUP')) return { light: 'https://media.api-sports.io/football/leagues/15.png', dark: '' };
  if (upper.includes('COPA AMERICA')) return { light: 'https://media.api-sports.io/football/leagues/9.png', dark: '' };
  if (upper.includes('AFCON')) return { light: 'https://media.api-sports.io/football/leagues/6.png', dark: '' };
  if (upper.includes('NATIONS LEAGUE')) return { light: 'https://media.api-sports.io/football/leagues/5.png', dark: '' };
  if (upper === 'MONDIALI' || upper.includes('FIFA WORLD CUP')) return { light: 'https://media.api-sports.io/football/leagues/1.png', dark: '' };
  if (upper === 'EURO' || upper.includes('UEFA EURO')) return { light: 'https://media.api-sports.io/football/leagues/4.png', dark: '' };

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
    if (!ch || !ch.streamUrl || isExcludedEntertainmentOrCinema(ch)) continue;

    const epg = epgMap ? epgMap.get(ch.id) : null;
    const hasLiveEpg = Boolean(epg && epg.nowTitle && epg.isLive !== false && !isNoProgrammingEpgTitle(epg.nowTitle, ch.title));
    // Verify sport compatibility so a Football event NEVER attaches to a Basket/Volley/Ski/Tennis channel!
    const channelSport = detectSportSlug(`${hasLiveEpg ? epg.nowTitle : ''} ${ch.title} ${ch.category}`);
    if (channelSport !== 'other' && channelSport !== eventSport) continue;

    const epgHay = hasLiveEpg ? normalizeTeamKey(epg.nowTitle) : '';
    const chHay = normalizeTeamKey(`${ch.title} ${ch.category}`);
    let score = 0;

    if (hasLiveEpg && epgHay) {
      const epgHome = homeTokens.some((t) => epgHay.includes(t));
      const epgAway = awayTokens.some((t) => epgHay.includes(t));
      if (epgHome && epgAway) {
        score += 240;
      } else if ((epgHome || epgAway) && leagueNorm && epgHay.includes(leagueNorm)) {
        score += 130;
      } else if (epgHome || epgAway) {
        if (isLiveSportProgram(epg.nowTitle, epg.description, isSportsChannel(ch), ch.title)) {
          score += 95;
        }
      }
    }

    const chHome = homeTokens.some((t) => chHay.includes(t));
    const chAway = awayTokens.some((t) => chHay.includes(t));
    if (chHome && chAway && isSportsChannel(ch)) {
      score += 180;
    }

    if (score > bestScore) {
      bestScore = score;
      bestChannel = ch;
    }
  }

  return bestScore >= 95 ? bestChannel : null;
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

// ── API-Sports Fetch Helpers (Rate-Limit Safe & Free-Plan Aware) ────────────
let apiSportsCooldownUntil = 0;
let apiSportsInFlightCount = 0;
const apiSportsQueue = [];
const preferredSeasonBySport = new Map();

function enqueueApiSportsTask(fn) {
  return new Promise((resolve, reject) => {
    const run = async () => {
      apiSportsInFlightCount++;
      try {
        resolve(await fn());
      } catch (e) {
        reject(e);
      } finally {
        apiSportsInFlightCount--;
        if (apiSportsQueue.length > 0 && apiSportsInFlightCount < 2) {
          const next = apiSportsQueue.shift();
          next();
        }
      }
    };
    if (apiSportsInFlightCount < 2) {
      run();
    } else {
      apiSportsQueue.push(run);
    }
  });
}

async function fetchApiSportsJson(url, apiKey) {
  if (!apiKey) return null;
  if (Date.now() < apiSportsCooldownUntil) {
    return { response: [], _rateLimited: true };
  }
  return enqueueApiSportsTask(async () => {
    if (Date.now() < apiSportsCooldownUntil) {
      return { response: [], _rateLimited: true };
    }
    const resp = await fetch(url, {
      method: 'GET',
      headers: {
        'x-apisports-key': apiKey,
      },
    });
    if (resp.status === 429) {
      apiSportsCooldownUntil = Date.now() + 62_000;
      return { response: [], _rateLimited: true };
    }
    if (!resp.ok) throw new Error(`API-Sports HTTP ${resp.status}`);
    const json = await resp.json();
    const errs = json && json.errors && !Array.isArray(json.errors) ? json.errors : null;
    if (errs) {
      if (errs.rateLimit || errs.requests) {
        apiSportsCooldownUntil = Date.now() + 62_000;
        return { ...json, response: Array.isArray(json.response) ? json.response : [], _rateLimited: true };
      }
      if (errs.plan || errs.season) {
        return { ...json, response: [], _planError: true };
      }
    }
    return json;
  });
}

function formatTimeHHMM(isoOrTimestamp) {
  try {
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

function parseFootballStatus(statusObj) {
  const short = String(statusObj?.short || '').toUpperCase();
  const elapsed = Number(statusObj?.elapsed);
  const liveShorts = new Set(['1H', '2H', 'HT', 'ET', 'BT', 'P', 'LIVE', 'INT']);
  const finishedShorts = new Set(['FT', 'AET', 'PEN']);
  const isLive = liveShorts.has(short);
  const isFinished = finishedShorts.has(short);

  let statusLabel = '';
  let progress = 0;
  if (short === 'HT') {
    statusLabel = 'INT';
    progress = 0.5;
  } else if (isLive && Number.isFinite(elapsed) && elapsed > 0) {
    statusLabel = `${elapsed}'`;
    progress = Math.max(0.08, Math.min(0.98, elapsed / 95));
  } else if (isLive) {
    statusLabel = 'LIVE';
    progress = 0.35;
  } else if (isFinished) {
    statusLabel = short;
    progress = 1;
  }
  return { short, isLive, isFinished, statusLabel, progress };
}

function normalizeApiSportsFootballFixture(entry) {
  if (!entry || !entry.fixture || !entry.teams || !entry.league) return null;
  const fx = entry.fixture;
  const lg = entry.league;
  const home = entry.teams.home || {};
  const away = entry.teams.away || {};
  const goals = entry.goals || {};
  const st = parseFootballStatus(fx.status);

  const kickoffTime = formatTimeHHMM(fx.date || fx.timestamp);
  const leagueId = Number(lg.id) || 0;
  const leagueName = String(lg.name || 'Calcio').trim();
  const leagueLogo =
    (typeof lg.logo === 'string' && lg.logo.startsWith('http') ? lg.logo : '') ||
    (leagueId > 0 ? `https://media.api-sports.io/football/leagues/${leagueId}.png` : '');

  const homeName = String(home.name || 'Casa').trim();
  const awayName = String(away.name || 'Ospite').trim();
  const homeLogo =
    (typeof home.logo === 'string' && home.logo.startsWith('http') ? home.logo : '') ||
    (home.id ? `https://media.api-sports.io/football/teams/${home.id}.png` : '');
  const awayLogo =
    (typeof away.logo === 'string' && away.logo.startsWith('http') ? away.logo : '') ||
    (away.id ? `https://media.api-sports.io/football/teams/${away.id}.png` : '');

  const hasScore = goals.home !== null && goals.home !== undefined && goals.away !== null && goals.away !== undefined;
  const priority = (st.isLive ? 500 : st.isFinished ? 0 : 120) + (FEATURED_FOOTBALL_LEAGUE_PRIORITY[leagueId] || 15);
  const stageStyle = leagueId === 2 || leagueId === 3 || leagueId === 848 || leagueId === 39 || leagueId === 78 ? 'network' : 'split';

  return {
    id: `apisports_fb_${fx.id}`,
    source: 'api-sports',
    sport: 'Calcio',
    sportSlug: 'football',
    leagueId,
    leagueName,
    competitionLabel: leagueName.toUpperCase(),
    leagueCountry: String(lg.country || ''),
    leagueLogo,
    homeTeam: homeName,
    awayTeam: awayName,
    homeLogo,
    awayLogo,
    isLive: st.isLive,
    isFinished: st.isFinished,
    statusLabel: st.statusLabel || kickoffTime || 'OGGI',
    kickoffTime,
    scoreText: hasScore && (st.isLive || st.isFinished) ? `${goals.home} - ${goals.away}` : '',
    progress: st.progress,
    stageStyle,
    broadcasterHint: leagueId === 2 || leagueId === 39 ? 'SKY' : leagueId === 135 ? 'DAZN' : 'OTHER',
    priority,
  };
}

/**
 * Generic API-Sports v1 normalizer supporting Basketball, Volleyball, Rugby, Hockey,
 * American Football, Baseball, Handball, and AFL games!
 */
function normalizeApiSportsGenericGame(entry, sportSlug, sportDisplay) {
  if (!entry || !entry.teams || !entry.league) return null;
  const statusShort = String(entry.status?.short || '').toUpperCase();
  const finishedSet = new Set(['FT', 'AOT', 'AP', 'POST', 'CANC', 'ABD', 'AWD', 'WO', 'ENDED']);
  if (finishedSet.has(statusShort)) return null;
  const liveSet = new Set(['Q1', 'Q2', 'Q3', 'Q4', 'OT', 'BT', 'HT', 'S1', 'S2', 'S3', 'S4', 'S5', '1H', '2H', 'P1', 'P2', 'P3', 'IN1', 'IN2', 'IN3', 'IN4', 'IN5', 'IN6', 'IN7', 'IN8', 'IN9', 'LIVE', '1', '2', '3', '4']);
  const isLive = liveSet.has(statusShort) || /^IN\d+$/i.test(statusShort);

  const lg = entry.league || {};
  const home = entry.teams.home || {};
  const away = entry.teams.away || {};
  const kickoffTime = formatTimeHHMM(entry.date || entry.timestamp);
  const leagueName = String(lg.name || sportDisplay).trim();
  const leagueId = Number(lg.id) || 0;
  const leagueLogo =
    (typeof lg.logo === 'string' && lg.logo.startsWith('http') ? lg.logo : '') ||
    (leagueId > 0 ? `https://media.api-sports.io/${sportSlug}/leagues/${leagueId}.png` : '');
  const homeLogo =
    (typeof home.logo === 'string' && home.logo.startsWith('http') ? home.logo : '') ||
    (home.id ? `https://media.api-sports.io/${sportSlug}/teams/${home.id}.png` : '');
  const awayLogo =
    (typeof away.logo === 'string' && away.logo.startsWith('http') ? away.logo : '') ||
    (away.id ? `https://media.api-sports.io/${sportSlug}/teams/${away.id}.png` : '');

  return {
    id: `apisports_${sportSlug}_${entry.id || `${home.id}_${away.id}`}`,
    source: 'api-sports',
    sport: sportDisplay,
    sportSlug,
    leagueId,
    leagueName,
    competitionLabel: leagueName.toUpperCase(),
    leagueCountry: String(entry.country?.name || ''),
    leagueLogo,
    homeTeam: String(home.name || '').trim(),
    awayTeam: String(away.name || '').trim(),
    homeLogo,
    awayLogo,
    isLive,
    isFinished: false,
    statusLabel: isLive ? statusShort || 'LIVE' : kickoffTime || 'OGGI',
    kickoffTime,
    scoreText: '',
    progress: isLive ? 0.5 : 0,
    stageStyle: 'network',
    broadcasterHint: leagueName.toUpperCase().includes('NBA') ? 'SKY' : 'DAZN',
    priority: (isLive ? 450 : 90) + 25,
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
        displayName: ev.homeTeam,
      });
    }
    if (ev.awayTeam && ev.awayLogo) {
      storeTeamRecord(sport, [ev.awayTeam], {
        logo: ev.awayLogo,
        leagueLogo: ev.leagueLogo || '',
        leagueName: ev.leagueName || '',
        displayName: ev.awayTeam,
      });
    }
    if (ev.leagueName && ev.leagueLogo) {
      const lk = `${sport}:${normalizeTeamKey(ev.leagueName)}`;
      if (!leagueArtworkCache.has(lk)) {
        leagueArtworkCache.set(lk, { light: ev.leagueLogo, dark: '', name: ev.leagueName, ts: Date.now() });
      }
    }
  }
}

// ── ESPN Zero-Quota Multi-Sport Directory & Live Scoreboards ────────────────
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
      const espnLeagueLogo = (Array.isArray(leagueNode?.logos) && leagueNode.logos[0]?.href) || '';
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
        leagueArtworkCache.set(`${sportSlug}:${normalizeTeamKey(leagueName)}`, {
          light: leagueLogo,
          dark: '',
          name: leagueName,
          ts: Date.now(),
        });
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
            leagueId: 0,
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

// ── API-Sports On-Demand Team & League Resolvers (Strictly Sport-Scoped) ────
function resolveApiSportsLeagueIdForLabel(competitionLabel = '', sportSlug = '') {
  const upper = String(competitionLabel || '').toUpperCase().trim();
  if (!upper) return null;

  if (sportSlug === 'basketball') {
    if (upper.includes('WNBA')) return 13;
    if (upper.includes('NBA')) return 12;
    if (upper.includes('EUROLEGA') || upper.includes('EUROLEAGUE')) return 120;
    if (upper.includes('EUROCUP')) return 194;
    if (upper.includes('LBA') || upper.includes('SERIE A')) return 52;
    if (upper.includes('ACB')) return 117;
    if (upper.includes('BCL')) return 202;
    return null;
  }
  if (sportSlug === 'volleyball') {
    if (upper.includes('CEV VOLLEY') || upper.includes('CEV CUP')) return 248;
    if (upper.includes('VNL')) return 180;
    if (upper.includes('SERIE A1')) return 98;
    if (upper.includes('PLUSLIGA')) return 113;
    if (upper.includes('SUPERLEGA') || upper.includes('SERIE A')) return 97;
    return null;
  }
  if (sportSlug === 'rugby') {
    if (upper.includes('6 NAZIONI') || upper.includes('SIX NATIONS')) return 51;
    if (upper.includes('URC')) return 76;
    if (upper.includes('TOP 14')) return 16;
    if (upper.includes('PREMIERSHIP')) return 13;
    if (upper.includes('CHAMPIONS')) return 54;
    return null;
  }
  if (sportSlug === 'hockey') return upper.includes('NHL') ? 57 : null;
  if (sportSlug === 'american-football') return upper.includes('NFL') ? 1 : null;
  if (sportSlug === 'baseball') return upper.includes('MLB') ? 1 : null;
  if (sportSlug === 'handball') return upper.includes('HANDBALL') || upper.includes('EHF') ? 39 : null;
  if (sportSlug === 'afl') return upper.includes('AFL') ? 1 : null;
  if (sportSlug !== 'football') return null;

  const match = ESPN_FOOTBALL_LEAGUES.find((l) => upper.includes(l.label));
  if (match) return match.apiId;
  if (upper.includes('SERIE C')) return 138;
  if (upper.includes('COPPA ITALIA')) return 137;
  if (upper.includes('SUPERCOPPA')) return 547;
  if (upper.includes('FA CUP')) return 45;
  if (upper.includes('CARABAO')) return 48;
  if (upper.includes('COPA DEL REY')) return 143;
  if (upper.includes('DFB POKAL')) return 81;
  if (upper.includes('COUPE DE FRANCE')) return 66;
  return null;
}

async function ensureApiSportsLeagueRosterLoaded(sportSlug, leagueId, apiKey) {
  if (!apiKey || !leagueId || !TEAM_SPORT_SLUGS.has(sportSlug)) return;
  const baseUrl = API_SPORTS_BASE_URLS[sportSlug];
  if (!baseUrl) return;
  const cacheKey = `${sportSlug}:${leagueId}`;
  if (loadedApiSportsRosters.has(cacheKey)) return;
  if (inFlightApiSportsRosters.has(cacheKey)) return await inFlightApiSportsRosters.get(cacheKey);

  const p = (async () => {
    try {
      const nowYear = new Date().getFullYear();
      const currentSeason = new Date().getMonth() >= 6 ? nowYear : nowYear - 1;
      const savedSeason = preferredSeasonBySport.get(sportSlug);
      // Prioritize Free Plan supported seasons (2024, 2023) FIRST so we don't waste quota on plan-rejected years
      const baseSeasons = sportSlug === 'football'
        ? ['2024', '2023', String(currentSeason)]
        : ['2023-2024', '2024-2025', '2024', `${currentSeason}-${currentSeason + 1}`];
      const seasons = Array.from(new Set(savedSeason ? [savedSeason, ...baseSeasons] : baseSeasons));

      for (let sIdx = 0; sIdx < seasons.length; sIdx++) {
        const season = seasons[sIdx];
        const json = await fetchApiSportsJson(`${baseUrl}/teams?league=${leagueId}&season=${encodeURIComponent(season)}`, apiKey).catch(() => null);
        if (json?._rateLimited) return;
        const list = Array.isArray(json?.response) ? json.response : [];
        if (list.length === 0) continue;

        preferredSeasonBySport.set(sportSlug, season);
        const leagueLogo = `https://media.api-sports.io/${sportSlug}/leagues/${leagueId}.png`;
        for (let i = 0; i < list.length; i++) {
          const item = list[i];
          const t = item?.team || item;
          if (!t || !t.name) continue;
          const logo =
            (typeof t.logo === 'string' && t.logo.startsWith('http') ? t.logo : '') ||
            (t.id ? `https://media.api-sports.io/${sportSlug}/teams/${t.id}.png` : '');
          if (!logo) continue;
          storeTeamRecord(sportSlug, [t.name], {
            logo,
            leagueLogo,
            displayName: t.name,
          });
        }
        loadedApiSportsRosters.add(cacheKey);
        return;
      }
    } catch {
      // Ignore API-Sports network/plan error
    } finally {
      inFlightApiSportsRosters.delete(cacheKey);
    }
  })();

  inFlightApiSportsRosters.set(cacheKey, p);
  return await p;
}

async function searchTeamViaApiSports(teamName, sportSlug, apiKey) {
  if (!apiKey || !teamName || teamName.length < 3 || !TEAM_SPORT_SLUGS.has(sportSlug)) return null;
  const baseUrl = API_SPORTS_BASE_URLS[sportSlug];
  if (!baseUrl) return null;

  const norm = normalizeTeamKey(teamName);
  const stripped = stripClubAffixes(norm);
  const aliasList = getSportTeamAliases(sportSlug, norm, stripped);
  const queries = Array.from(new Set([aliasList[0], teamName, stripped].filter((q) => q && q.length >= 3))).slice(0, 2);

  for (let qi = 0; qi < queries.length; qi++) {
    const q = queries[qi];
    const json = await fetchApiSportsJson(`${baseUrl}/teams?search=${encodeURIComponent(q)}`, apiKey).catch(() => null);
    if (json?._rateLimited) return null;
    const list = Array.isArray(json?.response) ? json.response : [];
    if (list.length === 0) continue;

    let best = null;
    let bestScore = 0;
    for (let i = 0; i < list.length; i++) {
      const item = list[i];
      const t = item?.team || item;
      if (!t || !t.name) continue;
      const logo =
        (typeof t.logo === 'string' && t.logo.startsWith('http') ? t.logo : '') ||
        (t.id ? `https://media.api-sports.io/${sportSlug}/teams/${t.id}.png` : '');
      if (!logo) continue;
      const sc = Math.max(scoreTeamCandidate(teamName, t.name), scoreTeamCandidate(q, t.name));
      if (sc > bestScore) {
        bestScore = sc;
        best = {
          logo,
          displayName: t.name,
          leagueLogo: '',
          leagueName: '',
        };
      }
    }
    if (best && bestScore >= 88) {
      storeTeamRecord(sportSlug, [teamName, best.displayName], best);
      return best;
    }
  }
  return null;
}

function scoreLeagueCandidate(queryRaw, candidateRaw) {
  const qNorm = normalizeTeamKey(queryRaw);
  const cNorm = normalizeTeamKey(candidateRaw);
  if (!qNorm || !cNorm) return 0;
  if (qNorm === cNorm) return 100;
  if (cNorm.includes(qNorm) && qNorm.length >= 4) return 80;
  if (qNorm.includes(cNorm) && cNorm.length >= 4) return 75;
  const qWords = qNorm.split(' ').filter((w) => w.length >= 3);
  const cWords = cNorm.split(' ').filter((w) => w.length >= 3);
  if (qWords.length > 0 && qWords.every((w) => cWords.includes(w))) return 70;
  return 0;
}

async function searchLeagueViaApiSports(competitionLabel, sportSlug, apiKey) {
  if (!apiKey || !competitionLabel || competitionLabel.length < 3 || !TEAM_SPORT_SLUGS.has(sportSlug)) return null;
  const baseUrl = API_SPORTS_BASE_URLS[sportSlug];
  if (!baseUrl) return null;

  const lk = `${sportSlug}:${normalizeTeamKey(competitionLabel)}`;
  if (leagueArtworkCache.has(lk)) return leagueArtworkCache.get(lk);
  if (inFlightLeagueLookups.has(lk)) return await inFlightLeagueLookups.get(lk);

  const p = (async () => {
    try {
      const json = await fetchApiSportsJson(`${baseUrl}/leagues?search=${encodeURIComponent(competitionLabel)}`, apiKey).catch(() => null);
      if (json?._rateLimited) return null;
      const list = Array.isArray(json?.response) ? json.response : [];
      let best = null;
      let bestScore = 0;
      for (let i = 0; i < list.length; i++) {
        const lg = list[i]?.league || list[i];
        if (!lg || !lg.name) continue;
        const logo =
          (typeof lg.logo === 'string' && lg.logo.startsWith('http') ? lg.logo : '') ||
          (lg.id ? `https://media.api-sports.io/${sportSlug}/leagues/${lg.id}.png` : '');
        if (!logo) continue;
        const sc = scoreLeagueCandidate(competitionLabel, lg.name);
        if (sc > bestScore) {
          bestScore = sc;
          best = { light: logo, dark: '', name: lg.name, ts: Date.now() };
        }
      }
      if (best && bestScore >= 70) {
        leagueArtworkCache.set(lk, best);
        schedulePersistArtworkCache();
        return best;
      }
      return null;
    } finally {
      inFlightLeagueLookups.delete(lk);
    }
  })();

  inFlightLeagueLookups.set(lk, p);
  return await p;
}

function preferredEspnLeaguesForCard(competitionLabel = '', sportSlug = '') {
  if (sportSlug === 'basketball') {
    const upper = String(competitionLabel || '').toUpperCase();
    // Only search NBA/WNBA ESPN directories for NBA/WNBA games (not Italian LBA/EuroLeague!)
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
      logo: `https://media.api-sports.io/football/leagues/${l.apiId}.png`,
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
      const apiKey = getApiSportsKey();
      const espnQueue = preferredEspnLeaguesForCard(competitionLabel, sportSlug);

      // 1) Fast zero-quota ESPN primary batch (first 4 matching leagues) to preserve API-Sports Free Plan quota
      const primaryChunk = espnQueue.slice(0, 4).filter((l) => !loadedEspnRosters.has(`${l.sportPath}/${l.slug}`));
      if (primaryChunk.length > 0) {
        await Promise.all(
          primaryChunk.map((l) => ensureEspnLeagueRosterLoaded(l.sportPath, l.slug, l.sportSlug, l.logo, l.name))
        );
        const fastHit = lookupCachedTeamRecord(teamName, sportSlug);
        if (fastHit && fastHit.logo) return fastHit;
      }

      // 2) API-Sports strictly on THAT exact sport (league roster + direct /teams?search=...)
      if (apiKey) {
        const leagueId = resolveApiSportsLeagueIdForLabel(competitionLabel, sportSlug);
        if (leagueId) {
          await ensureApiSportsLeagueRosterLoaded(sportSlug, leagueId, apiKey);
          const afterRoster = lookupCachedTeamRecord(teamName, sportSlug);
          if (afterRoster && afterRoster.logo) return afterRoster;
        }
        const directApi = await searchTeamViaApiSports(teamName, sportSlug, apiKey);
        if (directApi && directApi.logo) return directApi;
      }

      // 3) Remaining zero-quota ESPN League Directories strictly for THAT sport
      const BATCH = 4;
      for (let i = 4; i < espnQueue.length; i += BATCH) {
        const chunk = espnQueue.slice(i, i + BATCH).filter((l) => !loadedEspnRosters.has(`${l.sportPath}/${l.slug}`));
        if (chunk.length > 0) {
          await Promise.all(
            chunk.map((l) => ensureEspnLeagueRosterLoaded(l.sportPath, l.slug, l.sportSlug, l.logo, l.name))
          );
        }
        const hit = lookupCachedTeamRecord(teamName, sportSlug);
        if (hit && hit.logo) return hit;
      }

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
      const apiKey = getApiSportsKey();
      const instantBadges = instantCompetitionBadges(compLabel, broadcaster, sportSlug);

      let homeRec = card.homeLogo ? { logo: card.homeLogo } : null;
      let awayRec = card.awayLogo ? { logo: card.awayLogo } : null;

      if (card.homeTeam && card.awayTeam && TEAM_SPORT_SLUGS.has(sportSlug)) {
        const [hRes, aRes] = await Promise.all([
          homeRec ? Promise.resolve(homeRec) : resolveTeamArtworkOnDemand(card.homeTeam, compLabel, sportSlug),
          awayRec ? Promise.resolve(awayRec) : resolveTeamArtworkOnDemand(card.awayTeam, compLabel, sportSlug),
        ]);
        homeRec = hRes || homeRec;
        awayRec = aRes || awayRec;
      }

      let leagueLogo = card.leagueLogo || instantBadges.light || '';
      let leagueDarkLogo = instantBadges.dark || '';
      let leagueName = card.leagueName || '';

      // Inherit competition logo ONLY when BOTH matched teams belong to the SAME league in the SAME sport
      if (!leagueLogo && homeRec?.leagueLogo && awayRec?.leagueLogo && homeRec.leagueLogo === awayRec.leagueLogo) {
        leagueLogo = homeRec.leagueLogo;
        leagueName = leagueName || homeRec.leagueName || '';
      }

      // Dynamic API-Sports /leagues?search=... strictly within THAT exact sport (only when explicit compLabel exists)
      if (!leagueLogo && apiKey && compLabel && TEAM_SPORT_SLUGS.has(sportSlug)) {
        const searched = await searchLeagueViaApiSports(compLabel, sportSlug, apiKey);
        if (searched && searched.light) {
          leagueLogo = searched.light;
          leagueDarkLogo = searched.dark || '';
          leagueName = leagueName || searched.name || '';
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
 * Fetch LIVE sports events while preserving API-Sports Free Plan quota (10 req/min):
 * Uses at most 1 startup API-Sports call (`fixtures?live=all`) + ESPN multi-sport live scoreboards
 * + core zero-quota ESPN rosters so remaining API-Sports calls go directly to visible cards' teams/leagues!
 */
export async function fetchLiveSportEvents({ forceRefresh = false } = {}) {
  hydrateArtworkCache();
  const apiKey = getApiSportsKey();
  const now = Date.now();
  const keyHash = apiKey ? `k_${apiKey.slice(0, 6)}_${apiKey.length}` : 'no_key';
  const ttl = apiKey ? LIVE_CACHE_TTL_MS : DAILY_CACHE_TTL_MS;

  if (!forceRefresh && liveEventsCache.result && liveEventsCache.keyHash === keyHash && now - liveEventsCache.timestamp < ttl) {
    return liveEventsCache.result;
  }

  let events = [];
  let catalogEvents = [];
  let source = 'none';
  let error = '';

  const apiPromise = apiKey
    ? fetchApiSportsJson('https://v3.football.api-sports.io/fixtures?live=all', apiKey).catch((e) => ({ _err: e }))
    : Promise.resolve(null);

  // Run 1 lightweight API-Sports live call + ESPN live scoreboards + core rosters in parallel
  const [fbLiveResp, espnEvents] = await Promise.all([
    apiPromise,
    fetchEspnPublicLiveFallback(),
    ensureEspnLeagueRosterLoaded('soccer', 'ita.1', 'football', 'https://media.api-sports.io/football/leagues/135.png', 'SERIE A'),
    ensureEspnLeagueRosterLoaded('soccer', 'ita.2', 'football', 'https://media.api-sports.io/football/leagues/136.png', 'SERIE B'),
    ensureEspnLeagueRosterLoaded('soccer', 'eng.1', 'football', 'https://media.api-sports.io/football/leagues/39.png', 'PREMIER LEAGUE'),
    ensureEspnLeagueRosterLoaded('soccer', 'esp.1', 'football', 'https://media.api-sports.io/football/leagues/140.png', 'LALIGA'),
    ensureEspnLeagueRosterLoaded('soccer', 'ger.1', 'football', 'https://media.api-sports.io/football/leagues/78.png', 'BUNDESLIGA'),
    ensureEspnLeagueRosterLoaded('soccer', 'fra.1', 'football', 'https://media.api-sports.io/football/leagues/61.png', 'LIGUE 1'),
    ensureEspnLeagueRosterLoaded('basketball', 'nba', 'basketball', 'https://a.espncdn.com/i/teamlogos/leagues/500/nba.png', 'NBA'),
  ]);

  if (fbLiveResp && !fbLiveResp._err) {
    const apiErrObj = fbLiveResp.errors && !Array.isArray(fbLiveResp.errors) ? fbLiveResp.errors : null;
    if (apiErrObj && (apiErrObj.token || apiErrObj.requests || apiErrObj.access)) {
      error = String(apiErrObj.token || apiErrObj.requests || apiErrObj.access);
    }
    if (Array.isArray(fbLiveResp.response) && fbLiveResp.response.length > 0) {
      const byId = new Map();
      for (let i = 0; i < fbLiveResp.response.length; i++) {
        const item = normalizeApiSportsFootballFixture(fbLiveResp.response[i]);
        if (item && !item.isFinished && !byId.has(item.id)) byId.set(item.id, item);
      }
      const allFetched = Array.from(byId.values()).sort((a, b) => b.priority - a.priority);
      indexTeamCrestsFromEvents(allFetched);
      catalogEvents = allFetched;
      events = allFetched.filter((e) => e.isLive).slice(0, 40);
      if (allFetched.length > 0) source = 'api-sports';
    }
  } else if (fbLiveResp && fbLiveResp._err) {
    error = fbLiveResp._err.message || 'Errore connessione API-Sports';
  }

  indexTeamCrestsFromEvents(espnEvents);
  if (catalogEvents.length === 0) {
    catalogEvents = espnEvents;
  } else {
    const existingIds = new Set(catalogEvents.map((e) => `${e.sportSlug}_${normalizeTeamKey(e.homeTeam)}_${normalizeTeamKey(e.awayTeam)}`));
    for (let i = 0; i < espnEvents.length; i++) {
      const k = `${espnEvents[i].sportSlug}_${normalizeTeamKey(espnEvents[i].homeTeam)}_${normalizeTeamKey(espnEvents[i].awayTeam)}`;
      if (!existingIds.has(k)) catalogEvents.push(espnEvents[i]);
    }
  }

  if (events.length === 0) {
    const liveOnlyFallback = espnEvents.filter((e) => e.isLive);
    if (liveOnlyFallback.length > 0) {
      events = liveOnlyFallback;
      source = 'espn-fallback';
    }
  }

  const result = {
    events,
    catalogEvents,
    liveCount: events.length,
    source,
    hasApiSportsKey: Boolean(apiKey),
    error,
  };

  liveEventsCache = { keyHash, timestamp: now, result };
  return result;
}
