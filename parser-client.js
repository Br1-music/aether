/**
 * Aether Web — Background Parser Client
 * Communicates with parser.worker.js off the main thread, with a clean
 * non-blocking async chunked fallback when Workers are restricted (e.g. file://).
 */

let workerInstance = null;
let workerUnavailable = false;
let jobCounter = 0;
const pendingJobs = new Map();

function ensureWorker() {
  if (workerUnavailable || typeof Worker === 'undefined') return null;
  if (workerInstance) return workerInstance;

  try {
    const workerUrl = new URL('./parser.worker.js', import.meta.url);
    const w = new Worker(workerUrl);

    w.onmessage = (event) => {
      const msg = event.data || {};
      const job = pendingJobs.get(msg.id);
      if (!job) return;

      if (msg.type === 'PROGRESS') {
        if (job.onProgress) job.onProgress(msg.percent, msg.count);
      } else if (msg.type === 'RESULT') {
        pendingJobs.delete(msg.id);
        job.resolve(msg.result);
      } else if (msg.type === 'ERROR') {
        pendingJobs.delete(msg.id);
        job.reject(new Error(msg.error || 'Errore parsing in background'));
      }
    };

    w.onerror = () => {
      // Fallback gracefully if Worker script cannot load (e.g. local file:// origin)
      workerUnavailable = true;
      workerInstance = null;
      pendingJobs.forEach((job) => {
        job.reject(new Error('WORKER_UNAVAILABLE'));
      });
      pendingJobs.clear();
    };

    workerInstance = w;
    return w;
  } catch {
    workerUnavailable = true;
    return null;
  }
}

function runWorkerJob(type, payload, onProgress) {
  const worker = ensureWorker();
  if (!worker) return Promise.reject(new Error('WORKER_UNAVAILABLE'));

  return new Promise((resolve, reject) => {
    const id = ++jobCounter;
    pendingJobs.set(id, { resolve, reject, onProgress });
    try {
      worker.postMessage({ id, type, payload });
    } catch (err) {
      pendingJobs.delete(id);
      reject(err);
    }
  });
}

// ── Async Chunked Main-Thread Fallback (yields to browser every 2,500 lines) ─
const yieldToMain = () => new Promise((resolve) => setTimeout(resolve, 0));
const VOD_EXTENSIONS = ['.mp4', '.mkv', '.avi', '.mov', '.m4v', '.wmv', '.flv', '.webm'];
const VOD_GROUP_RE = /vod|movie|film/i;

function buildCategoryIndex(items) {
  const counts = new Map();
  for (let i = 0; i < items.length; i++) {
    const cat = items[i].category || 'Generale';
    counts.set(cat, (counts.get(cat) || 0) + 1);
  }
  const result = [];
  counts.forEach((count, name) => result.push({ name, count }));
  return result;
}

function parsePipeUrl(rawLine) {
  const trimmed = String(rawLine || '').trim();
  const pipeIdx = trimmed.indexOf('|');
  const cleanUrl = pipeIdx >= 0 ? trimmed.slice(0, pipeIdx).trim() : trimmed;
  let userAgent = '';
  let referer = '';
  if (pipeIdx >= 0) {
    trimmed.slice(pipeIdx + 1).split(/[&;]/).forEach((pair) => {
      const eq = pair.indexOf('=');
      if (eq <= 0) return;
      const k = pair.slice(0, eq).trim().toLowerCase();
      let v = pair.slice(eq + 1).trim();
      try { v = decodeURIComponent(v); } catch {}
      if (k === 'user-agent' || k === 'useragent' || k === 'ua') userAgent = v;
      else if (k === 'referer' || k === 'referrer') referer = v;
    });
  }
  return { cleanUrl, userAgent, referer };
}

