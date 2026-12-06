/**
 * LOCKED-IN: WebRTC Peer-Pair Signaling & Video Mesh Architecture
 * Deterministic Peer-Pair Signaling over Firestore (with Local BroadcastChannel fallback)
 * Full Android ↔ PC video & screen mesh with zero black-feed race conditions.
 */

import { requestMediaStream, updateParentRoomMetadataSafely } from './room-join-helpers.js';
import { promiseWithTimeout, CREATE_ROOM_TIMEOUT_MS } from './create-room-flow.js';

const VIDEO_QUALITY_PRESETS = {
  '1080p60': { width: 1920, height: 1080, fps: 60, maxBitrate: 3000000 },
  '720p60':  { width: 1280, height: 720,  fps: 60, maxBitrate: 1800000 },
  '540p':    { width: 960,  height: 540,  fps: 24, maxBitrate: 800000 },
  '480p':    { width: 640,  height: 480,  fps: 20, maxBitrate: 550000 },
  '360p':    { width: 480,  height: 360,  fps: 15, maxBitrate: 300000 }
};
const AUTO_QUALITY_TIERS = ['540p', '480p', '360p'];

export function buildLocalMicConstraints(audioDeviceId = null) {
  const constraints = {
    echoCancellation: true,
    noiseSuppression: true,
    autoGainControl: false
  };
  if (audioDeviceId) {
    constraints.deviceId = { exact: audioDeviceId };
  }
  return constraints;
}

export function teardownFailedPeer(peers, remotePeerId, peerObj) {
  try { peerObj?.unsubsConn?.(); } catch (e) {}
  try { peerObj?.unsubsCand?.(); } catch (e) {}
  try { peerObj?.pc?.close(); } catch (e) {}
  if (peers.get(remotePeerId) === peerObj) peers.delete(remotePeerId);
}

class WebRTCRoomManager {
  constructor() {
    this.peerId = null;
    this.roomId = null;
    this.cleanRoom = null;
    this.isHost = false;
    this.isPrivate = false;
    this.visibility = 'public';
    this.localOnlyRoom = false;
    this.passcode = null;

    // Streams
    this.rawCamStream = null;
    this.localCamStream = null;
    this.localScreenStream = null;
    this.isDualFeedActive = false;
    this.isCamSwapped = false;
    this.isScreenSharing = false;
    this.isCameraPrivacyActive = true;
    this.maxVideoPeers = 5; // Cap at 5 remote video streams (6 total visible tiles) for low-end stability
    this.allRoomParticipants = new Map();

    // Live Video Background Filters
    this.activeVideoFilter = localStorage.getItem('lockedin_video_filter') || 'none';
    this._filterCanvas = null;
    this._filterCtx = null;
    this._filterVideoEl = null;
    this._filterStream = null;
    this._filterLoopId = null;
    this._selfieSegmentation = null;
    this._selfieSegLoading = false;
    this._latestSegMask = null;

    // Active Peer connections: remotePeerId -> { pc, connectionId, isCaller, participant, candidateQueue, stream, unsubsConn, unsubsCand }
    this.peers = new Map();
    this.syncHandlers = new Set();
    this.maxRoomCapacity = 8;

    // Audio & Status (Discord-grade: release hardware mic when muted so Hi-Fi music works!)
    this.isMicMuted = true;
    this._liveMicTrack = null;
    this._silentAudioTrack = null;
    this.isHandRaised = false;
    this.wakeLock = null;
    this._wakeLockListener = null;

    // RTC Configuration with STUN & open TURN fallbacks
    this.rtcConfig = {
      iceServers: [
        { urls: 'stun:stun.l.google.com:19302' },
        { urls: 'stun:stun1.l.google.com:19302' },
        { urls: 'stun:stun.cloudflare.com:3478' },
        { urls: 'stun:global.stun.twilio.com:3478' },
        { urls: 'turn:openrelay.metered.ca:80', username: 'openrelayproject', credential: 'openrelayproject' },
        { urls: 'turn:openrelay.metered.ca:443?transport=tcp', username: 'openrelayproject', credential: 'openrelayproject' },
        { urls: 'turns:openrelay.metered.ca:443?transport=tcp', username: 'openrelayproject', credential: 'openrelayproject' },
        { urls: 'turn:standard.relay.metered.ca:80', username: 'openrelayproject', credential: 'openrelayproject' },
        { urls: 'turn:standard.relay.metered.ca:443?transport=tcp', username: 'openrelayproject', credential: 'openrelayproject' }
      ],
      iceCandidatePoolSize: 6,
      bundlePolicy: 'max-bundle',
      rtcpMuxPolicy: 'require'
    };

    // Subscriptions & intervals
    this.unsubscribeParticipants = null;
    this.pingInterval = null;
    this.adaptiveQualityInterval = null;
    this.videoQualityMode = localStorage.getItem('lockedin_video_quality') || 'auto';
    const isLowCpuInit = ('ontouchstart' in window) || (navigator.maxTouchPoints > 0) || window.innerWidth < 768 || (navigator.hardwareConcurrency && navigator.hardwareConcurrency <= 4);
    this._autoQualityTierIndex = isLowCpuInit ? 1 : 0; // Start at 480p on mobile/low-CPU, 540p max on PC
    this._healthyStatsCount = 0;
    this.isStandbyCam = false;
  }

  onSyncMessage(handler) {
    if (typeof handler !== 'function') return () => {};
    this.syncHandlers.add(handler);
    return () => this.syncHandlers.delete(handler);
  }

  broadcastSync(payload) {
    let sent = 0;
    const message = JSON.stringify({ type: 'lockedin-sync', payload });
    for (const peer of this.peers.values()) {
      const channel = peer.syncChannel;
      if (channel?.readyState === 'open' && channel.bufferedAmount < 256 * 1024) {
        try { channel.send(message); sent++; } catch {}
      }
    }
    return sent;
  }

  _attachSyncChannel(peerObj, channel) {
    if (!peerObj || !channel || (channel.label && channel.label !== 'lockedin-sync')) return;
    peerObj.syncChannel = channel;
    channel.onmessage = (event) => {
      try {
        const message = JSON.parse(event.data);
        if (message?.type !== 'lockedin-sync') return;
        for (const handler of this.syncHandlers) handler(message.payload, peerObj);
      } catch (error) { console.warn('[WebRTC] Ignoring invalid sync payload:', error); }
    };
  }

  // Generate a zero-CPU muted silent audio track (no active oscillator)
  createSilentAudioTrack() {
    try {
      const AudioCtx = window.AudioContext || window.webkitAudioContext;
      if (!AudioCtx) return null;
      if (!this._silentAudioCtx) {
        this._silentAudioCtx = new AudioCtx();
      }
      const ctx = this._silentAudioCtx;
      const gain = ctx.createGain();
      gain.gain.value = 0;
      const dst = ctx.createMediaStreamDestination();
      gain.connect(dst);
      const track = dst.stream.getAudioTracks()[0];
      if (track) track.enabled = false;
      return track;
    } catch (e) {
      return null;
    }
  }

  ensureAudioTrack(stream) {
    if (!stream) return stream;
    if (stream.getAudioTracks().length === 0) {
      const silentTrack = this.createSilentAudioTrack();
      if (silentTrack) stream.addTrack(silentTrack);
    }
    return stream;
  }

  // Outgoing stream that peers receive (Screen share if sharing, else Camera)
  getOutgoingStream() {
    if (this.isScreenSharing && this.localScreenStream && this.localScreenStream.active) {
      const combined = new MediaStream();
      const screenVidTrack = this.localScreenStream.getVideoTracks()[0];
      if (screenVidTrack) combined.addTrack(screenVidTrack);

      const audioTrack = this.localCamStream && this.localCamStream.getAudioTracks()[0];
      if (audioTrack) {
        combined.addTrack(audioTrack);
      } else {
        const silent = this.createSilentAudioTrack();
        if (silent) combined.addTrack(silent);
      }
      return combined;
    }

    return this.ensureAudioTrack(this.localCamStream);
  }

  // Hot-replace outgoing video track on all connected peers with zero reload
  replaceOutgoingVideoTrack(newTrack) {
    if (!newTrack) return;
    this.peers.forEach((peerObj) => {
      if (peerObj.pc) {
        try {
          const senders = peerObj.pc.getSenders();
          const videoSender = senders.find(s => s.track && s.track.kind === 'video');
          if (videoSender) {
            videoSender.replaceTrack(newTrack).catch(err => {
              console.warn('[WebRTC] replaceTrack error:', err);
            });
          }
        } catch (e) {
          console.warn('[WebRTC] getSenders error:', e);
        }
      }
    });
  }

  // Initialize Local Media Streams — Camera-Off Default Join (no getUserMedia until user turns Cam/Mic on)
  async initLocalMedia({ mode, videoDeviceId, audioDeviceId, requestCamera = false }) {
    const mediaDevices = typeof navigator !== 'undefined' ? navigator.mediaDevices : null;
    const isMobile = ('ontouchstart' in window) || (typeof navigator !== 'undefined' && navigator.maxTouchPoints > 0) || window.innerWidth < 768;
    const isBatterySaver = localStorage.getItem('lockedin_battery_saver') === 'true';
    const maxFps = isBatterySaver ? 12 : 20;
    this.isDualFeedActive = (mode === 'dual') && !isMobile;

    const camConstraints = {
      video: videoDeviceId
        ? { deviceId: { exact: videoDeviceId }, width: { ideal: 480 }, height: { ideal: 360 }, frameRate: { ideal: 15, max: maxFps } }
        : { facingMode: 'user', width: { ideal: 480 }, height: { ideal: 360 }, frameRate: { ideal: 15, max: maxFps } },
      audio: false // Do NOT lock OS mic hardware on join — keeps Spotify/YT Music in Hi-Fi stereo!
    };

    const name = localStorage.getItem('lockedin_display_name') || 'Scholar';
    if (!requestCamera) {
      this.isStandbyCam = true;
      this.isCameraPrivacyActive = true;
      this.localCamStream = this.createFallbackAvatarStream(name);
    } else {
      this.isStandbyCam = false;
      try {
        const { stream, error } = await requestMediaStream(mediaDevices, camConstraints);
        if (error) throw error;
        this.localCamStream = stream;
        this.isCameraPrivacyActive = false;
      } catch (e1) {
        console.warn('[WebRTC] getUserMedia failed:', e1);
        this.isStandbyCam = true;
        this.isCameraPrivacyActive = true;
        this.localCamStream = this.createFallbackAvatarStream(name);
        if (window.showToast) {
          window.showToast('📷 No camera detected — joined in Desk-Less / Audio mode', 4000);
        }
      }
    }

    this._setAudioSessionMode('playback');
    this.ensureAudioTrack(this.localCamStream);
    const initVidTrack = this.localCamStream && this.localCamStream.getVideoTracks()[0];
    if (initVidTrack && 'contentHint' in initVidTrack) initVidTrack.contentHint = 'motion';
    this.rawCamStream = this.localCamStream;
    this._updateMicButtonUI(true);
    this._syncCamVerifiedUI();

    // Apply saved camera background filter if enabled
    if (this.activeVideoFilter && this.activeVideoFilter !== 'none') {
      await this.setVideoFilter(this.activeVideoFilter);
    }

    // 2. If Dual Feed requested on desktop, request Screen Share
    if (this.isDualFeedActive) {
      try {
        if (mediaDevices && typeof mediaDevices.getDisplayMedia === 'function') {
          this.localScreenStream = await mediaDevices.getDisplayMedia({
            video: { cursor: 'always' },
            audio: false
          });

          this.isScreenSharing = true;

          this.localScreenStream.getVideoTracks()[0].onended = () => {
            this.stopScreenShare();
            if (window.TriggerEngine) {
              window.TriggerEngine.triggerCandidate('SCREEN_OFF_MID_SESSION', 'Screen sharing was ended!');
            }
          };
        } else {
          this.isDualFeedActive = false;
        }
      } catch (screenErr) {
        console.warn('[WebRTC] Screen share declined or cancelled:', screenErr);
        this.isDualFeedActive = false;
      }
    }

    // Attach to DOM
    const localCamVideo = document.getElementById('local-cam-video');
    const localScreenVideo = document.getElementById('local-screen-video');
    const pipWrapper = document.getElementById('local-pip-wrapper');
    const pipSwapBtn = document.getElementById('btn-pip-swap');
    const screenBtn = document.getElementById('toggle-screen-btn');

    if (this.isDualFeedActive && this.localScreenStream) {
      if (localScreenVideo) {
        localScreenVideo.srcObject = this.localScreenStream;
        localScreenVideo.muted = true;
        localScreenVideo.playsInline = true;
        localScreenVideo.play().catch(e => console.log(e));
      }
      if (localCamVideo && this.localCamStream) {
        localCamVideo.srcObject = this.localCamStream;
        localCamVideo.muted = true;
        localCamVideo.playsInline = true;
        localCamVideo.play().catch(e => console.log(e));
      }
      if (pipWrapper) pipWrapper.style.display = 'block';
      if (pipSwapBtn) pipSwapBtn.style.display = 'inline-flex';
      if (screenBtn) {
        screenBtn.innerHTML = `<span>${window.iconSvg ? window.iconSvg('square') : ''} Stop Sharing</span>`;
        screenBtn.className = 'control-btn screen-active';
      }
    } else {
      if (localScreenVideo && this.localCamStream) {
        localScreenVideo.srcObject = this.localCamStream;
        localScreenVideo.muted = true;
        localScreenVideo.playsInline = true;
        localScreenVideo.play().catch(e => console.log(e));
      }
      if (pipWrapper) pipWrapper.style.display = 'none';
      if (pipSwapBtn) pipSwapBtn.style.display = 'none';
      if (screenBtn) {
        screenBtn.innerHTML = `<span>${window.iconSvg ? window.iconSvg('monitor') : ''} Share Screen</span>`;
        screenBtn.className = 'control-btn';
      }
    }

    this.updateTileLayout();
    return true;
  }

