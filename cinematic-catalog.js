/**
 * Aether Web — Cinematic Catalog Controller for Film (VOD) & Serie TV
 * Mirrors Android's VodTab.kt, SeriesTab.kt, CinematicCatalogComponents.kt,
 * and CatalogSortFilterControls.kt:
 *  - CinematicCatalogTopBar (Title + count | Segmented glass capsule: Tutto / Preferiti / Categorie | Sort & Filter popover + View toggle)
 *  - ActiveCatalogFilterBar (Azzera filtri + active cyan pills)
 *  - Full-bleed Cinematic Hero Stage (updates live on hover/focus with directional scrims, metadata pills, synopsis, and framed poster)
 *  - Horizontal category shelves ("Continua a guardare", "La mia lista", category shelves) + instant filtered Grid/Shelf view
 */

import { formatWatchProgressSummary } from './home-dashboard.js';
import { getCachedTmdbForItem, enrichMediaItemWithTmdb } from './tmdb-api.js';

const SVG_NS = 'http://www.w3.org/2000/svg';
const INITIAL_SHELVES_BATCH = 10;
const ITEMS_PER_SHELF = 24;
const FILTERED_PAGE_SIZE = 60;

export const MEDIA_SORT_OPTIONS = [
  { id: 'TITLE_ASC', label: 'Nome (A → Z)', shortLabel: 'A → Z' },
  { id: 'TITLE_DESC', label: 'Nome (Z → A)', shortLabel: 'Z → A' },
  { id: 'RECENTLY_ADDED', label: 'Ultime aggiunte', shortLabel: 'Ultime aggiunte' },
  { id: 'RELEASE_YEAR_DESC', label: 'Data uscita (Più recenti)', shortLabel: 'Più recenti' },
  { id: 'RELEASE_YEAR_ASC', label: 'Data uscita (Meno recenti)', shortLabel: 'Meno recenti' },
  { id: 'RATING_DESC', label: 'Valutazione (Più votati)', shortLabel: 'Più votati' },
];

export const MEDIA_YEAR_OPTIONS = [
  { id: 'ALL', label: 'Tutti', min: 0, max: 9999 },
  { id: 'FROM_2025', label: '2025+', min: 2025, max: 9999 },
  { id: 'FROM_2024', label: '2024+', min: 2024, max: 9999 },
  { id: 'FROM_2020', label: 'Dal 2020', min: 2020, max: 9999 },
  { id: 'CLASSIC', label: 'Prima 2020', min: 1, max: 2019 },
];

export const MEDIA_RATING_OPTIONS = [
  { id: 'ALL', label: 'Tutti', min: 0 },
  { id: 'SEVEN_PLUS', label: '★ 7+', min: 7.0 },
  { id: 'EIGHT_PLUS', label: '★ 8+', min: 8.0 },
];

function parseItemYear(item) {
  if (!item) return 0;
  if (item.year) {
    const n = parseInt(String(item.year).slice(0, 4), 10);
    if (n >= 1900 && n <= 2035) return n;
  }
  const m = String(item.title || '').match(/\b(19\d{2}|20[0-3]\d)\b/);
  return m ? parseInt(m[1], 10) : 0;
}

function parseItemRating(item) {
  if (!item || !item.rating) return 0;
  const n = parseFloat(String(item.rating).replace(',', '.'));
  return Number.isFinite(n) ? n : 0;
}

function createIcon(type) {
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
  } else if (type === 'tune') {
    const p1 = document.createElementNS(SVG_NS, 'line');
    p1.setAttribute('x1', '4'); p1.setAttribute('y1', '6'); p1.setAttribute('x2', '20'); p1.setAttribute('y2', '6');
    const p2 = document.createElementNS(SVG_NS, 'line');
    p2.setAttribute('x1', '7'); p2.setAttribute('y1', '12'); p2.setAttribute('x2', '17'); p2.setAttribute('y2', '12');
    const p3 = document.createElementNS(SVG_NS, 'line');
    p3.setAttribute('x1', '10'); p3.setAttribute('y1', '18'); p3.setAttribute('x2', '14'); p3.setAttribute('y2', '18');
    svg.append(p1, p2, p3);
  } else if (type === 'grid') {
    [[3, 3], [14, 3], [3, 14], [14, 14]].forEach(([x, y]) => {
      const r = document.createElementNS(SVG_NS, 'rect');
      r.setAttribute('x', String(x)); r.setAttribute('y', String(y));
      r.setAttribute('width', '7'); r.setAttribute('height', '7'); r.setAttribute('rx', '1.5');
      svg.appendChild(r);
    });
  } else if (type === 'shelves') {
    [4, 11, 18].forEach((y) => {
      const l = document.createElementNS(SVG_NS, 'line');
      l.setAttribute('x1', '3'); l.setAttribute('y1', String(y)); l.setAttribute('x2', '21'); l.setAttribute('y2', String(y));
      svg.appendChild(l);
    });
  } else if (type === 'film') {
    const r = document.createElementNS(SVG_NS, 'rect');
    r.setAttribute('x', '3'); r.setAttribute('y', '4'); r.setAttribute('width', '18'); r.setAttribute('height', '16'); r.setAttribute('rx', '2.5');
    const l = document.createElementNS(SVG_NS, 'path');
    l.setAttribute('d', 'M7 4v16M17 4v16M3 9h4M3 15h4M17 9h4M17 15h4');
    svg.append(r, l);
  }
  return svg;
}

export class CinematicCatalogController {
  constructor(container, callbacks) {
    this.container = container;
    this.cb = callbacks;
    this.failedUrls = callbacks.failedImageUrls || new Set();

    // Independent filter state per mode ('movies' | 'series')
    this.tabStates = {
      movies: this._defaultTabState(),
      series: this._defaultTabState(),
    };

    this.activePopover = null; // null | 'filter' | 'categories'
    this.heroMount = null;
    this.lastProps = null;
    this._outsideClickHandler = (ev) => {
      if (!this.activePopover) return;
      if (this.container && !ev.target.closest('.cinematic-popover-anchor')) {
        this.activePopover = null;
        this._rerenderPopoversOnly();
      }
    };
    document.addEventListener('click', this._outsideClickHandler);
  }

