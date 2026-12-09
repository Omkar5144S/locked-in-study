/**
 * LOCKED-IN: Firebase Config & Cloud Sync
 * Connects every visitor directly to Cloud Firestore & Firebase Auth (my-study-project-c37cd).
 */

import {
  normalizeRoomCode,
  partitionParticipantsByHeartbeat,
  roomHealth
} from './room-health.js';
import { MAX_ROOM_CAPACITY, findMatchingRoomByCode } from './room-join-helpers.js';
import { buildProfileSummary, normalizeStudentProfile } from './student-profile.js';

/**
 * v1.6.1.10: strict Firebase payload sanitizer.
 * Firebase rejects any write whose object graph contains `undefined`
 * ("First argument contains undefined in property ..."), which silently
 * aborted room creation and participant presence writes. This recursively
 * strips undefined values and keeps every value JSON-safe.
 *
 * `schema` is optional: when supplied, missing keys are filled with a typed
 * default ('' for strings, [] for arrays, 0 for numbers, false for booleans,
 * or a recursively sanitized object) instead of being dropped.
 */
export function sanitizeFirebasePayload(value, schema = null) {
  if (value === undefined || value === null) {
    return value === null ? null : schemaDefault(schema);
  }
  if (typeof value === 'number') return Number.isFinite(value) ? value : 0;
  if (typeof value === 'string' || typeof value === 'boolean') return value;
  if (typeof value === 'function' || typeof value === 'symbol' || typeof value === 'bigint') return undefined;
  if (value instanceof Date) return value;
  if (Array.isArray(value)) {
    const list = value
      .map((item) => sanitizeFirebasePayload(item, Array.isArray(schema) ? schema[0] : null))
      .filter((item) => item !== undefined);
    return list;
  }
  if (typeof value === 'object') {
    // Pass through Firebase sentinels (FieldValue.serverTimestamp/increment,
    // Timestamp, GeoPoint, DocumentReference...) instead of flattening them.
    const proto = Object.getPrototypeOf(value);
    if (proto !== Object.prototype && proto !== null) return value;

    const out = {};
    const schemaObj = schema && typeof schema === 'object' && !Array.isArray(schema) ? schema : {};
    for (const [key, raw] of Object.entries(value)) {
      const childSchema = Object.prototype.hasOwnProperty.call(schemaObj, key) ? schemaObj[key] : null;
      const clean = sanitizeFirebasePayload(raw, childSchema);
      if (clean !== undefined) out[key] = clean;
      else if (childSchema !== null) out[key] = schemaDefault(childSchema);
    }
    for (const key of Object.keys(schemaObj)) {
      if (!Object.prototype.hasOwnProperty.call(out, key)) out[key] = schemaDefault(schemaObj[key]);
    }
    return out;
  }
  return undefined;
}

function schemaDefault(schema) {
  if (schema === undefined || schema === null) return undefined;
  if (Array.isArray(schema)) return [];
  if (typeof schema === 'string') return '';
  if (typeof schema === 'number') return 0;
  if (typeof schema === 'boolean') return false;
  if (typeof schema === 'object') return sanitizeFirebasePayload({}, schema);
  return undefined;
}

const PROFILE_SUMMARY_SCHEMA = Object.freeze({
  targetExam: '',
  institution: '',
  bio: '',
  interests: [],
  hobbies: [],
  streak: 0,
  petLabel: ''
});

/** Always returns a complete profileSummary with concrete Firebase-safe values. */
export function sanitizeProfileSummary(summary) {
  return sanitizeFirebasePayload(
    summary && typeof summary === 'object' && !Array.isArray(summary) ? summary : {},
    PROFILE_SUMMARY_SCHEMA
  );
}


/** Detects embedded Android WebView environments where Google OAuth popups are blocked. */
export function isEmbeddedAndroidWebView(
  ua = (typeof navigator !== 'undefined' ? navigator.userAgent : ''),
  hasBridge = (typeof window !== 'undefined' && !!window.LockedInAndroid)
) {
  return Boolean(hasBridge || /;\s*wv\)/i.test(String(ua || '')));
}

/** Maps Firebase Auth error codes to safe, actionable user messages without leaking tokens or emails. */
export function formatFirebaseAuthError(err) {
  const code = String(err?.code || '').trim();
  switch (code) {
    case 'auth/popup-closed-by-user':
    case 'auth/cancelled-popup-request':
      return 'Sign-in cancelled. Offline guest mode remains active.';
    case 'auth/popup-blocked':
      return 'Sign-in popup was blocked by your browser.';
    case 'auth/account-exists-with-different-credential':
      return 'An account already exists with this email using another sign-in method.';
    case 'auth/unauthorized-domain':
      return 'This domain is not authorized for Google Sign-In in Firebase Console.';
    case 'auth/network-request-failed':
    case 'auth/network-request-timed-out':
      return 'Network unavailable. Offline guest mode remains active.';
    case 'auth/embedded-webview-unsupported':
    case 'auth/operation-not-supported-in-this-environment':
      return 'Google Sign-In is unsupported in this embedded browser. Use the native app or Chrome.';
    default:
      return code
        ? `Google Sign-In failed (${code}). Offline guest mode remains active.`
        : 'Google Sign-In failed. Offline guest mode remains active.';
  }
}

const DEFAULT_FIREBASE_CONFIG = {
  apiKey: "AIzaSyDFPaC9mEWz5rdjFR6WC7ANx8lwuxk41z0",
  authDomain: "my-study-project-c37cd.firebaseapp.com",
  projectId: "my-study-project-c37cd",
  storageBucket: "my-study-project-c37cd.firebasestorage.app",
  messagingSenderId: "449695129957",
  appId: "1:449695129957:web:aba918c9ca70729104c18c",
  measurementId: "G-YDKTBLK1FK"
};

function readLocalProfileSummary() {
  try {
    const raw = JSON.parse(localStorage.getItem('lockedin_student_profile') || 'null');
    const profile = normalizeStudentProfile(raw);
    const streak = parseInt(localStorage.getItem('lockedin_study_streak') || '0', 10) || 0;
    const activePet = localStorage.getItem('lockedin_active_pet') || 'cat';
    const petLabel = (window.StudyPets?.PET_META?.[activePet]?.name) || 'Pixel Cat';
    return buildProfileSummary(profile, { streak, petLabel });
  } catch (e) {
    return buildProfileSummary(null, { streak: 0, petLabel: 'Pixel Cat' });
  }
}

class FirebaseManager {
  constructor() {
    this.isConfigured = false;
    this.auth = null;
    this.db = null;
    this.currentUser = null;
    this.authListeners = [];
    this.eventListeners = new Map();
    this.roomListeners = new Map();
    this.broadcastChannels = new Map();
    this.knownRooms = new Set();
    // v1.6.1.11: normalized code -> real Firestore doc id (legacy/mixed-case rooms).
    this._roomAliases = new Map();
    this.lastAuthError = null;
    this.offlineLocalMode = false;
    this._anonSignInInFlight = null;
    this._initPromise = null;
    this._initialized = false;
    this._authListenerBound = false;
    this._authReadyResolve = null;
    this._authReadyPromise = new Promise((resolve) => {
      this._authReadyResolve = resolve;
    });
  }

  /** v1.6.1.10: sanitize any object before handing it to Firestore. */
  sanitizePayload(value, schema = null) {
    return sanitizeFirebasePayload(value, schema);
  }

  getSavedConfig() {
    if (typeof window !== 'undefined' && window.FIREBASE_CONFIG && typeof window.FIREBASE_CONFIG === 'object' && window.FIREBASE_CONFIG.apiKey && window.FIREBASE_CONFIG.projectId) {
      return window.FIREBASE_CONFIG;
    }
    return DEFAULT_FIREBASE_CONFIG;
  }

  saveConfig(configObj) {
    if (!configObj || typeof configObj !== 'object') {
      localStorage.removeItem('lockedin_firebase_config');
      window.FIREBASE_CONFIG = null;
      return this.init(true);
    }
    try {
      localStorage.setItem('lockedin_firebase_config', JSON.stringify(configObj));
      window.FIREBASE_CONFIG = configObj;
      return this.init(true);
    } catch (e) {
      console.error('[Firebase] Failed to save config:', e);
      return false;
    }
  }

