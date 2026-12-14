/**
 * Aether Web — Hardened Universal Video Player Controller
 * Guarantees complete teardown of hls.js, mpegts.js, <video> buffers, timers, and
 * event listeners on every channel switch or close.
 *
 * Key reliability features:
 *  - Smart attempt plan (HLS, MPEG-TS, Native HLS/MP4, Xtream .m3u8/.ts/direct variants,
 *    and automatic HTTPS upgrade trial when on an HTTPS page without a proxy)
 *  - Per-engine connection watchdog so stalled streams automatically advance to the next engine
 *  - Graceful browser autoplay recovery (retries muted + displays an Unmute overlay button)
 *  - Actionable error recovery panel (Configure Proxy, Retry/Switch Engine, Copy URL for VLC, Direct Open)
 */

const ENGINE_TIMEOUT_MS = {
  hls: 10000,
  mpegts: 9000,
  native: 10000,
};

export class AetherVideoPlayer {
  constructor(dom, callbacks) {
    this.dom = dom;
    this.proxifyUrl = callbacks.proxifyUrl;
    this.hasProxy = callbacks.hasProxy;
    this.onOpenModal = callbacks.onOpenModal;
    this.onCloseModal = callbacks.onCloseModal;
    this.onOpenProxySettings = typeof callbacks.onOpenProxySettings === 'function' ? callbacks.onOpenProxySettings : null;
    this.onProgress = typeof callbacks.onProgress === 'function' ? callbacks.onProgress : null;

    this.hls = null;
    this.mpegts = null;
    this._hlsListeners = [];
    this._mpegtsListeners = [];
    this.videoAbortController = null;
    this._watchdogTimer = null;
    this._mediaRecoveryAttempts = 0;
    this.sessionId = 0;

    this.currentItem = null;
    this.currentList = [];
    this.currentIndex = -1;
    this.attemptPlan = [];
    this.attemptIndex = 0;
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
      if (!this.currentItem || this.attemptPlan.length === 0) return;
      this.attemptIndex = (this.attemptIndex + 1) % this.attemptPlan.length;
      this._startCurrentAttempt();
    };

    dom.pipBtn.onclick = () => {
      if (document.pictureInPictureElement) {
        document.exitPictureInPicture().catch(() => {});
      } else if (dom.video.requestPictureInPicture) {
        dom.video.requestPictureInPicture().catch(() => {});
      }
    };

    dom.fullscreenBtn.onclick = () => {
      const target = dom.stageEl || dom.video;
      if (document.fullscreenElement) {
        document.exitFullscreen().catch(() => {});
      } else if (target.requestFullscreen) {
        target.requestFullscreen().catch(() => {});
      } else if (dom.video.webkitEnterFullscreen) {
        try { dom.video.webkitEnterFullscreen(); } catch {}
      }
    };

    if (dom.unmuteBtn) {
      dom.unmuteBtn.onclick = () => {
        dom.video.muted = false;
        dom.video.volume = 1;
        dom.unmuteBtn.classList.add('hidden');
        dom.video.play().catch(() => {});
      };
    }

    if (dom.errorProxyBtn) {
      dom.errorProxyBtn.onclick = () => {
        this.close();
        if (this.onOpenProxySettings) this.onOpenProxySettings();
      };
    }

    if (dom.errorRetryBtn) {
      dom.errorRetryBtn.onclick = () => {
        if (!this.currentItem) return;
        this.attemptIndex = 0;
        this._startCurrentAttempt();
      };
    }

    if (dom.errorCopyBtn) {
      dom.errorCopyBtn.onclick = async () => {
        const raw = this.currentItem && this.currentItem.streamUrl ? this.currentItem.streamUrl : '';
        if (!raw) return;
        try {
          await navigator.clipboard.writeText(raw);
          const prev = dom.errorCopyBtn.textContent;
          dom.errorCopyBtn.textContent = '✓ URL copiato (incolla in VLC)';
          setTimeout(() => {
            dom.errorCopyBtn.textContent = prev;
          }, 2200);
        } catch {
          window.prompt('Copia URL stream per VLC / player esterno:', raw);
        }
      };
    }

