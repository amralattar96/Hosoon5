package com.alhusun.khamsa.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.alhusun.khamsa.data.AppDatabase
import com.alhusun.khamsa.data.HusunRepository
import com.alhusun.khamsa.data.ProfileEntity
import com.alhusun.khamsa.data.TaskTimeEntity
import com.alhusun.khamsa.domain.PrayerMethod
import com.alhusun.khamsa.domain.PrayerTimes
import com.alhusun.khamsa.domain.TaskType
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * One alarm per task type and profile, each at its own time (fixed, or relative to a prayer).
 * Alarms use AlarmManager so they fire while the app is closed; they are re-armed after boot,
 * app update and time-zone changes (BootReceiver) and by a periodic WorkManager job as a safety net.
 */
class ReminderScheduler(private val context: Context, private val db: AppDatabase, private val repo: HusunRepository) {
    private val am = context.getSystemService(AlarmManager::class.java)

    companion object {
        /** Minimum spacing between two reminders so they never arrive at the same time. */
        const val MIN_GAP_MINUTES = 3L

        fun defaultTimes(): List<TaskTimeEntity> = listOf(
            TaskTimeEntity(0, TaskType.PRE_PREP.id, minuteOfDay = 5 * 60 + 30, prayer = 0, offsetMinutes = 10),
            TaskTimeEntity(0, TaskType.NEW_MEMO.id, minuteOfDay = 5 * 60 + 50, prayer = 0, offsetMinutes = 30, alarmStyle = true),
            TaskTimeEntity(0, TaskType.READING.id, minuteOfDay = 7 * 60, prayer = 1, offsetMinutes = 20),
            TaskTimeEntity(0, TaskType.LISTENING.id, minuteOfDay = 13 * 60 + 30, prayer = 2, offsetMinutes = 20),
            TaskTimeEntity(0, TaskType.NEAR_REVIEW.id, minuteOfDay = 16 * 60, prayer = 3, offsetMinutes = 15),
            TaskTimeEntity(0, TaskType.FAR_REVIEW.id, minuteOfDay = 17 * 60 + 30, prayer = 4, offsetMinutes = 10),
            TaskTimeEntity(0, TaskType.WEAK_REVIEW.id, minuteOfDay = 18 * 60 + 30, prayer = 4, offsetMinutes = 40),
            TaskTimeEntity(0, TaskType.WEEKLY_PREP.id, minuteOfDay = 20 * 60, prayer = 5, offsetMinutes = 20),
            TaskTimeEntity(0, TaskType.NIGHTLY_PREP.id, minuteOfDay = 22 * 60, prayer = 5, offsetMinutes = 90),
        )
    }

    /** Clock time (minutes after midnight) of a task on a date. */
    fun minuteFor(p: ProfileEntity, t: TaskTimeEntity, date: LocalDate): Int {
        if (t.mode == 1 && (p.prayerLat != 0.0 || p.prayerLng != 0.0)) {
            val times = PrayerTimes.compute(date, p.prayerLat, p.prayerLng, PrayerMethod.of(p.prayerMethod), p.asrHanafi)
            if (times != null) return Math.floorMod(times[t.prayer.coerceIn(0, 5)] + t.offsetMinutes, 24 * 60)
        }
        return t.minuteOfDay
    }

    data class Planned(val profile: ProfileEntity, val time: TaskTimeEntity, var at: ZonedDateTime)

    /** Next trigger of every enabled reminder, spread so that no two fire within [MIN_GAP_MINUTES]. */
    suspend fun plannedAlarms(now: ZonedDateTime = ZonedDateTime.now()): List<Planned> {
        val out = ArrayList<Planned>()
        for (p in db.profiles().all()) {
            for (t in db.taskTimes().forProfile(p.id)) {
                if (!t.enabled) continue
                var date = now.toLocalDate()
                var at = date.atStartOfDay(ZoneId.systemDefault()).plusMinutes(minuteFor(p, t, date).toLong())
                if (!at.isAfter(now.plusSeconds(30))) {
                    date = date.plusDays(1)
                    at = date.atStartOfDay(ZoneId.systemDefault()).plusMinutes(minuteFor(p, t, date).toLong())
                }
                out += Planned(p, t, at)
            }
        }
        out.sortBy { it.at }
        for (i in 1 until out.size) {
            val minAt = out[i - 1].at.plusMinutes(MIN_GAP_MINUTES)
            if (out[i].at.isBefore(minAt)) out[i].at = minAt
        }
        return out
    }