  init(force = false) {
    if (force) {
      this._initPromise = null;
      this._initialized = false;
      this._authReadyPromise = new Promise((resolve) => {
        this._authReadyResolve = resolve;
      });
    }
    if (this._initPromise) {
      return this._initPromise;
    }

    this._initPromise = (async () => {
      if (typeof document !== 'undefined' && document.readyState === 'loading' && (typeof window === 'undefined' || !window.firebase)) {
        await new Promise((resolve) => document.addEventListener('DOMContentLoaded', resolve, { once: true }));
      }

      const config = this.getSavedConfig();
      if (!config || !config.apiKey || !config.projectId || typeof window === 'undefined' || !window.firebase) {
        console.error('[Firebase] Firebase SDK or config unavailable.');
        this.isConfigured = false;
        if (this._authReadyResolve) {
          this._authReadyResolve(null);
          this._authReadyResolve = null;
        }
        return false;
      }

      try {
        if (!window.firebase.apps.length) {
          window.firebase.initializeApp(config);
        }
        this.auth = window.firebase.auth();
        this.db = window.firebase.firestore();
        this.isConfigured = true;

        // Enforce persistent local login across page reloads, tab closes, and browser restarts
        if (window.firebase.auth.Auth && window.firebase.auth.Auth.Persistence && window.firebase.auth.Auth.Persistence.LOCAL) {
          this.auth.setPersistence(window.firebase.auth.Auth.Persistence.LOCAL).catch((err) => {
            console.warn('[Firebase] setPersistence warning:', err);
          });
        }

        // Check redirect result FIRST so anonymous auto-login never races with Google redirect
        const redirectPromise = this.initRedirectResult().catch((err) => {
          console.warn('[Firebase] initRedirectResult error:', err);
          return null;
        });

        if (!this._authListenerBound) {
          this._authListenerBound = true;
          this.auth.onAuthStateChanged(async (user) => {
            await redirectPromise;
            const activeUser = this.auth.currentUser || user;

            if (activeUser) {
              const isGoogleUser = !activeUser.isAnonymous;
              let callSign = localStorage.getItem('lockedin_display_name') || activeUser.displayName || 'Scholar_' + activeUser.uid.slice(-4);
              let subjectGoal = localStorage.getItem('lockedin_subject_goal') || 'Deep Study & Practice';
              let photoURL = isGoogleUser ? (activeUser.photoURL || '') : '';
              let cloudProfile = null;

              // Restore cached profile from localStorage backup first
              try {
                const cachedRaw = localStorage.getItem('lockedin_profile_' + activeUser.uid);
                if (cachedRaw) cloudProfile = JSON.parse(cachedRaw);
              } catch (e) {}

              if (isGoogleUser && this.db) {
                try {
                  const uDoc = await this.db.collection('users').doc(activeUser.uid).get();
                  if (uDoc.exists) {
                    const uData = uDoc.data();
                    cloudProfile = { ...(cloudProfile || {}), ...uData };
                    if (uData.callSign) callSign = uData.callSign;
                    if (uData.subjectGoal) subjectGoal = uData.subjectGoal;
                    if (uData.photoURL) photoURL = uData.photoURL;
                  }
                } catch (e) {
                  console.warn('[Firebase] User profile fetch warning:', e);
                }
              }

              if (isGoogleUser) {
                localStorage.setItem('lockedin_display_name', callSign);
                localStorage.setItem('lockedin_subject_goal', subjectGoal);
                if (cloudProfile) {
                  try {
                    localStorage.setItem('lockedin_profile_' + activeUser.uid, JSON.stringify(cloudProfile));
                  } catch (e) {}
                }
              }

              this.currentUser = {
                uid: activeUser.uid,
                isAnonymous: activeUser.isAnonymous,
                displayName: activeUser.displayName || callSign,
                callSign: callSign,
                subjectGoal: subjectGoal,
                photoURL: photoURL,
                isVerified: isGoogleUser
              };

              if (window.Leaderboard && window.Leaderboard.currentUser) {
                window.Leaderboard.currentUser.uid = activeUser.uid;
                window.Leaderboard.currentUser.displayName = callSign;
                window.Leaderboard.currentUser.subjectGoal = subjectGoal;
                if (cloudProfile) {
                  if (typeof cloudProfile.totalPoints === 'number') window.Leaderboard.currentUser.totalPoints = Math.max(0, cloudProfile.totalPoints);
                  if (typeof cloudProfile.cleanStudyMinutes === 'number') window.Leaderboard.currentUser.cleanStudyMinutes = cloudProfile.cleanStudyMinutes;
                  if (typeof cloudProfile.shameCount === 'number') window.Leaderboard.currentUser.shameCount = cloudProfile.shameCount;
                  if (cloudProfile.topTrigger) window.Leaderboard.currentUser.topTrigger = cloudProfile.topTrigger;
                  if (typeof cloudProfile.xp === 'number') window.Leaderboard.currentUser.xp = cloudProfile.xp;
                  if (typeof cloudProfile.coins === 'number') window.Leaderboard.currentUser.coins = cloudProfile.coins;
                  if (typeof cloudProfile.level === 'number') window.Leaderboard.currentUser.level = cloudProfile.level;
                  if (typeof cloudProfile.dailyStreak === 'number') window.Leaderboard.currentUser.dailyStreak = cloudProfile.dailyStreak;
                  if (cloudProfile.lastStudyDate) window.Leaderboard.currentUser.lastStudyDate = cloudProfile.lastStudyDate;
                  if (Array.isArray(cloudProfile.unlockedBadges)) window.Leaderboard.currentUser.unlockedBadges = cloudProfile.unlockedBadges;
                  if (Array.isArray(cloudProfile.unlockedThemes)) window.Leaderboard.currentUser.unlockedThemes = cloudProfile.unlockedThemes;
                  if (cloudProfile.equippedTheme) {
                    window.Leaderboard.currentUser.equippedTheme = cloudProfile.equippedTheme;
                    if (window.Leaderboard.applyTheme) window.Leaderboard.applyTheme(cloudProfile.equippedTheme);
                  }
                  if (Array.isArray(cloudProfile.unlockedPets)) window.Leaderboard.currentUser.unlockedPets = cloudProfile.unlockedPets;
                  if (cloudProfile.equippedPet) {
                    window.Leaderboard.currentUser.equippedPet = cloudProfile.equippedPet;
                    window.Leaderboard.currentUser.activePet = cloudProfile.equippedPet;
                  }
                }
                if (typeof window.Leaderboard.renderHUD === 'function') window.Leaderboard.renderHUD();
                if (typeof window.Leaderboard.renderBoards === 'function') window.Leaderboard.renderBoards();
              }

              this.authListeners.forEach(cb => cb(this.currentUser));
              if (this._authReadyResolve) {
                this._authReadyResolve(this.currentUser);
                this._authReadyResolve = null;
              }
              return;
            }

            // No user signed in yet — automatically sign in anonymously so Firestore rules work seamlessly
            if (!this._anonSignInInFlight) {
              this._anonSignInInFlight = this.auth.signInAnonymously().catch((anonErr) => {
                console.warn('[Firebase] Automatic anonymous sign-in unavailable:', anonErr.code || anonErr.message);
                this.lastAuthError = anonErr;
                this.currentUser = null;
                this.authListeners.forEach(cb => cb(null));
                if (this._authReadyResolve) {
                  this._authReadyResolve(null);
                  this._authReadyResolve = null;
                }
                return null;
              }).finally(() => {
                this._anonSignInInFlight = null;
              });
            }
          });
        }

        this._initialized = true;
        console.log('[Firebase] Connected to Cloud Project:', config.projectId);
        return true;
      } catch (err) {
        console.error('[Firebase] Initialization error:', err);
        this.isConfigured = false;
        if (this._authReadyResolve) {
          this._authReadyResolve(null);
          this._authReadyResolve = null;
        }
        return false;
      }
    })();

    return this._initPromise;
  }

  async waitForAuth(timeoutMs = 8000) {
    const ok = await this.init();
    if (!ok) return null;
    if (this.auth && this.auth.currentUser && this.currentUser) {
      return this.currentUser;
    }
    const timeout = new Promise((resolve) => setTimeout(() => resolve(this.currentUser), timeoutMs));
    return Promise.race([this._authReadyPromise, timeout]);
  }

  async ensureAuth() {
    const ok = await this.init();
    if (!ok || !this.isConfigured || !this.auth || !this.db) {
      throw new Error('Firebase Cloud is not initialized.');
    }
    await this.waitForAuth();
    if (this.auth.currentUser) {
      return this.auth.currentUser.uid;
    }
    // Retry anonymous sign-in once if still null
    try {
      const cred = await this.auth.signInAnonymously();
      if (cred && cred.user) {
        this.currentUser = {
          uid: cred.user.uid,
          isAnonymous: true,
          displayName: localStorage.getItem('lockedin_display_name') || 'Scholar_' + cred.user.uid.slice(-4),
          callSign: localStorage.getItem('lockedin_display_name') || 'Scholar_' + cred.user.uid.slice(-4),
          photoURL: '',
          isVerified: false
        };
        return cred.user.uid;
      }
    } catch (err) {
      console.error('[Firebase] ensureAuth failed:', err);
      throw new Error('Authentication required: click "Sign in" with Google or enable Anonymous Sign-In in Firebase Console.');
    }
    throw new Error('Authentication failed.');
  }

  onAuth(callback) {
    this.authListeners.push(callback);
    if (this.currentUser !== null) callback(this.currentUser);
  }

  async signInAnonymously() {
    const ok = await this.init();
    if (ok && this.isConfigured && this.auth) {
      const cred = await this.auth.signInAnonymously();
      return cred.user;
    }
    return null;
  }

  // Google Sign-In with Strict Privacy (Email never in public docs)
  // Returns user object on success. Throws real Error on failure — never fakes verified state.
  async signInWithGoogle() {
    if (isEmbeddedAndroidWebView()) {
      const err = new Error('Google Sign-In cannot run inside an embedded WebView. Use the native Android app sign-in or open in Chrome. Guest offline mode remains active.');
      err.code = 'auth/embedded-webview-unsupported';
      throw err;
    }
    const ok = await this.init();
    if (!ok || !this.isConfigured || !this.auth || !window.firebase) {
      throw new Error('Firebase is not configured.');
    }
    if (window.firebase.auth.Auth && window.firebase.auth.Auth.Persistence && window.firebase.auth.Auth.Persistence.LOCAL) {
      await this.auth.setPersistence(window.firebase.auth.Auth.Persistence.LOCAL);
    }
    const provider = new window.firebase.auth.GoogleAuthProvider();
    provider.setCustomParameters({ prompt: 'select_account' });

    let cred;
    try {
      cred = await this.auth.signInWithPopup(provider);
    } catch (popupErr) {
      const code = popupErr?.code || '';
      if (code === 'auth/popup-blocked' ||
          code === 'auth/operation-not-supported-in-this-environment') {
        sessionStorage.setItem('lockedin_pending_redirect', '1');
        await this.auth.signInWithRedirect(provider);
        return null; // Page will reload; result handled in initRedirectResult()
      }
      const mapped = new Error(formatFirebaseAuthError(popupErr));
      mapped.code = code;
      throw mapped;
    }

    return this._processGoogleCred(cred);
  }

