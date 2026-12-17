/**
 * Aether Web — High-Performance IPTV Client
 * Modular architecture with:
 *  1. VirtualGrid windowed scrolling (overscan = 5 elements)
 *  2. Dedicated Web Worker background M3U/Xtream parsing + IndexedDB cache
 *  3. 300ms debounced search, memoized category/item selectors, lazy+async images with inline SVG fallbacks
 *  4. Hardened video player lifecycle cleanup, instant skeleton loader, and keyboard arrow zapping
 */

import {
  getCachedCatalog,
  saveCachedCatalog,
  saveRawM3uSource,
  getRawM3uSource,
  clearProfileIndexedData,
  clearAllCachedCatalogs,
} from './storage.js';
import { parseM3uInBackground, normalizeXtreamInBackground } from './parser-client.js';
import { VirtualGrid } from './virtual-grid.js';
import { AetherVideoPlayer } from './player.js';
import {
  HomeDashboardController,
  createSkySportWordmarkSvg,
  applyDarkLogoContrast,
} from './home-dashboard.js';
import { CinematicCatalogController } from './cinematic-catalog.js';
import {
  clearSportsCache,
  fetchLiveSportEvents,
  saveApiSportsKey,
  parseSkySport25xChannel,
  isNoProgrammingEpgTitle,
  isSportsChannel,
  isFreeToAirChannel,
  isExcludedEntertainmentOrCinema,
} from './sports-api.js';
import {
  getCustomTmdbKey,
  saveCustomTmdbKey,
  clearTmdbCache,
} from './tmdb-api.js';

const STORAGE_PROFILES_KEY = 'aether_web_profiles_v1';
const STORAGE_ACTIVE_ID_KEY = 'aether_web_active_profile_v1';
const STORAGE_FAVORITES_KEY = 'aether_web_favorites_v1';
const STORAGE_PROXY_KEY = 'aether_web_proxy_url_v1';
const STORAGE_WATCH_HISTORY_KEY = 'aether_web_watch_history_v1';
const SYNC_PREFIX = 'AETHER1-';
const SEARCH_DEBOUNCE_MS = 300;
const VIRTUAL_OVERSCAN = 5;

const state = {
  profiles: [],
  activeProfileId: null,
  favorites: new Set(),
  watchHistory: [],
  proxyUrl: '',
  tab: 'home', // 'home' | 'live' | 'movies' | 'series' | 'favorites'
  category: 'Tutti',
  search: '',
  catalog: {
    live: [],
    movies: [],
    series: [],
  },
  categories: {
    live: [],
    movies: [],
    series: [],
  },
  epgMap: new Map(),
  sportsState: {
    events: [],
    liveCount: 0,
    source: 'none',
    hasApiSportsKey: false,
    error: '',
  },
  sportsLoading: false,
  sportsFetchedOnce: false,
  cacheUpdatedAt: null,
  loadedFromCache: false,
  catalogVersion: 0,
  favoritesVersion: 0,
  loadRequestId: 0,
  epgFetchToken: 0,
};

// Track broken image URLs so scrolling back renders the SVG fallback immediately
const failedImageUrls = new Set();

// ── Lightweight Inline SVG Fallback Templates (cloned per card, zero HTML parsing) ─
const SVG_NS = 'http://www.w3.org/2000/svg';

function createSvgTemplate(kind) {
  const svg = document.createElementNS(SVG_NS, 'svg');
  svg.setAttribute('viewBox', '0 0 24 24');
  svg.setAttribute('fill', 'none');
  svg.setAttribute('stroke', 'currentColor');
  svg.setAttribute('stroke-width', '1.8');
  svg.setAttribute('stroke-linecap', 'round');
  svg.setAttribute('stroke-linejoin', 'round');
  svg.setAttribute('aria-hidden', 'true');
  svg.classList.add('svg-fallback-icon');

  if (kind === 'live') {
    // Crisp TV screen icon
    const rect = document.createElementNS(SVG_NS, 'rect');
    rect.setAttribute('x', '2');
    rect.setAttribute('y', '6');
    rect.setAttribute('width', '20');
    rect.setAttribute('height', '13');
    rect.setAttribute('rx', '2.5');
    const ant = document.createElementNS(SVG_NS, 'path');
    ant.setAttribute('d', 'm8 2 4 4 4-4');
    const play = document.createElementNS(SVG_NS, 'polygon');
    play.setAttribute('points', '10 10 15 12.5 10 15 10 10');
    play.setAttribute('fill', 'currentColor');
    play.setAttribute('stroke', 'none');
    svg.append(rect, ant, play);
  } else {
    // Crisp Film / VOD icon
    const rect = document.createElementNS(SVG_NS, 'rect');
    rect.setAttribute('x', '3');
    rect.setAttribute('y', '4');
    rect.setAttribute('width', '18');
    rect.setAttribute('height', '16');
    rect.setAttribute('rx', '2.5');
    const lines = document.createElementNS(SVG_NS, 'path');
    lines.setAttribute('d', 'M7 4v16M17 4v16M3 9h4M3 15h4M17 9h4M17 15h4');
    svg.append(rect, lines);
  }
  return svg;
}

const LIVE_FALLBACK_SVG = createSvgTemplate('live');
const VOD_FALLBACK_SVG = createSvgTemplate('vod');

// ── Performance Utilities: Debounce & Memoization ───────────────────────────
function debounce(fn, delayMs) {
  let timerId = null;
  const debounced = (...args) => {
    if (timerId !== null) clearTimeout(timerId);
    timerId = setTimeout(() => {
      timerId = null;
      fn(...args);
    }, delayMs);
  };
  debounced.cancel = () => {
    if (timerId !== null) {
      clearTimeout(timerId);
      timerId = null;
    }
  };
  return debounced;
}

/**
 * Lightweight single-slot keyed memoization (equivalent to React useMemo).
 */
function createMemo(compute) {
  let lastKey = null;
  let lastValue = null;
  return (key, ...args) => {
    if (key === lastKey) return lastValue;
    lastKey = key;
    lastValue = compute(...args);
    return lastValue;
  };
}

// ── Memoized Selectors ──────────────────────────────────────────────────────
const memoizedFavorites = createMemo(() => {
  const favs = state.favorites;
  if (favs.size === 0) return [];
  const result = [];
  const lists = [state.catalog.live, state.catalog.movies, state.catalog.series];
  for (let l = 0; l < lists.length; l++) {
    const arr = lists[l];
    for (let i = 0; i < arr.length; i++) {
      if (favs.has(arr[i].id)) result.push(arr[i]);
    }
  }
  return result;
});

function getFavoriteItems() {
  return memoizedFavorites(`${state.catalogVersion}:${state.favoritesVersion}`);
}

const memoizedFavoriteCategories = createMemo((favItems) => {
  const counts = new Map();
  for (let i = 0; i < favItems.length; i++) {
    const cat = favItems[i].category || 'Generale';
    counts.set(cat, (counts.get(cat) || 0) + 1);
  }
  const list = [];
  counts.forEach((count, name) => list.push({ name, count }));
  return list;
});

function getCurrentSourceList() {
  if (state.tab === 'live') return state.catalog.live;
  if (state.tab === 'movies') return state.catalog.movies;
  if (state.tab === 'series') return state.catalog.series;
  return getFavoriteItems();
}

function getCurrentCategoryEntries() {
  if (state.tab === 'live') return state.categories.live;
  if (state.tab === 'movies') return state.categories.movies;
  if (state.tab === 'series') return state.categories.series;
  const favItems = getFavoriteItems();
  return memoizedFavoriteCategories(`${state.catalogVersion}:${state.favoritesVersion}`, favItems);
}

const memoizedFilteredItems = createMemo((base, category, queryLower) => {
  const filterByCat = category !== 'Tutti';
  if (!filterByCat && !queryLower) return base;

  const out = [];
  for (let i = 0; i < base.length; i++) {
    const item = base[i];
    if (filterByCat && item.category !== category) continue;
    if (queryLower) {
      const searchKey = item._search || `${item.title} ${item.category}`.toLowerCase();
      if (!searchKey.includes(queryLower)) continue;
    }
    out.push(item);
  }
  return out;
});

function getFilteredItems() {
  const base = getCurrentSourceList();
  const queryLower = state.search.trim().toLowerCase();
  const favDep = state.tab === 'favorites' ? state.favoritesVersion : 0;
  const memoKey = `${state.tab}|${state.category}|${queryLower}|${state.catalogVersion}|${favDep}`;
  return memoizedFilteredItems(memoKey, base, state.category, queryLower);
}

// ── DOM References ──────────────────────────────────────────────────────────
const $ = (id) => document.getElementById(id);

