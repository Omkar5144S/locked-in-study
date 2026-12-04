/**
 * Student Profile & peer profile helpers.
 * Pure functions shared by the profile UI, Firebase presence, and unit tests.
 */

export const STUDENT_PROFILE_KEY = 'lockedin_student_profile';

export const DEFAULT_STUDENT_PROFILE = Object.freeze({
  displayName: 'Scholar',
  targetExam: 'Class 11 · JEE 2027',
  institution: 'Self-Study & Coaching Track',
  bio: 'Focused on deep problem-solving and daily consistency.',
  interests: ['Physics', 'Mathematics', 'Python & SQL'],
  hobbies: ['Chess', 'Coding']
});

function cleanText(value, maxLength, fallback = '') {
  const text = String(value == null ? '' : value).replace(/\s+/g, ' ').trim();
  return (text || fallback).slice(0, maxLength);
}

export function normalizeProfileList(value, fallback = []) {
  const source = Array.isArray(value)
    ? value
    : (typeof value === 'string' ? value.split(',') : []);
  const seen = new Set();
  const list = [];
  for (const item of source) {
    const clean = cleanText(item, 32);
    if (!clean) continue;
    const key = clean.toLowerCase();
    if (seen.has(key)) continue;
    seen.add(key);
    list.push(clean);
    if (list.length >= 8) break;
  }
  return list.length ? list : [...fallback];
}

/**
 * Normalizes legacy and current profile shapes without discarding existing
 * fields such as onboarding `subjects`, `exam`, or `grade`.
 */
export function normalizeStudentProfile(raw) {
  const source = raw && typeof raw === 'object' && !Array.isArray(raw) ? raw : {};
  const legacyExam = source.grade
    ? `${cleanText(source.grade, 20)} · ${cleanText(source.exam, 24, 'Focused Study')}`
    : cleanText(source.exam, 48);
  return {
    ...source,
    displayName: cleanText(
      source.displayName || source.name || source.callSign,
      40,
      DEFAULT_STUDENT_PROFILE.displayName
    ),
    targetExam: cleanText(
      source.targetExam || legacyExam,
      48,
      DEFAULT_STUDENT_PROFILE.targetExam
    ),
    institution: cleanText(
      source.institution || source.school || source.coaching,
      64,
      DEFAULT_STUDENT_PROFILE.institution
    ),
    bio: cleanText(
      source.bio || source.about,
      220,
      DEFAULT_STUDENT_PROFILE.bio
    ),
    interests: normalizeProfileList(
      source.interests || source.subjects,
      DEFAULT_STUDENT_PROFILE.interests
    ),
    hobbies: normalizeProfileList(
      source.hobbies,
      DEFAULT_STUDENT_PROFILE.hobbies
    )
  };
}

export function initialsFromName(name) {
  const parts = String(name == null ? '' : name).trim().split(/\s+/).filter(Boolean);
  if (!parts.length) return DEFAULT_STUDENT_PROFILE.displayName.slice(0, 1).toUpperCase();
  if (parts.length === 1) return parts[0].charAt(0).toUpperCase();
  return (parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
}

export function buildProfileSummary(profile, metrics = {}) {
  const normalized = normalizeStudentProfile(profile);
  const streak = Math.max(0, Math.round(Number(metrics.streak) || 0));
  return {
    targetExam: normalized.targetExam,
    institution: normalized.institution,
    bio: normalized.bio,
    interests: [...normalized.interests],
    hobbies: [...normalized.hobbies],
    streak,
    petLabel: cleanText(metrics.petLabel || 'Pixel Cat', 40)
  };
}

export function computeFocusEfficiencyPct(studyMinutes, distractingMinutes) {
  const study = Math.max(0, Math.round(Number(studyMinutes) || 0));
  const distracting = Math.max(0, Math.round(Number(distractingMinutes) || 0));
  const total = study + distracting;
  if (total <= 0) return null;
  return Math.max(0, Math.min(100, Math.round((study / total) * 100)));
}

function semverParts(version) {
  const clean = String(version == null ? '' : version).trim().replace(/^[vV]/, '');
  const [core, prerelease = ''] = clean.split('-', 2);
  const numbers = core.split('.').map((part) => {
    const n = parseInt(part, 10);
    return Number.isFinite(n) ? n : 0;
  });
  return { numbers, prerelease };
}

/** Returns 1 when `remote` is newer, 0 when equal, and -1 when older. */
export function compareSemver(remote, installed) {
  const left = semverParts(remote);
  const right = semverParts(installed);
  const count = Math.max(left.numbers.length, right.numbers.length, 3);
  for (let i = 0; i < count; i += 1) {
    const a = left.numbers[i] || 0;
    const b = right.numbers[i] || 0;
    if (a > b) return 1;
    if (a < b) return -1;
  }
  if (left.prerelease && !right.prerelease) return -1;
  if (!left.prerelease && right.prerelease) return 1;
  if (left.prerelease === right.prerelease) return 0;
  return left.prerelease > right.prerelease ? 1 : -1;
}

export function isNewerVersion(remote, installed) {
  return compareSemver(remote, installed) > 0;
}
