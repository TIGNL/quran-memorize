package com.qurani.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Ayah(
    val n: Int,
    val text: String,
    val audio: String,
)

data class Surah(
    val surah: Int,
    val name: String,
    val ayahs: List<Ayah>,
)

data class AyahItem(
    val id: String,
    val title: String,
    val surah: Int,
    val previewSeconds: Int,
    val ayahs: List<Ayah>,
)

class QuranRepository(context: Context) {
    val ayahItems: List<AyahItem>
    val amma: List<Surah>

    init {
        val raw = context.assets.open("quran.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = JSONObject(raw)

        val items = mutableListOf<AyahItem>()
        val itemsArr = root.getJSONObject("ayahs").getJSONArray("items")
        for (i in 0 until itemsArr.length()) {
            val o = itemsArr.getJSONObject(i)
            items.add(
                AyahItem(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    surah = o.getInt("surah"),
                    previewSeconds = o.optInt("previewSeconds", 20),
                    ayahs = parseAyahs(o.getJSONArray("ayahs")),
                )
            )
        }
        ayahItems = items

        val list = mutableListOf<Surah>()
        val ammaArr = root.getJSONArray("amma")
        for (i in 0 until ammaArr.length()) {
            val o = ammaArr.getJSONObject(i)
            list.add(
                Surah(
                    surah = o.getInt("surah"),
                    name = o.getString("name"),
                    ayahs = parseAyahs(o.getJSONArray("ayahs")),
                )
            )
        }
        amma = list
    }

    private fun parseAyahs(arr: JSONArray): List<Ayah> {
        val list = mutableListOf<Ayah>()
        for (i in 0 until arr.length()) {
            val a = arr.getJSONObject(i)
            list.add(Ayah(a.getInt("n"), a.getString("text"), a.getString("audio")))
        }
        return list
    }
}

fun toArabic(n: Int): String =
    n.toString().map { c -> if (c in '0'..'9') '٠' + (c - '0') else c }.joinToString("")
