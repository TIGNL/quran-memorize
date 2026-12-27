// Build quran.json for the app.
// Sources: mp3quran.net (audio + ayah/word timings) and King Fahd Complex text
// (hafs-words.json from the voltarostudio dataset on Hugging Face).
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { execFileSync } from 'node:child_process';

const WORDS_URL =
  'https://huggingface.co/datasets/voltarostudio/quran-word-timings-mp3quran/resolve/main/hafs-words.json';
const FFMPEG = process.env.FFMPEG || 'ffmpeg';
const FFPROBE = process.env.FFPROBE || 'ffprobe';

// Reciters offered by the app. The first one is the default.
const RECITERS = [
  {
    id: 'murattal',
    name: 'محمود خليل الحصري — المرتل',
    apiBase: 'https://api.mp3quran.net/v4/recitations/mahmoud-husary/r1',
    audioBase: 'https://cdn.mp3quran.net/audio/mahmoud-husary/r1/',
    kursiAsset: 'app/src/main/assets/audio/kursi.mp3',
    basmalaAsset: 'app/src/main/assets/audio/basmala.mp3',
  },
  {
    id: 'muallim',
    name: 'محمود خليل الحصري — المصحف المعلم',
    apiBase: 'https://api.mp3quran.net/v4/recitations/mahmoud-husary/r6',
    audioBase: 'https://server13.mp3quran.net/husr/Almusshaf-Al-Mo-lim/',
    kursiAsset: 'app/src/main/assets/audio/kursi_muallim.mp3',
    basmalaAsset: 'app/src/main/assets/audio/basmala_muallim.mp3',
  },
];

// Short surahs (15 ayahs or fewer): name by surah number.
const SURAH_NAMES = {
  1: 'الفاتحة',
  91: 'الشمس', 93: 'الضحى', 94: 'الشرح', 95: 'التين', 97: 'القدر', 98: 'البينة',
  99: 'الزلزلة', 100: 'العاديات', 101: 'القارعة', 102: 'التكاثر', 103: 'العصر',
  104: 'الهمزة', 105: 'الفيل', 106: 'قريش', 107: 'الماعون', 108: 'الكوثر',
  109: 'الكافرون', 110: 'النصر', 111: 'المسد', 112: 'الإخلاص', 113: 'الفلق', 114: 'الناس',
};

// Ayat al-Kursi (2:255) phrases, each given by its first and last word in
// 2:255 (King Fahd word list, 1-based). The muallim stops at ten phrases.
const MUALLIM_KURSI_PHRASES = [
  [1, 5], [6, 7], [8, 12], [13, 19], [20, 26],
  [27, 32], [33, 40], [41, 44], [45, 47], [48, 50],
];

// The murattal stops at six places, so his 2:255 is seven phrases. The word
// timings are continuous at these stops, so the cut points come from the real
// silence in his recording (ms from the start of his Kursi clip).
const MURATTAL_KURSI_PHRASES = [
  [1, 7], [8, 12], [13, 19], [20, 26], [27, 40], [41, 47], [48, 50],
];
const MURATTAL_KURSI_CUTS_MS = [720, 9235, 15620, 21330, 30220, 46205, 55655, 60584];

// A real stop of the reciter (a gap of 500 ms or more between two words)
// starts a new piece.
const PAUSE_SPLIT_MS = 500;

const AR_DIGITS = '٠١٢٣٤٥٦٧٨٩';
function ar(n) {
  return String(n).replace(/\d/g, (d) => AR_DIGITS[Number(d)]);
}

function pad(n, len) {
  return String(n).padStart(len, '0');
}

