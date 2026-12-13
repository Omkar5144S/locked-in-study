import { readFile, writeFile } from 'node:fs/promises';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const API = 'https://www.googleapis.com/youtube/v3';
const RSS_BASE = 'https://www.youtube.com/feeds/videos.xml';
const SHORT_LIMIT_SEC = 90;

export function parseDuration(value = '') {
  const match = /^PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?$/.exec(value);
  return match ? Number(match[1] || 0) * 3600 + Number(match[2] || 0) * 60 + Number(match[3] || 0) : 0;
}

export const BLOCK_PATTERNS = [
  /shorts?/i, /vlog/i, /motivation/i, /english speaking/i,
  /#shorts/i, /reels?/i, /podcast/i, /interview/i,
  /unboxing/i, /day in (my|the) life/i,
  /result reaction/i, /emotional/i, /story/i
];

export function isBlockedTitle(title = '') {
  return BLOCK_PATTERNS.some(pattern => pattern.test(title));
}

export function lectureScore(title = '') {
  let s = 0;
  if (/\b(lecture|lec|class|chapter|part)\b/i.test(title)) s += 2;
  if (/\b(jee|neet|cbse|ncert)\b/i.test(title)) s += 1;
  if (/\d{1,2}:\d{2}/.test(title)) s += 1;
  if (/\b(full|complete|one shot)\b/i.test(title)) s += 1;
  return s;
}

