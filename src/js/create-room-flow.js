export const CREATE_ROOM_TIMEOUT_MS = 4000;

export function promiseWithTimeout(promise, timeoutMs = CREATE_ROOM_TIMEOUT_MS, message = 'Room sync timed out.') {
  let timeoutId;
  return Promise.race([
    Promise.resolve(promise),
    new Promise((_, reject) => {
      timeoutId = setTimeout(() => {
        const error = new Error(message);
        error.code = 'room-sync-timeout';
        reject(error);
      }, timeoutMs);
    })
  ]).finally(() => clearTimeout(timeoutId));
}

export async function createRoomWithFallback({
  button,
  createCloudRoom,
  enterRoom,
  showToast,
  logError = (error) => console.warn('[Room] Cloud setup unavailable; entering locally:', error),
  timeoutMs = CREATE_ROOM_TIMEOUT_MS
}) {
  const originalHtml = button?.innerHTML ?? '';
  if (button) {
    button.disabled = true;
    button.setAttribute?.('aria-busy', 'true');
    button.innerHTML = '<span class="room-create-loading"><span class="room-create-spinner" aria-hidden="true"></span><span>Creating room…</span></span>';
  }
  showToast?.('Setting up your study room…', timeoutMs + 1800);

  try {
    const cloudRoom = await promiseWithTimeout(
      Promise.resolve().then(createCloudRoom),
      timeoutMs,
      `Room sync timed out after ${timeoutMs}ms.`
    );
    await enterRoom({ forceLocal: false, cloudRoom });
    return { mode: 'cloud', cloudRoom };
  } catch (error) {
    logError?.(error);
    try {
      await enterRoom({ forceLocal: true, error });
      showToast?.('Room ready (syncing in background…)', 4200);
      return { mode: 'local', error };
    } catch (entryError) {
      logError?.(entryError);
      showToast?.('Could not open the study room. Please try again.', 4800);
      throw entryError;
    }
  } finally {
    if (button) {
      button.disabled = false;
      button.removeAttribute?.('aria-busy');
      button.innerHTML = originalHtml;
    }
  }
}
