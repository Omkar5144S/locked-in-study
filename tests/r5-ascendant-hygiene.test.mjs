import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { execFileSync } from 'node:child_process';

test('legacy js/ static web app directory is retired in v3.0.0', () => {
  assert.equal(fs.existsSync('js'), false, 'js/ directory should be retired');
  assert.equal(fs.existsSync('src/index.html'), true, 'Vite landing page src/index.html must remain');
});

test('v3.0.0 Ascendant version and baseline profile startup budget pass', () => {
  const pkg = JSON.parse(fs.readFileSync('package.json', 'utf8'));
  assert.equal(pkg.version, '3.0.0');
  const out = execFileSync(process.execPath, ['scripts/check-startup-budget.mjs'], { encoding: 'utf8' });
  assert.match(out, /Startup budget .* OK/);
});
