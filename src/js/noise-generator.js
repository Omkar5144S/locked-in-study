/**
 * LOCKED-IN: Built-in Study Noise & Music Accountability Engine
 * Generates Web Audio Brown Noise, White Noise, Pink Noise, and Binaural Beats.
 * Synchronizes live "Now Listening" track status across the WebRTC room mesh,
 * and allows peers to call out non-study music.
 */

import {
  STUDY_TUBE_PRESETS,
  parseYouTubeInput,
  buildYouTubeEmbedUrl,
  getYouTubeErrorMessage,
  getNextFallbackPreset
} from './youtube-helpers.js';

class StudyNoiseManager {
  constructor() {
    this.audioCtx = null;
    this.noiseNode = null;
    this.gainNode = null;
    this.binauralOsc1 = null;
    this.binauralOsc2 = null;

    this.isPlaying = false;
    window.StudyPets?.renderDeskPet?.();
    this.currentMode = 'none'; // 'brown', 'white', 'pink', 'binaural', 'youtube', 'custom'
    this.currentTrackTitle = 'None';
    this.volume = 0.5;
    this.pauseWhenHidden = localStorage.getItem('lockedin_pause_audio_when_minimized') !== 'false';
    this._resumeAfterHidden = false;
    this._resumeYouTubeAfterHidden = false;
    this._ytNocookiePlaying = false;
    this._ytNocookieUrl = '';
    this._activePresetId = '';
    this._ytFallbackTried = new Set();
    this._visibilityHandler = () => this.handleVisibilityChange();
    document.addEventListener('visibilitychange', this._visibilityHandler);
    this._ytMessageHandler = (ev) => this._handleYouTubePostMessage(ev);
    window.addEventListener('message', this._ytMessageHandler);

    // Lazy: create AudioContext on first use (see ensureAudio) instead of at construction.
    this.setupIOSAudioUnlock();
  }

  setupIOSAudioUnlock() {
    const unlock = () => {
      this.ensureAudio();
      if (window.Soundboard && window.Soundboard.ensureAudioResumed) {
        window.Soundboard.ensureAudioResumed();
      }
      document.removeEventListener('touchstart', unlock);
      document.removeEventListener('click', unlock);
    };
    document.addEventListener('touchstart', unlock, { passive: true });
    document.addEventListener('click', unlock, { passive: true });
  }

  initAudioContext() {
    try {
      const AudioContext = window.AudioContext || window.webkitAudioContext;
      if (AudioContext) {
        this.audioCtx = new AudioContext();
      }
    } catch (e) {
      console.warn('[StudyNoise] Web Audio API init error:', e);
    }
  }

  ensureAudio() {
    if (!this.audioCtx) this.initAudioContext();
    if (this.audioCtx && this.audioCtx.state === 'suspended') {
      this.audioCtx.resume();
    }
  }

  handleVisibilityChange() {
    if (!this.pauseWhenHidden) return;
    if (document.hidden) {
      if (this.audioCtx) {
        this._resumeAfterHidden = this.isPlaying && this.audioCtx.state === 'running';
        if (this._resumeAfterHidden) this.audioCtx.suspend().catch(() => {});
      }
      if (this.currentMode === 'youtube') {
        this._resumeYouTubeAfterHidden = true;
        this._pauseActiveYouTube();
      }
    } else {
      if (this._resumeAfterHidden && this.audioCtx && this.isPlaying) {
        this._resumeAfterHidden = false;
        this.audioCtx.resume().catch(() => {});
      }
      if (this._resumeYouTubeAfterHidden && this.currentMode === 'youtube') {
        this._resumeYouTubeAfterHidden = false;
        this._playActiveYouTube();
      }
    }
  }

  setPauseWhenHidden(enabled) {
    this.pauseWhenHidden = !!enabled;
    try { localStorage.setItem('lockedin_pause_audio_when_minimized', this.pauseWhenHidden ? 'true' : 'false'); } catch (e) {}
    if (!this.pauseWhenHidden) {
      if (this._resumeAfterHidden && this.audioCtx && this.isPlaying) {
        this._resumeAfterHidden = false;
        this.audioCtx.resume().catch(() => {});
      }
      if (this._resumeYouTubeAfterHidden && this.currentMode === 'youtube') {
        this._resumeYouTubeAfterHidden = false;
        this._playActiveYouTube();
      }
    }
    if (this.pauseWhenHidden) this.handleVisibilityChange();
  }

  shutdown() {
    this.stopNoise();
    this.stopOtherSources();
    if (this._visibilityHandler) document.removeEventListener('visibilitychange', this._visibilityHandler);
    this._visibilityHandler = null;
    if (this._ytMessageHandler) window.removeEventListener('message', this._ytMessageHandler);
    this._ytMessageHandler = null;
    if (this.audioCtx) {
      try { this.audioCtx.close().catch(() => {}); } catch (e) {}
      this.audioCtx = null;
    }
    this._resumeAfterHidden = false;
    this._resumeYouTubeAfterHidden = false;
  }