  createFallbackAvatarStream(displayName) {
    try {
    const canvas = document.createElement('canvas');
    canvas.width = 320;
    canvas.height = 240;
    const ctx = canvas.getContext('2d');
    if (!ctx) return null;

    const draw = () => {
      ctx.fillStyle = '#0f172a';
      ctx.fillRect(0, 0, canvas.width, canvas.height);

      const grad = ctx.createLinearGradient(80, 50, 240, 190);
      grad.addColorStop(0, '#3b82f6');
      grad.addColorStop(1, '#8b5cf6');
      ctx.fillStyle = grad;
      ctx.beginPath();
      ctx.arc(160, 96, 38, 0, Math.PI * 2);
      ctx.fill();

      ctx.font = '32px sans-serif';
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';
      ctx.fillText('🎓', 160, 96);

      ctx.fillStyle = '#f8fafc';
      ctx.font = 'bold 16px sans-serif';
      ctx.fillText(displayName || 'Scholar', 160, 158);

      ctx.fillStyle = '#94a3b8';
      ctx.font = '11px sans-serif';
      ctx.fillText('LOCKED IN (Standby Cam)', 160, 182);
    };

    draw();
    return canvas.captureStream ? canvas.captureStream(1) : null;
    } catch (err) {
      console.warn('[WebRTC] Standby avatar stream unavailable:', err);
      return null;
    }
  }

  // =========================================================
  // ROOM JOINING & PEER-PAIR ORCHESTRATION
  // =========================================================

  async joinStudyRoom(requestedRoomId, isPrivate = false, passcode = null, options = {}) {
    if (this._isJoining || this._isLeaving || this.roomId) {
      console.warn('[WebRTC] Join already in progress, leaving, or active; ignoring duplicate tap.');
      return false;
    }
    const cleanRoom = window.normalizeRoomCode
      ? window.normalizeRoomCode(requestedRoomId, '')
      : String(requestedRoomId || '').trim().toUpperCase().replace(/[^A-Z0-9_-]/g, '').slice(0, 24);
    if (!cleanRoom) {
      throw new Error('Missing or invalid room code.');
    }
    this._isJoining = true;

    try {
      this.roomId = cleanRoom;
      this.cleanRoom = cleanRoom;
      this.isPrivate = !!isPrivate;
      this.visibility = this.isPrivate ? 'private' : 'public';
      this.localOnlyRoom = !!options.forceLocal;
      this.passcode = passcode ? String(passcode).trim() : null;

      // Stable per-tab Peer ID (prevents duplicate participant docs if re-triggered)
      let tabPeerId = sessionStorage.getItem('lockedin_tab_peer_id');
      if (!tabPeerId) {
        tabPeerId = 'p_' + Math.random().toString(36).substring(2, 9);
        sessionStorage.setItem('lockedin_tab_peer_id', tabPeerId);
      }
      this.peerId = tabPeerId;
      console.log(`[WebRTC] Joining Room: ${cleanRoom} as Peer: ${this.peerId}`);

    // Update Room Code & Share Bar
    this.renderRoomCodeBar();
    this.requestWakeLock();

    const callSign = window.FirebaseSync?.currentUser?.callSign || window.FirebaseSync?.currentUser?.displayName || localStorage.getItem('lockedin_display_name') || 'Scholar_' + this.peerId.slice(-4);
    this.updateLocalAvatarDisplay(callSign);
    const isVerified = !!(window.FirebaseSync?.currentUser && !window.FirebaseSync.currentUser.isAnonymous && window.FirebaseSync.currentUser.isVerified);

    // v1.6.1.11: Auth must resolve to a uid before any room/participant read or write.
    if (!this.localOnlyRoom && window.FirebaseSync?.ensureAuth) {
      try {
        await promiseWithTimeout(
          window.FirebaseSync.ensureAuth(),
          CREATE_ROOM_TIMEOUT_MS,
          'Firebase Auth timed out while joining the room.'
        );
      } catch (authErr) {
        console.warn('[WebRTC] Auth not ready before room join:', authErr?.code || authErr?.message || authErr);
        this.localOnlyRoom = true;
      }
    }

    // 1. Write Presence to rooms/{roomId}/participants/{peerId} (brief 1x retry on transient error)
    const presencePayload = {
      callSign: callSign,
      displayName: callSign,
      cameraMode: this.isDualFeedActive ? 'dual' : 'single',
      isVerified: isVerified,
      profileSummary: window.LockedInProfile?.getProfileSummary?.() || null
    };
    if (!this.localOnlyRoom) {
      try {
        if (!window.FirebaseSync?.setParticipantPresence) throw new Error('Cloud presence unavailable');
        await promiseWithTimeout(
          window.FirebaseSync.setParticipantPresence(this.roomId, this.peerId, presencePayload),
          CREATE_ROOM_TIMEOUT_MS,
          'Firebase room presence timed out.'
        );
      } catch (firstErr) {
        console.warn('[WebRTC] Cloud presence unavailable; continuing locally:', firstErr);
        this.localOnlyRoom = true;
        window.RoomHealth?.recordError?.('participant-write', firstErr);
      }
    }

    if (this.localOnlyRoom) {
      this.allRoomParticipants = new Map([[this.peerId, presencePayload]]);
      this.updateGridLayout();
      window.StudyWhiteboard?.attachRoom?.(this.roomId, this.peerId, true);
      return true;
    }

    // 2. Start Room & Participant Heartbeat Ping (throttled to 60s when tab hidden or Battery Saver ON)
    const scheduleHeartbeat = () => {
      if (this.pingInterval) clearInterval(this.pingInterval);
      const isBatterySaver = localStorage.getItem('lockedin_battery_saver') === 'true';
      const intervalMs = (document.hidden || isBatterySaver) ? 60000 : 20000;
      this.pingInterval = setInterval(() => {
        if (!this.roomId || !this.peerId) return;
        Promise.resolve().then(() => updateParentRoomMetadataSafely(
          () => window.FirebaseSync.pingRoom(this.roomId, 1 + Math.max(this.peers.size, this.allRoomParticipants.size), this.cleanRoom === 'MAIN-STUDY-HALL'),
          (err) => console.warn('[WebRTC] Room heartbeat metadata skipped (non-fatal):', err?.code || err?.message || err)
        ));
        Promise.resolve().then(() => window.FirebaseSync.updateParticipantHeartbeat(this.roomId, this.peerId)).then((ok) => { if (ok === false) this._handleRoomSyncFailure(new Error('Participant heartbeat was rejected')); }).catch((err) => this._handleRoomSyncFailure(err));
      }, intervalMs);
    };
    scheduleHeartbeat();
    if (this._visibilityThrottleHandler) {
      document.removeEventListener('visibilitychange', this._visibilityThrottleHandler);
    }
    this._visibilityThrottleHandler = () => {
      document.body.classList.toggle('tab-hidden-paused', document.hidden);
      if (this.roomId) scheduleHeartbeat();
    };
    document.addEventListener('visibilitychange', this._visibilityThrottleHandler);
    await updateParentRoomMetadataSafely(
      () => promiseWithTimeout(
        window.FirebaseSync.pingRoom(this.roomId, 1, this.cleanRoom === 'MAIN-STUDY-HALL'),
        CREATE_ROOM_TIMEOUT_MS,
        'Firebase room metadata timed out.'
      ),
      (err) => console.warn('[WebRTC] Parent room metadata update skipped (non-fatal):', err?.code || err?.message || err)
    );

    // Clean up own participant presence if browser tab actually unloads (never on beforeunload/deep-link)
    if (this._unloadHandler) {
      window.removeEventListener('pagehide', this._unloadHandler);
    }
    this._unloadHandler = (ev) => {
      if (ev && ev.persisted) return;
      if (Date.now() - (window.__LOCKEDIN_DEEPLINK_AT__ || 0) < 1500) return;
      if (this.roomId && this.peerId) {
        Promise.resolve(window.FirebaseSync.removeParticipantPresence(this.roomId, this.peerId, false)).catch((err) => this._handleRoomSyncFailure(err));
      }
    };
    window.addEventListener('pagehide', this._unloadHandler);

    // 3. Listen to Participants & Negotiate Peer-Pairs
    this.unsubscribeParticipants = window.FirebaseSync.listenToParticipants(this.roomId, (participants) => {
      this.handleParticipantsUpdate(participants);
    }, (err) => this._handleRoomSyncFailure(err));

    // 4. Listen to Room Events
    this.unsubscribeEvents = window.FirebaseSync.listenToRoomEvents(this.roomId, (event) => {
      if (event && event.type) this.handleIncomingData(event, event.payload?.senderPeerId || event.senderId);
    }, (err) => this._handleRoomSyncFailure(err));

    // 5. Synchronized Room Pomodoro listener
    if (window.FirebaseSync.listenToRoom) {
      this.unsubscribeRoomDoc = window.FirebaseSync.listenToRoom(this.roomId, (roomData) => {
        if (window.StudyTimer && window.StudyTimer.syncFromRoomDoc) {
          window.StudyTimer.syncFromRoomDoc(roomData);
        }
      }, (err) => console.warn('[WebRTC] Room metadata listener unavailable (non-fatal):', err?.code || err?.message || err));
    }

      this.updateGridLayout();
      window.StudyWhiteboard?.attachRoom?.(this.roomId, this.peerId, this.localOnlyRoom);
      if (this.videoQualityMode === 'auto') {
        this.startAdaptiveQualityMonitor();
      } else {
        this.applyVideoQualityPreset(this.videoQualityMode);
      }
      return true;
    } finally {
      this._isJoining = false;
    }
  }

  renderRoomCodeBar() {
    const codeText = document.getElementById('active-room-code-text');
    if (codeText) codeText.textContent = this.roomId;

    const shareBar = document.getElementById('room-code-share-bar');
    if (shareBar) shareBar.classList.remove('hidden');

    const badge = document.getElementById('room-id-badge');
    if (badge) {
      badge.innerHTML = `ROOM: <strong>${this.escapeHtml(this.roomId)}</strong>`;
      badge.style.borderColor = 'rgba(59, 130, 246, 0.4)';
    }
  }

  _handleRoomSyncFailure(err) {
    const wasLocalOnly = this.localOnlyRoom;
    console.warn('[WebRTC] Room sync failed; switching to local mode:', err);
    this.localOnlyRoom = true;
    window.RoomHealth?.recordError?.('room-sync', err);
    this.unsubscribeParticipants?.();
    this.unsubscribeEvents?.();
    this.unsubscribeRoomDoc?.();
    this.unsubscribeParticipants = this.unsubscribeEvents = this.unsubscribeRoomDoc = null;
    this.allRoomParticipants = new Map(this.peerId ? [[this.peerId, { peerId: this.peerId }]] : []);
    this.updateGridLayout();
    if (!wasLocalOnly) {
      window.showToast?.('Joined in local mode — publish Firestore rules for live multiplayer', 5000);
      window.StudyGhost?.toggle?.(true);
    }
  }