const el = {
  brandHomeBtn: $('brandHomeBtn'),
  navTabs: Array.from(document.querySelectorAll('.nav-tab')),
  countLive: $('countLive'),
  countMovies: $('countMovies'),
  countSeries: $('countSeries'),
  countFav: $('countFav'),
  searchInput: $('searchInput'),
  profileSelect: $('profileSelect'),
  openSourceModalBtn: $('openSourceModalBtn'),
  openSettingsModalBtn: $('openSettingsModalBtn'),

  statusBanner: $('statusBanner'),
  statusBannerText: $('statusBannerText'),
  statusBannerClose: $('statusBannerClose'),

  onboardingView: $('onboardingView'),
  heroSyncAndroidBtn: $('heroSyncAndroidBtn'),
  heroAddXtreamBtn: $('heroAddXtreamBtn'),
  heroAddM3uBtn: $('heroAddM3uBtn'),

  homeView: $('homeView'),
  cinematicView: $('cinematicView'),
  catalogView: $('catalogView'),
  categoryStrip: $('categoryStrip'),
  catalogSummary: $('catalogSummary'),
  refreshCatalogBtn: $('refreshCatalogBtn'),
  copySyncLinkBtn: $('copySyncLinkBtn'),
  catalogLoader: $('catalogLoader'),
  catalogLoaderText: $('catalogLoaderText'),
  catalogContent: $('catalogContent'),

  sourceModal: $('sourceModal'),
  closeSourceModalBtn: $('closeSourceModalBtn'),
  sourceTabs: Array.from(document.querySelectorAll('[data-source-tab]')),
  androidSyncForm: $('androidSyncForm'),
  syncCodeInput: $('syncCodeInput'),
  xtreamForm: $('xtreamForm'),
  xtName: $('xtName'),
  xtServer: $('xtServer'),
  xtUser: $('xtUser'),
  xtPass: $('xtPass'),
  m3uForm: $('m3uForm'),
  m3uName: $('m3uName'),
  m3uUrl: $('m3uUrl'),
  m3uFile: $('m3uFile'),
  savedProfilesSection: $('savedProfilesSection'),
  savedProfilesContainer: $('savedProfilesContainer'),

  settingsModal: $('settingsModal'),
  closeSettingsModalBtn: $('closeSettingsModalBtn'),
  webSettingsForm: $('webSettingsForm'),
  proxyUrlInput: $('proxyUrlInput'),
  tmdbKeyInput: $('tmdbKeyInput'),
  clearProxyBtn: $('clearProxyBtn'),
  clearCacheBtn: $('clearCacheBtn'),

  episodesModal: $('episodesModal'),
  closeEpisodesModalBtn: $('closeEpisodesModalBtn'),
  episodesModalTitle: $('episodesModalTitle'),
  episodesModalMeta: $('episodesModalMeta'),
  seasonPills: $('seasonPills'),
  episodesList: $('episodesList'),

  playerModal: $('playerModal'),
  closePlayerModalBtn: $('closePlayerModalBtn'),
  playerTitle: $('playerTitle'),
  playerSubtitle: $('playerSubtitle'),
  playerVideoStage: $('playerVideoStage'),
  video: $('aetherVideo'),
  playerUnmuteBtn: $('playerUnmuteBtn'),
  playerSkeleton: $('playerSkeleton'),
  playerSkeletonTitle: $('playerSkeletonTitle'),
  playerSkeletonSub: $('playerSkeletonSub'),
  playerErrorOverlay: $('playerErrorOverlay'),
  playerErrorTitle: $('playerErrorTitle'),
  playerErrorDetail: $('playerErrorDetail'),
  playerErrorProxyBtn: $('playerErrorProxyBtn'),
  playerErrorRetryBtn: $('playerErrorRetryBtn'),
  playerErrorCopyBtn: $('playerErrorCopyBtn'),
  playerErrorDirectBtn: $('playerErrorDirectBtn'),
  playerStatus: $('playerStatus'),
  playerZapHint: $('playerZapHint'),
  playerPrevBtn: $('playerPrevBtn'),
  playerNextBtn: $('playerNextBtn'),
  playerRetryEngineBtn: $('playerRetryEngineBtn'),
  playerPipBtn: $('playerPipBtn'),
  playerFullscreenBtn: $('playerFullscreenBtn'),
};

let virtualGrid = null;
let videoPlayer = null;
let homeController = null;
let cinematicController = null;
let lastCategoryStripKey = null;

// ── Base64URL Android Sync Codec (1:1 with AetherWebSyncCodec.kt) ───────────
function encodeBase64Url(str) {
  const bytes = new TextEncoder().encode(str);
  let bin = '';
  for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
  return btoa(bin).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

function decodeBase64Url(b64) {
  const normalized = b64.replace(/-/g, '+').replace(/_/g, '/');
  const pad = normalized.length % 4 === 0 ? '' : '='.repeat(4 - (normalized.length % 4));
  const bin = atob(normalized + pad);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  return new TextDecoder().decode(bytes);
}

function decodeAndroidSyncCode(rawInput) {
  const trimmed = String(rawInput || '').trim();
  if (!trimmed) return null;
  let token = trimmed;
  const hashIdx = trimmed.toLowerCase().indexOf('#sync=');
  const paramIdx = trimmed.toLowerCase().indexOf('sync=');
  if (hashIdx >= 0) {
    token = trimmed.slice(hashIdx + 6).split('&')[0].trim();
  } else if (paramIdx >= 0 && !trimmed.startsWith(SYNC_PREFIX)) {
    token = trimmed.slice(paramIdx + 5).split('&')[0].trim();
  }
  if (!token.startsWith(SYNC_PREFIX)) return null;
  try {
    const json = JSON.parse(decodeBase64Url(token.slice(SYNC_PREFIX.length)));
    const type = String(json.t || '').toUpperCase();
    if (type !== 'XTREAM' && type !== 'M3U_URL') return null;
    if (json.ak && String(json.ak).trim()) {
      saveApiSportsKey(String(json.ak).trim());
    }
    return {
      name: String(json.n || 'Aether').trim() || 'Aether',
      type,
      serverUrl: String(json.s || '').trim(),
      username: String(json.u || '').trim(),
      password: String(json.p || ''),
      m3uUrl: String(json.m || '').trim(),
      epgUrl: String(json.e || '').trim(),
      userAgent: String(json.ua || '').trim(),
    };
  } catch {
    return null;
  }
}

function encodeProfileToSyncCode(profile) {
  if (!profile || (profile.type !== 'XTREAM' && profile.type !== 'M3U_URL')) return null;
  const payload = { v: 1, n: profile.name || 'Aether', t: profile.type };
  if (profile.type === 'XTREAM') {
    payload.s = profile.serverUrl;
    payload.u = profile.username;
    payload.p = profile.password;
  } else {
    payload.m = profile.m3uUrl;
  }
  if (profile.epgUrl) payload.e = profile.epgUrl;
  if (profile.userAgent) payload.ua = profile.userAgent;
  return SYNC_PREFIX + encodeBase64Url(JSON.stringify(payload));
}

// ── Lightweight Settings Storage (Profiles Metadata, Favorites, Proxy) ──────
function loadLightweightSettings() {
  try {
    const rawProfiles = localStorage.getItem(STORAGE_PROFILES_KEY);
    if (rawProfiles) {
      const parsed = JSON.parse(rawProfiles);
      if (Array.isArray(parsed)) state.profiles = parsed;
    }
    state.activeProfileId = localStorage.getItem(STORAGE_ACTIVE_ID_KEY) || null;
    const rawFav = localStorage.getItem(STORAGE_FAVORITES_KEY);
    if (rawFav) {
      const arr = JSON.parse(rawFav);
      if (Array.isArray(arr)) state.favorites = new Set(arr);
    }
    const rawHistory = localStorage.getItem(STORAGE_WATCH_HISTORY_KEY);
    if (rawHistory) {
      const hist = JSON.parse(rawHistory);
      if (Array.isArray(hist)) state.watchHistory = hist;
    }
    state.proxyUrl = (localStorage.getItem(STORAGE_PROXY_KEY) || '').trim();
  } catch {
    // Ignore corrupted localStorage gracefully
  }
}

function saveWatchHistory() {
  try {
    localStorage.setItem(STORAGE_WATCH_HISTORY_KEY, JSON.stringify(state.watchHistory.slice(0, 30)));
  } catch {}
}

function recordWatchProgress(item, positionSec, durationSec) {
  if (!item || item.kind === 'live' || !item.streamUrl) return;
  const pos = Math.floor(Number(positionSec) || 0);
  const dur = Math.floor(Number(durationSec) || 0);
  if (pos < 2) return;

  const entryId = item.id || item.streamUrl;
  // Remove if effectively finished (>= 96%)
  if (dur > 60 && pos / dur >= 0.96) {
    state.watchHistory = state.watchHistory.filter((h) => h.id !== entryId);
    saveWatchHistory();
    return;
  }

  const nextEntry = {
    id: entryId,
    kind: item.kind || 'movies',
    isEpisode: Boolean(item.isEpisode),
    seriesId: item.seriesId || '',
    title: item.title || 'Contenuto',
    subtitle: item.subtitle || item.category || '',
    category: item.category || '',
    logo: item.logo || '',
    backdrop: item.backdrop || '',
    streamUrl: item.streamUrl,
    positionSec: pos,
    durationSec: dur,
    updatedAt: Date.now(),
  };

  state.watchHistory = [
    nextEntry,
    ...state.watchHistory.filter((h) => h.id !== entryId),
  ].slice(0, 30);
  saveWatchHistory();
}

function removeWatchHistoryEntry(entryId) {
  state.watchHistory = state.watchHistory.filter((h) => h.id !== entryId);
  saveWatchHistory();
  if (state.tab === 'home' || state.tab === 'movies' || state.tab === 'series') {
    renderCurrentView();
  }
}

function saveLightweightSettings() {
  try {
    // Strip heavy rawM3u blobs from localStorage — those live in IndexedDB
    const leanProfiles = state.profiles.map((p) => {
      if (!p || !('rawM3u' in p)) return p;
      const copy = { ...p };
      delete copy.rawM3u;
      return copy;
    });
    localStorage.setItem(STORAGE_PROFILES_KEY, JSON.stringify(leanProfiles));
    if (state.activeProfileId) {
      localStorage.setItem(STORAGE_ACTIVE_ID_KEY, state.activeProfileId);
    } else {
      localStorage.removeItem(STORAGE_ACTIVE_ID_KEY);
    }
    localStorage.setItem(STORAGE_FAVORITES_KEY, JSON.stringify(Array.from(state.favorites)));
    localStorage.setItem(STORAGE_PROXY_KEY, state.proxyUrl);
  } catch {
    // Ignore storage quota errors
  }
}

/**
 * Migrate any legacy localStorage M3U_INLINE rawM3u blobs into IndexedDB.
 */
async function migrateLegacyInlineProfiles() {
  let migrated = false;
  for (let i = 0; i < state.profiles.length; i++) {
    const p = state.profiles[i];
    if (p && p.type === 'M3U_INLINE' && typeof p.rawM3u === 'string' && p.rawM3u.length > 0) {
      await saveRawM3uSource(p.id, p.rawM3u);
      delete p.rawM3u;
      migrated = true;
    }
  }
  if (migrated) saveLightweightSettings();
}

function getActiveProfile() {
  return state.profiles.find((p) => p.id === state.activeProfileId) || state.profiles[0] || null;
}

function upsertProfile(profileData) {
  const existing = state.profiles.find((p) => {
    if (p.type !== profileData.type) return false;
    if (p.type === 'XTREAM') {
      return (
        normalizeServer(p.serverUrl) === normalizeServer(profileData.serverUrl) &&
        p.username === profileData.username
      );
    }
    if (p.type === 'M3U_URL') return p.m3uUrl === profileData.m3uUrl;
    return false;
  });

  if (existing) {
    Object.assign(existing, profileData);
    state.activeProfileId = existing.id;
    saveLightweightSettings();
    return existing;
  }

  const created = {
    id: 'prof_' + Date.now() + '_' + Math.random().toString(36).slice(2, 7),
    ...profileData,
  };
  state.profiles.push(created);
  state.activeProfileId = created.id;
  saveLightweightSettings();
  return created;
}

async function deleteProfile(id) {
  state.profiles = state.profiles.filter((p) => p.id !== id);
  if (state.activeProfileId === id) {
    state.activeProfileId = state.profiles[0] ? state.profiles[0].id : null;
  }
  saveLightweightSettings();
  await clearProfileIndexedData(id);
  renderProfileSelect();
  renderSavedProfiles();

  if (state.activeProfileId) {
    loadActiveProfileCatalog({ forceRefresh: false });
  } else {
    applyCatalogData({ live: [], movies: [], series: [], categories: { live: [], movies: [], series: [] } }, null, false);
    showOnboarding(true);
  }
}

// ── Network / Proxy Helpers ─────────────────────────────────────────────────
function normalizeServer(url) {
  let s = String(url || '').trim();
  if (!s) return '';
  if (!/^https?:\/\//i.test(s)) s = 'http://' + s;
  return s.replace(/\/+$/, '');
}

function proxifyUrl(url, item = null) {
  const clean = String(url || '').trim();
  if (!clean) return '';
  if (!state.proxyUrl) return clean;

  const activeProfile = getActiveProfile();
  const ua = (item && item.userAgent) || (activeProfile && activeProfile.userAgent) || '';
  const ref = (item && item.referer) || '';

  let proxied;
  if (state.proxyUrl.includes('{url}')) {
    proxied = state.proxyUrl.replace('{url}', encodeURIComponent(clean));
  } else {
    const sep =
      state.proxyUrl.endsWith('=') || state.proxyUrl.endsWith('?')
        ? ''
        : state.proxyUrl.includes('?')
          ? '&url='
          : '?url=';
    proxied = state.proxyUrl + sep + encodeURIComponent(clean);
  }

  if (ua && proxied.includes('?')) proxied += `&ua=${encodeURIComponent(ua)}`;
  if (ref && proxied.includes('?')) proxied += `&ref=${encodeURIComponent(ref)}`;
  return proxied;
}

function decodeAllOriginsPayload(rawJsonText) {
  const parsed = JSON.parse(rawJsonText);
  const content = parsed && typeof parsed.contents === 'string' ? parsed.contents : '';
  if (!content) return '';
  if (content.startsWith('data:')) {
    const commaIdx = content.indexOf(',');
    if (commaIdx === -1) return '';
    const meta = content.slice(0, commaIdx);
    const payload = content.slice(commaIdx + 1);
    if (meta.includes(';base64')) {
      const bin = atob(payload);
      const bytes = new Uint8Array(bin.length);
      for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
      return new TextDecoder('utf-8', { fatal: false }).decode(bytes);
    }
    return decodeURIComponent(payload);
  }
  return content;
}

async function fetchWithTimeout(url, timeoutMs = 15000) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    return await fetch(url, { signal: controller.signal });
  } finally {
    clearTimeout(timer);
  }
}

