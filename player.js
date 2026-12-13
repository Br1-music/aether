/**
 * Aether Web — Hardened Universal Video Player Controller
 * Guarantees complete teardown of hls.js, mpegts.js, <video> buffers, and event
 * listeners on every channel switch or close (preventing memory leaks and
 * overlapping audio), renders an instant skeleton loader, and supports rapid
 * directional arrow keyboard zapping.
 */

export class AetherVideoPlayer {
  constructor(dom, callbacks) {
    this.dom = dom;
    this.proxifyUrl = callbacks.proxifyUrl;
    this.hasProxy = callbacks.hasProxy;
    this.onOpenModal = callbacks.onOpenModal;
    this.onCloseModal = callbacks.onCloseModal;
    this.onProgress = typeof callbacks.onProgress === 'function' ? callbacks.onProgress : null;

    this.hls = null;
    this.mpegts = null;
    this._hlsListeners = [];
    this._mpegtsListeners = [];
    this.videoAbortController = null;
    this.sessionId = 0;

    this.currentItem = null;
    this.currentList = [];
    this.currentIndex = -1;
    this.engineOrder = [];
    this.engineIndex = 0;
    this._pendingStartSec = 0;
    this._lastProgressSentAt = 0;

    this._bindControls();
  }

  _bindControls() {
    const { dom } = this;

    dom.closeBtn.onclick = () => this.close();
    dom.prevBtn.onclick = () => this.zap(-1);
    dom.nextBtn.onclick = () => this.zap(1);

    dom.retryEngineBtn.onclick = () => {
      if (!this.currentItem) return;
      this.engineIndex = (this.engineIndex + 1) % Math.max(1, this.engineOrder.length);
      this._startCurrentEngine();
    };

    dom.pipBtn.onclick = () => {
      if (document.pictureInPictureElement) {
        document.exitPictureInPicture().catch(() => {});
      } else if (dom.video.requestPictureInPicture) {
        dom.video.requestPictureInPicture().catch(() => {});
      }
    };

    dom.fullscreenBtn.onclick = () => {
      if (document.fullscreenElement) {
        document.exitFullscreen().catch(() => {});
      } else if (dom.video.requestFullscreen) {
        dom.video.requestFullscreen().catch(() => {});
      }
    };
  }

  isOpen() {
    return !this.dom.modal.classList.contains('hidden');
  }

  /**
   * Completely destroy previous playback engines, event listeners, and buffers.
   */
  destroyEngines() {
    // Invalidate all in-flight async callbacks from any previous channel/engine
    this.sessionId += 1;

    // Remove every <video> event listener atomically
    if (this.videoAbortController) {
      try { this.videoAbortController.abort(); } catch {}
      this.videoAbortController = null;
    }

    // Tear down HLS.js cleanly
    if (this.hls) {
      const hls = this.hls;
      const listeners = this._hlsListeners;
      this.hls = null;
      this._hlsListeners = [];
      try {
        for (let i = 0; i < listeners.length; i++) {
          hls.off(listeners[i][0], listeners[i][1]);
        }
        hls.stopLoad();
        hls.detachMedia();
        hls.destroy();
      } catch {}
    }

    // Tear down mpegts.js cleanly
    if (this.mpegts) {
      const mpegtsPlayer = this.mpegts;
      const listeners = this._mpegtsListeners;
      this.mpegts = null;
      this._mpegtsListeners = [];
      try {
        for (let i = 0; i < listeners.length; i++) {
          mpegtsPlayer.off(listeners[i][0], listeners[i][1]);
        }
        mpegtsPlayer.pause();
        mpegtsPlayer.unload();
        mpegtsPlayer.detachMediaElement();
        mpegtsPlayer.destroy();
      } catch {}
    }

    // Flush native <video> element buffers & prevent ghost audio
    const video = this.dom.video;
    try {
      video.pause();
      video.onplaying = null;
      video.onerror = null;
      video.oncanplay = null;
      video.onwaiting = null;
      if ('srcObject' in video) video.srcObject = null;
      video.removeAttribute('src');
      video.load();
    } catch {}
  }

