import test from 'node:test';
import assert from 'node:assert/strict';
import { buildCatalog, parseDuration, tagVideo } from '../scripts/build-youtube-catalog.mjs';

test('catalog parser tags subject and chapter from lecture titles', () => {
  assert.deepEqual(tagVideo('Electrostatics 01: Coulomb Law'), { subject: 'Physics', chapter: 'Electrostatics' });
  assert.deepEqual(tagVideo('Differentiation tricks'), { subject: 'Maths', chapter: 'Differentiation' });
});

test('short filter drops 45 seconds and keeps 120 seconds', () => {
  const channels = [{ id: 'channel-1', name: 'Test', subject: 'Physics', language: 'en' }];
  const videos = [45, 120].map((duration, index) => ({
    id: `v${index}`, snippet: { channelId: 'channel-1', title: 'Electrostatics lecture', publishedAt: '2025-01-01T00:00:00Z' },
    contentDetails: { duration: `PT${duration}S` }
  }));
  assert.deepEqual(buildCatalog(channels, videos).videos.map(video => video.durationSec), [120]);
});

test('duration parser handles hours, minutes, seconds and invalid input', () => {
  assert.equal(parseDuration('PT1H2M3S'), 3723);
  assert.equal(parseDuration('bad'), 0);
});