function looksLikeUnexpectedHtmlError(text, originalUrl) {
  const trimmed = String(text || '').trimStart();
  if (!trimmed) return true;
  const lower = trimmed.slice(0, 200).toLowerCase();
  const isHtml = lower.startsWith('<!doctype html') || lower.startsWith('<html') || lower.startsWith('<head');
  if (!isHtml) return false;
  // M3U / Xtream JSON / XMLTV endpoints never legitimately return HTML
  const urlLower = String(originalUrl || '').toLowerCase();
  return !urlLower.endsWith('.html') && !urlLower.endsWith('.htm');
}

async function fetchText(url) {
  const clean = String(url || '').trim();
  const target = proxifyUrl(clean);
  let lastErr = null;

  // 1. Primary attempt (either user's custom proxy or direct browser fetch)
  try {
    const resp = await fetchWithTimeout(target, 15000);
    if (resp.ok) {
      return await resp.text();
    }
    lastErr = new Error(`HTTP ${resp.status}`);
  } catch (err) {
    lastErr = err;
  }

  // If the user explicitly configured a personal proxy, don't silently route through public relays
  if (state.proxyUrl) {
    throw lastErr || new Error('Failed to fetch');
  }

  // 2. If page is HTTPS and URL is HTTP, try transparent HTTPS upgrade directly first
  if (window.location.protocol === 'https:' && /^http:\/\//i.test(clean)) {
    try {
      const upgraded = clean.replace(/^http:\/\//i, 'https://');
      const resp = await fetchWithTimeout(upgraded, 10000);
      if (resp.ok) {
        const text = await resp.text();
        if (!looksLikeUnexpectedHtmlError(text, clean)) return text;
      }
    } catch {
      // Continue to automatic CORS relay fallbacks
    }
  }

  // 3. Automatic public CORS relay fallbacks (bypasses browser CORS & HTTP-on-HTTPS blocks for M3U/Xtream)
  const enc = encodeURIComponent(clean);
  const relays = [
    {
      url: `https://api.allorigins.win/raw?url=${enc}`,
      parse: (txt) => txt,
      timeoutMs: 12000,
    },
    {
      url: `https://api.allorigins.win/get?url=${enc}`,
      parse: (txt) => decodeAllOriginsPayload(txt),
      timeoutMs: 12000,
    },
    {
      url: `https://api.codetabs.com/v1/proxy/?quest=${enc}`,
      parse: (txt) => txt,
      timeoutMs: 10000,
    },
  ];

  for (const relay of relays) {
    try {
      const resp = await fetchWithTimeout(relay.url, relay.timeoutMs);
      if (!resp.ok) continue;
      const raw = await resp.text();
      const decoded = relay.parse(raw);
      if (decoded && !looksLikeUnexpectedHtmlError(decoded, clean)) {
        return decoded;
      }
    } catch {
      // Try next relay
    }
  }

  throw lastErr || new Error('Failed to fetch');
}

async function fetchJson(url) {
  const text = await fetchText(url);
  return JSON.parse(text);
}

// ── Catalog Hydration, Background Parsing & IndexedDB Cache ─────────────────
function computeCategoryIndexIfMissing(items) {
  const counts = new Map();
  for (let i = 0; i < items.length; i++) {
    const cat = items[i].category || 'Generale';
    counts.set(cat, (counts.get(cat) || 0) + 1);
  }
  const out = [];
  counts.forEach((count, name) => out.push({ name, count }));
  return out;
}

function applyCatalogData(data, updatedAt, fromCache) {
  const live = Array.isArray(data.live) ? data.live : [];
  const movies = Array.isArray(data.movies) ? data.movies : [];
  const series = Array.isArray(data.series) ? data.series : [];
  const cats = data.categories || {};

  state.catalog = { live, movies, series };
  state.categories = {
    live: Array.isArray(cats.live) ? cats.live : computeCategoryIndexIfMissing(live),
    movies: Array.isArray(cats.movies) ? cats.movies : computeCategoryIndexIfMissing(movies),
    series: Array.isArray(cats.series) ? cats.series : computeCategoryIndexIfMissing(series),
  };
  state.cacheUpdatedAt = updatedAt || Date.now();
  state.loadedFromCache = Boolean(fromCache);
  state.category = 'Tutti';
  state.catalogVersion += 1;
  state.epgMap = new Map();
  lastCategoryStripKey = null;
  if (cinematicController) cinematicController.resetForNewCatalog();

  updateTabCounts();
  renderCurrentView();
  prefetchHomeShortEpg();
  ensureSportsEventsLoaded(false);
}

// ── API-Sports Live Events & Background Xtream Short EPG ────────────────────
async function ensureSportsEventsLoaded(forceRefresh = false) {
  if (state.sportsLoading && !forceRefresh) return;
  if (!forceRefresh && state.sportsFetchedOnce && state.sportsState.events.length > 0) return;

  state.sportsLoading = true;
  if (state.tab === 'home' && getActiveProfile()) renderHomeView();

  try {
    const res = await fetchLiveSportEvents({ forceRefresh });
    state.sportsState = res;
    state.sportsFetchedOnce = true;
  } catch {
    state.sportsFetchedOnce = true;
  } finally {
    state.sportsLoading = false;
    if (state.tab === 'home' && getActiveProfile()) renderHomeView();
  }
}

function decodeXtreamBase64Text(b64) {
  if (!b64) return '';
  try {
    const bin = atob(String(b64));
    const bytes = new Uint8Array(bin.length);
    for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
    return new TextDecoder('utf-8', { fatal: false }).decode(bytes).trim();
  } catch {
    return String(b64);
  }
}

async function prefetchHomeShortEpg() {
  const profile = getActiveProfile();
  if (!profile || profile.type !== 'XTREAM' || state.catalog.live.length === 0) return;

  const token = ++state.epgFetchToken;
  const base = normalizeServer(profile.serverUrl);
  const u = encodeURIComponent(profile.username);
  const p = encodeURIComponent(profile.password);

  // Build prioritized EPG queue:
  // 1) Leading live channels for "Cosa c'è in TV oggi"
  // 2) Playable Sports-category channels (excluding cinema/entertainment)
  // 3) Playable Free-to-Air TV channels ("TV in chiaro") to catch live sports on Rai/Mediaset/TV8/Nove/La7/Cielo
  const candidates = [];
  const seenIds = new Set();
  const seenCats = new Set();

  const pushCandidate = (ch) => {
    if (!ch || !ch.streamId || !ch.streamUrl || seenIds.has(ch.id)) return false;
    seenIds.add(ch.id);
    candidates.push(ch);
    return true;
  };

  // 1a) Explicitly prioritize ALL Sky Sport 251–259 channels (highest quality first) so active programs update immediately
  const skyQualityRank = (title) => {
    const up = String(title || '').toUpperCase();
    if (/\b4K\b|\bUHD\b/.test(up)) return 4;
    if (/\bFHD\b|\b1080/.test(up)) return 3;
    if (/\bHD\b|\b720/.test(up)) return 2;
    return 1;
  };
  const sky25xCandidates = [];
  for (let i = 0; i < state.catalog.live.length; i++) {
    const ch = state.catalog.live[i];
    if (parseSkySport25xChannel(ch)) sky25xCandidates.push(ch);
  }
  sky25xCandidates.sort((a, b) => skyQualityRank(b.title) - skyQualityRank(a.title));
  for (let i = 0; i < sky25xCandidates.length; i++) {
    pushCandidate(sky25xCandidates[i]);
  }

  // Helper to strip codec/resolution tags so unique networks are prefetched before mirror copies
  const baseNetKey = (title) => String(title || '')
    .toLowerCase()
    .replace(/\b(?:hd|fhd|uhd|4k|sd|hevc|h\.?265|raw|it|ita|vip|backup|bak)\b/g, ' ')
    .replace(/[^a-z0-9]+/g, ' ')
    .trim();

  // 1b) Prioritize ITALIAN generalist FTA channels (Mediaset Canale 5/Italia 1/2/Rete 4/20 Mediaset, Rai 1-5, TV8, Nove, La7, Cielo, DMAX, Focus, Real Time)
  // BEFORE international FTA channels so UK/DE/FR networks never crowd out live Italian FTA sport (e.g. Coppa Italia on Mediaset)!
  const ITALIAN_FTA_PRIORITY_RE =
    /\b(canale\s*5|canale\s*20|20\s*mediaset|mediaset\s*20|mediaset\s*extra|italia\s*[12]|italia\s*due|rete\s*4|rai\s*[12345]|rai\s*uno|rai\s*due|rai\s*tre|tv\s*8|tv8|nove|canale\s*9|la\s*7|la7d?|cielo|dmax|focus|real\s*time|rsi\s*la\s*[12])\b/i;
  const MAJOR_SPORT_PRIORITY_RE =
    /\b(dazn|sky\s*sport|sky\s*calcio|eurosport|rai\s*sport|raisport|sportitalia|supertennis|prime\s*video|como\s*tv|apple\s*tv)\b/i;

  const seenItFtaBase = new Set();
  const itFtaMirrors = [];
  const intlFtaUnique = [];
  const seenIntlFtaBase = new Set();
  const intlFtaMirrors = [];

  for (let i = 0; i < state.catalog.live.length; i++) {
    const ch = state.catalog.live[i];
    if (!isSportsChannel(ch) && isFreeToAirChannel(ch)) {
      const k = baseNetKey(ch.title);
      if (ITALIAN_FTA_PRIORITY_RE.test(ch.title)) {
        if (k && !seenItFtaBase.has(k)) {
          seenItFtaBase.add(k);
          pushCandidate(ch);
        } else {
          itFtaMirrors.push(ch);
        }
      } else {
        if (k && !seenIntlFtaBase.has(k)) {
          seenIntlFtaBase.add(k);
          intlFtaUnique.push(ch);
        } else {
          intlFtaMirrors.push(ch);
        }
      }
    }
  }
  for (let i = 0; i < itFtaMirrors.length; i++) {
    pushCandidate(itFtaMirrors[i]);
  }

  // 2) ALL unique Sports channels first (Italian/major sports networks before distant feeds), then mirrors (uncapped up to 1200)
  const seenSportBase = new Set();
  const secondarySports = [];
  const sportMirrors = [];
  let sportCount = 0;
  for (let i = 0; i < state.catalog.live.length && sportCount < 1200; i++) {
    const ch = state.catalog.live[i];
    if (isSportsChannel(ch)) {
      const k = baseNetKey(ch.title);
      if (k && !seenSportBase.has(k)) {
        seenSportBase.add(k);
        if (MAJOR_SPORT_PRIORITY_RE.test(`${ch.title} ${ch.category || ''}`)) {
          if (pushCandidate(ch)) sportCount++;
        } else {
          secondarySports.push(ch);
        }
      } else {
        sportMirrors.push(ch);
      }
    }
  }
  for (let i = 0; i < secondarySports.length && sportCount < 1200; i++) {
    if (pushCandidate(secondarySports[i])) sportCount++;
  }
  for (let i = 0; i < intlFtaUnique.length && i < 120; i++) {
    pushCandidate(intlFtaUnique[i]);
  }
  for (let i = 0; i < sportMirrors.length && sportCount < 1400; i++) {
    if (pushCandidate(sportMirrors[i])) sportCount++;
  }
  for (let i = 0; i < intlFtaMirrors.length && i < 60; i++) {
    pushCandidate(intlFtaMirrors[i]);
  }

  let leadingCount = 0;
  for (let i = 0; i < state.catalog.live.length && leadingCount < 8; i++) {
    const ch = state.catalog.live[i];
    if (!ch.streamId || !ch.streamUrl) continue;
    if (!seenCats.has(ch.category) || leadingCount < 4) {
      seenCats.add(ch.category);
      if (pushCandidate(ch)) leadingCount++;
    }
  }

  const fmtHHMM = (ts) => {
    if (!ts) return '';
    try {
      return new Date(ts * 1000).toLocaleTimeString('it-IT', { hour: '2-digit', minute: '2-digit' });
    } catch {
      return '';
    }
  };

  const parseEpgEpochSec = (tsVal, isoVal) => {
    const n = Number(tsVal) || 0;
    if (n > 1000000000) return n;
    if (isoVal) {
      const parsed = Date.parse(String(isoVal).replace(' ', 'T'));
      if (Number.isFinite(parsed) && parsed > 0) return Math.floor(parsed / 1000);
    }
    return 0;
  };

  let anyUpdated = false;
  const BATCH_SIZE = 8;
  for (let offset = 0; offset < candidates.length; offset += BATCH_SIZE) {
    if (token !== state.epgFetchToken) return;
    const batch = candidates.slice(offset, offset + BATCH_SIZE);
    let batchUpdated = false;

    await Promise.all(
      batch.map(async (ch) => {
        try {
          const url = `${base}/player_api.php?username=${u}&password=${p}&action=get_short_epg&stream_id=${encodeURIComponent(ch.streamId)}&limit=6`;
          const data = await fetchJson(url);
          if (token !== state.epgFetchToken) return;
          const listings = data && Array.isArray(data.epg_listings) ? data.epg_listings : [];
          if (listings.length === 0) return;

          const nowSec = Math.floor(Date.now() / 1000);
          // Pick the listing actually airing RIGHT NOW whenever timestamps exist
          let curIdx = listings.findIndex((item) => {
            const st = parseEpgEpochSec(item.start_timestamp, item.start);
            const en = parseEpgEpochSec(item.stop_timestamp, item.end);
            return st > 0 && en > st && nowSec >= st && nowSec <= en;
          });
          let isLive = curIdx >= 0;
          if (curIdx < 0) {
            const nowPlayingIdx = listings.findIndex((item) => {
              if (Number(item.now_playing) !== 1) return false;
              const st = parseEpgEpochSec(item.start_timestamp, item.start);
              const en = parseEpgEpochSec(item.stop_timestamp, item.end);
              // Honor now_playing flag when timestamps are missing OR within +/-2h Xtream server timezone skew
              return !(st > 0 && en > st) || (nowSec >= st - 7200 && nowSec <= en + 7200);
            });
            if (nowPlayingIdx >= 0) {
              curIdx = nowPlayingIdx;
              isLive = true;
            } else {
              curIdx = 0;
              isLive = false;
            }
          }

          const cur = listings[curIdx];
          const next = listings[curIdx + 1];
          const nowTitle = decodeXtreamBase64Text(cur.title);
          if (!nowTitle) return;

          const startTs = parseEpgEpochSec(cur.start_timestamp, cur.start);
          const stopTs = parseEpgEpochSec(cur.stop_timestamp, cur.end);
          let progress = 0;
          if (startTs > 0 && stopTs > startTs) {
            progress = Math.max(0.05, Math.min(0.98, (nowSec - startTs) / (stopTs - startTs)));
          }
          const timeStart = startTs ? fmtHHMM(startTs) : '';
          const timeRange = startTs && stopTs ? `${fmtHHMM(startTs)} - ${fmtHHMM(stopTs)}` : '';

          state.epgMap.set(ch.id, {
            nowTitle,
            nextTitle: next ? decodeXtreamBase64Text(next.title) : '',
            description: decodeXtreamBase64Text(cur.description),
            category: decodeXtreamBase64Text(cur.category_name || cur.category || ''),
            timeStart,
            timeRange,
            startTs,
            stopTs,
            isLive,
            progress,
          });
          anyUpdated = true;
          batchUpdated = true;
        } catch {
          // Ignore EPG errors per channel
        }
      })
    );

    // Progressive refresh on batches so Sky Sport, Mediaset, Rai, DAZN & Eurosport appear rapidly
    if (
      batchUpdated &&
      (offset === 0 || offset === 16 || offset === 40 || (offset > 0 && offset % 48 === 0)) &&
      token === state.epgFetchToken &&
      state.tab === 'home' &&
      getActiveProfile()
    ) {
      renderHomeView();
    }
  }

  if (anyUpdated && token === state.epgFetchToken && state.tab === 'home' && getActiveProfile()) {
    renderHomeView();
  }
}

async function fetchAndParseXtream(profile) {
  const base = normalizeServer(profile.serverUrl);
  const u = encodeURIComponent(profile.username);
  const p = encodeURIComponent(profile.password);
  const api = (action) => `${base}/player_api.php?username=${u}&password=${p}&action=${action}`;

  setLoader(true, 'Connessione al server Xtream...');

  const [liveCats, liveStreams, vodCats, vodStreams, seriesCats, seriesStreams] = await Promise.all([
    fetchJson(api('get_live_categories')).catch(() => []),
    fetchJson(api('get_live_streams')).catch(() => []),
    fetchJson(api('get_vod_categories')).catch(() => []),
    fetchJson(api('get_vod_streams')).catch(() => []),
    fetchJson(api('get_series_categories')).catch(() => []),
    fetchJson(api('get_series')).catch(() => []),
  ]);

  setLoader(true, 'Indicizzazione catalogo in background...');
  return normalizeXtreamInBackground({
    base,
    encodedUser: u,
    encodedPass: p,
    liveCats,
    liveStreams,
    vodCats,
    vodStreams,
    seriesCats,
    seriesStreams,
  });
}

/**
 * Load active profile catalog:
 *  - Default (forceRefresh = false): instant load from IndexedDB cache (0 network wait).
 *  - Only fetches & parses via Web Worker when cache is empty or user requests refresh.
 */
async function loadActiveProfileCatalog({ forceRefresh = false } = {}) {
  const profile = getActiveProfile();
  if (!profile) {
    showOnboarding(true);
    return;
  }

  const reqId = ++state.loadRequestId;
  showOnboarding(false);
  hideBanner();

  // 1. Try instant IndexedDB cache first unless user explicitly asked to refresh
  if (!forceRefresh) {
    const cached = await getCachedCatalog(profile.id);
    if (reqId !== state.loadRequestId) return;

    if (cached && (cached.live.length > 0 || cached.movies.length > 0 || cached.series.length > 0)) {
      setLoader(false);
      applyCatalogData(cached, cached.updatedAt, true);
      return;
    }
  }

  // 2. Network fetch / raw source load + Web Worker background parsing
  setLoader(true, `Caricamento "${profile.name}"...`);
  if (virtualGrid) virtualGrid.clear();

  try {
    let data;
    if (profile.type === 'XTREAM') {
      data = await fetchAndParseXtream(profile);
    } else if (profile.type === 'M3U_URL') {
      setLoader(true, 'Scaricamento playlist M3U / M3U8...');
      const text = await fetchText(profile.m3uUrl);
      if (reqId !== state.loadRequestId) return;
      setLoader(true, 'Elaborazione playlist in background...');
      data = await parseM3uInBackground(text, (percent, count) => {
        if (reqId === state.loadRequestId) {
          setLoader(true, `Elaborazione in background: ${percent}% (${count.toLocaleString('it-IT')} voci)...`);
        }
      });
    } else if (profile.type === 'M3U_INLINE') {
      setLoader(true, 'Lettura file M3U locale da IndexedDB...');
      const rawM3u = (await getRawM3uSource(profile.id)) || profile.rawM3u;
      if (!rawM3u) {
        throw new Error('File M3U locale non trovato in cache. Reimporta il file.');
      }
      setLoader(true, 'Elaborazione playlist locale in background...');
      data = await parseM3uInBackground(rawM3u, (percent, count) => {
        if (reqId === state.loadRequestId) {
          setLoader(true, `Elaborazione in background: ${percent}% (${count.toLocaleString('it-IT')} voci)...`);
        }
      });
    } else {
      throw new Error('Tipo playlist non supportato.');
    }

    if (reqId !== state.loadRequestId) return;

    const now = Date.now();
    // Save parsed catalog & categories into IndexedDB asynchronously (non-blocking)
    saveCachedCatalog(profile.id, data).catch(() => {});

    applyCatalogData(data, now, false);
  } catch (err) {
    if (reqId !== state.loadRequestId) return;
    const msg = err && err.message ? err.message : String(err);
    showBanner(
      `Impossibile caricare "${profile.name}" (${msg}). Per bypassare il blocco CORS del server IPTV: scarica il file .m3u e caricalo come file locale, oppure configura il tuo Cloudflare Worker gratuito nelle Impostazioni (⚙).`,
      true
    );
    applyCatalogData({ live: [], movies: [], series: [], categories: { live: [], movies: [], series: [] } }, null, false);
  } finally {
    if (reqId === state.loadRequestId) {
      setLoader(false);
    }
  }
}

// ── UI Rendering ────────────────────────────────────────────────────────────
function showOnboarding(visible) {
  el.onboardingView.classList.toggle('hidden', !visible);
  if (visible) {
    el.homeView.classList.add('hidden');
    el.cinematicView.classList.add('hidden');
    el.catalogView.classList.add('hidden');
    if (homeController) homeController.pauseAutoAdvance();
  }
}

function showBanner(msg, isError = false) {
  el.statusBannerText.textContent = msg;
  el.statusBanner.classList.toggle('error', isError);
  el.statusBanner.classList.remove('hidden');
}

function hideBanner() {
  el.statusBanner.classList.add('hidden');
}

function setLoader(visible, text = 'Caricamento...') {
  if (visible) {
    el.homeView.classList.add('hidden');
    el.cinematicView.classList.add('hidden');
    el.catalogView.classList.remove('hidden');
  }
  el.catalogLoader.classList.toggle('hidden', !visible);
  el.catalogLoaderText.textContent = text;
}

function renderHomeView() {
  if (!homeController) return;
  homeController.render({
    catalog: state.catalog,
    favoritesSet: state.favorites,
    watchHistory: state.watchHistory,
    epgMap: state.epgMap,
    sportsState: state.sportsState,
    sportsLoading: state.sportsLoading,
    searchQuery: state.search,
    activeProfile: getActiveProfile(),
  });
}

function renderCinematicView(mode) {
  if (!cinematicController) return;
  cinematicController.render({
    mode,
    items: mode === 'series' ? state.catalog.series : state.catalog.movies,
    categories: mode === 'series' ? state.categories.series : state.categories.movies,
    favoritesSet: state.favorites,
    watchHistory: state.watchHistory,
    searchQuery: state.search,
    activeProfile: getActiveProfile(),
  });
}

function renderCurrentView() {
  if (!getActiveProfile()) {
    showOnboarding(true);
    return;
  }
  el.onboardingView.classList.add('hidden');

  if (state.tab === 'home') {
    el.homeView.classList.remove('hidden');
    el.cinematicView.classList.add('hidden');
    el.catalogView.classList.add('hidden');
    renderHomeView();
    ensureSportsEventsLoaded(false);
    return;
  }

  if (homeController) homeController.pauseAutoAdvance();

  if (state.tab === 'movies' || state.tab === 'series') {
    el.homeView.classList.add('hidden');
    el.catalogView.classList.add('hidden');
    el.cinematicView.classList.remove('hidden');
    renderCinematicView(state.tab);
    return;
  }

  // Live TV & Favorites use high-speed VirtualGrid inside #catalogView
  el.homeView.classList.add('hidden');
  el.cinematicView.classList.add('hidden');
  el.catalogView.classList.remove('hidden');
  renderCatalog();
}

function updateTabCounts() {
  el.countLive.textContent = state.catalog.live.length.toLocaleString('it-IT');
  el.countMovies.textContent = state.catalog.movies.length.toLocaleString('it-IT');
  el.countSeries.textContent = state.catalog.series.length.toLocaleString('it-IT');
  el.countFav.textContent = getFavoriteItems().length.toLocaleString('it-IT');
}

function formatCacheTimestamp(ts) {
  if (!ts) return '';
  try {
    const d = new Date(ts);
    const time = d.toLocaleTimeString('it-IT', { hour: '2-digit', minute: '2-digit' });
    const isToday = new Date().toDateString() === d.toDateString();
    if (isToday) return `agg. ${time}`;
    const date = d.toLocaleDateString('it-IT', { day: '2-digit', month: '2-digit' });
    return `agg. ${date} ${time}`;
  } catch {
    return '';
  }
}

function renderProfileSelect() {
  el.profileSelect.innerHTML = '';
  if (state.profiles.length === 0) {
    el.profileSelect.classList.add('hidden');
    return;
  }
  el.profileSelect.classList.remove('hidden');
  state.profiles.forEach((p) => {
    const opt = document.createElement('option');
    opt.value = p.id;
    opt.textContent = `${p.name} (${p.type === 'XTREAM' ? 'Xtream' : 'M3U'})`;
    if (p.id === state.activeProfileId) opt.selected = true;
    el.profileSelect.appendChild(opt);
  });
}

function renderSavedProfiles() {
  if (state.profiles.length === 0) {
    el.savedProfilesSection.classList.add('hidden');
    return;
  }
  el.savedProfilesSection.classList.remove('hidden');
  el.savedProfilesContainer.innerHTML = '';
  state.profiles.forEach((p) => {
    const row = document.createElement('div');
    row.className = 'saved-profile-row';

    const meta = document.createElement('div');
    meta.className = 'saved-profile-meta';
    const name = document.createElement('div');
    name.className = 'saved-profile-name';
    name.textContent = p.name;
    const sub = document.createElement('div');
    sub.className = 'saved-profile-sub';
    sub.textContent =
      p.type === 'XTREAM'
        ? `Xtream · ${p.serverUrl}`
        : p.type === 'M3U_URL'
          ? `M3U URL · ${p.m3uUrl}`
          : 'File M3U locale (IndexedDB)';
    meta.append(name, sub);

    const actions = document.createElement('div');
    actions.style.display = 'flex';
    actions.style.gap = '6px';

    const useBtn = document.createElement('button');
    useBtn.type = 'button';
    useBtn.className = p.id === state.activeProfileId ? 'btn btn-primary' : 'btn';
    useBtn.style.padding = '6px 11px';
    useBtn.style.fontSize = '12px';
    useBtn.textContent = p.id === state.activeProfileId ? 'Attiva' : 'Usa';
    useBtn.onclick = () => {
      state.activeProfileId = p.id;
      saveLightweightSettings();
      renderProfileSelect();
      renderSavedProfiles();
      closeModal(el.sourceModal);
      loadActiveProfileCatalog({ forceRefresh: false });
    };

    const delBtn = document.createElement('button');
    delBtn.type = 'button';
    delBtn.className = 'btn btn-danger';
    delBtn.style.padding = '6px 10px';
    delBtn.style.fontSize = '12px';
    delBtn.textContent = 'Elimina';
    delBtn.onclick = () => deleteProfile(p.id);

    actions.append(useBtn, delBtn);
    row.append(meta, actions);
    el.savedProfilesContainer.appendChild(row);
  });
}

function renderCategories() {
  const favDep = state.tab === 'favorites' ? state.favoritesVersion : 0;
  const stripKey = `${state.tab}|${state.catalogVersion}|${favDep}`;

  // If chips already match the current tab & catalog version, only toggle `.active` in-place
  if (stripKey === lastCategoryStripKey) {
    const chips = el.categoryStrip.children;
    for (let i = 0; i < chips.length; i++) {
      chips[i].classList.toggle('active', chips[i].dataset.cat === state.category);
    }
    return;
  }

  lastCategoryStripKey = stripKey;
  const base = getCurrentSourceList();
  const entries = getCurrentCategoryEntries();
  const frag = document.createDocumentFragment();

  frag.appendChild(createCategoryChip('Tutti', base.length));
  for (let i = 0; i < entries.length; i++) {
    frag.appendChild(createCategoryChip(entries[i].name, entries[i].count));
  }

  el.categoryStrip.replaceChildren(frag);
}

function createCategoryChip(name, count) {
  const btn = document.createElement('button');
  btn.type = 'button';
  btn.dataset.cat = name;
  btn.className = 'cat-chip' + (state.category === name ? ' active' : '');
  btn.textContent = `${name} (${count.toLocaleString('it-IT')})`;
  btn.onclick = () => {
    if (state.category === name) return;
    state.category = name;
    renderCatalog();
  };
  return btn;
}

function renderCatalog() {
  renderCategories();
  const filtered = getFilteredItems();
  const activeProfile = getActiveProfile();

  const countStr = `${filtered.length.toLocaleString('it-IT')} elementi`;
  const cacheTag = state.cacheUpdatedAt
    ? ` · ${state.loadedFromCache ? 'Cache' : 'Aggiornato'} (${formatCacheTimestamp(state.cacheUpdatedAt)})`
    : '';
  el.catalogSummary.textContent = activeProfile
    ? `${activeProfile.name} · ${countStr}${cacheTag}`
    : countStr;

  el.copySyncLinkBtn.classList.toggle('hidden', !encodeProfileToSyncCode(activeProfile));

  const isLiveLayout =
    state.tab === 'live' ||
    (state.tab === 'favorites' && filtered.length > 0 && filtered.every((i) => i.kind === 'live'));

  const emptyText = state.search.trim()
    ? `Nessun risultato per "${state.search.trim()}".`
    : 'Nessun contenuto disponibile in questa sezione.';

  virtualGrid.setData({
    items: filtered,
    mode: isLiveLayout ? 'live' : 'poster',
    renderItem: isLiveLayout ? buildChannelCard : buildPosterCard,
    emptyText,
  });
}

// ── Optimized Card Builders (Lazy + Async Decoding + Lightweight SVG Fallback) ─
function attachLogoFallback(container, kind, title) {
  container.replaceChildren();
  if (kind === 'live') {
    container.classList.add('fallback');
    container.appendChild(LIVE_FALLBACK_SVG.cloneNode(true));
  } else {
    const fb = document.createElement('div');
    fb.className = 'poster-fallback';
    const label = document.createElement('span');
    label.textContent = title;
    fb.append(VOD_FALLBACK_SVG.cloneNode(true), label);
    container.appendChild(fb);
  }
}

function buildLazyImage(url, alt, onErrorFallback) {
  const img = document.createElement('img');
  img.loading = 'lazy';
  img.decoding = 'async';
  img.referrerPolicy = 'no-referrer';
  img.alt = alt;
  img.onerror = () => {
    failedImageUrls.add(url);
    onErrorFallback();
  };
  img.src = url;
  return img;
}

function buildChannelCard(item, list, index) {
  const card = document.createElement('div');
  card.className = 'channel-card';
  card.onclick = () => videoPlayer.open(item, list, index);

  const epg = state.epgMap ? state.epgMap.get(item.id) : null;
  const sky25x = parseSkySport25xChannel(item);
  const isSkyStandby = Boolean(
    sky25x && (!epg || epg.isLive === false || isNoProgrammingEpgTitle(epg.nowTitle, item.title))
  );

  const logoBox = document.createElement('div');
  logoBox.className = isSkyStandby ? 'channel-logo-box is-sky-standby' : 'channel-logo-box';

  if (isSkyStandby) {
    logoBox.append(createSkySportWordmarkSvg({ isWatermark: false, compact: true }));
  } else if (item.logo && !failedImageUrls.has(item.logo)) {
    const img = buildLazyImage(item.logo, item.title, () => attachLogoFallback(logoBox, 'live', item.title));
    applyDarkLogoContrast(img, item.title, '#121032');
    logoBox.appendChild(img);
  } else {
    attachLogoFallback(logoBox, 'live', item.title);
  }

  const info = document.createElement('div');
  info.className = 'channel-info';
  const titleRow = document.createElement('div');
  titleRow.className = 'channel-title-row';
  const dot = document.createElement('span');
  dot.className = 'live-dot';
  const name = document.createElement('div');
  name.className = 'channel-name';
  name.textContent = item.title;
  titleRow.append(dot, name);

  const cat = document.createElement('div');
  cat.className = 'channel-cat';
  cat.textContent = isSkyStandby
    ? 'Nessuna programmazione'
    : (epg && epg.nowTitle && epg.isLive !== false ? epg.nowTitle : item.category);
  info.append(titleRow, cat);

  const favBtn = buildFavButton(item.id);
  card.append(logoBox, info, favBtn);
  return card;
}

function buildPosterCard(item, list, index) {
  const card = document.createElement('div');
  card.className = 'poster-card';
  card.onclick = () => {
    if (item.kind === 'series') openSeriesEpisodes(item);
    else videoPlayer.open(item, list, index);
  };

  const media = document.createElement('div');
  media.className = 'poster-media';

  const mediaHolder = document.createElement('div');
  mediaHolder.style.width = '100%';
  mediaHolder.style.height = '100%';

  if (item.logo && !failedImageUrls.has(item.logo)) {
    const img = buildLazyImage(item.logo, item.title, () => attachLogoFallback(mediaHolder, 'vod', item.title));
    mediaHolder.appendChild(img);
  } else {
    attachLogoFallback(mediaHolder, 'vod', item.title);
  }
  media.appendChild(mediaHolder);

  if (item.rating) {
    const rating = document.createElement('span');
    rating.className = 'poster-rating';
    rating.textContent = `★ ${item.rating}`;
    media.appendChild(rating);
  }

  const favBtn = buildFavButton(item.id);
  favBtn.classList.add('poster-fav');
  media.appendChild(favBtn);

  const body = document.createElement('div');
  body.className = 'poster-body';
  const title = document.createElement('div');
  title.className = 'poster-title';
  title.textContent = item.title;
  const sub = document.createElement('div');
  sub.className = 'poster-sub';
  sub.textContent = [item.category, item.year].filter(Boolean).join(' · ');
  body.append(title, sub);

  card.append(media, body);
  return card;
}

function toggleFavoriteById(itemId) {
  const isNowActive = !state.favorites.has(itemId);
  if (isNowActive) state.favorites.add(itemId);
  else state.favorites.delete(itemId);

  state.favoritesVersion += 1;
  saveLightweightSettings();
  updateTabCounts();
  return isNowActive;
}

function buildFavButton(itemId) {
  const btn = document.createElement('button');
  btn.type = 'button';
  const syncVisual = (active) => {
    btn.classList.toggle('active', active);
    btn.title = active ? 'Rimuovi dai preferiti' : 'Aggiungi ai preferiti';
    btn.textContent = active ? '★' : '☆';
  };
  btn.className = 'fav-btn';
  syncVisual(state.favorites.has(itemId));

  btn.onclick = (ev) => {
    ev.stopPropagation();
    const isNowActive = toggleFavoriteById(itemId);

    if (state.tab === 'favorites') {
      renderCatalog();
    } else if (state.tab === 'home' || state.tab === 'movies' || state.tab === 'series') {
      renderCurrentView();
    } else {
      syncVisual(isNowActive);
    }
  };
  return btn;
}

// ── Series Episodes Modal ───────────────────────────────────────────────────
async function openSeriesEpisodes(seriesItem) {
  const profile = getActiveProfile();
  if (!profile || profile.type !== 'XTREAM') {
    showBanner('Gli episodi delle Serie TV sono disponibili per le playlist Xtream Codes.', false);
    return;
  }

  el.episodesModalTitle.textContent = seriesItem.title;
  el.episodesModalMeta.textContent = seriesItem.category || 'Serie TV';
  el.seasonPills.innerHTML = '';
  el.episodesList.innerHTML = '<div class="loader-center"><div class="spinner"></div>Caricamento stagioni ed episodi...</div>';
  openModal(el.episodesModal);

  try {
    const base = normalizeServer(profile.serverUrl);
    const u = encodeURIComponent(profile.username);
    const p = encodeURIComponent(profile.password);
    const info = await fetchJson(
      `${base}/player_api.php?username=${u}&password=${p}&action=get_series_info&series_id=${encodeURIComponent(seriesItem.seriesId)}`
    );

    const seasonsObj = info && info.episodes ? info.episodes : {};
    const seasonKeys = Object.keys(seasonsObj).sort((a, b) => Number(a) - Number(b));
    if (seasonKeys.length === 0) {
      el.episodesList.innerHTML = '<div class="loader-center">Nessun episodio trovato per questa serie.</div>';
      return;
    }

    let selectedSeason = seasonKeys[0];
    const renderSeason = () => {
      el.seasonPills.innerHTML = '';
      seasonKeys.forEach((sKey) => {
        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'cat-chip' + (sKey === selectedSeason ? ' active' : '');
        btn.textContent = `Stagione ${sKey}`;
        btn.onclick = () => {
          selectedSeason = sKey;
          renderSeason();
        };
        el.seasonPills.appendChild(btn);
      });

      const eps = Array.isArray(seasonsObj[selectedSeason]) ? seasonsObj[selectedSeason] : [];
      const playableList = eps.map((ep) => {
        const ext = String(ep.container_extension || 'mp4').replace(/^\./, '') || 'mp4';
        return {
          id: `xt_ep_${ep.id}`,
          kind: 'movies',
          isEpisode: true,
          seriesId: seriesItem.seriesId || '',
          title: `${seriesItem.title} · S${selectedSeason}E${ep.episode_num || ''}`,
          subtitle: ep.title || `Stagione ${selectedSeason} · Episodio ${ep.episode_num || ''}`,
          category: ep.title || `Episodio ${ep.episode_num || ''}`,
          logo: (ep.info && ep.info.movie_image) || seriesItem.logo || '',
          backdrop: (ep.info && ep.info.movie_image) || seriesItem.backdrop || seriesItem.logo || '',
          streamUrl: `${base}/series/${u}/${p}/${ep.id}.${ext}`,
        };
      });

      const frag = document.createDocumentFragment();
      eps.forEach((ep, idx) => {
        const row = document.createElement('div');
        row.className = 'episode-row';
        row.onclick = () => {
          closeModal(el.episodesModal);
          videoPlayer.open(playableList[idx], playableList, idx);
        };

        const badge = document.createElement('span');
        badge.className = 'ep-badge';
        badge.textContent = `S${selectedSeason}E${ep.episode_num || idx + 1}`;

        const epInfo = document.createElement('div');
        epInfo.className = 'ep-info';
        const t = document.createElement('div');
        t.className = 'ep-title';
        t.textContent = ep.title || `Episodio ${ep.episode_num || idx + 1}`;
        epInfo.appendChild(t);
        if (ep.info && ep.info.plot) {
          const plot = document.createElement('div');
          plot.className = 'ep-plot';
          plot.textContent = ep.info.plot;
          epInfo.appendChild(plot);
        }

        const playBadge = document.createElement('span');
        playBadge.className = 'btn btn-primary';
        playBadge.style.padding = '6px 12px';
        playBadge.style.fontSize = '12px';
        playBadge.textContent = '▶ Guarda';

        row.append(badge, epInfo, playBadge);
        frag.appendChild(row);
      });
      el.episodesList.replaceChildren(frag);
    };

    renderSeason();
  } catch (err) {
    const errDiv = document.createElement('div');
    errDiv.className = 'loader-center';
    errDiv.textContent = `Errore caricamento episodi: ${(err && err.message) || err}`;
    el.episodesList.replaceChildren(errDiv);
  }
}

// ── Modal Helpers ───────────────────────────────────────────────────────────
function openModal(modal) {
  modal.classList.remove('hidden');
  document.body.classList.add('modal-open');
}

function closeModal(modal) {
  modal.classList.add('hidden');
  const anyOpen = [el.sourceModal, el.settingsModal, el.episodesModal, el.playerModal].some(
    (m) => !m.classList.contains('hidden')
  );
  if (!anyOpen) document.body.classList.remove('modal-open');
}

function selectSourceTab(tabName) {
  el.sourceTabs.forEach((btn) => btn.classList.toggle('active', btn.dataset.sourceTab === tabName));
  el.androidSyncForm.classList.toggle('hidden', tabName !== 'android');
  el.xtreamForm.classList.toggle('hidden', tabName !== 'xtream');
  el.m3uForm.classList.toggle('hidden', tabName !== 'm3u');
}

function setActiveTab(tabName, shouldRender = true, initialCategory = 'Tutti') {
  state.tab = tabName;
  state.category = initialCategory || 'Tutti';
  el.navTabs.forEach((b) => b.classList.toggle('active', b.dataset.tab === tabName));
  if (shouldRender && getActiveProfile()) {
    window.scrollTo({ top: 0, behavior: 'instant' });
    renderCurrentView();
  }
}

function openSettingsModal({ focusProxy = false } = {}) {
  el.proxyUrlInput.value = state.proxyUrl;
  if (el.tmdbKeyInput) {
    el.tmdbKeyInput.value = getCustomTmdbKey();
  }
  openModal(el.settingsModal);
  if (focusProxy && el.proxyUrlInput) {
    setTimeout(() => el.proxyUrlInput.focus(), 60);
  }
}

function resumeWatchHistoryEntry(entry) {
  if (!entry || !entry.streamUrl) return;
  videoPlayer.open(
    {
      id: entry.id,
      kind: entry.kind || 'movies',
      isEpisode: Boolean(entry.isEpisode),
      seriesId: entry.seriesId || '',
      title: entry.title,
      subtitle: entry.subtitle || entry.category || '',
      category: entry.category || '',
      logo: entry.logo || '',
      backdrop: entry.backdrop || '',
      streamUrl: entry.streamUrl,
    },
    [],
    -1,
    { startTimeSec: Number(entry.positionSec) || 0 }
  );
}

// ── Event Binding ───────────────────────────────────────────────────────────
function bindEvents() {
  const debouncedSearchApply = debounce((value) => {
    state.search = value;
    if (getActiveProfile()) renderCurrentView();
  }, SEARCH_DEBOUNCE_MS);

  el.brandHomeBtn.onclick = () => {
    debouncedSearchApply.cancel();
    state.search = '';
    el.searchInput.value = '';
    setActiveTab('home');
  };

  el.navTabs.forEach((btn) => {
    btn.onclick = () => setActiveTab(btn.dataset.tab);
  });

  // Strict 300 ms debounce on search input
  el.searchInput.addEventListener('input', () => {
    debouncedSearchApply(el.searchInput.value);
  });

  el.profileSelect.addEventListener('change', () => {
    state.activeProfileId = el.profileSelect.value;
    saveLightweightSettings();
    loadActiveProfileCatalog({ forceRefresh: false });
  });

  el.statusBannerClose.onclick = hideBanner;

  el.openSourceModalBtn.onclick = () => {
    renderSavedProfiles();
    openModal(el.sourceModal);
  };
  el.closeSourceModalBtn.onclick = () => closeModal(el.sourceModal);

  el.heroSyncAndroidBtn.onclick = () => {
    selectSourceTab('android');
    renderSavedProfiles();
    openModal(el.sourceModal);
  };
  el.heroAddXtreamBtn.onclick = () => {
    selectSourceTab('xtream');
    renderSavedProfiles();
    openModal(el.sourceModal);
  };
  el.heroAddM3uBtn.onclick = () => {
    selectSourceTab('m3u');
    renderSavedProfiles();
    openModal(el.sourceModal);
  };

  el.sourceTabs.forEach((btn) => {
    btn.onclick = () => selectSourceTab(btn.dataset.sourceTab);
  });

  el.androidSyncForm.addEventListener('submit', (ev) => {
    ev.preventDefault();
    const decoded = decodeAndroidSyncCode(el.syncCodeInput.value);
    if (!decoded) {
      showBanner(
        'Codice non valido. Copia il codice AETHER1-… o il link completo da Aether Android → Impostazioni → Aether Web.',
        true
      );
      return;
    }
    upsertProfile(decoded);
    el.syncCodeInput.value = '';
    renderProfileSelect();
    closeModal(el.sourceModal);
    showBanner(`Playlist "${decoded.name}" collegata da Aether Android!`);
    loadActiveProfileCatalog({ forceRefresh: true });
  });

  el.xtreamForm.addEventListener('submit', (ev) => {
    ev.preventDefault();
    const profile = upsertProfile({
      name: el.xtName.value.trim() || 'Xtream',
      type: 'XTREAM',
      serverUrl: normalizeServer(el.xtServer.value),
      username: el.xtUser.value.trim(),
      password: el.xtPass.value,
    });
    el.xtreamForm.reset();
    renderProfileSelect();
    closeModal(el.sourceModal);
    showBanner(`Playlist Xtream "${profile.name}" salvata.`);
    loadActiveProfileCatalog({ forceRefresh: true });
  });

  el.m3uForm.addEventListener('submit', async (ev) => {
    ev.preventDefault();
    const name = el.m3uName.value.trim() || 'Playlist M3U';
    const url = el.m3uUrl.value.trim();
    const file = el.m3uFile.files && el.m3uFile.files[0];

    if (file) {
      const rawM3u = await file.text();
      const profile = upsertProfile({ name, type: 'M3U_INLINE' });
      await saveRawM3uSource(profile.id, rawM3u);
    } else if (url) {
      upsertProfile({ name, type: 'M3U_URL', m3uUrl: url });
    } else {
      showBanner('Inserisci un URL M3U/M3U8 oppure seleziona un file locale.', true);
      return;
    }
    el.m3uForm.reset();
    renderProfileSelect();
    closeModal(el.sourceModal);
    loadActiveProfileCatalog({ forceRefresh: true });
  });

  el.openSettingsModalBtn.onclick = () => openSettingsModal();
  el.closeSettingsModalBtn.onclick = () => closeModal(el.settingsModal);

  el.clearProxyBtn.onclick = () => {
    el.proxyUrlInput.value = '';
    state.proxyUrl = '';
    saveLightweightSettings();
    closeModal(el.settingsModal);
    showBanner('Proxy rimosso.');
  };

  const copyWorkerBtn = $('copyWorkerCodeBtn');
  const copyWorkerFeedback = $('copyWorkerFeedback');
  if (copyWorkerBtn) {
    copyWorkerBtn.onclick = async () => {
      try {
        const resp = await fetch('./cloudflare-worker-proxy.js');
        if (!resp.ok) throw new Error('File non trovato');
        const code = await resp.text();
        await navigator.clipboard.writeText(code);
        if (copyWorkerFeedback) {
          copyWorkerFeedback.textContent = '✓ Codice copiato! Incollalo su workers.cloudflare.com';
        }
      } catch {
        if (copyWorkerFeedback) {
          copyWorkerFeedback.textContent = 'Apri cloudflare-worker-proxy.js dal repository GitHub.';
        }
      }
    };
  }

  if (el.clearCacheBtn) {
    el.clearCacheBtn.onclick = async () => {
      await clearAllCachedCatalogs();
      clearSportsCache();
      clearTmdbCache();
      state.sportsFetchedOnce = false;
      closeModal(el.settingsModal);
      showBanner('Cache locale, Sport e TMDB svuotate. Premi "Aggiorna lista" per ricaricare dalla sorgente.');
    };
  }

  el.webSettingsForm.addEventListener('submit', (ev) => {
    ev.preventDefault();
    const prevProxy = state.proxyUrl;
    const prevTmdbKey = getCustomTmdbKey();
    state.proxyUrl = el.proxyUrlInput.value.trim();
    const nextTmdbKey = el.tmdbKeyInput ? el.tmdbKeyInput.value.trim() : prevTmdbKey;
    saveLightweightSettings();
    saveCustomTmdbKey(nextTmdbKey);
    closeModal(el.settingsModal);

    if (nextTmdbKey !== prevTmdbKey) {
      clearTmdbCache();
      if (getActiveProfile()) renderCurrentView();
    }

    if (state.proxyUrl !== prevProxy && getActiveProfile()) {
      showBanner(state.proxyUrl ? 'Proxy salvato. Ricaricamento playlist...' : 'Impostazioni salvate.');
      loadActiveProfileCatalog({ forceRefresh: true });
    } else if (nextTmdbKey !== prevTmdbKey) {
      showBanner('Chiave TMDB aggiornata! Ricaricamento loghi e sfondi...');
    } else {
      showBanner('Impostazioni salvate.');
    }
  });

  // Explicit user-triggered network refresh
  el.refreshCatalogBtn.onclick = () => loadActiveProfileCatalog({ forceRefresh: true });

  el.copySyncLinkBtn.onclick = async () => {
    const code = encodeProfileToSyncCode(getActiveProfile());
    if (!code) return;
    const fullUrl = `${window.location.origin}${window.location.pathname}#sync=${code}`;
    try {
      await navigator.clipboard.writeText(fullUrl);
      showBanner('Link sincronizzato copiato negli appunti! Puoi aprirlo su qualsiasi altro browser.');
    } catch {
      showBanner(`Codice di sincronizzazione: ${code}`);
    }
  };

  el.closeEpisodesModalBtn.onclick = () => closeModal(el.episodesModal);

  // Click backdrop to close modals (routing player close through player.close() for full cleanup)
  [el.sourceModal, el.settingsModal, el.episodesModal].forEach((modal) => {
    modal.addEventListener('click', (ev) => {
      if (ev.target === modal) closeModal(modal);
    });
  });
  el.playerModal.addEventListener('click', (ev) => {
    if (ev.target === el.playerModal) videoPlayer.close();
  });

  // Keyboard shortcuts (player directional arrows + Escape for modals)
  document.addEventListener('keydown', (ev) => {
    if (videoPlayer && videoPlayer.handleKeyDown(ev)) return;

    if (ev.key === 'Escape') {
      [el.episodesModal, el.sourceModal, el.settingsModal].forEach((m) => {
        if (!m.classList.contains('hidden')) closeModal(m);
      });
    }
  });
}

// ── Bootstrap ───────────────────────────────────────────────────────────────
function importFromUrlHashIfPresent() {
  const hash = window.location.hash || '';
  if (!hash.toLowerCase().includes('sync=')) return false;
  const decoded = decodeAndroidSyncCode(hash);
  if (!decoded) return false;
  upsertProfile(decoded);
  try {
    window.history.replaceState(null, '', window.location.pathname + window.location.search);
  } catch {}
  showBanner(`Playlist "${decoded.name}" importata automaticamente da Aether Android!`);
  return true;
}

async function init() {
  virtualGrid = new VirtualGrid(el.catalogContent, { overscan: VIRTUAL_OVERSCAN });

  homeController = new HomeDashboardController(el.homeView, {
    failedImageUrls,
    onSwitchTab: (tab) => setActiveTab(tab),
    onPlayItem: (item, list, idx) => videoPlayer.open(item, list, idx),
    onPlayLiveChannel: (ch) => {
      const idx = state.catalog.live.findIndex((c) => c.id === ch.id);
      videoPlayer.open(ch, state.catalog.live, idx >= 0 ? idx : 0);
    },
    onOpenSeries: (seriesItem) => openSeriesEpisodes(seriesItem),
    onResumeWatchEntry: (entry) => resumeWatchHistoryEntry(entry),
    onRemoveWatchEntry: (entryId) => removeWatchHistoryEntry(entryId),
    onToggleFavorite: (itemId) => {
      toggleFavoriteById(itemId);
      renderHomeView();
    },
    onRerenderHome: () => renderHomeView(),
    onOpenSportCategory: (sportCat) => {
      setActiveTab('live', true, sportCat || 'Tutti');
    },
    onRefreshSports: () => {
      prefetchHomeShortEpg();
      ensureSportsEventsLoaded(true);
    },
    onRefreshCatalog: () => loadActiveProfileCatalog({ forceRefresh: true }),
    canCopySyncLink: () => Boolean(encodeProfileToSyncCode(getActiveProfile())),
    onCopySyncLink: () => el.copySyncLinkBtn.click(),
    onClearSearch: () => {
      state.search = '';
      el.searchInput.value = '';
      renderCurrentView();
    },
  });

  cinematicController = new CinematicCatalogController(el.cinematicView, {
    failedImageUrls,
    onPlayItem: (item, list, idx) => videoPlayer.open(item, list, idx),
    onOpenSeries: (seriesItem) => openSeriesEpisodes(seriesItem),
    onResumeWatchEntry: (entry) => resumeWatchHistoryEntry(entry),
    onToggleFavorite: (itemId) => {
      toggleFavoriteById(itemId);
      if (state.tab === 'movies' || state.tab === 'series') {
        renderCinematicView(state.tab);
      }
    },
    onClearSearch: () => {
      state.search = '';
      el.searchInput.value = '';
      renderCurrentView();
    },
    onRefreshCatalog: () => loadActiveProfileCatalog({ forceRefresh: true }),
  });

  videoPlayer = new AetherVideoPlayer(
    {
      modal: el.playerModal,
      stageEl: el.playerVideoStage,
      video: el.video,
      titleEl: el.playerTitle,
      subtitleEl: el.playerSubtitle,
      statusEl: el.playerStatus,
      unmuteBtn: el.playerUnmuteBtn,
      skeletonEl: el.playerSkeleton,
      skeletonTitleEl: el.playerSkeletonTitle,
      skeletonSubEl: el.playerSkeletonSub,
      errorOverlayEl: el.playerErrorOverlay,
      errorTitleEl: el.playerErrorTitle,
      errorDetailEl: el.playerErrorDetail,
      errorProxyBtn: el.playerErrorProxyBtn,
      errorRetryBtn: el.playerErrorRetryBtn,
      errorCopyBtn: el.playerErrorCopyBtn,
      errorDirectBtn: el.playerErrorDirectBtn,
      zapHintEl: el.playerZapHint,
      prevBtn: el.playerPrevBtn,
      nextBtn: el.playerNextBtn,
      retryEngineBtn: el.playerRetryEngineBtn,
      pipBtn: el.playerPipBtn,
      fullscreenBtn: el.playerFullscreenBtn,
      closeBtn: el.closePlayerModalBtn,
    },
    {
      proxifyUrl,
      hasProxy: () => Boolean(state.proxyUrl),
      onOpenProxySettings: () => openSettingsModal({ focusProxy: true }),
      onOpenModal: openModal,
      onCloseModal: (modal) => {
        closeModal(modal);
        // Refresh Continue Watching shelf immediately after closing VOD player
        if (state.tab === 'home' || state.tab === 'movies' || state.tab === 'series') {
          renderCurrentView();
        }
      },
      onProgress: (item, curSec, durSec) => recordWatchProgress(item, curSec, durSec),
    }
  );

  loadLightweightSettings();
  await migrateLegacyInlineProfiles();
  bindEvents();

  const importedFromHash = importFromUrlHashIfPresent();
  renderProfileSelect();

  if (getActiveProfile()) {
    // Load instantly from IndexedDB cache on startup; force refresh only if freshly imported via #sync=
    loadActiveProfileCatalog({ forceRefresh: importedFromHash });
  } else {
    showOnboarding(true);
  }
}

if (document.readyState === 'loading') {
  document.addEventListener('DOMContentLoaded', init);
} else {
  init();
}
