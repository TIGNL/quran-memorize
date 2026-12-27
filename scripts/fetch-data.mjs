// Build quran.json for the app.
// Sources: mp3quran.net (audio + ayah/word timings) and King Fahd Complex text
// (hafs-words.json from the voltarostudio dataset on Hugging Face).
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { execFileSync } from 'node:child_process';

const RECITER_CODE = 'mahmoud-husary/r1';
const AUDIO_BASE = `https://cdn.mp3quran.net/audio/${RECITER_CODE}/`;
const API_BASE = `https://api.mp3quran.net/v4/recitations/${RECITER_CODE}`;
const WORDS_URL =
  'https://huggingface.co/datasets/voltarostudio/quran-word-timings-mp3quran/resolve/main/hafs-words.json';
const FFMPEG = process.env.FFMPEG || 'ffmpeg';
const FFPROBE = process.env.FFPROBE || 'ffprobe';

// Short surahs (15 ayahs or fewer): name by surah number.
const SURAH_NAMES = {
  1: 'الفاتحة',
  60: 'الممتحنة', 61: 'الصف', 62: 'الجمعة', 63: 'المنافقون', 65: 'الطلاق', 66: 'التحريم',
  91: 'الشمس', 93: 'الضحى', 94: 'الشرح', 95: 'التين', 97: 'القدر', 98: 'البينة',
  99: 'الزلزلة', 100: 'العاديات', 101: 'القارعة', 102: 'التكاثر', 103: 'العصر',
  104: 'الهمزة', 105: 'الفيل', 106: 'قريش', 107: 'الماعون', 108: 'الكوثر',
  109: 'الكافرون', 110: 'النصر', 111: 'المسد', 112: 'الإخلاص', 113: 'الفلق', 114: 'الناس',
};

// Ayat al-Kursi (2:255) is recited in ten phrases. Each phrase is given by its
// first and last word in 2:255 (King Fahd word list, 1-based).
const KURSI_PHRASES = [
  [1, 5], [6, 7], [8, 12], [13, 19], [20, 26],
  [27, 32], [33, 40], [41, 44], [45, 47], [48, 50],
];

const AR_DIGITS = '٠١٢٣٤٥٦٧٨٩';
function ar(n) {
  return String(n).replace(/\d/g, (d) => AR_DIGITS[Number(d)]);
}

function pad(n, len) {
  return String(n).padStart(len, '0');
}

function surahAudio(surah) {
  return `${AUDIO_BASE}${pad(surah, 3)}.mp3`;
}

async function getBuffer(url, headers = {}, attempts = 4) {
  for (let attempt = 1; attempt <= attempts; attempt++) {
    try {
      const res = await fetch(url, { headers });
      if (!res.ok) throw new Error(`HTTP ${res.status} ${url}`);
      return Buffer.from(await res.arrayBuffer());
    } catch (err) {
      if (attempt === attempts) throw err;
      await new Promise((r) => setTimeout(r, 1000 * attempt));
    }
  }
}

async function getJson(url) {
  return JSON.parse((await getBuffer(url)).toString('utf8'));
}

async function fetchAyahTimings(surah) {
  const json = await getJson(`${API_BASE}/surahs/${surah}/ayah-timings`);
  const data = json && json.data;
  if (!data || !data.complete || !Array.isArray(data.ayahs)) {
    throw new Error(`ayah timings missing for surah ${surah}`);
  }
  return data.ayahs;
}

async function fetchWordTimings(surah) {
  const json = await getJson(`${API_BASE}/surahs/${surah}/word-timings`);
  const data = json && json.data;
  if (!data || !Array.isArray(data.words)) {
    throw new Error(`word timings missing for surah ${surah}`);
  }
  return data.words;
}

// Word timings rows: [ayah, wordIndex (1-based), startMs, endMs].
function wordTimingsForSurah(rows) {
  const out = new Map();
  for (const [ayah, idx, start, end] of rows) {
    if (!out.has(ayah)) out.set(ayah, []);
    out.get(ayah)[idx - 1] = [start, end];
  }
  return out;
}

