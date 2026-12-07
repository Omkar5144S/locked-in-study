import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const read = (p) => fs.readFileSync(p, 'utf8');

test('v1.6.5.6 ByokVault enforces strict per-provider presets and supports Custom OpenAI endpoint', () => {
  const vault = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ai/ByokVault.kt');
  const client = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ai/AiRestClient.kt');
  const settings = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/placeholders/PlaceholderScreens.kt');

  assert.match(vault, /"gemini-3\.1-pro-preview",\s*"gemini-3-flash-preview",\s*"gemini-2\.5-pro",\s*"gemini-2\.5-flash",\s*"gemini-4-carbon",\s*"gemini-4-neon",\s*"gemini-4-hydrogen"/);
  assert.match(vault, /"anthropic\/claude-sonnet-4\.6",\s*"google\/gemini-3\.1-pro-preview",\s*"deepseek\/deepseek-reasoner"/);
  assert.match(vault, /"deepseek-chat",\s*"deepseek-reasoner"/);
  assert.match(vault, /"gpt-5\.4",\s*"gpt-5\.4-mini",\s*"o3",\s*"gpt-4\.1"/);
  assert.match(vault, /CUSTOM\(/);
  assert.match(vault, /baseUrl:\s*String/);
  assert.match(client, /AiProvider\.CUSTOM/);

  assert.doesNotMatch(settings, /QUICK_MODEL_PRESETS/);
  assert.match(settings, /selectedProvider\.suggestedModels\.forEach/);
  assert.match(settings, /mainProviders\.chunked\(2\)/);
  assert.match(settings, /Base URL/);
});

test('v1.6.5.6 EconomyAndPetStore, StudyStoreSheet, and live Themes/Pets invariants', () => {
  const store = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/EconomyAndPetStore.kt');
  const sheet = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/store/StudyStoreSheet.kt');
  const theme = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/theme/Theme.kt');
  const topBar = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/navigation/LockedInTopBar.kt');

  for (const t of ['MIDNIGHT_OBSIDIAN', 'AMOLED_BLACK', 'CYBER_EMERALD', 'SOLAR_AMBER', 'SAKURA_DUSK']) {
    assert.match(store, new RegExp(t));
    assert.match(theme, new RegExp(`AppThemeId\\.${t}`));
  }
  for (const pet of ['EMBER_FOX', 'ASTRO_AXOLOTL', 'ZEN_OWL', 'CYBER_CAT']) {
    assert.match(store, new RegExp(pet));
  }
  for (const mood of ['IDLE', 'STUDYING', 'CELEBRATING', 'SLEEPING']) {
    assert.match(store, new RegExp(mood));
  }
  assert.match(store, /STREAK_FREEZE_PRICE = 100/);
  assert.match(store, /fun awardFocusCoins/);
  assert.match(store, /fun awardDoubtSolved/);
  assert.match(store, /fun exportBackupJson/);
  assert.match(store, /fun importBackupJson/);
  assert.match(sheet, /Study Store/);
  assert.match(topBar, /onCoinsClick/);
});

test('v1.6.5.6 Rooms HTTP 403 banner, WebRTC media controls, and permissions invariants', () => {
  const repo = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/FirebaseRoomsRepository.kt');
  const vm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsViewModel.kt');
  const screen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');
  const webrtc = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/WebRtcRoomClient.kt');
  const activity = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');
  const manifest = read('android-twa/app/src/main/AndroidManifest.xml');
  const gradle = read('android-twa/app/build.gradle');

  assert.match(repo, /isPermissionDenied/);
  assert.match(repo, /PUBLIC_ROOMS_FIRESTORE_RULES/);
  assert.match(screen, /Copy Rules/);
  assert.match(screen, /Setup Guide/);
  assert.match(screen, /Co-Study Media/);
  assert.match(screen, /SurfaceViewRenderer/);

  assert.match(vm, /WebRtcRoomClient/);
  assert.match(vm, /fun toggleMic/);
  assert.match(vm, /fun toggleCamera/);
  assert.match(vm, /fun toggleSpeaker/);
  assert.match(vm, /fun toggleTimerShare/);

  assert.match(webrtc, /Camera2Enumerator/);
  assert.match(webrtc, /PeerConnectionFactory/);
  assert.match(gradle, /io\.getstream:stream-webrtc-android/);
  assert.match(manifest, /android\.permission\.RECORD_AUDIO/);
  assert.match(manifest, /android\.permission\.CAMERA/);
  assert.match(activity, /RequestMultiplePermissions/);
});

test('v1.6.5.6 UsageScreen excludes system launcher and Settings has all 6 sections', () => {
  const usageVm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/usage/UsageViewModel.kt');
  const usageScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/usage/UsageScreen.kt');
  const settings = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/placeholders/PlaceholderScreens.kt');

  assert.match(usageVm, /ACTION_MAIN.*CATEGORY_HOME/);
  assert.match(usageVm, /isSystemLauncherPackage/);
  assert.match(usageScreen, /StatusChip\(label = "SYSTEM"/);
  assert.match(usageScreen, /bottom = 148\.dp/);

  for (const section of [
    'Profile & Academic Stream',
    'Appearance & Companion',
    'Focus & Blocker Preferences',
    'AI Key / BYOK',
    'Backup & Data',
    'App Updates'
  ]) {
    assert.ok(settings.includes(section), `Missing settings section: ${section}`);
  }
});

test('v1.6.5.6 version alignment across web, Android and CHANGELOG', () => {
  const pkg = JSON.parse(read('package.json'));
  const gradle = read('android-twa/app/build.gradle');
  const html = read('src/index.html');
  const appJs = read('src/js/app.js');
  const mainAct = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const updater = read('android-twa/app/src/main/java/app/omkar/lockedin/StreamingApkUpdater.java');
  const changelog = read('CHANGELOG.md');

  assert.equal(pkg.version, JSON.parse(read('package.json')).version);
  assert.match(gradle, /versionCode 203/);
  assert.match(gradle, /versionName "1\.6\.7\.0"/);
  assert.match(html, /v1\.6\.7\.0/);
  assert.match(appJs, /1\.6\.7\.0/);
  assert.match(mainAct, /"1\.6\.7\.0"/);
  assert.match(mainAct, /"versionCode\\":200/);
  assert.match(updater, /"1\.6\.7\.0"/);
  assert.match(changelog, /## v1\.6\.7\.0/);
});

test('Firebase room join auth and nonexistent-code safeguards are explicit', () => {
  const auth = read('android-twa/app/src/main/java/app/omkar/lockedin/PresenceAuth.java');
  const repository = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/FirebaseRoomsRepository.kt');
  const viewModel = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsViewModel.kt');
  assert.match(auth, /accounts:signUp/);
  assert.match(auth, /securetoken\.googleapis\.com\/v1\/token/);
  assert.match(auth, /putString\(KEY_UID, session\.localId\)/);
  assert.match(repository, /Authorization", PresenceAuth\.authorizationHeader\(token\)/);
  assert.match(repository, /HTTP 404|noActiveRoomMessage\(cleanCode\)/);
  assert.match(repository, /mayInitializeMissingRoom/);
  assert.match(viewModel, /No active room found|error\.message/);
});

test('release updater publishing is wired to version tags and creates latest-download APK assets', () => {
  const workflow = read('.github/workflows/android-release.yml');
  const updater = read('android-twa/app/src/main/java/app/omkar/lockedin/GitHubReleaseUpdater.java');
  assert.match(workflow, /push:\s*\n\s*tags:\s*\n\s*- 'v\*'/);
  assert.doesNotMatch(workflow, /branches:\s*\n\s*- main/);
  assert.match(workflow, /TAG_NAME="v\$\{VERSION_NAME\}"/);
  assert.match(workflow, /locked-in\.apk/);
  assert.match(workflow, /gh release create/);
  assert.match(updater, /releases\/latest/);
  assert.match(updater, /name\.toLowerCase\(\)\.endsWith\("\.apk"\)/);
});