  // Deterministic Peer-Pair Signaling:
  // For any pair (peerA, peerB): smaller ID initiates offer, larger ID answers.
  handleParticipantsUpdate(participants) {
    if (!Array.isArray(participants)) return;

    const myUid = window.FirebaseSync?.auth?.currentUser?.uid || window.FirebaseSync?.currentUser?.uid || null;
    const activeRemoteIds = new Set();

    // Deduplicate by userId so the same person never appears 3-4 times
    const dedupedByUser = new Map();
    participants.forEach((p) => {
      const remotePeerId = p.peerId;
      if (!remotePeerId || remotePeerId === this.peerId) return;
      if (myUid && p.userId && p.userId === myUid) return; // Never show self as a remote tile

      const uidKey = p.userId || remotePeerId;
      const existing = dedupedByUser.get(uidKey);
      const pTime = p.lastHeartbeat?.toMillis ? p.lastHeartbeat.toMillis() : (p.lastSeen?.toMillis ? p.lastSeen.toMillis() : 0);
      const eTime = existing ? (existing.lastHeartbeat?.toMillis ? existing.lastHeartbeat.toMillis() : (existing.lastSeen?.toMillis ? existing.lastSeen.toMillis() : 0)) : -1;
      if (!existing || pTime >= eTime) {
        dedupedByUser.set(uidKey, p);
      }
    });

    this.allRoomParticipants.clear();
    const maxCap = (this.cleanRoom === 'MAIN-STUDY-HALL') ? 20 : 8;
    const cappedEntries = Array.from(dedupedByUser.values()).slice(0, maxCap);
    const overflowPresence = [];
    let videoPeerSlots = 0;

    cappedEntries.forEach((p) => {
      const remotePeerId = p.peerId;
      this.allRoomParticipants.set(remotePeerId, p);
      const existingTile = document.getElementById(`tile-${remotePeerId}`);
      if (existingTile) existingTile.__participant = p;

      // Register remote participant on Leaderboard without overwriting points or churning DOM
      const peerUid = p.userId || remotePeerId;
      const peerName = p.callSign || p.displayName || 'Peer';
      const peerSubj = p.deskStatus || 'Deep Work';
      const peerSig = `${peerName}|${peerSubj}|${p.nowPlaying || ''}`;
      this._peerSigCache = this._peerSigCache || new Map();
      const sigChanged = this._peerSigCache.get(remotePeerId) !== peerSig;
      if (sigChanged) {
        this._peerSigCache.set(remotePeerId, peerSig);
        if (window.Leaderboard && window.Leaderboard.upsertPeer) {
          window.Leaderboard.upsertPeer({
            uid: peerUid,
            displayName: peerName,
            subject: peerSubj
          });
        }
      }

      const canNegotiateVideo = this.peers.has(remotePeerId) || videoPeerSlots < this.maxVideoPeers;
      if (canNegotiateVideo) {
        videoPeerSlots += 1;
        activeRemoteIds.add(remotePeerId);

        // Render remote tile immediately so both peers see each other even before video tracks arrive
        const rTile = this.renderRemoteTile(remotePeerId, p);
        if (rTile && sigChanged) {
          const lBadge = rTile.querySelector('.listening-badge');
          if (lBadge) {
            if (p.nowPlaying) {
              lBadge.textContent = `🎵 ${p.nowPlaying}`;
              lBadge.classList.remove('hidden');
            } else {
              lBadge.classList.add('hidden');
            }
          }
        }

        // If we don't already have an active connection with this peer:
        if (!this.peers.has(remotePeerId)) {
          const smallerId = (this.peerId < remotePeerId) ? this.peerId : remotePeerId;
          const largerId = (this.peerId < remotePeerId) ? remotePeerId : this.peerId;
          const connectionId = `${smallerId}_${largerId}`;

          if (this.peerId === smallerId) {
            this.initiateCaller(connectionId, remotePeerId, p);
          } else {
            this.listenAsCallee(connectionId, remotePeerId, p);
          }
        }
      } else {
        overflowPresence.push(p);
      }
    });

    this.renderPresenceCardsStrip(overflowPresence);

    // Cleanup peers that left the room
    this.peers.forEach((peerObj, remoteId) => {
      if (!activeRemoteIds.has(remoteId)) {
        console.log(`[WebRTC] Peer ${remoteId} left. Cleaning up...`);
        this.removeRemotePeer(remoteId);
      }
    });

    this.updateGridLayout();
    this.updateRoomParticipantCount();
  }

  // CALLER: Creates RTCPeerConnection, adds tracks, writes offer, listens for answer & ICE
  async initiateCaller(connectionId, remotePeerId, participantData) {
    const pc = new RTCPeerConnection(this.rtcConfig);
    const peerObj = {
      pc,
      connectionId,
      isCaller: true,
      participant: participantData,
      candidateQueue: [],
      stream: null,
      remoteStream: new MediaStream(),
      answerApplied: false,
      unsubsConn: null,
      unsubsCand: null
    };
    this.peers.set(remotePeerId, peerObj);
    try { this._attachSyncChannel(peerObj, pc.createDataChannel('lockedin-sync', { ordered: true })); } catch (error) { console.warn('[WebRTC] Sync channel unavailable:', error); }

    try {
    pc.oniceconnectionstatechange = () => {
      console.log(`[WebRTC Caller] ICE state (${remotePeerId}):`, pc.iceConnectionState);
      const statusEl = document.querySelector(`#tile-${remotePeerId} .peer-conn-status`);
      if (pc.iceConnectionState === 'connected' || pc.iceConnectionState === 'completed') {
        if (statusEl) statusEl.classList.add('hidden');
        window.RoomHealth?.recordSuccess('peer-connection');
      } else if (pc.iceConnectionState === 'failed' || pc.iceConnectionState === 'disconnected') {
        if (statusEl) {
          statusEl.textContent = '🔄 Reconnecting video...';
          statusEl.classList.remove('hidden');
        }
        if (pc.iceConnectionState === 'failed') {
          window.RoomHealth?.recordError('peer-connection', new Error('ICE connection failed'));
          if (pc.restartIce) {
            try { pc.restartIce(); } catch (e) {}
          }
        }
      }
    };

    // Add local tracks BEFORE offer creation (ensure video transceiver even if cam is still warming up)
    const outStream = this.getOutgoingStream();
    if (outStream && outStream.getVideoTracks().length > 0) {
      outStream.getTracks().forEach(track => pc.addTrack(track, outStream));
    } else {
      if (outStream) outStream.getTracks().forEach(track => pc.addTrack(track, outStream));
      try { pc.addTransceiver('video', { direction: 'sendrecv' }); } catch (e) {}
    }

    // ICE Candidate generation -> send to callerCandidates
    pc.onicecandidate = (event) => {
      if (event.candidate) {
        window.FirebaseSync.addIceCandidate(this.roomId, connectionId, 'caller', event.candidate);
      }
    };

    // Incoming remote track binding with mobile MediaStream fallback
    // Use a single persistent MediaStream per peer to avoid srcObject churn on each track event
    peerObj.remoteStream = peerObj.remoteStream || new MediaStream();
    pc.ontrack = (event) => {
      console.log(`[WebRTC Caller] Track received from ${remotePeerId}:`, event.track.kind);
      if (event.receiver && 'playoutDelayHint' in event.receiver) {
        try { event.receiver.playoutDelayHint = 0; } catch (e) {}
      }
      // Add track to the persistent stream (avoids black frames from srcObject re-assignment)
      if (!peerObj.remoteStream.getTracks().find(t => t.id === event.track.id)) {
        peerObj.remoteStream.addTrack(event.track);
      }
      peerObj.stream = peerObj.remoteStream;
      this.attachRemoteStream(remotePeerId, peerObj.remoteStream, participantData);
    };

    // Listen for Callee's ICE candidates
    peerObj.unsubsCand = window.FirebaseSync.listenToIceCandidates(this.roomId, connectionId, 'callee', (candidate) => {
      this.handleRemoteIceCandidate(remotePeerId, candidate);
    });

    // Create & set local offer
      const offer = await pc.createOffer();
      await pc.setLocalDescription(offer);

      await window.FirebaseSync.writeConnectionOffer(this.roomId, connectionId, {
        // Signaling ids must use participant document ids (peer ids), not Auth UIDs.
        // This keeps the pair key and security-rule participant checks consistent with native.
        callerId: this.peerId,
        calleeId: remotePeerId,
        offer: { type: offer.type, sdp: offer.sdp }
      });

      // Listen for Callee's Answer
      peerObj.unsubsConn = window.FirebaseSync.listenToConnection(this.roomId, connectionId, async (data) => {
        if (data && data.answer && !peerObj.answerApplied && pc.signalingState !== 'stable') {
          peerObj.answerApplied = true;
          console.log(`[WebRTC Caller] Answer received from ${remotePeerId}`);
          try {
            await pc.setRemoteDescription(new RTCSessionDescription(data.answer));
            this.drainCandidateQueue(remotePeerId);
          } catch (err) {
            window.RoomHealth?.recordError('peer-connection', err);
            this.teardownFailedPeer(remotePeerId, peerObj);
          }
        }
      });
    } catch (err) {
      window.RoomHealth?.recordError('peer-connection', err);
      console.error('[WebRTC Caller] Negotiation error:', err);
      this.teardownFailedPeer(remotePeerId, peerObj);
    }
  }

  // CALLEE: Listens for offer on connection doc, creates RTCPeerConnection, adds tracks, writes answer
  listenAsCallee(connectionId, remotePeerId, participantData) {
    const peerObj = {
      pc: null,
      connectionId,
      isCaller: false,
      participant: participantData,
      candidateQueue: [],
      stream: null,
      remoteStream: new MediaStream(),
      unsubsConn: null,
      unsubsCand: null
    };
    this.peers.set(remotePeerId, peerObj);

    peerObj.unsubsConn = window.FirebaseSync.listenToConnection(this.roomId, connectionId, async (data) => {
      if (data && data.offer && (!peerObj.pc || (data.offer.sdp && data.offer.sdp !== peerObj.lastOfferSdp && peerObj.pc.iceConnectionState === 'failed'))) {
        try {
        if (peerObj.pc) {
          try { peerObj.pc.close(); } catch (e) {}
          peerObj.pc = null;
        }
        peerObj.lastOfferSdp = data.offer.sdp || '';
        console.log(`[WebRTC Callee] Offer received from ${remotePeerId}`);
        const pc = new RTCPeerConnection(this.rtcConfig);
        peerObj.pc = pc;
        pc.ondatachannel = (event) => this._attachSyncChannel(peerObj, event.channel);

        // Add local tracks BEFORE answer creation
        const outStream = this.getOutgoingStream();
        if (outStream) {
          outStream.getTracks().forEach(track => pc.addTrack(track, outStream));
        }

        pc.onicecandidate = (event) => {
          if (event.candidate) {
            window.FirebaseSync.addIceCandidate(this.roomId, connectionId, 'callee', event.candidate);
          }
        };

        pc.ontrack = (event) => {
          console.log(`[WebRTC Callee] Track received from ${remotePeerId}:`, event.track.kind);
          if (event.receiver && 'playoutDelayHint' in event.receiver) {
            try { event.receiver.playoutDelayHint = 0; } catch (e) {}
          }
          // Use a single persistent MediaStream per peer to avoid srcObject churn
          peerObj.remoteStream = peerObj.remoteStream || new MediaStream();
          if (!peerObj.remoteStream.getTracks().find(t => t.id === event.track.id)) {
            peerObj.remoteStream.addTrack(event.track);
          }
          peerObj.stream = peerObj.remoteStream;
          this.attachRemoteStream(remotePeerId, peerObj.remoteStream, participantData);
        };

        // Listen for Caller's ICE candidates
        peerObj.unsubsCand = window.FirebaseSync.listenToIceCandidates(this.roomId, connectionId, 'caller', (candidate) => {
          this.handleRemoteIceCandidate(remotePeerId, candidate);
        });

        // Set remote offer, drain early candidates, and reply with answer
        try {
          await pc.setRemoteDescription(new RTCSessionDescription(data.offer));
          this.drainCandidateQueue(remotePeerId);

          const answer = await pc.createAnswer();
          await pc.setLocalDescription(answer);

          await window.FirebaseSync.writeConnectionAnswer(this.roomId, connectionId, {
            answer: { type: answer.type, sdp: answer.sdp }
          });
        } catch (err) {
          window.RoomHealth?.recordError('peer-connection', err);
          console.error('[WebRTC Callee] Answer error:', err);
          this.teardownFailedPeer(remotePeerId, peerObj);
        }
        } catch (err) {
          window.RoomHealth?.recordError('peer-connection', err);
          console.error('[WebRTC Callee] Peer setup error:', err);
          this.teardownFailedPeer(remotePeerId, peerObj);
        }
      }
    });
  }

