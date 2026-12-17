/**
 * Aether Web — Android-Matched Home Dashboard Controller
 * Ports Android's HomeDashboardTab.kt, HomeDashboardModels.kt,
 * HomePrimeHeroCarousel.kt, SportMatchCardStage.kt, and ContinueWatchingHistoryCard.
 */

import {
  NETWORK_THEMES,
  parseSkySport25xChannel,
  isNoProgrammingEpgTitle,
  isExcludedEntertainmentOrCinema,
  isFreeToAirChannel,
  isSportsChannel,
  isLiveSportProgram,
  detectSportSlug,
  detectBroadcaster,
  detectCompetition,
  parseSportMatchFromText,
  instantCompetitionBadges,
  pickContrastingClubColors,
  isDarkHexColor,
  isKnownDarkCrestTeam,
  buildTeamMonogram,
  currentSportSeasonLabel,
  matchEventToChannel,
  findMatchingApiSportsEvent,
  lookupCachedTeamCrest,
  resolveSportCardArtwork,
} from './sports-api.js';
import {
  getCachedTmdbForItem,
  enrichMediaItemWithTmdb,
  enrichProgramTitleWithTmdb,
} from './tmdb-api.js';

const HERO_AUTO_ADVANCE_MS = 7500;
const SVG_NS = 'http://www.w3.org/2000/svg';

// Session-stable shuffle seed (matches Android's sessionShuffleSeed)
const SESSION_SEED = Math.floor(Math.random() * 0x7fffffff) || 1337;

function seededShuffle(items, salt = 0) {
  const arr = items.slice();
  let s = (SESSION_SEED ^ (salt * 2654435761)) >>> 0;
  for (let i = arr.length - 1; i > 0; i--) {
    s = (Math.imul(s, 1664525) + 1013904223) >>> 0;
    const j = s % (i + 1);
    const tmp = arr[i];
    arr[i] = arr[j];
    arr[j] = tmp;
  }
  return arr;
}

/**
 * Interleave live channels across categories so the "Cosa c'è in TV oggi" shelf
 * shows a balanced variety rather than 18 channels from a single folder.
 */
function buildInterleavedLiveNow(liveList, epgMap, maxCount = 18) {
  if (!Array.isArray(liveList) || liveList.length === 0) return [];
  const buckets = new Map();
  for (let i = 0; i < liveList.length; i++) {
    const ch = liveList[i];
    const cat = ch.category || 'Generale';
    if (!buckets.has(cat)) buckets.set(cat, []);
    buckets.get(cat).push(ch);
  }

  // Prefer channels with logos and shuffle each bucket deterministically per session
  const queues = [];
  let idx = 0;
  buckets.forEach((list) => {
    const withLogo = list.filter((c) => Boolean(c.logo));
    const withoutLogo = list.filter((c) => !c.logo);
    const ordered = seededShuffle(withLogo, ++idx).concat(seededShuffle(withoutLogo, idx + 99));
    queues.push(ordered);
  });

  const shuffledQueues = seededShuffle(queues, 7);
  const picked = [];
  let round = 0;
  while (picked.length < maxCount) {
    let addedInRound = false;
    for (let q = 0; q < shuffledQueues.length && picked.length < maxCount; q++) {
      if (round < shuffledQueues[q].length) {
        picked.push(shuffledQueues[q][round]);
        addedInRound = true;
      }
    }
    if (!addedInRound) break;
    round += 1;
  }

  // Bubble any channels that already have live EPG titles slightly earlier
  if (epgMap && epgMap.size > 0) {
    picked.sort((a, b) => {
      const ha = epgMap.has(a.id) ? 1 : 0;
      const hb = epgMap.has(b.id) ? 1 : 0;
      return hb - ha;
    });
  }
  return picked;
}

/**
 * Build Android's editorial Hero Carousel (2 live : 1 movie : 2 live : 1 series pattern, up to 10 slides).
 */
function buildFeaturedHeroSlides(liveNow, movies, series, epgMap) {
  const topLive = liveNow
    .filter((ch) => {
      const sky25x = parseSkySport25xChannel(ch);
      if (!sky25x) return true;
      const epg = epgMap ? epgMap.get(ch.id) : null;
      return Boolean(epg && epg.isLive !== false && !isNoProgrammingEpgTitle(epg.nowTitle, ch.title));
    })
    .slice(0, 6);
  const topMovies = seededShuffle(
    movies.filter((m) => Boolean(m.logo)).slice(0, 80),
    21
  ).slice(0, 4);
  const topSeries = seededShuffle(
    series.filter((s) => Boolean(s.logo)).slice(0, 80),
    37
  ).slice(0, 4);

  const slides = [];
  let li = 0;
  let mi = 0;
  let si = 0;

  const pushLive = (ch) => {
    const epg = epgMap ? epgMap.get(ch.id) : null;
    const nowTitle = epg && epg.nowTitle && !isNoProgrammingEpgTitle(epg.nowTitle, ch.title)
      ? epg.nowTitle
      : ch.title;
    const tagline = epg && epg.nowTitle && !isNoProgrammingEpgTitle(epg.nowTitle, ch.title)
      ? `${ch.title}${epg.nextTitle ? ` · A seguire: ${epg.nextTitle}` : ''}`
      : `${ch.category || 'Live TV'} · In diretta ora`;
    slides.push({
      id: `hero_live_${ch.id}`,
      kind: 'live',
      badge: 'IN ONDA',
      tagline,
      title: nowTitle,
      subtitle: ch.title,
      overview: epg && epg.description ? epg.description : `Guarda ${ch.title} in diretta streaming ad alta fluidità.`,
      artworkUrl: '',
      logoUrl: ch.logo || '',
      rating: '',
      progress: epg && typeof epg.progress === 'number' ? epg.progress : 0,
      item: ch,
    });
  };

  const pushMovie = (mv) => {
    const meta = [mv.category, mv.year].filter(Boolean).join(' · ');
    slides.push({
      id: `hero_movie_${mv.id}`,
      kind: 'movies',
      badge: 'NUOVO',
      tagline: meta || 'Film nel tuo catalogo',
      title: mv.title,
      subtitle: meta || 'Film',
      overview: mv.plot || `Disponibile ora nella tua libreria Film${mv.category ? ` (${mv.category})` : ''}.`,
      artworkUrl: mv.backdrop || mv.logo || '',
      logoUrl: mv.logo || '',
      rating: mv.rating || '',
      progress: 0,
      item: mv,
    });
  };

  const pushSeries = (sr) => {
    const meta = [sr.category, sr.year].filter(Boolean).join(' · ');
    slides.push({
      id: `hero_series_${sr.id}`,
      kind: 'series',
      badge: 'SERIE',
      tagline: meta || 'Serie TV on-demand',
      title: sr.title,
      subtitle: meta || 'Serie TV',
      overview: sr.plot || `Esplora stagioni ed episodi di ${sr.title}.`,
      artworkUrl: sr.backdrop || sr.logo || '',
      logoUrl: sr.logo || '',
      rating: sr.rating || '',
      progress: 0,
      item: sr,
    });
  };

  const pattern = ['live', 'live', 'movie', 'live', 'live', 'series', 'movie', 'live', 'series', 'movie'];
  for (let i = 0; i < pattern.length && slides.length < 10; i++) {
    const slot = pattern[i];
    if (slot === 'live' && li < topLive.length) {
      pushLive(topLive[li++]);
    } else if (slot === 'movie' && mi < topMovies.length) {
      pushMovie(topMovies[mi++]);
    } else if (slot === 'series' && si < topSeries.length) {
      pushSeries(topSeries[si++]);
    }
  }

  // Fill up to 6 if one media type was empty
  while (slides.length < 6 && li < topLive.length) pushLive(topLive[li++]);
  while (slides.length < 6 && mi < topMovies.length) pushMovie(topMovies[mi++]);
  while (slides.length < 6 && si < topSeries.length) pushSeries(topSeries[si++]);

  return slides;
}

