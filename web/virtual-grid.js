/**
 * Aether Web — Zero-Dependency Windowed Virtual Grid
 * Renders ONLY the cards visible in the current viewport plus a small overscan
 * (5 elements), recycling already-mounted DOM nodes across scroll steps so
 * playlists with 50,000+ channels/VOD items stay at 60 FPS.
 */

const LIVE_MIN_COL_WIDTH = 290;
const LIVE_GAP = 14;
const LIVE_ROW_HEIGHT = 90;

const POSTER_GAP = 16;
const POSTER_BODY_HEIGHT = 70;

export class VirtualGrid {
  /**
   * @param {HTMLElement} hostEl Container element where the virtual grid mounts
   * @param {{ overscan?: number }} [options]
   */
  constructor(hostEl, options = {}) {
    this.hostEl = hostEl;
    this.overscanItems = Number.isFinite(options.overscan) ? Math.max(0, options.overscan) : 5;

    this.items = [];
    this.mode = 'live'; // 'live' | 'poster'
    this.renderItem = null;
    this.emptyText = 'Nessun contenuto disponibile in questa sezione.';

    this.spacerEl = null;
    this.sliceEl = null;
    this.mountedNodes = new Map();

    this.lastStartIndex = -1;
    this.lastEndIndex = -1;
    this.lastCols = 0;
    this.lastRowHeight = 0;
    this.rafId = null;
    this.destroyed = false;

    this._onScrollOrResize = this._scheduleRender.bind(this);
    window.addEventListener('scroll', this._onScrollOrResize, { passive: true });
    window.addEventListener('resize', this._onScrollOrResize, { passive: true });

    if (typeof ResizeObserver !== 'undefined') {
      this._resizeObserver = new ResizeObserver(() => {
        this._invalidateLayout();
        this._scheduleRender();
      });
      this._resizeObserver.observe(this.hostEl);
    } else {
      this._resizeObserver = null;
    }
  }

  /**
   * Update dataset and re-render only the visible window.
   */
  setData({ items, mode, renderItem, emptyText }) {
    this.items = Array.isArray(items) ? items : [];
    this.mode = mode === 'poster' ? 'poster' : 'live';
    this.renderItem = renderItem;
    if (typeof emptyText === 'string') this.emptyText = emptyText;

    // Reset mounted node cache because the backing item list changed
    this.mountedNodes.clear();
    this.lastStartIndex = -1;
    this.lastEndIndex = -1;
    this.lastCols = 0;
    this.lastRowHeight = 0;

    if (this.items.length === 0) {
      this._renderEmpty();
      return;
    }

    this._ensureGridDom();
    this._renderNow(true);
  }

  /**
   * Re-measure and render the visible slice immediately (e.g. after visibility toggle).
   */
  refresh() {
    if (this.destroyed || this.items.length === 0) return;
    this._invalidateLayout();
    this._renderNow(true);
  }

  /**
   * Clear rendered content and release references.
   */
  clear() {
    this.items = [];
    this.mountedNodes.clear();
    this.lastStartIndex = -1;
    this.lastEndIndex = -1;
    this.spacerEl = null;
    this.sliceEl = null;
    this.hostEl.innerHTML = '';
  }

  destroy() {
    this.destroyed = true;
    if (this.rafId != null) {
      cancelAnimationFrame(this.rafId);
      this.rafId = null;
    }
    window.removeEventListener('scroll', this._onScrollOrResize);
    window.removeEventListener('resize', this._onScrollOrResize);
    if (this._resizeObserver) {
      this._resizeObserver.disconnect();
      this._resizeObserver = null;
    }
    this.clear();
  }

  _invalidateLayout() {
    this.lastCols = 0;
    this.lastRowHeight = 0;
  }

  _renderEmpty() {
    this.spacerEl = null;
    this.sliceEl = null;
    this.hostEl.innerHTML = '';
    const empty = document.createElement('div');
    empty.className = 'loader-center';
    empty.textContent = this.emptyText;
    this.hostEl.appendChild(empty);
  }

  _ensureGridDom() {
    if (this.spacerEl && this.sliceEl && this.hostEl.contains(this.spacerEl)) {
      this.sliceEl.className = `virtual-slice ${this.mode === 'live' ? 'live-grid' : 'poster-grid'}`;
      return;
    }

    this.hostEl.innerHTML = '';

    const spacer = document.createElement('div');
    spacer.className = 'virtual-spacer';

    const slice = document.createElement('div');
    slice.className = `virtual-slice ${this.mode === 'live' ? 'live-grid' : 'poster-grid'}`;

    spacer.appendChild(slice);
    this.hostEl.appendChild(spacer);

    this.spacerEl = spacer;
    this.sliceEl = slice;
  }