    suspend fun rescheduleAll() {
        val planned = plannedAlarms()
        for (p in db.profiles().all()) for (type in TaskType.entries) cancel(p.id, type.id, followUp = false)
        for (pl in planned) set(pl.at.toInstant().toEpochMilli(), pl.profile.id, pl.time.type, followUp = false)
        rescheduleFortressAlarms()
    }

    /** Next trigger of a fortress alarm at its exact time (today if still ahead, else tomorrow). */
    fun nextFortressTrigger(minuteOfDay: Int, now: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime {
        val today = now.toLocalDate().atStartOfDay(ZoneId.systemDefault()).plusMinutes(minuteOfDay.toLong())
        return if (today.isAfter(now.plusSeconds(30))) today else now.toLocalDate().plusDays(1).atStartOfDay(ZoneId.systemDefault()).plusMinutes(minuteOfDay.toLong())
    }

    /** Per-fortress alarms set by the student (M10): exact time, independent of the task reminders. */
    suspend fun rescheduleFortressAlarms() {
        for (p in db.profiles().all()) {
            val alarms = db.fortressAlarms().forProfile(p.id).associateBy { it.fortress }
            for (f in 1..5) {
                val pi = fortressIntent(p.id, f, PendingIntent.FLAG_NO_CREATE)
                if (pi != null) { am.cancel(pi); pi.cancel() }
                val a = alarms[f] ?: continue
                if (!a.enabled) continue
                val at = nextFortressTrigger(a.minuteOfDay).toInstant().toEpochMilli()
                val intent = fortressIntent(p.id, f, PendingIntent.FLAG_UPDATE_CURRENT) ?: continue
                try {
                    if (canExact()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
                    else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
                } catch (_: SecurityException) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
                }
            }
        }
    }

    private fun fortressIntent(pid: Long, fortress: Int, flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            context, 500_000 + (pid * 8 + fortress).toInt(),
            Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_FORTRESS_ALARM
                putExtra(ReminderReceiver.EXTRA_PROFILE, pid)
                putExtra(ReminderReceiver.EXTRA_FORTRESS, fortress)
            },
            flags or PendingIntent.FLAG_IMMUTABLE,
        )

    fun scheduleFollowUp(pid: Long, type: Int, atMillis: Long) = set(atMillis, pid, type, followUp = true)

    private fun requestCode(pid: Long, type: Int, followUp: Boolean) = ((pid * 16 + type) * 2 + if (followUp) 1 else 0).toInt()

    private fun intent(pid: Long, type: Int, followUp: Boolean, flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            context, requestCode(pid, type, followUp),
            Intent(context, ReminderReceiver::class.java).apply {
                action = if (followUp) ReminderReceiver.ACTION_FOLLOW_UP else ReminderReceiver.ACTION_REMIND
                putExtra(ReminderReceiver.EXTRA_PROFILE, pid)
                putExtra(ReminderReceiver.EXTRA_TYPE, type)
            },
            flags or PendingIntent.FLAG_IMMUTABLE,
        )

    fun canExact(): Boolean = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()

    private fun set(at: Long, pid: Long, type: Int, followUp: Boolean) {
        val pi = intent(pid, type, followUp, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        try {
            if (canExact()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun cancel(pid: Long, type: Int, followUp: Boolean) {
        intent(pid, type, followUp, PendingIntent.FLAG_NO_CREATE)?.let { am.cancel(it); it.cancel() }
    }
}
