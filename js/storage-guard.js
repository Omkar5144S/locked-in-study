/**
 * storage-guard.js
 * Safe storage wrappers: localStorage read/write (quota / private-browsing safe)
 * plus a guarded IndexedDB KV helper. Never throws from storage access.
 */
(function () {
  'use strict';

  const API_NAME = 'LockedInStorageGuard';

  function isQuotaError(e) {
    if (!e) return false;
    if (e.name === 'QuotaExceededError') return true;
    if (/quota/i.test(String(e && e.message))) return true;
    return false;
  }

  function isSecurityError(e) {
    if (!e) return false;
    if (e.name === 'SecurityError') return true;
    if (/security|denied|private/i.test(String(e && e.message))) return true;
    return false;
  }

  function storageAvailable() {
    try {
      const s = window.localStorage;
      if (!s) return false;
      const k = '__storage_guard_probe__';
      s.setItem(k, k);
      s.removeItem(k);
      return true;
    } catch (e) {
      return false;
    }
  }

  // Safe getters/setters. safeSet reports failures instead of throwing.
  function safeGet(key, fallback) {
    try {
      const raw = window.localStorage.getItem(key);
      return raw === null || raw === undefined ? fallback : raw;
    } catch (e) {
      if (isSecurityError(e) || isQuotaError(e)) return fallback;
      throw e;
    }
  }

  function safeSet(key, value) {
    try {
      window.localStorage.setItem(key, value);
      return { ok: true };
    } catch (e) {
      if (isQuotaError(e)) return { ok: false, quota: true, error: e };
      if (isSecurityError(e)) return { ok: false, security: true, error: e };
      throw e;
    }
  }

  function safeRemove(key) {
    try {
      window.localStorage.removeItem(key);
      return true;
    } catch (e) {
      if (isSecurityError(e) || isQuotaError(e)) return false;
      throw e;
    }
  }

  function safeClear() {
    try {
      window.localStorage.clear();
      return true;
    } catch (e) {
      if (isSecurityError(e) || isQuotaError(e)) return false;
      throw e;
    }
  }

  // JSON parse that falls back instead of throwing.
  function safeParseJSON(text, fallback) {
    if (typeof text !== 'string') return fallback;
    try {
      return JSON.parse(text);
    } catch (e) {
      return fallback;
    }
  }

  // SafeStorage facade (same surface as localStorage, but non-throwing).
  const SafeStorage = {
    getItem: safeGet,
    setItem: safeSet,
    removeItem: safeRemove,
    clear: safeClear
  };

  // Guarded IndexedDB KV store (database "locked-in-study-db", store "kv").
  const IDB_NAME = 'locked-in-study-db';
  const IDB_VERSION = 1;
  const IDB_STORE = 'kv';

  function idbOpen() {
    return new Promise(function (resolve, reject) {
      if (typeof indexedDB === 'undefined') {
        reject(new Error('IndexedDB unavailable'));
        return;
      }
      let req;
      try {
        req = indexedDB.open(IDB_NAME, IDB_VERSION);
      } catch (e) {
        reject(e);
        return;
      }
      req.onupgradeneeded = function () {
        const db = req.result;
        if (!db.objectStoreNames.contains(IDB_STORE)) {
          db.createObjectStore(IDB_STORE);
        }
      };
      req.onsuccess = function () {
        resolve(req.result);
      };
      req.onerror = function () {
        reject(req.error || new Error('IndexedDB open failed'));
      };
    });
  }

  function idbRun(mode, key, value) {
    return idbOpen().then(function (db) {
      return new Promise(function (resolve, reject) {
        let tx;
        try {
          tx = db.transaction(IDB_STORE, mode);
        } catch (e) {
          reject(e);
          return;
        }
        const store = tx.objectStore(IDB_STORE);
        if (mode === 'readwrite' && value !== undefined) {
          store.put(value, key);
        } else if (mode === 'readonly') {
          const getReq = store.get(key);
          getReq.onsuccess = function () {
            resolve(getReq.result);
          };
          getReq.onerror = function () {
            reject(getReq.error || new Error('IndexedDB get failed'));
          };
        } else {
          store.delete(key);
        }
        tx.oncomplete = function () {
          resolve();
        };
        tx.onerror = function () {
          reject(tx.error || new Error('IndexedDB transaction failed'));
        };
      });
    });
  }

  const IDB = {
    set: function (key, value) {
      return idbRun('readwrite', key, value).catch(function (e) { /* swallow */ });
    },
    get: function (key) {
      return idbRun('readonly', key).catch(function () { return undefined; });
    },
    remove: function (key) {
      return idbRun('readwrite', key).catch(function () { /* swallow */ });
    }
  };

  const Guard = {
    isQuotaError,
    isSecurityError,
    storageAvailable,
    safeGet,
    safeSet,
    safeRemove,
    safeClear,
    safeParseJSON,
    SafeStorage,
    IDB
  };

  window[API_NAME] = Guard;
})();
