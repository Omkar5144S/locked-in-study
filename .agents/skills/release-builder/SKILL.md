---
name: release-builder
description: Enforces full version alignment, npm test, npm run build, git tagging, and GitHub Actions Release Android APK verification.
---

# Release Builder

Use this skill whenever preparing, verifying, and shipping a release of `locked-in-study`.

## Release Checklist

1. **Version Alignment**:
   - Bump `version` in `package.json` and `package-lock.json` (root and `packages[""].version`).
   - Bump `versionCode` (+1) and `versionName` in `android-twa/app/build.gradle`.
   - Update fallback version strings in `MainActivity.java` and `StreamingApkUpdater.java`.
   - Update `src/index.html` (`#app-version-marker`, `#about-version-text`, `#about-build-date`) and `src/js/app.js` (`APP_VERSION`).
   - Update `CHANGELOG.md` keeping `# Changelog` on line 1, with a new `## vX.Y.Z — ...` section at the top.
   - Update version assertions in `tests/*.test.mjs` and add release-specific unit tests.

2. **Local Verification**:
   - Run `npm test` and confirm 100% pass with 0 failures.
   - Run `npm run build` and confirm clean Vite production build.

3. **Commit, Tag & Push**:
   - Commit all changes to `main` with a clear release commit message.
   - Create annotated or lightweight tag `vX.Y.Z` and push `main` and the tag to `origin`.

4. **GitHub Actions Verification**:
   - Poll `https://api.github.com/repos/Omkar5144S/locked-in-study/actions/runs` (or via `gh` / `curl`) until the `Release Android APK` workflow run for `vX.Y.Z` completes with `status: "completed"` and `conclusion: "success"`.