  open(item, list = [], index = -1, options = {}) {
    if (!item) return;
    // Flush progress of any previous VOD item before switching
    this._emitProgress(true);

    this.currentItem = item;
    this.currentList = Array.isArray(list) ? list : [];
    this.currentIndex = index;
    this.engineOrder = this._detectEnginesForItem(item);
    this.engineIndex = 0;
    this._pendingStartSec = item.kind !== 'live' && Number(options.startTimeSec) > 1 ? Number(options.startTimeSec) : 0;
    this._lastProgressSentAt = 0;

    this.dom.titleEl.textContent = item.title || 'Riproduzione';
    this.dom.subtitleEl.textContent = item.category || '';

    const canZap = this.currentList.length > 1 && index >= 0;
    this.dom.prevBtn.classList.toggle('hidden', !canZap);
    this.dom.nextBtn.classList.toggle('hidden', !canZap);
    if (this.dom.zapHintEl) {
      this.dom.zapHintEl.classList.toggle('hidden', !canZap);
    }

    this.onOpenModal(this.dom.modal);
    this._startCurrentEngine();
  }

  close() {
    this._emitProgress(true);
    this.destroyEngines();
    this._hideSkeleton();
    this.currentItem = null;
    this._pendingStartSec = 0;
    this.onCloseModal(this.dom.modal);
  }

  _emitProgress(force = false) {
    if (!this.onProgress || !this.currentItem || this.currentItem.kind === 'live') return;
    const video = this.dom.video;
    if (!video) return;
    const cur = Number(video.currentTime) || 0;
    const dur = Number.isFinite(video.duration) && video.duration > 0 ? Number(video.duration) : 0;
    if (cur < 1) return;
    const now = Date.now();
    if (!force && now - this._lastProgressSentAt < 5000) return;
    this._lastProgressSentAt = now;
    try {
      this.onProgress(this.currentItem, cur, dur);
    } catch {}
  }

  zap(delta) {
    if (this.currentList.length <= 1 || this.currentIndex < 0) return;
    const len = this.currentList.length;
    const nextIdx = (this.currentIndex + delta + len) % len;
    this.open(this.currentList[nextIdx], this.currentList, nextIdx);
  }

  /**
   * Handle keyboard shortcuts while player modal is open.
   * Returns true if the event was handled.
   */
  handleKeyDown(ev) {
    if (!this.isOpen()) return false;

    const tag = ev.target && ev.target.tagName ? ev.target.tagName.toLowerCase() : '';
    if (tag === 'input' || tag === 'textarea' || tag === 'select') return false;

    const key = ev.key;
    const isLive = !this.currentItem || this.currentItem.kind === 'live';

    if (key === 'Escape') {
      ev.preventDefault();
      this.close();
      return true;
    }

    if (key === 'ArrowUp' || key === 'PageUp') {
      ev.preventDefault();
      this.zap(-1);
      return true;
    }

    if (key === 'ArrowDown' || key === 'PageDown') {
      ev.preventDefault();
      this.zap(1);
      return true;
    }

    if (key === 'ArrowLeft') {
      ev.preventDefault();
      if (isLive) {
        this.zap(-1);
      } else {
        this._seekBy(-10);
      }
      return true;
    }

    if (key === 'ArrowRight') {
      ev.preventDefault();
      if (isLive) {
        this.zap(1);
      } else {
        this._seekBy(10);
      }
      return true;
    }

    if (key === ' ' && tag !== 'button') {
      ev.preventDefault();
      if (this.dom.video.paused) this.dom.video.play().catch(() => {});
      else this.dom.video.pause();
      return true;
    }

    if (key.toLowerCase() === 'f') {
      ev.preventDefault();
      this.dom.fullscreenBtn.click();
      return true;
    }

    return false;
  }

