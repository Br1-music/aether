/**
 * Aether Web — Sports Match Parser & API-Sports Live Events / Artwork Engine
 * Mirrors Android's SportMatchParser.kt & SportsMatchArtworkClient.kt:
 *  - Detects sports channels, broadcasters (DAZN, Sky Sport, Prime Video, Apple TV+ MLS,
 *    Como TV, TNT, beIN, Movistar, Canal+, ESPN, Fox, Paramount, Eurosport, Rai Sport, etc.)
 *  - Fetches real LIVE & TODAY sports fixtures from API-Sports v3/v1 (Football, Basketball,
 *    Volleyball, Rugby, Hockey, Handball) using the user's `x-apisports-key`
 *  - Provides instant verified API-Sports CDN league badges (`media.api-sports.io/...`)
 *    plus public ESPN live scoreboard fallback when no API-Sports key is configured yet
 *  - Matches live API-Sports events to playable IPTV sport channels in the active playlist
 */

const STORAGE_APISPORTS_KEY = 'aether_web_apisports_key_v1';
const LIVE_CACHE_TTL_MS = 2 * 60 * 1000; // 2 min cache for live scores/minutes
const DAILY_CACHE_TTL_MS = 15 * 60 * 1000; // 15 min cache for daily schedule
const TEAM_CACHE_TTL_MS = 60 * 60 * 1000; // 60 min cache for team crests

// ── Broadcaster, Sport, Free-to-Air & Exclusion Regexes (1:1 with Android) ───
export const CINEMA_ENTERTAINMENT_RE =
  /\b(cinema|cine\s*\d*|movie|movies|film|films|serie\s*tv|series|intrattenimento|entertainment|primafila|prima\s*fila|sky\s*uno|sky\s*atlantic|sky\s*serie|sky\s*cinema|sky\s*arte|sky\s*nature|sky\s*documentaries|sky\s*investigation|comedy|crime|drama|action|thriller|horror|romance|family|cult|suspense|kids|cartoni|cartoon|boing|k2|frisbee|super!|nick|disney|pixar|anime|documentar[iy]|discovery|nat\s*geo|national\s*geographic|history|focus|giallo|top\s*crime|real\s*time|food\s*network|hgtv|dmax|motor\s*trend|musica|music|mtv|vh1|radio|shopping|qvc|adult|xxx|18\+|erotic|playboy|brazzers|hustler|vod|on\s*demand)\b/i;

export const FREE_TO_AIR_CHANNEL_RE =
  /\b(rai\s*[12345]|rai\s*uno|rai\s*due|rai\s*tre|rai\s*sport|raisport|canale\s*5|italia\s*[12]|rete\s*4|la\s*7|la7d?|tv\s*8|tv8|nove|9\s*hd|cielo|20\s*mediaset|mediaset\s*20|venti|rai\s*movie|iris|twentyseven|la\s*5|mediaset\s*extra|italia\s*due|tgcom|dtt|digitale\s*terrestre|tv\s*in\s*chiaro|nazionali|generalisti)\b/i;

export const SPORT_CHANNEL_RE =
  /\b(sport|sports|calcio|football|soccer|dazn|eurosport|raisport|rai\s*sport|sportitalia|supertennis|skysport|sky\s*sports?|sky\s*calcio|now\s*sport|prime\s*video\s*(?:sport|calcio|champions|live|eventi|ppv|\d)|amazon\s*prime\s*(?:sport|live|\d)|apple\s*tv\+?\s*(?:mls|sport|live|\d)|mls\s*(?:season\s*pass|pass|live|\d)?|como\s*tv|comotv|mola\s*tv|inter\s*tv|milan\s*tv|juventus|roma\s*tv|lazio|f1|formula\s*1|motogp|tennis|nba|espn|bein|tnt\s*sports?|bt\s*sport|fox\s*sports?|paramount\+?\s*sport|peacock\s*sport|movistar\s*(?:deportes|liga|campeones)|m\+\s*(?:liga|campeones|deportes)|laliga\s*tv|canal\+?\s*(?:sport|foot)|eleven|gol\s*tv|ziggo\s*sport|arena\s*sport|cosmote\s*sport|nova\s*sports?|polsat\s*sport|viaplay\s*sport|supersport|optus\s*sport|stan\s*sport|setanta|tsn\d*|sportsnet|sport\s*tv\s*\d*|combat|ufc|boxe|golf|ciclismo)\b/i;

