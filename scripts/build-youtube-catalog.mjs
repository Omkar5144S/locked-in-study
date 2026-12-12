import { readFile, writeFile } from 'node:fs/promises';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const API = 'https://www.googleapis.com/youtube/v3';
const SHORT_LIMIT_SEC = 90;

export function parseDuration(value = '') {
  const match = /^PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?$/.exec(value);
  return match ? Number(match[1] || 0) * 3600 + Number(match[2] || 0) * 60 + Number(match[3] || 0) : 0;
}

const chapters = [
  ['Physics', ['kinematics', 'motion', 'laws of motion', 'work energy', 'thermodynamics', 'electrostatics', 'current electricity', 'magnetism', 'optics', 'waves', 'modern physics', 'rotation', 'gravitation']],
  ['Chemistry', ['mole concept', 'atomic structure', 'chemical bonding', 'thermodynamics', 'equilibrium', 'redox', 'organic', 'hydrocarbon', 'electrochemistry', 'coordination', 'periodic']],
  ['Maths', ['sets', 'relations', 'functions', 'trigonometry', 'quadratic', 'sequence', 'permutation', 'binomial', 'coordinate geometry', 'conic', 'limits', 'continuity', 'differentiation', 'integration', 'probability', 'vector', 'matrices', 'determinants']],
  ['Biology', ['cell', 'genetics', 'evolution', 'ecology', 'plant physiology', 'human physiology', 'reproduction', 'biotechnology', 'diversity']]
];

export function tagVideo(title, fallbackSubject = 'Mixed') {
  const clean = title.toLocaleLowerCase('en');
  for (const [subject, words] of chapters) {
    const chapter = words.find(word => clean.includes(word));
    if (chapter) return { subject, chapter: chapter.replace(/\b\w/g, c => c.toUpperCase()) };
  }
  return { subject: fallbackSubject, chapter: 'Other' };
}

export function buildCatalog(channels, rawVideos, generatedAt = new Date().toISOString()) {
  const channelMap = new Map(channels.map(channel => [channel.id, channel]));
  const videos = rawVideos.flatMap(video => {
    const channelId = video.snippet?.channelId;
    const channel = channelMap.get(channelId);
    const durationSec = parseDuration(video.contentDetails?.duration);
    if (!channel || durationSec < SHORT_LIMIT_SEC) return [];
    const { subject, chapter } = tagVideo(video.snippet.title, channel.subject);
    return [{
      id: video.id, title: video.snippet.title, channelId,
      durationSec, publishedAt: video.snippet.publishedAt,
      subject, chapter, language: channel.language || 'en', tags: ['jee', 'class12']
    }];
  });
  return { version: 1, generatedAt, channels, videos };
}

async function api(path, params, key) {
  const url = new URL(`${API}/${path}`);
  for (const [name, value] of Object.entries({ ...params, key })) url.searchParams.set(name, value);
  const response = await fetch(url);
  if (!response.ok) throw new Error(`YouTube API ${path} failed (${response.status}): ${await response.text()}`);
  return response.json();
}

export async function generateCatalog({ key, channels, now = () => new Date() }) {
  const playlistIds = [];
  for (const channel of channels) {
    let pageToken;
    do {
      const data = await api('playlists', {
        part: 'snippet', channelId: channel.id, maxResults: '50', ...(pageToken ? { pageToken } : {})
      }, key);
      playlistIds.push(...(data.items || []).map(item => item.id));
      pageToken = data.nextPageToken;
    } while (pageToken);
  }
  const videoIds = new Set();
  for (const playlistId of playlistIds) {
    let pageToken;
    do {
      const data = await api('playlistItems', {
        part: 'contentDetails', playlistId, maxResults: '50', ...(pageToken ? { pageToken } : {})
      }, key);
      for (const item of data.items || []) if (item.contentDetails?.videoId) videoIds.add(item.contentDetails.videoId);
      pageToken = data.nextPageToken;
    } while (pageToken);
  }
  const ids = [...videoIds];
  const videos = [];
  for (let i = 0; i < ids.length; i += 50) {
    const data = await api('videos', { part: 'snippet,contentDetails,statistics', id: ids.slice(i, i + 50).join(',') }, key);
    videos.push(...(data.items || []));
  }
  return buildCatalog(channels, videos, now().toISOString());
}

async function main() {
  const key = process.env.YOUTUBE_API_KEY;
  if (!key) throw new Error('Set YOUTUBE_API_KEY before running this manual build script.');
  const input = JSON.parse(await readFile(resolve(root, 'data/youtube-channels.json'), 'utf8'));
  if (!Array.isArray(input.channels)) throw new Error('data/youtube-channels.json must contain a channels array.');
  const catalog = await generateCatalog({ key, channels: input.channels });
  const json = `${JSON.stringify(catalog, null, 2)}\n`;
  await writeFile(resolve(root, 'data/youtube-catalog.json'), json);
  await writeFile(resolve(root, 'data/youtube-catalog.version.json'), `${JSON.stringify({ version: catalog.version }, null, 2)}\n`);
  console.log(`Wrote ${catalog.videos.length} videos to data/youtube-catalog.json`);
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  main().catch(error => { console.error(error.message); process.exitCode = 1; });
}