  _seekBy(seconds) {
    const video = this.dom.video;
    if (!video || !Number.isFinite(video.duration) || video.duration <= 0) return;
    video.currentTime = Math.max(0, Math.min(video.duration, video.currentTime + seconds));
  }

  _detectEnginesForItem(item) {
    const url = String(item.streamUrl || '').toLowerCase();
    const path = url.split('?')[0];
    if (path.endsWith('.m3u8') || path.endsWith('.m3u') || url.includes('output=m3u8') || url.includes('type=m3u8')) {
      return ['hls', 'native', 'mpegts'];
    }
    if (path.endsWith('.ts') || url.includes('output=ts') || url.includes('output=mpegts')) {
      return ['mpegts', 'hls', 'native'];
    }
    if (item.kind === 'live') {
      return ['hls', 'mpegts', 'native'];
    }
    return ['native', 'hls'];
  }

  _setStatus(text, isError = false) {
    this.dom.statusEl.textContent = text;
    this.dom.statusEl.classList.toggle('error', isError);
  }

  _showSkeleton(engineLabel) {
    const { skeletonEl, skeletonTitleEl, skeletonSubEl } = this.dom;
    if (!skeletonEl) return;
    if (skeletonTitleEl) {
      skeletonTitleEl.textContent = (this.currentItem && this.currentItem.title) || 'Caricamento canale...';
    }
    if (skeletonSubEl) {
      const cat = (this.currentItem && this.currentItem.category) || '';
      skeletonSubEl.textContent = cat ? `${cat} · ${engineLabel}` : engineLabel;
    }
    skeletonEl.classList.remove('hidden');
  }

  _hideSkeleton() {
    if (this.dom.skeletonEl) {
      this.dom.skeletonEl.classList.add('hidden');
    }
  }

  _attachVideoListeners(sessionToken, engineLabel) {
    const controller = new AbortController();
    this.videoAbortController = controller;
    const { signal } = controller;
    const video = this.dom.video;

    const applyPendingSeek = () => {
      if (sessionToken !== this.sessionId || this._pendingStartSec <= 0) return;
      if (Number.isFinite(video.duration) && video.duration > 5) {
        const target = Math.min(this._pendingStartSec, Math.max(0, video.duration - 5));
        this._pendingStartSec = 0;
        try { video.currentTime = target; } catch {}
      }
    };

    const onReady = () => {
      if (sessionToken !== this.sessionId) return;
      applyPendingSeek();
      this._hideSkeleton();
      this._setStatus(`In riproduzione · ${engineLabel}`);
    };

    video.addEventListener('loadedmetadata', applyPendingSeek, { signal });
    video.addEventListener('playing', onReady, { signal });
    video.addEventListener('canplay', onReady, { signal });
    video.addEventListener(
      'timeupdate',
      () => {
        if (sessionToken !== this.sessionId) return;
        this._emitProgress(false);
      },
      { signal }
    );
    video.addEventListener(
      'pause',
      () => {
        if (sessionToken !== this.sessionId) return;
        this._emitProgress(true);
      },
      { signal }
    );
    video.addEventListener(
      'waiting',
      () => {
        if (sessionToken !== this.sessionId) return;
        this._setStatus(`Buffering · ${engineLabel}...`);
      },
      { signal }
    );

    return signal;
  }

