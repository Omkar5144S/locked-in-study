import { isPermissionDeniedError, normalizeRoomCode } from './room-health.js';

export const MAX_ROOM_CAPACITY = 25;
export const PARTICIPANT_STALE_MS = 10 * 60 * 1000; // 10 minutes

function participantTimestampMs(entry) {
  if (!entry || typeof entry !== 'object') return null;
  for (const key of ['lastSeen', 'lastHeartbeat', 'joinedAt']) {
    const value = entry[key];
    if (value == null) continue;
    if (typeof value?.toMillis === 'function') return value.toMillis();
    if (typeof value === 'number' && Number.isFinite(value)) return value;
    if (typeof value === 'string') {
      const parsed = Date.parse(value);
      if (Number.isFinite(parsed)) return parsed;
    }
  }
  return null;
}

/** Missing/malformed maps never occupy a seat; old heartbeats are stale. */
export function isActiveParticipantEntry(entry, nowMs = Date.now(), staleMs = PARTICIPANT_STALE_MS) {
  if (!entry || typeof entry !== 'object' || Array.isArray(entry)) return false;
  const seenMs = participantTimestampMs(entry);
  if (seenMs == null) return true; // legacy entry without a timestamp: cannot prove it is stale
  return nowMs - seenMs <= staleMs;
}

/**
 * A room is full only when its active participants fill every seat.
 * - `participants` (when present) is authoritative, so a brand-new room with
 *   0 participants is never blocked.
 * - Entries whose last heartbeat is older than 10 minutes, and null/missing
 *   entries, do not hold a seat.
 * - A peer/user that already holds a seat can always re-join.
 * - Without a participants map we fall back to the room's declared counts.
 */
export function isRoomAtCapacity(room, maxCapacity = MAX_ROOM_CAPACITY, selfPeerId = null, nowMs = Date.now()) {
  const cap = Math.max(1, Number(room?.maxCapacity || maxCapacity || MAX_ROOM_CAPACITY));
  const participants = room?.participants && typeof room.participants === 'object' && !Array.isArray(room.participants)
    ? room.participants
    : null;
  if (participants) {
    const activeSeats = Object.entries(participants)
      .filter(([, entry]) => isActiveParticipantEntry(entry, nowMs));
    const self = selfPeerId ? String(selfPeerId) : '';
    if (self) {
      const alreadySeated = activeSeats.some(([seatId, entry]) => (
        seatId === self ||
        String(entry?.peerId || '') === self ||
        String(entry?.userId || '') === self
      ));
      if (alreadySeated) return false;
    }
    return activeSeats.length >= cap;
  }
  const count = Math.max(0, parseInt(room?.activeCount ?? room?.participantCount ?? 0, 10) || 0);
  return count >= cap;
}

/** Trim/case/symbol-normalize a typed room code for lookup. */
export function normalizeRoomLookupCode(rawCode) {
  return normalizeRoomCode(rawCode, '');
}

/**
 * Finds a room whose id / roomId / roomCode matches the typed code after
 * normalization (so casing, surrounding whitespace and punctuation never
 * cause a "room not found" on join).
 */
export function findMatchingRoomByCode(rooms, rawCode) {
  const target = normalizeRoomLookupCode(rawCode);
  if (!target) return null;
  const list = Array.isArray(rooms) ? rooms : [];
  for (const room of list) {
    const candidates = [room?.id, room?.roomId, room?.roomCode, room?.code];
    if (candidates.some((value) => normalizeRoomCode(value, '') === target)) return room;
  }
  return null;
}

/**
 * The parent room document (activeCount / participants map) is best-effort:
 * Firestore rules commonly allow a user's own participant presence write but
 * deny updates to the parent room doc. A failure there must never abort a
 * join once presence succeeded.
 */
export async function updateParentRoomMetadataSafely(updateFn, onError = null) {
  if (typeof updateFn !== 'function') {
    return { ok: false, error: new Error('No room metadata updater') };
  }
  try {
    const result = await updateFn();
    if (result === false) {
      const error = Object.assign(new Error('Room metadata update was rejected'), { code: 'room-metadata-rejected' });
      if (typeof onError === 'function') { try { onError(error); } catch (e) {} }
      return { ok: false, error };
    }
    return { ok: true, error: null };
  } catch (error) {
    if (typeof onError === 'function') { try { onError(error); } catch (e) {} }
    return { ok: false, error };
  }
}

/** Human-readable reason for a failed join toast. */
export function describeRoomJoinError(error) {
  if (!error) return 'unknown error';
  const code = String(error.code || '').toLowerCase();
  if (code.includes('permission-denied')) return 'permission-denied';
  if (code.includes('not-found')) return 'not-found';
  if (code.includes('unavailable')) return 'unavailable';
  if (code.includes('unauthenticated')) return 'unauthenticated';
  if (code.includes('failed-precondition')) return 'failed-precondition';
  if (code.includes('resource-exhausted')) return 'resource-exhausted';
  const message = String(error.message || '').trim();
  return message || code || 'unknown error';
}

export async function joinWithLocalFallback(joinCloud, joinLocal, isOffline = false) {
  try {
    return await joinCloud();
  } catch (error) {
    if (!isOffline && !isPermissionDeniedError(error)) throw error;
    return joinLocal(error);
  }
}

export async function requestMediaStream(mediaDevices, constraints) {
  if (typeof mediaDevices?.getUserMedia !== 'function') {
    return { stream: null, error: new Error('MediaDevices unavailable') };
  }
  try {
    return { stream: await mediaDevices.getUserMedia(constraints), error: null };
  } catch (error) {
    return { stream: null, error };
  }
}

export function normalizeRoomVisibility(room) {
  if (room && (room.visibility === 'private' || room.isPrivate === true)) {
    return 'private';
  }
  return 'public';
}

export function filterDirectoryRooms(rooms, sectorFilter = 'all') {
  const list = Array.isArray(rooms) ? rooms : [];
  const filter = String(sectorFilter || 'all').toLowerCase();
  if (filter === 'all') return [...list];
  return list.filter((r) => String(r?.sector || r?.category || '').toLowerCase() === filter);
}

export function canDirectJoinRoom(room) {
  return normalizeRoomVisibility(room) === 'public';
}

export function validatePrivateRoomCodeEntry(targetRoomId, enteredCode) {
  const normalize = (val) => String(val || '').trim().toUpperCase().replace(/[^A-Z0-9_-]/g, '').slice(0, 24);
  const expected = normalize(targetRoomId);
  const actual = normalize(enteredCode);
  return Boolean(expected && actual && expected === actual);
}
