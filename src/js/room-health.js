/**
 * Room Health & Normalization Utilities
 * Pure helpers (testable in Node) + lightweight RoomHealth tracker for UI diagnostics.
 */

export function normalizeRoomCode(rawCode, fallback = '') {
  const cleaned = String(rawCode ?? '')
    .trim()
    .toUpperCase()
    .replace(/[^A-Z0-9_-]/g, '')
    .slice(0, 24);
  if (cleaned) return cleaned;
  return String(fallback ?? '')
    .trim()
    .toUpperCase()
    .replace(/[^A-Z0-9_-]/g, '')
    .slice(0, 24);
}

export function isPermissionDeniedError(err) {
  if (!err) return false;
  const code = String(err.code || '').toLowerCase();
  const msg = String(err.message || err || '');
  return (
    code === 'permission-denied' ||
    code === 'firestore/permission-denied' ||
    /permission[-_ ]?denied|insufficient permissions|missing or insufficient permissions/i.test(msg)
  );
}

export function classifyRoomError(context, err) {
  const code = String(err?.code || '');
  if (isPermissionDeniedError(err)) {
    return {
      category: 'permission-denied',
      code: code || 'permission-denied',
      needsRulesPublish: true,
      userMessage: 'Cloud sync is blocked (permission-denied) — publish the Firestore rules.'
    };
  }
  if (context === 'participant-write') {
    return {
      category: 'participant-write-failed',
      code: code || 'participant-write-failed',
      needsRulesPublish: false,
      userMessage: 'Participant presence write failed — roommates may not see your tile yet.'
    };
  }
  if (context === 'peer-connection') {
    return {
      category: 'peer-connection-failed',
      code: code || 'peer-connection-failed',
      needsRulesPublish: false,
      userMessage: 'Peer video connection failed — room sync is still active; try reconnecting.'
    };
  }
  return {
    category: 'room-sync-failed',
    code: code || 'room-sync-failed',
    needsRulesPublish: false,
    userMessage: 'Room sync failed — check your connection and try again.'
  };
}

function toMs(val, fallbackMs) {
  if (val && typeof val.toMillis === 'function') return val.toMillis();
  if (typeof val === 'number' && Number.isFinite(val)) return val;
  return fallbackMs;
}

/**
 * Splits participant docs into active vs stale (older than staleMs, default 2 min).
 * @param {Array<{id?: string, data: object, ref?: any}>} docs
 */
export function partitionParticipantsByHeartbeat(docs, nowMs = Date.now(), staleMs = 120000) {
  const active = [];
  const stale = [];
  if (!Array.isArray(docs)) return { active, stale };

  for (const entry of docs) {
    const data = entry?.data || entry || {};
    const hbMs = toMs(
      data.lastHeartbeat ?? data.lastSeen ?? data.joinedAt,
      nowMs
    );
    if (Math.abs(nowMs - hbMs) <= staleMs) {
      active.push(entry);
    } else {
      stale.push(entry);
    }
  }
  return { active, stale };
}

export class RoomHealthTracker {
  constructor() {
    this.reset();
    this._listeners = new Set();
  }

  reset() {
    this.roomSync = 'ok';
    this.participantWrite = 'ok';
    this.peerConnection = 'ok';
    this.rulesPublishNeeded = false;
    this.lastIssue = null;
    this.stalePurgedCount = 0;
  }

  recordSuccess(context) {
    // A successful Firestore operation proves that the current rules and auth
    // context permit this cloud path. Clear stale permission-denied warnings.
    this.rulesPublishNeeded = false;
    if (context === 'room-sync') this.roomSync = 'ok';
    if (context === 'participant-write') this.participantWrite = 'ok';
    if (context === 'peer-connection') this.peerConnection = 'ok';
    if (this.roomSync === 'ok' && this.participantWrite === 'ok' && this.peerConnection === 'ok') {
      this.lastIssue = null;
    }
    this._emit();
  }

  recordError(context, err) {
    const info = classifyRoomError(context, err);
    if (info.needsRulesPublish) {
      this.rulesPublishNeeded = true;
    }
    if (context === 'participant-write') {
      this.participantWrite = info.needsRulesPublish ? 'blocked' : 'failed';
    } else if (context === 'peer-connection') {
      this.peerConnection = 'failed';
    } else {
      this.roomSync = info.needsRulesPublish ? 'blocked' : 'degraded';
    }
    this.lastIssue = {
      ...info,
      context,
      at: Date.now()
    };
    this._emit();
    return info;
  }

  recordStalePurged(count) {
    const n = Number(count) || 0;
    if (n > 0) {
      this.stalePurgedCount += n;
      this._emit();
    }
  }

  getSummary() {
    if (this.rulesPublishNeeded) {
      return {
        status: 'blocked',
        label: 'Rules needed',
        detail: 'Cloud sync blocked (permission-denied). Publish firestore.rules in Firebase Console.',
        rulesPublishNeeded: true,
        roomSync: this.roomSync,
        participantWrite: this.participantWrite,
        peerConnection: this.peerConnection,
        stalePurgedCount: this.stalePurgedCount
      };
    }
    if (this.participantWrite === 'failed') {
      return {
        status: 'warning',
        label: 'Presence issue',
        detail: this.lastIssue?.userMessage || 'Participant write failed.',
        rulesPublishNeeded: false,
        roomSync: this.roomSync,
        participantWrite: this.participantWrite,
        peerConnection: this.peerConnection,
        stalePurgedCount: this.stalePurgedCount
      };
    }
    if (this.peerConnection === 'failed') {
      return {
        status: 'warning',
        label: 'Peer link issue',
        detail: this.lastIssue?.userMessage || 'Peer video connection failed.',
        rulesPublishNeeded: false,
        roomSync: this.roomSync,
        participantWrite: this.participantWrite,
        peerConnection: this.peerConnection,
        stalePurgedCount: this.stalePurgedCount
      };
    }
    if (this.roomSync !== 'ok') {
      return {
        status: 'warning',
        label: 'Room sync issue',
        detail: this.lastIssue?.userMessage || 'Room sync degraded.',
        rulesPublishNeeded: false,
        roomSync: this.roomSync,
        participantWrite: this.participantWrite,
        peerConnection: this.peerConnection,
        stalePurgedCount: this.stalePurgedCount
      };
    }
    return {
      status: 'healthy',
      label: 'Online',
      detail: 'Cloud sync, presence, and peer signaling look good.',
      rulesPublishNeeded: false,
      roomSync: this.roomSync,
      participantWrite: this.participantWrite,
      peerConnection: this.peerConnection,
      stalePurgedCount: this.stalePurgedCount
    };
  }

  subscribe(fn) {
    if (typeof fn !== 'function') return () => {};
    this._listeners.add(fn);
    return () => this._listeners.delete(fn);
  }

  _emit() {
    const summary = this.getSummary();
    this._listeners.forEach((fn) => {
      try { fn(summary, this.lastIssue); } catch (e) {}
    });
  }
}

export const roomHealth = new RoomHealthTracker();

if (typeof window !== 'undefined') {
  window.normalizeRoomCode = normalizeRoomCode;
  window.RoomHealth = roomHealth;
}
