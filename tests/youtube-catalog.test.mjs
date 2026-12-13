import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { BLOCK_PATTERNS, buildCatalog, isBlockedTitle, lectureScore, parseDuration, parseRssFeed, tagVideo } from '../scripts/build-youtube-catalog.mjs';

test('catalog parser tags subject and chapter from lecture titles', () => {
  assert.deepEqual(tagVideo('Electrostatics 01'), { subject: 'Physics', chapter: 'Electrostatics' });
  assert.deepEqual(tagVideo('Electrostatics 01: Coulomb Law'), { subject: 'Physics', chapter: 'Electrostatics' });
  assert.deepEqual(tagVideo('Differentiation tricks'), { subject: 'Maths', chapter: 'Differentiation' });
});

test('unmatched title falls into Other without being dropped', () => {
  assert.deepEqual(tagVideo('Exam Strategy & Motivation', 'Physics'), { subject: 'Physics', chapter: 'Other' });
  const channels = [{ id: 'channel-1', name: 'Test', subject: 'Physics', language: 'en' }];
  const videos = [{
    id: 'v-unmatched',
    snippet: { channelId: 'channel-1', title: 'Random Study Tips', publishedAt: '2026-01-01T00:00:00Z' },
    contentDetails: { duration: null },
    isRss: true
  }];
  const catalog = buildCatalog(channels, videos);
  assert.equal(catalog.videos.length, 1);
  assert.equal(catalog.videos[0].subject, 'Physics');
  assert.equal(catalog.videos[0].chapter, 'Other');
});

test('RSS parser extracts video IDs, titles, and skips shorts', () => {
  const fixtureXml = `<?xml version="1.0" encoding="UTF-8"?>
<feed xmlns:yt="http://www.youtube.com/xml/schemas/2015" xmlns="http://www.w3.org/2005/Atom">
  <entry>
    <yt:videoId>vid123</yt:videoId>
    <title>Electrostatics 01 &amp; Gauss Law</title>
    <link rel="alternate" href="https://www.youtube.com/watch?v=vid123"/>
    <published>2026-12-01T10:00:00+00:00</published>
  </entry>
  <entry>
    <yt:videoId>short99</yt:videoId>
    <title>Quick formula #shorts</title>
    <link rel="alternate" href="https://www.youtube.com/shorts/short99"/>
    <published>2026-12-02T10:00:00+00:00</published>
  </entry>
  <entry>
    <yt:videoId>vid456</yt:videoId>
    <title>Current Electricity Lecture 2</title>
    <link rel="alternate" href="https://www.youtube.com/watch?v=vid456"/>
    <published>2026-12-03T10:00:00+00:00</published>
  </entry>
</feed>`;
  const channel = { id: 'UCtest', name: 'Test Channel', subject: 'Physics', language: 'en' };
  const parsed = parseRssFeed(fixtureXml, channel);
  assert.equal(parsed.length, 2);
  assert.deepEqual(parsed.map(v => v.id), ['vid123', 'vid456']);
  assert.deepEqual(parsed.map(v => v.snippet.title), ['Electrostatics 01 & Gauss Law', 'Current Electricity Lecture 2']);
  const catalog = buildCatalog([channel], parsed);
  assert.equal(catalog.videos[0].durationSec, 0);
  assert.equal(catalog.videos[0].chapter, 'Electrostatics');
  assert.equal(catalog.videos[1].chapter, 'Current Electricity');
});

test('short filter drops 45 seconds and keeps 120 seconds and unknown 0s', () => {
  const channels = [{ id: 'channel-1', name: 'Test', subject: 'Physics', language: 'en' }];
  const videos = [
    { id: 'v0', snippet: { channelId: 'channel-1', title: 'Electrostatics 01', publishedAt: '2025-01-01T00:00:00Z' }, contentDetails: { duration: 'PT45S' } },
    { id: 'v1', snippet: { channelId: 'channel-1', title: 'Electrostatics 02', publishedAt: '2025-01-01T00:00:00Z' }, contentDetails: { duration: 'PT120S' } },
    { id: 'v2', snippet: { channelId: 'channel-1', title: 'Electrostatics 03', publishedAt: '2025-01-01T00:00:00Z' }, contentDetails: { duration: null }, isRss: true }
  ];
  assert.deepEqual(buildCatalog(channels, videos).videos.map(video => video.durationSec), [120, 0]);
});

test('duration parser handles hours, minutes, seconds and invalid input', () => {
  assert.equal(parseDuration('PT1H2M3S'), 3723);
  assert.equal(parseDuration('bad'), 0);
});

test('blocklist drops shorts, vlog, and motivation titles', () => {
  assert.equal(isBlockedTitle('Quick physics #shorts'), true);
  assert.equal(isBlockedTitle('Kota Hostel Vlog Day 1'), true);
  assert.equal(isBlockedTitle('JEE Motivation 2027'), true);
  assert.equal(isBlockedTitle('Electrostatics 01 Lecture'), false);

  const channels = [{ id: 'channel-1', name: 'Test', subject: 'Physics', language: 'en' }];
  const videos = [
    { id: 'v-short', snippet: { channelId: 'channel-1', title: 'Physics Shorts Trick', publishedAt: '2026-01-01T00:00:00Z' }, isRss: true },
    { id: 'v-vlog', snippet: { channelId: 'channel-1', title: 'My Study Vlog', publishedAt: '2026-01-01T00:00:00Z' }, isRss: true },
    { id: 'v-lec', snippet: { channelId: 'channel-1', title: 'Electrostatics 01 Lecture', publishedAt: '2026-01-01T00:00:00Z' }, isRss: true }
  ];
  const catalog = buildCatalog(channels, videos);
  assert.deepEqual(catalog.videos.map(v => v.id), ['v-lec']);
  assert.ok(lectureScore('Electrostatics 01 Lecture JEE') > lectureScore('Random note'));
});

test('committed youtube-catalog.json has at least 300 videos from 20+ channels with subjects and chapters', () => {
  const catalog = JSON.parse(readFileSync(resolve(process.cwd(), 'data/youtube-catalog.json'), 'utf8'));
  assert.ok(catalog.channels.length >= 20, `Expected >= 20 channels, got ${catalog.channels.length}`);
  assert.ok(catalog.videos.length >= 300, `Expected >= 300 videos, got ${catalog.videos.length}`);
  const otherCount = catalog.videos.filter(v => v.chapter === 'Other').length;
  assert.ok(otherCount / catalog.videos.length < 0.30, `Expected Other < 30%, got ${otherCount}/${catalog.videos.length}`);
  for (const video of catalog.videos) {
    assert.ok(video.subject && video.subject.length > 0, `Missing subject on ${video.id}`);
    assert.ok(video.chapter && video.chapter.length > 0, `Missing chapter on ${video.id}`);
    assert.equal(BLOCK_PATTERNS.some(p => p.test(video.title)), false, `Blocked title leaked into catalog: ${video.title}`);
  }
});
