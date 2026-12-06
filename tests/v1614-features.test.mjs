import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { execFileSync } from 'node:child_process';

const read = (file) => fs.readFileSync(file, 'utf8');

test('v1.6.1.4 UsageStatsCalculator handles pre-midnight rollover and overlapping RESUMED events', () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'lockedin-usage-'));
  try {
    const driverPath = path.join(tmpDir, 'UsageStatsDriver.java');
    fs.writeFileSync(driverPath, `
import app.omkar.lockedin.UsageStatsCalculator;
import app.omkar.lockedin.UsageStatsCalculator.UsageEventRecord;
import java.util.*;

public class UsageStatsDriver {
  private static long midnight() {
    Calendar c = Calendar.getInstance();
    c.set(2026, Calendar.DECEMBER, 5, 0, 0, 0);
    c.set(Calendar.MILLISECOND, 0);
    return c.getTimeInMillis();
  }
  private static void assertEq(String name, long expected, long actual) {
    if (expected != actual) {
      throw new AssertionError(name + ": expected " + expected + " but got " + actual);
    }
  }
  public static void main(String[] args) {
    long m = midnight();
    // 1. Pre-midnight foreground session with only post-midnight PAUSED (00:15)
    Map<String, Long> t1 = UsageStatsCalculator.computeDailyTotals(
      Collections.singletonList(new UsageEventRecord("com.ex.reader", UsageStatsCalculator.EVENT_PAUSED, m + 15 * 60_000L)),
      m, m + 30 * 60_000L, m, 1
    );
    assertEq("post-midnight pause only", 15 * 60_000L, t1.getOrDefault("com.ex.reader", 0L));

    // 2. Ongoing pre-midnight foreground session (23:40 -> 00:25)
    Map<String, Long> t2 = UsageStatsCalculator.computeDailyTotals(
      Collections.singletonList(new UsageEventRecord("com.ex.study", UsageStatsCalculator.EVENT_RESUMED, m - 20 * 60_000L)),
      m, m + 25 * 60_000L, m, 1
    );
    assertEq("ongoing pre-midnight", 25 * 60_000L, t2.getOrDefault("com.ex.study", 0L));

    // 3. Overlapping ACTIVITY_RESUMED events (multi-window / split-screen / PiP)
    Map<String, Long> t3 = UsageStatsCalculator.computeDailyTotals(
      Arrays.asList(
        new UsageEventRecord("com.ex.video", UsageStatsCalculator.EVENT_RESUMED, m + 10 * 60_000L),
        new UsageEventRecord("com.ex.video", UsageStatsCalculator.EVENT_RESUMED, m + 12 * 60_000L),
        new UsageEventRecord("com.ex.video", UsageStatsCalculator.EVENT_PAUSED, m + 22 * 60_000L)
      ),
      m, m + 30 * 60_000L, m, 1
    );
    assertEq("overlapping resumed deduplication", 12 * 60_000L, t3.getOrDefault("com.ex.video", 0L));

    // 4. Duplicate pause after pre-midnight pause must not credit post-midnight phantom time
    Map<String, Long> t4 = UsageStatsCalculator.computeDailyTotals(
      Arrays.asList(
        new UsageEventRecord("com.ex.browser", UsageStatsCalculator.EVENT_PAUSED, m - 5 * 60_000L),
        new UsageEventRecord("com.ex.browser", UsageStatsCalculator.EVENT_PAUSED, m + 10 * 60_000L)
      ),
      m, m + 20 * 60_000L, m, 1
    );
    assertEq("duplicate pause after pre-midnight pause", 0L, t4.getOrDefault("com.ex.browser", 0L));
    System.out.println("JAVA_USAGE_TESTS_OK");
  }
}
`);
    execFileSync('javac', [
      '-d', tmpDir,
      'android-twa/app/src/main/java/app/omkar/lockedin/UsageStatsCalculator.java',
      driverPath
    ], { stdio: 'pipe' });
    const out = execFileSync('java', ['-cp', tmpDir, 'UsageStatsDriver'], { encoding: 'utf8' });
    assert.match(out, /JAVA_USAGE_TESTS_OK/);
  } finally {
    fs.rmSync(tmpDir, { recursive: true, force: true });
  }
});

test('v1.6.1.4 live per-subject headcount pills & color-coded badges invariants', () => {
  const app = read('src/js/app.js');
  const css = read('src/styles/main.css');

  assert.match(app, /resolveRoomSubjectMeta/);
  assert.match(app, /data-subject="\$\{s\.key\}"/);
  assert.match(app, /\$\{s\.label\} · \$\{s\.count\}/);
  assert.match(css, /\.silent-library-subject-pill\[data-subject="physics"\]/);
  assert.match(css, /\.silent-library-subject-pill\[data-subject="maths"\]/);
  assert.match(css, /\.silent-library-subject-pill\[data-subject="chemistry"\]/);
});

test('v1.6.1.4 tactile haptic micro-feedback invariants across native & web', () => {
  const native = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const app = read('src/js/app.js');
  const timer = read('src/js/timer.js');

  assert.match(native, /@JavascriptInterface[\s\S]*?public void haptic\(\)/);
  assert.match(native, /HapticFeedbackConstants\.KEYBOARD_TAP/);
  assert.match(app, /function triggerHapticFeedback/);
  assert.match(app, /navigator\.vibrate\(pattern\)/);
  assert.match(app, /window\.LockedInNative\.haptic\(\)/);
  assert.match(timer, /window\.triggerHapticFeedback\?\.\(12\)/);
  assert.match(timer, /window\.triggerHapticFeedback\?\.\(\[12, 28, 16\]\)/);
});

test('v1.6.1.4 release alignment across web, Android and changelog', () => {
  const html = read('src/index.html');
  const js = read('src/js/app.js');
  const native = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const gradle = read('android-twa/app/build.gradle');
  const pkg = JSON.parse(read('package.json'));
  const changelog = read('CHANGELOG.md');

  assert.match(html, /id="app-version-marker">v1\.6\.6\.1/);
  assert.match(html, /id="about-version-text">v1\.6\.6\.1 \(APK #198\)/);
  assert.match(js, /const displayVer = `v\$\{APP_VERSION\}`/);
  assert.match(native, /"1\.6\.6\.1"/);
  assert.match(gradle, /versionCode 198/);
  assert.match(gradle, /versionName "1\.6\.6\.1"/);
  assert.equal(pkg.version, JSON.parse(read('package.json')).version);
  assert.match(changelog, /^# Changelog\s+## v1\.6\.6\.1/m);
  assert.match(changelog, /### Post-Release Continuous Improvement/);
});
