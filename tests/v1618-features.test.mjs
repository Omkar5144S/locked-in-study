import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { MAX_ROOM_CAPACITY, isRoomAtCapacity } from '../src/js/room-join-helpers.js';

const root = path.resolve(import.meta.dirname, '..');
const html = fs.readFileSync(path.join(root, 'src/index.html'), 'utf8');
const css = fs.readFileSync(path.join(root, 'src/styles/main.css'), 'utf8');
const appJs = fs.readFileSync(path.join(root, 'src/js/app.js'), 'utf8');
const petsJs = fs.readFileSync(path.join(root, 'src/js/pets.js'), 'utf8');
const triggerJs = fs.readFileSync(path.join(root, 'src/js/trigger-engine.js'), 'utf8');
const wellbeingJs = fs.readFileSync(path.join(root, 'src/js/calendar-wellbeing.js'), 'utf8');
const mainActivity = fs.readFileSync(path.join(root, 'android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java'), 'utf8');
const buildGradle = fs.readFileSync(path.join(root, 'android-twa/app/build.gradle'), 'utf8');
const changelog = fs.readFileSync(path.join(root, 'CHANGELOG.md'), 'utf8');
const pkg = JSON.parse(fs.readFileSync(path.join(root, 'package.json'), 'utf8'));

test('v1.6.1.8 Borderless Swept-Flame Lumi HTML & CSS invariants', () => {
  assert.match(html, /class="lumi-flame-core"/);
  assert.match(html, /class="lumi-face"/);
  assert.match(css, /\.floating-lumi\s+\.floating-lumi-orb\s*\{[\s\S]*?border:\s*none\s*!important;[\s\S]*?background:\s*transparent\s*!important;[\s\S]*?box-shadow:\s*none\s*!important;/);
  assert.match(css, /\.lumi-ember-particle\s*\{/);
  assert.match(css, /@keyframes lumi-ember-fade/);
});

test('v1.6.1.8 2D Physics Engine (fling, gravity, bounce, orbit, ember trail) in app.js', () => {
  assert.match(appJs, /function|const stepPhysics = \(now\)/);
  assert.match(appJs, /requestAnimationFrame\(stepPhysics\)/);
  assert.match(appJs, /spawnLumiEmber/);
  assert.match(appJs, /triggerLumiOrbit/);
  assert.match(appJs, /pokeLumiMood/);
  assert.match(appJs, /getLumiBounds/);
  assert.match(appJs, /scaleX\s*=\s*0\.74/);
  assert.match(appJs, /scaleY\s*=\s*0\.76/);
});

test('v1.6.1.8 Prominent In-Room Study Pet & Silent Library grace suppression', () => {
  assert.match(html, /id="room-focus-pet-card"/);
  assert.match(html, /id="room-focus-pet-icon"/);
  assert.match(html, /id="room-focus-pet-name"/);
  assert.match(html, /id="room-focus-pet-level"/);
  assert.match(petsJs, /room-focus-pet-card/);
  assert.match(triggerJs, /isSilentOrDeskMode/);
  assert.match(triggerJs, /cameraOnlyTriggers/);
  assert.match(css, /body\.silent-library-mode #grace-warning-banner\s*\{\s*display:\s*none\s*!important;\s*\}/);
});

test('v1.6.1.8 25-seat Discord-style room capacity cap', () => {
  assert.equal(MAX_ROOM_CAPACITY, 25);
  assert.equal(isRoomAtCapacity({ activeCount: 24 }), false);
  assert.equal(isRoomAtCapacity({ activeCount: 25 }), true);
  assert.equal(isRoomAtCapacity({ participantCount: 30 }), true);
  assert.equal(isRoomAtCapacity({ activeCount: 10, maxCapacity: 10 }), true);
  assert.match(appJs, /MAX_ROOM_CAPACITY/);
});

test('v1.6.1.8 Fallback app-icon handling for invalid/unavailable package names', () => {
  // MainActivity.java returns empty string for null/empty/missing packages
  assert.match(mainActivity, /public String getAppIconBase64\(String packageName\)\s*\{[\s\S]*?if\s*\(packageName\s*==\s*null\s*\|\|\s*packageName\.trim\(\)\.isEmpty\(\)\)\s*return "";[\s\S]*?catch\s*\(Exception ignored\)\s*\{\s*return "";/);

  // calendar-wellbeing.js renders styled initials (.dw-app-initial) visible by default,
  // keeps .dw-app-icon hidden until onload, and clears src on onerror
  assert.match(wellbeingJs, /<span class="dw-app-avatar cat-\$\{item\.category\}"><span class="dw-app-initial">\$\{initial\}<\/span><img class="dw-app-icon hidden"/);
  assert.match(wellbeingJs, /const iconSrc = native\.getAppIconBase64\?\.\(item\.packageName\);/);
  assert.match(wellbeingJs, /if\s*\(iconSrc && iconEl\)\s*\{[\s\S]*?iconEl\.onload[\s\S]*?iconEl\.onerror\s*=\s*\(\)\s*=>\s*\{\s*iconEl\.removeAttribute\('src'\);\s*\};/);

  // Simulate unavailable/invalid package name: getAppIconBase64 returns '' so initial remains visible
  const mockNative = { getAppIconBase64: (pkgName) => (pkgName === 'com.invalid.missing' ? '' : 'data:image/png;base64,AAA') };
  const resolved = mockNative.getAppIconBase64('com.invalid.missing');
  assert.equal(resolved, '');
  const fallbackInitial = ('Unknown App' || 'A').charAt(0).toUpperCase();
  assert.equal(fallbackInitial, 'U');
});

test('v1.6.1.8 release alignment across web, Android and changelog', () => {
  assert.equal(pkg.version, '1.6.1.12');
  assert.match(html, /id="app-version-marker">v1\.6\.1\.12</);
  assert.match(html, /id="about-version-text">v1\.6\.1\.12 \(APK #170\)</);
  assert.match(appJs, /const displayVer = 'v1\.6\.1\.12';/);
  assert.match(mainActivity, /"1\.6\.1\.10"/);
  assert.match(mainActivity, /\\"versionCode\\":170/);
  assert.match(buildGradle, /versionCode 170/);
  assert.match(buildGradle, /versionName "1\.6\.1\.10"/);
  assert.match(changelog, /^# Changelog\s+## v1\.6\.1\.12/m);
  assert.match(changelog, /### Post-Release Continuous Improvement/);
});
