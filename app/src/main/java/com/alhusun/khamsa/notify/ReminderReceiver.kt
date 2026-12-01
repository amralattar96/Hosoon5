package com.alhusun.khamsa.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.alhusun.khamsa.container
import com.alhusun.khamsa.data.TaskStatus
import com.alhusun.khamsa.domain.TaskType
import com.alhusun.khamsa.work.MaintenanceWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_REMIND = "com.alhusun.khamsa.REMIND"
        const val ACTION_FOLLOW_UP = "com.alhusun.khamsa.FOLLOW_UP"
        const val ACTION_DONE = "com.alhusun.khamsa.DONE"
        const val ACTION_SNOOZE = "com.alhusun.khamsa.SNOOZE"
        const val ACTION_FORTRESS_ALARM = "com.alhusun.khamsa.FORTRESS_ALARM"
        const val EXTRA_FORTRESS = "fortress"
        const val EXTRA_PROFILE = "pid"
        const val EXTRA_TYPE = "type"
        const val EXTRA_TASK = "task"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.container
        val pid = intent.getLongExtra(EXTRA_PROFILE, 0)
        val type = intent.getIntExtra(EXTRA_TYPE, 0)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_DONE -> {
                        val taskId = intent.getLongExtra(EXTRA_TASK, 0)
                        app.repo.completeTask(taskId)
                        Notifications.cancel(context, pid, type)
                    }
                    ACTION_SNOOZE -> {
                        Notifications.cancel(context, pid, type)
                        app.scheduler.scheduleFollowUp(pid, type, System.currentTimeMillis() + 10 * 60_000L)
                    }
                    ACTION_FORTRESS_ALARM -> {
                        val fortress = intent.getIntExtra(EXTRA_FORTRESS, 0)
                        val profile = app.repo.profile(pid)
                        val alarm = app.db.fortressAlarms().get(pid, fortress)
                        if (profile != null && alarm != null && alarm.enabled) {
                            val pending = app.repo.ensureDay(pid).filter { TaskType.of(it.type).fortress == fortress && it.status == TaskStatus.PENDING }
                            // Only remind while this fortress still has work today.
                            if (pending.isNotEmpty()) Notifications.showFortressAlarm(context, profile, alarm, pending, app.quran(), app.db.profiles().all().size > 1)
                        }
                        app.scheduler.rescheduleFortressAlarms()
                    }
                    ACTION_REMIND, ACTION_FOLLOW_UP -> {
                        val followUp = intent.action == ACTION_FOLLOW_UP
                        val profile = app.repo.profile(pid)
                        if (profile != null) {
                            val tasks = app.repo.ensureDay(pid)
                            val task = tasks.firstOrNull { it.type == type && it.status == TaskStatus.PENDING }
                            val tt = app.db.taskTimes().forProfile(pid).firstOrNull { it.type == type }
                            if (task != null && tt != null && tt.enabled) {
                                val multiple = app.db.profiles().all().size > 1
                                Notifications.showTaskReminder(context, profile, task, app.quran(), followUp, tt.alarmStyle, multiple)
                                if (!followUp && profile.followUpMinutes > 0) {
                                    app.scheduler.scheduleFollowUp(pid, type, System.currentTimeMillis() + profile.followUpMinutes * 60_000L)
                                }
                            }
                        }
                        if (!followUp) app.scheduler.rescheduleAll()
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}

/** Re-arms all reminders after a reboot, an app update, or a clock / time-zone change. */
class BootReceiver : BroadcastReceiver() {
    private val actions = setOf(
        Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED,
        Intent.ACTION_TIMEZONE_CHANGED, "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
    )

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in actions) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                context.container.scheduler.rescheduleAll()
                MaintenanceWorker.schedule(context)
                // A focus session still running after a restart keeps locking distracting apps.
                if (context.container.prefs.focusEndAt > System.currentTimeMillis()) com.alhusun.khamsa.focus.FocusMonitorService.start(context)
            } finally {
                pending.finish()
            }
        }
    }
}
