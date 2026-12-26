// Fetch Quran text (Uthmani) and build quran.json for the app.
// Sources: api.alquran.cloud (text), everyayah.com (audio, Husary Muallim).
import fs from 'node:fs';
import path from 'node:path';

const AUDIO_BASE = 'https://everyayah.com/data/Husary_Muallim_128kbps/';

// Short surahs (15 ayahs or fewer): name by surah number.
const SURAH_NAMES = {
  1: 'الفاتحة',
  60: 'الممتحنة', 61: 'الصف', 62: 'الجمعة', 63: 'المنافقون', 65: 'الطلاق', 66: 'التحريم',
  91: 'الشمس', 93: 'الضحى', 94: 'الشرح', 95: 'التين', 97: 'القدر', 98: 'البينة',
  99: 'الزلزلة', 100: 'العاديات', 101: 'القارعة', 102: 'التكاثر', 103: 'العصر',
  104: 'الهمزة', 105: 'الفيل', 106: 'قريش', 107: 'الماعون', 108: 'الكوثر',
  109: 'الكافرون', 110: 'النصر', 111: 'المسد', 112: 'الإخلاص', 113: 'الفلق', 114: 'الناس',
};

// Ayat al-Kursi (2:255) is recited by Al-Husary in ten phrases, with a long
// pause after each one. Each part is a time clip of 002255.mp3.
const KURSI_CLIPS = [
  [0, 6160],
  [10400, 13370],
  [18440, 23490],
  [29320, 34850],
  [41290, 50030],
  [56050, 62460],
  [68370, 80040],
  [86060, 91490],
  [97490, 101630],
  [105480, 109050],
];

const AR_DIGITS = '٠١٢٣٤٥٦٧٨٩';
function ar(n) {
  return String(n).replace(/\d/g, (d) => AR_DIGITS[Number(d)]);
}

function pad(n, len) {
  return String(n).padStart(len, '0');
}

function audioFile(surah, ayah) {
  return `${pad(surah, 3)}${pad(ayah, 3)}.mp3`;
}

async function getJson(url) {
  for (let attempt = 1; attempt <= 4; attempt++) {
    try {
      const res = await fetch(url);
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (err) {
      if (attempt === 4) throw err;
      await new Promise((r) => setTimeout(r, 1000 * attempt));
    }
  }
}

async function fetchSurah(surah) {
  const json = await getJson(`https://api.alquran.cloud/v1/surah/${surah}/quran-uthmani`);
  return json.data.ayahs.map((a) => ({
    n: a.numberInSurah,
    text: String(a.text).replace(/^\uFEFF/, '').trim(),
    audio: AUDIO_BASE + audioFile(surah, a.numberInSurah),
  }));
}

// Split the Uthmani text of 2:255 into the ten recited phrases.
function splitKursi(text) {
  const clean = text.replace(/^\uFEFF/, '').trim();
  const phrases = clean
    .split(/[ۚۗۖ]/)
    .map((p) => p.replace(/\s+/g, ' ').trim())
    .filter(Boolean);
  // The first phrase is recited in two parts: "الله لا إله إلا هو" then "الحي القيوم".
  const first = phrases[0].split(' ');
  const parts = [first.slice(0, 5).join(' '), first.slice(5).join(' '), ...phrases.slice(1)];
  return parts;
}

const surahs = [];
for (const key of Object.keys(SURAH_NAMES)) {
  const surah = Number(key);
  const ayahs = await fetchSurah(surah);
  surahs.push({ surah, name: SURAH_NAMES[surah], ayahs });
  console.log(`surah ${surah} ${SURAH_NAMES[surah]}: ${ayahs.length} ayahs`);
}

const kursiJson = await getJson('https://api.alquran.cloud/v1/ayah/2:255/quran-uthmani');
const kursiText = String(kursiJson.data.text).replace(/^\uFEFF/, '').trim();
const kursiParts = splitKursi(kursiText);
if (kursiParts.length !== KURSI_CLIPS.length) {
  throw new Error(`kursi parts ${kursiParts.length} != clips ${KURSI_CLIPS.length}`);
}
const kursiAudio = AUDIO_BASE + audioFile(2, 255);
const kursiAyahs = kursiParts.map((text, i) => ({
  n: i + 1,
  text,
  audio: kursiAudio,
  clipStartMs: KURSI_CLIPS[i][0],
  clipEndMs: KURSI_CLIPS[i][1],
}));

const data = {
  reciter: 'محمود خليل الحصري — المصحف المعلّم',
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