  setVolume(vol) {
    this.volume = Math.max(0, Math.min(1, vol));
    if (this.gainNode && this.audioCtx) {
      this.gainNode.gain.setValueAtTime(this.volume * 0.4, this.audioCtx.currentTime);
    }
  }

  stopNoise() {
    if (this.noiseNode) {
      try { this.noiseNode.stop(); } catch (e) {}
      try { this.noiseNode.disconnect(); } catch (e) {}
      this.noiseNode = null;
    }
    if (this._lfoNode) {
      try { this._lfoNode.stop(); } catch (e) {}
      try { this._lfoNode.disconnect(); } catch (e) {}
      this._lfoNode = null;
    }
    if (this._extraNodes && this._extraNodes.length) {
      this._extraNodes.forEach(n => {
        try { if (n.stop) n.stop(); } catch (e) {}
        try { n.disconnect(); } catch (e) {}
      });
      this._extraNodes = [];
    }
    if (this.binauralOsc1) {
      try { this.binauralOsc1.stop(); this.binauralOsc2.stop(); } catch (e) {}
      try { this.binauralOsc1.disconnect(); this.binauralOsc2.disconnect(); } catch (e) {}
      this.binauralOsc1 = null;
      this.binauralOsc2 = null;
    }
    this.isPlaying = false;
    window.StudyPets?.renderDeskPet?.();
  }

  stopOtherSources(except = '') {
    if (except !== 'noise') {
      this.stopNoise();
    }
    if (except !== 'youtube') {
      this._pauseActiveYouTube();
      if (this.ytPlayer && typeof this.ytPlayer.stopVideo === 'function') {
        try { this.ytPlayer.stopVideo(); } catch (e) {}
      }
      const nocookieIframe = document.getElementById('study-tube-nocookie-iframe');
      if (nocookieIframe && nocookieIframe.getAttribute('src') !== 'about:blank') {
        nocookieIframe.setAttribute('src', 'about:blank');
        nocookieIframe.classList.add('hidden');
      }
      this._ytNocookiePlaying = false;
      this._ytNocookieUrl = '';
      this._hideYouTubeError();
      const ytWrap = document.getElementById('yt-player-wrapper');
      if (ytWrap) ytWrap.classList.add('hidden');
    }
    if (except !== 'spotify') {
      const iframe = document.getElementById('spotify-embed-iframe');
      const wrapper = document.getElementById('spotify-embed-wrapper');
      if (iframe && iframe.getAttribute('src') !== 'about:blank') {
        iframe.setAttribute('src', 'about:blank');
      }
      if (wrapper) wrapper.classList.add('hidden');
    }
  }

  playSoundscape(type) {
    try { localStorage.setItem('lockedin_focus_music_track', type); } catch (e) {}
    this.stopOtherSources('noise');
    const binauralMap = {
      delta: { hz: 2, label: 'Delta (2Hz)' },
      theta: { hz: 6, label: 'Theta (6Hz)' },
      alpha: { hz: 10, label: 'Alpha (10Hz)' },
      beta: { hz: 18, label: 'Beta (18Hz)' },
      gamma: { hz: 40, label: 'Gamma (40Hz)' },
      binaural: { hz: 40, label: 'Gamma (40Hz)' }
    };
    if (binauralMap[type]) {
      return this.playBinauralBeats(binauralMap[type].hz, binauralMap[type].label, type);
    }
    if (type === 'brown') return this.playBrownNoise();
    if (type === 'white') return this.playWhiteNoise();
    if (type === 'pink') return this.playPinkNoise();
    if (type === 'green') return this.playGreenNoise();
    if (type === 'rain') return this.playSoftRain();
    if (type === 'fireplace') return this.playFireplaceCrackle();
    if (type === 'wind') return this.playMidnightWind();
  }

  // Real-time Brown Noise Generator (Brownian walk)
  playBrownNoise() {
    this.ensureAudio();
    this.stopNoise();

    const bufferSize = this.audioCtx.sampleRate * 2;
    const buffer = this.audioCtx.createBuffer(1, bufferSize, this.audioCtx.sampleRate);
    const data = buffer.getChannelData(0);

    let lastOut = 0.0;
    for (let i = 0; i < bufferSize; i++) {
      const white = Math.random() * 2 - 1;
      data[i] = (lastOut + (0.02 * white)) / 1.02;
      lastOut = data[i];
      data[i] *= 3.5; // Gain compensation
    }

    this.noiseNode = this.audioCtx.createBufferSource();
    this.noiseNode.buffer = buffer;
    this.noiseNode.loop = true;

    this.gainNode = this.audioCtx.createGain();
    this.gainNode.gain.setValueAtTime(this.volume * 0.45, this.audioCtx.currentTime);

    this.noiseNode.connect(this.gainNode);
    this.gainNode.connect(this.audioCtx.destination);
    this.noiseNode.start();

    this.isPlaying = true;
    this.currentMode = 'brown';
    this.setNowListening('Deep Brown Noise (40Hz)', true);
  }

