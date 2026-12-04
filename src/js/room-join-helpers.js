import { isPermissionDeniedError } from './room-health.js';

export const MAX_ROOM_CAPACITY = 25;

/**
 * A room is full only when its existing participants fill every seat.
 * - `participants` (when present) is authoritative, so a brand-new room with
 *   0 participants is never blocked and a peer that already holds a seat can
 *   always re-join.
 * - Without a participants map we fall back to the room's declared counts.
 */
export function isRoomAtCapacity(room, maxCapacity = MAX_ROOM_CAPACITY, selfPeerId = null) {
  const cap = Math.max(1, Number(room?.maxCapacity || maxCapacity || MAX_ROOM_CAPACITY));
  const participants = room?.participants && typeof room.participants === 'object'
    ? room.participants
    : null;
  if (participants) {
    const seats = Object.keys(participants);
    if (selfPeerId && seats.includes(String(selfPeerId))) return false; // already holds a seat
    return seats.length >= cap;
  }
  const count = Math.max(0, parseInt(room?.activeCount ?? room?.participantCount ?? 0, 10) || 0);
  return count >= cap;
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
