import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const baselineProfPath = path.join(root, 'android-twa/app/src/main/baseline-prof.txt');
const buildGradlePath = path.join(root, 'android-twa/app/build.gradle');
const apkPath = path.join(root, 'android-twa/app/build/outputs/apk/debug/app-arm64-v8a-debug.apk');

// Vivo Y33s cold-start target: <= 1200 ms; arm64 debug APK budget: <= 42 MB (updated in v3.5.41 for bundled SQLite R*-Tree JNI).
const MAX_DEBUG_ARM64_APK_BYTES = 42 * 1024 * 1024;
const COLD_START_BUDGET_MS_VIVO_Y33S = 1200;

if (!fs.existsSync(baselineProfPath)) {
  console.error(`Missing baseline profile: ${baselineProfPath}`);
  process.exit(1);
}

const rules = fs.readFileSync(baselineProfPath, 'utf8')
  .split('\n')
  .map((l) => l.trim())
  .filter((l) => l && !l.startsWith('#'));

if (rules.length < 10) {
  console.error(`Baseline profile too small (${rules.length} rules; expected >= 10).`);
  process.exit(1);
}

const gradle = fs.readFileSync(buildGradlePath, 'utf8');
if (!gradle.includes('androidx.profileinstaller:profileinstaller')) {
  console.error('Missing androidx.profileinstaller dependency in android-twa/app/build.gradle');
  process.exit(1);
}
if (!gradle.includes('minifyEnabled true') || !gradle.includes('shrinkResources true')) {
  console.error('Release build must keep minifyEnabled true and shrinkResources true');
  process.exit(1);
}

if (fs.existsSync(apkPath)) {
  const size = fs.statSync(apkPath).size;
  const mb = (size / (1024 * 1024)).toFixed(2);
  if (size > MAX_DEBUG_ARM64_APK_BYTES) {
    console.error(`arm64 debug APK ${mb} MB exceeds ${MAX_DEBUG_ARM64_APK_BYTES / (1024 * 1024)} MB budget.`);
    process.exit(1);
  }
  console.log(`Startup budget check OK: baseline-prof=${rules.length} rules, arm64-debug=${mb} MB, Vivo Y33s cold-start target=${COLD_START_BUDGET_MS_VIVO_Y33S}ms`);
} else {
  console.log(`Startup budget static check OK: baseline-prof=${rules.length} rules, Vivo Y33s cold-start target=${COLD_START_BUDGET_MS_VIVO_Y33S}ms (APK not built yet)`);
}