  // Early ICE Candidate Queuing (prevents dropping early ICE candidates)
  async handleRemoteIceCandidate(remotePeerId, candidateData) {
    const peerObj = this.peers.get(remotePeerId);
    if (!peerObj) return;

    const cand = new RTCIceCandidate(candidateData);
    if (peerObj.pc && peerObj.pc.remoteDescription && peerObj.pc.remoteDescription.type) {
      try {
        await peerObj.pc.addIceCandidate(cand);
      } catch (e) {
        console.warn('[WebRTC] addIceCandidate error:', e);
      }
    } else {
      peerObj.candidateQueue.push(cand);
    }
  }

  async drainCandidateQueue(remotePeerId) {
    const peerObj = this.peers.get(remotePeerId);
    if (!peerObj || !peerObj.pc || !peerObj.pc.remoteDescription) return;

    while (peerObj.candidateQueue && peerObj.candidateQueue.length > 0) {
      const cand = peerObj.candidateQueue.shift();
      try {
        await peerObj.pc.addIceCandidate(cand);
      } catch (e) {
        console.warn('[WebRTC] drain candidate error:', e);
      }
    }
  }

  // Attach Remote MediaStream to Video Tile with Autoplay Fallback
  attachRemoteStream(remotePeerId, stream, participantData) {
    let tile = document.getElementById(`tile-${remotePeerId}`);
    if (!tile) {
      tile = this.renderRemoteTile(remotePeerId, participantData);
    }

    const video = tile.querySelector('.remote-video');
    if (video) {
      // Only reassign srcObject if it changed (prevents black-frame flicker on each track event)
      if (video.srcObject !== stream) {
        video.srcObject = stream;
      }
      video.playsInline = true;
      video.autoplay = true;
      video.muted = true; // MUST be muted for autoplay policy on mobile/Android
      const hideConnStatus = () => {
        if (video.videoWidth > 0) {
          tile.querySelector('.peer-conn-status')?.classList.add('hidden');
        }
      };
      video.onloadeddata = hideConnStatus;
      video.onplaying = hideConnStatus;
      if (stream.getVideoTracks().length > 0 && participantData?.status !== 'CAM_OFF') {
        video.style.opacity = '1';
        tile.querySelector('.tile-avatar-card')?.classList.add('hidden');
      }

      if (!stream._hasAddTrackPlayHook) {
        stream._hasAddTrackPlayHook = true;
        stream.addEventListener('addtrack', () => {
          video.play().catch(() => {});
        });
      }

      video.play().catch(err => {
        console.warn(`[WebRTC] Remote video autoplay blocked for ${remotePeerId}:`, err);
        this.showPlayFallbackOverlay(tile, video);
      });
    }

    // Play remote audio track via dedicated <audio> element (keeps video muted for autoplay reliability)
    const audioEl = tile.querySelector('.remote-audio');
    if (audioEl && stream.getAudioTracks().length > 0) {
      const audioStream = new MediaStream(stream.getAudioTracks());
      if (audioEl.srcObject !== audioStream) {
        audioEl.srcObject = audioStream;
      }
      audioEl.volume = 1.0;
      audioEl.muted = false;
      audioEl.play().catch(() => {
        const unlockRemoteAudio = () => {
          audioEl.play().catch(() => {});
          document.removeEventListener('click', unlockRemoteAudio);
          document.removeEventListener('touchstart', unlockRemoteAudio);
        };
        document.addEventListener('click', unlockRemoteAudio, { once: true, passive: true });
        document.addEventListener('touchstart', unlockRemoteAudio, { once: true, passive: true });
      });
    }

    this.updateGridLayout();
    this.updateRoomParticipantCount();
  }

  showPlayFallbackOverlay(tile, video) {
    let fallback = tile.querySelector('.autoplay-fallback-btn');
    if (!fallback) {
      fallback = document.createElement('button');
      fallback.className = 'autoplay-fallback-btn';
      fallback.innerHTML = '<span>▶ Tap to start video</span>';
      fallback.onclick = () => {
        video.muted = true; // Keep muted — required for mobile autoplay
        video.play().then(() => fallback.remove()).catch(e => console.log(e));
      };
      tile.querySelector('.video-container')?.appendChild(fallback);
    }
  }

  renderRemoteTile(remotePeerId, participantData) {
    const grid = document.getElementById('study-grid');
    if (!grid) return null;

    let tile = document.getElementById(`tile-${remotePeerId}`);
    if (tile) {
      tile.__participant = participantData;
      return tile;
    }

    const callSign = participantData?.callSign || participantData?.displayName || 'Scholar';
    const isVerified = !!participantData?.isVerified;
    const isDeskCam = (participantData?.cameraMode === 'single');

    tile = document.createElement('div');
    tile.id = `tile-${remotePeerId}`;
    tile.className = 'study-tile remote-tile peer-profile-card';
    tile.dataset.peerUid = remotePeerId;
    tile.setAttribute('data-peer-uid', remotePeerId);
    tile.__participant = participantData;

    tile.innerHTML = `
      <div class="video-container">
        <video autoplay playsinline muted class="remote-video"></video>
        <audio autoplay playsinline class="remote-audio"></audio>
        <span class="peer-conn-status" style="position:absolute; top:50%; left:50%; transform:translate(-50%,-50%); background:rgba(15,23,42,0.85); color:#e2e8f0; padding:6px 12px; border-radius:999px; font-size:0.75rem; font-weight:600; border:1px solid rgba(255,255,255,0.12); pointer-events:none; z-index:4;">🟡 Connecting video...</span>
        <div class="tile-avatar-card hidden">
          <div class="avatar-circle">${this.escapeHtml(callSign.slice(0, 2).toUpperCase())}</div>
          <span class="avatar-title">${this.escapeHtml(callSign)}</span>
          <span class="avatar-status">${window.iconSvg ? window.iconSvg('lock') : ''} Camera Off</span>
        </div>
      </div>
      <div class="tile-hud">
        <div class="hud-top">
          <span class="user-badge">${this.escapeHtml(callSign)} ${isVerified ? '✓' : ''}</span>
          <span class="subject-badge">${isDeskCam ? `${window.iconSvg ? window.iconSvg('smartphone') : ''} Desk Cam` : `${window.iconSvg ? window.iconSvg('monitor') : ''} Dual Feed`}</span>
          <span class="listening-badge hidden">${window.iconSvg ? window.iconSvg('headphones') : ''} Focus</span>
          <span class="study-app-badge hidden" style="padding:2px 8px;border-radius:999px;background:rgba(56,189,248,0.16);border:1px solid rgba(56,189,248,0.35);color:#7dd3fc;font-size:0.7rem;font-weight:600;">📺 Studying</span>
          <button type="button" class="nudge-peer-btn" title="Send silent desk bell nudge">${window.iconSvg ? window.iconSvg('bell') : ''} Nudge</button>
          <button type="button" class="peer-cheer-btn" title="Send focus boost (once per 60s)" aria-label="Send focus boost">${window.iconSvg ? window.iconSvg('sparkles') : ''} Cheer</button>
          <div class="peer-react-strip" role="group" aria-label="Silent reactions">
            <button type="button" class="peer-react-btn react-flame" data-react="flame" title="Send focus flame">${window.iconSvg ? window.iconSvg('flame') : ''}</button>
            <button type="button" class="peer-react-btn react-clap" data-react="hand" title="Send applause">${window.iconSvg ? window.iconSvg('hand') : ''}</button>
            <button type="button" class="peer-react-btn react-zap" data-react="zap" title="Send energy spark">${window.iconSvg ? window.iconSvg('zap') : ''}</button>
          </div>
        </div>
        <div class="hud-bottom">
          <div class="timer-display">25:00</div>
          <span class="status-pill status-locked">LOCKED IN</span>
          <span class="hand-indicator hidden">${window.iconSvg ? window.iconSvg('hand') : ''} Hand Raised</span>
        </div>
      </div>
    `;

    grid.appendChild(tile);

    const nudgeBtn = tile.querySelector('.nudge-peer-btn');
    if (nudgeBtn) {
      nudgeBtn.addEventListener('click', () => {
        this.broadcastData({
          type: 'SILENT_NUDGE',
          targetPeerId: remotePeerId
        });
        nudgeBtn.innerHTML = `${window.iconSvg ? window.iconSvg('check') : ''} Nudged`;
        setTimeout(() => { nudgeBtn.innerHTML = `${window.iconSvg ? window.iconSvg('bell') : ''} Nudge`; }, 2000);
      });
    }
    const cheerBtn = tile.querySelector('.peer-cheer-btn');
    if (cheerBtn) {
      this._cheerCooldowns = this._cheerCooldowns || new Map();
      cheerBtn.addEventListener('click', () => {
        const now = Date.now();
        const lastSent = this._cheerCooldowns.get(remotePeerId) || 0;
        const remainingSec = Math.ceil((60000 - (now - lastSent)) / 1000);
        if (now - lastSent < 60000) {
          if (window.showToast) window.showToast(`Wait ${remainingSec}s before cheering ${callSign} again`, 1800);
          return;
        }
        this._cheerCooldowns.set(remotePeerId, now);
        const myName = (localStorage.getItem('lockedin_display_name') || 'Scholar').trim() || 'Scholar';
        this.broadcastData({
          type: 'CO_PRESENCE_CHEER',
          targetPeerId: remotePeerId,
          senderName: myName
        });
        this.spawnFloatingReaction(tile, 'zap');
        cheerBtn.disabled = true;
        cheerBtn.innerHTML = `${window.iconSvg ? window.iconSvg('check') : ''} Sent`;
        setTimeout(() => {
          cheerBtn.disabled = false;
          cheerBtn.innerHTML = `${window.iconSvg ? window.iconSvg('sparkles') : ''} Cheer`;
        }, 60000);
      });
    }
    tile.querySelectorAll('.peer-react-btn').forEach((rBtn) => {
      rBtn.addEventListener('click', () => {
        const reactKind = rBtn.dataset.react || 'flame';
        this.spawnFloatingReaction(tile, reactKind);
        this.broadcastData({
          type: 'SILENT_REACTION',
          targetPeerId: remotePeerId,
          react: reactKind
        });
      });
    });
    tile.addEventListener('click', (event) => {
      if (event.target.closest('button, a, input, select, textarea')) return;
      window.LockedInProfile?.openPeerProfile?.(tile.__participant || participantData, remotePeerId);
    });
    return tile;
  }

  spawnFloatingReaction(tile, reactKind = 'flame') {
    if (!tile) return;
    const badge = document.createElement('span');
    badge.className = `floating-react-badge react-${reactKind}`;
    badge.setAttribute('aria-hidden', 'true');
    badge.innerHTML = window.iconSvg ? window.iconSvg(reactKind) : '';
    tile.appendChild(badge);
    setTimeout(() => badge.remove(), 950);
  }

  teardownFailedPeer(remotePeerId, peerObj) {
    teardownFailedPeer(this.peers, remotePeerId, peerObj);
    const tile = document.getElementById(`tile-${remotePeerId}`);
    if (tile) tile.remove();
    this.updateGridLayout();
    this.updateRoomParticipantCount();
  }

  removeRemotePeer(remotePeerId) {
    const peerObj = this.peers.get(remotePeerId);
    if (peerObj) {
      if (peerObj.unsubsConn) peerObj.unsubsConn();
      if (peerObj.unsubsCand) peerObj.unsubsCand();
      if (peerObj.pc) {
        try { peerObj.pc.close(); } catch(e){}
      }
      this.peers.delete(remotePeerId);
    }
    const tile = document.getElementById(`tile-${remotePeerId}`);
    if (tile) tile.remove();

    this.updateGridLayout();
    this.updateRoomParticipantCount();
  }

  // Responsive Zoom-Style Grid System (memoized to avoid redundant classList thrashing)
  updateGridLayout() {
    const grid = document.getElementById('study-grid');
    if (!grid) return;

    const totalActive = 1 + this.peers.size;
    const nextClass = totalActive === 1
      ? 'grid-1-user'
      : totalActive === 2
        ? 'grid-2-users'
        : totalActive <= 4
          ? 'grid-3-4-users'
          : 'grid-5-8-users';

    if (this._lastGridClass === nextClass && grid.classList.contains(nextClass)) return;
    this._lastGridClass = nextClass;
    grid.classList.remove('grid-1-user', 'grid-2-users', 'grid-3-4-users', 'grid-5-8-users');
    grid.classList.add(nextClass);
  }

