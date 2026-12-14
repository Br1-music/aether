/**
 * Aether Web — Dedicated Background Parser Web Worker
 * Offloads heavy M3U/M3U8 parsing, Xtream catalog normalization, search key
 * precomputation, and category indexing off the main UI thread.
 */

'use strict';

const VOD_EXTENSIONS = ['.mp4', '.mkv', '.avi', '.mov', '.m4v', '.wmv', '.flv', '.webm'];
const ATTR_UNQUOTED_RE = /([a-zA-Z0-9_-]+)=([^\s,"']+)/g;
const ATTR_QUOTED_RE = /([a-zA-Z0-9_-]+)=["']([^"']*)["']/g;
const VOD_GROUP_RE = /vod|movie|film/i;

function parsePipeUrl(rawLine) {
  const trimmed = String(rawLine || '').trim();
  const pipeIdx = trimmed.indexOf('|');
  const cleanUrl = pipeIdx >= 0 ? trimmed.slice(0, pipeIdx).trim() : trimmed;
  let userAgent = '';
  let referer = '';
  if (pipeIdx >= 0) {
    const seg = trimmed.slice(pipeIdx + 1);
    const parts = seg.split(/[&;]/);
    for (let i = 0; i < parts.length; i++) {
      const pair = parts[i];
      const eq = pair.indexOf('=');
      if (eq <= 0) continue;
      const k = pair.slice(0, eq).trim().toLowerCase();
      let v = pair.slice(eq + 1).trim();
      try { v = decodeURIComponent(v); } catch {}
      if (k === 'user-agent' || k === 'useragent' || k === 'ua') userAgent = v;
      else if (k === 'referer' || k === 'referrer') referer = v;
    }
  }
  return { cleanUrl, userAgent, referer };
}

function parseM3uAttributes(line) {
  const attrs = Object.create(null);
  ATTR_UNQUOTED_RE.lastIndex = 0;
  let m;
  while ((m = ATTR_UNQUOTED_RE.exec(line)) !== null) {
    attrs[m[1].toLowerCase()] = m[2].trim();
  }
  ATTR_QUOTED_RE.lastIndex = 0;
  while ((m = ATTR_QUOTED_RE.exec(line)) !== null) {
    attrs[m[1].toLowerCase()] = m[2].trim();
  }
  return attrs;
}

function buildCategoryIndex(items) {
  const counts = new Map();
  for (let i = 0; i < items.length; i++) {
    const cat = items[i].category || 'Generale';
    counts.set(cat, (counts.get(cat) || 0) + 1);
  }
  const result = [];
  counts.forEach((count, name) => {
    result.push({ name, count });
  });
  return result;
}

function hasVodExtension(lowerPath) {
  for (let i = 0; i < VOD_EXTENSIONS.length; i++) {
    if (lowerPath.endsWith(VOD_EXTENSIONS[i])) return true;
  }
  return false;
}

function parseM3uText(text, jobId, onProgress) {
  const live = [];
  const movies = [];
  const raw = String(text || '');
  const startOffset = raw.charCodeAt(0) === 0xFEFF ? 1 : 0;
  const len = raw.length;

  let pending = null;
  let counter = 0;
  let lineCount = 0;
  let pos = startOffset;

  while (pos < len) {
    let nextNl = raw.indexOf('\n', pos);
    if (nextNl === -1) nextNl = len;
    let lineEnd = nextNl;
    if (lineEnd > pos && raw.charCodeAt(lineEnd - 1) === 13) lineEnd--;

    const trimmed = raw.slice(pos, lineEnd).trim();
    pos = nextNl + 1;
    lineCount++;

    if (onProgress && (lineCount & 16383) === 0) {
      onProgress(Math.min(99, Math.round((pos / len) * 100)), counter);
    }

    if (!trimmed) continue;

    if (trimmed.charCodeAt(0) === 35) {
      // '#' directive line
      if (trimmed.startsWith('#EXTINF')) {
        const attrs = parseM3uAttributes(trimmed);
        const commaIdx = trimmed.lastIndexOf(',');
        const name = (commaIdx >= 0 ? trimmed.slice(commaIdx + 1).trim() : '') || attrs['tvg-name'] || '';
        pending = {
          name,
          logo: attrs['tvg-logo'] || attrs['logo'] || '',
          group: attrs['group-title'] || attrs['tvg-group'] || 'Generale',
          epgId: attrs['tvg-id'] || '',
          userAgent: attrs['user-agent'] || '',
          referer: attrs['referer'] || attrs['http-referrer'] || '',
        };
      } else if (trimmed.startsWith('#EXT-X-STREAM-INF')) {
        const attrs = parseM3uAttributes(trimmed);
        const label =
          attrs['name'] ||
          attrs['resolution'] ||
          (attrs['bandwidth'] ? `${Math.round(Number(attrs['bandwidth']) / 1000)} kbps` : 'Stream HLS');
        pending = {
          name: label,
          logo: '',
          group: 'HLS Live',
          epgId: '',
          userAgent: '',
          referer: '',
        };
      } else if (trimmed.startsWith('#EXTGRP:')) {
        if (!pending) pending = { name: '', logo: '', group: 'Generale', epgId: '', userAgent: '', referer: '' };
        const grp = trimmed.slice(8).trim();
        if (grp) pending.group = grp;
      } else if (trimmed.startsWith('#EXTVLCOPT:')) {
        if (!pending) pending = { name: '', logo: '', group: 'Generale', epgId: '', userAgent: '', referer: '' };
        const opt = trimmed.slice(11).trim();
        const lower = opt.toLowerCase();
        if (lower.startsWith('http-user-agent=')) pending.userAgent = opt.slice(16).trim();
        else if (lower.startsWith('http-referrer=')) pending.referer = opt.slice(14).trim();
        else if (lower.startsWith('http-referer=')) pending.referer = opt.slice(13).trim();
      } else if (trimmed.startsWith('#KODIPROP:')) {
        if (!pending) pending = { name: '', logo: '', group: 'Generale', epgId: '', userAgent: '', referer: '' };
        const prop = trimmed.slice(10).trim();
        if (prop.toLowerCase().startsWith('inputstream.adaptive.stream_headers=')) {
          const parsed = parsePipeUrl('http://x|' + prop.slice(prop.indexOf('=') + 1));
          if (parsed.userAgent) pending.userAgent = parsed.userAgent;
          if (parsed.referer) pending.referer = parsed.referer;
        }
      }
      continue;
    }

    if (pending || trimmed.includes('://')) {
      counter++;
      const parsed = parsePipeUrl(trimmed);
      const cleanUrl = parsed.cleanUrl;
      if (cleanUrl) {
        const name = (pending && pending.name) || `Stream ${counter}`;
        const group = (pending && pending.group) || 'Generale';
        const lowerFull = cleanUrl.toLowerCase();
        const qIdx = lowerFull.indexOf('?');
        const hIdx = lowerFull.indexOf('#');
        let pathEnd = lowerFull.length;
        if (qIdx >= 0 && qIdx < pathEnd) pathEnd = qIdx;
        if (hIdx >= 0 && hIdx < pathEnd) pathEnd = hIdx;
        const lowerPath = lowerFull.slice(0, pathEnd);

        const isExplicitLive =
          lowerPath.endsWith('.m3u8') ||
          lowerPath.endsWith('.m3u') ||
          lowerPath.endsWith('.ts') ||
          lowerFull.includes('output=m3u8') ||
          lowerFull.includes('output=hls') ||
          lowerFull.includes('output=ts') ||
          lowerFull.includes('output=mpegts') ||
          lowerFull.includes('type=m3u8');

        const isVod = hasVodExtension(lowerPath) || VOD_GROUP_RE.test(group);
        const kind = isVod && !isExplicitLive ? 'movies' : 'live';

        const item = {
          id: `m3u_${counter}_${cleanUrl}`,
          kind,
          title: name,
          category: group,
          logo: (pending && pending.logo) || '',
          streamUrl: cleanUrl,
          userAgent: parsed.userAgent || (pending && pending.userAgent) || '',
          referer: parsed.referer || (pending && pending.referer) || '',
          rating: '',
          year: '',
          _search: `${name} ${group}`.toLowerCase(),
        };

        if (kind === 'movies') movies.push(item);
        else live.push(item);
      }
    }
    pending = null;
  }

  return {
    live,
    movies,
    series: [],
    categories: {
      live: buildCategoryIndex(live),
      movies: buildCategoryIndex(movies),
      series: [],
    },
  };
}

function extractYearFromTitle(title) {
  const m = String(title || '').match(/\b(19\d{2}|20[0-3]\d)\b/);
  return m ? m[1] : '';
}

function extractBackdrop(entry) {
  if (!entry) return '';
  if (Array.isArray(entry.backdrop_path) && entry.backdrop_path.length > 0) {
    const first = String(entry.backdrop_path[0] || '').trim();
    if (first.startsWith('http')) return first;
  }
  if (typeof entry.backdrop_path === 'string' && entry.backdrop_path.startsWith('http')) {
    return entry.backdrop_path.trim();
  }
  return '';
}

function normalizeXtreamPayload(payload) {
  const {
    base,
    encodedUser: u,
    encodedPass: p,
    liveCats,
    liveStreams,
    vodCats,
    vodStreams,
    seriesCats,
    seriesStreams,
  } = payload;

  const toCatMap = (arr, fallback) => {
    const m = new Map();
    if (Array.isArray(arr)) {
      for (let i = 0; i < arr.length; i++) {
        const c = arr[i];
        if (c && c.category_id != null) {
          m.set(String(c.category_id), String(c.category_name || fallback));
        }
      }
    }
    return m;
  };

  const liveCatMap = toCatMap(liveCats, 'Live TV');
  const vodCatMap = toCatMap(vodCats, 'Film');
  const seriesCatMap = toCatMap(seriesCats, 'Serie TV');

  const live = [];
  if (Array.isArray(liveStreams)) {
    for (let i = 0; i < liveStreams.length; i++) {
      const ch = liveStreams[i];
      if (!ch) continue;
      const sid = String(ch.stream_id || '');
      const title = String(ch.name || 'Canale');
      const category = liveCatMap.get(String(ch.category_id || '')) || 'Live TV';
      live.push({
        id: `xt_live_${sid}`,
        kind: 'live',
        streamId: sid,
        title,
        category,
        logo: String(ch.stream_icon || ''),
        streamUrl: `${base}/live/${u}/${p}/${sid}.m3u8`,
        fallbackTsUrl: `${base}/live/${u}/${p}/${sid}.ts`,
        directTsUrl: `${base}/${u}/${p}/${sid}`,
        _search: `${title} ${category}`.toLowerCase(),
      });
    }
  }

  const movies = [];
  if (Array.isArray(vodStreams)) {
    for (let i = 0; i < vodStreams.length; i++) {
      const m = vodStreams[i];
      if (!m) continue;
      const sid = String(m.stream_id || '');
      const ext = String(m.container_extension || 'mp4').replace(/^\./, '') || 'mp4';
      const title = String(m.name || 'Film');
      const category = vodCatMap.get(String(m.category_id || '')) || 'Film';
      const rawYear = String(m.year || m.releaseDate || '').slice(0, 4);
      const year = /^\d{4}$/.test(rawYear) ? rawYear : extractYearFromTitle(title);
      movies.push({
        id: `xt_vod_${sid}`,
        kind: 'movies',
        streamId: sid,
        tmdbId: String(m.tmdb || m.tmdb_id || '').trim(),
        title,
        category,
        logo: String(m.stream_icon || ''),
        backdrop: extractBackdrop(m),
        rating: m.rating ? String(m.rating).slice(0, 4) : '',
        year,
        added: Number(m.added) || 0,
        genre: String(m.genre || ''),
        plot: String(m.plot || ''),
        streamUrl: `${base}/movie/${u}/${p}/${sid}.${ext}`,
        _search: `${title} ${category}`.toLowerCase(),
      });
    }
  }

  const series = [];
  if (Array.isArray(seriesStreams)) {
    for (let i = 0; i < seriesStreams.length; i++) {
      const s = seriesStreams[i];
      if (!s) continue;
      const sid = String(s.series_id || '');
      const title = String(s.name || 'Serie TV');
      const category = seriesCatMap.get(String(s.category_id || '')) || 'Serie TV';
      const rawYear = String(s.releaseDate || s.year || '').slice(0, 4);
      const year = /^\d{4}$/.test(rawYear) ? rawYear : extractYearFromTitle(title);
      series.push({
        id: `xt_series_${sid}`,
        kind: 'series',
        seriesId: sid,
        tmdbId: String(s.tmdb || s.tmdb_id || '').trim(),
        title,
        category,
        logo: String(s.cover || ''),
        backdrop: extractBackdrop(s),
        rating: s.rating ? String(s.rating).slice(0, 4) : '',
        year,
        added: Number(s.last_modified || s.added) || 0,
        genre: String(s.genre || ''),
        plot: String(s.plot || ''),
        cast: String(s.cast || ''),
        director: String(s.director || ''),
        _search: `${title} ${category}`.toLowerCase(),
      });
    }
  }

  return {
    live,
    movies,
    series,
    categories: {
      live: buildCategoryIndex(live),
      movies: buildCategoryIndex(movies),
      series: buildCategoryIndex(series),
    },
  };
}

if (typeof self !== 'undefined' && typeof self.postMessage === 'function') {
  self.onmessage = (event) => {
    const msg = event.data || {};
    const { id, type, payload } = msg;
    try {
      if (type === 'PARSE_M3U') {
        const result = parseM3uText(payload && payload.text, id, (percent, count) => {
          self.postMessage({ id, type: 'PROGRESS', percent, count });
        });
        self.postMessage({ id, type: 'RESULT', result });
      } else if (type === 'NORMALIZE_XTREAM') {
        const result = normalizeXtreamPayload(payload || {});
        self.postMessage({ id, type: 'RESULT', result });
      } else {
        self.postMessage({ id, type: 'ERROR', error: `Unsupported worker task: ${type}` });
      }
    } catch (err) {
      self.postMessage({
        id,
        type: 'ERROR',
        error: err && err.message ? err.message : String(err),
      });
    }
  };
}