// Timings for each displayed word of an ayah: [[startMs, endMs], ...].
// kfParts holds the King Fahd words, each split into its plain parts (a few
// words carry a mark such as "۞" with a space). Parts before the last one are
// untimed and stored as [-1, -1], as are the basmala prefix words. When the
// timing word split differs from the King Fahd word list, the ayah time is
// spread over the words by length.
function alignWordTimings(surah, ayah, kfParts, mp, prefixCount) {
  const out = [];
  for (let i = 0; i < prefixCount; i++) out.push([-1, -1]);
  if (mp.length === 0) throw new Error(`word timings missing for ${surah}:${ayah}`);
  for (const w of mp) {
    if (!(w[1] > w[0])) throw new Error(`bad word timing for ${surah}:${ayah}`);
  }
  const wordTimes = [];
  if (mp.length === kfParts.length) {
    for (const w of mp) wordTimes.push([w[0], w[1]]);
  } else {
    console.log(`word split differs for ${surah}:${ayah}: text ${kfParts.length}, timings ${mp.length}`);
    const weights = kfParts.map((p) => Math.max(1, p.join(' ').length));
    const total = weights.reduce((a, b) => a + b, 0);
    const timeAt = (f) => {
      const x = Math.min(1, Math.max(0, f)) * mp.length;
      const i = Math.floor(x);
      if (i >= mp.length) return mp[mp.length - 1][1];
      return Math.round(mp[i][0] + (mp[i][1] - mp[i][0]) * (x - i));
    };
    let acc = 0;
    for (let i = 0; i < kfParts.length; i++) {
      const start = timeAt(acc / total);
      acc += weights[i];
      let end = timeAt(acc / total);
      if (end <= start) end = start + 1;
      wordTimes.push([start, end]);
    }
  }
  for (let i = 0; i < kfParts.length; i++) {
    for (let k = 0; k < kfParts[i].length - 1; k++) out.push([-1, -1]);
    out.push(wordTimes[i]);
  }
  return out;
}

function plainParts(word) {
  return word.split(/\s+/).filter(Boolean);
}

function ayahText(words, surah, ayah) {
  const list = words[`${surah}:${ayah}`];
  if (!list || list.length === 0) throw new Error(`text missing for ${surah}:${ayah}`);
  return list.map((w) => w[1]).join(' ');
}

// Timings rows: surah 1 starts at row 1 (the basmala is ayah 1). Other surahs
// have a row 0 for the basmala, then rows 1..N for the ayahs.
function timingsForSurah(surah, rows, ayahCount) {
  const out = new Map();
  for (const [n, start, end] of rows) {
    if (surah === 1 || n >= 1) out.set(n, { startMs: start, endMs: end });
  }
  for (let i = 1; i <= ayahCount; i++) {
    const t = out.get(i);
    if (!t || !(t.endMs > t.startMs)) throw new Error(`bad timings for ${surah}:${i}`);
  }
  return out;
}

// King Fahd text for 2:255, split into the ten recited phrases.
function kursiPhraseTexts(words) {
  const list = words['2:255'];
  if (!list || list.length !== 50) throw new Error(`unexpected 2:255 word count: ${list && list.length}`);
  return KURSI_PHRASES.map(([a, b]) => list.slice(a - 1, b).map((w) => w[1]).join(' '));
}

// Cut 2:255 out of the full al-Baqarah file on mp3quran. The file is CBR 128
// kbps (16 bytes per ms of audio), so only the needed byte range is fetched.
async function buildKursiClip(wordTimingsAyah255) {
  const url = surahAudio(2);
  const head = await getBuffer(url, { Range: 'bytes=0-255' });
  let audioStart = 0;
  if (head.subarray(0, 3).toString('latin1') === 'ID3') {
    const h = head.subarray(0, 10);
    const tagSize = ((h[6] & 0x7f) << 21) | ((h[7] & 0x7f) << 14) | ((h[8] & 0x7f) << 7) | (h[9] & 0x7f);
    audioStart = 10 + tagSize;
  }
  const BYTES_PER_MS = 16.0; // 128 kbps CBR
  const words = wordTimingsAyah255;
  const cutStartMs = Math.floor(words[0][2] - 800);
  const cutEndMs = Math.ceil(words[words.length - 1][3] + 800);
  const padMs = 3000;
  const b0 = Math.max(audioStart, audioStart + Math.floor((cutStartMs - padMs) * BYTES_PER_MS) - 64);
  const b1 = audioStart + Math.ceil((cutEndMs + padMs) * BYTES_PER_MS) + 64;
  const part = await getBuffer(url, { Range: `bytes=${b0}-${b1}` });
  const partOffsetMs = (b0 - audioStart) / BYTES_PER_MS;
  const ss = cutStartMs / 1000 - partOffsetMs / 1000;
  const dur = (cutEndMs - cutStartMs) / 1000;

  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'qurani-'));
  const partFile = path.join(tmpDir, 'part.mp3');
  const outFile = path.join(tmpDir, 'kursi.mp3');
  fs.writeFileSync(partFile, part);
  execFileSync(FFMPEG, [
    '-y', '-hide_banner', '-loglevel', 'error',
    '-i', partFile, '-ss', String(ss), '-t', String(dur),
    '-vn', '-map', '0:a:0', '-c:a', 'libmp3lame', '-b:a', '128k', '-ar', '44100', '-ac', '1',
    outFile,
  ], { stdio: 'inherit' });

  const probe = execFileSync(FFPROBE, [
    '-v', 'error', '-show_entries', 'format=duration', '-of', 'default=nw=1:nk=1', outFile,
  ]).toString();
  const got = Number(probe);
  if (!(Math.abs(got - dur) < 0.2)) throw new Error(`kursi clip duration ${got} != ${dur}`);

  const asset = 'app/src/main/assets/audio/kursi.mp3';
  fs.mkdirSync(path.dirname(asset), { recursive: true });
  fs.copyFileSync(outFile, asset);
  fs.rmSync(tmpDir, { recursive: true, force: true });
  console.log(`kursi clip: ${cutEndMs - cutStartMs} ms, ${fs.statSync(asset).size} bytes`);
  return { cutStartMs, cutEndMs };
}