  updateRoomParticipantCount() {
    const total = 1 + this.peers.size;
    const countBadge = document.getElementById('room-count-badge');
    if (countBadge) {
      countBadge.innerHTML = `<span style="color:#22C55E; font-weight:800;">${window.iconSvg ? window.iconSvg('dot') : '●'} ${total}</span> Active ${total === 1 ? 'Scholar' : 'Scholars'}`;
      countBadge.style.borderColor = 'rgba(16, 185, 129, 0.4)';
    }
    const mobPill = document.getElementById('mobile-room-count-pill');
    if (mobPill) {
      mobPill.innerHTML = `${window.iconSvg ? window.iconSvg('dot') : '●'} ${total}`;
    }
    window.StudyGhost?.updateSoloVisibility?.(total);
  }

  // =========================================================
  // HARDWARE PRIVACY CONTROLS & CAMERA / SCREEN TOGGLES
  // =========================================================

  updateLocalAvatarDisplay(nameOverride) {
    const raw = nameOverride ||
      window.FirebaseSync?.currentUser?.callSign ||
      window.FirebaseSync?.currentUser?.displayName ||
      localStorage.getItem('lockedin_display_name') ||
      'Scholar';
    const clean = String(raw).trim() || 'Scholar';
    const parts = clean.split(/\s+/).filter(Boolean);
    const initials = parts.length >= 2
      ? (parts[0][0] + parts[1][0]).toUpperCase()
      : clean.slice(0, 2).toUpperCase();

    const initialsEl = document.getElementById('local-avatar-initials');
    const nameEl = document.getElementById('local-avatar-name');
    if (initialsEl) initialsEl.textContent = initials;
    if (nameEl) nameEl.textContent = clean;
  }

  _syncCamVerifiedUI() {
    const camActive = !this.isCameraPrivacyActive && !this.isStandbyCam;
    window.__LOCKEDIN_CAM_VERIFIED__ = camActive;
    const verifiedBadge = document.getElementById('cam-verified-badge');
    if (verifiedBadge) verifiedBadge.classList.toggle('hidden', !camActive);
    const camBtn = document.getElementById('toggle-cam-btn');
    if (camBtn) {
      camBtn.innerHTML = `<span>${window.iconSvg ? window.iconSvg('video') : ''} <span class="dock-btn-label">Cam</span></span>`;
      camBtn.className = camActive ? 'control-btn cam-active' : 'control-btn cam-muted';
    }
    const avatarCard = document.getElementById('local-avatar-card');
    if (avatarCard) avatarCard.classList.toggle('hidden', camActive);
  }

  renderPresenceCardsStrip(overflowParticipants) {
    const grid = document.getElementById('study-grid');
    if (!grid) return;
    let strip = document.getElementById('presence-cards-strip');
    if (!overflowParticipants || overflowParticipants.length === 0) {
      this._lastOverflowKey = '';
      if (strip) strip.remove();
      return;
    }
    const overflowKey = overflowParticipants.map((p) => `${p.peerId || p.userId}:${p.callSign || p.displayName}:${p.deskStatus}`).join('|');
    if (strip && this._lastOverflowKey === overflowKey) return;
    this._lastOverflowKey = overflowKey;
    if (!strip) {
      strip = document.createElement('div');
      strip.id = 'presence-cards-strip';
      strip.className = 'presence-cards-strip';
      grid.appendChild(strip);
    }
    strip.innerHTML = overflowParticipants.map((p) => {
      const name = this.escapeHtml(p.callSign || p.displayName || 'Scholar');
      const initial = name.charAt(0).toUpperCase() || 'S';
      const status = this.escapeHtml(p.deskStatus || '📖 Studying');
      const peerUid = this.escapeHtml(p.peerId || p.userId || '');
      return `<div class="presence-card-mini peer-profile-card" data-peer-uid="${peerUid}" role="button" tabindex="0"><span class="avatar-circle" style="width:28px;height:28px;font-size:0.75rem;">${initial}</span><div style="min-width:0;"><strong style="display:block;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${name}</strong><span style="color:var(--text-muted);font-size:0.7rem;">${status}</span></div></div>`;
    }).join('');
    strip.querySelectorAll('.presence-card-mini[data-peer-uid]').forEach((card) => {
      const peerUid = card.getAttribute('data-peer-uid');
      const participant = overflowParticipants.find((p) => (p.peerId || p.userId) === peerUid);
      const open = () => window.LockedInProfile?.openPeerProfile?.(participant, peerUid);
      card.addEventListener('click', open);
      card.addEventListener('keydown', (event) => {
        if (event.key === 'Enter' || event.key === ' ') {
          event.preventDefault();
          open();
        }
      });
    });
  }

  async toggleCamera() {
    this.updateLocalAvatarDisplay();
    const wantsCameraOn = this.isCameraPrivacyActive;
    const avatarCard = document.getElementById('local-avatar-card');
    const localScreenVideo = document.getElementById('local-screen-video');

    if (wantsCameraOn && (!this.localCamStream || this.isStandbyCam)) {
      const isBatterySaver = localStorage.getItem('lockedin_battery_saver') === 'true';
      const maxFps = isBatterySaver ? 12 : 20;
      try {
        const { stream: liveStream, error } = await requestMediaStream(typeof navigator !== 'undefined' ? navigator.mediaDevices : null, {
          video: { facingMode: 'user', width: { ideal: 480 }, height: { ideal: 360 }, frameRate: { ideal: 15, max: maxFps } },
          audio: false
        });
        if (error) throw error;
        const newTrack = liveStream.getVideoTracks()[0];
        if (newTrack) {
          this.localCamStream = liveStream;
          this.rawCamStream = liveStream;
          this.isStandbyCam = false;
          this.isCameraPrivacyActive = false;
          this.ensureAudioTrack(this.localCamStream);
          this.replaceOutgoingVideoTrack(newTrack);
          const localCamVideo = document.getElementById('local-cam-video');
          if (localCamVideo) {
            localCamVideo.srcObject = liveStream;
            localCamVideo.play().catch(() => {});
          }
          if (localScreenVideo && !this.isScreenSharing) {
            localScreenVideo.srcObject = liveStream;
            localScreenVideo.style.opacity = '1';
            localScreenVideo.play().catch(() => {});
          }
        }
      } catch (err) {
        console.warn('[WebRTC] Camera toggle failed:', err);
        this.isCameraPrivacyActive = true;
        this.isStandbyCam = true;
        if (window.showToast) {
          window.showToast('📷 No camera detected — staying in Desk-Less / Audio mode', 4000);
        }
        this._syncCamVerifiedUI();
        return;
      }
    } else {
      this.isCameraPrivacyActive = !this.isCameraPrivacyActive;
      if (this.localCamStream) {
        const vidTrack = this.localCamStream.getVideoTracks()[0];
        if (vidTrack) vidTrack.enabled = !this.isCameraPrivacyActive;
      }
    }

    if (this.isCameraPrivacyActive) {
      if (avatarCard) avatarCard.classList.remove('hidden');
      if (localScreenVideo && !this.isScreenSharing) localScreenVideo.style.opacity = '0';
    } else {
      if (avatarCard) avatarCard.classList.add('hidden');
      if (localScreenVideo) localScreenVideo.style.opacity = '1';
    }
    this._syncCamVerifiedUI();

    this.broadcastData({
      type: 'CAMERA_PRIVACY_TOGGLED',
      peerId: this.peerId,
      isMuted: this.isCameraPrivacyActive
    });
  }

  async toggleScreenShare() {
    if (this.isScreenSharing) {
      this.stopScreenShare();
    } else {
      await this.startScreenShare();
    }
  }

  async startScreenShare() {
    try {
      if (!navigator.mediaDevices || !navigator.mediaDevices.getDisplayMedia) {
        if (window.showToast) window.showToast('Screen sharing is not supported by your current browser.', 3500);
        return;
      }

      this.localScreenStream = await navigator.mediaDevices.getDisplayMedia({
        video: { cursor: 'always', frameRate: { ideal: 15, max: 15 } },
        audio: false
      });

      this.isScreenSharing = true;
      const screenVidTrack = this.localScreenStream.getVideoTracks()[0];
      if (screenVidTrack && 'contentHint' in screenVidTrack) screenVidTrack.contentHint = 'detail';
      this.replaceOutgoingVideoTrack(screenVidTrack);

      const localScreenVideo = document.getElementById('local-screen-video');
      const pipWrapper = document.getElementById('local-pip-wrapper');
      const pipSwapBtn = document.getElementById('btn-pip-swap');
      const avatarCard = document.getElementById('local-avatar-card');

      if (avatarCard) avatarCard.classList.add('hidden');
      if (localScreenVideo) {
        localScreenVideo.srcObject = this.localScreenStream;
        localScreenVideo.style.opacity = '1';
        localScreenVideo.play().catch(e => console.log(e));
      }
      if (pipWrapper) pipWrapper.style.display = 'block';
      if (pipSwapBtn) pipSwapBtn.style.display = 'inline-flex';

      const screenBtn = document.getElementById('toggle-screen-btn');
      if (screenBtn) {
        screenBtn.innerHTML = `<span>${window.iconSvg ? window.iconSvg('square') : ''} Stop Sharing</span>`;
        screenBtn.className = 'control-btn screen-active';
      }

      screenVidTrack.onended = () => this.stopScreenShare();

      this.broadcastData({
        type: 'SCREEN_SHARE_STARTED',
        peerId: this.peerId
      });
    } catch (err) {
      console.warn('[WebRTC] Screen share failed/cancelled:', err);
    }
  }

  stopScreenShare() {
    if (!this.isScreenSharing) return;
    this.isScreenSharing = false;

    if (this.localScreenStream) {
      try { this.localScreenStream.getTracks().forEach(t => t.stop()); } catch (e) {}
      this.localScreenStream = null;
    }

    const camTrack = this.localCamStream && this.localCamStream.getVideoTracks()[0];
    if (camTrack) this.replaceOutgoingVideoTrack(camTrack);

    const localScreenVideo = document.getElementById('local-screen-video');
    const pipWrapper = document.getElementById('local-pip-wrapper');
    const pipSwapBtn = document.getElementById('btn-pip-swap');
    const avatarCard = document.getElementById('local-avatar-card');

    if (this.isCameraPrivacyActive) {
      if (avatarCard) avatarCard.classList.remove('hidden');
      if (localScreenVideo) localScreenVideo.style.opacity = '0';
    } else {
      if (avatarCard) avatarCard.classList.add('hidden');
      if (localScreenVideo && this.localCamStream) {
        localScreenVideo.srcObject = this.localCamStream;
        localScreenVideo.style.opacity = '1';
        localScreenVideo.play().catch(e => console.log(e));
      }
    }

    if (pipWrapper) pipWrapper.style.display = 'none';
    if (pipSwapBtn) pipSwapBtn.style.display = 'none';

    const screenBtn = document.getElementById('toggle-screen-btn');
    if (screenBtn) {
      screenBtn.innerHTML = `<span>${window.iconSvg ? window.iconSvg('monitor') : ''} <span class="dock-btn-label">Share Screen</span></span>`;
      screenBtn.className = 'control-btn';
    }

    this.broadcastData({
      type: 'SCREEN_SHARE_STOPPED',
      peerId: this.peerId
    });
  }

  swapPiP() {
    if (!this.localScreenStream || !this.localCamStream) return;
    this.isCamSwapped = !this.isCamSwapped;
    this.updateTileLayout();
  }

  updateTileLayout() {
    const localScreenVideo = document.getElementById('local-screen-video');
    const localCamVideo = document.getElementById('local-cam-video');

    if (this.isDualFeedActive && this.localScreenStream && this.localCamStream) {
      if (this.isCamSwapped) {
        if (localScreenVideo) localScreenVideo.srcObject = this.localCamStream;
        if (localCamVideo) localCamVideo.srcObject = this.localScreenStream;
      } else {
        if (localScreenVideo) localScreenVideo.srcObject = this.localScreenStream;
        if (localCamVideo) localCamVideo.srcObject = this.localCamStream;
      }
    }
  }

