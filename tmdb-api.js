/**
 * Aether Web — TMDB v3 Enrichment Service (Title Logos & Widescreen Wallpapers)
 * Mirrors Android's TmdbRepository.kt & XtreamTitleSanitizer.kt:
 *  - Sanitizes messy IPTV/Xtream titles ("IT | Dune: Part Two (2024) 4K HEVC" → "Dune: Part Two", 2024)
 *  - Uses direct TMDB ID when provided by Xtream, or scored title+year search fallback
 *  - Picks the crispest transparent official PNG title logo (it → en → null) & widescreen w1280 backdrop
 *  - Deduplicates in-flight requests and caches results in memory + localStorage (7-day TTL)
 */

const TMDB_BASE_URL = 'https://api.themoviedb.org/3';
const TMDB_IMAGE_BASE = 'https://image.tmdb.org/t/p/';
// Built-in public TMDB v3 read-only key matching the Android app (.env.example)
const DEFAULT_APP_TMDB_KEY = '1d586d99ddb384bc87198040b95b85d4';

const STORAGE_TMDB_KEY = 'aether_web_tmdb_key_v1';
const STORAGE_TMDB_CACHE_KEY = 'aether_web_tmdb_cache_v1';
const CACHE_TTL_MS = 7 * 24 * 60 * 60 * 1000; // 7 days
const MAX_PERSISTED_ENTRIES = 220;

const memoryCache = new Map(); // cacheKey -> { data, cachedAt }
const missCache = new Set(); // cacheKey that returned no match this session
const inFlight = new Map(); // cacheKey -> Promise<TmdbDetails|null>
let cacheHydrated = false;
let persistTimer = null;

// Concurrency limiter (max 4 simultaneous TMDB requests)
let activeRequests = 0;
const requestQueue = [];
const MAX_CONCURRENT = 4;

function runQueued(task) {
  return new Promise((resolve) => {
    const exec = async () => {
      activeRequests += 1;
      try {
        resolve(await task());
      } catch {
        resolve(null);
      } finally {
        activeRequests -= 1;
        if (requestQueue.length > 0) {
          const next = requestQueue.shift();
          next();
        }
      }
    };
    if (activeRequests < MAX_CONCURRENT) exec();
    else requestQueue.push(exec);
  });
}

// ── API Key Helpers ─────────────────────────────────────────────────────────
export function getCustomTmdbKey() {
  try {
    return (localStorage.getItem(STORAGE_TMDB_KEY) || '').trim();
  } catch {
    return '';
  }
}

export function saveCustomTmdbKey(rawKey) {
  try {
    const clean = String(rawKey || '').trim();
    if (clean) localStorage.setItem(STORAGE_TMDB_KEY, clean);
    else localStorage.removeItem(STORAGE_TMDB_KEY);
  } catch {}
}

function resolveTmdbAuth() {
  const custom = getCustomTmdbKey();
  const raw = custom || DEFAULT_APP_TMDB_KEY;
  if (!raw) return null;
  if (/^Bearer\s+/i.test(raw)) {
    return { apiKeyQuery: null, authHeader: raw };
  }
  if (raw.startsWith('eyJ') || raw.length > 48) {
    return { apiKeyQuery: null, authHeader: `Bearer ${raw}` };
  }
  return { apiKeyQuery: raw, authHeader: null };
}

// ── Cache Persistence ───────────────────────────────────────────────────────
function hydrateCache() {
  if (cacheHydrated) return;
  cacheHydrated = true;
  try {
    const raw = localStorage.getItem(STORAGE_TMDB_CACHE_KEY);
    if (!raw) return;
    const parsed = JSON.parse(raw);
    if (!parsed || typeof parsed !== 'object') return;
    const now = Date.now();
    Object.keys(parsed).forEach((k) => {
      const entry = parsed[k];
      if (entry && entry.data && now - (entry.cachedAt || 0) < CACHE_TTL_MS) {
        memoryCache.set(k, entry);
      }
    });
  } catch {
    // Ignore corrupted cache
  }
}