function surahAudio(reciter, surah) {
  return `${reciter.audioBase}${pad(surah, 3)}.mp3`;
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

async function fetchAyahTimings(reciter, surah) {
  const json = await getJson(`${reciter.apiBase}/surahs/${surah}/ayah-timings`);
  const data = json && json.data;
  if (!data || !data.complete || !Array.isArray(data.ayahs)) {
    throw new Error(`ayah timings missing for ${reciter.id} surah ${surah}`);
  }
  return data.ayahs;
}

async function fetchWordTimings(reciter, surah) {
  const json = await getJson(`${reciter.apiBase}/surahs/${surah}/word-timings`);
  const data = json && json.data;
  if (!data || !Array.isArray(data.words)) {
    throw new Error(`word timings missing for ${reciter.id} surah ${surah}`);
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
// spread over the words by length. A word that starts before the previous one
// ends is moved to start when the previous one ends.
function alignWordTimings(reciter, surah, ayah, kfParts, mp, prefixCount) {
  const out = [];
  for (let i = 0; i < prefixCount; i++) out.push([-1, -1]);
  if (mp.length === 0) throw new Error(`word timings missing for ${reciter.id} ${surah}:${ayah}`);
  for (const w of mp) {
    if (!(w[1] > w[0])) throw new Error(`bad word timing for ${reciter.id} ${surah}:${ayah}`);
  }
  const wordTimes = [];
  if (mp.length === kfParts.length) {
    let prevEnd = -1;
    for (const w of mp) {
      let start = w[0];
      let end = w[1];
      if (start < prevEnd) start = prevEnd;
      if (end <= start) end = start + 1;
      wordTimes.push([start, end]);
      prevEnd = end;
    }
  } else {
    console.log(`word split differs for ${reciter.id} ${surah}:${ayah}: text ${kfParts.length}, timings ${mp.length}`);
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
function timingsForSurah(reciter, surah, rows, ayahCount) {
  const out = new Map();
  for (const [n, start, end] of rows) {
    if (surah === 1 || n >= 1) out.set(n, { startMs: start, endMs: end });
  }
  for (let i = 1; i <= ayahCount; i++) {
    const t = out.get(i);
    if (!t || !(t.endMs > t.startMs)) throw new Error(`bad timings for ${reciter.id} ${surah}:${i}`);
  }
  return out;
}

// King Fahd text for 2:255, split into the given phrases.
function kursiPhraseTexts(phrases, words) {
  const list = words['2:255'];
  if (!list || list.length !== 50) throw new Error(`unexpected 2:255 word count: ${list && list.length}`);
  return phrases.map(([a, b]) => list.slice(a - 1, b).map((w) => w[1]).join(' '));
}

// Overlapping word timings: move the start of a word to the end of the word
// before it.
function fixOverlaps(list) {
  for (let k = 1; k < list.length; k++) {
    if (list[k][2] < list[k - 1][3]) list[k][2] = list[k - 1][3];
    if (list[k][3] <= list[k][2]) list[k][3] = list[k][2] + 1;
  }
  return list;
}

// Split one ayah at the real stops of the reciter (a gap of PAUSE_SPLIT_MS or
// more between two timed words). Untimed word parts stay with the timed word
// after them. Each piece keeps the ayah number and absolute file times.
function splitAyahPieces(reciter, surah, ayah, parts, words, startMs, endMs, extra) {
  if (parts.length !== words.length) {
    throw new Error(`word list mismatch for ${reciter.id} ${surah}:${ayah}`);
  }
  const timed = [];
  for (let i = 0; i < words.length; i++) if (words[i][0] >= 0) timed.push(i);
  if (timed.length === 0) throw new Error(`no word timings for ${reciter.id} ${surah}:${ayah}`);
  const starts = [0];
  for (let k = 1; k < timed.length; k++) {
    const gap = words[timed[k]][0] - words[timed[k - 1]][1];
    if (gap >= PAUSE_SPLIT_MS) starts.push(timed[k - 1] + 1);
  }
  const pieces = [];
  for (let p = 0; p < starts.length; p++) {
    const a = starts[p];
    const b = p + 1 < starts.length ? starts[p + 1] : parts.length;
    const slice = words.slice(a, b);
    const ts = slice.filter((w) => w[0] >= 0);
    const last = p + 1 === starts.length;
    const pieceStart = ts[0][0];
    const pieceEnd = last ? Math.max(endMs, ts[ts.length - 1][1]) : ts[ts.length - 1][1];
    if (!(pieceEnd > pieceStart)) throw new Error(`bad piece for ${reciter.id} ${surah}:${ayah}`);
    pieces.push({
      n: ayah,
      text: parts.slice(a, b).join(' '),
      startMs: pieceStart,
      endMs: pieceEnd,
      w: slice,
      ...extra,
    });
  }
  return pieces;
}

function tmpDir() {
  return fs.mkdtempSync(path.join(os.tmpdir(), 'qurani-'));
}

function probeDurationMs(file) {
  const probe = execFileSync(FFPROBE, [
    '-v', 'error', '-show_entries', 'format=duration', '-of', 'default=nw=1:nk=1', file,
  ]).toString();
  return Number(probe) * 1000;
}

// Cut 2:255 out of the full al-Baqarah file on mp3quran. The file is CBR 128
// kbps (16 bytes per ms of audio), so only the needed byte range is fetched.
async function buildKursiClip(reciter, wordTimingsAyah255) {
  const url = surahAudio(reciter, 2);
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

  const tmp = tmpDir();
  const partFile = path.join(tmp, 'part.mp3');
  const outFile = path.join(tmp, 'kursi.mp3');
  fs.writeFileSync(partFile, part);
  execFileSync(FFMPEG, [
    '-y', '-hide_banner', '-loglevel', 'error',
    '-i', partFile, '-ss', String(ss), '-t', String(dur),
    '-vn', '-map', '0:a:0', '-c:a', 'libmp3lame', '-b:a', '128k', '-ar', '44100', '-ac', '1',
    outFile,
  ], { stdio: 'inherit' });

  const got = probeDurationMs(outFile);
  if (!(Math.abs(got - dur * 1000) < 200)) throw new Error(`kursi clip duration ${got} != ${dur * 1000}`);

  const asset = reciter.kursiAsset;
  fs.mkdirSync(path.dirname(asset), { recursive: true });
  fs.copyFileSync(outFile, asset);
  fs.rmSync(tmp, { recursive: true, force: true });
  console.log(`kursi clip (${reciter.id}): ${cutEndMs - cutStartMs} ms, ${fs.statSync(asset).size} bytes`);
  return { cutStartMs, cutEndMs };
}

// Cut the reciter's basmala out of his Fatiha recording and save it as an
// asset clip. Returns the clip duration in ms.
async function buildBasmalaClip(reciter, startMs, endMs) {
  const url = surahAudio(reciter, 1);
  const tmp = tmpDir();
  const srcFile = path.join(tmp, '001.mp3');
  const outFile = path.join(tmp, 'basmala.mp3');
  fs.writeFileSync(srcFile, await getBuffer(url));
  const dur = (endMs - startMs) / 1000;
  execFileSync(FFMPEG, [
    '-y', '-hide_banner', '-loglevel', 'error',
    '-i', srcFile, '-ss', String(startMs / 1000), '-t', String(dur),
    '-vn', '-map', '0:a:0', '-c:a', 'libmp3lame', '-b:a', '128k', '-ar', '44100', '-ac', '1',
    outFile,
  ], { stdio: 'inherit' });
  const got = probeDurationMs(outFile);
  if (!(Math.abs(got - dur * 1000) < 200)) throw new Error(`basmala clip duration ${got} != ${dur * 1000}`);
  const asset = reciter.basmalaAsset;
  fs.mkdirSync(path.dirname(asset), { recursive: true });
  fs.copyFileSync(outFile, asset);
  fs.rmSync(tmp, { recursive: true, force: true });
  console.log(`basmala clip (${reciter.id}): ${endMs - startMs} ms, ${fs.statSync(asset).size} bytes`);
  return Math.round(got);
}

const words = await getJson(WORDS_URL);
if (!words['1:1'] || !words['2:255']) throw new Error('unexpected words file');

async function buildReciter(reciter) {
  console.log(`--- ${reciter.id}: ${reciter.name} ---`);

  // ---------- Short surahs ----------

  const surahs = [];
  let fatihaBasmala = null;
  for (const key of Object.keys(SURAH_NAMES)) {
    const surah = Number(key);
    const ayahCount = Object.keys(words).filter((k) => k.startsWith(`${surah}:`)).length;
    if (ayahCount === 0) throw new Error(`no text for surah ${surah}`);
    const rows = await fetchAyahTimings(reciter, surah);
    const timings = timingsForSurah(reciter, surah, rows, ayahCount);
    const wordTimings = wordTimingsForSurah(await fetchWordTimings(reciter, surah));
    const ayahs = [];
    for (let n = 1; n <= ayahCount; n++) {
      const kfWords = words[`${surah}:${n}`];
      if (!kfWords || kfWords.length === 0) throw new Error(`text missing for ${surah}:${n}`);
      const kfParts = kfWords.map((w) => plainParts(w[1]));
      const parts = kfParts.flat();
      const t = timings.get(n);
      const w = alignWordTimings(reciter, surah, n, kfParts, wordTimings.get(n) || [], 0);
      // In al-Fatiha the basmala is ayah 1; no pause follows it.
      const extra = surah === 1 && n === 1 ? { noGap: true } : {};
      ayahs.push(...splitAyahPieces(reciter, surah, n, parts, w, t.startMs, t.endMs, extra));
      if (surah === 1 && n === 1) {
        const cutStart = Math.max(0, t.startMs - 80);
        const nextStart = timings.get(2)?.startMs ?? Infinity;
        const cutEnd = Math.min(t.endMs + 80, nextStart - 10);
        if (!(cutEnd > cutStart)) throw new Error(`bad basmala range for ${reciter.id}`);
        fatihaBasmala = { cutStart, cutEnd, words: w, text: parts.join(' ') };
      }
    }
    surahs.push({ surah, name: SURAH_NAMES[surah], ayahCount, audio: surahAudio(reciter, surah), ayahs });
    console.log(`${reciter.id} surah ${surah} ${SURAH_NAMES[surah]}: ${ayahCount} ayahs, ${ayahs.length} pieces`);
  }

  // ---------- Basmala ----------

  const basmalaMs = await buildBasmalaClip(reciter, fatihaBasmala.cutStart, fatihaBasmala.cutEnd);
  const basmalaWords = fatihaBasmala.words.map(([s, e]) => [
    Math.max(0, s - fatihaBasmala.cutStart),
    Math.max(1, e - fatihaBasmala.cutStart),
  ]);
  const basmala = {
    n: 0,
    text: fatihaBasmala.text,
    audio: `asset:///audio/${path.basename(reciter.basmalaAsset)}`,
    clipStartMs: 0,
    clipEndMs: basmalaMs,
    w: basmalaWords,
  };

  // ---------- Ayat al-Kursi ----------

  const baqarahWords = await fetchWordTimings(reciter, 2);
  const kursiWords = fixOverlaps(baqarahWords.filter((w) => w[0] === 255).sort((a, b) => a[1] - b[1]));
  if (kursiWords.length !== 50) {
    throw new Error(`unexpected 2:255 word timings for ${reciter.id}: ${kursiWords.length}`);
  }

  const phrases = reciter.id === 'murattal' ? MURATTAL_KURSI_PHRASES : MUALLIM_KURSI_PHRASES;
  const phraseText = kursiPhraseTexts(phrases, words);
  const { cutStartMs, cutEndMs } = await buildKursiClip(reciter, kursiWords);
  const clipDur = cutEndMs - cutStartMs;
  const kursiAudio = `asset:///audio/${path.basename(reciter.kursiAsset)}`;
  const kursiAyahs = phrases.map(([a, b], i) => {
    const first = kursiWords[a - 1];
    const last = kursiWords[b - 1];
    const prevEnd = a > 1 ? kursiWords[a - 2][3] : null;
    const nextStart = b < 50 ? kursiWords[b][2] : null;
    const segStart = first[2];
    const segEnd = last[3];
    let clipStart;
    let clipEnd;
    if (reciter.id === 'murattal') {
      clipStart = MURATTAL_KURSI_CUTS_MS[i];
      clipEnd = Math.min(MURATTAL_KURSI_CUTS_MS[i + 1], clipDur);
    } else {
      const segStartRel = segStart - cutStartMs;
      const segEndRel = segEnd - cutStartMs;
      const prevEndRel = prevEnd !== null ? prevEnd - cutStartMs : null;
      const nextStartRel = nextStart !== null ? nextStart - cutStartMs : null;
      clipStart = prevEndRel !== null && segStartRel - prevEndRel < 150 ? segStartRel : segStartRel - 80;
      clipEnd = nextStartRel !== null ? Math.min(segEndRel + 250, nextStartRel - 40) : segEndRel + 300;
    }
    if (!(clipEnd > clipStart) || clipStart < 0 || clipEnd > clipDur + 1) {
      throw new Error(`bad kursi clip for ${reciter.id} phrase ${i + 1}`);
    }
    // Word times inside the bundled clip, clamped to the phrase clip.
    const len = clipEnd - clipStart;
    const w = kursiWords.slice(a - 1, b).map((word) => {
      let s = Math.min(Math.max(0, word[2] - cutStartMs - clipStart), len - 1);
      let e = Math.min(Math.max(1, word[3] - cutStartMs - clipStart), len);
      if (e <= s) e = s + 1;
      return [s, e];
    });
    return {
      n: i + 1,
      text: phraseText[i],
      audio: kursiAudio,
      clipStartMs: clipStart,
      clipEndMs: clipEnd,
      w,
    };
  });

  return {
    id: reciter.id,
    name: reciter.name,
    audioBase: reciter.audioBase,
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
    basmala,
    surahs,
  };
}

const reciters = [];
for (const reciter of RECITERS) {
  reciters.push(await buildReciter(reciter));
}

const data = { reciters };

const out = JSON.stringify(data, null, 1);
const targets = ['data/quran.json', 'app/src/main/assets/quran.json'];
for (const t of targets) {
  fs.mkdirSync(path.dirname(t), { recursive: true });
  fs.writeFileSync(t, out, 'utf8');
}
console.log('wrote', targets.join(', '), out.length, 'bytes');