  _setAudioSessionMode(type) {
    try {
      if (navigator.audioSession && 'type' in navigator.audioSession) {
        navigator.audioSession.type = type; // 'playback' for Hi-Fi music, 'play-and-record' when unmuted
      }
    } catch (e) {}
  }

  _replaceOutgoingAudioTrack(newTrack) {
    if (!newTrack) return;
    this.peers.forEach((peerObj) => {
      if (peerObj.pc) {
        try {
          const audioSender = peerObj.pc.getSenders().find(s => s.track && s.track.kind === 'audio');
          if (audioSender) {
            audioSender.replaceTrack(newTrack).catch(err => {
              console.warn('[WebRTC] audio replaceTrack error:', err);
            });
          }
        } catch (e) {}
      }
    });
  }

  _updateMicButtonUI(shouldMute) {
    const micBtn = document.getElementById('toggle-mic-btn');
    if (micBtn) {
      if (shouldMute) {
        micBtn.innerHTML = `<span>${window.iconSvg ? window.iconSvg('mic') : ''} <span class="dock-btn-label">Mic</span></span>`;
        micBtn.className = 'control-btn mic-muted';
      } else {
        micBtn.innerHTML = `<span>${window.iconSvg ? window.iconSvg('mic') : ''} <span class="dock-btn-label">Mic</span></span>`;
        micBtn.className = 'control-btn mic-active';
      }
    }
  }

  async muteMic(shouldMute) {
    this.isMicMuted = shouldMute;
    this._updateMicButtonUI(shouldMute);

    if (shouldMute) {
      // Stop hardware mic completely so mobile/Bluetooth returns to Hi-Fi Stereo Media mode!
      if (this._liveMicTrack) {
        try { this._liveMicTrack.stop(); } catch (e) {}
        this._liveMicTrack = null;
      }
      if (!this._silentAudioTrack || this._silentAudioTrack.readyState === 'ended') {
        this._silentAudioTrack = this.createSilentAudioTrack();
      }
      if (this._silentAudioTrack) {
        this._replaceOutgoingAudioTrack(this._silentAudioTrack);
      }
      this._setAudioSessionMode('playback');
    } else {
      // Acquire hardware mic on-demand only while unmuted
      this._setAudioSessionMode('play-and-record');
      try {
        if (!this._liveMicTrack || this._liveMicTrack.readyState === 'ended') {
          const { stream: micStream, error } = await requestMediaStream(typeof navigator !== 'undefined' ? navigator.mediaDevices : null, {
            audio: buildLocalMicConstraints(),
            video: false
          });
          if (error) throw error;
          this._liveMicTrack = micStream.getAudioTracks()[0] || null;
        }
        if (this._liveMicTrack) {
          this._liveMicTrack.enabled = true;
          this._replaceOutgoingAudioTrack(this._liveMicTrack);
        }
      } catch (err) {
        console.warn('[WebRTC] Mic unmute failed:', err);
        this.isMicMuted = true;
        this._updateMicButtonUI(true);
        this._setAudioSessionMode('playback');
      }
    }
  }

  toggleMic() {
    this.muteMic(!this.isMicMuted);
  }

  toggleRaiseHand() {
    this.isHandRaised = !this.isHandRaised;
    const handBtn = document.getElementById('raise-hand-btn');
    const indicator = document.getElementById('local-hand-indicator');

    if (handBtn) {
      handBtn.classList.toggle('active', this.isHandRaised);
      handBtn.style.background = this.isHandRaised ? 'rgba(245, 158, 11, 0.3)' : '';
    }
    if (indicator) {
      indicator.classList.toggle('hidden', !this.isHandRaised);
    }

    this.broadcastData({
      type: 'HAND_RAISED',
      peerId: this.peerId,
      isHandRaised: this.isHandRaised
    });
  }

  broadcastData(data) {
    if (this.roomId) {
      window.FirebaseSync.broadcastEvent(this.roomId, {
        ...data,
        senderId: this.peerId,
        senderName: localStorage.getItem('lockedin_display_name') || 'Scholar'
      });
    }
  }

  handleIncomingData(data, fromPeerId) {
    if (!data) return;
    const evt = (data.payload && typeof data.payload === 'object') ? { ...data, ...data.payload } : data;
    const peerKey = evt.senderPeerId || evt.peerId || fromPeerId;
    if (!peerKey || peerKey === this.peerId) return;

    if (evt.type === 'HAND_RAISED') {
      const tile = document.getElementById(`tile-${peerKey}`);
      if (tile) {
        const ind = tile.querySelector('.hand-indicator');
        if (ind) ind.classList.toggle('hidden', !evt.isHandRaised);
      }
    } else if (evt.type === 'CAMERA_PRIVACY_TOGGLED') {
      const tile = document.getElementById(`tile-${peerKey}`);
      if (tile) {
        const avatar = tile.querySelector('.tile-avatar-card');
        const video = tile.querySelector('.remote-video');
        if (avatar && video) {
          if (evt.isMuted) {
            avatar.classList.remove('hidden');
            video.style.opacity = '0';
          } else {
            avatar.classList.add('hidden');
            video.style.opacity = '1';
          }
        }
      }
    } else if (evt.type === 'SHAME_TRIGGER') {
      if (window.TriggerEngine && window.TriggerEngine.showShameToast) {
        window.TriggerEngine.showShameToast(`🚨 ${evt.senderName || 'A peer'} was caught: ${evt.reason || 'Distracted!'}`);
      }
    } else if (evt.type === 'STATUS_TAG_UPDATED') {
      const tile = document.getElementById(`tile-${peerKey}`);
      if (tile && evt.statusTag) {
        const badge = tile.querySelector('.subject-badge');
        if (badge) badge.textContent = evt.statusTag;
      }
    } else if (evt.type === 'NOW_LISTENING') {
      const tile = document.getElementById(`tile-${peerKey}`);
      if (tile) {
        const badge = tile.querySelector('.listening-badge');
        const label = evt.nowPlaying || (evt.trackTitle && evt.trackTitle !== 'None' ? evt.trackTitle : '');
        if (badge) {
          if (label) {
            badge.textContent = `🎵 ${label}`;
            badge.classList.remove('hidden');
          } else {
            badge.classList.add('hidden');
          }
        }
      }
    } else if (evt.type === 'SILENT_NUDGE' && evt.targetPeerId === this.peerId) {
      if (window.Soundboard && window.Soundboard.playSynthesizedTone) {
        window.Soundboard.playSynthesizedTone('gentle_chime', 0.45);
      }
      if (window.TriggerEngine && window.TriggerEngine.showShameToast) {
        window.TriggerEngine.showShameToast(`${evt.senderName || 'Study partner'} sent you a gentle focus nudge!`);
      }
    } else if (evt.type === 'SILENT_REACTION' && evt.targetPeerId === this.peerId) {
      const localTile = document.getElementById('local-user-tile');
      this.spawnFloatingReaction(localTile, evt.react || 'flame');
    } else if (evt.type === 'CO_PRESENCE_CHEER' && evt.targetPeerId === this.peerId) {
      const localTile = document.getElementById('local-user-tile');
      const sender = evt.senderName || 'Study partner';
      if (window.showToast) window.showToast(`${sender} sent a focus boost ⚡`, 3200);
      if (localTile) {
        localTile.classList.remove('cheer-ring-pulse');
        void localTile.offsetWidth;
        localTile.classList.add('cheer-ring-pulse');
        this.spawnFloatingReaction(localTile, 'zap');
        setTimeout(() => localTile.classList.remove('cheer-ring-pulse'), 1600);
      }
    }
  }

  stopVideoFilterLoop() {
    if (this._filterLoopId) {
      clearInterval(this._filterLoopId);
      this._filterLoopId = null;
    }
    if (this._filterStream) {
      try {
        this._filterStream.getVideoTracks().forEach(t => t.stop());
      } catch (e) {}
      this._filterStream = null;
    }
  }

  async _ensureSelfieSegmentation() {
    if (this._imageSegmenter || this._selfieSegLoading) return;
    this._selfieSegLoading = true;
    try {
      const vision = await import('https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision@0.10.14/vision_bundle.mjs');
      const filesetResolver = await vision.FilesetResolver.forVisionTasks(
        'https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision@0.10.14/wasm'
      );
      this._imageSegmenter = await vision.ImageSegmenter.createFromOptions(filesetResolver, {
        baseOptions: {
          modelAssetPath: 'https://storage.googleapis.com/mediapipe-models/image_segmenter/selfie_segmenter/float16/latest/selfie_segmenter.tflite',
          delegate: 'GPU'
        },
        runningMode: 'VIDEO',
        outputCategoryMask: false,
        outputConfidenceMasks: true
      });
      console.log('[WebRTC] MediaPipe ImageSegmenter (Zoom-grade) ready.');
    } catch (err) {
      console.warn('[WebRTC] GPU ImageSegmenter failed, retrying CPU/WASM fallback:', err);
      try {
        const vision = await import('https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision@0.10.14/vision_bundle.mjs');
        const filesetResolver = await vision.FilesetResolver.forVisionTasks(
          'https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision@0.10.14/wasm'
        );
        this._imageSegmenter = await vision.ImageSegmenter.createFromOptions(filesetResolver, {
          baseOptions: {
            modelAssetPath: 'https://storage.googleapis.com/mediapipe-models/image_segmenter/selfie_segmenter/float16/latest/selfie_segmenter.tflite',
            delegate: 'CPU'
          },
          runningMode: 'VIDEO',
          outputCategoryMask: false,
          outputConfidenceMasks: true
        });
        console.log('[WebRTC] MediaPipe ImageSegmenter (CPU fallback) ready.');
      } catch (err2) {
        console.warn('[WebRTC] ImageSegmenter unavailable, using soft privacy blur fallback:', err2);
      }
    } finally {
      this._selfieSegLoading = false;
    }
  }

  _getVirtualBgCanvas(mode, w, h, forceReload = false) {
    if (!this._virtualBgCache) this._virtualBgCache = {};
    if (!forceReload && this._virtualBgCache[mode]) return this._virtualBgCache[mode];

    const c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    const g = c.getContext('2d');

    if (mode === 'bg-custom') {
      const dataUrl = localStorage.getItem('lockedin_custom_bg_image');
      if (dataUrl) {
        const img = new Image();
        img.onload = () => {
          const scale = Math.max(w / img.width, h / img.height);
          const dw = img.width * scale;
          const dh = img.height * scale;
          g.drawImage(img, (w - dw) / 2, (h - dh) / 2, dw, dh);
        };
        img.src = dataUrl;
        this._virtualBgCache[mode] = c;
        return c;
      }
      // Fallback gradient if no custom photo uploaded yet
      mode = 'bg-minimal';
    }

    if (mode === 'bg-library') {
      const grad = g.createLinearGradient(0, 0, 0, h);
      grad.addColorStop(0, '#1e1610');
      grad.addColorStop(1, '#0d0906');
      g.fillStyle = grad;
      g.fillRect(0, 0, w, h);
      // Warm bookshelf silhouettes + desk lamp bokeh
      g.fillStyle = 'rgba(245, 158, 11, 0.14)';
      g.beginPath(); g.arc(w * 0.8, h * 0.28, w * 0.22, 0, Math.PI * 2); g.fill();
      g.fillStyle = 'rgba(120, 72, 36, 0.25)';
      for (let y = h * 0.22; y < h * 0.85; y += h * 0.22) {
        g.fillRect(0, y, w * 0.42, 4);
        g.fillRect(w * 0.58, y, w * 0.42, 4);
      }
    } else if (mode === 'bg-cafe') {
      const grad = g.createLinearGradient(0, 0, w, h);
      grad.addColorStop(0, '#0f172a');
      grad.addColorStop(0.6, '#1e1b4b');
      grad.addColorStop(1, '#291c14');
      g.fillStyle = grad;
      g.fillRect(0, 0, w, h);
      const bokeh = [
        [0.18, 0.25, 28, 'rgba(251, 191, 36, 0.22)'],
        [0.3, 0.42, 18, 'rgba(245, 158, 11, 0.18)'],
        [0.82, 0.22, 34, 'rgba(56, 189, 248, 0.16)'],
        [0.72, 0.52, 22, 'rgba(251, 146, 60, 0.20)']
      ];
      bokeh.forEach(([bx, by, br, col]) => {
        g.fillStyle = col;
        g.beginPath(); g.arc(w * bx, h * by, br, 0, Math.PI * 2); g.fill();
      });
    } else if (mode === 'bg-aurora') {
      const grad = g.createLinearGradient(0, 0, 0, h);
      grad.addColorStop(0, '#030712');
      grad.addColorStop(1, '#0b1120');
      g.fillStyle = grad;
      g.fillRect(0, 0, w, h);
      const a1 = g.createRadialGradient(w * 0.3, h * 0.25, 10, w * 0.3, h * 0.25, w * 0.45);
      a1.addColorStop(0, 'rgba(16, 185, 129, 0.38)');
      a1.addColorStop(1, 'rgba(16, 185, 129, 0)');
      g.fillStyle = a1; g.fillRect(0, 0, w, h);
      const a2 = g.createRadialGradient(w * 0.72, h * 0.32, 10, w * 0.72, h * 0.32, w * 0.42);
      a2.addColorStop(0, 'rgba(56, 189, 248, 0.32)');
      a2.addColorStop(1, 'rgba(56, 189, 248, 0)');
      g.fillStyle = a2; g.fillRect(0, 0, w, h);
    } else {
      // bg-minimal
      const grad = g.createRadialGradient(w * 0.5, h * 0.2, 10, w * 0.5, h * 0.5, w * 0.7);
      grad.addColorStop(0, '#272b36');
      grad.addColorStop(1, '#0d0f14');
      g.fillStyle = grad;
      g.fillRect(0, 0, w, h);
    }

    this._virtualBgCache[mode] = c;
    return c;
  }