  // Called once on page load to pick up any pending signInWithRedirect result
  async initRedirectResult() {
    if (!this.isConfigured || !this.auth || !window.firebase) return null;
    try {
      const cred = await this.auth.getRedirectResult();
      sessionStorage.removeItem('lockedin_pending_redirect');
      if (cred && cred.user) {
        return await this._processGoogleCred(cred);
      }
    } catch (err) {
      sessionStorage.removeItem('lockedin_pending_redirect');
      const code = err?.code || 'unknown';
      if (['auth/network-request-failed', 'auth/network-request-timed-out'].includes(code)) {
        this.offlineLocalMode = true;
        return null;
      }
      console.warn('[Firebase] Redirect result error:', code);
      this.lastAuthError = formatFirebaseAuthError(err);
      if (typeof window !== 'undefined' && typeof window.showToast === 'function') {
        window.showToast(`❌ ${this.lastAuthError}`, 5000);
      }
    }
    return null;
  }

  // Shared post-sign-in logic: writes Firestore profile, returns currentUser
  async _processGoogleCred(cred) {
    const user = cred.user;
    const uid = user.uid;
    const savedLocalName = localStorage.getItem('lockedin_display_name');
    const useGoogleName = !savedLocalName || savedLocalName.startsWith('Scholar_') || savedLocalName === 'FocusScholar';
    const callSign = (useGoogleName ? (user.displayName || savedLocalName) : savedLocalName) || `Scholar_${uid.slice(-4)}`;
    const cleanCallSign = String(callSign).trim().slice(0, 50) || 'Scholar';
    const cleanDisplay = String(user.displayName || cleanCallSign).trim().slice(0, 50) || 'FocusScholar';

    if (useGoogleName && user.displayName) {
      localStorage.setItem('lockedin_display_name', cleanCallSign);
    }

    if (this.db) {
      // PRIVACY: email only in private subcollection — NEVER in public doc
      try {
        await this.db.collection('users').doc(uid).collection('private').doc('info').set(sanitizeFirebasePayload({
          email: user.email || null,
          emailVerified: !!user.emailVerified,
          lastLogin: window.firebase.firestore.FieldValue.serverTimestamp()
        }), { merge: true });
      } catch (e) {
        console.warn('[Firebase] Private info sync failed:', e?.code || 'unknown');
      }

      try {
        const userDoc = await this.db.collection('users').doc(uid).get();
        if (!userDoc.exists) {
          await this.db.collection('users').doc(uid).set(sanitizeFirebasePayload({
            uid,
            displayName: cleanDisplay,
            callSign: cleanCallSign,
            photoURL: (user.photoURL || '').slice(0, 500),
            subjectGoal: (localStorage.getItem('lockedin_subject_goal') || 'Deep Focus').slice(0, 100),
            isVerified: !!user.emailVerified,
            totalPoints: 150,
            cleanStudyMinutes: 0,
            shameCount: 0,
            topTrigger: 'None',
            level: 1,
            xp: 0,
            coins: 50,
            dailyStreak: 1,
            lastStudyDate: new Date().toISOString().slice(0, 10),
            unlockedBadges: ['pioneer'],
            createdAt: window.firebase.firestore.FieldValue.serverTimestamp(),
            updatedAt: window.firebase.firestore.FieldValue.serverTimestamp(),
            isAnonymous: false
          }));
        } else {
          await this.db.collection('users').doc(uid).update(sanitizeFirebasePayload({
            isVerified: !!user.emailVerified,
            isAnonymous: false,
            displayName: cleanDisplay,
            photoURL: (user.photoURL || '').slice(0, 500),
            updatedAt: window.firebase.firestore.FieldValue.serverTimestamp()
          }));
        }
      } catch (e) {
        console.warn('[Firebase] Public profile sync failed:', e?.code || 'unknown');
      }
    }

    this.currentUser = {
      uid,
      isAnonymous: false,
      displayName: cleanDisplay,
      callSign: cleanCallSign,
      photoURL: user.photoURL || '',
      isVerified: !!user.emailVerified
    };
    this.authListeners.forEach(cb => cb(this.currentUser));
    return this.currentUser;
  }

  async signOut() {
    await this.init();
    if (this.isConfigured && this.auth) {
      await this.auth.signOut();
    }
    this.currentUser = null;
    this.authListeners.forEach(cb => cb(null));
  }

  // User Profile
  async updateUserProfile(profile) {
    if (!(await this.init()) || !this.isConfigured || !this.db || !this.auth || !this.auth.currentUser) return null;
    const uid = this.auth.currentUser.uid;
    const isGoogleVerified = !this.auth.currentUser.isAnonymous;
    const displayName = String(profile.displayName || this.currentUser?.displayName || 'Scholar').trim().slice(0, 50) || 'Scholar';
    const callSign = String(profile.callSign || displayName).trim().slice(0, 50) || 'Scholar';
    const subjectGoal = String(profile.subjectGoal || 'Deep Focus').trim().slice(0, 100);

    const fields = {
      uid,
      displayName,
      callSign,
      subjectGoal,
      totalPoints: Math.max(0, Math.min(10000000, Number(profile.totalPoints ?? 150) || 0)),
      cleanStudyMinutes: Math.max(0, Math.min(1000000, Number(profile.cleanStudyMinutes || 0))),
      shameCount: Math.max(0, Math.min(100000, Number(profile.shameCount || 0))),
      topTrigger: String(profile.topTrigger || 'None').slice(0, 100),
      level: Math.max(0, Math.min(10000, Number(profile.level || 1))),
      xp: Math.max(0, Math.min(100000000, Number(profile.xp || 0))),
      coins: Math.max(0, Math.min(10000000, Number(profile.coins ?? 50))),
      dailyStreak: Math.max(0, Math.min(10000, Number(profile.dailyStreak || 1))),
      dailyMinutes: Math.max(0, Math.min(1000000, Number(profile.dailyMinutes || 0))),
      dailyPoints: Math.max(0, Math.min(10000000, Number(profile.dailyPoints || 0))),
      dailyDateKey: String(profile.dailyDateKey || new Date().toISOString().slice(0, 10)).slice(0, 20),
      weeklyMinutes: Math.max(0, Math.min(1000000, Number(profile.weeklyMinutes || 0))),
      weeklyPoints: Math.max(0, Math.min(10000000, Number(profile.weeklyPoints || 0))),
      weeklyKey: String(profile.weeklyKey || '').slice(0, 20),
      phoneDownMinutes: Math.max(0, Math.min(1000000, Number(profile.phoneDownMinutes || 0))),
      phoneDownPoints: Math.max(0, Math.min(10000000, Number(profile.phoneDownPoints || 0))),
      lastStudyDate: String(profile.lastStudyDate || new Date().toISOString().slice(0, 10)).slice(0, 50),
      unlockedBadges: Array.isArray(profile.unlockedBadges) ? profile.unlockedBadges.slice(0, 100) : ['pioneer'],
      unlockedThemes: Array.isArray(profile.unlockedThemes) ? profile.unlockedThemes.slice(0, 30) : ['obsidian', 'paper'],
      equippedTheme: String(profile.equippedTheme || 'obsidian').slice(0, 40),
      unlockedPets: Array.isArray(profile.unlockedPets) ? profile.unlockedPets.slice(0, 30) : ['cat'],
      equippedPet: String(profile.equippedPet || profile.activePet || 'cat').slice(0, 40),
      isVerified: isGoogleVerified,
      isAnonymous: this.auth.currentUser.isAnonymous,
      updatedAt: window.firebase.firestore.FieldValue.serverTimestamp()
    };

    localStorage.setItem('lockedin_profile_' + uid, JSON.stringify(fields));
    localStorage.setItem('lockedin_display_name', callSign);
    localStorage.setItem('lockedin_subject_goal', subjectGoal);

    try {
      const userRef = this.db.collection('users').doc(uid);
      await userRef.set(sanitizeFirebasePayload({
        ...fields,
        photoURL: (this.auth.currentUser.photoURL || '').slice(0, 500)
      }), { merge: true });
    } catch (err) {
      console.warn('[Firebase] Cloud profile update failed:', err);
    }
    return fields;
  }

  async getUserProfile(uid) {
    if (!uid) return null;
    if ((await this.init()) && this.isConfigured && this.db) {
      try {
        const doc = await this.db.collection('users').doc(uid).get();
        if (doc.exists) return doc.data();
      } catch (err) {
        console.warn('[Firebase] Cloud profile get failed:', err);
      }
    }
    const local = localStorage.getItem('lockedin_profile_' + uid);
    return local ? JSON.parse(local) : null;
  }

  // =========================================================
  // ROOM CREATION & LIVE LOBBY REFRESH
  // =========================================================

