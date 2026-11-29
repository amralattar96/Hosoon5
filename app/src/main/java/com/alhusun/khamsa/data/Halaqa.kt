package com.alhusun.khamsa.data

import android.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.zip.CRC32

/**
 * Halaqa (study circle): members compare weekly *commitment* (share of the week's plan completed),
 * never speed. Offline circles exchange short weekly codes through any messaging app; online
 * circles use the optional sync server.
 */
object Halaqa {
    private const val PREFIX = "HUSUN1."
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    data class WeeklyCode(
        val n: String,   // display name chosen by the student
        val c: String,   // circle code
        val w: Long,     // week start epoch day
        val k: Int,      // commitment %
        val m: Int,      // pages memorized this week
        val r: Int,      // pages reviewed this week
        val s: Int,      // current streak
    )

    fun encode(code: WeeklyCode): String {
        val payload = Base64.encodeToString(json.encodeToString(code).toByteArray(Charsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val crc = CRC32().apply { update(payload.toByteArray()) }.value.toString(36)
        return "$PREFIX$payload.$crc"
    }

    /** Parses a weekly code pasted by a member; returns null if it is not a valid code. */
    fun decode(text: String): WeeklyCode? {
        val t = text.trim().substringAfter(PREFIX, "").trim()
        if (t.isEmpty()) return null
        val payload = t.substringBefore('.')
        val crc = t.substringAfter('.', "").takeWhile { it.isLetterOrDigit() }
        val expect = CRC32().apply { update(payload.toByteArray()) }.value.toString(36)
        if (crc != expect) return null
        return runCatching {
            json.decodeFromString<WeeklyCode>(String(Base64.decode(payload, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING), Charsets.UTF_8))
        }.getOrNull()?.takeIf { it.k in 0..100 && it.m >= 0 && it.r >= 0 && it.s >= 0 }
    }

    fun newCircleCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rnd = java.security.SecureRandom()
        return (1..6).map { chars[rnd.nextInt(chars.length)] }.joinToString("")
    }
}