function schedulePersistCache() {
  if (persistTimer) return;
  persistTimer = setTimeout(() => {
    persistTimer = null;
    try {
      const entries = Array.from(memoryCache.entries())
        .sort((a, b) => (b[1].cachedAt || 0) - (a[1].cachedAt || 0))
        .slice(0, MAX_PERSISTED_ENTRIES);
      const obj = {};
      for (let i = 0; i < entries.length; i++) {
        obj[entries[i][0]] = entries[i][1];
      }
      localStorage.setItem(STORAGE_TMDB_CACHE_KEY, JSON.stringify(obj));
    } catch {
      // Ignore quota errors
    }
  }, 600);
}

export function clearTmdbCache() {
  memoryCache.clear();
  missCache.clear();
  try {
    localStorage.removeItem(STORAGE_TMDB_CACHE_KEY);
  } catch {}
}

// ── XtreamTitleSanitizer (1:1 port of XtreamTitleSanitizer.kt) ──────────────
const LEADING_COUNTRY_PREFIX_RE = /^\s*(?:[\[(]?[A-Z]{2,3}(?:[-_][A-Z0-9]{2,6})?[\])]?\s*[|:\-–—/]\s*)+/;
const LEADING_PROVIDER_PREFIX_RE = /^\s*(?:(?:SKY|PRIMAFILA|TOP|VIP|NEW|NOW|CINEMA|VOD|SERIE|SERIES|MOVIES|FILM)(?:\s+[A-Z0-9]{1,12}){0,2}\s*[|\-–—]\s*)+/i;
const BRACKETED_TAG_RE = /[\[\(]\s*(?:MULTI|SUB[\s\-_]*[A-Z]{2,4}|ITA|ENG|EN|IT|FR|DE|ES|DUAL|AUDIO|4K|UHD|FHD|HD|SD|HEVC|H\.?265|H\.?264|X265|X264|HDR10\+?|HDR|DV|DOLBY\s*VISION|1080P|720P|2160P|480P|BLURAY|BLU-RAY|WEB-?DL|WEBRIP|REMUX|CAM|TS|BDRIP|DVDRIP|3D|EXTENDED|DIRECTORS?\s*CUT|UNRATED|COMPLETE|S\d{1,2})\s*[\]\)]/gi;
const PAREN_YEAR_RE = /[\(\[]\s*((?:19|20)\d{2})\s*[\)\]]/g;
const TRAILING_YEAR_RE = /(?:^|\s|[-–—|])((?:19|20)\d{2})(?:\s*$|\s+(?:4K|UHD|FHD|HD|SD|1080p|720p|2160p|HEVC|H\.?265|H\.?264|x265|x264|HDR|BluRay|WEB-?DL|MULTI|ITA|ENG|SUB).*)/i;
const STANDALONE_QUALITY_RE = /(?:^|\s)(?:4K|UHD|FHD|FULL[\s\-]?HD|HD|SD|2160P|1080P|720P|480P|HEVC|H\.?265|H\.?264|X265|X264|HDR10\+?|HDR|DOLBY[\s\-]?VISION|DV|ATMOS|DTS|AAC|AC3|5\.1|7\.1|BLURAY|BLU[\s\-]?RAY|BDRIP|BRRIP|WEB[\s\-]?DL|WEBRIP|REMUX|DVDRIP|HDTV|MULTI[\s\-]?AUDIO|MULTI|DUAL[\s\-]?AUDIO|SUB[\s\-]?ITA|SUB[\s\-]?ENG|ITA[\s\-]?ENG|VOSTFR|VF|VO)(?=$|\s|[|/\-.,])/gi;
const FILE_EXT_RE = /\.(mkv|mp4|avi|mov|m4v|ts|m3u8)$/i;

