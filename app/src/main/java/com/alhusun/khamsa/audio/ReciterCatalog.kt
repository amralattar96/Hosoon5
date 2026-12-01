package com.alhusun.khamsa.audio

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** A per-ayah recitation from everyayah.com (page playback, ayah highlighting, repeat). */
@Serializable
data class AyahReciter(val id: String, val en: String, val ar: String, val bitrate: String, val style: String)

/** A complete recitation (one MP3 per surah) from the public mp3quran.net catalog. */
@Serializable
data class SurahMoshaf(val id: Int, val name: String, val server: String, val total: Int, val surahs: String) {
    /** Surah numbers available, decoded from "1-114" / "1,2,5-9". */
    val surahSet: Set<Int> by lazy {
        surahs.split(',').filter { it.isNotBlank() }.flatMap { r ->
            val p = r.split('-'); if (p.size == 2) (p[0].toInt()..p[1].toInt()).toList() else listOf(p[0].toInt())
        }.toSortedSet()
    }
    fun url(sura: Int) = server.trimEnd('/') + "/" + "%03d.mp3".format(sura)
}

@Serializable
data class SurahReciter(val id: Int, val name: String, val moshaf: List<SurahMoshaf>)

object ReciterCatalog {
    private val json = Json { ignoreUnknownKeys = true }
    const val MP3QURAN_API = "https://www.mp3quran.net/api/v3/reciters?language=ar"

    @Volatile private var ayah: List<AyahReciter>? = null
    @Volatile private var surah: List<SurahReciter>? = null

    fun everyAyah(context: Context): List<AyahReciter> = ayah ?: context.assets.open("reciters_everyayah.json").bufferedReader().use {
        json.decodeFromString<List<AyahReciter>>(it.readText())
    }.also { ayah = it }

    private fun cacheFile(context: Context) = File(context.filesDir, "catalog/mp3quran.json")

    /** The full-surah reciters: the last downloaded catalog if any, otherwise the one bundled with the app. */
    fun mp3Quran(context: Context): List<SurahReciter> = surah ?: run {
        val f = cacheFile(context)
        val text = if (f.exists()) f.readText() else context.assets.open("reciters_mp3quran.json").bufferedReader().use { it.readText() }
        json.decodeFromString<List<SurahReciter>>(text)
    }.also { surah = it }

    fun moshaf(context: Context, id: Int): Pair<SurahReciter, SurahMoshaf>? =
        mp3Quran(context).firstNotNullOfOrNull { r -> r.moshaf.firstOrNull { it.id == id }?.let { r to it } }

    @Serializable private data class ApiMoshaf(val id: Int, val name: String, val server: String, val surah_total: Int = 0, val surah_list: String = "")
    @Serializable private data class ApiReciter(val id: Int, val name: String, val moshaf: List<ApiMoshaf>)
    @Serializable private data class ApiResponse(val reciters: List<ApiReciter>)

    fun compactRanges(list: String): String {
        val nums = list.split(',').mapNotNull { it.trim().toIntOrNull() }.sorted()
        val out = ArrayList<String>()
        var i = 0
        while (i < nums.size) {
            var j = i
            while (j + 1 < nums.size && nums[j + 1] == nums[j] + 1) j++
            out += if (j > i) "${nums[i]}-${nums[j]}" else "${nums[i]}"
            i = j + 1
        }
        return out.joinToString(",")
    }

    fun parseApi(text: String): List<SurahReciter> = json.decodeFromString<ApiResponse>(text).reciters.map { r ->
        SurahReciter(r.id, r.name, r.moshaf.map { m -> SurahMoshaf(m.id, m.name, m.server, m.surah_total, compactRanges(m.surah_list)) })
    }

    /** Downloads the latest public catalog and keeps it for offline use. No user data is sent. */
    suspend fun refresh(context: Context): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL(MP3QURAN_API).openConnection() as HttpURLConnection
            val text = try {
                c.connectTimeout = 15_000; c.readTimeout = 30_000
                if (c.responseCode != 200) error("HTTP ${c.responseCode}")
                c.inputStream.bufferedReader().use { it.readText() }
            } finally { c.disconnect() }
            val list = parseApi(text)
            require(list.isNotEmpty())
            cacheFile(context).apply { parentFile?.mkdirs() }.writeText(json.encodeToString(list))
            surah = list
            list.size
        }
    }

    /** Local file of a downloaded surah. */
    fun surahFile(context: Context, moshafId: Int, sura: Int) = File(context.filesDir, "surahs/$moshafId/%03d.mp3".format(sura))
}
