import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const rootDir = path.resolve(__dirname, '..');

test('src/index.html has no duplicate element id attributes', () => {
  const html = fs.readFileSync(path.join(rootDir, 'src/index.html'), 'utf8');
  // Strip HTML comments before scanning id attributes
  const stripped = html.replace(/<!--[\s\S]*?-->/g, '');
  const idRe = /\bid\s*=\s*["']([^"']+)["']/g;
  const seen = new Map();
  const duplicates = [];

  let match;
  while ((match = idRe.exec(stripped)) !== null) {
    const id = match[1];
    const count = (seen.get(id) || 0) + 1;
    seen.set(id, count);
    if (count === 2) {
      duplicates.push(id);
    }
  }

  assert.deepEqual(duplicates, [], `Duplicate IDs found in src/index.html: ${duplicates.join(', ')}`);
});
