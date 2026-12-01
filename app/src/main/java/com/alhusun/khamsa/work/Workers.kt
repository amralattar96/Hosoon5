package com.alhusun.khamsa.work

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.alhusun.khamsa.R
import com.alhusun.khamsa.audio.Reciters
import com.alhusun.khamsa.container
import com.alhusun.khamsa.data.Backup
import com.alhusun.khamsa.data.SyncClient
import com.alhusun.khamsa.notify.Notifications
import com.alhusun.khamsa.quran.ar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Periodic safety net: creates today's plan for every profile, re-arms reminders (in case the system
 * dropped them) and, if the user has an account, uploads a backup once a day.
 */
class MaintenanceWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext.container
        for (p in app.db.profiles().all()) app.repo.ensureDay(p.id)
        app.scheduler.rescheduleAll()
        val prefs = app.prefs
        if (prefs.autoSync && prefs.token.isNotEmpty() && prefs.serverUrl.isNotEmpty() &&
            System.currentTimeMillis() - prefs.lastSync > TimeUnit.HOURS.toMillis(20)
        ) {
            runCatching {
                SyncClient(prefs.serverUrl, prefs.token).uploadBackup(Backup.build(app.db))
                prefs.lastSync = System.currentTimeMillis()
            }
        }
        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<MaintenanceWorker>(6, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("maintenance", ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}

/** Downloads per-ayah recitation files for offline listening (per juz or the whole Quran). */
class DownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    companion object {
        const val KEY_RECITER = "reciter"
        const val KEY_JUZ = "juz"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        const val TAG = "audio-download"

        fun workName(reciter: String, juz: IntArray) = "dl-$reciter-" + if (juz.size == 30) "all" else juz.joinToString("_")

        fun enqueue(context: Context, reciter: String, juz: IntArray) {
            val req = OneTimeWorkRequestBuilder<DownloadWorker>()
                .setInputData(workDataOf(KEY_RECITER to reciter, KEY_JUZ to juz))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .addTag(TAG)
                .addTag("reciter:$reciter")
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(workName(reciter, juz), ExistingWorkPolicy.KEEP, req)
        }
    }

    private fun foreground(done: Int, total: Int): ForegroundInfo {
        val n = NotificationCompat.Builder(applicationContext, Notifications.CH_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("تنزيل التلاوة للاستماع دون اتصال")
            .setContentText("${ar(done)} / ${ar(total)} آية")
            .setProgress(total, done, total == 0)
            .setOngoing(true)
            .setSilent(true)
            .build()
        return if (Build.VERSION.SDK_INT >= 29) ForegroundInfo(4242, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else ForegroundInfo(4242, n)
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = foreground(0, 0)

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val reciter = inputData.getString(KEY_RECITER) ?: Reciters.DEFAULT
        val juzList = inputData.getIntArray(KEY_JUZ) ?: IntArray(0)
        val q = applicationContext.container.quran()
        val ayahs = q.ayahs.filter { it.juz in juzList }.map { it.sura to it.ayah }.toMutableList()
        ayahs += 1 to 1 // basmala used before each surah
        val todo = ayahs.distinct().filter { (s, a) -> !Reciters.localFile(applicationContext, reciter, s, a).let { it.exists() && it.length() > 0 } }
        val total = todo.size
        val done = AtomicInteger(0)
        val failed = AtomicInteger(0)
        runCatching { setForeground(foreground(0, total)) }
        Reciters.dir(applicationContext, reciter).mkdirs()
        val sem = Semaphore(4)
        coroutineScope {
            todo.map { (s, a) ->
                async {
                    sem.withPermit {
                        if (isStopped) return@withPermit
                        val ok = download(Reciters.remoteUrl(reciter, s, a), Reciters.localFile(applicationContext, reciter, s, a))
                        if (!ok) failed.incrementAndGet()
                        val d = done.incrementAndGet()
                        if (d % 10 == 0 || d == total) {
                            setProgress(workDataOf(KEY_DONE to d, KEY_TOTAL to total))
                            runCatching { setForeground(foreground(d, total)) }
                        }
                    }
                }
            }.awaitAll()
        }
        if (failed.get() > 0) Result.retry() else Result.success(workDataOf(KEY_DONE to total, KEY_TOTAL to total))
    }

    private fun download(url: String, target: File): Boolean {
        val tmp = File(target.parentFile, target.name + ".part")
        repeat(3) {
            try {
                val c = URL(url).openConnection() as HttpURLConnection
                c.connectTimeout = 15000
                c.readTimeout = 30000
                try {
                    if (c.responseCode != 200) return@repeat
                    c.inputStream.use { inp -> tmp.outputStream().use { inp.copyTo(it) } }
                } finally {
                    c.disconnect()
                }
                if (tmp.length() > 0 && tmp.renameTo(target)) return true
            } catch (_: Exception) {
            }
        }
        tmp.delete()
        return false
    }
}

/** Downloads complete surahs of an mp3quran.net recitation for offline listening. */
class SurahDownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    companion object {
        const val KEY_MOSHAF = "moshaf"
        const val KEY_SURAS = "suras"
        fun tag(moshaf: Int) = "surahs:$moshaf"
        fun enqueue(context: Context, moshaf: Int, suras: IntArray) {
            val req = OneTimeWorkRequestBuilder<SurahDownloadWorker>()
                .setInputData(workDataOf(KEY_MOSHAF to moshaf, KEY_SURAS to suras))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .addTag(DownloadWorker.TAG).addTag(tag(moshaf))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("surahs-$moshaf-" + suras.joinToString("_").take(80), ExistingWorkPolicy.KEEP, req)
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = info(0, 0)

    private fun info(done: Int, total: Int): ForegroundInfo {
        val n = NotificationCompat.Builder(applicationContext, Notifications.CH_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_notification).setContentTitle("تنزيل السور للاستماع دون اتصال")
            .setContentText("${ar(done)} / ${ar(total)} سورة").setProgress(total, done, total == 0).setOngoing(true).setSilent(true).build()
        return if (Build.VERSION.SDK_INT >= 29) ForegroundInfo(4243, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else ForegroundInfo(4243, n)
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val id = inputData.getInt(KEY_MOSHAF, 0)
        val suras = inputData.getIntArray(KEY_SURAS) ?: IntArray(0)
        val (_, moshaf) = com.alhusun.khamsa.audio.ReciterCatalog.moshaf(applicationContext, id) ?: return@withContext Result.failure()
        val todo = suras.filter { it in moshaf.surahSet && !com.alhusun.khamsa.audio.ReciterCatalog.surahFile(applicationContext, id, it).let { f -> f.exists() && f.length() > 0 } }
        runCatching { setForeground(info(0, todo.size)) }
        var failed = 0
        todo.forEachIndexed { i, s ->
            if (isStopped) return@withContext Result.failure()
            val target = com.alhusun.khamsa.audio.ReciterCatalog.surahFile(applicationContext, id, s).apply { parentFile?.mkdirs() }
            val tmp = File(target.parentFile, target.name + ".part")
            val ok = runCatching {
                val c = URL(moshaf.url(s)).openConnection() as HttpURLConnection
                try {
                    c.connectTimeout = 15000; c.readTimeout = 60000
                    if (c.responseCode != 200) error("HTTP ${c.responseCode}")
                    c.inputStream.use { inp -> tmp.outputStream().use { inp.copyTo(it) } }
                } finally { c.disconnect() }
                tmp.length() > 0 && tmp.renameTo(target)
            }.getOrDefault(false)
            if (!ok) { failed++; tmp.delete() }
            setProgress(workDataOf(DownloadWorker.KEY_DONE to i + 1, DownloadWorker.KEY_TOTAL to todo.size))
            runCatching { setForeground(info(i + 1, todo.size)) }
        }
        if (failed > 0) Result.retry() else Result.success()
    }
}

object AudioStore {
    /** Number of downloaded ayah files of a juz for a reciter, and the juz's total. */
    fun juzStatus(context: Context, q: com.alhusun.khamsa.quran.QuranData, reciter: String, juz: Int): Pair<Int, Int> {
        val dir = Reciters.dir(context, reciter)
        val names = dir.list()?.toHashSet() ?: emptySet()
        val list = q.ayahs.filter { it.juz == juz }
        return list.count { "%03d%03d.mp3".format(it.sura, it.ayah) in names } to list.size
    }

    fun deleteJuz(context: Context, q: com.alhusun.khamsa.quran.QuranData, reciter: String, juz: Int) {
        q.ayahs.filter { it.juz == juz }.forEach { Reciters.localFile(context, reciter, it.sura, it.ayah).delete() }
    }

    fun sizeBytes(context: Context, reciter: String): Long =
        Reciters.dir(context, reciter).listFiles()?.sumOf { it.length() } ?: 0L
}