  _defaultTabState() {
    return {
      category: 'Tutti',
      favoritesOnly: false,
      sortOrder: 'TITLE_ASC',
      yearFilter: 'ALL',
      ratingFilter: 'ALL',
      viewMode: 'shelves', // 'shelves' | 'grid'
      highlightedId: null,
      visibleShelves: INITIAL_SHELVES_BATCH,
      visibleFilteredCount: FILTERED_PAGE_SIZE,
      catSearch: '',
    };
  }

  resetForNewCatalog() {
    this.tabStates.movies = this._defaultTabState();
    this.tabStates.series = this._defaultTabState();
    this.activePopover = null;
  }

  _hasActiveSortOrFilter(st) {
    return st.sortOrder !== 'TITLE_ASC' || st.yearFilter !== 'ALL' || st.ratingFilter !== 'ALL';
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

  _applyFiltersAndSort(items, st, favoritesSet, searchQuery) {
    const q = String(searchQuery || '').trim().toLowerCase();
    const yearOpt = MEDIA_YEAR_OPTIONS.find((y) => y.id === st.yearFilter) || MEDIA_YEAR_OPTIONS[0];
    const rateOpt = MEDIA_RATING_OPTIONS.find((r) => r.id === st.ratingFilter) || MEDIA_RATING_OPTIONS[0];

    const out = [];
    for (let i = 0; i < items.length; i++) {
      const it = items[i];
      if (st.favoritesOnly && !favoritesSet.has(it.id)) continue;
      if (!st.favoritesOnly && st.category !== 'Tutti' && it.category !== st.category) continue;
      if (q) {
        const key = it._search || `${it.title} ${it.category}`.toLowerCase();
        if (!key.includes(q)) continue;
      }
      if (yearOpt.id !== 'ALL') {
        const y = parseItemYear(it);
        if (!y || y < yearOpt.min || y > yearOpt.max) continue;
      }
      if (rateOpt.id !== 'ALL') {
        const r = parseItemRating(it);
        if (r < rateOpt.min) continue;
      }
      out.push(it);
    }

    if (st.sortOrder !== 'TITLE_ASC' || this._hasActiveSortOrFilter(st)) {
      if (st.sortOrder === 'TITLE_ASC') {
        out.sort((a, b) => a.title.localeCompare(b.title, 'it', { sensitivity: 'base' }));
      } else if (st.sortOrder === 'TITLE_DESC') {
        out.sort((a, b) => b.title.localeCompare(a.title, 'it', { sensitivity: 'base' }));
      } else if (st.sortOrder === 'RECENTLY_ADDED') {
        out.sort((a, b) => (Number(b.added) || 0) - (Number(a.added) || 0));
      } else if (st.sortOrder === 'RELEASE_YEAR_DESC') {
        out.sort((a, b) => parseItemYear(b) - parseItemYear(a));
      } else if (st.sortOrder === 'RELEASE_YEAR_ASC') {
        out.sort((a, b) => {
          const ya = parseItemYear(a) || 9999;
          const yb = parseItemYear(b) || 9999;
          return ya - yb;
        });
      } else if (st.sortOrder === 'RATING_DESC') {
        out.sort((a, b) => parseItemRating(b) - parseItemRating(a));
      }
    }
    return out;
  }

  render(props) {
    this.lastProps = props;
    const {
      mode, // 'movies' | 'series'
      items,
      categories,
      favoritesSet,
      watchHistory,
      searchQuery,
      activeProfile,
    } = props;

    const st = this.tabStates[mode] || this._defaultTabState();
    const filtered = this._applyFiltersAndSort(items, st, favoritesSet, searchQuery);
    const favoriteItems = items.filter((it) => favoritesSet.has(it.id));

    // Recent unfinished watch entries matching this mode
    const recentEntries = (Array.isArray(watchHistory) ? watchHistory : []).filter((entry) => {
      if (!entry || !entry.streamUrl) return false;
      const pos = Number(entry.positionSec) || 0;
      const dur = Number(entry.durationSec) || 0;
      if (pos < 1 || (dur > 0 && pos / dur >= 0.96)) return false;
      if (mode === 'series') return Boolean(entry.isEpisode || entry.seriesId);
      return !entry.isEpisode && !entry.seriesId;
    });

    // Resolve highlighted hero item
    let highlighted =
      filtered.find((it) => it.id === st.highlightedId) ||
      favoriteItems.find((it) => it.id === st.highlightedId) ||
      filtered[0] ||
      favoriteItems[0] ||
      null;
    if (highlighted) st.highlightedId = highlighted.id;

    const isFilteredSingleView =
      st.favoritesOnly ||
      st.category !== 'Tutti' ||
      Boolean(String(searchQuery || '').trim()) ||
      this._hasActiveSortOrFilter(st) ||
      st.viewMode === 'grid';

    const frag = document.createDocumentFragment();

    // 1. CinematicCatalogTopBar (Title + count | Segmented glass capsule | Sort/Filter + View mode)
    frag.appendChild(
      this._buildTopBar({
        mode,
        st,
        totalCount: filtered.length,
        categories,
        totalBaseCount: items.length,
      })
    );

    // 2. ActiveCatalogFilterBar (only when sort/year/rating active)
    if (this._hasActiveSortOrFilter(st)) {
      frag.appendChild(this._buildActiveFilterBar(mode, st, filtered.length));
    }

    // 3. Empty state
    if (filtered.length === 0) {
      frag.appendChild(this._buildEmptyState(mode, st, searchQuery));
      this.container.replaceChildren(frag);
      this.heroMount = null;
      return;
    }

    // 4. Full-bleed Cinematic Hero Stage (hidden while actively searching so results appear immediately)
    if (!String(searchQuery || '').trim() && highlighted) {
      const heroWrap = document.createElement('div');
      heroWrap.className = 'cinematic-hero-mount';
      this.heroMount = heroWrap;
      this._renderHeroInto(heroWrap, highlighted, mode, activeProfile, favoritesSet);
      this._prefetchTopTmdb(filtered.slice(0, 6), mode);
      frag.appendChild(heroWrap);
    } else {
      this.heroMount = null;
    }

    // 5. Shelves (default Android mode) OR Filtered Cinematic Poster Grid
    if (!isFilteredSingleView) {
      frag.appendChild(
        this._buildShelvesView({
          mode,
          st,
          items: filtered,
          favoriteItems,
          recentEntries,
          favoritesSet,
          activeProfile,
        })
      );
    } else {
      frag.appendChild(
        this._buildFilteredGridView({
          mode,
          st,
          filtered,
          searchQuery,
          favoritesSet,
          activeProfile,
        })
      );
    }

    this.container.replaceChildren(frag);
  }

  _rerender() {
    if (this.lastProps) this.render(this.lastProps);
  }

  _rerenderPopoversOnly() {
    this._rerender();
  }

  // ── 1. CinematicCatalogTopBar ──────────────────────────────────────────────
  _buildTopBar({ mode, st, totalCount, categories, totalBaseCount }) {
    const bar = document.createElement('div');
    bar.className = 'cinematic-topbar';

    // Left: Section Title + Count
    const titleGroup = document.createElement('div');
    titleGroup.className = 'cinematic-title-group';
    const h1 = document.createElement('h1');
    h1.className = 'cinematic-title';
    h1.textContent = mode === 'series' ? 'Serie TV' : 'Film';
    const count = document.createElement('span');
    count.className = 'cinematic-count';
    count.textContent = totalCount.toLocaleString('it-IT');
    titleGroup.append(h1, count);

    // Center: Midnight-Indigo Glass Segmented Capsule ("Tutto" | "Preferiti" | "Categorie")
    const isAllActive = !st.favoritesOnly && st.category === 'Tutti';
    const isCatActive = !st.favoritesOnly && st.category !== 'Tutti';

    const capsuleWrap = document.createElement('div');
    capsuleWrap.className = 'cinematic-popover-anchor';

    const capsule = document.createElement('div');
    capsule.className = 'cinematic-segmented';

    const btnAll = document.createElement('button');
    btnAll.type = 'button';
    btnAll.className = 'cinematic-seg-btn' + (isAllActive ? ' active' : '');
    btnAll.textContent = 'Tutto';
    btnAll.onclick = () => {
      st.favoritesOnly = false;
      st.category = 'Tutti';
      st.visibleShelves = INITIAL_SHELVES_BATCH;
      this.activePopover = null;
      this._rerender();
    };

    const btnFav = document.createElement('button');
    btnFav.type = 'button';
    btnFav.className = 'cinematic-seg-btn' + (st.favoritesOnly ? ' active' : '');
    btnFav.textContent = 'Preferiti';
    btnFav.onclick = () => {
      st.favoritesOnly = true;
      st.visibleFilteredCount = FILTERED_PAGE_SIZE;
      this.activePopover = null;
      this._rerender();
    };

    const btnCat = document.createElement('button');
    btnCat.type = 'button';
    btnCat.className = 'cinematic-seg-btn' + (isCatActive || this.activePopover === 'categories' ? ' active' : '');
    btnCat.textContent = isCatActive
      ? st.category.length > 18
        ? st.category.slice(0, 17) + '…'
        : st.category
      : 'Categorie';
    btnCat.onclick = (ev) => {
      ev.stopPropagation();
      this.activePopover = this.activePopover === 'categories' ? null : 'categories';
      this._rerender();
    };

    capsule.append(btnAll, btnFav, btnCat);
    capsuleWrap.appendChild(capsule);

    if (this.activePopover === 'categories') {
      capsuleWrap.appendChild(this._buildCategoriesPopover(st, categories, totalBaseCount));
    }

    // Right: Sort & Filter Popover + View Mode toggle + Refresh
    const actions = document.createElement('div');
    actions.className = 'cinematic-actions';

    const filterAnchor = document.createElement('div');
    filterAnchor.className = 'cinematic-popover-anchor';

    const hasActive = this._hasActiveSortOrFilter(st);
    const filterBtn = document.createElement('button');
    filterBtn.type = 'button';
    filterBtn.className = 'cinematic-glass-btn' + (hasActive || this.activePopover === 'filter' ? ' active' : '');
    filterBtn.title = 'Ordina e Filtra';
    filterBtn.append(createIcon('tune'), document.createTextNode('Ordina e Filtra'));
    if (hasActive) {
      const dot = document.createElement('span');
      dot.className = 'cinematic-active-dot';
      filterBtn.appendChild(dot);
    }
    filterBtn.onclick = (ev) => {
      ev.stopPropagation();
      this.activePopover = this.activePopover === 'filter' ? null : 'filter';
      this._rerender();
    };
    filterAnchor.appendChild(filterBtn);

    if (this.activePopover === 'filter') {
      filterAnchor.appendChild(this._buildSortFilterPopover(st));
    }

    // Shelves / Grid view switcher
    const viewBtn = document.createElement('button');
    viewBtn.type = 'button';
    viewBtn.className = 'cinematic-glass-btn icon-only';
    viewBtn.title = st.viewMode === 'shelves' ? 'Passa a vista Griglia' : 'Passa a vista Scaffali Android';
    viewBtn.appendChild(createIcon(st.viewMode === 'shelves' ? 'grid' : 'shelves'));
    viewBtn.onclick = () => {
      st.viewMode = st.viewMode === 'shelves' ? 'grid' : 'shelves';
      st.visibleFilteredCount = FILTERED_PAGE_SIZE;
      this.activePopover = null;
      this._rerender();
    };

    actions.append(filterAnchor, viewBtn);
    bar.append(titleGroup, capsuleWrap, actions);
    return bar;
  }

  _buildCategoriesPopover(st, categories, totalBaseCount) {
    const pop = document.createElement('div');
    pop.className = 'cinematic-popover categories-popover';
    pop.onclick = (ev) => ev.stopPropagation();

    const head = document.createElement('div');
    head.className = 'cinematic-pop-head';
    const title = document.createElement('span');
    title.className = 'cinematic-pop-title';
    title.textContent = 'Categorie';
    const closeBtn = document.createElement('button');
    closeBtn.type = 'button';
    closeBtn.className = 'cinematic-pop-pill';
    closeBtn.textContent = '✕ Chiudi';
    closeBtn.onclick = () => {
      this.activePopover = null;
      this._rerender();
    };
    head.append(title, closeBtn);

    const search = document.createElement('input');
    search.type = 'search';
    search.className = 'cinematic-cat-search';
    search.placeholder = 'Filtra categorie...';
    search.value = st.catSearch || '';

    const list = document.createElement('div');
    list.className = 'cinematic-cat-list';

    const renderList = () => {
      const q = (st.catSearch || '').trim().toLowerCase();
      const frag = document.createDocumentFragment();

      const addRow = (name, count) => {
        const row = document.createElement('button');
        row.type = 'button';
        const active = !st.favoritesOnly && st.category === name;
        row.className = 'cinematic-cat-row' + (active ? ' active' : '');
        const n = document.createElement('span');
        n.className = 'cinematic-cat-name';
        n.textContent = name;
        const c = document.createElement('span');
        c.className = 'cinematic-cat-count';
        c.textContent = count.toLocaleString('it-IT');
        row.append(n, c);
        row.onclick = () => {
          st.favoritesOnly = false;
          st.category = name;
          st.visibleFilteredCount = FILTERED_PAGE_SIZE;
          this.activePopover = null;
          this._rerender();
        };
        frag.appendChild(row);
      };

      if (!q || 'tutti'.includes(q)) {
        addRow('Tutti', totalBaseCount);
      }
      for (let i = 0; i < categories.length; i++) {
        const entry = categories[i];
        if (!q || entry.name.toLowerCase().includes(q)) {
          addRow(entry.name, entry.count);
        }
      }
      list.replaceChildren(frag);
    };

    search.addEventListener('input', () => {
      st.catSearch = search.value;
      renderList();
    });
    renderList();

    pop.append(head, search, list);
    return pop;
  }

  _buildSortFilterPopover(st) {
    const pop = document.createElement('div');
    pop.className = 'cinematic-popover filter-popover';
    pop.onclick = (ev) => ev.stopPropagation();

    const head = document.createElement('div');
    head.className = 'cinematic-pop-head';
    const title = document.createElement('span');
    title.className = 'cinematic-pop-title';
    title.textContent = 'Ordina e Filtra';

    const headActions = document.createElement('div');
    headActions.style.display = 'flex';
    headActions.style.gap = '6px';
    if (this._hasActiveSortOrFilter(st)) {
      const resetBtn = document.createElement('button');
      resetBtn.type = 'button';
      resetBtn.className = 'cinematic-pop-pill';
      resetBtn.textContent = '↺ Ripristina';
      resetBtn.onclick = () => {
        st.sortOrder = 'TITLE_ASC';
        st.yearFilter = 'ALL';
        st.ratingFilter = 'ALL';
        this.activePopover = null;
        this._rerender();
      };
      headActions.appendChild(resetBtn);
    }
    const closeBtn = document.createElement('button');
    closeBtn.type = 'button';
    closeBtn.className = 'cinematic-pop-pill';
    closeBtn.textContent = '✕';
    closeBtn.onclick = () => {
      this.activePopover = null;
      this._rerender();
    };
    headActions.appendChild(closeBtn);
    head.append(title, headActions);

    const sortLabel = document.createElement('div');
    sortLabel.className = 'cinematic-pop-section-label';
    sortLabel.textContent = 'ORDINE DI VISUALIZZAZIONE';

    const sortList = document.createElement('div');
    sortList.className = 'cinematic-sort-list';
    MEDIA_SORT_OPTIONS.forEach((opt) => {
      const row = document.createElement('button');
      row.type = 'button';
      const selected = st.sortOrder === opt.id;
      row.className = 'cinematic-sort-row' + (selected ? ' active' : '');
      const txt = document.createElement('span');
      txt.textContent = opt.label;
      row.appendChild(txt);
      if (selected) {
        const chk = document.createElement('span');
        chk.textContent = '✓';
        chk.style.color = 'var(--cyan)';
        row.appendChild(chk);
      }
      row.onclick = () => {
        st.sortOrder = opt.id;
        st.visibleFilteredCount = FILTERED_PAGE_SIZE;
        this._rerender();
      };
      sortList.appendChild(row);
    });

    const yearLabel = document.createElement('div');
    yearLabel.className = 'cinematic-pop-section-label';
    yearLabel.textContent = 'ANNO DI USCITA';

    const yearChips = document.createElement('div');
    yearChips.className = 'cinematic-pop-chips';
    MEDIA_YEAR_OPTIONS.forEach((opt) => {
      const chip = document.createElement('button');
      chip.type = 'button';
      chip.className = 'cat-chip' + (st.yearFilter === opt.id ? ' active' : '');
      chip.textContent = opt.label;
      chip.onclick = () => {
        st.yearFilter = opt.id;
        st.visibleFilteredCount = FILTERED_PAGE_SIZE;
        this._rerender();
      };
      yearChips.appendChild(chip);
    });

    const rateLabel = document.createElement('div');
    rateLabel.className = 'cinematic-pop-section-label';
    rateLabel.textContent = 'VALUTAZIONE MINIMA';

    const rateChips = document.createElement('div');
    rateChips.className = 'cinematic-pop-chips';
    MEDIA_RATING_OPTIONS.forEach((opt) => {
      const chip = document.createElement('button');
      chip.type = 'button';
      chip.className = 'cat-chip' + (st.ratingFilter === opt.id ? ' active' : '');
      chip.textContent = opt.label;
      chip.onclick = () => {
        st.ratingFilter = opt.id;
        st.visibleFilteredCount = FILTERED_PAGE_SIZE;
        this._rerender();
      };
      rateChips.appendChild(chip);
    });

    pop.append(head, sortLabel, sortList, yearLabel, yearChips, rateLabel, rateChips);
    return pop;
  }

  // ── 2. ActiveCatalogFilterBar ──────────────────────────────────────────────
  _buildActiveFilterBar(mode, st, matchingCount) {
    const bar = document.createElement('div');
    bar.className = 'cinematic-active-filter-bar';

    const resetBtn = document.createElement('button');
    resetBtn.type = 'button';
    resetBtn.className = 'cinematic-reset-btn';
    resetBtn.textContent = '✕ Azzera filtri';
    resetBtn.onclick = () => {
      st.sortOrder = 'TITLE_ASC';
      st.yearFilter = 'ALL';
      st.ratingFilter = 'ALL';
      this._rerender();
    };
    bar.appendChild(resetBtn);

    if (st.sortOrder !== 'TITLE_ASC') {
      const opt = MEDIA_SORT_OPTIONS.find((o) => o.id === st.sortOrder);
      bar.appendChild(this._buildActiveTag(`Ordine: ${opt ? opt.shortLabel : st.sortOrder}`));
    }
    if (st.yearFilter !== 'ALL') {
      const opt = MEDIA_YEAR_OPTIONS.find((o) => o.id === st.yearFilter);
      bar.appendChild(this._buildActiveTag(`Anno: ${opt ? opt.label : st.yearFilter}`));
    }
    if (st.ratingFilter !== 'ALL') {
      const opt = MEDIA_RATING_OPTIONS.find((o) => o.id === st.ratingFilter);
      bar.appendChild(this._buildActiveTag(`Voto: ${opt ? opt.label : st.ratingFilter}`));
    }

    const cnt = document.createElement('span');
    cnt.className = 'cinematic-filter-count';
    cnt.textContent = `${matchingCount.toLocaleString('it-IT')} ${mode === 'series' ? 'serie' : 'film'}`;
    bar.appendChild(cnt);

    return bar;
  }

  _buildActiveTag(text) {
    const tag = document.createElement('span');
    tag.className = 'cinematic-active-tag';
    tag.textContent = text;
    return tag;
  }

  _prefetchTopTmdb(items, mode) {
    const mediaType = mode === 'series' ? 'tv' : 'movie';
    for (let i = 0; i < items.length; i++) {
      const it = items[i];
      if (!it || getCachedTmdbForItem(it, mediaType)) continue;
      enrichMediaItemWithTmdb(it, mediaType).catch(() => {});
    }
  }

  // ── 3. Full-Bleed Cinematic Hero Stage (with TMDB Official Logo & Widescreen Wallpaper) ─
  _renderHeroInto(mount, item, mode, activeProfile, favoritesSet) {
    const mediaType = mode === 'series' ? 'tv' : 'movie';
    const tmdb = getCachedTmdbForItem(item, mediaType);

    if (!tmdb) {
      const requestedId = item.id;
      enrichMediaItemWithTmdb(item, mediaType).then((resolved) => {
        if (!resolved || !this.heroMount || mount !== this.heroMount) return;
        const st = this.tabStates[mode];
        if (!st || st.highlightedId !== requestedId) return;
        this._renderHeroInto(mount, item, mode, activeProfile, favoritesSet);
      });
    }

    const stage = document.createElement('section');
    stage.className = 'cinematic-hero-stage';

    const tmdbBackdrop = tmdb && tmdb.backdropUrl && !this.failedUrls.has(tmdb.backdropUrl) ? tmdb.backdropUrl : '';
    const itemBackdrop = item.backdrop && !this.failedUrls.has(item.backdrop) ? item.backdrop : '';
    const tmdbPoster = tmdb && tmdb.posterUrl && !this.failedUrls.has(tmdb.posterUrl) ? tmdb.posterUrl : '';
    const itemPoster = item.logo && !this.failedUrls.has(item.logo) ? item.logo : '';
    const bestWidescreenBackdrop = tmdbBackdrop || itemBackdrop;
    const bestPoster = itemPoster || tmdbPoster;
    const bgUrl = bestWidescreenBackdrop || bestPoster;

    if (bgUrl) {
      const bg = this._createImg(
        bgUrl,
        item.title,
        bestWidescreenBackdrop ? 'cinematic-hero-bg is-tmdb-wallpaper' : 'cinematic-hero-bg is-poster-ambient',
        (img) => img.remove()
      );
      stage.appendChild(bg);
    }

    const scrim = document.createElement('div');
    scrim.className = 'cinematic-hero-scrim';
    stage.appendChild(scrim);

    const inner = document.createElement('div');
    inner.className = 'cinematic-hero-inner';

    // Left metadata column
    const meta = document.createElement('div');
    meta.className = 'cinematic-hero-meta';

    const sourceLine = document.createElement('div');
    sourceLine.className = 'cinematic-hero-source';
    sourceLine.textContent = `${(activeProfile && activeProfile.name) || 'Aether'} · ${item.category || (mode === 'series' ? 'Serie TV' : 'Film')}`;
    meta.appendChild(sourceLine);

    // Official transparent TMDB title logo with crisp Archivo title fallback
    const officialLogoUrl =
      tmdb && tmdb.officialLogoUrl && !this.failedUrls.has(tmdb.officialLogoUrl)
        ? tmdb.officialLogoUrl
        : '';

    const buildTextTitle = () => {
      const title = document.createElement('h2');
      title.className = 'cinematic-hero-title';
      title.textContent = (tmdb && tmdb.title) || item.title;
      return title;
    };

    if (officialLogoUrl) {
      const logoWrap = document.createElement('div');
      logoWrap.className = 'cinematic-hero-logo-wrap';
      const logoImg = this._createImg(
        officialLogoUrl,
        (tmdb && tmdb.title) || item.title,
        'cinematic-hero-logo',
        () => {
          logoWrap.replaceWith(buildTextTitle());
        }
      );
      logoWrap.appendChild(logoImg);
      meta.appendChild(logoWrap);
    } else {
      meta.appendChild(buildTextTitle());
    }

    // Rounded metadata pills (Gold ★ rating | Cyan year | Duration/Seasons | Indigo genre)
    const pills = document.createElement('div');
    pills.className = 'cinematic-meta-pills';
    const ratingVal = (tmdb && tmdb.voteAverage > 0.1 ? tmdb.voteAverage : 0) || parseItemRating(item);
    if (ratingVal > 0) {
      const p = document.createElement('span');
      p.className = 'meta-pill gold';
      p.textContent = `★ ${ratingVal.toFixed(1)}`;
      pills.appendChild(p);
    }
    const yearVal = (tmdb && tmdb.releaseYear ? parseInt(tmdb.releaseYear, 10) : 0) || parseItemYear(item);
    if (yearVal > 0) {
      const p = document.createElement('span');
      p.className = 'meta-pill cyan';
      p.textContent = String(yearVal);
      pills.appendChild(p);
    }
    if (tmdb && mode === 'series' && tmdb.numberOfSeasons > 0) {
      const p = document.createElement('span');
      p.className = 'meta-pill indigo';
      p.textContent = tmdb.numberOfSeasons === 1 ? '1 stagione' : `${tmdb.numberOfSeasons} stagioni`;
      pills.appendChild(p);
    } else if (tmdb && tmdb.runtimeMinutes > 0) {
      const h = Math.floor(tmdb.runtimeMinutes / 60);
      const m = tmdb.runtimeMinutes % 60;
      const p = document.createElement('span');
      p.className = 'meta-pill indigo';
      p.textContent = h > 0 ? `${h}h ${m}m` : `${m} min`;
      pills.appendChild(p);
    }
    const genreText =
      (tmdb && Array.isArray(tmdb.genres) && tmdb.genres.length > 0 ? tmdb.genres.join(' · ') : '') ||
      item.genre ||
      item.category;
    if (genreText) {
      const p = document.createElement('span');
      p.className = 'meta-pill indigo';
      p.textContent = genreText;
      pills.appendChild(p);
    }
    meta.appendChild(pills);

    const plot = document.createElement('p');
    plot.className = 'cinematic-hero-plot';
    plot.textContent =
      (tmdb && tmdb.overview) ||
      item.plot ||
      (mode === 'series'
        ? 'Apri la scheda per esplorare stagioni, episodi e riprendere la visione istantaneamente.'
        : 'Avvia la riproduzione in streaming ad alta fluidità con salvataggio automatico del punto di visione.');
    meta.appendChild(plot);

    const directorText = (tmdb && tmdb.director) || item.director || '';
    const castText = (tmdb && tmdb.castNames) || item.cast || '';
    if (castText || directorText) {
      const cast = document.createElement('div');
      cast.className = 'cinematic-hero-cast';
      cast.textContent = [
        directorText ? `Regia: ${directorText}` : '',
        castText ? `Cast: ${castText}` : '',
      ]
        .filter(Boolean)
        .join(' · ');
      meta.appendChild(cast);
    }

    const ctaRow = document.createElement('div');
    ctaRow.className = 'cinematic-hero-actions';

    const playBtn = document.createElement('button');
    playBtn.type = 'button';
    playBtn.className = 'btn btn-primary';
    playBtn.append(
      createIcon('play'),
      document.createTextNode(mode === 'series' ? 'Stagioni ed Episodi' : 'Guarda ora')
    );
    playBtn.onclick = () => {
      if (mode === 'series') this.cb.onOpenSeries(item);
      else this.cb.onPlayItem(item, [item], 0);
    };

    const isFav = favoritesSet.has(item.id);
    const favBtn = document.createElement('button');
    favBtn.type = 'button';
    favBtn.className = isFav ? 'btn btn-cyan' : 'btn';
    favBtn.textContent = isFav ? '★ Nella mia lista' : '☆ Aggiungi alla lista';
    favBtn.onclick = () => this.cb.onToggleFavorite(item.id);

    ctaRow.append(playBtn, favBtn);
    meta.appendChild(ctaRow);

    // Right framed 2:3 crisp poster preview (prefers crisp TMDB poster when available)
    const posterBox = document.createElement('div');
    posterBox.className = 'cinematic-hero-poster';
    posterBox.onclick = () => {
      if (mode === 'series') this.cb.onOpenSeries(item);
      else this.cb.onPlayItem(item, [item], 0);
    };
    const framedPosterUrl = tmdbPoster || itemPoster;
    if (framedPosterUrl) {
      const img = this._createImg(framedPosterUrl, item.title, '', () => {
        posterBox.replaceChildren(this._buildPosterFallback(item.title));
      });
      posterBox.appendChild(img);
    } else {
      posterBox.appendChild(this._buildPosterFallback(item.title));
    }

    inner.append(meta, posterBox);
    stage.appendChild(inner);
    mount.replaceChildren(stage);
  }

  _highlightItem(item, mode, activeProfile, favoritesSet) {
    const st = this.tabStates[mode];
    if (!st || !item || st.highlightedId === item.id) return;
    st.highlightedId = item.id;
    if (this.heroMount) {
      this._renderHeroInto(this.heroMount, item, mode, activeProfile, favoritesSet);
    }
  }

  // ── 4. Horizontal Category Shelves (Android VodTab / SeriesTab Default) ───
  _buildShelvesView({ mode, st, items, favoriteItems, recentEntries, favoritesSet, activeProfile }) {
    const wrap = document.createElement('div');
    wrap.className = 'cinematic-shelves';

    // Shelf 0: "Continua a guardare" (Movies or Series episodes)
    if (recentEntries.length > 0) {
      wrap.appendChild(this._buildContinueShelf(recentEntries));
    }

    // Shelf 1: "La mia lista" (Favorites for this media type)
    if (favoriteItems.length > 0) {
      wrap.appendChild(
        this._buildPosterShelf({
          title: 'La mia lista',
          items: favoriteItems.slice(0, ITEMS_PER_SHELF),
          totalInGroup: favoriteItems.length,
          mode,
          favoritesSet,
          activeProfile,
          onSeeAll: () => {
            st.favoritesOnly = true;
            st.visibleFilteredCount = FILTERED_PAGE_SIZE;
            this._rerender();
          },
        })
      );
    }

    // Group remaining items by category
    const byCat = new Map();
    for (let i = 0; i < items.length; i++) {
      const cat = items[i].category || (mode === 'series' ? 'Serie TV' : 'Film');
      if (!byCat.has(cat)) byCat.set(cat, []);
      byCat.get(cat).push(items[i]);
    }

    const entries = Array.from(byCat.entries());
    const limit = Math.min(entries.length, st.visibleShelves);
    for (let i = 0; i < limit; i++) {
      const [catName, catItems] = entries[i];
      wrap.appendChild(
        this._buildPosterShelf({
          title: catName,
          items: catItems.slice(0, ITEMS_PER_SHELF),
          totalInGroup: catItems.length,
          mode,
          favoritesSet,
          activeProfile,
          onSeeAll:
            catItems.length > ITEMS_PER_SHELF
              ? () => {
                  st.favoritesOnly = false;
                  st.category = catName;
                  st.visibleFilteredCount = FILTERED_PAGE_SIZE;
                  window.scrollTo({ top: 0, behavior: 'smooth' });
                  this._rerender();
                }
              : null,
        })
      );
    }

    if (entries.length > limit) {
      const moreWrap = document.createElement('div');
      moreWrap.className = 'load-more-wrap';
      const moreBtn = document.createElement('button');
      moreBtn.type = 'button';
      moreBtn.className = 'btn btn-cyan';
      moreBtn.textContent = `Mostra altre categorie (${entries.length - limit} rimanenti)`;
      moreBtn.onclick = () => {
        st.visibleShelves += 10;
        this._rerender();
      };
      moreWrap.appendChild(moreBtn);
      wrap.appendChild(moreWrap);
    }

    return wrap;
  }

  _buildContinueShelf(entries) {
    const sec = document.createElement('section');
    sec.className = 'home-section';

    const head = document.createElement('div');
    head.className = 'cinematic-shelf-head';
    const h = document.createElement('h3');
    h.className = 'cinematic-shelf-title';
    h.textContent = 'Continua a guardare';
    const c = document.createElement('span');
    c.className = 'cinematic-shelf-count accent';
    c.textContent = String(entries.length);
    head.append(h, c);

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
      const playCircle = document.createElement('span');
      playCircle.className = 'cw-play-circle';
      playCircle.appendChild(createIcon('play'));
      topRow.append(timePill, playCircle);
      card.appendChild(topRow);

      const bottom = document.createElement('div');
      bottom.className = 'cw-bottom';
      const t = document.createElement('div');
      t.className = 'cw-title';
      t.textContent = entry.title;
      const sub = document.createElement('div');
      sub.className = 'cw-sub';
      sub.textContent = entry.subtitle || entry.category || '';
      const pct = entry.durationSec > 0 ? Math.max(4, Math.min(98, Math.round((entry.positionSec / entry.durationSec) * 100))) : 12;
      const track = document.createElement('div');
      track.className = 'cw-progress-track';
      const fill = document.createElement('div');
      fill.className = 'stage-progress-fill';
      fill.style.width = `${pct}%`;
      track.appendChild(fill);
      bottom.append(t, sub, track);
      card.appendChild(bottom);
      shelf.appendChild(card);
    });