export const CHAPTER_RULES = [
  // Physics
  { chapter: 'Units & Dimensions', subject: 'Physics', patterns: [/units?\s*(and|&)\s*dimensions?/i, /dimensional\s*analysis/i, /significant\s*figures/i, /vernier/i, /screw\s*gauge/i] },
  { chapter: 'Kinematics', subject: 'Physics', patterns: [/kinematics/i, /projectile/i, /relative\s*motion/i, /circular\s*motion/i, /motion\s*in\s*(a\s*straight\s*line|1d|2d|plane)/i] },
  { chapter: 'Laws of Motion', subject: 'Physics', patterns: [/laws?\s*of\s*motion/i, /\bnlm\b/i, /friction/i, /pseudo\s*force/i] },
  { chapter: 'Work, Energy & Power', subject: 'Physics', patterns: [/work[\s,]*energy/i, /work\s*power\s*energy/i, /\bwpe\b/i, /collision/i, /centre\s*of\s*mass/i, /center\s*of\s*mass/i] },
  { chapter: 'Rotational Motion', subject: 'Physics', patterns: [/rotat/i, /moment\s*of\s*inertia/i, /torque/i, /angular\s*momentum/i, /rolling\s*motion/i] },
  { chapter: 'Gravitation', subject: 'Physics', patterns: [/gravitation/i, /kepler/i, /orbital\s*velocity/i, /escape\s*velocity/i] },
  { chapter: 'Properties of Matter', subject: 'Physics', patterns: [/fluid\s*mechanics/i, /bernoulli/i, /surface\s*tension/i, /viscosity/i, /elasticity/i, /mechanical\s*properties/i, /thermal\s*properties/i] },
  { chapter: 'Thermodynamics', subject: 'Physics', patterns: [/thermodynamics/i, /\bktg\b/i, /kinetic\s*theory/i, /calorimetry/i, /thermal\s*expansion/i, /heat\s*transfer/i] },
  { chapter: 'Oscillations & Waves', subject: 'Physics', patterns: [/\bshm\b/i, /simple\s*harmonic/i, /oscillation/i, /\bwaves?\b/i, /doppler/i, /standing\s*wave/i] },
  { chapter: 'Electrostatics', subject: 'Physics', patterns: [/electrostat/i, /coulomb/i, /gauss/i, /electric\s*(field|potential|dipole|flux)/i] },
  { chapter: 'Capacitors', subject: 'Physics', patterns: [/capacit/i, /dielectric/i] },
  { chapter: 'Current Electricity', subject: 'Physics', patterns: [/current\s*electricity/i, /\bohm'?s?\s*law/i, /kirchhoff/i, /wheatstone/i, /potentiometer/i] },
  { chapter: 'Magnetism', subject: 'Physics', patterns: [/magnet/i, /biot[\s-]*savart/i, /ampere/i, /lorentz/i, /moving\s*charges/i] },
  { chapter: 'EMI & AC', subject: 'Physics', patterns: [/electromagnetic\s*induction/i, /\bemi\b/i, /faraday/i, /lenz/i, /alternating\s*current/i, /\blcr\b/i] },
  { chapter: 'Optics', subject: 'Physics', patterns: [/optics/i, /refraction/i, /reflection/i, /lens/i, /prism/i, /interference/i, /diffraction/i, /ydse/i] },
  { chapter: 'Modern Physics', subject: 'Physics', patterns: [/modern\s*physics/i, /photoelectric/i, /de\s*broglie/i, /bohr/i, /nuclear/i, /\bnuclei\b/i, /atoms?\b/i, /dual\s*nature/i, /radioactiv/i, /semiconductor/i] },

  // Chemistry
  { chapter: 'Mole Concept', subject: 'Chemistry', patterns: [/mole\s*concept/i, /stoichiometr/i, /empirical\s*formula/i, /molarity/i] },
  { chapter: 'Atomic Structure', subject: 'Chemistry', patterns: [/atomic\s*structure/i, /quantum\s*number/i, /orbital/i, /schr[oö]dinger/i] },
  { chapter: 'Periodic Table', subject: 'Chemistry', patterns: [/periodic\s*(table|classification|properties)/i, /ionization\s*enthalpy/i, /electronegativity/i] },
  { chapter: 'Chemical Bonding', subject: 'Chemistry', patterns: [/chemical\s*bonding/i, /vsepr/i, /hybridi[sz]ation/i, /\bmot\b/i, /molecular\s*orbital/i] },
  { chapter: 'Equilibrium', subject: 'Chemistry', patterns: [/equilibrium/i, /le\s*chatelier/i, /\bph\b/i, /buffer/i, /solubility\s*product/i] },
  { chapter: 'Redox & Electrochemistry', subject: 'Chemistry', patterns: [/redox/i, /electrochem/i, /nernst/i, /galvanic/i, /conductance/i] },
  { chapter: 'Chemical Kinetics', subject: 'Chemistry', patterns: [/chemical\s*kinetics/i, /rate\s*law/i, /arrhenius/i, /half[\s-]*life/i] },
  { chapter: 'Solutions', subject: 'Chemistry', patterns: [/solutions/i, /raoult/i, /colligative/i, /osmotic/i] },
  { chapter: 'Coordination Compounds', subject: 'Chemistry', patterns: [/coordination/i, /crystal\s*field/i, /ligand/i, /\bd\s*(and|&)\s*f\s*block/i, /\bp[\s-]*block/i, /\bs[\s-]*block/i] },
  { chapter: 'General Organic Chemistry', subject: 'Chemistry', patterns: [/\bgoc\b/i, /general\s*organic/i, /isomerism/i, /iupac/i, /inductive/i, /resonance/i, /hyperconjugation/i] },
  { chapter: 'Hydrocarbons', subject: 'Chemistry', patterns: [/hydrocarbon/i, /alkane/i, /alkene/i, /alkyne/i, /aromatic/i, /benzene/i] },
  { chapter: 'Organic Reactions', subject: 'Chemistry', patterns: [/haloalkane/i, /alcohol/i, /phenol/i, /ether/i, /aldehyde/i, /ketone/i, /carboxylic/i, /amine/i, /biomolecule/i, /organic/i] },

  // Maths
  { chapter: 'Sets & Relations', subject: 'Maths', patterns: [/sets?\s*(and|&)\s*relations?/i, /\bfunctions?\b/i, /domain\s*(and|&)\s*range/i] },
  { chapter: 'Quadratic Equations', subject: 'Maths', patterns: [/quadratic/i, /complex\s*number/i, /argand/i] },
  { chapter: 'Sequences & Series', subject: 'Maths', patterns: [/sequence/i, /series/i, /\bap\b.*\bgp\b/i, /progression/i] },
  { chapter: 'Trigonometry', subject: 'Maths', patterns: [/trigonometr/i, /inverse\s*trig/i] },
  { chapter: 'Permutation & Combination', subject: 'Maths', patterns: [/permutation/i, /combination/i, /\bp\s*&\s*c\b/i, /binomial/i] },
  { chapter: 'Coordinate Geometry', subject: 'Maths', patterns: [/coordinate\s*geometry/i, /straight\s*line/i, /circle/i, /conic/i, /parabola/i, /ellipse/i, /hyperbola/i] },
  { chapter: 'Limits & Continuity', subject: 'Maths', patterns: [/limits?/i, /continuity/i, /differentiability/i, /\blcd\b/i] },
  { chapter: 'Differentiation', subject: 'Maths', patterns: [/differentiat/i, /derivative/i, /\baod\b/i, /application\s*of\s*derivative/i, /maxima/i] },
  { chapter: 'Integration', subject: 'Maths', patterns: [/integrat/i, /definite\s*integral/i, /area\s*under/i, /differential\s*equation/i] },
  { chapter: 'Vectors & 3D', subject: 'Maths', patterns: [/vector/i, /3d\s*geometry/i, /three\s*dimensional/i] },
  { chapter: 'Matrices & Determinants', subject: 'Maths', patterns: [/matric/i, /determinant/i] },
  { chapter: 'Probability', subject: 'Maths', patterns: [/probabilit/i, /bayes/i, /statistics/i] },

  // Biology
  { chapter: 'Cell Biology', subject: 'Biology', patterns: [/cell\s*(cycle|division|the\s*unit|biology)/i, /mitosis/i, /meiosis/i] },
  { chapter: 'Genetics & Evolution', subject: 'Biology', patterns: [/genetics/i, /inheritance/i, /molecular\s*basis/i, /evolution/i, /mendel/i, /\bdna\b/i] },
  { chapter: 'Human Physiology', subject: 'Biology', patterns: [/human\s*physiology/i, /digestion/i, /breathing/i, /circulation/i, /excretory/i, /neural\s*control/i, /locomotion/i] },
  { chapter: 'Plant Physiology', subject: 'Biology', patterns: [/plant\s*physiology/i, /photosynthesis/i, /respiration\s*in\s*plants/i, /plant\s*growth/i] },
  { chapter: 'Reproduction', subject: 'Biology', patterns: [/reproduction/i, /reproductive\s*health/i, /gametogenesis/i] },
  { chapter: 'Biotechnology', subject: 'Biology', patterns: [/biotech/i, /recombinant/i, /\bpcr\b/i] },
  { chapter: 'Ecology', subject: 'Biology', patterns: [/ecology/i, /ecosystem/i, /biodiversity/i, /organism\s*and\s*population/i] },
  { chapter: 'Diversity & Classification', subject: 'Biology', patterns: [/biological\s*classification/i, /plant\s*kingdom/i, /animal\s*kingdom/i, /living\s*world/i, /morphology/i, /anatomy/i] }
];

export function decodeXmlEntities(text = '') {
  return text
    .replace(/&amp;/g, '&')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&#39;|&apos;/g, "'")
    .replace(/&#(\d+);/g, (_, dec) => String.fromCodePoint(Number(dec)))
    .replace(/&#x([0-9a-fA-F]+);/g, (_, hex) => String.fromCodePoint(parseInt(hex, 16)));
}

export function tagVideo(title, fallbackSubject = 'Mixed') {
  for (const rule of CHAPTER_RULES) {
    if (rule.patterns.some(pattern => pattern.test(title))) {
      return { subject: rule.subject, chapter: rule.chapter };
    }
  }
  return { subject: fallbackSubject, chapter: 'Other' };
}

export function parseRssFeed(xml, channel) {
  const entries = [];
  const entryRegex = /<entry>([\s\S]*?)<\/entry>/g;
  let match;
  while ((match = entryRegex.exec(xml)) !== null) {
    const block = match[1];
    const idMatch = /<yt:videoId>([^<]+)<\/yt:videoId>/.exec(block);
    const titleMatch = /<title>([\s\S]*?)<\/title>/.exec(block);
    const publishedMatch = /<published>([^<]+)<\/published>/.exec(block);
    const linkMatch = /<link[^>]+href="([^"]+)"/.exec(block);
    if (!idMatch || !titleMatch) continue;
    const id = idMatch[1].trim();
    const title = decodeXmlEntities(titleMatch[1].trim());
    const publishedAt = publishedMatch ? publishedMatch[1].trim() : '';
    const href = linkMatch ? linkMatch[1] : '';
    if (href.includes('/shorts/') || isBlockedTitle(title)) continue;
    entries.push({
      id,
      snippet: { channelId: channel.id, title, publishedAt },
      contentDetails: { duration: null },
      isRss: true
    });
  }
  return entries;
}

export function buildCatalog(channels, rawVideos, generatedAt = new Date().toISOString()) {
  const channelMap = new Map(channels.map(channel => [channel.id, channel]));
  const seenIds = new Set();
  const videos = rawVideos.flatMap(video => {
    if (!video?.id || seenIds.has(video.id)) return [];
    const channelId = video.snippet?.channelId;
    const channel = channelMap.get(channelId);
    if (!channel) return [];
    const durationSec = video.isRss ? 0 : parseDuration(video.contentDetails?.duration);
    if (!video.isRss && durationSec > 0 && durationSec < SHORT_LIMIT_SEC) return [];
    if (!video.isRss && durationSec === 0 && video.contentDetails?.duration) return [];
    if (isBlockedTitle(video.snippet?.title)) return [];
    seenIds.add(video.id);
    const { subject, chapter } = tagVideo(video.snippet.title, channel.subject);
    return [{
      id: video.id,
      title: video.snippet.title,
      channelId,
      durationSec,
      publishedAt: video.snippet.publishedAt,
      subject,
      chapter,
      language: channel.language || 'en',
      tags: ['jee', 'neet', 'study']
    }];
  });
  const indexed = videos.map((v, idx) => ({ v, idx }));
  indexed.sort((a, b) => {
    const otherDiff = (a.v.chapter === 'Other' ? 1 : 0) - (b.v.chapter === 'Other' ? 1 : 0);
    if (otherDiff !== 0) return otherDiff;
    if (a.v.subject === b.v.subject && a.v.chapter === b.v.chapter) {
      const scoreDiff = lectureScore(b.v.title) - lectureScore(a.v.title);
      if (scoreDiff !== 0) return scoreDiff;
      return String(b.v.publishedAt || '').localeCompare(String(a.v.publishedAt || ''));
    }
    return a.idx - b.idx;
  });
  const sorted = indexed.map(item => item.v);
  const matched = sorted.filter(v => v.chapter !== 'Other');
  const other = sorted.filter(v => v.chapter === 'Other');
  const cappedOther = matched.length >= 20 ? other.slice(0, Math.floor(matched.length * 0.35)) : other;
  return { version: 1, generatedAt, channels, videos: [...matched, ...cappedOther] };
}

async function api(path, params, key) {
  const url = new URL(`${API}/${path}`);
  for (const [name, value] of Object.entries({ ...params, key })) url.searchParams.set(name, value);
  const response = await fetch(url);
  if (!response.ok) throw new Error(`YouTube API ${path} failed (${response.status}): ${await response.text()}`);
  return response.json();
}

export async function generateCatalogFromRss({ channels, fetchImpl = fetch, now = () => new Date() }) {
  const rawVideos = [];
  for (const channel of channels) {
    const feedUrls = [`${RSS_BASE}?channel_id=${encodeURIComponent(channel.id)}`];
    if (Array.isArray(channel.playlists)) {
      for (const pl of channel.playlists) {
        feedUrls.push(`${RSS_BASE}?playlist_id=${encodeURIComponent(pl)}`);
      }
    }
    for (const url of feedUrls) {
      try {
        const response = await fetchImpl(url, {
          headers: { 'User-Agent': 'LOCKED-IN-Study-CatalogBuilder/1.0' }
        });
        if (!response.ok) {
          console.warn(`RSS fetch skipped for ${channel.name} (${url}): HTTP ${response.status}`);
          continue;
        }
        const xml = await response.text();
        rawVideos.push(...parseRssFeed(xml, channel));
      } catch (error) {
        console.warn(`RSS fetch failed for ${channel.name} (${url}): ${error.message}`);
      }
    }
  }
  return buildCatalog(channels, rawVideos, now().toISOString());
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

export function parseSourceArg(argv = process.argv.slice(2)) {
  const sourceFlag = argv.find(arg => arg.startsWith('--source='));
  const source = sourceFlag ? sourceFlag.split('=')[1] : 'rss';
  if (source !== 'rss' && source !== 'api') {
    throw new Error(`Unsupported --source=${source}. Use --source=rss or --source=api.`);
  }
  return source;
}

const FIRESTORE_CHANNELS_URL =
  'https://firestore.googleapis.com/v1/projects/my-study-project-c37cd/databases/(default)/documents/youtube_channels?pageSize=200';

export async function fetchRemoteChannels(fetchImpl = fetch) {
  try {
    const response = await fetchImpl(FIRESTORE_CHANNELS_URL, {
      headers: { Accept: 'application/json' }
    });
    if (!response.ok) return [];
    const data = await response.json();
    const docs = Array.isArray(data.documents) ? data.documents : [];
    return docs
      .map(doc => {
        const f = doc.fields || {};
        const id = (doc.name || '').split('/').pop() || f.id?.stringValue || '';
        if (!id) return null;
        return {
          id,
          name: f.name?.stringValue || id,
          subject: f.subject?.stringValue || 'Mixed',
          language: f.language?.stringValue || 'en'
        };
      })
      .filter(Boolean);
  } catch {
    return [];
  }
}

export function mergeChannels(bundledChannels = [], remoteChannels = []) {
  const byId = new Map();
  for (const ch of bundledChannels) {
    if (ch?.id) byId.set(ch.id, ch);
  }
  for (const ch of remoteChannels) {
    if (ch?.id) byId.set(ch.id, { ...(byId.get(ch.id) || {}), ...ch });
  }
  return [...byId.values()];
}

async function main() {
  const source = parseSourceArg();
  const input = JSON.parse(await readFile(resolve(root, 'data/youtube-channels.json'), 'utf8'));
  if (!Array.isArray(input.channels)) throw new Error('data/youtube-channels.json must contain a channels array.');
  const remoteChannels = await fetchRemoteChannels();
  const mergedChannels = mergeChannels(input.channels, remoteChannels);

  let catalog;
  if (source === 'api') {
    const key = process.env.YOUTUBE_API_KEY;
    if (!key) throw new Error('Set YOUTUBE_API_KEY before running with --source=api.');
    catalog = await generateCatalog({ key, channels: mergedChannels });
  } else {
    catalog = await generateCatalogFromRss({ channels: mergedChannels });
  }

  const json = `${JSON.stringify(catalog, null, 2)}\n`;
  await writeFile(resolve(root, 'data/youtube-catalog.json'), json);
  await writeFile(resolve(root, 'data/youtube-catalog.version.json'), `${JSON.stringify({ version: catalog.version }, null, 2)}\n`);
  console.log(`Wrote ${catalog.videos.length} videos from ${catalog.channels.length} channels (${source}) to data/youtube-catalog.json`);
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  main().catch(error => { console.error(error.message); process.exitCode = 1; });
}