const words = await getJson(WORDS_URL);
if (!words['1:1'] || !words['2:255']) throw new Error('unexpected words file');

const basmalaText = ayahText(words, 1, 1);
const basmalaWords = words['1:1'].map((w) => w[1]);

// ---------- Short surahs ----------

const surahs = [];
for (const key of Object.keys(SURAH_NAMES)) {
  const surah = Number(key);
  const ayahCount = Object.keys(words).filter((k) => k.startsWith(`${surah}:`)).length;
  if (ayahCount === 0) throw new Error(`no text for surah ${surah}`);
  const rows = await fetchAyahTimings(surah);
  const timings = timingsForSurah(surah, rows, ayahCount);
  const wordTimings = wordTimingsForSurah(await fetchWordTimings(surah));
  const ayahs = [];
  for (let n = 1; n <= ayahCount; n++) {
    const kfWords = words[`${surah}:${n}`];
    if (!kfWords || kfWords.length === 0) throw new Error(`text missing for ${surah}:${n}`);
    const kfParts = kfWords.map((w) => plainParts(w[1]));
    const prefix = (surah !== 1 && n === 1 ? basmalaWords : []).flatMap(plainParts);
    const text = [...prefix, ...kfParts.flat()].join(' ');
    const t = timings.get(n);
    const w = alignWordTimings(surah, n, kfParts, wordTimings.get(n) || [], prefix.length);
    ayahs.push({ n, text, startMs: t.startMs, endMs: t.endMs, w });
  }
  surahs.push({ surah, name: SURAH_NAMES[surah], audio: surahAudio(surah), ayahs });
  console.log(`surah ${surah} ${SURAH_NAMES[surah]}: ${ayahCount} ayahs`);
}

// ---------- Ayat al-Kursi ----------

const baqarahWords = await fetchWordTimings(2);
const kursiWords = baqarahWords.filter((w) => w[0] === 255).sort((a, b) => a[1] - b[1]);
const kursiPhraseText = kursiPhraseTexts(words);
if (kursiWords.length !== 50) throw new Error(`unexpected 2:255 word timings: ${kursiWords.length}`);

const { cutStartMs } = await buildKursiClip(kursiWords);
const kursiAudio = 'asset:///audio/kursi.mp3';
const kursiAyahs = KURSI_PHRASES.map(([a, b], i) => {
  const first = kursiWords[a - 1];
  const last = kursiWords[b - 1];
  const prevEnd = a > 1 ? kursiWords[a - 2][3] : null;
  const nextStart = b < 50 ? kursiWords[b][2] : null;
  const segStart = first[2];
  const segEnd = last[3];
  const clipStart = prevEnd !== null && segStart - prevEnd < 150 ? segStart : segStart - 80;
  const clipEnd = nextStart !== null ? Math.min(segEnd + 250, nextStart - 40) : segEnd + 300;
  if (!(clipEnd > clipStart) || clipStart < cutStartMs) {
    throw new Error(`bad kursi clip for phrase ${i + 1}`);
  }
  // Word times inside the bundled clip.
  const w = kursiWords.slice(a - 1, b).map((word) => [
    Math.max(0, word[2] - cutStartMs - (clipStart - cutStartMs)),
    Math.max(1, word[3] - cutStartMs - (clipStart - cutStartMs)),
  ]);
  return {
    n: i + 1,
    text: kursiPhraseText[i],
    audio: kursiAudio,
    clipStartMs: clipStart - cutStartMs,
    clipEndMs: clipEnd - cutStartMs,
    w,
  };
});

const data = {
  reciter: 'محمود خليل الحصري — المرتل',
  audioBase: AUDIO_BASE,
  ayahs: {
    items: [
      {
        id: 'kursi',
        title: 'آية الكرسي',
        surah: 2,
        ayah: 255,
        subtitle: `البقرة آ ${ar(255)}`,
        previewSeconds: 20,
        ayahs: kursiAyahs,
      },
    ],
  },
  surahs,
};

const out = JSON.stringify(data, null, 1);
const targets = ['data/quran.json', 'app/src/main/assets/quran.json'];
for (const t of targets) {
  fs.mkdirSync(path.dirname(t), { recursive: true });
  fs.writeFileSync(t, out, 'utf8');
}
console.log('wrote', targets.join(', '), out.length, 'bytes');