export function formatWatchProgressSummary(positionSec, durationSec) {
  const pos = Math.max(0, Math.floor(Number(positionSec) || 0));
  const dur = Math.max(0, Math.floor(Number(durationSec) || 0));

  const fmt = (sec) => {
    const h = Math.floor(sec / 3600);
    const m = Math.floor((sec % 3600) / 60);
    const s = sec % 60;
    if (h > 0) return `${h}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
    return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
  };

  if (dur > pos + 30) {
    const remMin = Math.max(1, Math.round((dur - pos) / 60));
    return `${fmt(pos)} · -${remMin}m`;
  }
  return fmt(pos);
}

function buildRecommendations(movies, series, favoritesSet, watchHistory) {
  const preferredCats = new Map();
  const addPref = (cat, weight = 1) => {
    const clean = String(cat || '').trim();
    if (!clean || clean === 'Generale') return;
    preferredCats.set(clean.toLowerCase(), (preferredCats.get(clean.toLowerCase()) || 0) + weight);
  };

  for (let i = 0; i < movies.length; i++) {
    if (favoritesSet.has(movies[i].id)) addPref(movies[i].category, 3);
  }
  for (let i = 0; i < series.length; i++) {
    if (favoritesSet.has(series[i].id)) addPref(series[i].category, 3);
  }
  for (let i = 0; i < watchHistory.length; i++) {
    addPref(watchHistory[i].category, 2);
  }

  const currentYear = new Date().getFullYear();
  const candidates = [];

  const sampleMovies = seededShuffle(movies.filter((m) => !favoritesSet.has(m.id)), 51).slice(0, 140);
  const sampleSeries = seededShuffle(series.filter((s) => !favoritesSet.has(s.id)), 67).slice(0, 100);
  const pool = sampleMovies.concat(sampleSeries);

  for (let i = 0; i < pool.length; i++) {
    const item = pool[i];
    const catLower = String(item.category || '').toLowerCase();
    const prefScore = preferredCats.get(catLower) || 0;
    const ratingNum = parseFloat(String(item.rating || '').replace(',', '.')) || 0;
    const yearNum = parseInt(String(item.year || ''), 10) || 0;

    let score = (item.logo ? 12 : 0) + prefScore * 15 + (ratingNum >= 7 ? ratingNum * 3 : 0);
    if (yearNum >= currentYear - 1) score += 14;

    let reason = 'Consigliato';
    if (prefScore > 0 && item.category) {
      reason = `Per te · ${item.category.length > 16 ? item.category.slice(0, 15) + '…' : item.category}`;
    } else if (ratingNum >= 7.4) {
      reason = `Top ★ ${ratingNum.toFixed(1)}`;
    } else if (yearNum >= currentYear - 1) {
      reason = 'Novità';
    } else if (item.kind === 'series') {
      reason = 'Serie da scoprire';
    }

    candidates.push({ item, score, reason });
  }

  candidates.sort((a, b) => b.score - a.score);
  return candidates.slice(0, 16);
}

function buildSmartTips({ continueWatching, sportEvents, liveNow, movies, series, primarySportCategory }) {
  const tips = [];

  if (continueWatching.length > 0) {
    const first = continueWatching[0];
    tips.push({
      id: 'tip_resume',
      badge: 'RIPRENDI',
      accent: 'cyan',
      title: `Continua "${first.title}"`,
      description: `Hai lasciato questo titolo a ${formatWatchProgressSummary(first.positionSec, first.durationSec)}. Riprendi subito da dove eri rimasto.`,
      cta: 'Riprendi ora',
      action: { type: 'resume', entry: first },
    });
  }

  const firstActiveSport = sportEvents.find((ev) => ev && ev.kind !== 'sky_standby');
  if (firstActiveSport) {
    const topSport = firstActiveSport;
    const sportTitle = topSport.homeTeam && topSport.awayTeam
      ? `${topSport.homeTeam} vs ${topSport.awayTeam}`
      : topSport.title || 'Evento sportivo in diretta';
    tips.push({
      id: 'tip_sport',
      badge: 'SPORT IN ONDA',
      accent: 'live',
      title: sportTitle,
      description: `In diretta adesso su ${topSport.matchedChannel.title}.`,
      cta: 'Guarda ora',
      action: { type: 'openSport', category: primarySportCategory },
    });
  }

  if (liveNow.length > 0) {
    tips.push({
      id: 'tip_tv',
      badge: 'STASERA IN TV',
      accent: 'violet',
      title: `Zapping rapido su ${liveNow.length}+ canali`,
      description: 'Durante la riproduzione usa le frecce ↑ ↓ ← → della tastiera per cambiare canale all’istante.',
      cta: 'Apri Live TV',
      action: { type: 'tab', tab: 'live' },
    });
  }

  if (movies.length > 0) {
    tips.push({
      id: 'tip_movies',
      badge: 'CONSIGLIO',
      accent: 'gold',
      title: `${movies.length.toLocaleString('it-IT')} Film in catalogo`,
      description: 'Aggiungi ai Preferiti i generi che ami per ricevere suggerimenti ancora più mirati nella Home.',
      cta: 'Esplora Film',
      action: { type: 'tab', tab: 'movies' },
    });
  }

  if (series.length > 0) {
    tips.push({
      id: 'tip_series',
      badge: 'SCOPRI',
      accent: 'cyan',
      title: `Serie TV e maratone`,
      description: 'Sfoglia stagioni ed episodi completi direttamente dal browser con ripresa automatica.',
      cta: 'Esplora Serie TV',
      action: { type: 'tab', tab: 'series' },
    });
  }

  return tips.slice(0, 5);
}

/**
 * Pure aggregator producing the full Home Dashboard view-model from app state.
 * Strict Sport Rules:
 *  - Shows ONLY currently LIVE sporting events from Sports categories or Free-to-Air TV ("TV in chiaro")
 *  - Completely excludes Cinema & Entertainment channels
 *  - Associates every event via real EPG to the exact playable playlist channel (zero dead links)
 */
export function buildHomeDashboardState({
  catalog,
  favoritesSet,
  watchHistory,
  epgMap,
  sportsState,
}) {
  const live = Array.isArray(catalog?.live) ? catalog.live : [];
  const movies = Array.isArray(catalog?.movies) ? catalog.movies : [];
  const series = Array.isArray(catalog?.series) ? catalog.series : [];

  const liveNow = buildInterleavedLiveNow(live, epgMap, 18);
  const featuredHero = buildFeaturedHeroSlides(liveNow, movies, series, epgMap);

  // Continue watching (unfinished VOD/episodes with position >= 1s and progress < 96%)
  const continueWatching = (Array.isArray(watchHistory) ? watchHistory : [])
    .filter((entry) => {
      if (!entry || !entry.streamUrl) return false;
      const pos = Number(entry.positionSec) || 0;
      const dur = Number(entry.durationSec) || 0;
      if (pos < 1) return false;
      if (dur > 0 && pos / dur >= 0.96) return false;
      return true;
    })
    .sort((a, b) => (b.updatedAt || 0) - (a.updatedAt || 0))
    .slice(0, 12);

  // Dedicated playable Sports channels + all generalist FTA channels capable of airing live sport events
  const playableLive = live.filter((ch) => Boolean(ch && ch.streamUrl && String(ch.streamUrl).trim()));
  const allSportChannels = playableLive.filter(isSportsChannel);
  const ftaSportCapableChannels = playableLive.filter((ch) => !isSportsChannel(ch) && isFreeToAirChannel(ch));
  const candidatePass1Channels = allSportChannels.concat(ftaSportCapableChannels);
  const candidateAllSportEligible = candidatePass1Channels;

  const sportCatCounts = new Map();
  for (let i = 0; i < allSportChannels.length; i++) {
    const cat = allSportChannels[i].category || 'Sport';
    sportCatCounts.set(cat, (sportCatCounts.get(cat) || 0) + 1);
  }
  let primarySportCategory = null;
  let maxSportCount = 0;
  sportCatCounts.forEach((count, cat) => {
    if (count > maxSportCount) {
      maxSportCount = count;
      primarySportCategory = cat;
    }
  });

  // Build LIVE-ONLY sport events strictly backed by real playable sports/generalist channels & live EPG
  const apiLiveEvents = sportsState && Array.isArray(sportsState.events)
    ? sportsState.events.filter((e) => e && e.isLive)
    : [];
  const apiCatalogEvents = sportsState && Array.isArray(sportsState.catalogEvents)
    ? sportsState.catalogEvents
    : apiLiveEvents;

  const liveSportCards = [];
  const usedChannelIds = new Set();
  const usedSky25xNumbers = new Set();

  const qualityRank = (title) => {
    const up = String(title || '').toUpperCase();
    if (/\b4K\b|\bUHD\b/.test(up)) return 4;
    if (/\bFHD\b|\b1080/.test(up)) return 3;
    if (/\bHD\b|\b720/.test(up)) return 2;
    return 1;
  };

  // Pass 1: Real EPG live sporting events airing RIGHT NOW on dedicated Sports channels (primary)
  // or live sporting events on generalist TV channels (Mediaset, Rai, TV8, Nove, La7, etc.).
  // Order Sky 251–259 highest quality first so best active stream wins per channel number; idle Sky 251–259 are EXCLUDED.
  const orderedPass1 = candidatePass1Channels.slice().sort((a, b) => {
    const sa = parseSkySport25xChannel(a);
    const sb = parseSkySport25xChannel(b);
    if (sa && sb && sa.channelNumber === sb.channelNumber) {
      return qualityRank(b.title) - qualityRank(a.title);
    }
    return 0;
  });

  if (epgMap && epgMap.size > 0) {
    for (let i = 0; i < orderedPass1.length; i++) {
      const ch = orderedPass1[i];
      if (!ch || !ch.streamUrl) continue;
      const isSportCat = isSportsChannel(ch);
      if (!isSportCat && !isFreeToAirChannel(ch)) continue;
      const epg = epgMap.get(ch.id);
      if (!epg || !epg.nowTitle || epg.isLive !== true) continue;

      if (!isLiveSportProgram(epg.nowTitle, epg.description, isSportCat, ch.title, epg.category)) continue;

      const sky25x = parseSkySport25xChannel(ch);
      if (sky25x && usedSky25xNumbers.has(sky25x.channelNumber)) continue;

      const epgAndChanCategory = [ch.category, epg.category].filter(Boolean).join(' | ');
      const parsed = parseSportMatchFromText(epg.nowTitle, ch.title, epgAndChanCategory);
      const timeDisplay = epg.timeStart || (epg.timeRange ? epg.timeRange.split('-')[0].trim() : '') || '';
      const hasFtaCoppaItaliaDesc = !isSportCat && /\bcoppa\s+italia\b/i.test(`${epg.category || ''} ${epg.description || ''}`);

      if (parsed) {
        const apiMatch = findMatchingApiSportsEvent(parsed.homeTeam, parsed.awayTeam, apiCatalogEvents, parsed.sportSlug);
        const sportSlug = (apiMatch && apiMatch.sportSlug) || parsed.sportSlug || detectSportSlug(`${epg.nowTitle} ${epg.category || ''} ${ch.title} ${ch.category}`);
        const compLabel = hasFtaCoppaItaliaDesc && !/COPPA ITALIA/i.test(parsed.competitionLabel || '')
          ? 'COPPA ITALIA'
          : (apiMatch && apiMatch.competitionLabel) || parsed.competitionLabel || '';
        const compBadges = instantCompetitionBadges(compLabel, parsed.broadcaster, sportSlug);
        const leagueLogo = compBadges.light || compBadges.dark || (apiMatch && apiMatch.leagueLogo) || '';

        usedChannelIds.add(ch.id);
        if (sky25x) usedSky25xNumbers.add(sky25x.channelNumber);
        liveSportCards.push({
          id: `epg_live_${ch.id}`,
          kind: 'match',
          isLive: true,
          sportSlug,
          homeTeam: (apiMatch && apiMatch.homeTeam) || parsed.homeTeam,
          awayTeam: (apiMatch && apiMatch.awayTeam) || parsed.awayTeam,
          homeLogo: (apiMatch && apiMatch.homeLogo) || lookupCachedTeamCrest(parsed.homeTeam, sportSlug) || '',
          awayLogo: (apiMatch && apiMatch.awayLogo) || lookupCachedTeamCrest(parsed.awayTeam, sportSlug) || '',
          leagueName: (apiMatch && apiMatch.leagueName) || compLabel || ch.title,
          competitionLabel: compLabel,
          leagueLogo,
          leagueDarkLogo: compBadges.dark || '',
          timeDisplay: timeDisplay || (apiMatch && apiMatch.kickoffTime) || '',
          progress: typeof epg.progress === 'number' && epg.progress > 0 ? epg.progress : (apiMatch ? apiMatch.progress : 0.35),
          stageStyle: parsed.stageStyle,
          broadcasterHint: parsed.broadcaster,
          title: epg.nowTitle,
          matchedChannel: ch,
        });
      } else {
        // Non-team live sporting event verified LIVE in EPG.
        const broadcaster = detectBroadcaster(ch.title, epgAndChanCategory, epg.nowTitle);
        const titleOnly = String(epg.nowTitle || '').trim();
        const titleWithEpgCat = [titleOnly, epg.category].filter(Boolean).join(' ');
        const titleAndCh = `${titleWithEpgCat} ${ch.title}`;
        let sportSlug = detectSportSlug(titleWithEpgCat);
        if (sportSlug === 'other') sportSlug = detectSportSlug(titleAndCh);
        const competition = (hasFtaCoppaItaliaDesc ? 'COPPA ITALIA' : '') ||
          detectCompetition(titleWithEpgCat, sportSlug) ||
          detectCompetition(titleAndCh, sportSlug);
        const compBadges = instantCompetitionBadges(competition, broadcaster, sportSlug);

        usedChannelIds.add(ch.id);
        if (sky25x) usedSky25xNumbers.add(sky25x.channelNumber);
        liveSportCards.push({
          id: `epg_event_${ch.id}`,
          kind: 'event',
          isLive: true,
          sportSlug,
          homeTeam: '',
          awayTeam: '',
          homeLogo: '',
          awayLogo: '',
          leagueName: competition || ch.title,
          competitionLabel: competition,
          leagueLogo: compBadges.dark || compBadges.light || '',
          leagueDarkLogo: compBadges.dark || '',
          leagueLogoIsDarkVariant: Boolean(compBadges.dark),
          timeDisplay,
          progress: typeof epg.progress === 'number' && epg.progress > 0 ? epg.progress : 0.35,
          stageStyle: 'event',
          broadcasterHint: broadcaster,
          title: epg.nowTitle,
          matchedChannel: ch,
        });
      }
    }
  }

  // Pass 2: TheSportsDB / ESPN live fixtures matched to dedicated sports channels OR generalist channels with matching live EPG
  for (let i = 0; i < apiLiveEvents.length; i++) {
    const ev = apiLiveEvents[i];
    if (!ev || !ev.isLive) continue;
    const matchedChannel = matchEventToChannel(ev, candidateAllSportEligible, epgMap);
    if (!matchedChannel || !matchedChannel.streamUrl || usedChannelIds.has(matchedChannel.id)) continue;

    const isSportCh = isSportsChannel(matchedChannel);
    const epg = epgMap ? epgMap.get(matchedChannel.id) : null;
    if (!isSportCh) {
      if (!isFreeToAirChannel(matchedChannel) || !epg || epg.isLive !== true || isNoProgrammingEpgTitle(epg.nowTitle, matchedChannel.title)) {
        continue;
      }
    } else if (parseSkySport25xChannel(matchedChannel)) {
      // Never pull an idle Sky 251-259 channel without active live EPG!
      if (!epg || epg.isLive !== true || isNoProgrammingEpgTitle(epg.nowTitle, matchedChannel.title)) continue;
    }

    const sky25x = parseSkySport25xChannel(matchedChannel);
    if (sky25x && usedSky25xNumbers.has(sky25x.channelNumber)) continue;

    const timeDisplay = (epg && epg.timeStart) || ev.kickoffTime || '';
    const broadcaster = detectBroadcaster(matchedChannel.title, matchedChannel.category, epg ? epg.nowTitle : '');
    const stageStyle =
      broadcaster === 'SKY' ||
      broadcaster === 'PRIME_VIDEO' ||
      broadcaster === 'APPLE_TV_MLS' ||
      broadcaster === 'COMO_TV' ||
      broadcaster === 'ESPN'
        ? 'network'
        : broadcaster === 'DAZN' || broadcaster === 'MEDIASET'
          ? 'split'
          : ev.stageStyle || 'split';

    usedChannelIds.add(matchedChannel.id);
    if (sky25x) usedSky25xNumbers.add(sky25x.channelNumber);
    liveSportCards.push({
      ...ev,
      kind: 'match',
      broadcasterHint: broadcaster !== 'OTHER' ? broadcaster : ev.broadcasterHint,
      stageStyle,
      timeDisplay,
      title: `${ev.homeTeam} vs ${ev.awayTeam}`,
      matchedChannel,
    });
  }

  // Favorites split by type
  const favoriteLive = live.filter((c) => favoritesSet.has(c.id));
  const favoriteMovies = movies.filter((m) => favoritesSet.has(m.id));
  const favoriteSeries = series.filter((s) => favoritesSet.has(s.id));

  // Recommendations & Smart Tips
  const recommendations = buildRecommendations(movies, series, favoritesSet, continueWatching);
  const smartTips = buildSmartTips({
    continueWatching,
    sportEvents: liveSportCards,
    liveNow,
    movies,
    series,
    primarySportCategory,
  });

  return {
    liveNow,
    featuredHero,
    continueWatching,
    sportEvents: liveSportCards,
    allSportChannels,
    primarySportCategory,
    favoriteLive,
    favoriteMovies,
    favoriteSeries,
    recommendations,
    smartTips,
  };
}

// ── Inline SVG Helpers ──────────────────────────────────────────────────────
function createSmallIconSvg(type) {
  const svg = document.createElementNS(SVG_NS, 'svg');
  svg.setAttribute('viewBox', '0 0 24 24');
  svg.setAttribute('fill', 'none');
  svg.setAttribute('stroke', 'currentColor');
  svg.setAttribute('stroke-width', '2');
  svg.setAttribute('stroke-linecap', 'round');
  svg.setAttribute('stroke-linejoin', 'round');
  svg.setAttribute('aria-hidden', 'true');
  svg.classList.add('home-icon-svg');

  if (type === 'play') {
    const p = document.createElementNS(SVG_NS, 'polygon');
    p.setAttribute('points', '6 4 20 12 6 20 6 4');
    p.setAttribute('fill', 'currentColor');
    p.setAttribute('stroke', 'none');
    svg.appendChild(p);
  } else if (type === 'tv') {
    const rect = document.createElementNS(SVG_NS, 'rect');
    rect.setAttribute('x', '2');
    rect.setAttribute('y', '6');
    rect.setAttribute('width', '20');
    rect.setAttribute('height', '13');
    rect.setAttribute('rx', '2.5');
    const ant = document.createElementNS(SVG_NS, 'path');
    ant.setAttribute('d', 'm8 2 4 4 4-4');
    svg.append(rect, ant);
  } else if (type === 'refresh') {
    const p1 = document.createElementNS(SVG_NS, 'path');
    p1.setAttribute('d', 'M21 12a9 9 0 1 1-2.64-6.36L21 8');
    const p2 = document.createElementNS(SVG_NS, 'path');
    p2.setAttribute('d', 'M21 3v5h-5');
    svg.append(p1, p2);
  } else if (type === 'key') {
    const c = document.createElementNS(SVG_NS, 'circle');
    c.setAttribute('cx', '7.5');
    c.setAttribute('cy', '15.5');
    c.setAttribute('r', '4.5');
    const p = document.createElementNS(SVG_NS, 'path');
    p.setAttribute('d', 'm11 12 9-9m-4 4 2 2m1-5 2 2');
    svg.append(c, p);
  } else if (type === 'chevLeft') {
    const p = document.createElementNS(SVG_NS, 'path');
    p.setAttribute('d', 'm15 18-6-6 6-6');
    svg.appendChild(p);
  } else if (type === 'chevRight') {
    const p = document.createElementNS(SVG_NS, 'path');
    p.setAttribute('d', 'm9 18 6-6-6-6');
    svg.appendChild(p);
  } else if (type === 'star') {
    const p = document.createElementNS(SVG_NS, 'polygon');
    p.setAttribute('points', '12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2');
    svg.appendChild(p);
  } else if (type === 'trophy') {
    const p1 = document.createElementNS(SVG_NS, 'path');
    p1.setAttribute('d', 'M6 9H4.5a2.5 2.5 0 0 1 0-5H6');
    const p2 = document.createElementNS(SVG_NS, 'path');
    p2.setAttribute('d', 'M18 9h1.5a2.5 2.5 0 0 0 0-5H18');
    const p3 = document.createElementNS(SVG_NS, 'path');
    p3.setAttribute('d', 'M4 22h16');
    const p4 = document.createElementNS(SVG_NS, 'path');
    p4.setAttribute('d', 'M10 14.66V17c0 .55-.47.98-.97 1.21C7.85 18.75 7 20.24 7 22');
    const p5 = document.createElementNS(SVG_NS, 'path');
    p5.setAttribute('d', 'M14 14.66V17c0 .55.47.98.97 1.21C16.15 18.75 17 20.24 17 22');
    const p6 = document.createElementNS(SVG_NS, 'path');
    p6.setAttribute('d', 'M18 2H6v7a6 6 0 0 0 12 0V2Z');
    svg.append(p1, p2, p3, p4, p5, p6);
  }
  return svg;
}

/**
 * Official Sky Sport 2026 transparent logo image (zero surrounding white box/plate).
 * Used both as the crisp foreground logo (fitted proportionally to its container) and
 * as the subtle translucent background watermark on Sky Sport 251–259 standby cards.
 */
export function createSkySportWordmarkSvg({ isWatermark = false, compact = false } = {}) {
  const img = document.createElement('img');
  img.src = './sky-sport-logo.png?v=2026';
  img.decoding = 'async';
  img.draggable = false;
  if (isWatermark) {
    img.alt = '';
    img.setAttribute('aria-hidden', 'true');
    img.className = 'sky-standby-watermark';
  } else {
    img.alt = 'Sky Sport';
    img.className = compact ? 'sky-standby-logo-compact' : 'sky-standby-logo';
  }
  return img;
}

/**
 * Universal transparent dark-logo contrast helper (used across Home, Live TV, EPG, and Sport cards).
 * Inspects opaque pixel luminance on an offscreen canvas so dark monochrome logos on dark backgrounds
 * automatically invert to crisp white or lift brightness — eliminating the need for any white box.
 */
export function applyDarkLogoContrast(img, label = '', bgHex = '#0B1633') {
  if (!img || !isDarkHexColor(bgHex)) return;
  if (label && isKnownDarkCrestTeam(label)) {
    img.classList.add('crest-invert-white');
    return;
  }
  const url = img.src;
  if (!url || !/^https?:\/\//i.test(url)) return;

  const probe = new Image();
  probe.crossOrigin = 'anonymous';
  probe.referrerPolicy = 'no-referrer';
  probe.onload = () => {
    try {
      const size = 24;
      const canvas = document.createElement('canvas');
      canvas.width = size;
      canvas.height = size;
      const ctx = canvas.getContext('2d', { willReadFrequently: true });
      if (!ctx) return;
      ctx.drawImage(probe, 0, 0, size, size);
      const { data } = ctx.getImageData(0, 0, size, size);
      let lumSum = 0;
      let satSum = 0;
      let count = 0;
      for (let i = 0; i < data.length; i += 4) {
        const a = data[i + 3];
        if (a < 90) continue;
        const r = data[i] / 255;
        const g = data[i + 1] / 255;
        const b = data[i + 2] / 255;
        lumSum += 0.2126 * r + 0.7152 * g + 0.0722 * b;
        const maxC = Math.max(r, g, b);
        const minC = Math.min(r, g, b);
        satSum += maxC > 0 ? (maxC - minC) / maxC : 0;
        count++;
      }
      if (count < 8) return;
      const avgLum = lumSum / count;
      const avgSat = satSum / count;
      if (avgLum < 0.24) {
        img.classList.add(avgSat < 0.24 ? 'crest-invert-white' : 'crest-lift-contrast');
      }
    } catch {
      // Cross-origin tainted canvas: keep crisp transparent rendering
    }
  };
  probe.src = url;
}

// ── Home Dashboard Controller ───────────────────────────────────────────────
export class HomeDashboardController {
  constructor(container, callbacks) {
    this.container = container;
    this.cb = callbacks;
    this.heroIndex = 0;
    this.heroSlides = [];
    this.heroTimer = null;
    this.heroHovered = false;
    this.heroMount = null;
    this.favFilter = 'all'; // 'all' | 'live' | 'movies' | 'series'
    this.failedUrls = callbacks.failedImageUrls || new Set();
    this.heroTmdbMap = new Map();
    this._heroTmdbToken = 0;
    this._sportRenderToken = 0;
    this._verifiedApiCardIds = new Set();
  }

  pauseAutoAdvance() {
    if (this.heroTimer) {
      clearInterval(this.heroTimer);
      this.heroTimer = null;
    }
  }

  destroy() {
    this.pauseAutoAdvance();
    this.heroMount = null;
  }

  _startHeroAutoAdvance() {
    this.pauseAutoAdvance();
    if (this.heroSlides.length <= 1) return;
    this.heroTimer = setInterval(() => {
      if (this.heroHovered || document.hidden) return;
      if (this.container.classList.contains('hidden')) return;
      this.heroIndex = (this.heroIndex + 1) % this.heroSlides.length;
      this._updateHeroSlot();
    }, HERO_AUTO_ADVANCE_MS);
  }

  _createImg(url, alt, className, fallbackFn) {
    const img = document.createElement('img');
    img.loading = 'lazy';
    img.decoding = 'async';
    img.referrerPolicy = 'no-referrer';
    img.alt = alt || '';
    if (className) img.className = className;
    img.onerror = () => {
      if (url) this.failedUrls.add(url);
      if (fallbackFn) fallbackFn(img);
    };
    img.src = url;
    return img;
  }

  render({
    catalog,
    favoritesSet,
    watchHistory,
    epgMap,
    sportsState,
    sportsLoading,
    searchQuery,
    activeProfile,
  }) {
    this.pauseAutoAdvance();
    this.heroMount = null;
    this._sportRenderToken += 1;

    const query = String(searchQuery || '').trim();
    if (query) {
      this._renderInlineSearchResults(catalog, query, favoritesSet, epgMap);
      return;
    }

    const vm = buildHomeDashboardState({
      catalog,
      favoritesSet,
      watchHistory,
      epgMap,
      sportsState,
    });

    this.heroSlides = vm.featuredHero;
    if (this.heroIndex >= this.heroSlides.length) this.heroIndex = 0;

    const frag = document.createDocumentFragment();

    // 0. Mobile Segmented Category Bar (<= 680px, mirrors Android HomeSegmentedCategoryBar)
    frag.appendChild(this._buildMobileSegmentedBar());

    // 1. "Cosa c'è in TV oggi"
    if (vm.liveNow.length > 0) {
      frag.appendChild(this._buildLiveNowSection(vm.liveNow, epgMap, favoritesSet));
    }

    // 2. Editorial Hero Showcase Carousel (HomePrimeHeroCarousel)
    if (vm.featuredHero.length > 0) {
      frag.appendChild(this._buildHeroCarouselSection());
    }

    // 3. "Continua a guardare" (only if unfinished watch history exists)
    if (vm.continueWatching.length > 0) {
      frag.appendChild(this._buildContinueWatchingSection(vm.continueWatching));
    }

    // 4. "Sport in onda" (EPG-verified live sporting events + API-Sports artwork, zero dead links)
    frag.appendChild(
      this._buildSportsSection({
        sportEvents: vm.sportEvents,
        allSportChannels: vm.allSportChannels,
        primarySportCategory: vm.primarySportCategory,
        sportsLoading,
      })
    );

    // 5. "I tuoi Preferiti"
    frag.appendChild(
      this._buildFavoritesSection({
        favoriteLive: vm.favoriteLive,
        favoriteMovies: vm.favoriteMovies,
        favoriteSeries: vm.favoriteSeries,
        favoritesSet,
        epgMap,
      })
    );

    // 6. "Suggerimenti e Consigli" + "Consigli di visione"
    if (vm.recommendations.length > 0 || vm.smartTips.length > 0) {
      frag.appendChild(
        this._buildRecommendationsSection({
          recommendations: vm.recommendations,
          smartTips: vm.smartTips,
          favoritesSet,
        })
      );
    }

    // Subtle footer toolbar matching catalog actions (Profile name + Refresh + Sync link)
    if (activeProfile) {
      frag.appendChild(this._buildHomeFooterBar(activeProfile));
    }

    this.container.replaceChildren(frag);
    this._startHeroAutoAdvance();
    this._enrichHeroSlidesWithTmdb();
  }

  _enrichHeroSlidesWithTmdb() {
    if (!Array.isArray(this.heroSlides) || this.heroSlides.length === 0) return;
    const token = ++this._heroTmdbToken;

    this.heroSlides.forEach((slide, idx) => {
      if (!slide || !slide.item) return;

      if (slide.kind === 'movies' || slide.kind === 'series') {
        const mediaType = slide.kind === 'series' ? 'tv' : 'movie';
        const cached = getCachedTmdbForItem(slide.item, mediaType);
        if (cached) {
          this.heroTmdbMap.set(slide.id, cached);
          if (idx === this.heroIndex && this.heroMount) this._updateHeroSlot();
          return;
        }
        enrichMediaItemWithTmdb(slide.item, mediaType).then((details) => {
          if (!details || token !== this._heroTmdbToken) return;
          this.heroTmdbMap.set(slide.id, details);
          const activeSlide = this.heroSlides[this.heroIndex];
          if (activeSlide && activeSlide.id === slide.id && this.heroMount) {
            this._updateHeroSlot();
          }
        });
      } else if (slide.kind === 'live' && slide.title && slide.title !== slide.subtitle) {
        // Live channel with an EPG program title: enrich widescreen program artwork (mirrors Android)
        enrichProgramTitleWithTmdb(slide.title).then((details) => {
          if (!details || token !== this._heroTmdbToken) return;
          this.heroTmdbMap.set(slide.id, details);
          const activeSlide = this.heroSlides[this.heroIndex];
          if (activeSlide && activeSlide.id === slide.id && this.heroMount) {
            this._updateHeroSlot();
          }
        });
      }
    });
  }

  // ── 0. Mobile Segmented Bar ────────────────────────────────────────────────
  _buildMobileSegmentedBar() {
    const bar = document.createElement('div');
    bar.className = 'home-segmented-bar';
    const tabs = [
      { label: 'Film', tab: 'movies' },
      { label: 'Serie TV', tab: 'series' },
      { label: 'TV in diretta', tab: 'live' },
    ];
    tabs.forEach(({ label, tab }) => {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'home-seg-pill';
      btn.textContent = label;
      btn.onclick = () => this.cb.onSwitchTab(tab);
      bar.appendChild(btn);
    });
    return bar;
  }

  // ── Section Header Helper ──────────────────────────────────────────────────
  _buildSectionHeader({ title, subtitle, actionLabel, onAction, extraControls }) {
    const header = document.createElement('div');
    header.className = 'home-section-header';

    const left = document.createElement('div');
    left.className = 'home-section-titles';
    const h2 = document.createElement('h2');
    h2.className = 'home-section-title';
    h2.textContent = title;
    left.appendChild(h2);
    if (subtitle) {
      const sub = document.createElement('div');
      sub.className = 'home-section-subtitle';
      sub.textContent = subtitle;
      left.appendChild(sub);
    }

    const right = document.createElement('div');
    right.className = 'home-section-actions';
    if (Array.isArray(extraControls)) {
      extraControls.forEach((node) => right.appendChild(node));
    }
    if (actionLabel && onAction) {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'home-action-pill';
      btn.textContent = actionLabel;
      btn.onclick = onAction;
      right.appendChild(btn);
    }

    header.append(left, right);
    return header;
  }

  // ── 1. "Cosa c'è in TV oggi" ───────────────────────────────────────────────
  _buildLiveNowSection(liveNow, epgMap, favoritesSet) {
    const section = document.createElement('section');
    section.className = 'home-section';
    section.appendChild(
      this._buildSectionHeader({
        title: "Cosa c'è in TV oggi",
        subtitle: 'Dirette attive dalla tua playlist',
        actionLabel: 'Tutto',
        onAction: () => this.cb.onSwitchTab('live'),
      })
    );

    const shelf = document.createElement('div');
    shelf.className = 'home-shelf';
    liveNow.forEach((ch, idx) => {
      shelf.appendChild(this._buildLiveStageCard(ch, liveNow, idx, epgMap, favoritesSet));
    });
    section.appendChild(shelf);
    return section;
  }

  _buildLiveStageCard(ch, list, idx, epgMap, favoritesSet, compact = false) {
    const card = document.createElement('article');
    card.className = compact ? 'live-stage-card compact' : 'live-stage-card';
    card.onclick = () => this.cb.onPlayItem(ch, list, idx);

    const epg = epgMap ? epgMap.get(ch.id) : null;
    const sky25x = parseSkySport25xChannel(ch);
    const isSkyStandby = Boolean(
      sky25x && (!epg || epg.isLive === false || isNoProgrammingEpgTitle(epg.nowTitle, ch.title))
    );

    const stage = document.createElement('div');
    stage.className = isSkyStandby ? 'live-stage-media is-sky-standby' : 'live-stage-media';

    if (isSkyStandby) {
      const topLine = document.createElement('div');
      topLine.className = 'sport-top-hairline';
      topLine.style.background = NETWORK_THEMES.SKY.topLine;
      stage.appendChild(topLine);

      const favBtn = this._buildFavStar(ch.id, favoritesSet);
      favBtn.classList.add('stage-fav-btn');
      stage.appendChild(favBtn);

      const logoWrap = document.createElement('div');
      logoWrap.className = 'sky-standby-logo-wrap';
      logoWrap.appendChild(createSkySportWordmarkSvg({ isWatermark: false }));
      stage.appendChild(logoWrap);
    } else {
      // Top-left live pill
      const badge = document.createElement('div');
      badge.className = 'live-stage-badge';
      const dot = document.createElement('span');
      dot.className = 'live-dot';
      const label = document.createElement('span');
      label.textContent = epg && epg.timeRange ? epg.timeRange : 'IN DIRETTA';
      badge.append(dot, label);
      stage.appendChild(badge);

      // Top-right favorite star
      const favBtn = this._buildFavStar(ch.id, favoritesSet);
      favBtn.classList.add('stage-fav-btn');
      stage.appendChild(favBtn);

      // Frameless transparent channel logo directly on stage background (auto dark-logo contrast)
      const plate = document.createElement('div');
      plate.className = 'live-logo-plate';
      if (ch.logo && !this.failedUrls.has(ch.logo)) {
        const img = this._createImg(ch.logo, ch.title, 'live-logo-img', () => {
          plate.replaceChildren(this._buildPlateFallback(ch.title));
        });
        applyDarkLogoContrast(img, ch.title, '#241F68');
        plate.appendChild(img);
      } else {
        plate.appendChild(this._buildPlateFallback(ch.title));
      }
      stage.appendChild(plate);

      // Bottom violet→cyan progress bar when EPG progress exists
      if (epg && typeof epg.progress === 'number' && epg.progress > 0) {
        const track = document.createElement('div');
        track.className = 'stage-progress-track';
        const fill = document.createElement('div');
        fill.className = 'stage-progress-fill';
        fill.style.width = `${Math.round(Math.max(4, Math.min(100, epg.progress * 100)))}%`;
        track.appendChild(fill);
        stage.appendChild(track);
      }
    }

    const body = document.createElement('div');
    body.className = 'live-stage-body';
    const title = document.createElement('div');
    title.className = 'live-stage-title';
    title.textContent = isSkyStandby
      ? `Sky Sport ${sky25x.channelNumber}`
      : (epg && epg.nowTitle ? epg.nowTitle : ch.title);

    const sub = document.createElement('div');
    sub.className = 'live-stage-sub';
    sub.textContent = isSkyStandby
      ? 'Nessuna programmazione'
      : epg && epg.nowTitle
        ? `${ch.title}${epg.nextTitle ? ` · Poi: ${epg.nextTitle}` : ''}`
        : ch.category || 'Live TV';
    body.append(title, sub);

    card.append(stage, body);
    return card;
  }

  _buildPlateFallback(title) {
    const wrap = document.createElement('div');
    wrap.className = 'live-plate-fallback';
    wrap.append(createSmallIconSvg('tv'));
    const span = document.createElement('span');
    span.textContent = buildTeamMonogram(title);
    wrap.appendChild(span);
    return wrap;
  }

  // ── 2. Editorial Hero Showcase Carousel (Arrowless Touch Swipe + TV/Keyboard D-Pad) ──
  _buildHeroCarouselSection() {
    const section = document.createElement('section');
    section.className = 'home-section hero-section';

    const mount = document.createElement('div');
    mount.className = 'hero-carousel';
    mount.tabIndex = 0;
    mount.setAttribute('role', 'region');
    mount.setAttribute('aria-label', 'In evidenza');
    mount.addEventListener('mouseenter', () => { this.heroHovered = true; });
    mount.addEventListener('mouseleave', () => { this.heroHovered = false; });
    mount.addEventListener('keydown', (ev) => {
      const total = this.heroSlides.length;
      if (total <= 1) return;
      if (ev.key === 'ArrowRight') {
        ev.preventDefault();
        this._stepHeroSlide(1);
      } else if (ev.key === 'ArrowLeft') {
        ev.preventDefault();
        this._stepHeroSlide(-1);
      } else if (ev.key === 'Enter' || ev.key === ' ') {
        ev.preventDefault();
        const slide = this.heroSlides[this.heroIndex] || this.heroSlides[0];
        this._openHeroSlide(slide);
      }
    });

    this.heroMount = mount;
    this._heroSwipedAt = 0;
    section.appendChild(mount);
    this._updateHeroSlot();
    return section;
  }

  _stepHeroSlide(delta) {
    const total = this.heroSlides.length;
    if (total <= 1) return;
    this.heroIndex = (this.heroIndex + delta + total) % total;
    this._updateHeroSlot();
    this._startHeroAutoAdvance();
  }

  _attachHeroSwipeGestures(card) {
    if (this.heroSlides.length <= 1) return;
    let startX = 0;
    let startY = 0;
    let deltaX = 0;
    let tracking = false;
    let horizontalLocked = false;

    card.addEventListener('touchstart', (ev) => {
      if (!ev.touches || ev.touches.length !== 1) return;
      const t = ev.touches[0];
      startX = t.clientX;
      startY = t.clientY;
      deltaX = 0;
      tracking = true;
      horizontalLocked = false;
      this.heroHovered = true;
      card.style.transition = 'none';
    }, { passive: true });

    card.addEventListener('touchmove', (ev) => {
      if (!tracking || !ev.touches || ev.touches.length !== 1) return;
      const t = ev.touches[0];
      const dx = t.clientX - startX;
      const dy = t.clientY - startY;
      if (!horizontalLocked) {
        if (Math.abs(dy) > Math.abs(dx) && Math.abs(dy) > 10) {
          tracking = false;
          card.style.transition = '';
          card.style.transform = '';
          return;
        }
        if (Math.abs(dx) > 10) horizontalLocked = true;
      }
      if (horizontalLocked) {
        deltaX = dx;
        const damped = Math.max(-110, Math.min(110, dx * 0.48));
        card.style.transform = `translateX(${damped}px)`;
      }
    }, { passive: true });

    const finishSwipe = () => {
      if (!tracking) return;
      tracking = false;
      this.heroHovered = false;
      card.style.transition = 'transform 0.22s ease';
      card.style.transform = '';
      if (horizontalLocked && Math.abs(deltaX) >= 42) {
        this._heroSwipedAt = Date.now();
        this._stepHeroSlide(deltaX < 0 ? 1 : -1);
      }
    };

    card.addEventListener('touchend', finishSwipe, { passive: true });
    card.addEventListener('touchcancel', finishSwipe, { passive: true });
  }

  _updateHeroSlot() {
    if (!this.heroMount || this.heroSlides.length === 0) return;
    const slide = this.heroSlides[this.heroIndex] || this.heroSlides[0];
    const total = this.heroSlides.length;

    const cachedDirect =
      slide.kind === 'movies' || slide.kind === 'series'
        ? getCachedTmdbForItem(slide.item, slide.kind === 'series' ? 'tv' : 'movie')
        : null;
    const tmdb = this.heroTmdbMap.get(slide.id) || cachedDirect || null;

    const resolvedBackdrop =
      (tmdb && tmdb.backdropUrl && !this.failedUrls.has(tmdb.backdropUrl) ? tmdb.backdropUrl : '') ||
      (slide.artworkUrl && !this.failedUrls.has(slide.artworkUrl) ? slide.artworkUrl : '');
    const resolvedLogo =
      tmdb && tmdb.officialLogoUrl && !this.failedUrls.has(tmdb.officialLogoUrl)
        ? tmdb.officialLogoUrl
        : '';
    const resolvedRating =
      (tmdb && tmdb.voteAverage > 0.1 ? tmdb.voteAverage.toFixed(1) : '') || slide.rating || '';
    const resolvedOverview = (tmdb && tmdb.overview) || slide.overview || '';

    const card = document.createElement('div');
    card.className = `hero-card ${slide.kind === 'live' ? 'is-live' : 'is-vod'}`;
    card.onclick = () => {
      if (Date.now() - (this._heroSwipedAt || 0) < 280) return;
      this._openHeroSlide(slide);
    };
    this._attachHeroSwipeGestures(card);

    if (slide.kind === 'live') {
      if (resolvedBackdrop) {
        const bgImg = this._createImg(resolvedBackdrop, slide.title, 'hero-artwork ken-burns', (el) => el.remove());
        card.appendChild(bgImg);
      } else {
        const glow = document.createElement('div');
        glow.className = 'hero-live-glow';
        card.appendChild(glow);
      }

      if (slide.logoUrl && !this.failedUrls.has(slide.logoUrl)) {
        if (!resolvedBackdrop) {
          const ambient = this._createImg(slide.logoUrl, '', 'hero-live-ambient', (el) => el.remove());
          card.appendChild(ambient);
        }

        const plate = document.createElement('div');
        plate.className = 'hero-live-plate';
        const logoImg = this._createImg(slide.logoUrl, slide.subtitle, '', () => plate.remove());
        applyDarkLogoContrast(logoImg, slide.subtitle, '#14113A');
        plate.appendChild(logoImg);
        card.appendChild(plate);
      }
    } else if (resolvedBackdrop) {
      const bgImg = this._createImg(resolvedBackdrop, slide.title, 'hero-artwork ken-burns', (el) => el.remove());
      card.appendChild(bgImg);
    }

    const scrim = document.createElement('div');
    scrim.className = 'hero-scrim';
    card.appendChild(scrim);

    // Top-left status pill ("In diretta" or gold rating)
    if (slide.kind === 'live') {
      const livePill = document.createElement('div');
      livePill.className = 'hero-top-pill is-live';
      const dot = document.createElement('span');
      dot.className = 'live-dot';
      const txt = document.createElement('span');
      txt.textContent = 'In diretta';
      livePill.append(dot, txt);
      card.appendChild(livePill);
    } else if (resolvedRating) {
      const ratePill = document.createElement('div');
      ratePill.className = 'hero-top-pill is-rating';
      ratePill.textContent = `★ ${resolvedRating}`;
      card.appendChild(ratePill);
    }

    // Bottom-left content overlay (uses official TMDB transparent logo when available)
    const content = document.createElement('div');
    content.className = 'hero-content';

    const buildTextHeading = () => {
      const h1 = document.createElement('h3');
      h1.className = 'hero-title';
      h1.textContent = (tmdb && tmdb.title) || slide.title;
      return h1;
    };

    if (resolvedLogo) {
      const logoImg = this._createImg(resolvedLogo, slide.title, 'hero-tmdb-logo', (imgEl) => {
        imgEl.replaceWith(buildTextHeading());
      });
      content.appendChild(logoImg);
    } else {
      content.appendChild(buildTextHeading());
    }

    if (resolvedOverview) {
      const ov = document.createElement('p');
      ov.className = 'hero-overview';
      ov.textContent = resolvedOverview;
      content.appendChild(ov);
    }

    const ctaRow = document.createElement('div');
    ctaRow.className = 'hero-cta-row';
    const playCta = document.createElement('span');
    playCta.className = 'hero-play-pill';
    playCta.append(createSmallIconSvg('play'), document.createTextNode(slide.kind === 'series' ? 'Episodi' : 'Guarda ora'));
    ctaRow.appendChild(playCta);
    content.appendChild(ctaRow);

    if (slide.kind === 'live' && slide.progress > 0) {
      const track = document.createElement('div');
      track.className = 'hero-progress-track';
      const fill = document.createElement('div');
      fill.className = 'stage-progress-fill';
      fill.style.width = `${Math.round(Math.max(4, Math.min(100, slide.progress * 100)))}%`;
      track.appendChild(fill);
      content.appendChild(track);
    }
    card.appendChild(content);

    // Meta strip directly BELOW hero card (white pill + cyan tagline + clean counter without arrows)
    const metaStrip = document.createElement('div');
    metaStrip.className = 'hero-meta-strip';

    const metaLeft = document.createElement('div');
    metaLeft.className = 'hero-meta-left';
    const whitePill = document.createElement('span');
    whitePill.className = 'hero-white-badge';
    whitePill.textContent = slide.badge;
    const tagline = document.createElement('span');
    tagline.className = 'hero-cyan-tagline';
    tagline.textContent = slide.tagline;
    metaLeft.append(whitePill, tagline);

    const metaRight = document.createElement('div');
    metaRight.className = 'hero-meta-right';
    if (total > 1) {
      metaRight.textContent = `${this.heroIndex + 1} / ${total}`;
    }
    metaStrip.append(metaLeft, metaRight);

    // Centered iOS capsule pagination dots
    const dots = document.createElement('div');
    dots.className = 'hero-dots';
    for (let i = 0; i < total; i++) {
      const dotBtn = document.createElement('button');
      dotBtn.type = 'button';
      dotBtn.className = 'hero-dot' + (i === this.heroIndex ? ' active' : '');
      dotBtn.setAttribute('aria-label', `Vai alla slide ${i + 1}`);
      dotBtn.onclick = () => {
        this.heroIndex = i;
        this._updateHeroSlot();
        this._startHeroAutoAdvance();
      };
      dots.appendChild(dotBtn);
    }

    this.heroMount.replaceChildren(card, metaStrip, dots);
  }

  _openHeroSlide(slide) {
    if (!slide || !slide.item) return;
    if (slide.kind === 'series') {
      this.cb.onOpenSeries(slide.item);
    } else if (slide.kind === 'live') {
      this.cb.onPlayLiveChannel(slide.item);
    } else {
      this.cb.onPlayItem(slide.item, [slide.item], 0);
    }
  }

  // ── 3. "Continua a guardare" (ContinueWatchingHistoryCard) ─────────────────
  _buildContinueWatchingSection(entries) {
    const section = document.createElement('section');
    section.className = 'home-section';
    section.appendChild(
      this._buildSectionHeader({
        title: 'Continua a guardare',
        subtitle: 'Riprendi da dove eri rimasto',
      })
    );

    const shelf = document.createElement('div');
    shelf.className = 'home-shelf';

    entries.forEach((entry) => {
      const card = document.createElement('article');
      card.className = 'cw-card';
      card.onclick = () => this.cb.onResumeWatchEntry(entry);

      const artUrl = entry.backdrop || entry.logo || '';
      if (artUrl && !this.failedUrls.has(artUrl)) {
        const img = this._createImg(artUrl, entry.title, 'cw-art', (el) => el.remove());
        card.appendChild(img);
      }

      const scrim = document.createElement('div');
      scrim.className = 'cw-scrim';
      card.appendChild(scrim);

      const topRow = document.createElement('div');
      topRow.className = 'cw-top-row';
      const timePill = document.createElement('span');
      timePill.className = 'cw-time-pill';
      timePill.textContent = formatWatchProgressSummary(entry.positionSec, entry.durationSec);

      const topActions = document.createElement('div');
      topActions.className = 'cw-top-actions';
      const removeBtn = document.createElement('button');
      removeBtn.type = 'button';
      removeBtn.className = 'cw-remove-btn';
      removeBtn.title = 'Rimuovi da Continua a guardare';
      removeBtn.textContent = '✕';
      removeBtn.onclick = (ev) => {
        ev.stopPropagation();
        this.cb.onRemoveWatchEntry(entry.id);
      };
      const playCircle = document.createElement('span');
      playCircle.className = 'cw-play-circle';
      playCircle.appendChild(createSmallIconSvg('play'));
      topActions.append(removeBtn, playCircle);
      topRow.append(timePill, topActions);
      card.appendChild(topRow);

      const bottom = document.createElement('div');
      bottom.className = 'cw-bottom';
      const title = document.createElement('div');
      title.className = 'cw-title';
      title.textContent = entry.title;
      const sub = document.createElement('div');
      sub.className = 'cw-sub';
      sub.textContent = entry.subtitle || entry.category || 'Film';

      const pct = entry.durationSec > 0
        ? Math.max(4, Math.min(98, Math.round((entry.positionSec / entry.durationSec) * 100)))
        : 12;
      const track = document.createElement('div');
      track.className = 'cw-progress-track';
      const fill = document.createElement('div');
      fill.className = 'stage-progress-fill';
      fill.style.width = `${pct}%`;
      track.appendChild(fill);

      bottom.append(title, sub, track);
      card.appendChild(bottom);
      shelf.appendChild(card);
    });

    section.appendChild(shelf);
    return section;
  }

  // ── 4. "Sport in onda" (EPG-verified Live Sporting Events Only, Zero Dead Links) ──
  _buildSportsSection({
    sportEvents,
    allSportChannels,
    primarySportCategory,
    sportsLoading,
  }) {
    const section = document.createElement('section');
    section.className = 'home-section';

    const extraControls = [];
    const refreshBtn = document.createElement('button');
    refreshBtn.type = 'button';
    refreshBtn.className = 'sport-refresh-btn' + (sportsLoading ? ' spinning' : '');
    refreshBtn.title = 'Aggiorna eventi sportivi in diretta';
    refreshBtn.setAttribute('aria-label', 'Aggiorna eventi sportivi in diretta');
    refreshBtn.appendChild(createSmallIconSvg('refresh'));
    refreshBtn.onclick = () => this.cb.onRefreshSports();
    extraControls.push(refreshBtn);

    section.appendChild(
      this._buildSectionHeader({
        title: 'Sport in onda',
        subtitle: '',
        actionLabel: primarySportCategory || allSportChannels.length > 0 ? 'Canali' : '',
        onAction: () => this.cb.onOpenSportCategory(primarySportCategory),
        extraControls,
      })
    );

    if (sportsLoading && sportEvents.length === 0) {
      const loadingRow = document.createElement('div');
      loadingRow.className = 'home-shelf';
      for (let i = 0; i < 4; i++) {
        const sk = document.createElement('div');
        sk.className = 'sport-skeleton-card';
        loadingRow.appendChild(sk);
      }
      section.appendChild(loadingRow);
      return section;
    }

    if (sportEvents.length === 0) {
      section.appendChild(
        this._buildEmptyBanner(
          'Nessun evento sportivo in diretta al momento',
          'Gli eventi appariranno automaticamente non appena saranno in onda nella guida TV della tua playlist.',
          'Apri Live TV',
          () => this.cb.onOpenSportCategory(primarySportCategory)
        )
      );
      return section;
    }

    const shelf = document.createElement('div');
    shelf.className = 'home-shelf';
    const renderToken = this._sportRenderToken;

    sportEvents.forEach((ev) => {
      // Strictly guarantee zero dead links
      if (!ev || !ev.matchedChannel || !ev.matchedChannel.streamUrl) return;
      if (ev.kind === 'sky_standby') {
        shelf.appendChild(this._buildSkySportStandbyCard(ev, allSportChannels));
      } else if (ev.kind === 'event') {
        shelf.appendChild(this._buildSportLiveEventCard(ev, allSportChannels, renderToken));
      } else {
        shelf.appendChild(this._buildSportEventMatchCard(ev, allSportChannels, renderToken));
      }
    });

    section.appendChild(shelf);
    return section;
  }

  /**
   * Sky Sport 251–259 standby card when no programming is airing:
   * Frameless Sky Sport SVG wordmark centered over a transparent Sky Sport SVG watermark background.
   */
  _buildSkySportStandbyCard(ev, allSportChannels) {
    const card = document.createElement('article');
    card.className = 'sport-match-card';
    card.onclick = () => {
      const idx = allSportChannels.findIndex((c) => c.id === ev.matchedChannel.id);
      this.cb.onPlayItem(
        ev.matchedChannel,
        idx >= 0 ? allSportChannels : [ev.matchedChannel],
        idx >= 0 ? idx : 0
      );
    };

    const stage = document.createElement('div');
    stage.className = 'sport-stage sport-sky-standby-stage';

    const topLine = document.createElement('div');
    topLine.className = 'sport-top-hairline';
    topLine.style.background = NETWORK_THEMES.SKY.topLine;
    stage.appendChild(topLine);

    // Frameless official Sky Sport logo centered in foreground (nothing underneath, no white box)
    const logoWrap = document.createElement('div');
    logoWrap.className = 'sky-standby-logo-wrap';
    logoWrap.appendChild(createSkySportWordmarkSvg({ isWatermark: false }));
    stage.appendChild(logoWrap);

    const body = document.createElement('div');
    body.className = 'sport-match-body';
    const title = document.createElement('div');
    title.className = 'sport-match-title';
    title.textContent = `Sky Sport ${ev.channelNumber}`;
    const sub = document.createElement('div');
    sub.className = 'sport-match-sub';
    sub.textContent = 'Nessuna programmazione';
    body.append(title, sub);

    card.append(stage, body);
    return card;
  }

  _buildSportEventMatchCard(ev, allSportChannels, renderToken = this._sportRenderToken) {
    const card = document.createElement('article');
    card.className = 'sport-match-card';
    card.onclick = () => {
      const idx = allSportChannels.findIndex((c) => c.id === ev.matchedChannel.id);
      this.cb.onPlayItem(
        ev.matchedChannel,
        idx >= 0 ? allSportChannels : [ev.matchedChannel],
        idx >= 0 ? idx : 0
      );
    };

    const stage = document.createElement('div');
    stage.className = ev.stageStyle === 'network' ? 'sport-stage sport-network-stage' : 'sport-stage sport-split-stage';

    const compBadges = instantCompetitionBadges(ev.competitionLabel || ev.leagueName, ev.broadcasterHint, ev.sportSlug);
    const networkTheme = ev.stageStyle === 'network' ? (NETWORK_THEMES[ev.broadcasterHint] || NETWORK_THEMES.SKY) : null;
    const isLightStage = Boolean(networkTheme && networkTheme.isLight);
    const leagueLogoUrl = isLightStage
      ? (ev.leagueLogo || compBadges.light || ev.leagueDarkLogo || compBadges.dark || '')
      : (ev.leagueDarkLogo || compBadges.dark || ev.leagueLogo || compBadges.light || '');

    let homeCrestNode = null;
    let awayCrestNode = null;
    let homeBgHex = isLightStage ? '#FFFFFF' : '#0B1633';
    let awayBgHex = isLightStage ? '#FFFFFF' : '#0B1633';
    let centerTileRef = null;
    let networkLeagueSlotRef = null;

    const renderNetworkLeagueBadge = (slot, logoUrl, label) => {
      slot.replaceChildren();
      if (logoUrl && !this.failedUrls.has(logoUrl)) {
        const lPlate = document.createElement('div');
        lPlate.className = 'sport-network-league-plate';
        const lImg = this._createImg(logoUrl, label, 'sport-network-league-img', () => {
          lPlate.textContent = (label || '').slice(0, 14);
        });
        applyDarkLogoContrast(lImg, label, isLightStage ? '#FFFFFF' : '#0B1633');
        lPlate.appendChild(lImg);
        slot.appendChild(lPlate);
      } else if (label) {
        const lText = document.createElement('div');
        lText.className = 'sport-league-text-pill';
        lText.textContent = label;
        slot.appendChild(lText);
      }
    };

    const renderCenterCompetitionTile = (tile, logoUrl, label) => {
      tile.replaceChildren();
      if (logoUrl && !this.failedUrls.has(logoUrl)) {
        tile.classList.remove('is-vs-fallback');
        const lImg = this._createImg(logoUrl, label, 'sport-center-tile-img', () => {
          tile.classList.add('is-vs-fallback');
          tile.textContent = 'VS';
        });
        applyDarkLogoContrast(lImg, label, '#090814');
        tile.appendChild(lImg);
      } else {
        tile.classList.add('is-vs-fallback');
        tile.textContent = 'VS';
      }
    };

    if (ev.stageStyle === 'network') {
      const theme = networkTheme || NETWORK_THEMES.SKY;
      if (isLightStage) stage.classList.add('is-light-stage');
      stage.style.background = theme.bg;
      stage.style.borderColor = theme.border;
      stage.style.setProperty('--beam-primary', theme.beamPrimary);
      stage.style.setProperty('--beam-secondary', theme.beamSecondary);

      const topLine = document.createElement('div');
      topLine.className = 'sport-top-hairline';
      topLine.style.background = theme.topLine;
      stage.appendChild(topLine);

      const beams = document.createElement('div');
      beams.className = 'sport-network-beams';
      stage.appendChild(beams);

      // Left 56%: Home & Away crests side-by-side (auto dark-crest contrast skipped on white Como TV canvas)
      const studioGrid = document.createElement('div');
      studioGrid.className = 'sport-network-grid';

      const crestsCluster = document.createElement('div');
      crestsCluster.className = 'sport-network-crests';
      homeCrestNode = this._buildClubCrestNode(ev.homeTeam, ev.homeLogo, 'md', homeBgHex);
      awayCrestNode = this._buildClubCrestNode(ev.awayTeam, ev.awayLogo, 'md', awayBgHex);
      crestsCluster.append(homeCrestNode, awayCrestNode);

      const leagueCluster = document.createElement('div');
      leagueCluster.className = 'sport-network-league';
      networkLeagueSlotRef = document.createElement('div');
      const preferredNetworkLogo = isLightStage
        ? (ev.leagueLogo || compBadges.light || leagueLogoUrl)
        : (ev.leagueDarkLogo || compBadges.dark || leagueLogoUrl);
      renderNetworkLeagueBadge(networkLeagueSlotRef, preferredNetworkLogo, ev.competitionLabel || ev.leagueName);
      leagueCluster.appendChild(networkLeagueSlotRef);

      const season = document.createElement('div');
      season.className = 'sport-season-label';
      season.textContent = currentSportSeasonLabel();
      leagueCluster.appendChild(season);

      studioGrid.append(crestsCluster, leagueCluster);
      stage.appendChild(studioGrid);
    } else {
      // Split Club-Color Stage (DAZN style: 50/50 left Home color | right Away color)
      const { homeBg, awayBg } = pickContrastingClubColors(ev.homeTeam, ev.awayTeam);
      homeBgHex = homeBg;
      awayBgHex = awayBg;
      const splitBg = document.createElement('div');
      splitBg.className = 'sport-split-bg';
      const leftHalf = document.createElement('div');
      leftHalf.className = 'sport-split-half';
      leftHalf.style.background = `linear-gradient(180deg, ${homeBg} 0%, #090814 135%)`;
      const rightHalf = document.createElement('div');
      rightHalf.className = 'sport-split-half';
      rightHalf.style.background = `linear-gradient(180deg, ${awayBg} 0%, #090814 135%)`;
      splitBg.append(leftHalf, rightHalf);
      stage.appendChild(splitBg);

      const seam = document.createElement('div');
      seam.className = 'sport-split-seam';
      stage.appendChild(seam);

      const row = document.createElement('div');
      row.className = 'sport-split-crests';
      homeCrestNode = this._buildClubCrestNode(ev.homeTeam, ev.homeLogo, 'lg', homeBg);
      awayCrestNode = this._buildClubCrestNode(ev.awayTeam, ev.awayLogo, 'lg', awayBg);
      row.append(homeCrestNode, awayCrestNode);
      stage.appendChild(row);

      // Dead-center rounded-square competition emblem tile on the vertical seam
      centerTileRef = document.createElement('div');
      centerTileRef.className = 'sport-center-tile';
      renderCenterCompetitionTile(centerTileRef, leagueLogoUrl, ev.leagueName);
      stage.appendChild(centerTileRef);
    }

    // ONLY the time in the top-left corner (NO sport name top-right, NO channel logo)
    if (ev.timeDisplay) {
      const timePill = document.createElement('div');
      timePill.className = 'sport-status-pill';
      timePill.textContent = ev.timeDisplay;
      stage.appendChild(timePill);
    }

    // Bottom progress bar when live
    if (ev.progress > 0) {
      const theme = NETWORK_THEMES[ev.broadcasterHint] || NETWORK_THEMES.OTHER;
      const track = document.createElement('div');
      track.className = 'stage-progress-track';
      const fill = document.createElement('div');
      fill.className = 'stage-progress-fill';
      fill.style.background = theme.progress;
      fill.style.width = `${Math.round(Math.max(8, Math.min(100, ev.progress * 100)))}%`;
      track.appendChild(fill);
      stage.appendChild(track);
    }

    // Footer metadata below stage
    const body = document.createElement('div');
    body.className = 'sport-match-body';
    const matchup = document.createElement('div');
    matchup.className = 'sport-match-title';
    matchup.textContent = `${ev.homeTeam} vs ${ev.awayTeam}`;

    const meta = document.createElement('div');
    meta.className = 'sport-match-sub';
    const leagueSpan = document.createElement('span');
    leagueSpan.textContent = ev.leagueName ? `${ev.leagueName} · ` : '';
    const chTag = document.createElement('span');
    chTag.className = 'sport-matched-channel';
    chTag.textContent = ev.matchedChannel.title;
    meta.append(leagueSpan, chTag);

    body.append(matchup, meta);
    card.append(stage, body);

    // On-demand async TheSportsDB + ESPN logo hydration for missing crests or competition badges (including Coppa Italia API verification)
    const needsHome = !ev.homeLogo || this.failedUrls.has(ev.homeLogo);
    const needsAway = !ev.awayLogo || this.failedUrls.has(ev.awayLogo);
    const needsCoppaItaliaVerify = /COPPA ITALIA/i.test(ev.competitionLabel || '') && !this._verifiedApiCardIds.has(ev.id);
    const needsLeague = !leagueLogoUrl || this.failedUrls.has(leagueLogoUrl) || needsCoppaItaliaVerify;
    if (needsHome || needsAway || needsLeague) {
      if (needsCoppaItaliaVerify) this._verifiedApiCardIds.add(ev.id);
      resolveSportCardArtwork({
        ...ev,
        homeLogo: needsHome ? '' : ev.homeLogo,
        awayLogo: needsAway ? '' : ev.awayLogo,
        leagueLogo: (!leagueLogoUrl || this.failedUrls.has(leagueLogoUrl)) ? '' : leagueLogoUrl,
      }).then((art) => {
        if (!art || renderToken !== this._sportRenderToken || !card.isConnected) return;
        if (art.homeLogo && !this.failedUrls.has(art.homeLogo) && (needsHome || art.homeLogo !== ev.homeLogo)) {
          ev.homeLogo = art.homeLogo;
          this._populateClubCrest(homeCrestNode, ev.homeTeam, art.homeLogo, homeBgHex);
        }
        if (art.awayLogo && !this.failedUrls.has(art.awayLogo) && (needsAway || art.awayLogo !== ev.awayLogo)) {
          ev.awayLogo = art.awayLogo;
          this._populateClubCrest(awayCrestNode, ev.awayTeam, art.awayLogo, awayBgHex);
        }
        const resolvedLeague = isLightStage
          ? (art.leagueLogo || art.leagueDarkLogo || '')
          : (art.leagueDarkLogo || art.leagueLogo || '');
        if (art.leagueName && (!ev.competitionLabel || ev.leagueName === ev.matchedChannel.title)) {
          ev.leagueName = art.leagueName;
          ev.competitionLabel = art.leagueName;
          leagueSpan.textContent = `${art.leagueName} · `;
        }
        if (resolvedLeague && !this.failedUrls.has(resolvedLeague) && (needsLeague || resolvedLeague !== leagueLogoUrl)) {
          ev.leagueLogo = art.leagueLogo || resolvedLeague;
          ev.leagueDarkLogo = art.leagueDarkLogo || '';
          if (centerTileRef) {
            renderCenterCompetitionTile(centerTileRef, resolvedLeague, ev.leagueName);
          } else if (networkLeagueSlotRef) {
            renderNetworkLeagueBadge(networkLeagueSlotRef, resolvedLeague, ev.competitionLabel || ev.leagueName);
          }
        }
      }).catch(() => {});
    }

    return card;
  }

  /**
   * Non-match live sporting event card (e.g. Formula 1, MotoGP, Tennis ATP, Golf, Volley, Basket, Cycling)
   * verified live via EPG — shows API-Sports competition emblem & ONLY top-left time (NO channel logo).
   */
  _buildSportLiveEventCard(ev, allSportChannels, renderToken = this._sportRenderToken) {
    const card = document.createElement('article');
    card.className = 'sport-match-card';
    card.onclick = () => {
      const idx = allSportChannels.findIndex((c) => c.id === ev.matchedChannel.id);
      this.cb.onPlayItem(
        ev.matchedChannel,
        idx >= 0 ? allSportChannels : [ev.matchedChannel],
        idx >= 0 ? idx : 0
      );
    };

    const theme = NETWORK_THEMES[ev.broadcasterHint] || NETWORK_THEMES.OTHER;
    const isLightStage = Boolean(theme && theme.isLight);
    const stage = document.createElement('div');
    stage.className = isLightStage
      ? 'sport-stage sport-broadcaster-stage is-light-stage'
      : 'sport-stage sport-broadcaster-stage';
    stage.style.background = theme.bg;
    stage.style.borderColor = theme.border;
    stage.style.setProperty('--beam-primary', theme.beamPrimary);
    stage.style.setProperty('--beam-secondary', theme.beamSecondary);

    const topLine = document.createElement('div');
    topLine.className = 'sport-top-hairline';
    topLine.style.background = theme.topLine;
    stage.appendChild(topLine);

    const beams = document.createElement('div');
    beams.className = 'sport-network-beams';
    stage.appendChild(beams);

    // ONLY the time in the top-left corner (NO sport name, NO channel logo)
    if (ev.timeDisplay) {
      const timePill = document.createElement('div');
      timePill.className = 'sport-status-pill';
      timePill.textContent = ev.timeDisplay;
      stage.appendChild(timePill);
    }

    // Center: API-Sports competition emblem or clean event title (NEVER the channel logo)
    const center = document.createElement('div');
    center.className = 'sport-broadcaster-center';
    const renderEventCenter = (logoUrl) => {
      center.replaceChildren();
      if (logoUrl && !this.failedUrls.has(logoUrl)) {
        const compPlate = document.createElement('div');
        compPlate.className = 'sport-network-league-plate sport-event-comp-plate';
        const cImg = this._createImg(logoUrl, ev.leagueName || ev.title, 'sport-network-league-img', () => {
          compPlate.replaceWith(this._buildSportEventTypoBadge(ev.competitionLabel || ev.title));
        });
        applyDarkLogoContrast(cImg, ev.leagueName || ev.title, isLightStage ? '#FFFFFF' : '#0B1633');
        compPlate.appendChild(cImg);
        center.appendChild(compPlate);
      } else {
        center.appendChild(this._buildSportEventTypoBadge(ev.competitionLabel || ev.title));
      }
    };
    renderEventCenter(ev.leagueLogo);
    stage.appendChild(center);

    if (ev.progress > 0) {
      const track = document.createElement('div');
      track.className = 'stage-progress-track';
      const fill = document.createElement('div');
      fill.className = 'stage-progress-fill';
      fill.style.background = theme.progress;
      fill.style.width = `${Math.round(Math.max(8, Math.min(100, ev.progress * 100)))}%`;
      track.appendChild(fill);
      stage.appendChild(track);
    }

    const body = document.createElement('div');
    body.className = 'sport-match-body';
    const title = document.createElement('div');
    title.className = 'sport-match-title';
    title.textContent = ev.title || ev.leagueName;
    const sub = document.createElement('div');
    sub.className = 'sport-match-sub';
    const compPrefixSpan = document.createElement('span');
    compPrefixSpan.textContent = ev.competitionLabel ? `${ev.competitionLabel} · ` : '';
    const chSpan = document.createElement('span');
    chSpan.className = 'sport-matched-channel';
    chSpan.textContent = ev.matchedChannel.title;
    sub.append(compPrefixSpan, chSpan);
    body.append(title, sub);

    card.append(stage, body);

    // On-demand async competition logo resolution & Coppa Italia API verification for non-team sports
    const needsCoppaVerifyEvent = /COPPA ITALIA/i.test(ev.competitionLabel || '') && !this._verifiedApiCardIds.has(ev.id);
    if (!ev.leagueLogo || this.failedUrls.has(ev.leagueLogo) || needsCoppaVerifyEvent) {
      if (needsCoppaVerifyEvent) this._verifiedApiCardIds.add(ev.id);
      resolveSportCardArtwork({
        ...ev,
        leagueLogo: (!ev.leagueLogo || this.failedUrls.has(ev.leagueLogo)) ? '' : ev.leagueLogo,
      }).then((art) => {
        if (!art || renderToken !== this._sportRenderToken || !card.isConnected) return;
        const resolvedUrl = isLightStage
          ? (art.leagueLogo || art.leagueDarkLogo)
          : (art.leagueDarkLogo || art.leagueLogo);
        if (resolvedUrl && !this.failedUrls.has(resolvedUrl) && resolvedUrl !== ev.leagueLogo) {
          ev.leagueLogo = resolvedUrl;
          renderEventCenter(resolvedUrl);
        }
        if (art.leagueName && !ev.competitionLabel) {
          ev.competitionLabel = art.leagueName;
          compPrefixSpan.textContent = `${art.leagueName} · `;
        }
      }).catch(() => {});
    }

    return card;
  }

  _buildSportEventTypoBadge(label) {
    const el = document.createElement('div');
    el.className = 'sport-event-typo-badge';
    el.textContent = String(label || 'SPORT').slice(0, 26);
    return el;
  }

  /**
   * Automatic dark-logo contrast protection:
   * When rendered on a dark background (e.g. black Juventus crest on dark club/studio background),
   * checks known dark monochrome crests immediately and also probes opaque pixel luminance via
   * a CORS-safe offscreen canvas so dark logos are inverted to crisp white or lifted for visibility.
   */
  _applyAutoDarkCrestContrast(img, teamName, bgHex) {
    applyDarkLogoContrast(img, teamName, bgHex);
  }

  _populateClubCrest(wrap, teamName, logoUrl, bgHex = '#0B1633') {
    if (!wrap) return;
    const attachMonogram = () => {
      wrap.replaceChildren();
      wrap.classList.add('is-monogram');
      const m = document.createElement('span');
      m.textContent = buildTeamMonogram(teamName);
      wrap.appendChild(m);
    };

    wrap.replaceChildren();
    wrap.classList.remove('is-monogram');
    if (logoUrl && !this.failedUrls.has(logoUrl)) {
      const img = this._createImg(logoUrl, teamName, 'sport-crest-img', attachMonogram);
      this._applyAutoDarkCrestContrast(img, teamName, bgHex);
      wrap.appendChild(img);
    } else {
      attachMonogram();
    }
  }

  _buildClubCrestNode(teamName, logoUrl, size = 'lg', bgHex = '#0B1633') {
    const wrap = document.createElement('div');
    wrap.className = `sport-crest sport-crest-${size}`;
    this._populateClubCrest(wrap, teamName, logoUrl, bgHex);
    return wrap;
  }

  // ── 5. "I tuoi Preferiti" ──────────────────────────────────────────────────
  _buildFavoritesSection({ favoriteLive, favoriteMovies, favoriteSeries, favoritesSet, epgMap }) {
    const section = document.createElement('section');
    section.className = 'home-section';

    const totalFav = favoriteLive.length + favoriteMovies.length + favoriteSeries.length;
    section.appendChild(
      this._buildSectionHeader({
        title: 'I tuoi Preferiti',
        subtitle: totalFav > 0 ? `${totalFav} elementi salvati` : 'Accesso rapido a canali, film e serie',
        actionLabel: 'Tutto',
        onAction: () => this.cb.onSwitchTab('favorites'),
      })
    );

    if (totalFav === 0) {
      section.appendChild(
        this._buildEmptyBanner(
          'La tua lista Preferiti è ancora vuota',
          'Tocca ★ su qualsiasi canale, film o serie TV per ritrovarlo subito qui nella Home.',
          'Esplora Canali',
          () => this.cb.onSwitchTab('live')
        )
      );
      return section;
    }

    const typeCount =
      (favoriteLive.length > 0 ? 1 : 0) +
      (favoriteMovies.length > 0 ? 1 : 0) +
      (favoriteSeries.length > 0 ? 1 : 0);

    // Inline filter pills when user has multiple favorited types
    if (typeCount > 1) {
      const chipsRow = document.createElement('div');
      chipsRow.className = 'home-inline-chips';
      const opts = [
        { id: 'all', label: `Tutti (${totalFav})` },
        favoriteLive.length > 0 ? { id: 'live', label: `Canali (${favoriteLive.length})` } : null,
        favoriteMovies.length > 0 ? { id: 'movies', label: `Film (${favoriteMovies.length})` } : null,
        favoriteSeries.length > 0 ? { id: 'series', label: `Serie (${favoriteSeries.length})` } : null,
      ].filter(Boolean);

      if (!opts.some((o) => o.id === this.favFilter)) this.favFilter = 'all';

      opts.forEach((opt) => {
        const chip = document.createElement('button');
        chip.type = 'button';
        chip.className = 'cat-chip' + (this.favFilter === opt.id ? ' active' : '');
        chip.textContent = opt.label;
        chip.onclick = () => {
          this.favFilter = opt.id;
          this.cb.onRerenderHome();
        };
        chipsRow.appendChild(chip);
      });
      section.appendChild(chipsRow);
    } else {
      this.favFilter = 'all';
    }

    const showLive = (this.favFilter === 'all' || this.favFilter === 'live') && favoriteLive.length > 0;
    const favVod = [];
    if (this.favFilter === 'all' || this.favFilter === 'movies') favVod.push(...favoriteMovies);
    if (this.favFilter === 'all' || this.favFilter === 'series') favVod.push(...favoriteSeries);

    if (showLive) {
      const shelf = document.createElement('div');
      shelf.className = 'home-shelf';
      favoriteLive.slice(0, 14).forEach((ch, idx) => {
        shelf.appendChild(this._buildLiveStageCard(ch, favoriteLive, idx, epgMap, favoritesSet, true));
      });
      section.appendChild(shelf);
    }

    if (favVod.length > 0) {
      const shelf = document.createElement('div');
      shelf.className = 'home-shelf';
      if (showLive) shelf.style.marginTop = '14px';
      favVod.slice(0, 16).forEach((item, idx) => {
        shelf.appendChild(
          this._buildHomePosterCard(
            item,
            favVod,
            idx,
            item.kind === 'series' ? 'Serie TV' : 'Film',
            favoritesSet
          )
        );
      });
      section.appendChild(shelf);
    }

    return section;
  }

  // ── 6. "Suggerimenti e Consigli" + "Consigli di visione" ───────────────────
  _buildRecommendationsSection({ recommendations, smartTips, favoritesSet }) {
    const section = document.createElement('section');
    section.className = 'home-section';

    section.appendChild(
      this._buildSectionHeader({
        title: 'Suggerimenti e Consigli',
        subtitle: 'Selezionati in base ai tuoi gusti e al tuo catalogo',
        actionLabel: 'Film',
        onAction: () => this.cb.onSwitchTab('movies'),
      })
    );

    if (recommendations.length > 0) {
      const recItems = recommendations.map((r) => r.item);
      const shelf = document.createElement('div');
      shelf.className = 'home-shelf';
      recommendations.forEach(({ item, reason }, idx) => {
        shelf.appendChild(this._buildHomePosterCard(item, recItems, idx, reason, favoritesSet));
      });
      section.appendChild(shelf);
    }

    if (smartTips.length > 0) {
      const subHead = document.createElement('h3');
      subHead.className = 'home-sub-heading';
      subHead.textContent = 'Consigli di visione';
      section.appendChild(subHead);

      const tipsShelf = document.createElement('div');
      tipsShelf.className = 'home-shelf';
      smartTips.forEach((tip) => {
        const card = document.createElement('article');
        card.className = `smart-tip-card accent-${tip.accent}`;
        card.onclick = () => this._handleTipAction(tip.action);

        const badge = document.createElement('span');
        badge.className = `smart-tip-badge accent-${tip.accent}`;
        badge.textContent = tip.badge;

        const title = document.createElement('div');
        title.className = 'smart-tip-title';
        title.textContent = tip.title;

        const desc = document.createElement('p');
        desc.className = 'smart-tip-desc';
        desc.textContent = tip.description;

        const cta = document.createElement('span');
        cta.className = 'smart-tip-cta';
        cta.textContent = `${tip.cta} →`;

        card.append(badge, title, desc, cta);
        tipsShelf.appendChild(card);
      });
      section.appendChild(tipsShelf);
    }

    return section;
  }

  _handleTipAction(action) {
    if (!action) return;
    if (action.type === 'resume') this.cb.onResumeWatchEntry(action.entry);
    else if (action.type === 'openSport') this.cb.onOpenSportCategory(action.category);
    else if (action.type === 'tab') this.cb.onSwitchTab(action.tab);
  }

  _buildHomePosterCard(item, list, idx, badgeText, favoritesSet) {
    const card = document.createElement('article');
    card.className = 'home-poster-card';
    card.onclick = () => {
      if (item.kind === 'series') this.cb.onOpenSeries(item);
      else this.cb.onPlayItem(item, list, idx);
    };

    const media = document.createElement('div');
    media.className = 'home-poster-media';
    if (item.logo && !this.failedUrls.has(item.logo)) {
      const img = this._createImg(item.logo, item.title, '', () => {
        media.appendChild(this._buildPosterFallback(item.title));
      });
      media.appendChild(img);
    } else {
      media.appendChild(this._buildPosterFallback(item.title));
    }

    if (badgeText) {
      const reason = document.createElement('span');
      reason.className = 'home-poster-reason';
      reason.textContent = badgeText;
      media.appendChild(reason);
    }

    if (item.rating) {
      const rating = document.createElement('span');
      rating.className = 'home-poster-rating';
      rating.textContent = `★ ${item.rating}`;
      media.appendChild(rating);
    }

    const favBtn = this._buildFavStar(item.id, favoritesSet);
    favBtn.classList.add('poster-fav');
    media.appendChild(favBtn);

    const body = document.createElement('div');
    body.className = 'home-poster-body';
    const title = document.createElement('div');
    title.className = 'home-poster-title';
    title.textContent = item.title;
    const sub = document.createElement('div');
    sub.className = 'home-poster-sub';
    sub.textContent = [item.category, item.year].filter(Boolean).join(' · ');
    body.append(title, sub);

    card.append(media, body);
    return card;
  }

  _buildPosterFallback(title) {
    const fb = document.createElement('div');
    fb.className = 'poster-fallback';
    const span = document.createElement('span');
    span.textContent = title;
    fb.appendChild(span);
    return fb;
  }

  _buildFavStar(itemId, favoritesSet) {
    const btn = document.createElement('button');
    btn.type = 'button';
    const active = favoritesSet.has(itemId);
    btn.className = 'fav-btn' + (active ? ' active' : '');
    btn.title = active ? 'Rimuovi dai preferiti' : 'Aggiungi ai preferiti';
    btn.textContent = active ? '★' : '☆';
    btn.onclick = (ev) => {
      ev.stopPropagation();
      this.cb.onToggleFavorite(itemId);
    };
    return btn;
  }

  _buildEmptyBanner(title, desc, btnLabel, onClick) {
    const box = document.createElement('div');
    box.className = 'home-empty-banner';

    const textWrap = document.createElement('div');
    const t = document.createElement('div');
    t.className = 'home-empty-title';
    t.textContent = title;
    const d = document.createElement('div');
    d.className = 'home-empty-desc';
    d.textContent = desc;
    textWrap.append(t, d);

    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'btn btn-cyan';
    btn.textContent = btnLabel;
    btn.onclick = onClick;

    box.append(textWrap, btn);
    return box;
  }

  _buildHomeFooterBar(activeProfile) {
    const bar = document.createElement('div');
    bar.className = 'home-footer-bar';
    const info = document.createElement('span');
    info.textContent = `Playlist attiva: ${activeProfile.name}`;

    const actions = document.createElement('div');
    actions.style.display = 'flex';
    actions.style.gap = '8px';
    actions.style.flexWrap = 'wrap';

    const refBtn = document.createElement('button');
    refBtn.type = 'button';
    refBtn.className = 'btn';
    refBtn.style.padding = '6px 12px';
    refBtn.style.fontSize = '12px';
    refBtn.textContent = 'Aggiorna lista';
    refBtn.onclick = () => this.cb.onRefreshCatalog();

    actions.appendChild(refBtn);

    if (this.cb.canCopySyncLink()) {
      const syncBtn = document.createElement('button');
      syncBtn.type = 'button';
      syncBtn.className = 'btn btn-cyan';
      syncBtn.style.padding = '6px 12px';
      syncBtn.style.fontSize = '12px';
      syncBtn.textContent = 'Copia link sincronizzato';
      syncBtn.onclick = () => this.cb.onCopySyncLink();
      actions.appendChild(syncBtn);
    }

    bar.append(info, actions);
    return bar;
  }

  // ── Home Inline Search Results (when searching from Home tab) ──────────────
  _renderInlineSearchResults(catalog, query, favoritesSet, epgMap) {
    const q = query.toLowerCase();
    const matchFn = (item) => (item._search || `${item.title} ${item.category}`.toLowerCase()).includes(q);

    const matchedLive = (catalog.live || []).filter(matchFn).slice(0, 18);
    const matchedMovies = (catalog.movies || []).filter(matchFn).slice(0, 18);
    const matchedSeries = (catalog.series || []).filter(matchFn).slice(0, 18);
    const total = matchedLive.length + matchedMovies.length + matchedSeries.length;

    const frag = document.createDocumentFragment();

    const banner = document.createElement('div');
    banner.className = 'home-search-header';
    const h = document.createElement('h2');
    h.className = 'home-section-title';
    h.textContent = `Risultati per "${query}"`;
    const c = document.createElement('span');
    c.className = 'home-section-subtitle';
    c.textContent = `${total} corrispondenze trovate`;
    banner.append(h, c);
    frag.appendChild(banner);

    if (total === 0) {
      frag.appendChild(
        this._buildEmptyBanner(
          `Nessun risultato per "${query}"`,
          'Prova con un altro titolo, canale o categoria.',
          'Pulisci ricerca',
          () => this.cb.onClearSearch()
        )
      );
      this.container.replaceChildren(frag);
      return;
    }

    if (matchedLive.length > 0) {
      const sec = document.createElement('section');
      sec.className = 'home-section';
      sec.appendChild(
        this._buildSectionHeader({
          title: 'Live TV',
          subtitle: `${matchedLive.length} canali trovati`,
          actionLabel: 'Vedi in Live TV',
          onAction: () => this.cb.onSwitchTab('live'),
        })
      );
      const shelf = document.createElement('div');
      shelf.className = 'home-shelf';
      matchedLive.forEach((ch, idx) => {
        shelf.appendChild(this._buildLiveStageCard(ch, matchedLive, idx, epgMap, favoritesSet));
      });
      sec.appendChild(shelf);
      frag.appendChild(sec);
    }

    if (matchedMovies.length > 0) {
      const sec = document.createElement('section');
      sec.className = 'home-section';
      sec.appendChild(
        this._buildSectionHeader({
          title: 'Film',
          subtitle: `${matchedMovies.length} film trovati`,
          actionLabel: 'Vedi nei Film',
          onAction: () => this.cb.onSwitchTab('movies'),
        })
      );
      const shelf = document.createElement('div');
      shelf.className = 'home-shelf';
      matchedMovies.forEach((mv, idx) => {
        shelf.appendChild(this._buildHomePosterCard(mv, matchedMovies, idx, 'Film', favoritesSet));
      });
      sec.appendChild(shelf);
      frag.appendChild(sec);
    }

    if (matchedSeries.length > 0) {
      const sec = document.createElement('section');
      sec.className = 'home-section';
      sec.appendChild(
        this._buildSectionHeader({
          title: 'Serie TV',
          subtitle: `${matchedSeries.length} serie trovate`,
          actionLabel: 'Vedi nelle Serie TV',
          onAction: () => this.cb.onSwitchTab('series'),
        })
      );
      const shelf = document.createElement('div');
      shelf.className = 'home-shelf';
      matchedSeries.forEach((sr, idx) => {
        shelf.appendChild(this._buildHomePosterCard(sr, matchedSeries, idx, 'Serie TV', favoritesSet));
      });
      sec.appendChild(shelf);
      frag.appendChild(sec);
    }

    this.container.replaceChildren(frag);
  }
}
