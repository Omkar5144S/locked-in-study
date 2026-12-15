/**
 * data-backup.js
 * Self-contained JSON backup for study stats, tasks, and settings.
 * Export writes a validated JSON file; import strictly validates the
 * schema first and fails gracefully (toast) on malformed files.
 */
(function () {
  'use strict';

  const API_NAME = 'LockedInDataBackup';
  const APP_NAME = 'locked-in-study';
  const BACKUP_VERSION = 1;

  // section -> key -> expected runtime type
  const SCHEMA = {
    settings: {
      'lockedin_theme': 'string',
      'lockedin_display_name': 'string',
      'lockedin_subject_goal': 'string',
      'lockedin_lang': 'string',
      'lockedin_ui_sfx': 'string',
      'lockedin_battery_saver': 'string',
      'lockedin_video_filter': 'string',
      'lockedin_video_quality': 'string',
      'lockedin_tab_blocker_enabled': 'string',
      'lockedin_custom_bg_image': 'string',
      'lockedin_exam_target': 'object',
      'lockedin_daily_timetable': 'object',
      'lockedin_student_profile': 'object'
    },
    stats: {
      'lockedin_study_streak': 'number',
      'lockedin_last_study_date': 'string',
      'lockedin_clean_minutes': 'number',
      'lockedin_total_points': 'number',
      'lockedin_xp': 'number',
      'lockedin_daily_streak': 'number',
      'lockedin_daily_heatmap': 'object',
      'lockedin_points_lost': 'number',
      'lockedin_shame_count': 'number',
      'lockedin_shame_history': 'array',
      'lockedin_streak_freezes': 'number',
      'lockedin_brain_daily': 'object',
      'lockedin_brain_daily_streak': 'object'
    },
    tasks: {
      'lockedin_todos': 'array',
      'lockedin_session_todos': 'array',
      'lockedin_mistake_book': 'array',
      'lockedin_flashcards': 'array',
      'lockedin_scratchpad_notes': 'string',
      'lockedin_syllabus_progress': 'object'
    }
  };

  const SECTION_NAMES = ['settings', 'stats', 'tasks'];

  function toast(message) {
    if (typeof window !== 'undefined' && typeof window.showToast === 'function') {
      window.showToast(message, 3500);
    } else {
      console.warn(message);
    }
  }

  function readStorage(key) {
    if (window.LockedInStorageGuard && typeof window.LockedInStorageGuard.safeGet === 'function') {
      return window.LockedInStorageGuard.safeGet(key, null);
    }
    try {
      return window.localStorage.getItem(key);
    } catch (e) {
      return null;
    }
  }

  function writeStorage(key, value) {
    if (window.LockedInStorageGuard && typeof window.LockedInStorageGuard.safeSet === 'function') {
      const res = window.LockedInStorageGuard.safeSet(key, value);
      if (!res || !res.ok) {
        throw new Error('Storage write failed for ' + key);
      }
      return;
    }
    window.localStorage.setItem(key, value);
  }

  // Coerce a raw stored value into the schema runtime type.
  function coerceValue(key, raw) {
    const type = SCHEMA[sectionOfKey(key)][key];
    if (raw === null || raw === undefined) return { skip: true };
    if (type === 'string') {
      if (typeof raw !== 'string') return { skip: true };
      return { value: raw };
    }
    if (type === 'number') {
      if (typeof raw === 'number') {
        if (!Number.isFinite(raw)) return { skip: true };
        return { value: raw };
      }
      if (typeof raw === 'string' && raw.trim() !== '' && Number.isFinite(Number(raw))) {
        return { value: Number(raw) };
      }
      return { skip: true };
    }
    if (typeof raw === 'object') {
      if (type === 'object' && !Array.isArray(raw)) return { value: raw };
      if (type === 'array' && Array.isArray(raw)) return { value: raw };
      return { skip: true };
    }
    if (typeof raw === 'string') {
      try {
        const parsed = JSON.parse(raw);
        if (type === 'object' && isPlainObject(parsed)) return { value: parsed };
        if (type === 'array' && Array.isArray(parsed)) return { value: parsed };
      } catch (e) {
        // fall through
      }
      return { skip: true };
    }
    return { skip: true };
  }

  function sectionOfKey(key) {
    for (const section of SECTION_NAMES) {
      if (Object.prototype.hasOwnProperty.call(SCHEMA[section], key)) return section;
    }
    return null;
  }

  // Read current data and build a backup payload (unvalidated but schema-shaped).
  function collectBackupData() {
    const data = { settings: {}, stats: {}, tasks: {} };
    for (const section of SECTION_NAMES) {
      for (const key of Object.keys(SCHEMA[section])) {
        const raw = readStorage(key);
        if (raw === null || raw === undefined) continue;
        const coerced = coerceValue(key, raw);
        if (coerced.skip) continue;
        data[section][key] = coerced.value;
      }
    }
    return { version: BACKUP_VERSION, app: APP_NAME, exportedAt: new Date().toISOString(), data: data };
  }

  function buildBackup() {
    return collectBackupData();
  }

  function isPlainObject(v) {
    return v !== null && typeof v === 'object' && !Array.isArray(v);
  }

  function validateValue(key, value) {
    const type = SCHEMA[sectionOfKey(key)][key];
    if (type === 'string') return typeof value === 'string';
    if (type === 'number') return typeof value === 'number' && Number.isFinite(value);
    if (type === 'object') return isPlainObject(value);
    if (type === 'array') return Array.isArray(value);
    return false;
  }

  // Strict schema validation. Returns { valid, errors }.
  function validateBackup(data) {
    const errors = [];
    if (!isPlainObject(data)) {
      return { valid: false, errors: ['Backup root must be a JSON object.'] };
    }
    const topKeys = Object.keys(data).sort();
    const requiredTop = ['app', 'data', 'exportedAt', 'version'];
    for (const k of topKeys) {
      if (!requiredTop.includes(k)) errors.push('Unknown top-level key: ' + k);
    }
    for (const k of requiredTop) {
      if (!(k in data)) errors.push('Missing top-level key: ' + k);
    }
    if ('version' in data && data.version !== BACKUP_VERSION) {
      errors.push('Unsupported backup version: ' + String(data.version));
    }
    if ('app' in data && data.app !== APP_NAME) {
      errors.push('Unsupported app name: ' + String(data.app));
    }
    if ('exportedAt' in data) {
      if (typeof data.exportedAt !== 'string' || Number.isNaN(Date.parse(data.exportedAt))) {
        errors.push('exportedAt must be an ISO date string.');
      }
    }
    if (!('data' in data) || !isPlainObject(data.data)) {
      if (!errors.some((e) => e.indexOf('Missing top-level key: data') === 0)) {
        errors.push('data must be an object.');
      }
      return { valid: false, errors: errors };
    }
    const dataKeys = Object.keys(data.data).sort();
    for (const k of dataKeys) {
      if (!SECTION_NAMES.includes(k)) errors.push('Unknown data section: ' + k);
    }
    for (const section of SECTION_NAMES) {
      if (!(section in data.data)) {
        errors.push('Missing data section: ' + section);
        continue;
      }
      const sectionData = data.data[section];
      if (!isPlainObject(sectionData)) {
        errors.push('data.' + section + ' must be an object.');
        continue;
      }
      for (const key of Object.keys(sectionData)) {
        if (!Object.prototype.hasOwnProperty.call(SCHEMA[section], key)) {
          errors.push('Unknown key in data.' + section + ': ' + key);
          continue;
        }
        if (!validateValue(key, sectionData[key])) {
          errors.push('Invalid value for ' + section + '.' + key + ' (expected ' + SCHEMA[section][key] + ').');
        }
      }
    }
    return { valid: errors.length === 0, errors: errors };
  }

  // Serialize a validated value back into the app's storage convention.
  function serializeValue(key, value) {
    const type = SCHEMA[sectionOfKey(key)][key];
    if (type === 'string') return value;
    if (type === 'number') return String(value);
    return JSON.stringify(value);
  }

  // Apply a validated backup to storage (only keys present in the backup).
  function applyBackupData(data) {
    const check = validateBackup(data);
    if (!check.valid) {
      throw new Error('Backup failed schema validation: ' + check.errors.join('; '));
    }
    for (const section of SECTION_NAMES) {
      for (const key of Object.keys(data.data[section])) {
        writeStorage(key, serializeValue(key, data.data[section][key]));
      }
    }
  }

  function exportBackup() {
    const payload = buildBackup();
    const blob = new Blob([JSON.stringify(payload, null, 2)], { type: 'application/json' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = 'lockedin-backup-' + new Date().toISOString().slice(0, 10) + '.json';
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    URL.revokeObjectURL(a.href);
    toast('💾 Backup exported!');
  }

  function confirmImport() {
    if (typeof window.showConfirmModal === 'function') {
      return window.showConfirmModal('Replace current study stats, tasks, and settings with this backup?', 'Import Backup?');
    }
    return window.confirm('Replace current study stats, tasks, and settings with this backup?');
  }

  function importBackupFile(file) {
    if (!file) return;
    const reader = new FileReader();
    reader.onload = function (ev) {
      let parsed;
      try {
        parsed = JSON.parse(ev.target.result);
      } catch (e) {
        toast('❌ Invalid backup file: not valid JSON.');
        return;
      }
      const check = validateBackup(parsed);
      if (!check.valid) {
        toast('❌ Invalid backup: ' + check.errors[0]);
        return;
      }
      if (!confirmImport()) return;
      try {
        applyBackupData(parsed);
        toast('📥 Backup imported!');
      } catch (e) {
        toast('❌ Import failed: ' + (e && e.message ? e.message : 'unknown error'));
      }
    };
    reader.onerror = function () {
      toast('❌ Could not read backup file.');
    };
    reader.readAsText(file);
  }

  const DataBackup = {
    collectBackupData,
    buildBackup,
    validateBackup,
    applyBackupData,
    exportBackup,
    importBackupFile
  };

  window[API_NAME] = DataBackup;

  // UI wiring via delegation (no per-button listeners needed).
  if (typeof document !== 'undefined' && typeof document.addEventListener === 'function') {
    document.addEventListener('click', function (e) {
      const target = e.target;
      if (!target || !target.closest) return;
      if (target.closest('#btn-export-data-backup')) {
        try {
          DataBackup.exportBackup();
        } catch (err) {
          toast('❌ Export failed: ' + (err && err.message ? err.message : 'unknown error'));
        }
      }
    });
    document.addEventListener('change', function (e) {
      if (e.target && e.target.id === 'input-import-data-backup') {
        const file = e.target.files && e.target.files[0];
        if (file) DataBackup.importBackupFile(file);
      }
    });
  }
})();