  // Real-time White Noise Generator
  playWhiteNoise() {
    this.ensureAudio();
    this.stopNoise();

    const bufferSize = this.audioCtx.sampleRate * 2;
    const buffer = this.audioCtx.createBuffer(1, bufferSize, this.audioCtx.sampleRate);
    const data = buffer.getChannelData(0);

    for (let i = 0; i < bufferSize; i++) {
      data[i] = (Math.random() * 2 - 1) * 0.25;
    }

    this.noiseNode = this.audioCtx.createBufferSource();
    this.noiseNode.buffer = buffer;
    this.noiseNode.loop = true;

    this.gainNode = this.audioCtx.createGain();
    this.gainNode.gain.setValueAtTime(this.volume * 0.25, this.audioCtx.currentTime);

    this.noiseNode.connect(this.gainNode);
    this.gainNode.connect(this.audioCtx.destination);
    this.noiseNode.start();

    this.isPlaying = true;
    this.currentMode = 'white';
    this.setNowListening('Gentle White Noise', true);
  }

  // Pink Noise Generator (1/f filter approximation)
  playPinkNoise() {
    this.ensureAudio();
    this.stopNoise();

    const bufferSize = this.audioCtx.sampleRate * 2;
    const buffer = this.audioCtx.createBuffer(1, bufferSize, this.audioCtx.sampleRate);
    const data = buffer.getChannelData(0);

    let b0 = 0, b1 = 0, b2 = 0, b3 = 0, b4 = 0, b5 = 0, b6 = 0;
    for (let i = 0; i < bufferSize; i++) {
      const white = Math.random() * 2 - 1;
      b0 = 0.99886 * b0 + white * 0.0555179;
      b1 = 0.99332 * b1 + white * 0.0750759;
      b2 = 0.96900 * b2 + white * 0.1538520;
      b3 = 0.86650 * b3 + white * 0.3104856;
      b4 = 0.55000 * b4 + white * 0.5329522;
      b5 = -0.7616 * b5 - white * 0.0168980;
      data[i] = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362) * 0.11;
      b6 = white * 0.115926;
    }

    this.noiseNode = this.audioCtx.createBufferSource();
    this.noiseNode.buffer = buffer;
    this.noiseNode.loop = true;

    this.gainNode = this.audioCtx.createGain();
    this.gainNode.gain.setValueAtTime(this.volume * 0.35, this.audioCtx.currentTime);

    this.noiseNode.connect(this.gainNode);
    this.gainNode.connect(this.audioCtx.destination);
    this.noiseNode.start();