function parseValidYear(raw) {
  const n = parseInt(String(raw || '').trim().slice(0, 4), 10);
  return Number.isFinite(n) && n >= 1900 && n <= 2035 ? n : null;
}

export function sanitizeIptvTitle(rawTitle, fallbackYear = '') {
  const raw = String(rawTitle || '').trim();
  if (!raw) return { cleanTitle: '', year: parseValidYear(fallbackYear) };

  let working = raw.replace(FILE_EXT_RE, '').replace(/_/g, ' ').trim();
  working = working.replace(BRACKETED_TAG_RE, ' ').trim();

  let prev;
  do {
    prev = working;
    working = working
      .replace(LEADING_COUNTRY_PREFIX_RE, '')
      .replace(LEADING_PROVIDER_PREFIX_RE, '')
      .trim();
  } while (working !== prev);

  if (working.includes('|')) {
    const parts = working.split('|').map((s) => s.trim()).filter(Boolean);
    if (parts.length >= 2 && parts[0].length <= 16) {
      working = parts.slice(1).join(' ');
    }
  }

  let extractedYear = null;
  const parenMatches = Array.from(working.matchAll(PAREN_YEAR_RE));
  if (parenMatches.length > 0) {
    const last = parenMatches[parenMatches.length - 1];
    const cand = parseValidYear(last[1]);
    if (cand !== null) {
      extractedYear = cand;
      const start = last.index;
      const end = start + last[0].length;
      working = working.slice(0, start) + working.slice(end);
    }
  }

  do {
    prev = working;
    working = working.replace(STANDALONE_QUALITY_RE, ' ');
  } while (working !== prev);

  if (extractedYear === null) {
    const trailing = working.match(TRAILING_YEAR_RE);
    if (trailing && typeof trailing.index === 'number') {
      const cand = parseValidYear(trailing[1]);
      const prefix = working.slice(0, trailing.index).trim();
      if (cand !== null && prefix.length >= 2) {
        extractedYear = cand;
        working = prefix;
      }
    }
  }

  working = working
    .replace(/\(\s*\)|\[\s*\]/g, ' ')
    .replace(/^[\s|\-–—:/•_]+/, '')
    .replace(/[\s|\-–—:/•_]+$/, '')
    .replace(/\s{2,}/g, ' ')
    .trim();

  return {
    cleanTitle: working || raw,
    year: extractedYear !== null ? extractedYear : parseValidYear(fallbackYear),
  };
}

