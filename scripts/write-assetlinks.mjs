#!/usr/bin/env node
/**
 * scripts/write-assetlinks.mjs
 * Generates a valid Digital Asset Links JSON for app.omkar.lockedin.
 *
 * Usage:
 *   node scripts/write-assetlinks.mjs <sha256> [output-path]
 *
 * Note: Serve the resulting file at:
 *   https://omkar5144s.github.io/.well-known/assetlinks.json
 * (from the user-site repo Omkar5144S/Omkar5144S.github.io, NOT public/ in this repo).
 */
import fs from 'node:fs';
import path from 'node:path';

const rawSha = process.argv[2];
const outPath = process.argv[3];

if (!rawSha) {
  console.error('Usage: node scripts/write-assetlinks.mjs <sha256> [output-path]');
  process.exit(1);
}

const hex = rawSha.replace(/[^0-9a-fA-F]/g, '').toUpperCase();
if (hex.length !== 64) {
  console.error(`Invalid SHA-256 fingerprint (expected 64 hex chars, got ${hex.length}).`);
  process.exit(1);
}

const formatted = hex.match(/.{2}/g).join(':');

const payload = [
  {
    relation: ['delegate_permission/common.handle_all_urls'],
    target: {
      namespace: 'android_app',
      package_name: 'app.omkar.lockedin',
      sha256_cert_fingerprints: [formatted]
    }
  }
];

const json = JSON.stringify(payload, null, 2) + '\n';

if (outPath) {
  const abs = path.resolve(outPath);
  fs.mkdirSync(path.dirname(abs), { recursive: true });
  fs.writeFileSync(abs, json, 'utf8');
  console.error(`Wrote ${abs}`);
}

process.stdout.write(json);
