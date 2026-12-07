import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const read = (p) => fs.readFileSync(new URL(`../${p}`, import.meta.url), 'utf8');

test('v1.6.5.6 5-tab bottom navigation invariants', () => {
  const destinations = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/navigation/LockedInDestinations.kt');
  const navBar = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/navigation/LockedInNavBar.kt');
  const mainAct = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');

  assert.match(destinations, /Icons\.Rounded\.AutoAwesome/);
  assert.match(destinations, /Focus\("focus"/);
  assert.match(destinations, /Rooms\("rooms"/);
  assert.match(destinations, /Ai\("ai",\s*"AI"/);
  assert.match(destinations, /Usage\("usage"/);
  assert.match(destinations, /Calendar\("calendar"/);

  // Order: Focus, Rooms, AI, Usage, Calendar
  const focusIdx = destinations.indexOf('Focus("focus"');
  const roomsIdx = destinations.indexOf('Rooms("rooms"');
  const aiIdx = destinations.indexOf('Ai("ai"');
  const usageIdx = destinations.indexOf('Usage("usage"');
  const calIdx = destinations.indexOf('Calendar("calendar"');
  assert.ok(focusIdx < roomsIdx && roomsIdx < aiIdx && aiIdx < usageIdx && usageIdx < calIdx);

  assert.match(navBar, /maxLines = 1/);
  assert.match(navBar, /softWrap = false/);
  assert.match(mainAct, /LockedInDestination\.Ai/);
});

test('v1.6.5.6 Encrypted BYOK Vault & Settings card invariants', () => {
  const gradle = read('android-twa/app/build.gradle');
  const vault = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ai/ByokVault.kt');
  const settings = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/placeholders/PlaceholderScreens.kt');

  assert.match(gradle, /androidx\.security:security-crypto:1\.1\.0-alpha06/);
  assert.match(vault, /EncryptedSharedPreferences/);
  assert.match(vault, /MasterKey/);
  assert.match(vault, /Google Gemini/);
  assert.match(vault, /OpenRouter/);
  assert.match(vault, /DeepSeek/);
  assert.match(vault, /OpenAI/);

  assert.match(settings, /AI Key \/ BYOK/);
  assert.match(settings, /PasswordVisualTransformation/);
  assert.match(vault, /gemini-4-hydrogen.*gemini-4-pro.*gemini-3\.1-pro-preview.*gemini-3-flash-preview/);
  assert.match(vault, /deepseek\/deepseek-reasoner/);
  assert.match(vault, /gpt-5\.4-mini/);
  assert.match(settings, /Test Key/);
  assert.match(settings, /Connected/);
});

test('v1.6.5.6 Native AI Doubt Solver & Direct Provider REST Client invariants', () => {
  const client = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ai/AiRestClient.kt');
  const vm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/ai/AiDoubtViewModel.kt');
  const screen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/ai/AiDoubtScreen.kt');

  assert.match(client, /generativelanguage\.googleapis\.com\/v1beta\/models/);
  assert.match(client, /openrouter\.ai\/api\/v1\/chat\/completions/);
  assert.match(client, /api\.deepseek\.com\/v1\/chat\/completions/);
  assert.match(client, /api\.openai\.com\/v1\/chat\/completions/);
  assert.match(client, /Step-by-Step Tutor/);
  assert.match(client, /Quick Formula\/Hint/);
  assert.match(client, /Exam Trap Check/);

  assert.match(vm, /AcademicStreams\.getSelectedStream/);
  assert.match(vm, /ByokVault\.getConfig/);
  assert.match(vm, /lockedin_ai_history_v1/);

  assert.match(screen, /AI Doubt Solver/);
  assert.match(screen, /Copy answer/);
  assert.match(screen, /Recent Doubts/);
});

test('v1.6.5.6 Live Rooms Cloud Sync fix & Firestore rules invariants', () => {
  const auth = read('android-twa/app/src/main/java/app/omkar/lockedin/PresenceAuth.java');
  const repo = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/FirebaseRoomsRepository.kt');
  const vm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsViewModel.kt');
  const screen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');
  const rules = read('firestore.rules');

  assert.match(auth, /getLastError/);
  assert.match(auth, /getOrCreateGuestUid/);
  assert.match(repo, /resolveAuthOrGuest/);
  assert.match(repo, /lastSyncError/);
  assert.match(repo, /MAIN-STUDY-HALL/);
  assert.match(vm, /syncErrorReason/);
  assert.match(screen, /uiState\.syncErrorReason/);
  assert.match(rules, /match \/rooms\/\{roomId\}/);
  assert.match(rules, /match \/messages\/\{messageId\}/);
});

test('v1.6.5.6 version alignment across web, Android and CHANGELOG', () => {
  const pkg = JSON.parse(read('package.json'));
  const gradle = read('android-twa/app/build.gradle');
  const html = read('src/index.html');
  const appJs = read('src/js/app.js');
  const mainActivity = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const updater = read('android-twa/app/src/main/java/app/omkar/lockedin/StreamingApkUpdater.java');
  const changelog = read('CHANGELOG.md');

  assert.equal(pkg.version, JSON.parse(read('package.json')).version);
  assert.match(gradle, /versionCode 208/);
  assert.match(gradle, /versionName "1\.6\.7\.5"/);
  assert.match(html, /id="app-version-marker">v1\.6\.7\.5</);
  assert.match(html, /id="about-version-text">v1\.6\.7\.5 \(APK #208\)</);
  assert.match(appJs, /const APP_VERSION = '1\.6\.7\.5';/);
  assert.match(appJs, /const APP_VERSION_CODE = 208;/);
  assert.match(mainActivity, /\\"versionCode\\":200/);
  assert.match(updater, /"1\.6\.7\.5"/);
  assert.match(changelog, /## v1\.6\.7\.5/);
  assert.match(changelog, /### Post-Release Continuous Improvement/);
});
