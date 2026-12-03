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
