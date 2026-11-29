package com.alhusun.khamsa.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Optional account + cloud sync against the self-hostable Al-Husun sync server (see /server in the
 * project). Nothing is sent unless the user creates an account. Only progress data is uploaded;
 * voice recordings never leave the device.
 */
class SyncClient(private val baseUrl: String, private val token: String = "") {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Serializable data class Credentials(val username: String, val password: String)
    @Serializable data class TokenResponse(val token: String, val username: String)
    @Serializable data class CircleCreate(val name: String)
    @Serializable data class CircleInfo(val code: String, val name: String)
    @Serializable data class CircleReport(
        val displayName: String, val weekStart: Long, val commitment: Int,
        val pagesMemorized: Int, val pagesReviewed: Int, val streak: Int,
    )
    @Serializable data class Leaderboard(val code: String, val name: String, val weekStart: Long, val members: List<CircleReport>)
    @Serializable data class BackupMeta(val updatedAt: Long)

    class HttpError(val code: Int, message: String) : IOException(message)

    private suspend fun request(method: String, path: String, body: String? = null): String = withContext(Dispatchers.IO) {
        require(baseUrl.startsWith("https://") || baseUrl.startsWith("http://10.0.2.2") || baseUrl.startsWith("http://localhost")) {
            "يجب أن يبدأ عنوان الخادم بـ https://"
        }
        val conn = URL(baseUrl + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.setRequestProperty("Accept", "application/json")
            if (token.isNotEmpty()) conn.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                val msg = runCatching { json.parseToJsonElement(text).let { (it as kotlinx.serialization.json.JsonObject)["error"]?.toString()?.trim('"') } }.getOrNull()
                throw HttpError(code, msg ?: "خطأ من الخادم ($code)")
            }
            text
        } finally {
            conn.disconnect()
        }
    }

    suspend fun register(username: String, password: String): TokenResponse =
        json.decodeFromString(request("POST", "/api/register", json.encodeToString(Credentials(username, password))))

    suspend fun login(username: String, password: String): TokenResponse =
        json.decodeFromString(request("POST", "/api/login", json.encodeToString(Credentials(username, password))))

    suspend fun uploadBackup(file: BackupFile): BackupMeta =
        json.decodeFromString(request("PUT", "/api/backup", Backup.json.encodeToString(file)))

    suspend fun downloadBackup(): BackupFile = Backup.json.decodeFromString(request("GET", "/api/backup"))

    suspend fun createCircle(name: String): CircleInfo =
        json.decodeFromString(request("POST", "/api/circles", json.encodeToString(CircleCreate(name))))

    suspend fun joinCircle(code: String): CircleInfo =
        json.decodeFromString(request("POST", "/api/circles/${code.uppercase()}/join", "{}"))

    suspend fun report(code: String, r: CircleReport) {
        request("POST", "/api/circles/${code.uppercase()}/report", json.encodeToString(r))
    }

    suspend fun leaderboard(code: String, weekStart: Long): Leaderboard =
        json.decodeFromString(request("GET", "/api/circles/${code.uppercase()}/leaderboard?week=$weekStart"))

    suspend fun leaveCircle(code: String) {
        request("POST", "/api/circles/${code.uppercase()}/leave", "{}")
    }
}