    if (dom.errorDirectBtn) {
      dom.errorDirectBtn.onclick = () => {
        const raw = this.currentItem && this.currentItem.streamUrl ? this.currentItem.streamUrl : '';
        if (raw) window.open(raw, '_blank', 'noopener,noreferrer');
      };
    }
  }

  isOpen() {
    return !this.dom.modal.classList.contains('hidden');
  }

  _clearWatchdog() {
    if (this._watchdogTimer !== null) {
      clearTimeout(this._watchdogTimer);
      this._watchdogTimer = null;
    }
  }

  _armWatchdog(sessionToken, engine, ms) {
    this._clearWatchdog();
    this._watchdogTimer = setTimeout(() => {
      if (sessionToken !== this.sessionId) return;
      const video = this.dom.video;
      if (video && video.readyState >= 2 && !video.paused && video.currentTime > 0) {
        return;
      }
      this._tryNextAttempt(sessionToken, `Timeout connessione (${engine.toUpperCase()})`);
    }, ms);
  }

  /**
   * Completely destroy previous playback engines, timers, event listeners, and buffers.
   */
  destroyEngines() {
    this.sessionId += 1;
    this._clearWatchdog();
    this._mediaRecoveryAttempts = 0;

    if (this.videoAbortController) {
      try { this.videoAbortController.abort(); } catch {}
      this.videoAbortController = null;
    }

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
    this._emitProgress(true);

    this.currentItem = item;
    this.currentList = Array.isArray(list) ? list : [];
    this.currentIndex = index;
    this.attemptPlan = this._buildPlaybackPlan(item);
    this.attemptIndex = 0;
    this._pendingStartSec =
      item.kind !== 'live' && Number(options.startTimeSec) > 1 ? Number(options.startTimeSec) : 0;
    this._lastProgressSentAt = 0;

    this.dom.titleEl.textContent = item.title || 'Riproduzione';
    this.dom.subtitleEl.textContent = item.category || '';

    const canZap = this.currentList.length > 1 && index >= 0;
    this.dom.prevBtn.classList.toggle('hidden', !canZap);
    this.dom.nextBtn.classList.toggle('hidden', !canZap);
    if (this.dom.zapHintEl) {
      this.dom.zapHintEl.classList.toggle('hidden', !canZap);
    }

    this._hideErrorOverlay();
    this._hideUnmuteBtn();
    this.onOpenModal(this.dom.modal);
    this._startCurrentAttempt();
  }

  close() {
    this._emitProgress(true);
    this.destroyEngines();
    this._hideSkeleton();
    this._hideErrorOverlay();
    this._hideUnmuteBtn();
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
      if (isLive) this.zap(-1);
      else this._seekBy(-10);
      return true;
    }

    if (key === 'ArrowRight') {
      ev.preventDefault();
      if (isLive) this.zap(1);
      else this._seekBy(10);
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

  _supportsNativeHls() {
    const video = this.dom.video;
    if (!video || typeof video.canPlayType !== 'function') return false;
    return Boolean(
      video.canPlayType('application/vnd.apple.mpegurl') ||
      video.canPlayType('application/x-mpegURL')
    );
  }

  /**
   * Build a deduplicated, ordered list of `{ engine, url, label }` playback attempts.
   * Avoids feeding infinite raw MPEG-TS streams into hls.js and skips unsupported native HLS
   * on Chrome/Firefox/Edge so fallbacks fire quickly and reliably.
   */
  _buildPlaybackPlan(item) {
    const rawUrl = String(item.streamUrl || '').trim();
    if (!rawUrl) return [];

    const lower = rawUrl.toLowerCase();
    const path = lower.split('?')[0].split('#')[0];
    const nativeHls = this._supportsNativeHls();
    const hasProxy = this.hasProxy();
    const isHttpsPage = window.location.protocol === 'https:';

    const plan = [];
    const seen = new Set();
    const pushAttempt = (engine, url, label) => {
      if (!url) return;
      const key = `${engine}|${url}`;
      if (seen.has(key)) return;
      seen.add(key);
      plan.push({ engine, url, label });
    };

    const isExplicitHls =
      path.endsWith('.m3u8') ||
      path.endsWith('.m3u') ||
      lower.includes('output=m3u8') ||
      lower.includes('output=hls') ||
      lower.includes('type=m3u8');

    const isExplicitTs =
      path.endsWith('.ts') ||
      lower.includes('output=ts') ||
      lower.includes('output=mpegts');

    const isVodExt = /\.(mp4|m4v|webm|mkv|mov|avi|flv)$/i.test(path);
    const looksLikeExtensionlessXtream =
      !isExplicitHls &&
      !isExplicitTs &&
      !isVodExt &&
      /\/\d+$/.test(path);

    const addForUrl = (url, tsFallback, directTs, tagSuffix = '') => {
      if (isExplicitHls) {
        pushAttempt('hls', url, `Motore HLS${tagSuffix}`);
        if (nativeHls) pushAttempt('native', url, `HLS Nativo${tagSuffix}`);
        if (tsFallback) pushAttempt('mpegts', tsFallback, `Motore MPEG-TS${tagSuffix}`);
        if (directTs) pushAttempt('mpegts', directTs, `MPEG-TS Diretto${tagSuffix}`);
      } else if (isExplicitTs) {
        pushAttempt('mpegts', url, `Motore MPEG-TS${tagSuffix}`);
        const hlsAlt = url.replace(/\.ts(\?|$)/i, '.m3u8$1');
        if (hlsAlt !== url) pushAttempt('hls', hlsAlt, `Motore HLS${tagSuffix}`);
        pushAttempt('native', url, `Motore Nativo${tagSuffix}`);
      } else if (item.kind === 'live') {
        if (looksLikeExtensionlessXtream) {
          // Extensionless Xtream live URLs serve raw MPEG-TS by default; also try .m3u8 variant
          pushAttempt('mpegts', url, `Motore MPEG-TS${tagSuffix}`);
          pushAttempt('hls', `${url}.m3u8`, `Motore HLS (.m3u8)${tagSuffix}`);
          pushAttempt('hls', url, `Motore HLS${tagSuffix}`);
        } else {
          pushAttempt('mpegts', url, `Motore MPEG-TS${tagSuffix}`);
          pushAttempt('hls', url, `Motore HLS${tagSuffix}`);
        }
        if (tsFallback) pushAttempt('mpegts', tsFallback, `MPEG-TS Alt${tagSuffix}`);
        if (nativeHls) pushAttempt('native', url, `Motore Nativo${tagSuffix}`);
      } else {
        // VOD (Movies / Episodes)
        pushAttempt('native', url, `Motore Nativo${tagSuffix}`);
        if (!isVodExt || path.endsWith('.ts')) {
          pushAttempt('hls', url, `Motore HLS${tagSuffix}`);
          pushAttempt('mpegts', url, `Motore MPEG-TS${tagSuffix}`);
        }
      }
    };

    const proxyize = (u) => (u ? this.proxifyUrl(u, item) : '');

    // If on HTTPS page with HTTP stream and NO proxy, try HTTPS mirror FIRST (avoids instant mixed-content block)
    // and keep direct HTTP as fallback (in case browser allows upgrade/local override)
    if (isHttpsPage && !hasProxy && /^http:\/\//i.test(rawUrl)) {
      const toHttps = (u) => (u && /^http:\/\//i.test(u) ? 'https://' + u.slice(7) : u);
      addForUrl(
        toHttps(rawUrl),
        toHttps(item.fallbackTsUrl || ''),
        toHttps(item.directTsUrl || ''),
        ' (HTTPS)'
      );
      addForUrl(rawUrl, item.fallbackTsUrl || '', item.directTsUrl || '', ' (HTTP)');
    } else {
      addForUrl(
        proxyize(rawUrl),
        proxyize(item.fallbackTsUrl || ''),
        proxyize(item.directTsUrl || ''),
        hasProxy ? ' (Proxy)' : ''
      );
    }

    return plan;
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

  _showUnmuteBtn() {
    if (this.dom.unmuteBtn) this.dom.unmuteBtn.classList.remove('hidden');
  }

  _hideUnmuteBtn() {
    if (this.dom.unmuteBtn) this.dom.unmuteBtn.classList.add('hidden');
  }

  _showErrorOverlay(title, detail) {
    if (!this.dom.errorOverlayEl) return;
    if (this.dom.errorTitleEl) this.dom.errorTitleEl.textContent = title;
    if (this.dom.errorDetailEl) this.dom.errorDetailEl.textContent = detail;
    if (this.dom.errorProxyBtn) {
      this.dom.errorProxyBtn.classList.toggle('hidden', !this.onOpenProxySettings);
    }
    this.dom.errorOverlayEl.classList.remove('hidden');
  }

  _hideErrorOverlay() {
    if (this.dom.errorOverlayEl) this.dom.errorOverlayEl.classList.add('hidden');
  }

  async _attemptPlay(sessionToken, engineLabel) {
    const video = this.dom.video;
    if (!video || sessionToken !== this.sessionId) return;
    try {
      await video.play();
    } catch (err) {
      if (sessionToken !== this.sessionId) return;
      const name = err && err.name ? err.name : '';
      if (name === 'NotAllowedError') {
        // Browser autoplay policy blocked unmuted playback — retry muted and show Unmute CTA
        video.muted = true;
        this._showUnmuteBtn();
        this._hideSkeleton();
        this._setStatus(`In riproduzione (audio disattivato) · ${engineLabel}`);
        try {
          await video.play();
        } catch {
          // User can click the native play button or unmute button
        }
      }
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
      this._clearWatchdog();
      applyPendingSeek();
      this._hideSkeleton();
      this._hideErrorOverlay();
      this._setStatus(
        video.muted ? `In riproduzione (muto) · ${engineLabel}` : `In riproduzione · ${engineLabel}`
      );
    };

    video.addEventListener('loadedmetadata', applyPendingSeek, { signal });
    video.addEventListener('loadeddata', onReady, { signal });
    video.addEventListener('playing', onReady, { signal });
    video.addEventListener('canplay', onReady, { signal });
    video.addEventListener(
      'volumechange',
      () => {
        if (sessionToken !== this.sessionId) return;
        if (!video.muted) this._hideUnmuteBtn();
      },
      { signal }
    );
    video.addEventListener(
      'timeupdate',
      () => {
        if (sessionToken !== this.sessionId) return;
        this._clearWatchdog();
        this._hideSkeleton();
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

  _startCurrentAttempt() {
    this.destroyEngines();
    this._hideErrorOverlay();
    this._hideUnmuteBtn();

    const item = this.currentItem;
    if (!item || !item.streamUrl || this.attemptPlan.length === 0) {
      this._hideSkeleton();
      this._setStatus('URL stream non disponibile.', true);
      this._showErrorOverlay('URL stream mancante', 'Questa voce non contiene un indirizzo video valido.');
      return;
    }

    const sessionToken = this.sessionId;
    const attempt = this.attemptPlan[this.attemptIndex] || this.attemptPlan[0];
    const { engine, url: playUrl, label } = attempt;
    const stepInfo = this.attemptPlan.length > 1 ? ` (${this.attemptIndex + 1}/${this.attemptPlan.length})` : '';

    // 1. HLS.js Engine
    if (engine === 'hls') {
      if (!window.Hls || !window.Hls.isSupported()) {
        this._tryNextAttempt(sessionToken, 'Libreria HLS non disponibile nel browser');
        return;
      }

      this._showSkeleton(`Connessione ${label}${stepInfo}...`);
      this._setStatus(`Avvio ${label}${stepInfo}...`);
      this._attachVideoListeners(sessionToken, label);
      this._armWatchdog(sessionToken, engine, ENGINE_TIMEOUT_MS.hls);

      let hls;
      const baseConfig = {
        lowLatencyMode: false,
        backBufferLength: 30,
        maxBufferLength: 24,
        manifestLoadingTimeOut: 9000,
        levelLoadingTimeOut: 9000,
        fragLoadingTimeOut: 12000,
        manifestLoadingMaxRetry: 1,
        levelLoadingMaxRetry: 1,
        fragLoadingMaxRetry: 2,
      };
      try {
        hls = new window.Hls({ ...baseConfig, enableWorker: true });
      } catch {
        hls = new window.Hls({ ...baseConfig, enableWorker: false });
      }
      this.hls = hls;

      const onMediaAttached = () => {
        if (sessionToken !== this.sessionId) return;
        hls.loadSource(playUrl);
      };

      const onManifestParsed = () => {
        if (sessionToken !== this.sessionId) return;
        this._setStatus(`Avvio video · ${label}`);
        this._attemptPlay(sessionToken, label);
      };

      const onHlsError = (_, data) => {
        if (sessionToken !== this.sessionId || !data) return;
        if (data.fatal) {
          if (data.type === window.Hls.ErrorTypes.MEDIA_ERROR && this._mediaRecoveryAttempts < 1) {
            this._mediaRecoveryAttempts += 1;
            try {
              hls.recoverMediaError();
              return;
            } catch {}
          }
          const detail = data.details ? `HLS: ${data.details}` : 'HLS non compatibile o bloccato';
          this._tryNextAttempt(sessionToken, detail);
        }
      };

      hls.on(window.Hls.Events.MEDIA_ATTACHED, onMediaAttached);
      hls.on(window.Hls.Events.MANIFEST_PARSED, onManifestParsed);
      hls.on(window.Hls.Events.ERROR, onHlsError);
      this._hlsListeners = [
        [window.Hls.Events.MEDIA_ATTACHED, onMediaAttached],
        [window.Hls.Events.MANIFEST_PARSED, onManifestParsed],
        [window.Hls.Events.ERROR, onHlsError],
      ];

      hls.attachMedia(this.dom.video);
      return;
    }

    // 2. MPEG-TS Engine (mpegts.js)
    if (engine === 'mpegts') {
      if (!window.mpegts || !window.mpegts.isSupported()) {
        this._tryNextAttempt(sessionToken, 'Motore MPEG-TS non supportato dal browser');
        return;
      }

      this._showSkeleton(`Connessione ${label}${stepInfo}...`);
      this._setStatus(`Avvio ${label}${stepInfo}...`);
      this._attachVideoListeners(sessionToken, label);
      this._armWatchdog(sessionToken, engine, ENGINE_TIMEOUT_MS.mpegts);

      let player;
      try {
        player = window.mpegts.createPlayer(
          {
            type: 'mpegts',
            isLive: item.kind === 'live',
            url: playUrl,
          },
          {
            enableWorker: false,
            enableStashBuffer: true,
            stashInitialSize: 128,
            liveBufferLatencyChasing: false,
            autoCleanupSourceBuffer: true,
          }
        );
      } catch {
        this._tryNextAttempt(sessionToken, 'Inizializzazione MPEG-TS fallita');
        return;
      }
      this.mpegts = player;

      const onMpegtsError = (errType, errDetail) => {
        if (sessionToken !== this.sessionId) return;
        const msg = errDetail ? `MPEG-TS: ${errDetail}` : errType || 'Flusso MPEG-TS bloccato';
        this._tryNextAttempt(sessionToken, msg);
      };

      player.on(window.mpegts.Events.ERROR, onMpegtsError);
      this._mpegtsListeners = [[window.mpegts.Events.ERROR, onMpegtsError]];

      player.attachMediaElement(this.dom.video);
      player.load();
      this._attemptPlay(sessionToken, label);
      return;
    }

    // 3. Native <video> Engine (MP4 / WebM / Safari native HLS)
    this._showSkeleton(`Avvio ${label}${stepInfo}...`);
    this._setStatus(`Avvio ${label}${stepInfo}...`);
    const signal = this._attachVideoListeners(sessionToken, label);
    this._armWatchdog(sessionToken, 'native', ENGINE_TIMEOUT_MS.native);

    this.dom.video.addEventListener(
      'error',
      () => {
        if (sessionToken !== this.sessionId) return;
        const code = this.dom.video.error ? this.dom.video.error.code : 0;
        const reason =
          code === 4
            ? 'Formato o codec non supportato dal browser (es. MKV/HEVC/AC3)'
            : 'Stream non riproducibile direttamente dal browser';
        this._tryNextAttempt(sessionToken, reason);
      },
      { signal }
    );

    this.dom.video.src = playUrl;
    this.dom.video.load();
    this._attemptPlay(sessionToken, label);
  }

  _tryNextAttempt(sessionToken, reason) {
    if (sessionToken !== this.sessionId) return;
    this._clearWatchdog();

    if (this.attemptIndex + 1 < this.attemptPlan.length) {
      this.attemptIndex += 1;
      this._startCurrentAttempt();
      return;
    }

    this.destroyEngines();
    this._hideSkeleton();

    const rawUrl = (this.currentItem && this.currentItem.streamUrl) || '';
    const isMixedContent =
      window.location.protocol === 'https:' &&
      /^http:\/\//i.test(rawUrl) &&
      !this.hasProxy();
    const isMkvOrAvi = /\.(mkv|avi|wmv)(\?|$)/i.test(rawUrl);

    let title = 'Impossibile avviare lo streaming nel browser';
    let detail = '';

    if (isMixedContent) {
      title = 'Stream HTTP bloccato dal browser (Mixed Content / CORS)';
      detail =
        'Questa pagina è in HTTPS ma il server IPTV trasmette in HTTP o senza intestazioni CORS. Configura il tuo Cloudflare Worker Proxy gratuito nelle Impostazioni (⚙), oppure copia l’URL per aprirlo in VLC.';
    } else if (isMkvOrAvi) {
      title = 'Formato video non supportato dal browser';
      detail =
        'I browser web non decodificano nativamente alcuni file .MKV / .AVI o tracce audio AC3/DTS/HEVC. Copia l’URL stream e aprilo con VLC o IINA, oppure riproducilo da Aether Android.';
    } else if (!this.hasProxy()) {
      title = 'Server IPTV bloccato da CORS o stream offline';
      detail = `${reason}. Molti provider IPTV bloccano la riproduzione diretta nei browser web: imposta un Proxy CORS nelle Impostazioni (⚙) oppure apri l’URL in VLC.`;
    } else {
      title = 'Flusso non raggiungibile tramite Proxy';
      detail = `${reason}. Verifica che il canale sia online, che l’URL del Proxy sia attivo, oppure prova a cambiare motore o aprire lo stream in VLC.`;
    }

    this._setStatus(`${title}`, true);
    this._showErrorOverlay(title, detail);
  }
}