    this.isPlaying = true;
    this.currentMode = 'pink';
    this.setNowListening('Smooth Pink Noise (Rain)', true);
  }

  // Green Noise (Bandpass-filtered nature noise ~500Hz)
  playGreenNoise() {
    this.ensureAudio();
    this.stopNoise();

    const bufferSize = this.audioCtx.sampleRate * 2;
    const buffer = this.audioCtx.createBuffer(1, bufferSize, this.audioCtx.sampleRate);
    const data = buffer.getChannelData(0);
    for (let i = 0; i < bufferSize; i++) data[i] = Math.random() * 2 - 1;

    this.noiseNode = this.audioCtx.createBufferSource();
    this.noiseNode.buffer = buffer;
    this.noiseNode.loop = true;

    const filter = this.audioCtx.createBiquadFilter();
    filter.type = 'bandpass';
    filter.frequency.setValueAtTime(500, this.audioCtx.currentTime);
    filter.Q.setValueAtTime(0.7, this.audioCtx.currentTime);

    this.gainNode = this.audioCtx.createGain();
    this.gainNode.gain.setValueAtTime(this.volume * 0.4, this.audioCtx.currentTime);

    this.noiseNode.connect(filter);
    filter.connect(this.gainNode);
    this.gainNode.connect(this.audioCtx.destination);
    this.noiseNode.start();
    this._extraNodes = [filter];

    this.isPlaying = true;
    this.currentMode = 'green';
    this.setNowListening('Green Noise', true);
  }

  // Soft Rain (Lowpass pink noise + subtle droplet modulation)
  playSoftRain() {
    this.ensureAudio();
    this.stopNoise();

    const bufferSize = this.audioCtx.sampleRate * 3;
    const buffer = this.audioCtx.createBuffer(1, bufferSize, this.audioCtx.sampleRate);
    const data = buffer.getChannelData(0);
    let b0 = 0, b1 = 0, b2 = 0;
    for (let i = 0; i < bufferSize; i++) {
      const white = Math.random() * 2 - 1;
      b0 = 0.997 * b0 + white * 0.029;
      b1 = 0.985 * b1 + white * 0.032;
      b2 = 0.950 * b2 + white * 0.048;
      data[i] = (b0 + b1 + b2 + white * 0.05) * 0.7;
    }

    this.noiseNode = this.audioCtx.createBufferSource();
    this.noiseNode.buffer = buffer;
    this.noiseNode.loop = true;

    const filter = this.audioCtx.createBiquadFilter();
    filter.type = 'lowpass';
    filter.frequency.setValueAtTime(1400, this.audioCtx.currentTime);

    this.gainNode = this.audioCtx.createGain();
    this.gainNode.gain.setValueAtTime(this.volume * 0.45, this.audioCtx.currentTime);

    this.noiseNode.connect(filter);
    filter.connect(this.gainNode);
    this.gainNode.connect(this.audioCtx.destination);
    this.noiseNode.start();
    this._extraNodes = [filter];

    this.isPlaying = true;
    this.currentMode = 'rain';
    this.setNowListening('Soft Rain', true);
  }

  // Fireplace Crackle (Warm rumble + randomized sparse crackle pops)
  playFireplaceCrackle() {
    this.ensureAudio();
    this.stopNoise();

    const sr = this.audioCtx.sampleRate;
    const bufferSize = sr * 3;
    const buffer = this.audioCtx.createBuffer(1, bufferSize, sr);
    const data = buffer.getChannelData(0);
    let rumble = 0;
    for (let i = 0; i < bufferSize; i++) {
      const w = Math.random() * 2 - 1;
      rumble = (rumble + 0.015 * w) / 1.015;
      const crackle = Math.random() < 0.0018 ? (Math.random() * 2 - 1) * 0.75 : 0;
      data[i] = rumble * 2.8 + crackle;
    }

    this.noiseNode = this.audioCtx.createBufferSource();
    this.noiseNode.buffer = buffer;
    this.noiseNode.loop = true;

    const filter = this.audioCtx.createBiquadFilter();
    filter.type = 'lowpass';
    filter.frequency.setValueAtTime(1800, this.audioCtx.currentTime);

    this.gainNode = this.audioCtx.createGain();
    this.gainNode.gain.setValueAtTime(this.volume * 0.45, this.audioCtx.currentTime);

    this.noiseNode.connect(filter);
    filter.connect(this.gainNode);
    this.gainNode.connect(this.audioCtx.destination);
    this.noiseNode.start();
    this._extraNodes = [filter];

    this.isPlaying = true;
    this.currentMode = 'fireplace';
    this.setNowListening('Fireplace Crackle', true);
  }

  // Midnight Wind (Slow LFO-swept bandpass noise)
  playMidnightWind() {
    this.ensureAudio();
    this.stopNoise();

    const bufferSize = this.audioCtx.sampleRate * 3;
    const buffer = this.audioCtx.createBuffer(1, bufferSize, this.audioCtx.sampleRate);
    const data = buffer.getChannelData(0);
    let last = 0;
    for (let i = 0; i < bufferSize; i++) {
      const w = Math.random() * 2 - 1;
      last = (last + 0.03 * w) / 1.03;
      data[i] = last * 2.5;
    }

    this.noiseNode = this.audioCtx.createBufferSource();
    this.noiseNode.buffer = buffer;
    this.noiseNode.loop = true;

    const filter = this.audioCtx.createBiquadFilter();
    filter.type = 'bandpass';
    filter.frequency.setValueAtTime(320, this.audioCtx.currentTime);
    filter.Q.setValueAtTime(1.8, this.audioCtx.currentTime);

    this._lfoNode = this.audioCtx.createOscillator();
    this._lfoNode.frequency.setValueAtTime(0.12, this.audioCtx.currentTime);
    const lfoGain = this.audioCtx.createGain();
    lfoGain.gain.setValueAtTime(160, this.audioCtx.currentTime);
    this._lfoNode.connect(lfoGain);
    lfoGain.connect(filter.frequency);
    this._lfoNode.start();

    this.gainNode = this.audioCtx.createGain();
    this.gainNode.gain.setValueAtTime(this.volume * 0.4, this.audioCtx.currentTime);

    this.noiseNode.connect(filter);
    filter.connect(this.gainNode);
    this.gainNode.connect(this.audioCtx.destination);
    this.noiseNode.start();
    this._extraNodes = [filter, lfoGain];

    this.isPlaying = true;
    this.currentMode = 'wind';
    this.setNowListening('Midnight Wind', true);
  }

  // Binaural Focus Beats (True stereo left/right offset)
  playBinauralBeats(beatHz = 40, label = 'Gamma (40Hz)', modeKey = 'gamma') {
    this.ensureAudio();
    this.stopNoise();

    const baseHz = 200;
    this.binauralOsc1 = this.audioCtx.createOscillator();
    this.binauralOsc2 = this.audioCtx.createOscillator();
    this.binauralOsc1.type = 'sine';
    this.binauralOsc2.type = 'sine';
    this.binauralOsc1.frequency.setValueAtTime(baseHz, this.audioCtx.currentTime);
    this.binauralOsc2.frequency.setValueAtTime(baseHz + beatHz, this.audioCtx.currentTime);

    this.gainNode = this.audioCtx.createGain();
    this.gainNode.gain.setValueAtTime(this.volume * 0.22, this.audioCtx.currentTime);

    if (this.audioCtx.createStereoPanner) {
      const panL = this.audioCtx.createStereoPanner();
      const panR = this.audioCtx.createStereoPanner();
      panL.pan.setValueAtTime(-1, this.audioCtx.currentTime);
      panR.pan.setValueAtTime(1, this.audioCtx.currentTime);
      this.binauralOsc1.connect(panL);
      this.binauralOsc2.connect(panR);
      panL.connect(this.gainNode);
      panR.connect(this.gainNode);
      this._extraNodes = [panL, panR];
    } else {
      this.binauralOsc1.connect(this.gainNode);
      this.binauralOsc2.connect(this.gainNode);
    }

    this.gainNode.connect(this.audioCtx.destination);
    this.binauralOsc1.start();
    this.binauralOsc2.start();

    this.isPlaying = true;
    this.currentMode = modeKey;
    this.setNowListening(`Binaural ${label}`, true);
  }

  // Zero-Key YouTube IFrame Player API Music Search
  _ensureYouTubeApi() {
    if (this._ytApiPromise) return this._ytApiPromise;
    this._ytApiPromise = new Promise((resolve) => {
      if (window.YT && window.YT.Player) {
        resolve(window.YT);
        return;
      }
      const prevReady = window.onYouTubeIframeAPIReady;
      window.onYouTubeIframeAPIReady = () => {
        if (typeof prevReady === 'function') prevReady();
        resolve(window.YT);
      };
      if (!document.querySelector('script[src="https://www.youtube.com/iframe_api"]')) {
        const s = document.createElement('script');
        s.src = 'https://www.youtube.com/iframe_api';
        s.async = true;
        document.head.appendChild(s);
      }
    });
    return this._ytApiPromise;
  }

  _parseYouTubeInput(input) {
    return parseYouTubeInput(input);
  }

  _postYouTubeIframeCommand(func, args = '') {
    const nocookieIframe = document.getElementById('study-tube-nocookie-iframe');
    if (!nocookieIframe || nocookieIframe.classList.contains('hidden') || !nocookieIframe.contentWindow) return false;
    const src = nocookieIframe.getAttribute('src') || '';
    if (!src || src === 'about:blank') return false;
    try {
      nocookieIframe.contentWindow.postMessage(
        JSON.stringify({ event: 'command', func, args }),
        '*'
      );
      return true;
    } catch (e) {
      return false;
    }
  }

  _updateStudyTubeUI(label = '', isPlaying = false, activePresetId = this._activePresetId) {
    document.querySelectorAll('.yt-quick-chip').forEach((chip) => {
      const chipId = chip.getAttribute('data-preset-id') || '';
      const isMatch = Boolean(activePresetId && chipId === activePresetId);
      chip.classList.toggle('active', isMatch);
      chip.setAttribute('aria-pressed', isMatch ? 'true' : 'false');
    });

    const bar = document.getElementById('yt-now-playing-bar');
    const lbl = document.getElementById('yt-now-playing-label');
    const eq = bar?.querySelector('.yt-eq-bars');
    if (bar && lbl) {
      if (!label || label === 'None') {
        bar.classList.add('hidden');
        lbl.textContent = 'Ready';
      } else {
        bar.classList.remove('hidden');
        lbl.textContent = label;
      }
    }
    if (eq) {
      eq.classList.toggle('is-playing', Boolean(isPlaying));
    }
  }

  _handleYouTubeError(errorCode) {
    if (this._activePresetId) {
      this._ytFallbackTried.add(this._activePresetId);
      const nextFallback = getNextFallbackPreset(this._activePresetId, this._ytFallbackTried);
      if (nextFallback) {
        this._ytFallbackTried.add(nextFallback.id);
        if (window.showToast) {
          window.showToast(`Stream unavailable — switching to ${nextFallback.label}`);
        }
        this.searchStudyMusic(nextFallback.url, nextFallback.label, { isFallback: true });
        return;
      }
    }
    const msg = getYouTubeErrorMessage(errorCode);
    this._showYouTubeError(msg, this._ytNocookieUrl || 'https://www.youtube.com');
    this._ytNocookiePlaying = false;
    this._updateStudyTubeUI(this.currentTrackTitle, false, this._activePresetId);
  }

  _pauseActiveYouTube() {
    if (this.ytPlayer && typeof this.ytPlayer.pauseVideo === 'function') {
      try { this.ytPlayer.pauseVideo(); } catch (e) {}
    }
    if (this._postYouTubeIframeCommand('pauseVideo')) {
      this._ytNocookiePlaying = false;
    }
    this._updateStudyTubeUI(this.currentTrackTitle, false, this._activePresetId);
  }

  _playActiveYouTube() {
    if (this.ytPlayer && typeof this.ytPlayer.playVideo === 'function') {
      try { this.ytPlayer.playVideo(); } catch (e) {}
    }
    if (this._postYouTubeIframeCommand('playVideo')) {
      this._ytNocookiePlaying = true;
    }
    this._updateStudyTubeUI(this.currentTrackTitle, true, this._activePresetId);
  }

  _showYouTubeError(message, externalUrl = 'https://www.youtube.com') {
    const wrapper = document.getElementById('yt-player-wrapper');
    const banner = document.getElementById('yt-player-error-banner');
    const textEl = document.getElementById('yt-player-error-text');
    const extLink = document.getElementById('yt-open-external-link');
    if (wrapper) wrapper.classList.remove('hidden');
    if (textEl) textEl.textContent = message;
    if (extLink) extLink.setAttribute('href', externalUrl || 'https://www.youtube.com');
    if (banner) banner.classList.remove('hidden');
  }

  _hideYouTubeError() {
    const banner = document.getElementById('yt-player-error-banner');
    if (banner) banner.classList.add('hidden');
  }

  _handleYouTubePostMessage(ev) {
    if (!ev || !ev.origin || (!ev.origin.includes('youtube-nocookie.com') && !ev.origin.includes('youtube.com'))) {
      return;
    }
    try {
      const payload = typeof ev.data === 'string' ? JSON.parse(ev.data) : ev.data;
      if (!payload || typeof payload !== 'object') return;
      if (payload.event === 'onError') {
        this._handleYouTubeError(payload.info);
      } else if (payload.event === 'infoDelivery' && payload.info && typeof payload.info.playerState === 'number') {
        const playing = payload.info.playerState === 1;
        this._ytNocookiePlaying = playing;
        if (this.currentMode === 'youtube') {
          this._updateStudyTubeUI(this.currentTrackTitle, playing, this._activePresetId);
        }
      }
    } catch (e) {}
  }

  async searchStudyMusic(query, labelOverride = '', { isFallback = false } = {}) {
    let parsed = this._parseYouTubeInput(query);
    if (!parsed) return;
    if (!isFallback) {
      this._ytFallbackTried.clear();
    }
    const shortsNotice = document.getElementById('study-tube-shorts-notice');
    if (parsed.type === 'shorts_blocked') {
      if (shortsNotice) shortsNotice.classList.remove('hidden');
      if (window.showToast) {
        window.showToast('YouTube Shorts are paused during focus sessions. Paste a full lecture or tutorial link instead.', 4500);
      }
      return;
    }
    if (shortsNotice) shortsNotice.classList.add('hidden');

    if (parsed.type === 'search') {
      const qLower = parsed.query.toLowerCase();
      const matchedPreset = STUDY_TUBE_PRESETS.find((p) =>
        qLower.includes(p.label.toLowerCase()) ||
        p.title.toLowerCase().includes(qLower) ||
        (qLower.includes('lofi') && p.id === 'lofi-girl') ||
        (qLower.includes('classical') && p.id === 'classical') ||
        (qLower.includes('synth') && p.id === 'synthwave') ||
        ((qLower.includes('ambient') || qLower.includes('rain') || qLower.includes('jazz')) && p.id === 'ambient-study')
      );
      if (matchedPreset) {
        parsed = matchedPreset.playlistId
          ? { type: 'playlist', id: matchedPreset.playlistId, label: matchedPreset.label }
          : { type: 'video', id: matchedPreset.videoId, label: matchedPreset.label };
      } else {
        this.stopOtherSources('youtube');
        const ytSearchUrl = `https://www.youtube.com/results?search_query=${encodeURIComponent(parsed.query)}`;
        this._showYouTubeError(
          'Paste a YouTube watch, live, or playlist URL above (or tap a curated Lo-Fi preset below).',
          ytSearchUrl
        );
        return;
      }
    }

    if (parsed.type === 'invalid_url') {
      this.stopOtherSources('youtube');
      this._showYouTubeError(
        'Could not parse that YouTube link. Use a standard watch?v=, youtu.be/, live/, or playlist?list= URL.',
        'https://www.youtube.com'
      );
      return;
    }

    const matchedByPreset = STUDY_TUBE_PRESETS.find((p) =>
      (p.playlistId && parsed.id === p.playlistId) ||
      (p.videoId && parsed.id === p.videoId)
    );
    this._activePresetId = matchedByPreset ? matchedByPreset.id : '';
    if (this._activePresetId) {
      this._ytFallbackTried.add(this._activePresetId);
    }

    this.stopOtherSources('youtube');
    this.currentMode = 'youtube';
    this._hideYouTubeError();

    const wrapper = document.getElementById('yt-player-wrapper');
    const ytContainer = document.getElementById('yt-player-container');
    const nocookieIframe = document.getElementById('study-tube-nocookie-iframe');
    if (wrapper) wrapper.classList.remove('hidden');

    const safeOrigin = (typeof window !== 'undefined' && window.location && /^https?:\/\//i.test(window.location.origin))
      ? window.location.origin
      : '';

    const displayLabel = labelOverride || matchedByPreset?.label || parsed.label;

    if ((parsed.type === 'video' || parsed.type === 'playlist') && nocookieIframe) {
      if (this.ytPlayer && typeof this.ytPlayer.stopVideo === 'function') {
        try { this.ytPlayer.stopVideo(); } catch (e) {}
      }
      if (ytContainer) ytContainer.classList.add('hidden');
      nocookieIframe.classList.remove('hidden');
      // Privacy-enhanced https://www.youtube-nocookie.com/embed/ URL with origin + enablejsapi=1
      const embedSrc = buildYouTubeEmbedUrl(parsed, safeOrigin);
      this._ytNocookieUrl = parsed.type === 'playlist'
        ? `https://www.youtube.com/playlist?list=${encodeURIComponent(parsed.id)}`
        : `https://www.youtube.com/watch?v=${encodeURIComponent(parsed.id)}`;
      this._ytNocookiePlaying = true;
      nocookieIframe.setAttribute('src', embedSrc);
      this.setNowListening(displayLabel, true);
      this._updateStudyTubeUI(displayLabel, true, this._activePresetId);
      return;
    }

    if (nocookieIframe) {
      nocookieIframe.setAttribute('src', 'about:blank');
      nocookieIframe.classList.add('hidden');
    }
    if (ytContainer) ytContainer.classList.remove('hidden');

    const loadTarget = (player) => {
      if (parsed.type === 'video' && typeof player.loadVideoById === 'function') {
        player.loadVideoById(parsed.id);
      } else if (parsed.type === 'playlist' && typeof player.loadPlaylist === 'function') {
        player.loadPlaylist({ listType: 'playlist', list: parsed.id });
      }
    };

    const YT = await this._ensureYouTubeApi();
    if (!this.ytPlayer) {
      this.ytPlayer = new YT.Player('yt-player-container', {
        height: '180',
        width: '100%',
        host: 'https://www.youtube-nocookie.com',
        playerVars: {
          autoplay: 1,
          playsinline: 1,
          rel: 0,
          modestbranding: 1,
          ...(safeOrigin ? { origin: safeOrigin } : {})
        },
        events: {
          onReady: (e) => {
            e.target.setVolume(Math.round(this.volume * 100));
            loadTarget(e.target);
          },
          onError: (e) => {
            this._handleYouTubeError(e?.data);
          }
        }
      });
    } else {
      loadTarget(this.ytPlayer);
    }

    this.setNowListening(labelOverride || parsed.label, true);
  }

  // Free Official Spotify Embeds (Zero API Key)
  parseSpotifyEmbedUrl(input) {
    const clean = String(input || '').trim();
    if (!clean) return null;
    // Match open.spotify.com/{track|playlist|album|episode}/{id} or spotify:{type}:{id}
    const urlMatch = clean.match(/open\.spotify\.com\/(?:intl-[a-z]+\/)?(track|playlist|album|episode)\/([a-zA-Z0-9]+)/i);
    if (urlMatch) {
      return {
        type: urlMatch[1].toLowerCase(),
        id: urlMatch[2],
        embedUrl: `https://open.spotify.com/embed/${urlMatch[1].toLowerCase()}/${urlMatch[2]}?utm_source=generator&theme=0`
      };
    }
    const uriMatch = clean.match(/^spotify:(track|playlist|album|episode):([a-zA-Z0-9]+)$/i);
    if (uriMatch) {
      return {
        type: uriMatch[1].toLowerCase(),
        id: uriMatch[2],
        embedUrl: `https://open.spotify.com/embed/${uriMatch[1].toLowerCase()}/${uriMatch[2]}?utm_source=generator&theme=0`
      };
    }
    return null;
  }

  loadSpotifyEmbed(urlOrUri, labelOverride = '') {
    const parsed = this.parseSpotifyEmbedUrl(urlOrUri);
    if (!parsed) return false;

    this.stopOtherSources('spotify');
    this.currentMode = 'spotify';

    const wrapper = document.getElementById('spotify-embed-wrapper');
    const iframe = document.getElementById('spotify-embed-iframe');
    if (iframe) {
      iframe.height = (parsed.type === 'track' || parsed.type === 'episode') ? '152' : '352';
      iframe.setAttribute('src', parsed.embedUrl);
    }
    if (wrapper) wrapper.classList.remove('hidden');

    const label = labelOverride || `Spotify ${parsed.type}`;
    this.setNowListening(label, true);
    return true;
  }

  clearSpotifyEmbed() {
    this.stopOtherSources('');
    this.currentMode = 'none';
    this.setNowListening('None', true);
  }

  toggleYouTubePlayPause() {
    if (this.ytPlayer && typeof this.ytPlayer.getPlayerState === 'function') {
      const state = this.ytPlayer.getPlayerState();
      if (state === 1) {
        this.ytPlayer.pauseVideo();
        this._updateStudyTubeUI(this.currentTrackTitle, false, this._activePresetId);
      } else {
        this.ytPlayer.playVideo();
        this._updateStudyTubeUI(this.currentTrackTitle, true, this._activePresetId);
      }
      return;
    }
    if (this._ytNocookiePlaying) {
      if (this._postYouTubeIframeCommand('pauseVideo')) {
        this._ytNocookiePlaying = false;
        this._updateStudyTubeUI(this.currentTrackTitle, false, this._activePresetId);
      }
    } else if (this._postYouTubeIframeCommand('playVideo')) {
      this._ytNocookiePlaying = true;
      this._updateStudyTubeUI(this.currentTrackTitle, true, this._activePresetId);
    }
  }

  nextYouTubeTrack() {
    if (this.ytPlayer && typeof this.ytPlayer.nextVideo === 'function') {
      this.ytPlayer.nextVideo();
      return;
    }
    if (!this._postYouTubeIframeCommand('nextVideo')) {
      // Cycle to next curated Lo-Fi / Ambient preset
      const currentIdx = STUDY_TUBE_PRESETS.findIndex((p) =>
        p.id === this._activePresetId ||
        (p.playlistId && this._ytNocookieUrl.includes(p.playlistId)) ||
        (p.videoId && this._ytNocookieUrl.includes(p.videoId))
      );
      const nextPreset = STUDY_TUBE_PRESETS[(currentIdx + 1) % STUDY_TUBE_PRESETS.length];
      if (nextPreset) {
        this.searchStudyMusic(nextPreset.url, nextPreset.label);
      }
    }
  }

  setYouTubeVolume(vol0to100) {
    const v = Math.max(0, Math.min(100, Number(vol0to100) || 60));
    if (this.ytPlayer && typeof this.ytPlayer.setVolume === 'function') {
      this.ytPlayer.setVolume(v);
    }
    this._postYouTubeIframeCommand('setVolume', [v]);
  }

  fadeOutAndStop(durationMs = 800) {
    if (!this.isPlaying) {
      this.clearStudyMusic();
      return;
    }
    if (this.gainNode && this.audioCtx) {
      try {
        const now = this.audioCtx.currentTime;
        const sec = Math.max(0.15, durationMs / 1000);
        this.gainNode.gain.cancelScheduledValues(now);
        this.gainNode.gain.setValueAtTime(this.gainNode.gain.value, now);
        this.gainNode.gain.linearRampToValueAtTime(0.0001, now + sec);
      } catch (e) {}
    }
    if (this._fadeStopTimer) clearTimeout(this._fadeStopTimer);
    this._fadeStopTimer = setTimeout(() => {
      this._fadeStopTimer = null;
      this.clearStudyMusic();
      if (this.gainNode && this.audioCtx) {
        try {
          this.gainNode.gain.setValueAtTime(this.volume * 0.4, this.audioCtx.currentTime);
        } catch (e) {}
      }
    }, durationMs);
  }

  clearStudyMusic() {
    this.stopNoise();
    if (this.ytPlayer && typeof this.ytPlayer.stopVideo === 'function') {
      try { this.ytPlayer.stopVideo(); } catch (e) {}
    }
    const nocookieIframe = document.getElementById('study-tube-nocookie-iframe');
    if (nocookieIframe) {
      nocookieIframe.setAttribute('src', 'about:blank');
      nocookieIframe.classList.add('hidden');
    }
    this._ytNocookiePlaying = false;
    this._ytNocookieUrl = '';
    this._activePresetId = '';
    this._ytFallbackTried.clear();
    this._hideYouTubeError();
    const wrapper = document.getElementById('yt-player-wrapper');
    if (wrapper) wrapper.classList.add('hidden');
    this._updateStudyTubeUI('None', false, '');
    if (this.currentMode === 'youtube') this.currentMode = 'none';
    this.setNowListening('None', true);
  }

  // User sets external audio (e.g. YouTube Music, Lofi Stream)
  setCustomStudyTrack(trackTitle, isStudyApproved = true) {
    this.stopNoise();
    this.currentMode = 'custom';
    this.setNowListening(trackTitle || 'Lofi Study Beats', isStudyApproved);
  }

  // Update local HUD and broadcast to peer mesh
  setNowListening(trackName, isStudyApproved = true) {
    this.currentTrackTitle = trackName;

    // Update local HUD badge
    const localListeningBadge = document.getElementById('local-listening-badge');
    if (localListeningBadge) {
      if (!trackName || trackName === 'None') {
        localListeningBadge.classList.add('hidden');
      } else {
        localListeningBadge.classList.remove('hidden');
        localListeningBadge.innerHTML = `🎧 ${this.escapeHtml(trackName)}`;
        if (isStudyApproved) {
          localListeningBadge.className = 'listening-badge study-approved';
        } else {
          localListeningBadge.className = 'listening-badge non-study-warning';
        }
      }
    }

    // Sync { nowPlaying } to participant doc in Firestore + broadcast to peers
    const nowPlayingVal = (!trackName || trackName === 'None') ? '' : String(trackName).slice(0, 80);
    if (window.WebRTCRoom && window.WebRTCRoom.roomId && window.WebRTCRoom.peerId && window.FirebaseSync && window.FirebaseSync.updateParticipantNowPlaying) {
      window.FirebaseSync.updateParticipantNowPlaying(window.WebRTCRoom.roomId, window.WebRTCRoom.peerId, nowPlayingVal);
    }

    // Broadcast to peers
    if (window.WebRTCRoom) {
      window.WebRTCRoom.broadcastData({
        type: 'NOW_LISTENING',
        nowPlaying: nowPlayingVal,
        userId: (window.Leaderboard && window.Leaderboard.currentUser.uid) || 'me',
        trackTitle: trackName,
        isStudyApproved: isStudyApproved
      });
    }
  }

  escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
  }
}

try {
  window.StudyNoise = new StudyNoiseManager();
} catch (err) {
  console.error('[ErrorBoundary] StudyNoise init failed:', err);
}