  _computeMetrics() {
    const width = Math.max(240, this.hostEl.clientWidth || window.innerWidth - 44);

    if (this.mode === 'live') {
      const gap = LIVE_GAP;
      const cols = Math.max(1, Math.floor((width + gap) / (LIVE_MIN_COL_WIDTH + gap)));
      return { cols, gap, rowHeight: LIVE_ROW_HEIGHT, rowStep: LIVE_ROW_HEIGHT + gap };
    }

    const gap = POSTER_GAP;
    const minCol = width <= 740 ? 136 : 168;
    const cols = Math.max(1, Math.floor((width + gap) / (minCol + gap)));
    const cardWidth = (width - gap * (cols - 1)) / cols;
    const posterHeight = Math.round(cardWidth * 1.5);
    const rowHeight = posterHeight + POSTER_BODY_HEIGHT;
    return { cols, gap, rowHeight, rowStep: rowHeight + gap };
  }

  _scheduleRender() {
    if (this.destroyed || this.items.length === 0) return;
    if (this.rafId != null) return;
    this.rafId = requestAnimationFrame(() => {
      this.rafId = null;
      this._renderNow(false);
    });
  }

  _renderNow(force) {
    if (this.destroyed || !this.spacerEl || !this.sliceEl || !this.renderItem) return;

    const totalItems = this.items.length;
    if (totalItems === 0) return;

    const { cols, gap, rowHeight, rowStep } = this._computeMetrics();
    const totalRows = Math.ceil(totalItems / cols);
    const totalHeight = Math.max(0, totalRows * rowStep - gap);

    const layoutChanged = cols !== this.lastCols || rowHeight !== this.lastRowHeight;
    if (layoutChanged || force) {
      this.spacerEl.style.height = `${totalHeight}px`;
      this.sliceEl.style.gridTemplateColumns = `repeat(${cols}, minmax(0, 1fr))`;
      this.sliceEl.style.gap = `${gap}px`;
      this.sliceEl.style.gridAutoRows = `${rowHeight}px`;
    }

    const rect = this.spacerEl.getBoundingClientRect();
    const viewportHeight = window.innerHeight || document.documentElement.clientHeight || 800;

    // Distance from top of spacer to top of viewport (positive when scrolled past top)
    const scrolledIntoGrid = Math.max(0, -rect.top);
    const visibleBottom = Math.max(0, viewportHeight - rect.top);

    const firstVisibleRow = Math.max(0, Math.floor(scrolledIntoGrid / rowStep));
    const lastVisibleRow = Math.min(totalRows - 1, Math.ceil(visibleBottom / rowStep));

    // Guarantee at least `overscanItems` (5) elements both above and below the viewport
    const overscanRows = Math.max(1, Math.ceil(this.overscanItems / cols));
    const startRow = Math.max(0, firstVisibleRow - overscanRows);
    const endRow = Math.min(totalRows - 1, lastVisibleRow + overscanRows);

    const startIndex = startRow * cols;
    const endIndex = Math.min(totalItems, (endRow + 1) * cols);

    if (
      !force &&
      !layoutChanged &&
      startIndex === this.lastStartIndex &&
      endIndex === this.lastEndIndex
    ) {
      return;
    }

    const offsetY = startRow * rowStep;
    this.sliceEl.style.transform = `translate3d(0, ${offsetY}px, 0)`;

    // Reconcile DOM: keep already-mounted cards in place so images never re-decode
    const nextNodes = [];
    const keepKeys = new Set();

    for (let idx = startIndex; idx < endIndex; idx++) {
      keepKeys.add(idx);
      let node = this.mountedNodes.get(idx);
      if (!node) {
        node = this.renderItem(this.items[idx], this.items, idx);
        this.mountedNodes.set(idx, node);
      }
      nextNodes.push(node);
    }

    // Evict cards that scrolled outside the viewport + overscan window
    for (const key of this.mountedNodes.keys()) {
      if (!keepKeys.has(key)) {
        this.mountedNodes.delete(key);
      }
    }

    this.sliceEl.replaceChildren(...nextNodes);

    this.lastStartIndex = startIndex;
    this.lastEndIndex = endIndex;
    this.lastCols = cols;
    this.lastRowHeight = rowHeight;
  }
}
