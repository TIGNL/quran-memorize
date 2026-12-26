// Fetch Quran text (Uthmani) and build quran.json for the app.
// Sources: api.alquran.cloud (text), everyayah.com (audio, Minshawi Teacher).
import fs from 'node:fs';
import path from 'node:path';

const AUDIO_BASE = 'https://everyayah.com/data/Minshawy_Teacher_128kbps/';

const SURAH_NAMES = {
  78: 'النبأ', 79: 'النازعات', 80: 'عبس', 81: 'التكوير', 82: 'الانفطار',
  83: 'المطففين', 84: 'الانشقاق', 85: 'البروج', 86: 'الطارق', 87: 'الأعلى',
  88: 'الغاشية', 89: 'الفجر', 90: 'البلد', 91: 'الشمس', 92: 'الليل',
  93: 'الضحى', 94: 'الشرح', 95: 'التين', 96: 'العلق', 97: 'القدر',
  98: 'البينة', 99: 'الزلزلة', 100: 'العاديات', 101: 'القارعة', 102: 'التكاثر',
  103: 'العصر', 104: 'الهمزة', 105: 'الفيل', 106: 'قريش', 107: 'الماعون',
  108: 'الكوثر', 109: 'الكافرون', 110: 'النصر', 111: 'المسد', 112: 'الإخلاص',
  113: 'الفلق', 114: 'الناس',
};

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

async function fetchAyah(surah, ayah) {
  const json = await getJson(`https://api.alquran.cloud/v1/ayah/${surah}:${ayah}/quran-uthmani`);
  return {
    n: json.data.numberInSurah,
    text: String(json.data.text).replace(/^\uFEFF/, '').trim(),
    audio: AUDIO_BASE + audioFile(surah, json.data.numberInSurah),
  };
}

const amma = [];
for (let surah = 78; surah <= 114; surah++) {
  const ayahs = await fetchSurah(surah);
  amma.push({ surah, name: SURAH_NAMES[surah], ayahs });
  console.log(`surah ${surah}: ${ayahs.length} ayahs`);
}

const kursi = await fetchAyah(2, 255);

const data = {
  reciter: 'محمد صديق المنشاوي — المصحف المعلّم',
  audioBase: AUDIO_BASE,
  ayahs: {
    items: [
      {
        id: 'kursi',
        title: 'آية الكرسي',
        surah: 2,
        previewSeconds: 20,
        ayahs: [kursi],
      },
    ],
  },
  amma,
};

const out = JSON.stringify(data, null, 1);
const targets = ['data/quran.json', 'app/src/main/assets/quran.json'];
for (const t of targets) {
  fs.mkdirSync(path.dirname(t), { recursive: true });
  fs.writeFileSync(t, out, 'utf8');
}
console.log('wrote', targets.join(', '), out.length, 'bytes');
