import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import {
  isEmbeddedAndroidWebView,
  formatFirebaseAuthError
} from '../src/js/firebase-config.js';

const read = (p) => fs.readFileSync(p, 'utf8');

test('v1.6.8.3 Google sign-in helpers detect WebView and map errors safely', () => {
  assert.equal(isEmbeddedAndroidWebView('Mozilla/5.0 (Linux; Android 15; wv) AppleWebKit/537.36', false), true);
  assert.equal(isEmbeddedAndroidWebView('Mozilla/5.0 (Linux; Android 15) Chrome/131.0', true), true);
  assert.equal(isEmbeddedAndroidWebView('Mozilla/5.0 (X11; Linux x86_64) Chrome/131.0', false), false);

  assert.match(formatFirebaseAuthError({ code: 'auth/popup-closed-by-user' }), /cancelled/i);
  assert.match(formatFirebaseAuthError({ code: 'auth/unauthorized-domain' }), /Firebase Console/i);
  assert.match(formatFirebaseAuthError({ code: 'auth/network-request-failed' }), /Offline guest mode/i);
  assert.doesNotMatch(
    formatFirebaseAuthError({ code: 'auth/unknown', message: 'secret@example.com token123' }),
    /secret@example\.com|token123/
  );
});

test('v1.6.8.3 Web auth, AI Tutor cancellation, and Community Doubts safety invariants', () => {
  const fb = read('src/js/firebase-config.js');
  const appJs = read('src/js/app.js');
  const html = read('src/index.html');
  const css = read('src/styles/main.css');

  assert.match(fb, /isVerified:\s*!!user\.emailVerified/);
  assert.doesNotMatch(fb, /console\.warn\('\[Firebase\] Redirect result error:', err\)/);
  assert.match(appJs, /AbortController/);
  assert.match(html, /id="btn-cancel-gemini"/);
  assert.match(html, /id="ai-tutor-status"/);
  assert.match(html, /Public to signed-in scholars/);
  assert.match(html, /data-filter="mine"/);
  assert.match(appJs, /Your 20 coins were not deducted/);
  assert.match(appJs, /lockedin_hidden_doubts_v1/);
  assert.match(appJs, /lockedin_muted_authors_v1/);
  assert.match(css, /button:focus-visible/);
  assert.match(css, /@media \(prefers-reduced-motion: reduce\)/);
});

test('v1.6.8.3 Android native polish, BackHandler stack, permissions rationale & AI actions', () => {
  const mainAct = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');
  const mgr = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/AccountMigrationManager.kt');
  const aiVm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/ai/AiDoubtViewModel.kt');
  const aiScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/ai/AiDoubtScreen.kt');
  const usageScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/usage/UsageScreen.kt');
  const calScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/calendar/CalendarScreen.kt');
  const focusScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt');

  assert.match(mainAct, /PresenceAuth\.configure\(this, LeaderboardRepository\.WEB_API_KEY\)/);
  assert.match(mainAct, /BackHandler\(enabled = anySheetOrModalOpen\)/);
  assert.match(mainAct, /Press Back again to exit LOCKED-IN/);
  assert.match(mgr, /signInWithGoogleCredentialManager/);
  assert.match(mgr, /CREDENTIAL_ALREADY_IN_USE/);
  assert.match(mgr, /mapFirebaseAuthError/);
  assert.match(aiVm, /fun cancelDoubt\(\)/);
  assert.match(aiVm, /fun saveEntryToRevisionDeck\(/);
  assert.match(aiScreen, /TextToSpeech/);
  assert.match(aiScreen, /AI Provider Key Required/);
  assert.match(usageScreen, /PermissionRationaleDialog/);
  assert.match(calScreen, /PermissionRationaleDialog/);
  assert.match(calScreen, /Device Calendar \(Optional\)/);
  assert.match(focusScreen, /val reducedMotion = rememberReducedMotionFlag\(\)/);
});
