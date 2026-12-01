package com.alhusun.khamsa.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

/** One entry of the in-app updates list ("التحديثات"). */
@Serializable
data class ReleaseNote(
    val versionCode: Int = 0,
    val version: String,
    val date: String,
    val changes: List<String>,
    /** true for entries that came from the online releases list */
    val online: Boolean = false,
)

object Changelog {
    private val json = Json { ignoreUnknownKeys = true }

    /** Parses the bundled assets/changelog.json; returns newest first. */
    fun parse(text: String): List<ReleaseNote> = sort(json.decodeFromString<List<ReleaseNote>>(text))

    fun sort(list: List<ReleaseNote>): List<ReleaseNote> =
        list.sortedWith(compareByDescending<ReleaseNote> { versionKey(it.version) }.thenByDescending { it.date })

    /** "1.10.2" → comparable key. */
    fun versionKey(v: String): Long = v.trim().removePrefix("v").split('.', '-').take(3)
        .map { it.takeWhile(Char::isDigit).toLongOrNull() ?: 0 }
        .let { p -> (p.getOrElse(0) { 0 } * 1_000_000) + (p.getOrElse(1) { 0 } * 1_000) + p.getOrElse(2) { 0 } }

    /** Show the dot on "التحديثات" when the newest version is newer than the last one the user opened. */
    fun hasUnseen(notes: List<ReleaseNote>, lastSeenVersion: String): Boolean =
        notes.isNotEmpty() && versionKey(notes.first().version) > versionKey(lastSeenVersion.ifBlank { "0" })

    @Serializable
    private data class GhRelease(
        @SerialName("tag_name") val tag: String,
        val name: String? = null,
        val body: String? = null,
        @SerialName("published_at") val publishedAt: String? = null,
        val draft: Boolean = false,
    )

    /** Parses the GitHub releases API response into notes. */
    fun parseGitHub(text: String): List<ReleaseNote> = json.decodeFromString<List<GhRelease>>(text)
        .filter { !it.draft }
        .map { r ->
            ReleaseNote(
                version = r.tag.removePrefix("v"),
                date = r.publishedAt?.take(10) ?: "",
                changes = (r.body ?: r.name ?: "").lines().map { it.trim().trimStart('-', '*', '•').trim() }.filter { it.isNotEmpty() },
                online = true,
            )
        }

    /** Bundled notes plus any newer online releases (an online version already bundled is not repeated). */
    fun merge(bundled: List<ReleaseNote>, online: List<ReleaseNote>): List<ReleaseNote> {
        val known = bundled.map { versionKey(it.version) }.toSet()
        return sort(bundled + online.filter { versionKey(it.version) !in known })
    }

    /** Fetches public releases (no user data is sent). Returns an empty list on any failure. */
    suspend fun fetchOnline(url: String): Result<List<ReleaseNote>> = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL(url).openConnection() as HttpURLConnection
            try {
                c.connectTimeout = 10_000; c.readTimeout = 15_000
                c.setRequestProperty("Accept", "application/vnd.github+json")
                if (c.responseCode != 200) error("HTTP ${c.responseCode}")
                parseGitHub(c.inputStream.bufferedReader().use { it.readText() })
            } finally {
                c.disconnect()
            }
        }
    }
}