  async hashPasscode(passcode) {
    const text = String(passcode || '');
    if (!text) return '';
    try {
      const digest = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(text));
      return Array.from(new Uint8Array(digest)).map((b) => b.toString(16).padStart(2, '0')).join('');
    } catch (e) {
      // Fallback for non-secure contexts; still avoids storing the raw passcode.
      let hash = 0;
      for (let i = 0; i < text.length; i += 1) hash = ((hash << 5) - hash + text.charCodeAt(i)) | 0;
      return `f${Math.abs(hash).toString(16)}`;
    }
  }

  /** Resolve a normalized code to the real room document id (alias-aware). */
  resolveRoomDocId(roomId) {
    const cleanRoom = normalizeRoomCode(roomId, '');
    if (!cleanRoom) return '';
    return this._roomAliases.get(cleanRoom) || cleanRoom;
  }

  /**
   * v1.6.1.11: look a room up by its direct document id first, then by the
   * stored `roomCode` / `roomId` fields, then with a case/whitespace-insensitive
   * scan. This keeps typed codes and invite links working even when the room
   * was created with different casing or a legacy document id.
   */
  async _findRoomSnapshot(roomId) {
    const cleanRoom = normalizeRoomCode(roomId, '');
    if (!cleanRoom) return null;
    const roomsRef = this.db.collection('rooms');
    const knownRoomId = this.resolveRoomDocId(cleanRoom);
    const direct = await roomsRef.doc(knownRoomId).get();
    if (direct.exists) return direct;
    if (knownRoomId !== cleanRoom) this._roomAliases.delete(cleanRoom);

    for (const field of ['roomCode', 'roomId']) {
      try {
        const snap = await roomsRef.where(field, '==', cleanRoom).limit(1).get();
        if (!snap.empty) {
          const found = snap.docs[0];
          if (found.id !== cleanRoom) this._roomAliases.set(cleanRoom, found.id);
          return found;
        }
      } catch (e) {
        console.warn(`[Firebase] Room lookup by ${field} unavailable:`, e?.code || e?.message || e);
      }
    }

    try {
      const all = await roomsRef.limit(500).get();
      const rooms = all.docs.map((doc) => ({ id: doc.id, __snap: doc, ...(doc.data() || {}) }));
      const match = findMatchingRoomByCode(rooms, cleanRoom);
      if (match?.__snap) {
        if (match.id !== cleanRoom) this._roomAliases.set(cleanRoom, match.id);
        return match.__snap;
      }
    } catch (e) {
      console.warn('[Firebase] Case-insensitive room lookup unavailable:', e?.code || e?.message || e);
    }
    return direct;
  }

  async getRoomInfo(roomId) {
    if (!roomId) return { exists: false, roomId: '', isPrivate: false, visibility: 'public', hasPasscodeHash: false };
    await this.ensureAuth();
    const cleanRoom = normalizeRoomCode(roomId, '');
    if (!cleanRoom) return { exists: false, roomId: '', isPrivate: false, visibility: 'public', hasPasscodeHash: false };
    try {
      const snap = await this._findRoomSnapshot(cleanRoom);
      roomHealth.recordSuccess('room-sync');
      if (!snap || !snap.exists) return { exists: false, roomId: '', isPrivate: false, visibility: 'public', hasPasscodeHash: false };
      const data = snap.data() || {};
      const visibility = (data.visibility === 'private' || data.isPrivate) ? 'private' : 'public';
      return {
        exists: true,
        roomId: snap.id,
        isPrivate: visibility === 'private',
        visibility,
        hasPasscodeHash: !!data.passcodeHash
      };
    } catch (e) {
      roomHealth.recordError('room-sync', e);
      throw e;
    }
  }

  async roomExists(roomId) {
    const info = await this.getRoomInfo(roomId);
    return info.exists;
  }

  async verifyRoomPasscode(roomId, passcode) {
    if (!passcode) return false;
    await this.ensureAuth();
    const cleanRoom = normalizeRoomCode(roomId, '');
    if (!cleanRoom) return false;
    const snap = await this._findRoomSnapshot(cleanRoom);
    if (!snap || !snap.exists) return false;
    const data = snap.data() || {};
    if (!data.isPrivate) return true;
    if (!data.passcodeHash) return true; // legacy rooms without a hash stay accessible
    const hash = await this.hashPasscode(passcode);
    return hash === data.passcodeHash;
  }

  async createRoom(roomData) {
    // The create flow already resolves Auth under its 4s deadline. Reuse that uid
    // instead of starting a second Auth wait before the first Firestore write.
    const hostUid = roomData?.authUid || await this.ensureAuth();
    if (!hostUid || (this.auth?.currentUser?.uid && hostUid !== this.auth.currentUser.uid)) {
      throw new Error('Authentication changed before the room could be created.');
    }
    const roomId = normalizeRoomCode(roomData?.roomId, '');
    if (!roomId) {
      throw new Error('Please enter a valid room code.');
    }
    const title = String(roomData.title || roomId).trim().slice(0, 100) || roomId;
    const sector = String(roomData.sector || 'stem').trim().slice(0, 50) || 'stem';
    const durationSec = Math.max(60, Math.min(86400, (Number(roomData.focusMinutes) || 25) * 60));
    const visibility = (roomData?.visibility === 'private' || roomData?.isPrivate) ? 'private' : 'public';
    const isPrivate = visibility === 'private';
    const trackChoices = ['JEE 2027', 'NEET', 'Boards', 'Coding', 'General'];
    const requestedTrack = String(roomData?.trackTag || sector).trim();
    const trackTag = trackChoices.includes(requestedTrack) ? requestedTrack : 'General';
    const passcodeHash = (isPrivate && roomData?.passcode) ? await this.hashPasscode(roomData.passcode) : '';

    const timerState = {
      mode: 'POMODORO',
      duration: durationSec,
      startedAt: window.firebase.firestore.FieldValue.serverTimestamp(),
      isPaused: false
    };

    const roomRef = this.db.collection('rooms').doc(roomId);
    const existing = await roomRef.get();

    if (!existing.exists) {
      const payload = {
        roomId,
        title,
        name: title,
        sector,
        hostUid,
        hostId: hostUid,
        activeCount: 1,
        participantCount: 1,
        timerState,
        visibility,
        isPrivate,
        isPublic: !isPrivate,
        trackTag,
        maxParticipants: 8,
        passcodeHash,
        createdAt: window.firebase.firestore.FieldValue.serverTimestamp(),
        lastPing: window.firebase.firestore.FieldValue.serverTimestamp(),
        updatedAt: window.firebase.firestore.FieldValue.serverTimestamp()
      };
      await roomRef.set(sanitizeFirebasePayload(payload));
      this.knownRooms.add(roomId);
      console.log('[Firebase] Room created in Firestore:', roomId);
      return payload;
    } else {
      const prevCount = existing.data()?.activeCount || 0;
      const updatePayload = {
        title,
        name: title,
        sector,
        timerState,
        activeCount: Math.min(MAX_ROOM_CAPACITY, Math.max(1, prevCount)),
        participantCount: Math.min(MAX_ROOM_CAPACITY, Math.max(1, prevCount)),
        visibility,
        isPrivate,
        isPublic: !isPrivate,
        trackTag,
        maxParticipants: 8,
        passcodeHash,
        lastPing: window.firebase.firestore.FieldValue.serverTimestamp(),
        updatedAt: window.firebase.firestore.FieldValue.serverTimestamp()
      };
      await roomRef.update(sanitizeFirebasePayload(updatePayload));
      this.knownRooms.add(roomId);
      console.log('[Firebase] Existing room refreshed in Firestore:', roomId);
      return { roomId, ...updatePayload };
    }
  }

  // Heartbeat ping room every 15s while active; only auto-creates for MAIN-STUDY-HALL or explicit host
  async pingRoom(roomId, activeCount = 1, allowCreate = false) {
    if (!roomId) return false;
    const cleanRoom = this.resolveRoomDocId(roomId);
    if (!cleanRoom) return false;

    try {
      const uid = await this.ensureAuth();
      const clampedCount = Math.min(MAX_ROOM_CAPACITY, Math.max(0, Number(activeCount) || 0));
      const roomRef = this.db.collection('rooms').doc(cleanRoom);

      if (!this.knownRooms.has(cleanRoom)) {
        const snap = await roomRef.get();
        if (!snap.exists) {
          if (!allowCreate) {
            this.knownRooms.delete(cleanRoom);
            return false;
          }
          const defaultTitle = cleanRoom === 'MAIN-STUDY-HALL'
            ? 'Main Study Hall (24/7 Community)'
            : `Study Lounge (${cleanRoom})`;
          await roomRef.set(sanitizeFirebasePayload({
            roomId: cleanRoom,
            title: defaultTitle,
            name: defaultTitle,
            sector: cleanRoom === 'MAIN-STUDY-HALL' ? 'all' : 'stem',
            hostUid: uid,
            hostId: uid,
            activeCount: Math.max(1, clampedCount),
            participantCount: Math.max(1, clampedCount),
            timerState: {
              mode: 'POMODORO',
              duration: 1500,
              startedAt: window.firebase.firestore.FieldValue.serverTimestamp(),
              isPaused: false
            },
            createdAt: window.firebase.firestore.FieldValue.serverTimestamp(),
            lastPing: window.firebase.firestore.FieldValue.serverTimestamp(),
            updatedAt: window.firebase.firestore.FieldValue.serverTimestamp()
          }));
          this.knownRooms.add(cleanRoom);
          return;
        }
        this.knownRooms.add(cleanRoom);
      }

      await roomRef.update(sanitizeFirebasePayload({
        lastPing: window.firebase.firestore.FieldValue.serverTimestamp(),
        updatedAt: window.firebase.firestore.FieldValue.serverTimestamp(),
        activeCount: clampedCount,
        participantCount: clampedCount
      }));
      roomHealth.recordSuccess('room-sync');
      return true;
    } catch (e) {
      if (e && e.code === 'not-found') {
        this.knownRooms.delete(cleanRoom);
      }
      roomHealth.recordError('room-sync', e);
      console.warn('[Firebase] pingRoom error:', e);
      return false;
    }
  }

  _filterActiveRooms(snapshot) {
    const rooms = [];
    const now = Date.now();
    snapshot.forEach(doc => {
      const data = doc.data();
      const rId = data.roomId || doc.id;
      const isPrivate = data.isPrivate === true || data.visibility === 'private' || data.isPublic === false;
      if (isPrivate) return;
      const lastPingMs = data.lastPing?.toMillis
        ? data.lastPing.toMillis()
        : (data.updatedAt?.toMillis ? data.updatedAt.toMillis() : now);
      const count = data.activeCount !== undefined ? data.activeCount : 1;
      const isFresh = Math.abs(now - lastPingMs) <= 120000; // 120s (2-min) heartbeat timeout
      if (rId === 'MAIN-STUDY-HALL' || (isFresh && count > 0)) {
        rooms.push({ ...data, roomId: rId, id: rId, _lastPingMs: lastPingMs });
      } else if (rId !== 'MAIN-STUDY-HALL' && doc.ref) {
        // Best-effort auto-cleanup of closed/timed-out user-created rooms (>120s)
        doc.ref.delete().catch(() => {});
      }
    });
    rooms.sort((a, b) => {
      if (a.roomId === 'MAIN-STUDY-HALL') return -1;
      if (b.roomId === 'MAIN-STUDY-HALL') return 1;
      return (b._lastPingMs || 0) - (a._lastPingMs || 0);
    });
    return rooms;
  }

  // Listen to active rooms — automatically waits for Firebase Auth before subscribing,
  // and re-subscribes if user signs in later.
  listenToActiveRooms(callback) {
    let innerUnsub = null;
    let cancelled = false;

    const attach = () => {
      if (cancelled || innerUnsub || !this.isConfigured || !this.db || !this.auth?.currentUser) return;
      try {
        innerUnsub = this.db.collection('rooms').onSnapshot((snapshot) => {
          roomHealth.recordSuccess('room-sync');
          callback(this._filterActiveRooms(snapshot));
        }, (err) => {
          roomHealth.recordError('room-sync', err);
          console.warn('[Firebase] listenToActiveRooms error:', err);
          innerUnsub = null;
        });
      } catch (err) {
        roomHealth.recordError('room-sync', err);
        console.warn('[Firebase] listenToActiveRooms attach failed:', err);
      }
    };

    this.waitForAuth().then(() => attach()).catch((err) => roomHealth.recordError('room-sync', err));
    this.onAuth((user) => {
      if (user) attach();
    });

    return () => {
      cancelled = true;
      if (innerUnsub) {
        innerUnsub();
        innerUnsub = null;
      }
    };
  }

  // 4.2.3: native background presence (connected / studying on YouTube).
  listenToNativePresence(roomId, callback) {
    if (!roomId || !this.isConfigured || !this.db) return () => {};
    const cleanRoom = this.resolveRoomDocId(roomId);
    if (!cleanRoom) return () => {};
    let innerUnsub = null;
    let cancelled = false;
    const attach = () => {
      if (cancelled || innerUnsub || !this.auth?.currentUser) return;
      try {
      innerUnsub = this.db.collection('native_presence')
        .where('roomId', '==', cleanRoom)
        .onSnapshot((snapshot) => {
          const items = [];
          snapshot.forEach((doc) => items.push({ id: doc.id, ...doc.data() }));
          callback(items);
        }, (err) => {
          roomHealth.recordError('room-sync', err);
          console.warn('[Firebase] listenToNativePresence error:', err);
        });
      } catch (err) {
        roomHealth.recordError('room-sync', err);
        console.warn('[Firebase] listenToNativePresence attach failed:', err);
      }
    };
    this.waitForAuth().then(() => attach()).catch((err) => roomHealth.recordError('room-sync', err));
    this.onAuth((user) => { if (user) attach(); });
    return () => { cancelled = true; if (innerUnsub) innerUnsub(); innerUnsub = null; };
  }

  async clearOwnNativePresence() {
    if (!(await this.init()) || !this.isConfigured || !this.db || !this.auth?.currentUser) return;
    try {
      await this.db.collection('native_presence').doc(this.auth.currentUser.uid).delete();
    } catch (e) {}
  }

  // Instant get() fetch for manual refresh button
  async getActiveRoomsOnce() {
    await this.ensureAuth();
    const snap = await this.db.collection('rooms').get();
    return this._filterActiveRooms(snap);
  }

  // Synchronized Room Pomodoro: write timerEndAt, timerMode, isRunning to rooms/{roomId}
  async updateRoomTimer(roomId, timerState) {
    if (!roomId || !(await this.init()) || !this.isConfigured || !this.db || !this.auth?.currentUser) return;
    const cleanRoom = this.resolveRoomDocId(roomId);
    if (!cleanRoom) return;
    try {
      await this.db.collection('rooms').doc(cleanRoom).update(sanitizeFirebasePayload({
        timerEndAt: timerState.timerEndAt || null,
        timerMode: String(timerState.timerMode || 'FOCUS'),
        isRunning: !!timerState.isRunning,
        secondsLeft: Number(timerState.secondsLeft || 0),
        updatedAt: window.firebase.firestore.FieldValue.serverTimestamp()
      }));
    } catch (e) {
      console.warn('[Firebase] updateRoomTimer error:', e);
    }
  }

  listenToRoom(roomId, callback, onError = () => {}) {
    if (!roomId) return () => {};
    const cleanRoom = this.resolveRoomDocId(roomId);
    if (!cleanRoom) return () => {};
    let innerUnsub = null;
    let cancelled = false;

    const attach = () => {
      if (cancelled || innerUnsub || !this.isConfigured || !this.db || !this.auth?.currentUser) return;
      try {
        innerUnsub = this.db.collection('rooms').doc(cleanRoom).onSnapshot((doc) => {
          if (doc.exists) callback(doc.data());
        }, (err) => {
          console.warn('[Firebase] listenToRoom error:', err);
          onError(err);
        });
      } catch (err) { onError(err); }
    };

    this.waitForAuth().then(() => attach()).catch(onError);
    return () => {
      cancelled = true;
      if (innerUnsub) {
        innerUnsub();
        innerUnsub = null;
      }
    };
  }

  // =========================================================
  // PEER-PAIR SIGNALING & PRESENCE ARCHITECTURE
  // =========================================================

  async setParticipantPresence(roomId, peerId, data) {
    if (!roomId || !peerId) return;
    const cleanRoom = this.resolveRoomDocId(roomId);
    const uid = await this.ensureAuth();
    const callSign = String(data.callSign || data.displayName || 'Scholar').trim().slice(0, 50) || 'Scholar';
    const isGoogleVerified = !!(this.auth.currentUser && !this.auth.currentUser.isAnonymous);

    const payload = {
      peerId: String(peerId).slice(0, 100),
      callSign,
      displayName: callSign,
      cameraMode: String(data.cameraMode || 'dual').slice(0, 50),
      isVerified: isGoogleVerified,
      userId: uid,
      status: 'LOCKED_IN',
      isHandRaised: false,
      timerRemaining: 1500,
      joinedAt: window.firebase.firestore.FieldValue.serverTimestamp(),
      lastSeen: window.firebase.firestore.FieldValue.serverTimestamp(),
      lastHeartbeat: window.firebase.firestore.FieldValue.serverTimestamp(),
      profileSummary: sanitizeProfileSummary(data.profileSummary || readLocalProfileSummary())
    };

    try {
      await this.db.collection('rooms').doc(cleanRoom).collection('participants').doc(peerId).set(sanitizeFirebasePayload(payload));
      await this.db.collection('rooms').doc(cleanRoom).collection('members').doc(uid).set(sanitizeFirebasePayload({
        userId: uid,
        peerId: String(peerId).slice(0, 100),
        updatedAt: window.firebase.firestore.FieldValue.serverTimestamp()
      }), { merge: true });
      roomHealth.recordSuccess('participant-write');
    } catch (e) {
      roomHealth.recordError('participant-write', e);
      throw e;
    }
  }

  async updateParticipantHeartbeat(roomId, peerId) {
    if (!roomId || !peerId || !(await this.init()) || !this.isConfigured || !this.db || !this.auth?.currentUser) return;
    const cleanRoom = this.resolveRoomDocId(roomId);
    if (!cleanRoom) return;
    try {
      await this.db.collection('rooms').doc(cleanRoom).collection('participants').doc(peerId).update(sanitizeFirebasePayload({
        lastSeen: window.firebase.firestore.FieldValue.serverTimestamp(),
        lastHeartbeat: window.firebase.firestore.FieldValue.serverTimestamp()
      }));
      const uid = this.auth.currentUser.uid;
      await this.db.collection('rooms').doc(cleanRoom).collection('members').doc(uid).set(sanitizeFirebasePayload({
        userId: uid,
        peerId: String(peerId).slice(0, 100),
        updatedAt: window.firebase.firestore.FieldValue.serverTimestamp()
      }), { merge: true });
      roomHealth.recordSuccess('participant-write');
      return true;
    } catch (e) {
      roomHealth.recordError('participant-write', e);
      console.warn('[Firebase] participant heartbeat error:', e);
      return false;
    }
  }

  async updateParticipantNowPlaying(roomId, peerId, nowPlaying) {
    if (!roomId || !peerId || !(await this.init()) || !this.isConfigured || !this.db || !this.auth?.currentUser) return;
    const cleanRoom = this.resolveRoomDocId(roomId);
    if (!cleanRoom) return;
    try {
      await this.db.collection('rooms').doc(cleanRoom).collection('participants').doc(peerId).update(sanitizeFirebasePayload({
        nowPlaying: nowPlaying ? String(nowPlaying).slice(0, 80) : ''
      }));
      roomHealth.recordSuccess('participant-write');
    } catch (e) {
      roomHealth.recordError('participant-write', e);
      console.warn('[Firebase] updateParticipantNowPlaying error:', e);
    }
  }

  async updateParticipantProfile(roomId, peerId, profileSummary) {
    if (!roomId || !peerId || !(await this.init()) || !this.isConfigured || !this.db || !this.auth?.currentUser) return;
    const cleanRoom = this.resolveRoomDocId(roomId);
    if (!cleanRoom) return;
    const summary = sanitizeProfileSummary(
      profileSummary && typeof profileSummary === 'object'
        ? profileSummary
        : readLocalProfileSummary()
    );
    try {
      await this.db.collection('rooms').doc(cleanRoom).collection('participants').doc(peerId).update(sanitizeFirebasePayload({
        profileSummary: summary,
        lastSeen: window.firebase.firestore.FieldValue.serverTimestamp(),
        lastHeartbeat: window.firebase.firestore.FieldValue.serverTimestamp()
      }));
      roomHealth.recordSuccess('participant-write');
    } catch (e) {
      roomHealth.recordError('participant-write', e);
      console.warn('[Firebase] updateParticipantProfile error:', e);
    }
  }

  // Real-Time Room Chat: rooms/{roomId}/messages (last 50, 200 char max)
  async sendRoomMessage(roomId, text, senderName) {
    if (!roomId || !text) return;
    const cleanRoom = this.resolveRoomDocId(roomId);
    const cleanText = String(text).trim().slice(0, 200);
    if (!cleanText) return;
    const uid = await this.ensureAuth();
    const author = String(senderName || this.currentUser?.callSign || 'Scholar').trim().slice(0, 40);
    await this.db.collection('rooms').doc(cleanRoom).collection('messages').add(sanitizeFirebasePayload({
      uid,
      senderName: author,
      text: cleanText,
      createdAt: window.firebase.firestore.FieldValue.serverTimestamp(),
      clientTs: Date.now()
    }));
  }

  listenToRoomMessages(roomId, callback) {
    if (!roomId) return () => {};
    const cleanRoom = this.resolveRoomDocId(roomId);
    let innerUnsub = null;
    let cancelled = false;

    const attach = () => {
      if (cancelled || innerUnsub || !this.isConfigured || !this.db || !this.auth?.currentUser) return;
      innerUnsub = this.db.collection('rooms').doc(cleanRoom).collection('messages')
        .orderBy('createdAt', 'desc')
        .limit(50)
        .onSnapshot((snapshot) => {
          const msgs = [];
          snapshot.forEach(doc => msgs.push({ id: doc.id, ...doc.data() }));
          msgs.reverse();
          callback(msgs);
        }, (err) => {
          console.warn('[Firebase] listenToRoomMessages error:', err);
        });
    };

    this.waitForAuth().then(() => attach());
    return () => {
      cancelled = true;
      if (innerUnsub) {
        innerUnsub();
        innerUnsub = null;
      }
    };
  }

  async removeParticipantPresence(roomId, peerId, checkDeleteRoom = false) {
    if (!roomId || !peerId || !(await this.init()) || !this.isConfigured || !this.db) return;
    const cleanRoom = this.resolveRoomDocId(roomId);
    try {
      const roomRef = this.db.collection('rooms').doc(cleanRoom);
      await roomRef.collection('participants').doc(peerId).delete();
      const uid = this.auth?.currentUser?.uid;
      if (uid) {
        const remainingForUser = await roomRef.collection('participants').where('userId', '==', uid).limit(1).get();
        if (remainingForUser.empty) {
          await roomRef.collection('members').doc(uid).delete();
        } else {
          const remainingPeer = remainingForUser.docs[0];
          await roomRef.collection('members').doc(uid).set(sanitizeFirebasePayload({
            userId: uid,
            peerId: String(remainingPeer.data().peerId || remainingPeer.id).slice(0, 100),
            updatedAt: window.firebase.firestore.FieldValue.serverTimestamp()
          }), { merge: true });
        }
      }
      if (checkDeleteRoom && cleanRoom !== 'MAIN-STUDY-HALL') {
        const remaining = await roomRef.collection('participants').get();
        const docs = remaining.docs.map(d => ({ id: d.id, data: d.data(), ref: d.ref }));
        const { active } = partitionParticipantsByHeartbeat(docs, Date.now(), 120000);
        if (active.length === 0) {
          await roomRef.delete().catch(async () => {
            await roomRef.update(sanitizeFirebasePayload({ activeCount: 0, participantCount: 0 })).catch(() => {});
          });
        }
      }
    } catch (e) {
      console.warn('[Firebase] removeParticipantPresence error:', e);
    }
  }

  listenToParticipants(roomId, callback, onError = () => {}) {
    if (!roomId) return () => {};
    const cleanRoom = this.resolveRoomDocId(roomId);
    let innerUnsub = null;
    let cancelled = false;

    const attach = () => {
      if (cancelled || innerUnsub || !this.isConfigured || !this.db || !this.auth?.currentUser) return;
      try {
      innerUnsub = this.db.collection('rooms').doc(cleanRoom).collection('participants').onSnapshot((snapshot) => {
        const docs = [];
        snapshot.forEach(doc => docs.push({ id: doc.id, data: doc.data(), ref: doc.ref }));
        const { active, stale } = partitionParticipantsByHeartbeat(docs, Date.now(), 120000);
        if (stale.length > 0) {
          roomHealth.recordStalePurged(stale.length);
          stale.forEach((entry) => {
            if (entry.ref) entry.ref.delete().catch(() => {});
          });
        }
        roomHealth.recordSuccess('room-sync');
        callback(active.map(e => e.data));
      }, (err) => {
        roomHealth.recordError('room-sync', err);
        console.warn('[Firebase] listenToParticipants error:', err);
        onError(err);
      });
      } catch (err) { onError(err); }
    };

    this.waitForAuth().then(() => attach()).catch(onError);

    return () => {
      cancelled = true;
      if (innerUnsub) {
        innerUnsub();
        innerUnsub = null;
      }
    };
  }

  // Peer-Pair Connections: rooms/{roomId}/connections/{smallerId}_{largerId}
  async writeConnectionOffer(roomId, connectionId, offerData) {
    const cleanRoom = this.resolveRoomDocId(roomId);
    await this.ensureAuth();
    const docRef = this.db.collection('rooms').doc(cleanRoom).collection('connections').doc(connectionId);
    // Delete any stale connection doc from a prior session so createdAt & answer start fresh (avoids firestore.rules immutable createdAt rejection)
    try {
      await docRef.delete();
    } catch (e) {}
    try {
      await docRef.set(sanitizeFirebasePayload({
        ...offerData,
        createdAt: window.firebase.firestore.FieldValue.serverTimestamp()
      }));
      roomHealth.recordSuccess('peer-connection');
    } catch (e) {
      roomHealth.recordError('peer-connection', e);
      throw e;
    }
  }

  async writeConnectionAnswer(roomId, connectionId, answerData) {
    const cleanRoom = this.resolveRoomDocId(roomId);
    await this.ensureAuth();
    try {
      await this.db.collection('rooms').doc(cleanRoom).collection('connections').doc(connectionId).update(sanitizeFirebasePayload({
        ...answerData,
        answeredAt: window.firebase.firestore.FieldValue.serverTimestamp()
      }));
      roomHealth.recordSuccess('peer-connection');
    } catch (e) {
      roomHealth.recordError('peer-connection', e);
      throw e;
    }
  }

  listenToConnection(roomId, connectionId, callback) {
    if (!roomId || !connectionId) return () => {};
    const cleanRoom = this.resolveRoomDocId(roomId);
    let innerUnsub = null;
    let cancelled = false;

    this.waitForAuth().then(() => {
      if (cancelled || innerUnsub || !this.isConfigured || !this.db) return;
      innerUnsub = this.db.collection('rooms').doc(cleanRoom).collection('connections').doc(connectionId).onSnapshot((doc) => {
        if (doc.exists) callback(doc.data());
      }, (err) => {
        roomHealth.recordError('peer-connection', err);
        console.warn('[Firebase] listenToConnection error:', err);
      });
    });

    return () => {
      cancelled = true;
      if (innerUnsub) {
        innerUnsub();
        innerUnsub = null;
      }
    };
  }

  async addIceCandidate(roomId, connectionId, type, candidate) {
    if (!roomId || !connectionId || !candidate || !(await this.init()) || !this.isConfigured || !this.db) return;
    const cleanRoom = this.resolveRoomDocId(roomId);
    const candJson = candidate.toJSON ? candidate.toJSON() : JSON.parse(JSON.stringify(candidate));

    try {
      const sub = (type === 'caller') ? 'callerCandidates' : 'calleeCandidates';
      await this.db.collection('rooms').doc(cleanRoom).collection('connections').doc(connectionId)
        .collection(sub).add(sanitizeFirebasePayload({
          candidate: candJson,
          createdAt: window.firebase.firestore.FieldValue.serverTimestamp()
        }));
    } catch (e) {
      console.warn('[Firebase] addIceCandidate error:', e);
    }
  }

  listenToIceCandidates(roomId, connectionId, type, callback) {
    if (!roomId || !connectionId) return () => {};
    const cleanRoom = this.resolveRoomDocId(roomId);
    const sub = (type === 'caller') ? 'callerCandidates' : 'calleeCandidates';
    let innerUnsub = null;
    let cancelled = false;

    this.waitForAuth().then(() => {
      if (cancelled || innerUnsub || !this.isConfigured || !this.db) return;
      innerUnsub = this.db.collection('rooms').doc(cleanRoom).collection('connections').doc(connectionId)
        .collection(sub).onSnapshot((snapshot) => {
          snapshot.docChanges().forEach((change) => {
            if (change.type === 'added') {
              const data = change.doc.data();
              if (data && data.candidate) callback(data.candidate);
            }
          });
        }, (err) => {
          console.warn('[Firebase] listenToIceCandidates error:', err);
        });
    });

    return () => {
      cancelled = true;
      if (innerUnsub) {
        innerUnsub();
        innerUnsub = null;
      }
    };
  }

  async cleanupConnection(roomId, connectionId) {
    if (!roomId || !connectionId || !(await this.init()) || !this.isConfigured || !this.db) return;
    const cleanRoom = this.resolveRoomDocId(roomId);
    try {
      const connectionRef = this.db.collection('rooms').doc(cleanRoom).collection('connections').doc(connectionId);
      for (const candidatesName of ['callerCandidates', 'calleeCandidates']) {
        const candidates = await connectionRef.collection(candidatesName).get();
        for (let offset = 0; offset < candidates.docs.length; offset += 450) {
          const batch = this.db.batch();
          candidates.docs.slice(offset, offset + 450).forEach((candidateDoc) => batch.delete(candidateDoc.ref));
          await batch.commit();
        }
      }
      await connectionRef.delete();
    } catch (e) {
      console.warn('[Firebase] cleanupConnection could not remove every signal document:', e);
    }
  }

  getChannel(name) {
    if (!this.broadcastChannels.has(name)) {
      if (typeof BroadcastChannel !== 'undefined') {
        this.broadcastChannels.set(name, new BroadcastChannel('lockedin_' + name));
      } else {
        this.broadcastChannels.set(name, {
          postMessage: () => {},
          addEventListener: () => {},
          removeEventListener: () => {},
          close: () => {}
        });
      }
    }
    return this.broadcastChannels.get(name);
  }

  // Event Broadcasting (Triggers, Peer Callouts, Shame, Timer sync)
  async broadcastEvent(roomId, event) {
    if (!roomId || !event || !(await this.init()) || !this.isConfigured || !this.db) return;
    const cleanRoom = this.resolveRoomDocId(roomId);
    try {
      const uid = await this.ensureAuth();
      const { type, senderName, message, targetUserId, ...rest } = event;
      await this.db.collection('rooms').doc(cleanRoom).collection('events').add(sanitizeFirebasePayload({
        type: String(type || 'EVENT').slice(0, 50),
        senderId: uid,
        senderName: String(senderName || localStorage.getItem('lockedin_display_name') || 'Scholar').trim().slice(0, 50) || 'Scholar',
        message: message ? String(message).slice(0, 500) : '',
        payload: rest,
        ...(targetUserId ? { targetUserId: String(targetUserId).slice(0, 128) } : {}),
        timestamp: window.firebase.firestore.FieldValue.serverTimestamp()
      }));
    } catch (err) {
      console.warn('[Firebase] Broadcast event cloud fail:', err);
    }
  }

  listenToRoomEvents(roomId, onEvent, onError = () => {}) {
    if (!roomId) return () => {};
    const cleanRoom = this.resolveRoomDocId(roomId);
    let innerUnsub = null;
    let cancelled = false;
    let initialLoad = true;

    const attach = () => {
      if (cancelled || innerUnsub || !this.isConfigured || !this.db || !this.auth?.currentUser) return;
      try {
      innerUnsub = this.db.collection('rooms').doc(cleanRoom)
        .collection('events')
        .orderBy('timestamp', 'desc')
        .limit(20)
        .onSnapshot((snapshot) => {
          if (initialLoad) {
            initialLoad = false;
            return;
          }
          snapshot.docChanges().forEach(change => {
            if (change.type === 'added') {
              onEvent(change.doc.data());
            }
          });
        }, (err) => {
          console.warn('[Firebase] Event stream listener error:', err);
          onError(err);
        });
      } catch (err) { onError(err); }
    };

    this.waitForAuth().then(() => attach()).catch(onError);

    return () => {
      cancelled = true;
      if (innerUnsub) {
        innerUnsub();
        innerUnsub = null;
      }
    };
  }

  // Public Shame Log
  async recordPublicShame(shameRecord) {
    try {
      const history = JSON.parse(localStorage.getItem('lockedin_shame_history') || '[]');
      history.unshift({
        ...shameRecord,
        id: 'shame_' + Date.now() + '_' + Math.random().toString(36).slice(2, 6),
        timeString: new Date().toLocaleTimeString()
      });
      if (history.length > 100) history.pop();
      localStorage.setItem('lockedin_shame_history', JSON.stringify(history));
    } catch (e) {}

    if ((await this.init()) && this.isConfigured && this.db && this.auth?.currentUser) {
      try {
        await this.db.collection('wall_of_shame').add(sanitizeFirebasePayload({
          userId: this.auth.currentUser.uid,
          displayName: String(shameRecord.displayName || 'Scholar').slice(0, 50),
          triggerId: String(shameRecord.triggerId || 'DISTRACTION').slice(0, 50),
          triggerName: String(shameRecord.triggerName || 'Focus Break').slice(0, 100),
          pointsDeducted: Math.max(0, Number(shameRecord.pointsDeducted) || 0),
          roomId: String(shameRecord.roomId || '').slice(0, 100),
          timestamp: window.firebase.firestore.FieldValue.serverTimestamp()
        }));
      } catch (err) {
        console.warn('[Firebase] Wall of shame cloud record fail:', err);
      }
    }
  }

  // =========================================================
  // Peer Doubt Board (Community Questions & Answers)
  // =========================================================
  async createDoubt({ subject, questionText, imageUrl = '', bountyCoins = 20 }) {
    const authorUid = await this.ensureAuth();
    const authorCallSign = String((this.currentUser && this.currentUser.callSign) || localStorage.getItem('lockedin_display_name') || 'Scholar').trim().slice(0, 50) || 'Scholar';
    const doubtId = 'd_' + Date.now() + '_' + Math.random().toString(36).substring(2, 7);
    const doubtData = {
      doubtId,
      authorUid,
      authorCallSign,
      subject: String(subject || 'General Study').trim().slice(0, 100) || 'General Study',
      questionText: String(questionText || '').trim().slice(0, 5000),
      imageUrl: String(imageUrl || '').slice(0, 500),
      bountyCoins: Math.max(0, Math.min(100000, Number(bountyCoins) || 20)),
      status: 'OPEN',
      createdAt: window.firebase.firestore.FieldValue.serverTimestamp(),
      updatedAt: window.firebase.firestore.FieldValue.serverTimestamp()
    };

    await this.db.collection('doubts').doc(doubtId).set(sanitizeFirebasePayload(doubtData));
    return doubtId;
  }

  listenToDoubts(callback, onError = null) {
    let innerUnsub = null;
    let cancelled = false;

    const attach = () => {
      if (cancelled || innerUnsub) return;
      if (!this.isConfigured || !this.db || !this.auth?.currentUser) {
        if (typeof onError === 'function') {
          onError(this.isConfigured ? 'auth/unauthenticated' : 'firebase/unconfigured');
        }
        return;
      }
      innerUnsub = this.db.collection('doubts')
        .orderBy('createdAt', 'desc')
        .limit(30)
        .onSnapshot((snapshot) => {
          const list = [];
          snapshot.forEach(doc => list.push({ id: doc.id, ...doc.data() }));
          callback(list);
        }, (err) => {
          const code = err?.code || 'unknown';
          console.warn('[Firebase] Doubts listener error:', code);
          innerUnsub = null;
          if (typeof onError === 'function') onError(code);
        });
    };

    this.waitForAuth().then(() => attach());
    this.onAuth((user) => {
      if (user) attach();
    });

    return () => {
      cancelled = true;
      if (innerUnsub) {
        innerUnsub();
        innerUnsub = null;
      }
    };
  }

  async addDoubtAnswer(doubtId, answerText) {
    const authorUid = await this.ensureAuth();
    const authorCallSign = String((this.currentUser && this.currentUser.callSign) || localStorage.getItem('lockedin_display_name') || 'Scholar').trim().slice(0, 50) || 'Scholar';
    const answerId = 'a_' + Date.now() + '_' + Math.random().toString(36).substring(2, 7);
    const answerData = {
      answerId,
      doubtId,
      authorUid,
      authorCallSign,
      answerText: String(answerText || '').trim().slice(0, 5000),
      createdAt: window.firebase.firestore.FieldValue.serverTimestamp(),
      isAccepted: false
    };

    await this.db.collection('doubts').doc(doubtId).collection('answers').doc(answerId).set(sanitizeFirebasePayload(answerData));
    return answerId;
  }

  listenToDoubtAnswers(doubtId, callback, onError = null) {
    if (!doubtId) return () => {};
    let innerUnsub = null;
    let cancelled = false;

    this.waitForAuth().then(() => {
      if (cancelled || innerUnsub) return;
      if (!this.isConfigured || !this.db) {
        if (typeof onError === 'function') onError('firebase/unconfigured');
        return;
      }
      innerUnsub = this.db.collection('doubts').doc(doubtId).collection('answers')
        .orderBy('createdAt', 'asc')
        .onSnapshot((snapshot) => {
          const list = [];
          snapshot.forEach(doc => list.push({ id: doc.id, ...doc.data() }));
          callback(list);
        }, (err) => {
          const code = err?.code || 'unknown';
          console.warn('[Firebase] Answers listener error:', code);
          if (typeof onError === 'function') onError(code);
        });
    });

    return () => {
      cancelled = true;
      if (innerUnsub) {
        innerUnsub();
        innerUnsub = null;
      }
    };
  }

  async acceptDoubtAnswer(doubtId, answerId, solverUid) {
    await this.ensureAuth();
    await this.db.collection('doubts').doc(doubtId).update(sanitizeFirebasePayload({
      status: 'RESOLVED',
      acceptedAnswerId: answerId,
      solverUid: solverUid,
      updatedAt: window.firebase.firestore.FieldValue.serverTimestamp()
    }));
    await this.db.collection('doubts').doc(doubtId).collection('answers').doc(answerId).update(sanitizeFirebasePayload({
      isAccepted: true,
      updatedAt: window.firebase.firestore.FieldValue.serverTimestamp()
    }));
    return true;
  }

  // =========================================================
  // Focus Leaderboard (Daily & Weekly Rankings)
  // =========================================================
  async syncLeaderboardEntry(period, entry) {
    if (!['daily', 'weekly', 'all_time'].includes(period) || !entry) return false;
    if (!(await this.init()) || !this.isConfigured || !this.db || !this.auth?.currentUser) return false;
    const uid = this.auth.currentUser.uid;
    try {
      const payload = sanitizeFirebasePayload({
        uid,
        displayName: String(entry.displayName || 'Scholar').trim().slice(0, 50) || 'Scholar',
        initials: String(entry.initials || 'ST').trim().slice(0, 4).toUpperCase() || 'ST',
        subjectGoal: String(entry.subjectGoal || 'Deep Focus').trim().slice(0, 100),
        minutes: Math.max(0, Math.min(1000000, Number(entry.minutes || 0))),
        points: Math.max(0, Math.min(10000000, Number(entry.points || 0))),
        phoneDownMinutes: Math.max(0, Math.min(1000000, Number(entry.phoneDownMinutes || 0))),
        streak: Math.max(0, Math.min(10000, Number(entry.streak || 0))),
        periodKey: String(entry.periodKey || '').slice(0, 30) || 'current',
        updatedAt: window.firebase.firestore.FieldValue.serverTimestamp()
      });
      await this.db.collection('leaderboard').doc(period).collection('entries').doc(uid).set(payload, { merge: true });
      return true;
    } catch (err) {
      console.warn(`[Firebase] syncLeaderboardEntry(${period}) warning:`, err?.code || err?.message || err);
      return false;
    }
  }

  async fetchLeaderboardEntries(period = 'daily', periodKey = null, limitCount = 50) {
    if (!['daily', 'weekly', 'all_time'].includes(period)) return [];
    if (!(await this.init()) || !this.isConfigured || !this.db || !this.auth?.currentUser) return [];
    try {
      const snap = await this.db
        .collection('leaderboard')
        .doc(period)
        .collection('entries')
        .orderBy('points', 'desc')
        .limit(limitCount)
        .get();
      const list = [];
      snap.forEach((doc) => {
        const d = doc.data();
        if (!d) return;
        if (periodKey && d.periodKey && d.periodKey !== periodKey) return;
        list.push({ id: doc.id, ...d });
      });
      return list;
    } catch (err) {
      console.warn(`[Firebase] fetchLeaderboardEntries(${period}) warning:`, err?.code || err?.message || err);
      return [];
    }
  }

  // =========================================================
  // Shared Room Whiteboard (rooms/{roomId}/whiteboard)
  // =========================================================
  subscribeRoomWhiteboard(roomId, onUpdate, onError = () => {}) {
    if (!roomId) return () => {};
    const cleanRoom = this.resolveRoomDocId(roomId);
    if (!cleanRoom) return () => {};
    let innerUnsub = null;
    let cancelled = false;

    const attach = () => {
      if (cancelled || innerUnsub || !this.isConfigured || !this.db || !this.auth?.currentUser) return;
      try {
        innerUnsub = this.db
          .collection('rooms')
          .doc(cleanRoom)
          .collection('whiteboard')
          .onSnapshot((snapshot) => {
            const docs = [];
            let clearEpoch = 0;
            snapshot.forEach((doc) => {
              const data = doc.data();
              if (!data) return;
              if (doc.id === '_meta' || data.type === 'meta') {
                clearEpoch = Math.max(clearEpoch, Number(data.clearEpoch) || 0);
              } else {
                docs.push({ id: doc.id, ...data });
              }
            });
            onUpdate({ docs, clearEpoch });
          }, (err) => {
            console.warn('[Firebase] Whiteboard listener error:', err?.code || err?.message || err);
            onError(err);
          });
      } catch (err) {
        onError(err);
      }
    };

    this.waitForAuth().then(() => attach()).catch(onError);
    return () => {
      cancelled = true;
      if (innerUnsub) {
        innerUnsub();
        innerUnsub = null;
      }
    };
  }

  async saveRoomWhiteboardStroke(roomId, stroke) {
    if (!roomId || !stroke || !stroke.id) return false;
    if (!(await this.init()) || !this.isConfigured || !this.db) return false;
    const cleanRoom = this.resolveRoomDocId(roomId);
    const uid = await this.ensureAuth();
    const encoded = Array.isArray(stroke.points)
      ? stroke.points.map((p) => `${Number(p.x).toFixed(4)},${Number(p.y).toFixed(4)}`).join(';').slice(0, 8000)
      : String(stroke.pointsEncoded || '').slice(0, 8000);
    if (!encoded) return false;
    const cleanHex = String(stroke.color || '#f8fafc').replace('#', '').slice(0, 6);
    const colorArgb = Number.isFinite(Number(stroke.colorArgb))
      ? Number(stroke.colorArgb)
      : ((0xFF000000 | (parseInt(cleanHex || 'f8fafc', 16) || 0xF8FAFC)) >>> 0);

    await this.db.collection('rooms').doc(cleanRoom).collection('whiteboard').doc(String(stroke.id).slice(0, 100)).set(sanitizeFirebasePayload({
      type: 'stroke',
      id: String(stroke.id).slice(0, 100),
      authorUid: uid,
      peerId: String(stroke.peerId || '').slice(0, 100),
      color: String(stroke.color || '#f8fafc').slice(0, 24),
      colorArgb,
      thickness: Math.max(0.5, Math.min(40, Number(stroke.thickness) || 3)),
      isEraser: !!stroke.isEraser,
      pointsEncoded: encoded,
      epoch: Math.max(0, Number(stroke.epoch) || 0),
      deleted: false,
      createdAt: Number(stroke.createdAt) || Date.now(),
      updatedAt: window.firebase.firestore.FieldValue.serverTimestamp()
    }));
    return true;
  }

  async deleteRoomWhiteboardStroke(roomId, strokeId) {
    if (!roomId || !strokeId) return false;
    if (!(await this.init()) || !this.isConfigured || !this.db || !this.auth?.currentUser) return false;
    const cleanRoom = this.resolveRoomDocId(roomId);
    try {
      await this.db.collection('rooms').doc(cleanRoom).collection('whiteboard').doc(String(strokeId)).delete();
      return true;
    } catch (err) {
      console.warn('[Firebase] deleteRoomWhiteboardStroke error:', err?.code || err?.message || err);
      return false;
    }
  }

  async clearRoomWhiteboard(roomId, clearEpoch) {
    if (!roomId) return false;
    if (!(await this.init()) || !this.isConfigured || !this.db || !this.auth?.currentUser) return false;
    const cleanRoom = this.resolveRoomDocId(roomId);
    const uid = this.auth.currentUser.uid;
    try {
      await this.db.collection('rooms').doc(cleanRoom).collection('whiteboard').doc('_meta').set(sanitizeFirebasePayload({
        type: 'meta',
        clearEpoch: Math.max(1, Number(clearEpoch) || 1),
        updatedBy: uid,
        updatedAt: window.firebase.firestore.FieldValue.serverTimestamp()
      }), { merge: true });
      return true;
    } catch (err) {
      console.warn('[Firebase] clearRoomWhiteboard error:', err?.code || err?.message || err);
      return false;
    }
  }
}

// Global instance
if (typeof window !== 'undefined') {
  window.FirebaseSync = new FirebaseManager();
}