  async setVideoFilter(filterName, forceReloadBg = false) {
    const valid = ['none', 'bg-blur', 'bg-library', 'bg-cafe', 'bg-aurora', 'bg-minimal', 'bg-custom', 'privacy-blur', 'bg-dim', 'bw'];
    const mode = valid.includes(filterName) ? filterName : 'none';
    this.activeVideoFilter = mode;
    localStorage.setItem('lockedin_video_filter', mode);

    const filterLabels = {
      'none': '🎭 Filter: Off',
      'bg-blur': '🌫️ BG Blur',
      'bg-library': '📚 Library',
      'bg-cafe': '☕ Cafe',
      'bg-aurora': '🌌 Aurora',
      'bg-minimal': '🪨 Studio',
      'bg-custom': '🖼️ Custom BG',
      'privacy-blur': '🫧 Soft Blur',
      'bg-dim': '🌑 Vignette',
      'bw': '🎬 Mono'
    };
    const cycleBtn = document.getElementById('btn-cycle-filter');
    if (cycleBtn) cycleBtn.textContent = filterLabels[mode] || '🎭 Filter: Off';
    const sel = document.getElementById('video-filter-select');
    if (sel && sel.value !== mode) sel.value = mode;

    if (!this.rawCamStream) return;

    if (mode === 'none') {
      this.stopVideoFilterLoop();
      this.localCamStream = this.rawCamStream;
      const rawVidTrack = this.rawCamStream.getVideoTracks()[0];
      if (rawVidTrack) rawVidTrack.enabled = !this.isCameraPrivacyActive;
      if (!this.isScreenSharing && rawVidTrack) {
        this.replaceOutgoingVideoTrack(rawVidTrack);
      }
      this._refreshLocalCamPreview();
      return;
    }

    const usesSegmentation = ['bg-blur', 'bg-library', 'bg-cafe', 'bg-aurora', 'bg-minimal', 'bg-custom'].includes(mode);
    if (usesSegmentation) {
      this._ensureSelfieSegmentation();
    }

    const isLowEnd = (navigator.hardwareConcurrency && navigator.hardwareConcurrency <= 4) || (navigator.deviceMemory && navigator.deviceMemory <= 3);
    const maxDim = isLowEnd ? 320 : 480;
    const targetFps = isLowEnd ? 12 : 16;

    if (!this._filterVideoEl) {
      this._filterVideoEl = document.createElement('video');
      this._filterVideoEl.playsInline = true;
      this._filterVideoEl.muted = true;
      this._filterVideoEl.autoplay = true;
      // Must be in DOM for Android Chrome & iOS Safari to decode frames continuously
      this._filterVideoEl.style.cssText = 'position:fixed;left:-9999px;top:-9999px;width:2px;height:2px;opacity:0.01;pointer-events:none;';
      document.body.appendChild(this._filterVideoEl);
    }
    if (this._filterVideoEl.srcObject !== this.rawCamStream) {
      this._filterVideoEl.srcObject = this.rawCamStream;
      this._filterVideoEl.play().catch(() => {});
    }

    // Match actual camera orientation (portrait on phones, landscape on desktop)
    const rawSettings = this.rawCamStream.getVideoTracks()[0]?.getSettings?.() || {};
    const srcW = this._filterVideoEl.videoWidth || rawSettings.width || 480;
    const srcH = this._filterVideoEl.videoHeight || rawSettings.height || 360;
    const scale = maxDim / Math.max(srcW, srcH);
    const targetW = Math.max(160, Math.round(srcW * scale));
    const targetH = Math.max(160, Math.round(srcH * scale));

    if (!this._filterCanvas) {
      this._filterCanvas = document.createElement('canvas');
      this._filterCtx = this._filterCanvas.getContext('2d', { alpha: false });
    }
    this._filterCanvas.width = targetW;
    this._filterCanvas.height = targetH;

    if (!this._maskCanvas) {
      this._maskCanvas = document.createElement('canvas');
      this._maskCtx = this._maskCanvas.getContext('2d');
    }

    if (!this._blurTmpCanvas) {
      this._blurTmpCanvas = document.createElement('canvas');
      this._blurTmpCanvas.width = 64;
      this._blurTmpCanvas.height = 48;
      this._blurTmpCtx = this._blurTmpCanvas.getContext('2d', { alpha: false });
    }

    this.stopVideoFilterLoop();

    const w = this._filterCanvas.width;
    const h = this._filterCanvas.height;
    const ctx = this._filterCtx;
    const tmpCanvas = this._blurTmpCanvas;
    const tmpCtx = this._blurTmpCtx;

    if (forceReloadBg && this._virtualBgCache) {
      delete this._virtualBgCache[mode];
    }

    // Fast GPU-friendly downscale/upscale blur (<1ms vs 40ms CPU ctx.filter)
    const drawFastBlurredVideo = () => {
      tmpCtx.drawImage(this._filterVideoEl, 0, 0, tmpCanvas.width, tmpCanvas.height);
      ctx.imageSmoothingEnabled = true;
      ctx.imageSmoothingQuality = 'low';
      ctx.drawImage(tmpCanvas, 0, 0, w, h);
    };

    const renderFrame = () => {
      if (document.hidden || !this._filterVideoEl || this._filterVideoEl.readyState < 2) return;
      ctx.save();

      if (this.activeVideoFilter === 'privacy-blur') {
        drawFastBlurredVideo();
      } else if (this.activeVideoFilter === 'bw') {
        ctx.filter = 'grayscale(100%) contrast(1.1)';
        ctx.drawImage(this._filterVideoEl, 0, 0, w, h);
      } else if (this.activeVideoFilter === 'bg-dim') {
        ctx.drawImage(this._filterVideoEl, 0, 0, w, h);
        const grad = ctx.createRadialGradient(w * 0.5, h * 0.45, w * 0.16, w * 0.5, h * 0.5, w * 0.62);
        grad.addColorStop(0, 'rgba(0,0,0,0)');
        grad.addColorStop(1, 'rgba(8,10,16,0.92)');
        ctx.fillStyle = grad;
        ctx.fillRect(0, 0, w, h);
      } else if (['bg-blur', 'bg-library', 'bg-cafe', 'bg-aurora', 'bg-minimal', 'bg-custom'].includes(this.activeVideoFilter)) {
        let hasMask = false;
        if (this._imageSegmenter) {
          try {
            const result = this._imageSegmenter.segmentForVideo(this._filterVideoEl, performance.now());
            const mask = result?.confidenceMasks?.[0];
            if (mask) {
              const mw = mask.width;
              const mh = mask.height;
              if (this._maskCanvas.width !== mw || this._maskCanvas.height !== mh) {
                this._maskCanvas.width = mw;
                this._maskCanvas.height = mh;
                this._maskImgData = this._maskCtx.createImageData(mw, mh);
              }
              const floats = mask.getAsFloat32Array();
              const pixels = this._maskImgData.data;
              for (let i = 0; i < floats.length; i++) {
                // Smooth Zoom-style edge feathering between 0.35 and 0.68 confidence
                const p = floats[i];
                const alpha = p <= 0.35 ? 0 : (p >= 0.68 ? 255 : ((p - 0.35) / 0.33) * 255);
                const idx = i * 4;
                pixels[idx] = 255;
                pixels[idx + 1] = 255;
                pixels[idx + 2] = 255;
                pixels[idx + 3] = alpha;
              }
              this._maskCtx.putImageData(this._maskImgData, 0, 0);
              hasMask = true;
            }
            if (result?.close) result.close();
          } catch (segErr) {
            // Keep running smoothly on fallback if a frame fails
          }
        }

        if (hasMask) {
          ctx.clearRect(0, 0, w, h);
          ctx.imageSmoothingEnabled = true;
          ctx.imageSmoothingQuality = 'medium';
          ctx.drawImage(this._maskCanvas, 0, 0, w, h);
          ctx.globalCompositeOperation = 'source-in';
          ctx.drawImage(this._filterVideoEl, 0, 0, w, h);
          ctx.globalCompositeOperation = 'destination-over';
          if (this.activeVideoFilter === 'bg-blur') {
            drawFastBlurredVideo();
          } else {
            const bgCanvas = this._getVirtualBgCanvas(this.activeVideoFilter, w, h);
            ctx.drawImage(bgCanvas, 0, 0, w, h);
          }
        } else if (this.activeVideoFilter === 'bg-blur') {
          drawFastBlurredVideo();
        } else {
          const bgCanvas = this._getVirtualBgCanvas(this.activeVideoFilter, w, h);
          ctx.drawImage(bgCanvas, 0, 0, w, h);
        }
      }
      ctx.restore();
    };

    renderFrame();
    this._filterLoopId = setInterval(renderFrame, Math.round(1000 / targetFps));

    let captured = null;
    try {
      captured = this._filterCanvas.captureStream ? this._filterCanvas.captureStream(targetFps) : null;
    } catch (err) {
      console.warn('[WebRTC] Canvas captureStream unavailable on this browser:', err);
    }
    if (!captured) {
      this.stopVideoFilterLoop();
      this.localCamStream = this.rawCamStream;
      this._refreshLocalCamPreview();
      return;
    }
    const outStream = new MediaStream();
    const filteredVidTrack = captured.getVideoTracks()[0];
    if (filteredVidTrack) {
      filteredVidTrack.enabled = !this.isCameraPrivacyActive;
      outStream.addTrack(filteredVidTrack);
    }
    this.rawCamStream.getAudioTracks().forEach(t => outStream.addTrack(t));

    this._filterStream = outStream;
    this.localCamStream = outStream;

    if (!this.isScreenSharing && filteredVidTrack) {
      this.replaceOutgoingVideoTrack(filteredVidTrack);
    }
    this._refreshLocalCamPreview();
  }

  _refreshLocalCamPreview() {
    const localScreenVideo = document.getElementById('local-screen-video');
    const localCamVideo = document.getElementById('local-cam-video');
    if (this.isDualFeedActive && this.localScreenStream) {
      this.updateTileLayout();
    } else if (!this.isScreenSharing && localScreenVideo) {
      localScreenVideo.srcObject = this.localCamStream;
      localScreenVideo.play().catch(() => {});
    }
    if (localCamVideo && !this.isCamSwapped) {
      localCamVideo.srcObject = this.localCamStream;
      localCamVideo.play().catch(() => {});
    }
  }

  setBatterySaver(enabled) {
    localStorage.setItem('lockedin_battery_saver', enabled ? 'true' : 'false');
    if (this.localCamStream) {
      const vidTrack = this.localCamStream.getVideoTracks()[0];
      if (vidTrack && vidTrack.applyConstraints) {
        vidTrack.applyConstraints({
          width: { ideal: 640 },
          height: { ideal: 480 },
          frameRate: { max: enabled ? 12 : 24 }
        }).catch(err => console.warn('[WebRTC] Battery saver constraint warning:', err));
      }
    }
  }

