package com.qurani.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class WordTime(val startMs: Long, val endMs: Long)

data class Ayah(
    val n: Int,
    val text: String,
    val audio: String = "",
    val startMs: Long = 0L,
    val endMs: Long = 0L,
    val clipStartMs: Long = 0L,
    val clipEndMs: Long = 0L,
    val words: List<WordTime> = emptyList(),
    // No pause-for-repetition after this piece (the basmala).
    val noGap: Boolean = false,
) {
    val hasClip: Boolean get() = clipEndMs > clipStartMs
}

data class Surah(
    val surah: Int,
    val name: String,
    val audio: String,
    val ayahCount: Int,
    val ayahs: List<Ayah>,
)

data class AyahItem(
    val id: String,
    val title: String,
    val surah: Int,
    val subtitle: String,
    val previewSeconds: Int,
    val ayahs: List<Ayah>,
)

data class Reciter(
    val id: String,
    val name: String,
    val audioBase: String,
    val ayahItems: List<AyahItem>,
    // Basmala clip played before the surahs other than al-Fatiha.
    val basmala: Ayah?,
    val surahs: List<Surah>,
)

data class Bucket(val min: Int, val max: Int, val title: String) {
    companion object {
        val ALL = listOf(
            Bucket(1, 5, "سور من ٥ آيات أو أقل"),
            Bucket(6, 10, "سور من ٦ إلى ١٠ آيات"),
            Bucket(11, 15, "سور من ١١ إلى ١٥ آية"),
        )
    }
}

class QuranRepository(context: Context, initialReciterId: String? = null) {
    val reciters: List<Reciter>

    var active: Reciter
        private set

    init {
        val raw = context.assets.open("quran.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = JSONObject(raw)

        val reciterList = mutableListOf<Reciter>()
        val recitersArr = root.getJSONArray("reciters")
        for (i in 0 until recitersArr.length()) {
            val r = recitersArr.getJSONObject(i)
            val items = mutableListOf<AyahItem>()
            val itemsArr = r.getJSONObject("ayahs").getJSONArray("items")
            for (j in 0 until itemsArr.length()) {
                val o = itemsArr.getJSONObject(j)
                items.add(
                    AyahItem(
                        id = o.getString("id"),
                        title = o.getString("title"),
                        surah = o.getInt("surah"),
                        subtitle = o.optString("subtitle", ""),
                        previewSeconds = o.optInt("previewSeconds", 20),
                        ayahs = parseAyahs(o.getJSONArray("ayahs")),
                    )
                )
            }
            val list = mutableListOf<Surah>()
            val surahsArr = r.getJSONArray("surahs")
            for (j in 0 until surahsArr.length()) {
                val o = surahsArr.getJSONObject(j)
                val ayahs = parseAyahs(o.getJSONArray("ayahs"))
                list.add(
                    Surah(
                        surah = o.getInt("surah"),
                        name = o.getString("name"),
                        audio = o.getString("audio"),
                        ayahCount = o.optInt("ayahCount", ayahs.size),
                        ayahs = ayahs,
                    )
                )
            }
            val basmala = r.optJSONObject("basmala")?.let { parseAyah(it) }
            reciterList.add(
                Reciter(
                    id = r.getString("id"),
                    name = r.getString("name"),
                    audioBase = r.optString("audioBase", ""),
                    ayahItems = items,
                    basmala = basmala,
                    surahs = list,
                )
            )
        }
        reciters = reciterList
        active = reciters.firstOrNull { it.id == initialReciterId } ?: reciters.first()
    }

    fun select(id: String) {
        reciters.firstOrNull { it.id == id }?.let { active = it }
    }

    val surahs: List<Surah> get() = active.surahs

    val ayahItems: List<AyahItem> get() = active.ayahItems

    fun surahsIn(bucket: Bucket): List<Surah> =
        surahs.filter { it.ayahCount in bucket.min..bucket.max }

    fun surah(number: Int): Surah? = surahs.firstOrNull { it.surah == number }

    fun ayahItem(id: String): AyahItem? = ayahItems.firstOrNull { it.id == id }

    fun surahForKey(key: String): Surah? =
        if (key.startsWith("s:")) surah(key.removePrefix("s:").toIntOrNull() ?: -1) else null

    fun itemForKey(key: String): AyahItem? =
        if (key.startsWith("a:")) ayahItem(key.removePrefix("a:")) else null

    private fun parseAyahs(arr: JSONArray): List<Ayah> {
        val list = mutableListOf<Ayah>()
        for (i in 0 until arr.length()) list.add(parseAyah(arr.getJSONObject(i)))
        return list
    }

    private fun parseAyah(a: JSONObject): Ayah =
        Ayah(
            n = a.optInt("n", 0),
            text = a.getString("text"),
            audio = a.optString("audio", ""),
            startMs = a.optLong("startMs", 0L),
            endMs = a.optLong("endMs", 0L),
            clipStartMs = a.optLong("clipStartMs", 0L),
            clipEndMs = a.optLong("clipEndMs", 0L),
            words = parseWords(a),
            noGap = a.optBoolean("noGap", false),
        )

    private fun parseWords(a: JSONObject): List<WordTime> {
        val arr = a.optJSONArray("w") ?: return emptyList()
        val list = ArrayList<WordTime>(arr.length())
        for (i in 0 until arr.length()) {
            val pair = arr.getJSONArray(i)
            list.add(WordTime(pair.getLong(0), pair.getLong(1)))
        }
        return list
    }
}

fun toArabic(n: Int): String =
    n.toString().map { c -> if (c in '0'..'9') '٠' + (c - '0') else c }.joinToString("")