  _startCurrentEngine() {
    // 1. Always destroy any previous player instance & flush buffers first
    this.destroyEngines();

    const item = this.currentItem;
    if (!item || !item.streamUrl) {
      this._hideSkeleton();
      this._setStatus('URL stream non disponibile.', true);
      return;
    }

    const sessionToken = this.sessionId;
    const engine = this.engineOrder[this.engineIndex] || 'native';
    const rawUrl = engine === 'mpegts' && item.fallbackTsUrl ? item.fallbackTsUrl : item.streamUrl;
    const playUrl = this.proxifyUrl(rawUrl);

    if (engine === 'hls' && window.Hls && window.Hls.isSupported()) {
      const label = 'Motore HLS';
      this._showSkeleton('Connessione flusso HLS...');
      this._setStatus('Avvio motore HLS ad alte prestazioni...');
      this._attachVideoListeners(sessionToken, label);

      const hls = new window.Hls({
        enableWorker: true,
        lowLatencyMode: item.kind === 'live',
        backBufferLength: 30,
        maxBufferLength: 24,
        manifestLoadingMaxRetry: 2,
      });
      this.hls = hls;

      const onManifestParsed = () => {
        if (sessionToken !== this.sessionId) return;
        this._setStatus('In riproduzione · Motore HLS');
        this.dom.video.play().catch(() => {});
      };

      const onHlsError = (_, data) => {
        if (sessionToken !== this.sessionId) return;
        if (data && data.fatal) {
          this._tryNextEngine(sessionToken, 'HLS non compatibile o bloccato dal server');
        }
      };

      hls.on(window.Hls.Events.MANIFEST_PARSED, onManifestParsed);
      hls.on(window.Hls.Events.ERROR, onHlsError);
      this._hlsListeners = [
        [window.Hls.Events.MANIFEST_PARSED, onManifestParsed],
        [window.Hls.Events.ERROR, onHlsError],
      ];

      hls.loadSource(playUrl);
      hls.attachMedia(this.dom.video);
      return;
    }

    if (engine === 'mpegts' && window.mpegts && window.mpegts.isSupported()) {
      const label = 'Motore MPEG-TS';
      this._showSkeleton('Connessione flusso MPEG-TS...');
      this._setStatus('Avvio motore MPEG-TS Live...');
      this._attachVideoListeners(sessionToken, label);

      const player = window.mpegts.createPlayer(
        { type: 'mpegts', isLive: item.kind === 'live', url: playUrl },
        { enableWorker: true, liveBufferLatencyChasing: true }
      );
      this.mpegts = player;

      const onMpegtsError = () => {
        if (sessionToken !== this.sessionId) return;
        this._tryNextEngine(sessionToken, 'Flusso MPEG-TS bloccato (CORS o formato)');
      };

      player.on(window.mpegts.Events.ERROR, onMpegtsError);
      this._mpegtsListeners = [[window.mpegts.Events.ERROR, onMpegtsError]];

      player.attachMediaElement(this.dom.video);
      player.load();
      try {
        const playPromise = player.play();
        if (playPromise && typeof playPromise.catch === 'function') {
          playPromise.catch(() => {});
        }
      } catch {}
      return;
    }

    // Native browser playback
    const label = 'Motore Nativo';
    this._showSkeleton('Avvio player nativo...');
    this._setStatus('Avvio motore nativo browser...');
    const signal = this._attachVideoListeners(sessionToken, label);

    this.dom.video.addEventListener(
      'error',
      () => {
        if (sessionToken !== this.sessionId) return;
        this._tryNextEngine(sessionToken, 'Stream non riproducibile direttamente');
      },
      { signal }
    );

    this.dom.video.src = playUrl;
    this.dom.video.play().catch(() => {});
  }

  _tryNextEngine(sessionToken, reason) {
    if (sessionToken !== this.sessionId) return;
    if (this.engineIndex + 1 < this.engineOrder.length) {
      this.engineIndex += 1;
      this._startCurrentEngine();
    } else {
      this.destroyEngines();
      this._hideSkeleton();
      const mixedHint =
        window.location.protocol === 'https:' &&
        this.currentItem &&
        String(this.currentItem.streamUrl).startsWith('http://') &&
        !this.hasProxy()
          ? ' Il flusso è HTTP su pagina HTTPS: configura un Proxy personale nelle Impostazioni (⚙).'
          : ' Verifica la connessione o imposta un Proxy CORS nelle Impostazioni (⚙).';
      this._setStatus(`${reason}.${mixedHint}`, true);
    }
  }
}