function parseAttrs(line) {
  const attrs = Object.create(null);
  const unquoted = /([a-zA-Z0-9_-]+)=([^\s,"']+)/g;
  let m;
  while ((m = unquoted.exec(line)) !== null) attrs[m[1].toLowerCase()] = m[2].trim();
  const quoted = /([a-zA-Z0-9_-]+)=["']([^"']*)["']/g;
  while ((m = quoted.exec(line)) !== null) attrs[m[1].toLowerCase()] = m[2].trim();
  return attrs;
}

async function parseM3uChunkedFallback(text, onProgress) {
  const live = [];
  const movies = [];
  const lines = String(text || '').replace(/^\uFEFF/, '').split(/\r?\n/);
  const total = lines.length;
  const CHUNK = 2500;
  let pending = null;
  let counter = 0;

  for (let i = 0; i < total; i++) {
    if (i > 0 && i % CHUNK === 0) {
      if (onProgress) onProgress(Math.min(99, Math.round((i / total) * 100)), counter);
      await yieldToMain();
    }

    const trimmed = lines[i].trim();
    if (!trimmed) continue;

    if (trimmed.startsWith('#EXTINF')) {
      const attrs = parseAttrs(trimmed);
      const commaIdx = trimmed.lastIndexOf(',');
      const name = (commaIdx >= 0 ? trimmed.slice(commaIdx + 1).trim() : '') || attrs['tvg-name'] || '';
      pending = {
        name,
        logo: attrs['tvg-logo'] || attrs['logo'] || '',
        group: attrs['group-title'] || attrs['tvg-group'] || 'Generale',
        userAgent: attrs['user-agent'] || '',
        referer: attrs['referer'] || attrs['http-referrer'] || '',
      };
    } else if (trimmed.startsWith('#EXT-X-STREAM-INF')) {
      const attrs = parseAttrs(trimmed);
      const label = attrs['name'] || attrs['resolution'] || 'Stream HLS';
      pending = { name: label, logo: '', group: 'HLS Live', userAgent: '', referer: '' };
    } else if (trimmed.startsWith('#EXTGRP:')) {
      if (!pending) pending = { name: '', logo: '', group: 'Generale', userAgent: '', referer: '' };
      const grp = trimmed.slice(8).trim();
      if (grp) pending.group = grp;
    } else if (trimmed.startsWith('#EXTVLCOPT:')) {
      if (!pending) pending = { name: '', logo: '', group: 'Generale', userAgent: '', referer: '' };
      const opt = trimmed.slice(11).trim();
      const lower = opt.toLowerCase();
      if (lower.startsWith('http-user-agent=')) pending.userAgent = opt.slice(16).trim();
      else if (lower.startsWith('http-referrer=')) pending.referer = opt.slice(14).trim();
      else if (lower.startsWith('http-referer=')) pending.referer = opt.slice(13).trim();
    } else if (trimmed.startsWith('#KODIPROP:')) {
      if (!pending) pending = { name: '', logo: '', group: 'Generale', userAgent: '', referer: '' };
      const prop = trimmed.slice(10).trim();
      if (prop.toLowerCase().startsWith('inputstream.adaptive.stream_headers=')) {
        const parsed = parsePipeUrl('http://x|' + prop.slice(prop.indexOf('=') + 1));
        if (parsed.userAgent) pending.userAgent = parsed.userAgent;
        if (parsed.referer) pending.referer = parsed.referer;
      }
    } else if (!trimmed.startsWith('#')) {
      if (pending || trimmed.includes('://')) {
        counter++;
        const parsed = parsePipeUrl(trimmed);
        if (parsed.cleanUrl) {
          const name = (pending && pending.name) || `Stream ${counter}`;
          const group = (pending && pending.group) || 'Generale';
          const lowerFull = parsed.cleanUrl.toLowerCase();
          const lowerPath = lowerFull.split('?')[0].split('#')[0];
          const isExplicitLive =
            lowerPath.endsWith('.m3u8') ||
            lowerPath.endsWith('.m3u') ||
            lowerPath.endsWith('.ts') ||
            lowerFull.includes('output=m3u8') ||
            lowerFull.includes('output=hls') ||
            lowerFull.includes('output=ts') ||
            lowerFull.includes('output=mpegts') ||
            lowerFull.includes('type=m3u8');
          const isVod = VOD_EXTENSIONS.some((ext) => lowerPath.endsWith(ext)) || VOD_GROUP_RE.test(group);
          const kind = isVod && !isExplicitLive ? 'movies' : 'live';
          const item = {
            id: `m3u_${counter}_${parsed.cleanUrl}`,
            kind,
            title: name,
            category: group,
            logo: (pending && pending.logo) || '',
            streamUrl: parsed.cleanUrl,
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

async function normalizeXtreamFallback(payload) {
  const { base, encodedUser: u, encodedPass: p, liveCats, liveStreams, vodCats, vodStreams, seriesCats, seriesStreams } = payload;
  const toCatMap = (arr, fallback) => {
    const m = new Map();
    if (Array.isArray(arr)) {
      arr.forEach((c) => {
        if (c && c.category_id != null) m.set(String(c.category_id), String(c.category_name || fallback));
      });
    }
    return m;
  };
  const liveCatMap = toCatMap(liveCats, 'Live TV');
  const vodCatMap = toCatMap(vodCats, 'Film');
  const seriesCatMap = toCatMap(seriesCats, 'Serie TV');

  const live = [];
  if (Array.isArray(liveStreams)) {
    for (let i = 0; i < liveStreams.length; i++) {
      if (i > 0 && i % 3000 === 0) await yieldToMain();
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
        _search: `${title} ${category}`.toLowerCase(),
      });
    }
  }

  const movies = [];
  if (Array.isArray(vodStreams)) {
    for (let i = 0; i < vodStreams.length; i++) {
      if (i > 0 && i % 3000 === 0) await yieldToMain();
      const m = vodStreams[i];
      if (!m) continue;
      const sid = String(m.stream_id || '');
      const ext = String(m.container_extension || 'mp4').replace(/^\./, '') || 'mp4';
      const title = String(m.name || 'Film');
      const category = vodCatMap.get(String(m.category_id || '')) || 'Film';
      movies.push({
        id: `xt_vod_${sid}`,
        kind: 'movies',
        streamId: sid,
        title,
        category,
        logo: String(m.stream_icon || ''),
        rating: m.rating ? String(m.rating).slice(0, 4) : '',
        year: '',
        streamUrl: `${base}/movie/${u}/${p}/${sid}.${ext}`,
        _search: `${title} ${category}`.toLowerCase(),
      });
    }
  }

  const series = [];
  if (Array.isArray(seriesStreams)) {
    for (let i = 0; i < seriesStreams.length; i++) {
      if (i > 0 && i % 3000 === 0) await yieldToMain();
      const s = seriesStreams[i];
      if (!s) continue;
      const sid = String(s.series_id || '');
      const title = String(s.name || 'Serie TV');
      const category = seriesCatMap.get(String(s.category_id || '')) || 'Serie TV';
      series.push({
        id: `xt_series_${sid}`,
        kind: 'series',
        seriesId: sid,
        title,
        category,
        logo: String(s.cover || ''),
        rating: s.rating ? String(s.rating).slice(0, 4) : '',
        year: String(s.releaseDate || '').slice(0, 4),
        plot: String(s.plot || ''),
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

/**
 * Parse M3U/M3U8 text off the main thread (Web Worker with chunked async fallback).
 */
export async function parseM3uInBackground(text, onProgress) {
  try {
    return await runWorkerJob('PARSE_M3U', { text }, onProgress);
  } catch (err) {
    if (err && err.message === 'WORKER_UNAVAILABLE') {
      return parseM3uChunkedFallback(text, onProgress);
    }
    return parseM3uChunkedFallback(text, onProgress);
  }
}

/**
 * Normalize raw Xtream API arrays off the main thread (Web Worker with chunked async fallback).
 */
export async function normalizeXtreamInBackground(payload) {
  try {
    return await runWorkerJob('NORMALIZE_XTREAM', payload);
  } catch {
    return normalizeXtreamFallback(payload);
  }
}
