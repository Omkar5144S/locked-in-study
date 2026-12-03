import { isPermissionDeniedError } from './room-health.js';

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