    sec.append(head, shelf);
    return sec;
  }

  _buildPosterShelf({ title, items, totalInGroup, mode, favoritesSet, activeProfile, onSeeAll }) {
    const sec = document.createElement('section');
    sec.className = 'home-section';

    const headRow = document.createElement('div');
    headRow.className = 'home-section-header';

    const left = document.createElement('div');
    left.className = 'cinematic-shelf-head';
    const h = document.createElement('h3');
    h.className = 'cinematic-shelf-title';
    h.textContent = title;
    const c = document.createElement('span');
    c.className = 'cinematic-shelf-count';
    c.textContent = totalInGroup.toLocaleString('it-IT');
    left.append(h, c);
    headRow.appendChild(left);

    if (onSeeAll) {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'home-action-pill';
      btn.textContent = 'Vedi tutto';
      btn.onclick = onSeeAll;
      headRow.appendChild(btn);
    }

    const shelf = document.createElement('div');
    shelf.className = 'home-shelf';
    items.forEach((item, idx) => {
      shelf.appendChild(this._buildCinematicPosterCard(item, items, idx, mode, favoritesSet, activeProfile, false));
    });

    sec.append(headRow, shelf);
    return sec;
  }

  // ── 5. Filtered / Grid View ────────────────────────────────────────────────
  _buildFilteredGridView({ mode, st, filtered, searchQuery, favoritesSet, activeProfile }) {
    const wrap = document.createElement('section');
    wrap.className = 'home-section';

    const heading = String(searchQuery || '').trim()
      ? `Risultati per "${searchQuery.trim()}"`
      : st.favoritesOnly
        ? 'La mia lista · Preferiti'
        : st.category !== 'Tutti'
          ? st.category
          : mode === 'series'
            ? 'Tutte le Serie TV'
            : 'Tutti i Film';

    const head = document.createElement('div');
    head.className = 'cinematic-shelf-head';
    const h = document.createElement('h3');
    h.className = 'cinematic-shelf-title';
    h.textContent = heading;
    const c = document.createElement('span');
    c.className = 'cinematic-shelf-count';
    c.textContent = filtered.length.toLocaleString('it-IT');
    head.append(h, c);
    wrap.appendChild(head);

    const grid = document.createElement('div');
    grid.className = 'cinematic-poster-grid';
    const limit = Math.min(filtered.length, st.visibleFilteredCount);
    const slice = filtered.slice(0, limit);
    slice.forEach((item, idx) => {
      grid.appendChild(this._buildCinematicPosterCard(item, filtered, idx, mode, favoritesSet, activeProfile, true));
    });
    wrap.appendChild(grid);

    if (filtered.length > limit) {
      const moreWrap = document.createElement('div');
      moreWrap.className = 'load-more-wrap';
      const moreBtn = document.createElement('button');
      moreBtn.type = 'button';
      moreBtn.className = 'btn btn-cyan';
      moreBtn.textContent = `Carica altri (${(filtered.length - limit).toLocaleString('it-IT')} rimanenti)`;
      moreBtn.onclick = () => {
        st.visibleFilteredCount += FILTERED_PAGE_SIZE;
        this._rerender();
      };
      moreWrap.appendChild(moreBtn);
      wrap.appendChild(moreWrap);
    }

    return wrap;
  }

  _buildCinematicPosterCard(item, list, idx, mode, favoritesSet, activeProfile, inGrid) {
    const card = document.createElement('article');
    card.className = inGrid ? 'cinematic-poster-card in-grid' : 'cinematic-poster-card';
    card.tabIndex = 0;

    card.addEventListener('mouseenter', () => this._highlightItem(item, mode, activeProfile, favoritesSet));
    card.addEventListener('focus', () => this._highlightItem(item, mode, activeProfile, favoritesSet));
    card.onclick = () => {
      this._highlightItem(item, mode, activeProfile, favoritesSet);
      if (mode === 'series') this.cb.onOpenSeries(item);
      else this.cb.onPlayItem(item, list, idx);
    };

    if (item.logo && !this.failedUrls.has(item.logo)) {
      const img = this._createImg(item.logo, item.title, 'cinematic-poster-img', (el) => {
        el.remove();
        card.insertBefore(this._buildPosterFallback(item.title), card.firstChild);
      });
      card.appendChild(img);
    } else {
      card.appendChild(this._buildPosterFallback(item.title));
    }

    const scrim = document.createElement('div');
    scrim.className = 'cinematic-poster-scrim';
    card.appendChild(scrim);

    const ratingVal = parseItemRating(item);
    if (ratingVal > 0) {
      const badge = document.createElement('span');
      badge.className = 'poster-rating';
      badge.textContent = `★ ${ratingVal.toFixed(1)}`;
      card.appendChild(badge);
    }

    const isFav = favoritesSet.has(item.id);
    const favBtn = document.createElement('button');
    favBtn.type = 'button';
    favBtn.className = 'fav-btn poster-fav' + (isFav ? ' active' : '');
    favBtn.title = isFav ? 'Rimuovi dai preferiti' : 'Aggiungi ai preferiti';
    favBtn.textContent = isFav ? '★' : '☆';
    favBtn.onclick = (ev) => {
      ev.stopPropagation();
      this.cb.onToggleFavorite(item.id);
    };
    card.appendChild(favBtn);

    const overlay = document.createElement('div');
    overlay.className = 'cinematic-poster-overlay';
    const title = document.createElement('div');
    title.className = 'cinematic-poster-title';
    title.textContent = item.title;
    const sub = document.createElement('div');
    sub.className = 'cinematic-poster-sub';
    const y = parseItemYear(item);
    sub.textContent = [y ? String(y) : '', item.genre || item.category].filter(Boolean).join(' · ');
    overlay.append(title, sub);
    card.appendChild(overlay);

    return card;
  }

  _buildPosterFallback(title) {
    const fb = document.createElement('div');
    fb.className = 'poster-fallback';
    fb.appendChild(createIcon('film'));
    const span = document.createElement('span');
    span.textContent = title;
    fb.appendChild(span);
    return fb;
  }

  _buildEmptyState(mode, st, searchQuery) {
    const hasFilter = this._hasActiveSortOrFilter(st) || st.favoritesOnly || st.category !== 'Tutti' || Boolean(String(searchQuery || '').trim());
    const box = document.createElement('div');
    box.className = 'home-empty-banner';

    const left = document.createElement('div');
    const t = document.createElement('div');
    t.className = 'home-empty-title';
    t.textContent = hasFilter
      ? mode === 'series'
        ? 'Nessuna Serie Trovata'
        : 'Nessun Film Trovato'
      : mode === 'series'
        ? 'Nessuna Serie TV Disponibile'
        : 'Nessun Film Disponibile';
    const d = document.createElement('div');
    d.className = 'home-empty-desc';
    d.textContent = hasFilter
      ? 'Modifica i filtri, la categoria o torna a tutto il catalogo.'
      : 'Collega un profilo Xtream Codes o una playlist M3U con contenuti on-demand.';
    left.append(t, d);

    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'btn btn-cyan';
    btn.textContent = hasFilter ? 'Mostra Tutto' : 'Aggiorna lista';
    btn.onclick = () => {
      if (hasFilter) {
        st.favoritesOnly = false;
        st.category = 'Tutti';
        st.sortOrder = 'TITLE_ASC';
        st.yearFilter = 'ALL';
        st.ratingFilter = 'ALL';
        this.cb.onClearSearch();
        this._rerender();
      } else {
        this.cb.onRefreshCatalog();
      }
    };

    box.append(left, btn);
    return box;
  }
}
