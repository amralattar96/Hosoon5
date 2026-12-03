package com.alhusun.khamsa.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.alhusun.khamsa.MainActivity
import com.alhusun.khamsa.R
import com.alhusun.khamsa.data.ProfileEntity
import com.alhusun.khamsa.data.TaskEntity
import com.alhusun.khamsa.domain.PageRange
import com.alhusun.khamsa.domain.TaskType
import com.alhusun.khamsa.quran.QuranData
import com.alhusun.khamsa.quran.ar

object Notifications {
    const val CH_REMINDERS = "reminders"
    const val CH_ALARMS = "alarms"
    const val CH_GENTLE = "gentle"
    const val CH_DOWNLOADS = "downloads"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_REMINDERS, "تذكير بالمهام", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "تذكير بموعد كل مهمة من مهام الحصون الخمسة"
        })
        nm.createNotificationChannel(NotificationChannel(CH_ALARMS, "منبّه المهام", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "تنبيه بصوت المنبّه للمهام التي اخترت لها نمط المنبّه"
            setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 500, 300, 500, 300, 500)
        })
        nm.createNotificationChannel(NotificationChannel(CH_GENTLE, "تذكير لطيف ثانٍ", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "تذكير ثانٍ هادئ إذا لم تُنجز المهمة في وقتها"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 150)
        })
        nm.createNotificationChannel(NotificationChannel(CH_DOWNLOADS, "تنزيل التلاوات", NotificationManager.IMPORTANCE_LOW))
    }

    fun canPost(context: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun notificationId(pid: Long, type: Int) = (pid * 16 + type).toInt() + 1000

    fun taskText(q: QuranData, t: TaskEntity): String {
        val ranges = PageRange.decodeAll(t.ranges)
        val where = when (TaskType.of(t.type)) {
            TaskType.READING, TaskType.LISTENING -> com.alhusun.khamsa.ui.screens.hizbRunLabel(t.extra, maxOf(1, t.extra2))
            else -> ranges.joinToString("، ") { q.rangeLabel(it.from, it.to) }
        }
        return "$where — ${ar(t.minutes)} دقيقة"
    }

    fun showTaskReminder(context: Context, profile: ProfileEntity, task: TaskEntity, q: QuranData, followUp: Boolean, alarmStyle: Boolean, multipleProfiles: Boolean) {
        if (!canPost(context)) return
        val type = TaskType.of(task.type)
        val open = PendingIntent.getActivity(
            context, notificationId(profile.id, task.type),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_TASK_ID, task.id)
                putExtra(MainActivity.EXTRA_PROFILE_ID, profile.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val who = if (multipleProfiles) " (${profile.name})" else ""
        val title = if (followUp) "تذكير لطيف: ${type.title}$who" else "${type.title}$who"
        val text = if (followUp) "لم تُنجز هذه المهمة بعد. ${taskText(q, task)}" else taskText(q, task)
        val channel = when { followUp -> CH_GENTLE; alarmStyle -> CH_ALARMS; else -> CH_REMINDERS }
        val b = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(if (alarmStyle && !followUp) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setPriority(if (followUp) NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_HIGH)
            .setColor(0xFF0D4834.toInt())
        if (type != TaskType.NEW_MEMO) {
            b.addAction(0, "تم ✓", actionIntent(context, ReminderReceiver.ACTION_DONE, profile.id, task))
        }
        b.addAction(0, "ذكّرني بعد ١٠ دقائق", actionIntent(context, ReminderReceiver.ACTION_SNOOZE, profile.id, task))
        try {
            NotificationManagerCompat.from(context).notify(notificationId(profile.id, task.type), b.build())
        } catch (_: SecurityException) {
        }
    }

    /** The student's own alarm for a fortress; tapping opens that fortress's first pending task. */
    fun showFortressAlarm(context: Context, profile: ProfileEntity, alarm: com.alhusun.khamsa.data.FortressAlarmEntity,
                          pending: List<TaskEntity>, q: QuranData, multipleProfiles: Boolean) {
        if (!canPost(context)) return
        val id = 2000 + (profile.id * 8 + alarm.fortress).toInt()
        val open = PendingIntent.getActivity(
            context, id,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_PROFILE_ID, profile.id)
                putExtra(MainActivity.EXTRA_FORTRESS, alarm.fortress)
                pending.firstOrNull()?.let { putExtra(MainActivity.EXTRA_TASK_ID, it.id) }
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val who = if (multipleProfiles) " (${profile.name})" else ""
        val title = alarm.label.ifBlank { com.alhusun.khamsa.domain.FORTRESS_NAMES[alarm.fortress]!! } + who
        val text = pending.joinToString("\n") { TaskType.of(it.type).title + ": " + taskText(q, it) }
        val n = NotificationCompat.Builder(context, CH_ALARMS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setColor(0xFF0D4834.toInt())
            .build()
        try { NotificationManagerCompat.from(context).notify(id, n) } catch (_: SecurityException) {}
    }

    private fun actionIntent(context: Context, action: String, pid: Long, task: TaskEntity): PendingIntent =
        PendingIntent.getBroadcast(
            context, (notificationId(pid, task.type) * 4 + action.length) ,
            Intent(context, ReminderReceiver::class.java).apply {
                this.action = action
                putExtra(ReminderReceiver.EXTRA_PROFILE, pid)
                putExtra(ReminderReceiver.EXTRA_TYPE, task.type)
                putExtra(ReminderReceiver.EXTRA_TASK, task.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun cancel(context: Context, pid: Long, type: Int) = NotificationManagerCompat.from(context).cancel(notificationId(pid, type))
}