// ── TMDB HTTP & Mapping ─────────────────────────────────────────────────────
function buildImageUrl(path, size) {
  const clean = String(path || '').trim();
  if (!clean) return '';
  if (/^https?:\/\//i.test(clean)) return clean;
  return `${TMDB_IMAGE_BASE}${size}${clean.startsWith('/') ? clean : '/' + clean}`;
}

function selectBestLogoUrl(logos, preferredLang = 'it') {
  if (!Array.isArray(logos) || logos.length === 0) return '';
  const raster = logos.filter((l) => l && l.file_path && !/\.svg$/i.test(l.file_path));
  if (raster.length === 0) return '';

  const langScore = (iso) => {
    const code = String(iso || '').toLowerCase();
    if (code === preferredLang.toLowerCase()) return 3;
    if (code === 'en') return 2;
    if (!code) return 1;
    return 0;
  };

  raster.sort((a, b) => {
    const ls = langScore(b.iso_639_1) - langScore(a.iso_639_1);
    if (ls !== 0) return ls;
    const vs = (Number(b.vote_average) || 0) - (Number(a.vote_average) || 0);
    if (vs !== 0) return vs;
    return (Number(b.width) || 0) - (Number(a.width) || 0);
  });

  return buildImageUrl(raster[0].file_path, 'w500');
}

function pickBestSearchCandidate(results, cleanTitle, year) {
  if (!Array.isArray(results) || results.length === 0) return null;
  const normQuery = String(cleanTitle || '').toLowerCase().trim();
  let best = null;
  let bestScore = -Infinity;

  for (let i = 0; i < results.length; i++) {
    const item = results[i];
    if (!item || !item.id) continue;
    const candTitle = String(item.title || item.name || '').toLowerCase().trim();
    const candOrig = String(item.original_title || item.original_name || '').toLowerCase().trim();
    const candYear = parseValidYear(item.release_date || item.first_air_date || '');

    let score = Math.min(Number(item.popularity) || 0, 100);
    if (candTitle === normQuery || candOrig === normQuery) score += 200;
    else if (candTitle.startsWith(normQuery) || normQuery.startsWith(candTitle)) score += 80;
    if (year !== null && candYear === year) score += 120;
    if (item.backdrop_path) score += 10;

    if (score > bestScore) {
      bestScore = score;
      best = item;
    }
  }
  return best;
}

async function tmdbFetchJson(path, params = {}) {
  const auth = resolveTmdbAuth();
  if (!auth) return null;

  const url = new URL(`${TMDB_BASE_URL}${path}`);
  Object.entries(params).forEach(([k, v]) => {
    if (v !== null && v !== undefined && v !== '') {
      url.searchParams.set(k, String(v));
    }
  });
  if (auth.apiKeyQuery) {
    url.searchParams.set('api_key', auth.apiKeyQuery);
  }

  const headers = { Accept: 'application/json' };
  if (auth.authHeader) headers.Authorization = auth.authHeader;

  const controller = new AbortController();
  const timeoutId = setTimeout(() => controller.abort(), 8000);
  try {
    const resp = await fetch(url.toString(), { headers, signal: controller.signal });
    if (!resp.ok) return null;
    return await resp.json();
  } catch {
    return null;
  } finally {
    clearTimeout(timeoutId);
  }
}

function mapDetailsDto(dto, mediaType) {
  if (!dto || !dto.id) return null;
  const isTv = mediaType === 'tv';
  const images = dto.images || {};
  const officialLogoUrl = selectBestLogoUrl(images.logos || [], 'it');

  const rawBackdrop =
    dto.backdrop_path ||
    (Array.isArray(images.backdrops) && images.backdrops[0] ? images.backdrops[0].file_path : '');
  const backdropUrl = buildImageUrl(rawBackdrop, 'w1280');
  const posterUrl = buildImageUrl(dto.poster_path, 'w500');

  const crew = (dto.credits && Array.isArray(dto.credits.crew)) ? dto.credits.crew : [];
  const cast = (dto.credits && Array.isArray(dto.credits.cast)) ? dto.credits.cast : [];

  let director = '';
  if (isTv) {
    if (Array.isArray(dto.created_by) && dto.created_by.length > 0) {
      director = dto.created_by.map((c) => c.name).filter(Boolean).slice(0, 2).join(', ');
    }
    if (!director) {
      director = crew
        .filter((c) => /executive producer|director/i.test(c.job || ''))
        .map((c) => c.name)
        .filter(Boolean)
        .slice(0, 2)
        .join(', ');
    }
  } else {
    director = crew
      .filter((c) => /^director$/i.test(c.job || ''))
      .map((c) => c.name)
      .filter(Boolean)
      .slice(0, 2)
      .join(', ');
  }

  const castNames = cast
    .slice()
    .sort((a, b) => (a.order || 0) - (b.order || 0))
    .slice(0, 5)
    .map((c) => c.name)
    .filter(Boolean)
    .join(', ');

  const genres = Array.isArray(dto.genres)
    ? dto.genres.map((g) => g && g.name).filter(Boolean).slice(0, 3)
    : [];

  const runtimeMinutes = isTv
    ? (Array.isArray(dto.episode_run_time) && dto.episode_run_time[0] ? Number(dto.episode_run_time[0]) : 0)
    : (Number(dto.runtime) || 0);

  return {
    tmdbId: Number(dto.id),
    mediaType,
    title: String((isTv ? dto.name || dto.original_name : dto.title || dto.original_title) || '').trim(),
    tagline: String(dto.tagline || '').trim(),
    overview: String(dto.overview || '').trim(),
    officialLogoUrl,
    backdropUrl,
    posterUrl,
    voteAverage: Number(dto.vote_average) || 0,
    releaseYear: String((isTv ? dto.first_air_date : dto.release_date) || '').slice(0, 4),
    runtimeMinutes,
    numberOfSeasons: isTv ? (Number(dto.number_of_seasons) || 0) : 0,
    genres,
    director,
    castNames,
  };
}

function buildCacheKey(item, forcedMediaType) {
  const mediaType = forcedMediaType || (item.kind === 'series' ? 'tv' : 'movie');
  const directId = parseInt(String(item.tmdbId || '').trim(), 10);
  if (Number.isFinite(directId) && directId > 0) {
    return `${mediaType}:id:${directId}`;
  }
  const san = sanitizeIptvTitle(item.title || '', item.year || '');
  return `${mediaType}:q:${san.cleanTitle.toLowerCase()}|${san.year || ''}`;
}

/**
 * Synchronous cache read so Hero / Carousel can render immediately without flicker.
 */
export function getCachedTmdbForItem(item, forcedMediaType = null) {
  if (!item) return null;
  hydrateCache();
  const key = buildCacheKey(item, forcedMediaType);
  const entry = memoryCache.get(key);
  if (!entry || !entry.data) return null;
  if (Date.now() - (entry.cachedAt || 0) >= CACHE_TTL_MS) {
    memoryCache.delete(key);
    return null;
  }
  return entry.data;
}

/**
 * Fetch TMDB official logo, widescreen w1280 backdrop, poster & Italian metadata
 * for a Movie or TV Series item.
 */
export async function enrichMediaItemWithTmdb(item, forcedMediaType = null) {
  if (!item || !item.title) return null;
  hydrateCache();

  const mediaType = forcedMediaType || (item.kind === 'series' ? 'tv' : 'movie');
  const key = buildCacheKey(item, mediaType);

  const cached = getCachedTmdbForItem(item, mediaType);
  if (cached) return cached;
  if (missCache.has(key)) return null;
  if (inFlight.has(key)) return inFlight.get(key);

  const promise = runQueued(async () => {
    const directId = parseInt(String(item.tmdbId || '').trim(), 10);
    let resolvedId = Number.isFinite(directId) && directId > 0 ? directId : null;

    if (!resolvedId) {
      const san = sanitizeIptvTitle(item.title, item.year || '');
      if (!san.cleanTitle || san.cleanTitle.length < 2) {
        missCache.add(key);
        return null;
      }

      const searchPath = mediaType === 'tv' ? '/search/tv' : '/search/movie';
      const yearParam = mediaType === 'tv' ? 'first_air_date_year' : 'year';
      let searchRes = await tmdbFetchJson(searchPath, {
        query: san.cleanTitle,
        language: 'it-IT',
        [yearParam]: san.year || undefined,
      });

      let results = searchRes && Array.isArray(searchRes.results) ? searchRes.results : [];
      if (results.length === 0 && san.year) {
        // Retry without year constraint (matching Android TmdbRepository.kt)
        searchRes = await tmdbFetchJson(searchPath, {
          query: san.cleanTitle,
          language: 'it-IT',
        });
        results = searchRes && Array.isArray(searchRes.results) ? searchRes.results : [];
      }

      const best = pickBestSearchCandidate(results, san.cleanTitle, san.year);
      if (!best || !best.id) {
        missCache.add(key);
        return null;
      }
      resolvedId = best.id;
    }

    const detailsPath = mediaType === 'tv' ? `/tv/${resolvedId}` : `/movie/${resolvedId}`;
    const dto = await tmdbFetchJson(detailsPath, {
      language: 'it-IT',
      append_to_response: 'images,credits',
      include_image_language: 'it,en,null',
    });

    const mapped = mapDetailsDto(dto, mediaType);
    if (!mapped) {
      missCache.add(key);
      return null;
    }

    memoryCache.set(key, { data: mapped, cachedAt: Date.now() });
    schedulePersistCache();
    return mapped;
  });

  inFlight.set(key, promise);
  try {
    return await promise;
  } finally {
    inFlight.delete(key);
  }
}

/**
 * Enrich a Live TV EPG program title (matching Android TmdbRepository.enrichProgramTitle)
 * so on-air movies/series in the Home Hero Carousel show widescreen TMDB artwork + logo.
 */
export async function enrichProgramTitleWithTmdb(programTitle) {
  const cleanedRaw = String(programTitle || '')
    .replace(/\s*[-–:|•]\s*(Stagione|Ep\.?|Episodio|Parte|Pt\.?|S\d+E\d+).*$/i, '')
    .replace(/\((Replica|1a\s*TV|Prima\s*TV|Live|Diretta|HD|4K|R)\)/gi, '')
    .replace(/\b(1a\s*TV|Prima\s*visione|Diretta|Live)\b/gi, '')
    .replace(/^[\s\-–:|•]+|[\s\-–:|•]+$/g, '')
    .trim();
  if (cleanedRaw.length < 3) return null;

  hydrateCache();
  const key = `prog:${cleanedRaw.toLowerCase()}`;
  const entry = memoryCache.get(key);
  if (entry && entry.data && Date.now() - (entry.cachedAt || 0) < CACHE_TTL_MS) {
    return entry.data;
  }
  if (missCache.has(key)) return null;
  if (inFlight.has(key)) return inFlight.get(key);

  const promise = runQueued(async () => {
    const san = sanitizeIptvTitle(cleanedRaw, '');
    const query = san.cleanTitle || cleanedRaw;
    if (query.length < 3) {
      missCache.add(key);
      return null;
    }

    const search = await tmdbFetchJson('/search/multi', {
      query,
      language: 'it-IT',
    });
    const results = (search && Array.isArray(search.results) ? search.results : []).filter(
      (r) => (r.media_type === 'movie' || r.media_type === 'tv') && (r.backdrop_path || r.poster_path)
    );
    const best = pickBestSearchCandidate(results, query, san.year);
    if (!best || !best.id) {
      missCache.add(key);
      return null;
    }

    const mediaType = best.media_type === 'tv' ? 'tv' : 'movie';
    const dto = await tmdbFetchJson(mediaType === 'tv' ? `/tv/${best.id}` : `/movie/${best.id}`, {
      language: 'it-IT',
      append_to_response: 'images,credits',
      include_image_language: 'it,en,null',
    });
    const mapped = mapDetailsDto(dto, mediaType) || {
      tmdbId: best.id,
      mediaType,
      title: String(best.title || best.name || cleanedRaw).trim(),
      tagline: '',
      overview: String(best.overview || '').trim(),
      officialLogoUrl: '',
      backdropUrl: buildImageUrl(best.backdrop_path, 'w1280') || buildImageUrl(best.poster_path, 'w500'),
      posterUrl: buildImageUrl(best.poster_path, 'w500'),
      voteAverage: Number(best.vote_average) || 0,
      releaseYear: String(best.release_date || best.first_air_date || '').slice(0, 4),
      runtimeMinutes: 0,
      numberOfSeasons: 0,
      genres: [],
      director: '',
      castNames: '',
    };

    memoryCache.set(key, { data: mapped, cachedAt: Date.now() });
    schedulePersistCache();
    return mapped;
  });

  inFlight.set(key, promise);
  try {
    return await promise;
  } finally {
    inFlight.delete(key);
  }
}