export const SPORT_PROGRAM_RE =
  /\b(calcio|serie\s*[abc]|champions\s*league|europa\s*league|conference\s*league|coppa\s*italia|supercoppa|premier\s*league|championship|fa\s*cup|carabao\s*cup|la\s*liga|laliga|copa\s*del\s*rey|bundesliga|dfb\s*pokal|ligue\s*1|eredivisie|scottish\s*prem|premiership|liga\s*portugal|jupiler|pro\s*league|super\s*lig|mls|major\s*league\s*soccer|libertadores|sudamericana|saudi\s*pro|mondiali|europei|nations\s*league|diretta\s*gol|formula\s*1|\bf1\b|gran\s*premio|\bgp\b|qualifiche|gara\s*(?:sprint|f1|motogp)|motogp|moto\s*2|moto\s*3|superbike|tennis|atp|wta|wimbledon|roland\s*garros|us\s*open|australian\s*open|davis\s*cup|internazionali|basket|nba|wnba|eurolega|euroleague|pallacanestro|lba|volley|pallavolo|superlega|ciclismo|giro\s*d['’]?italia|tour\s*de\s*france|vuelta|rugby|sei\s*nazioni|six\s*nations|urc|boxe|pugilato|ufc|mma|golf|ryder\s*cup|sci\s*alpino|coppa\s*del\s*mondo|atletica|nuoto|olimpiadi|pallanuoto|scherma|partita|derby|semifinale|finale|quarti\s*di\s*finale|ottavi|playoff|nfl|nhl|mlb)\b/i;

const NON_LIVE_OR_NON_SPORT_PROGRAM_RE =
  /\b(replica|repliche|highlights|sintesi|differita|archivio|documentario|docufilm|telegiornale|\btg\s*[12345]?\b|meteo|oroscopo|film|fiction|soap|telenovela|quiz|show|variet[aà]|talk\s*show|striscia\s*la\s*notizia|affari\s*tuoi|l['’]eredit[aà]|uomini\s*e\s*donne|amici|grande\s*fratello|isola\s*dei\s*famosi|chi\s*l['’]ha\s*visto|le\s*iene|report|porta\s*a\s*porta|mattino|pomeriggio|piazza\s*pulita|dimarted[iì]|cartabianca|propaganda\s*live|masterchef|x\s*factor|pechino\s*express|4\s*ristoranti|cucine\s*da\s*incubo|tg\s*sport|rassegna\s*stampa|calciomercato|speciale|magazine|rubrica|studio\s*sport|sport\s*24|sky\s*sport\s*24|pre\s*partita|post\s*partita)\b/i;

const DARK_MONOCHROME_CREST_RE =
  /\b(juventus|juve|udinese|newcastle|spezia|siena|ascoli|cesena|freiburg|friburgo|st\.?\s*pauli|virtus\s*bologna|besiktas|boavista|partizan|paok|botafogo|vasco|atletico\s*mineiro|santos|corinthians|derby\s*county|fulham|swansea|notts\s*county|sturm\s*graz|lask|angiers|angers)\b/i;

const FOOTBALL_RE =
  /\b(calcio|serie\s*[abc]|champions|europa\s*league|conference|coppa\s*italia|premier|championship|liga|bundesliga|ligue\s*1|eredivisie|scottish|premiership|mls|libertadores|sudamericana|saudi\s*pro|super\s*lig|gol|partita|derby|football|soccer|inter|milan|juventus|napoli|roma|dazn|como\s*tv)\b/i;
const MOTORSPORT_RE =
  /\b(f1|formula\s*1|motogp|moto\s*2|moto\s*3|superbike|gran\s*premio|qualifiche|motori|rally|ferrari|ducati)\b/i;
const TENNIS_RE = /\b(tennis|atp|wta|wimbledon|roland\s*garros|supertennis|davis|open)\b/i;
const BASKET_RE = /\b(basket|nba|wnba|eurolega|euroleague|pallacanestro|lba)\b/i;
const VOLLEY_RE = /\b(volley|pallavolo|superlega)\b/i;
const CYCLING_RE = /\b(ciclismo|giro\s*d['’]?italia|tour\s*de\s*france|vuelta)\b/i;
const COMBAT_RE = /\b(boxe|pugilato|ufc|mma|wrestling|wwe|combat)\b/i;
const RUGBY_RE = /\b(rugby|sei\s*nazioni|six\s*nations|top\s*14|urc)\b/i;

const COMPETITION_RULES = [
  [/cev\s+champions\s+league/i, 'CEV VOLLEY'],
  [/ehf\s+champions\s+league|pallamano|handball/i, 'HANDBALL'],
  [/rugby\s+champions\s+cup/i, 'RUGBY CHAMPIONS'],
  [/united\s+rugby|\burc\b/i, 'URC RUGBY'],
  [/top\s*14/i, 'TOP 14 RUGBY'],
  [/premiership\s+rugby/i, 'PREMIERSHIP RUGBY'],
  [/sei\s+nazioni|six\s+nations/i, '6 NAZIONI'],
  [/superlega|serie\s+a1\s+(?:tigot[aà]|femminile|volley)|volley|pallavolo/i, 'SUPERLEGA VOLLEY'],
  [/serie\s+a\s+basket|lba\b|pallacanestro/i, 'LBA BASKET'],
  [/eurolega|euroleague/i, 'EUROLEGA'],
  [/eurocup/i, 'EUROCUP BASKET'],
  [/liga\s+endesa|\bacb\b/i, 'ACB BASKET'],
  [/\bwnba\b/i, 'WNBA'],
  [/\bnba\b/i, 'NBA'],
  [/\bnfl\b|football\s+americano/i, 'NFL'],
  [/\bnhl\b|ice\s+hockey/i, 'NHL'],
  [/\bmlb\b|baseball/i, 'MLB'],
  [/formula\s*1|\bf1\b/i, 'F1'],
  [/motogp|moto\s*2|moto\s*3/i, 'MOTOGP'],
  [/\bufc\b|\bmma\b/i, 'UFC'],
  [/champions\s+league|liga\s+de\s+campeones/i, 'CHAMPIONS'],
  [/europa\s+league/i, 'EUROPA LEAGUE'],
  [/conference\s+league/i, 'CONFERENCE'],
  [/major\s+league\s+soccer|\bmls\b/i, 'MLS'],
  [/copa\s+libertadores|libertadores/i, 'LIBERTADORES'],
  [/copa\s+sudamericana|sudamericana/i, 'SUDAMERICANA'],
  [/saudi\s+pro|roshn\s+saudi/i, 'SAUDI PRO'],
  [/eredivisie|campionato\s+olandese/i, 'EREDIVISIE'],
  [/jupiler|belgian\s+pro\s+league|campionato\s+belga|\bpro\s+league\b/i, 'PRO LEAGUE'],
  [/scottish\s+prem|premiership/i, 'SCOTTISH PREM'],
  [/liga\s+portugal/i, 'LIGA PORTUGAL'],
  [/s[uü]per\s*lig\b/i, 'SUPER LIG'],
  [/serie\s+b(?:kt)?\b/i, 'SERIE B'],
  [/serie\s+c\b/i, 'SERIE C'],
  [/serie\s+a\b/i, 'SERIE A'],
  [/coppa\s+italia/i, 'COPPA ITALIA'],
  [/supercoppa/i, 'SUPERCOPPA'],
  [/premier\s+league/i, 'PREMIER LEAGUE'],
  [/\bchampionship\b/i, 'CHAMPIONSHIP'],
  [/la\s*liga\s*2|laliga\s+hypermotion/i, 'LALIGA 2'],
  [/la\s*liga/i, 'LALIGA'],
  [/copa\s+del\s+rey/i, 'COPA DEL REY'],
  [/2\.\s*bundesliga/i, '2. BUNDESLIGA'],
  [/bundesliga/i, 'BUNDESLIGA'],
  [/dfb\s*pokal/i, 'DFB POKAL'],
  [/ligue\s+2/i, 'LIGUE 2'],
  [/ligue\s+1/i, 'LIGUE 1'],
  [/fa\s+cup/i, 'FA CUP'],
  [/carabao\s+cup/i, 'CARABAO CUP'],
  [/nations\s+league/i, 'NATIONS LEAGUE'],
  [/mondiali|world\s+cup/i, 'MONDIALI'],
  [/\beuro\s*20\d{2}\b/i, 'EURO'],
];

// Official Club Color Palette (matching Android SportMatchParser.kt)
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

// Priority weights for major leagues when sorting API-Sports live & daily fixtures
const FEATURED_FOOTBALL_LEAGUE_PRIORITY = {
  135: 100, // Serie A
  2: 98, // UEFA Champions League
  3: 94, // UEFA Europa League
  848: 90, // UEFA Conference League
  39: 88, // Premier League
  140: 86, // LaLiga
  78: 84, // Bundesliga
  61: 82, // Ligue 1
  137: 80, // Coppa Italia
  136: 78, // Serie B
  547: 76, // Supercoppa Italiana
  88: 72, // Eredivisie
  144: 70, // Belgian Pro League
  94: 68, // Liga Portugal
  45: 66, // FA Cup
  143: 65, // Copa del Rey
  81: 64, // DFB Pokal
  253: 62, // MLS
  307: 60, // Saudi Pro League
  13: 58, // Copa Libertadores
  203: 56, // Super Lig
  179: 54, // Scottish Premiership
  1: 99, // World Cup
  4: 97, // Euro Championship
  5: 85, // Nations League
};

// Broadcaster studio themes (1:1 with SportMatchCardStage.kt)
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

// ── Key & Cache Management ───────────────────────────────────────────────────
export function getApiSportsKey() {
  try {
    return (localStorage.getItem(STORAGE_APISPORTS_KEY) || '').trim();
  } catch {
    return '';
  }
}

export function saveApiSportsKey(key) {
  try {
    const clean = String(key || '').trim();
    if (clean) localStorage.setItem(STORAGE_APISPORTS_KEY, clean);
    else localStorage.removeItem(STORAGE_APISPORTS_KEY);
  } catch {}
}

let liveEventsCache = {
  keyHash: '',
  timestamp: 0,
  result: null,
};

const teamCrestCache = new Map();

export function clearSportsCache() {
  liveEventsCache = { keyHash: '', timestamp: 0, result: null };
  teamCrestCache.clear();
}

// ── Pure Parser & Strict Live Sports Filtering Helpers ───────────────────────
export function isExcludedEntertainmentOrCinema(item) {
  if (!item) return true;
  const cat = String(item.category || '');
  const title = String(item.title || '');
  // If explicitly a sports category/channel like "Sky Sport" or "DAZN", don't reject on loose words,
  // but ALWAYS reject Cinema, Film, Intrattenimento, Serie, Kids, Adult, Documentari, Primafila, etc.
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

export function isLiveSportProgram(epgTitle = '', epgDesc = '', isSportCategoryChannel = false) {
  const title = String(epgTitle || '').trim();
  if (!title) return false;
  const combined = `${title} ${epgDesc || ''}`.trim();
  if (CINEMA_ENTERTAINMENT_RE.test(title)) return false;
  if (NON_LIVE_OR_NON_SPORT_PROGRAM_RE.test(title)) return false;

  const hasMatchup = Boolean(parseMatchTeamsOnly(title));
  const hasSportKeyword = SPORT_PROGRAM_RE.test(combined);
  if (hasMatchup) return true;
  if (isSportCategoryChannel) {
    return hasSportKeyword || /\b(diretta|live)\b/i.test(title);
  }
  // Free-to-air / generalist channel: require clear sporting event signal (matchup or strong sport keyword)
  return hasSportKeyword;
}

export function detectSportDiscipline(item, programTitle = '') {
  if (isExcludedEntertainmentOrCinema(item)) return null;
  const combined = `${item?.category || ''} ${item?.title || ''} ${programTitle || ''}`;
  if (!SPORT_CHANNEL_RE.test(combined) && !SPORT_PROGRAM_RE.test(programTitle || '')) return null;
  if (FOOTBALL_RE.test(combined)) return 'Calcio';
  if (MOTORSPORT_RE.test(combined)) return 'Motori';
  if (TENNIS_RE.test(combined)) return 'Tennis';
  if (BASKET_RE.test(combined)) return 'Basket';
  if (VOLLEY_RE.test(combined)) return 'Volley';
  if (RUGBY_RE.test(combined)) return 'Rugby';
  if (CYCLING_RE.test(combined)) return 'Ciclismo';
  if (COMBAT_RE.test(combined)) return 'Combat';
  return 'Sport';
}

export function detectBroadcaster(channelName = '', categoryName = '', programTitle = '') {
  const txt = `${channelName} ${categoryName} ${programTitle}`.toLowerCase();
  if (/\bdazn\b/.test(txt)) return 'DAZN';
  if (/\bsky\s*(?:sport|calcio)|\bnow\s*sport/.test(txt)) return 'SKY';
  if (/prime\s*video|amazon\s*prime/.test(txt)) return 'PRIME_VIDEO';
  if (/apple\s*tv|\bmls\b/.test(txt)) return 'APPLE_TV_MLS';
  if (/eurosport/.test(txt)) return 'EUROSPORT';
  if (/rai\s*sport|raisport/.test(txt)) return 'RAI_SPORT';
  if (/\bespn\b/.test(txt)) return 'ESPN';
  return 'OTHER';
}

export function detectCompetition(text = '') {
  if (!text) return '';
  for (let i = 0; i < COMPETITION_RULES.length; i++) {
    if (COMPETITION_RULES[i][0].test(text)) return COMPETITION_RULES[i][1];
  }
  return '';
}

function cleanMatchTeamToken(raw) {
  return String(raw || '')
    .replace(/^\s*(?:diretta|live|calcio|serie\s*[abc]|champions\s*league|europa\s*league|conference\s*league|premier\s*league|la\s*liga|laliga|bundesliga|ligue\s*1|coppa\s*italia|nba|eurolega|euroleague|basket|volley|rugby|dazn\s*\d*|sky\s*sport(?:\s*\w+)?)\s*[:\-|–—]?\s*/i, '')
    .replace(/\s*\((?:diretta|live|hd|4k|fhd|uhd|it|ita|eng|es|fr|de)\)\s*/gi, ' ')
    .replace(/\s*\b(?:diretta|live|hd|4k|fhd|uhd)\b\s*$/i, '')
    .replace(/\s+/g, ' ')
    .trim();
}

function parseMatchTeamsOnly(rawText = '') {
  const stripped = String(rawText || '')
    .replace(/^[^:\n]{2,40}:\s*/i, (prefix) => {
      // Strip leading competition/broadcaster prefix like "Serie A: Inter - Milan"
      return /(?:serie|champions|europa|conference|coppa|premier|liga|bundesliga|ligue|nba|eurolega|volley|rugby|calcio|basket|diretta|live|dazn|sky)/i.test(prefix)
        ? ''
        : prefix;
    })
    .replace(/\[[^\]]*\]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
  if (!stripped) return null;

  const sepMatch = stripped.match(/^([A-Za-zÀ-ÿ0-9.'&\s]{2,32}?)\s+(?:vs\.?|v\.?|–|—|-)\s+([A-Za-zÀ-ÿ0-9.'&\s]{2,32}?)(?:\s*[\(\[|·•,].*)?$/i);
  if (!sepMatch) return null;
  const home = cleanMatchTeamToken(sepMatch[1]);
  const away = cleanMatchTeamToken(sepMatch[2]);
  if (home.length < 2 || away.length < 2) return null;
  if (/^(diretta|live|studio|pre|post|speciale|rubrica|canale|sport|calcio|tg)$/i.test(home)) return null;
  if (/^(diretta|live|studio|pre|post|speciale|rubrica|canale|sport|calcio|tg)$/i.test(away)) return null;
  if (home.toLowerCase() === away.toLowerCase()) return null;
  return { homeTeam: home, awayTeam: away };
}

export function parseSportMatchFromText(programTitle = '', channelName = '', categoryName = '') {
  const teams = parseMatchTeamsOnly(programTitle) || parseMatchTeamsOnly(channelName);
  if (!teams) return null;
  const combined = `${programTitle} ${channelName} ${categoryName}`;
  const broadcaster = detectBroadcaster(channelName, categoryName, programTitle);
  const competitionLabel = detectCompetition(combined);
  const stageStyle =
    broadcaster === 'SKY' || broadcaster === 'PRIME_VIDEO' || broadcaster === 'APPLE_TV_MLS' || broadcaster === 'ESPN'
      ? 'network'
      : 'split';
  return {
    homeTeam: teams.homeTeam,
    awayTeam: teams.awayTeam,
    broadcaster,
    competitionLabel,
    stageStyle,
  };
}

/**
 * Instant verified API-Sports CDN competition badges (1:1 with SportsMatchArtworkClient.kt).
 */
export function instantCompetitionBadges(competitionLabel = '', broadcaster = 'OTHER') {
  const upper = String(competitionLabel || '').toUpperCase();
  if (upper.includes('WNBA')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/wnba.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/wnba.png' };
  if (upper.includes('NBA')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/nba.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/nba.png' };
  if (upper.includes('EUROLEGA') || upper.includes('EUROLEAGUE')) return { light: 'https://media.api-sports.io/basketball/leagues/120.png', dark: '' };
  if (upper.includes('EUROCUP')) return { light: 'https://media.api-sports.io/basketball/leagues/194.png', dark: '' };
  if (upper.includes('LBA') || upper.includes('SERIE A BASKET')) return { light: 'https://media.api-sports.io/basketball/leagues/52.png', dark: '' };
  if (upper.includes('ACB')) return { light: 'https://media.api-sports.io/basketball/leagues/117.png', dark: '' };
  if (upper.includes('NFL')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/nfl.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/nfl.png' };
  if (upper.includes('NHL')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/nhl.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/nhl.png' };
  if (upper.includes('MLB')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/mlb.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/mlb.png' };
  if (upper.includes('6 NAZIONI') || upper.includes('SIX NATIONS')) return { light: 'https://media.api-sports.io/rugby/leagues/51.png', dark: '' };
  if (upper.includes('URC')) return { light: 'https://media.api-sports.io/rugby/leagues/76.png', dark: '' };
  if (upper.includes('TOP 14')) return { light: 'https://media.api-sports.io/rugby/leagues/16.png', dark: '' };
  if (upper.includes('HANDBALL')) return { light: 'https://media.api-sports.io/handball/leagues/39.png', dark: '' };
  if (upper === 'F1' || upper.includes('FORMULA 1')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/f1.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/f1.png' };
  if (upper.includes('UFC')) return { light: 'https://a.espncdn.com/i/teamlogos/leagues/500/ufc.png', dark: 'https://a.espncdn.com/i/teamlogos/leagues/500/ufc.png' };
  if (upper.includes('SERIE A')) return { light: 'https://media.api-sports.io/football/leagues/135.png', dark: '' };
  if (upper.includes('SERIE B')) return { light: 'https://media.api-sports.io/football/leagues/136.png', dark: '' };
  if (upper.includes('COPPA ITALIA')) return { light: 'https://media.api-sports.io/football/leagues/137.png', dark: '' };
  if (upper.includes('SERIE C')) return { light: 'https://media.api-sports.io/football/leagues/138.png', dark: '' };
  if (upper.includes('SUPERCOPPA')) return { light: 'https://media.api-sports.io/football/leagues/547.png', dark: '' };
  if (upper.includes('PRO LEAGUE')) return { light: 'https://media.api-sports.io/football/leagues/144.png', dark: '' };
  if (upper.includes('EREDIVISIE')) return { light: 'https://media.api-sports.io/football/leagues/88.png', dark: '' };
  if (upper.includes('PREMIER')) return { light: 'https://media.api-sports.io/football/leagues/39.png', dark: 'https://a.espncdn.com/i/leaguelogos/soccer/500-dark/23.png' };
  if (upper.includes('CHAMPIONSHIP')) return { light: 'https://media.api-sports.io/football/leagues/40.png', dark: '' };
  if (upper.includes('FA CUP')) return { light: 'https://media.api-sports.io/football/leagues/45.png', dark: '' };
  if (upper.includes('CARABAO')) return { light: 'https://media.api-sports.io/football/leagues/48.png', dark: '' };
  if (upper.includes('CHAMPIONS')) return { light: 'https://media.api-sports.io/football/leagues/2.png', dark: 'https://a.espncdn.com/i/leaguelogos/soccer/500-dark/2.png' };
  if (upper.includes('EUROPA')) return { light: 'https://media.api-sports.io/football/leagues/3.png', dark: '' };
  if (upper.includes('CONFERENCE')) return { light: 'https://media.api-sports.io/football/leagues/848.png', dark: '' };
  if (upper.includes('LALIGA 2')) return { light: 'https://media.api-sports.io/football/leagues/141.png', dark: '' };
  if (upper.includes('LALIGA') || upper.includes('LA LIGA')) return { light: 'https://media.api-sports.io/football/leagues/140.png', dark: 'https://a.espncdn.com/i/leaguelogos/soccer/500-dark/15.png' };
  if (upper.includes('COPA DEL REY')) return { light: 'https://media.api-sports.io/football/leagues/143.png', dark: '' };
  if (upper.includes('2. BUNDESLIGA')) return { light: 'https://media.api-sports.io/football/leagues/79.png', dark: '' };
  if (upper.includes('BUNDESLIGA')) return { light: 'https://media.api-sports.io/football/leagues/78.png', dark: 'https://a.espncdn.com/i/leaguelogos/soccer/500-dark/10.png' };
  if (upper.includes('DFB POKAL')) return { light: 'https://media.api-sports.io/football/leagues/81.png', dark: '' };
  if (upper.includes('LIGUE 2')) return { light: 'https://media.api-sports.io/football/leagues/62.png', dark: '' };
  if (upper.includes('LIGUE 1')) return { light: 'https://media.api-sports.io/football/leagues/61.png', dark: 'https://a.espncdn.com/i/leaguelogos/soccer/500-dark/9.png' };
  if (upper.includes('PORTUGAL')) return { light: 'https://media.api-sports.io/football/leagues/94.png', dark: '' };
  if (upper.includes('SCOTTISH')) return { light: 'https://media.api-sports.io/football/leagues/179.png', dark: '' };
  if (upper.includes('SUPER LIG')) return { light: 'https://media.api-sports.io/football/leagues/203.png', dark: '' };
  if (upper.includes('MLS') || broadcaster === 'APPLE_TV_MLS') return { light: 'https://media.api-sports.io/football/leagues/253.png', dark: 'https://a.espncdn.com/i/leaguelogos/soccer/500-dark/19.png' };
  if (upper.includes('SAUDI')) return { light: 'https://media.api-sports.io/football/leagues/307.png', dark: '' };
  if (upper.includes('LIBERTADORES')) return { light: 'https://media.api-sports.io/football/leagues/13.png', dark: '' };
  if (upper.includes('SUDAMERICANA')) return { light: 'https://media.api-sports.io/football/leagues/11.png', dark: '' };
  if (upper.includes('NATIONS LEAGUE')) return { light: 'https://media.api-sports.io/football/leagues/5.png', dark: '' };
  if (upper.includes('MONDIALI')) return { light: 'https://media.api-sports.io/football/leagues/1.png', dark: '' };
  if (upper.includes('EURO')) return { light: 'https://media.api-sports.io/football/leagues/4.png', dark: '' };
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

function hashString(str) {
  let h = 0;
  for (let i = 0; i < str.length; i++) {
    h = (h * 31 + str.charCodeAt(i)) | 0;
  }
  return Math.abs(h);
}

export function resolveTeamColors(teamName) {
  const norm = normalizeTeamKey(teamName);
  if (CLUB_COLORS[norm]) return CLUB_COLORS[norm];
  // Partial match for prefixes like "FC Inter" or "AC Milan"
  const stripped = norm.replace(/^(fc|ac|as|ss|ssc|sc|us|cf|cd|rb|afc|fk|sk)\s+/i, '').replace(/\s+(fc|sc|cf|afc|calcio)$/i, '').trim();
  if (CLUB_COLORS[stripped]) return CLUB_COLORS[stripped];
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
  const m = now.getMonth(); // 0-based; July = 6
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

/**
 * Match a live sports event strictly against playable playlist channels using REAL EPG data first.
 * - Rejects channels without a valid streamUrl (no dead links)
 * - Rejects cinema / entertainment channels
 * - Requires either an EPG match (both teams in current LIVE EPG program, or team+competition in LIVE EPG)
 *   OR an explicit channel-name match (e.g. "DAZN 1: Inter - Milan")
 */
export function matchEventToChannel(event, candidateChannels, epgMap = null) {
  if (!event || !Array.isArray(candidateChannels) || candidateChannels.length === 0) return null;
  const homeTokens = extractSignificantTeamTokens(event.homeTeam);
  const awayTokens = extractSignificantTeamTokens(event.awayTeam);
  if (homeTokens.length === 0 && awayTokens.length === 0) return null;
  const leagueNorm = normalizeTeamKey(event.leagueName || event.competitionLabel || '');

  let bestChannel = null;
  let bestScore = 0;

  for (let i = 0; i < candidateChannels.length; i++) {
    const ch = candidateChannels[i];
    if (!ch || !ch.streamUrl || isExcludedEntertainmentOrCinema(ch)) continue;

    const epg = epgMap ? epgMap.get(ch.id) : null;
    const hasLiveEpg = Boolean(epg && epg.nowTitle && epg.isLive !== false);
    const epgHay = hasLiveEpg ? normalizeTeamKey(`${epg.nowTitle} ${epg.description || ''}`) : '';
    const chHay = normalizeTeamKey(`${ch.title} ${ch.category}`);
    let score = 0;

    // 1) Primary: Real EPG program currently airing on this exact channel
    if (hasLiveEpg && epgHay) {
      const epgHome = homeTokens.some((t) => epgHay.includes(t));
      const epgAway = awayTokens.some((t) => epgHay.includes(t));
      if (epgHome && epgAway) {
        score += 240;
      } else if ((epgHome || epgAway) && leagueNorm && epgHay.includes(leagueNorm)) {
        score += 130;
      } else if (epgHome || epgAway) {
        // Confirm it's genuinely a sport broadcast on this channel
        if (isLiveSportProgram(epg.nowTitle, epg.description, isSportsChannel(ch))) {
          score += 95;
        }
      }
    }

    // 2) Secondary: Explicit match embedded directly in the channel title (e.g., "DAZN: Juventus - Inter")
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

/**
 * Find a matching live API-Sports/ESPN fixture for an EPG live match (to enrich crests, league badge & score).
 */
export function findMatchingApiSportsEvent(homeTeam, awayTeam, apiEvents = []) {
  if (!homeTeam || !awayTeam || !Array.isArray(apiEvents) || apiEvents.length === 0) return null;
  const hTokens = extractSignificantTeamTokens(homeTeam);
  const aTokens = extractSignificantTeamTokens(awayTeam);
  if (hTokens.length === 0 || aTokens.length === 0) return null;

  for (let i = 0; i < apiEvents.length; i++) {
    const ev = apiEvents[i];
    const eh = normalizeTeamKey(ev.homeTeam);
    const ea = normalizeTeamKey(ev.awayTeam);
    const directHit = hTokens.some((t) => eh.includes(t)) && aTokens.some((t) => ea.includes(t));
    const swappedHit = hTokens.some((t) => ea.includes(t)) && aTokens.some((t) => eh.includes(t));
    if (directHit || swappedHit) return ev;
  }
  return null;
}

// ── API-Sports Fetch Helpers ─────────────────────────────────────────────────
async function fetchApiSportsJson(url, apiKey) {
  const resp = await fetch(url, {
    method: 'GET',
    headers: {
      'x-apisports-key': apiKey,
      Accept: 'application/json',
    },
  });
  if (!resp.ok) throw new Error(`API-Sports HTTP ${resp.status}`);
  return await resp.json();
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
  const scoreText = hasScore && (st.isLive || st.isFinished) ? `${goals.home} - ${goals.away}` : '';

  const priority =
    (st.isLive ? 500 : st.isFinished ? 0 : 120) +
    (FEATURED_FOOTBALL_LEAGUE_PRIORITY[leagueId] || 15);

  const stageStyle =
    leagueId === 2 || leagueId === 3 || leagueId === 848 || leagueId === 39 || leagueId === 78
      ? 'network'
      : 'split';

  return {
    id: `apisports_fb_${fx.id}`,
    source: 'api-sports',
    sport: 'Calcio',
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
    scoreText,
    homeScore: hasScore ? goals.home : null,
    awayScore: hasScore ? goals.away : null,
    progress: st.progress,
    venue: String(fx.venue?.name || ''),
    round: String(lg.round || ''),
    stageStyle,
    broadcasterHint: leagueId === 2 || leagueId === 39 ? 'SKY' : leagueId === 135 ? 'DAZN' : 'OTHER',
    priority,
  };
}

function normalizeApiSportsBasketballGame(entry) {
  if (!entry || !entry.teams || !entry.league) return null;
  const statusShort = String(entry.status?.short || '').toUpperCase();
  const isLive = ['Q1', 'Q2', 'Q3', 'Q4', 'OT', 'BT', 'HT'].includes(statusShort);
  const isFinished = ['FT', 'AOT'].includes(statusShort);
  if (isFinished) return null;

  const lg = entry.league;
  const home = entry.teams.home || {};
  const away = entry.teams.away || {};
  const scores = entry.scores || {};
  const homeTotal = scores.home?.total;
  const awayTotal = scores.away?.total;
  const hasScore = homeTotal !== null && homeTotal !== undefined && awayTotal !== null && awayTotal !== undefined;

  const kickoffTime = formatTimeHHMM(entry.date || entry.timestamp);
  const leagueName = String(lg.name || 'Basket').trim();
  const leagueLogo =
    (typeof lg.logo === 'string' && lg.logo.startsWith('http') ? lg.logo : '') ||
    (lg.id ? `https://media.api-sports.io/basketball/leagues/${lg.id}.png` : '');

  return {
    id: `apisports_bk_${entry.id}`,
    source: 'api-sports',
    sport: 'Basket',
    leagueId: Number(lg.id) || 0,
    leagueName,
    competitionLabel: leagueName.toUpperCase(),
    leagueCountry: String(entry.country?.name || ''),
    leagueLogo,
    homeTeam: String(home.name || 'Home').trim(),
    awayTeam: String(away.name || 'Away').trim(),
    homeLogo: typeof home.logo === 'string' && home.logo.startsWith('http') ? home.logo : '',
    awayLogo: typeof away.logo === 'string' && away.logo.startsWith('http') ? away.logo : '',
    isLive,
    isFinished,
    statusLabel: isLive ? statusShort : kickoffTime || 'OGGI',
    kickoffTime,
    scoreText: isLive && hasScore ? `${homeTotal} - ${awayTotal}` : '',
    homeScore: hasScore ? homeTotal : null,
    awayScore: hasScore ? awayTotal : null,
    progress: isLive ? (statusShort === 'Q1' ? 0.25 : statusShort === 'Q2' ? 0.5 : statusShort === 'Q3' ? 0.75 : 0.9) : 0,
    venue: '',
    round: '',
    stageStyle: 'network',
    broadcasterHint: leagueName.toUpperCase().includes('NBA') ? 'SKY' : 'DAZN',
    priority: (isLive ? 460 : 95) + (leagueName.toUpperCase().includes('NBA') || leagueName.toUpperCase().includes('EURO') ? 65 : 20),
  };
}

/**
 * Public ESPN fallback scoreboard (used only when no API-Sports key is configured or API-Sports returns plan error).
 * Still uses API-Sports CDN league badges where applicable so visual polish matches Android 1:1.
 */
async function fetchEspnPublicLiveFallback() {
  const endpoints = [
    { url: 'https://site.api.espn.com/apis/site/v2/sports/soccer/all/scoreboard', sport: 'Calcio' },
    { url: 'https://site.api.espn.com/apis/site/v2/sports/basketball/nba/scoreboard', sport: 'Basket' },
  ];

  const collected = [];
  await Promise.all(
    endpoints.map(async ({ url, sport }) => {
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
            ev.league?.name || comp.league?.name || defaultLeague.name || (sport === 'Basket' ? 'NBA' : 'Calcio')
          ).trim();
          const badges = instantCompetitionBadges(leagueName);
          const espnLeagueLogo =
            (Array.isArray(defaultLeague.logos) && defaultLeague.logos[0]?.href) || '';
          const leagueLogo = badges.light || espnLeagueLogo;

          const clock = String(comp.status?.displayClock || comp.status?.type?.shortDetail || '').trim();
          const kickoffTime = formatTimeHHMM(ev.date);
          const scoreText =
            isLive && homeComp.score != null && awayComp.score != null
              ? `${homeComp.score} - ${awayComp.score}`
              : '';

          collected.push({
            id: `espn_${sport}_${ev.id}`,
            source: 'espn-fallback',
            sport,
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
            statusLabel: isLive ? clock || 'LIVE' : kickoffTime || 'OGGI',
            kickoffTime,
            scoreText,
            homeScore: homeComp.score ?? null,
            awayScore: awayComp.score ?? null,
            progress: isLive ? 0.52 : 0,
            venue: String(comp.venue?.fullName || ''),
            round: '',
            stageStyle: sport === 'Basket' ? 'network' : 'split',
            broadcasterHint: sport === 'Basket' ? 'SKY' : 'DAZN',
            priority: (isLive ? 450 : 100) + (leagueName.toLowerCase().includes('serie a') || leagueName.toLowerCase().includes('champions') ? 90 : 30),
          });
        }
      } catch {
        // Ignore network errors on fallback source
      }
    })
  );

  collected.sort((a, b) => b.priority - a.priority);
  return collected.slice(0, 18);
}

/**
 * Fetch LIVE & TODAY sports events from API-Sports (primary when key is set)
 * with graceful automatic fallback so the Sport section always works reliably.
 *
 * @returns {Promise<{
 *   events: Array,
 *   liveCount: number,
 *   source: 'api-sports' | 'espn-fallback' | 'none',
 *   hasApiSportsKey: boolean,
 *   error: string
 * }>}
 */
export async function fetchLiveSportEvents({ forceRefresh = false } = {}) {
  const apiKey = getApiSportsKey();
  const now = Date.now();
  const keyHash = apiKey ? `k_${apiKey.slice(0, 6)}_${apiKey.length}` : 'no_key';
  const ttl = apiKey ? LIVE_CACHE_TTL_MS : DAILY_CACHE_TTL_MS;

  if (!forceRefresh && liveEventsCache.result && liveEventsCache.keyHash === keyHash && now - liveEventsCache.timestamp < ttl) {
    return liveEventsCache.result;
  }

  let events = [];
  let source = 'none';
  let error = '';

  if (apiKey) {
    try {
      const today = formatTodayIsoLocal();
      const [liveResp, todayResp, basketResp] = await Promise.all([
        fetchApiSportsJson('https://v3.football.api-sports.io/fixtures?live=all', apiKey).catch((e) => ({ _err: e })),
        fetchApiSportsJson(`https://v3.football.api-sports.io/fixtures?date=${today}`, apiKey).catch(() => null),
        fetchApiSportsJson(`https://v1.basketball.api-sports.io/games?date=${today}`, apiKey).catch(() => null),
      ]);

      // Detect API-Sports plan/key errors explicitly so user gets clear feedback
      const apiErrObj = liveResp && liveResp.errors && !Array.isArray(liveResp.errors) ? liveResp.errors : null;
      if (apiErrObj && (apiErrObj.token || apiErrObj.requests || apiErrObj.access)) {
        error = String(apiErrObj.token || apiErrObj.requests || apiErrObj.access);
      }

      const byId = new Map();

      if (liveResp && Array.isArray(liveResp.response)) {
        for (let i = 0; i < liveResp.response.length; i++) {
          const item = normalizeApiSportsFootballFixture(liveResp.response[i]);
          if (item && item.isLive) byId.set(item.id, item);
        }
      }

      if (todayResp && Array.isArray(todayResp.response)) {
        for (let i = 0; i < todayResp.response.length; i++) {
          const item = normalizeApiSportsFootballFixture(todayResp.response[i]);
          if (item && !item.isFinished && !byId.has(item.id)) {
            byId.set(item.id, item);
          }
        }
      }

      if (basketResp && Array.isArray(basketResp.response)) {
        for (let i = 0; i < basketResp.response.length; i++) {
          const item = normalizeApiSportsBasketballGame(basketResp.response[i]);
          if (item && !byId.has(item.id)) {
            byId.set(item.id, item);
          }
        }
      }

      const allFetched = Array.from(byId.values()).sort((a, b) => b.priority - a.priority);
      indexTeamCrestsFromEvents(allFetched);
      events = allFetched.filter((e) => e.isLive).slice(0, 24);

      if (allFetched.length > 0) {
        source = 'api-sports';
      }
    } catch (e) {
      error = e && e.message ? e.message : 'Errore connessione API-Sports';
    }
  }

  // Fallback to ESPN public scoreboard if API-Sports key is missing or returned 0 events
  let catalogEvents = events;
  if (events.length === 0) {
    const fallbackEvents = await fetchEspnPublicLiveFallback();
    indexTeamCrestsFromEvents(fallbackEvents);
    catalogEvents = fallbackEvents;
    const liveOnlyFallback = fallbackEvents.filter((e) => e.isLive);
    if (liveOnlyFallback.length > 0) {
      events = liveOnlyFallback;
      source = 'espn-fallback';
    }
  }

  const liveCount = events.length;
  const result = {
    events,
    catalogEvents,
    liveCount,
    source,
    hasApiSportsKey: Boolean(apiKey),
    error,
  };

  liveEventsCache = { keyHash, timestamp: now, result };
  return result;
}

function indexTeamCrestsFromEvents(events = []) {
  for (let i = 0; i < events.length; i++) {
    const ev = events[i];
    if (ev.homeTeam && ev.homeLogo) {
      const k = normalizeTeamKey(ev.homeTeam);
      if (k) teamCrestCache.set(k, ev.homeLogo);
    }
    if (ev.awayTeam && ev.awayLogo) {
      const k = normalizeTeamKey(ev.awayTeam);
      if (k) teamCrestCache.set(k, ev.awayLogo);
    }
  }
}

export function lookupCachedTeamCrest(teamName = '') {
  const norm = normalizeTeamKey(teamName);
  if (!norm) return '';
  if (teamCrestCache.has(norm)) return teamCrestCache.get(norm) || '';
  const stripped = norm.replace(/^(fc|ac|as|ss|ssc|sc|us|cf|cd|rb|afc|fk|sk)\s+/i, '').replace(/\s+(fc|sc|cf|afc|calcio)$/i, '').trim();
  if (stripped && teamCrestCache.has(stripped)) return teamCrestCache.get(stripped) || '';
  for (const [key, url] of teamCrestCache.entries()) {
    if (stripped.length >= 4 && (key.includes(stripped) || stripped.includes(key))) {
      return url;
    }
  }
  return '';
}