  async setVideoQuality(mode) {
    const cleanMode = (mode === 'auto' || VIDEO_QUALITY_PRESETS[mode]) ? mode : 'auto';
    this.videoQualityMode = cleanMode;
    localStorage.setItem('lockedin_video_quality', cleanMode);

    if (cleanMode === 'auto') {
      this._autoQualityTierIndex = 0; // 540p cap (low CPU)
      this._healthyStatsCount = 0;
      await this.applyVideoQualityPreset(AUTO_QUALITY_TIERS[this._autoQualityTierIndex]);
      if (this.roomId) this.startAdaptiveQualityMonitor();
    } else {
      this.stopAdaptiveQualityMonitor();
      await this.applyVideoQualityPreset(cleanMode);
    }
  }

  async applyVideoQualityPreset(presetKey) {
    const preset = VIDEO_QUALITY_PRESETS[presetKey] || VIDEO_QUALITY_PRESETS['540p'];

    // 1. Live camera track constraint update (no reconnect)
    if (this.localCamStream) {
      const vidTrack = this.localCamStream.getVideoTracks()[0];
      if (vidTrack && vidTrack.applyConstraints) {
        try {
          await vidTrack.applyConstraints({
            width: { ideal: preset.width },
            height: { ideal: preset.height },
            frameRate: { ideal: preset.fps, max: preset.fps }
          });
        } catch (err) {
          console.warn(`[WebRTC] applyConstraints (${presetKey}) warning:`, err);
        }
      }
    }

    // 2. Live RTCRtpSender bitrate update on all connected peers
    this.peers.forEach(async (peerObj) => {
      if (!peerObj.pc) return;
      try {
        const videoSender = peerObj.pc.getSenders().find(s => s.track && s.track.kind === 'video');
        if (videoSender && videoSender.getParameters && videoSender.setParameters) {
          const params = videoSender.getParameters();
          if (!params.encodings || params.encodings.length === 0) {
            params.encodings = [{}];
          }
          params.encodings[0].maxBitrate = preset.maxBitrate;
          params.encodings[0].maxFramerate = preset.fps;
          params.degradationPreference = 'maintain-framerate';
          await videoSender.setParameters(params);
        }
      } catch (err) {
        console.warn(`[WebRTC] setParameters (${presetKey}) warning:`, err);
      }
    });
  }

  startAdaptiveQualityMonitor() {
    this.stopAdaptiveQualityMonitor();
    this.adaptiveQualityInterval = setInterval(async () => {
      if (document.hidden || this.isStandbyCam || this.videoQualityMode !== 'auto' || this.peers.size === 0) return;

      let worstLossRate = 0;
      let worstRtt = 0;
      let sampled = false;

      for (const peerObj of this.peers.values()) {
        if (!peerObj.pc || typeof peerObj.pc.getStats !== 'function') continue;
        try {
          const stats = await peerObj.pc.getStats();
          let packetsSent = 0;
          let packetsLost = 0;
          stats.forEach((report) => {
            if (report.type === 'outbound-rtp' && report.kind === 'video') {
              packetsSent += report.packetsSent || 0;
            }
            if (report.type === 'remote-inbound-rtp' && report.kind === 'video') {
              packetsLost += Math.max(0, report.packetsLost || 0);
              if (typeof report.roundTripTime === 'number') {
                worstRtt = Math.max(worstRtt, report.roundTripTime);
              }
            }
          });
          if (packetsSent > 0) {
            sampled = true;
            worstLossRate = Math.max(worstLossRate, packetsLost / (packetsSent + packetsLost));
          }
        } catch (e) {}
      }

      if (!sampled) return;

      if (worstLossRate > 0.05 || worstRtt > 0.35) {
        this._healthyStatsCount = 0;
        if (this._autoQualityTierIndex < AUTO_QUALITY_TIERS.length - 1) {
          this._autoQualityTierIndex++;
          const nextTier = AUTO_QUALITY_TIERS[this._autoQualityTierIndex];
          console.log(`[WebRTC Auto] Scaling down to ${nextTier} (loss=${(worstLossRate * 100).toFixed(1)}%, rtt=${Math.round(worstRtt * 1000)}ms)`);
          this.applyVideoQualityPreset(nextTier);
        }
      } else if (worstLossRate < 0.01 && worstRtt < 0.15) {
        this._healthyStatsCount++;
        if (this._healthyStatsCount >= 2 && this._autoQualityTierIndex > 0) {
          this._healthyStatsCount = 0;
          this._autoQualityTierIndex--;
          const nextTier = AUTO_QUALITY_TIERS[this._autoQualityTierIndex];
          console.log(`[WebRTC Auto] Network healthy — scaling up to ${nextTier}`);
          this.applyVideoQualityPreset(nextTier);
        }
      } else {
        this._healthyStatsCount = 0;
      }
    }, 10000);
  }

  stopAdaptiveQualityMonitor() {
    if (this.adaptiveQualityInterval) {
      clearInterval(this.adaptiveQualityInterval);
      this.adaptiveQualityInterval = null;
    }
  }

  async requestWakeLock() {
    if ('wakeLock' in navigator) {
      try {
        this.wakeLock = await navigator.wakeLock.request('screen');
        console.log('[WebRTC] Screen WakeLock acquired.');
        this.wakeLock.addEventListener('release', () => {
          console.log('[WebRTC] Screen WakeLock released.');
        });
      } catch (err) {
        console.warn('[WebRTC] WakeLock request error:', err);
      }
    }
    if (!this._wakeLockListener) {
      this._wakeLockListener = async () => {
        if (this.roomId && document.visibilityState === 'visible') {
          await this.requestWakeLock();
        }
      };
      document.addEventListener('visibilitychange', this._wakeLockListener);
    }
  }

  releaseWakeLock() {
    if (this.wakeLock) {
      try {
        this.wakeLock.release();
      } catch (e) {}
      this.wakeLock = null;
    }
  }

  shutdownForPageExit() {
    this.releaseWakeLock();
    if (this._wakeLockListener) {
      document.removeEventListener('visibilitychange', this._wakeLockListener);
      this._wakeLockListener = null;
    }
    this.stopAdaptiveQualityMonitor();
    this.stopVideoFilterLoop();
    if (this.pingInterval) {
      clearInterval(this.pingInterval);
      this.pingInterval = null;
    }
    if (this._visibilityThrottleHandler) {
      document.removeEventListener('visibilitychange', this._visibilityThrottleHandler);
      this._visibilityThrottleHandler = null;
    }
    [this._liveMicTrack, this._silentAudioTrack].forEach((track) => {
      try { track?.stop(); } catch (e) {}
    });
    this._liveMicTrack = null;
    this._silentAudioTrack = null;
    [this.rawCamStream, this.localCamStream, this.localScreenStream, this._filterStream].forEach((stream) => {
      try { stream?.getTracks().forEach((track) => track.stop()); } catch (e) {}
    });
    this.rawCamStream = null;
    this.localCamStream = null;
    this.localScreenStream = null;
    this._filterStream = null;
    this.peers.forEach((peer) => {
      try { peer.unsubsConn?.(); } catch (e) {}
      try { peer.unsubsCand?.(); } catch (e) {}
      try { peer.pc?.close(); } catch (e) {}
    });
    this.peers.clear();
    try { this.unsubscribeParticipants?.(); } catch (e) {}
    try { this.unsubscribeEvents?.(); } catch (e) {}
    try { this.unsubscribeRoomDoc?.(); } catch (e) {}
    this.unsubscribeParticipants = null;
    this.unsubscribeEvents = null;
    this.unsubscribeRoomDoc = null;
    try { this._silentAudioCtx?.close().catch(() => {}); } catch (e) {}
    this._silentAudioCtx = null;
  }

  async leaveStudyRoom() {
    console.log('[WebRTC] Leaving study room:', this.roomId);
    this._isLeaving = true;
    this._isJoining = false;
    this.releaseWakeLock();
    this.stopAdaptiveQualityMonitor();
    this.stopVideoFilterLoop();
    window.StudyWhiteboard?.detachRoom?.();
    this._peerSigCache?.clear?.();
    this._lastGridClass = null;
    this._lastOverflowKey = '';

    if (this.pingInterval) {
      clearInterval(this.pingInterval);
      this.pingInterval = null;
    }
    if (this.unsubscribeParticipants) {
      this.unsubscribeParticipants();
      this.unsubscribeParticipants = null;
    }
    if (this.unsubscribeEvents) {
      this.unsubscribeEvents();
      this.unsubscribeEvents = null;
    }
    if (this.unsubscribeRoomDoc) {
      this.unsubscribeRoomDoc();
      this.unsubscribeRoomDoc = null;
    }

    // Clean up Firestore presence & update room activeCount if empty
    if (this._unloadHandler) {
      window.removeEventListener('pagehide', this._unloadHandler);
      this._unloadHandler = null;
    }
    const oldRoomId = this.roomId;
    const oldPeerId = this.peerId;
    const wasEmpty = this.peers.size === 0;
    const pairIds = Array.from(this.peers.values()).map((p) => p.connectionId).filter(Boolean);
    this.roomId = null;
    this.cleanRoom = null;
    this.isPrivate = false;
    this.visibility = 'public';
    this.passcode = null;

    // Stop tracks (including rawCamStream & liveMicTrack)
    if (this._liveMicTrack) {
      try { this._liveMicTrack.stop(); } catch (e) {}
      this._liveMicTrack = null;
    }
    this._setAudioSessionMode('playback');
    if (this.rawCamStream) {
      try { this.rawCamStream.getTracks().forEach(t => t.stop()); } catch (e) {}
      this.rawCamStream = null;
    }
    if (this.localCamStream) {
      try { this.localCamStream.getTracks().forEach(t => t.stop()); } catch (e) {}
      this.localCamStream = null;
    }
    if (this.localScreenStream) {
      try { this.localScreenStream.getTracks().forEach(t => t.stop()); } catch (e) {}
      this.localScreenStream = null;
    }

    // Close connections & clear tiles
    this.peers.forEach((p, rId) => {
      if (p.unsubsConn) p.unsubsConn();
      if (p.unsubsCand) p.unsubsCand();
      if (p.pc) {
        try { p.pc.close(); } catch (e) {}
      }
      const tile = document.getElementById(`tile-${rId}`);
      if (tile) tile.remove();
    });
    this.peers.clear();

    // Reset DOM
    const localCamVideo = document.getElementById('local-cam-video');
    if (localCamVideo) localCamVideo.srcObject = null;
    const localScreenVideo = document.getElementById('local-screen-video');
    if (localScreenVideo) localScreenVideo.srcObject = null;

    if (window.TriggerEngine) window.TriggerEngine.stopMonitoring();
    if (window.StudyTimer) window.StudyTimer.pauseTimer();

    const roomBadge = document.getElementById('room-id-badge');
    if (roomBadge) {
      roomBadge.innerHTML = 'Lobby';
      roomBadge.style.color = '';
      roomBadge.style.borderColor = '';
    }
    const countBadge = document.getElementById('room-count-badge');
    if (countBadge) countBadge.textContent = '1/8 Online';

    const shareBar = document.getElementById('room-code-share-bar');
    if (shareBar) shareBar.classList.add('hidden');

    const leaveBtnHeader = document.getElementById('btn-leave-room-header');
    if (leaveBtnHeader) leaveBtnHeader.style.display = 'none';

    const studyView = document.getElementById('study-room-view');
    const lobbyView = document.getElementById('lobby-view');
    if (studyView) studyView.classList.add('hidden');
    if (lobbyView) lobbyView.classList.remove('hidden');

    if (window.LockedInNative?.stopFocusSession) {
      try { window.LockedInNative.stopFocusSession(); } catch (e) {}
    }

    try {
      const cleanups = [];
      if (oldRoomId && oldPeerId && window.FirebaseSync) {
        const connectionCleanups = [];
        pairIds.forEach((pairId) => {
          if (window.FirebaseSync.cleanupConnection) {
            connectionCleanups.push(window.FirebaseSync.cleanupConnection(oldRoomId, pairId));
          }
        });
        await Promise.allSettled(connectionCleanups);
        cleanups.push(window.FirebaseSync.removeParticipantPresence(oldRoomId, oldPeerId, wasEmpty));
        if (wasEmpty && oldRoomId !== 'MAIN-STUDY-HALL') {
          cleanups.push(window.FirebaseSync.pingRoom(oldRoomId, 0, false));
        }
      }
      if (window.FirebaseSync?.clearOwnNativePresence) {
        cleanups.push(window.FirebaseSync.clearOwnNativePresence());
      }
      await Promise.allSettled(cleanups);
    } finally {
      this._isLeaving = false;
    }
  }

  escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
  }
}

if (typeof window !== 'undefined') window.WebRTCRoom = new WebRTCRoomManager();
