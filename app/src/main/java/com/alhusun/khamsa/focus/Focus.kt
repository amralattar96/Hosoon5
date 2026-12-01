package com.alhusun.khamsa.focus

import android.app.AppOpsManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.provider.AlarmClock
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import android.view.inputmethod.InputMethodManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.alhusun.khamsa.MainActivity
import com.alhusun.khamsa.R
import com.alhusun.khamsa.container
import com.alhusun.khamsa.quran.ar

/**
 * Focus mode ("وضع التركيز"): during a session, opening any app that is not allowed shows a
 * blocking screen. It uses Usage Access (which app is in front) and "display over other apps"
 * (to show the blocking screen) — no Accessibility Service, so Google Play Protect does not block
 * installing the app. Essential apps (phone, messages, clock, settings, keyboard, launcher, this
 * app) are never blocked, so the phone itself can always be used.
 */
object FocusPolicy {
    /** System packages that must never be blocked (system UI, permission dialogs, emergency, calls). */
    val systemAlwaysAllowed = setOf(
        "android", "com.android.systemui", "com.android.settings", "com.android.emergency", "com.google.android.apps.safetyhub",
        "com.android.permissioncontroller", "com.google.android.permissioncontroller", "com.android.packageinstaller",
        "com.google.android.packageinstaller", "com.android.server.telecom", "com.android.incallui", "com.android.phone",
        "com.google.android.dialer", "com.android.dialer", "com.android.mms", "com.google.android.apps.messaging",
        "com.android.deskclock", "com.google.android.deskclock", "com.android.stk",
    )

    fun isBlocked(pkg: String?, ownPackage: String, active: Boolean, essentials: Set<String>, userAllowed: Set<String>): Boolean {
        if (!active || pkg.isNullOrBlank()) return false
        if (pkg == ownPackage) return false
        return pkg !in essentials && pkg !in userAllowed && pkg !in systemAlwaysAllowed
    }

    /** Essential apps resolved on this phone: launcher(s), dialer, SMS, clock, settings, keyboards. */
    fun essentials(context: Context): Set<String> {
        val pm = context.packageManager
        val out = HashSet<String>(systemAlwaysAllowed)
        out += context.packageName
        fun resolve(intent: Intent) = runCatching { pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY).map { it.activityInfo.packageName } }.getOrDefault(emptyList())
        out += resolve(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
        out += resolve(Intent(AlarmClock.ACTION_SHOW_ALARMS))
        out += resolve(Intent(AlarmClock.ACTION_SET_ALARM))
        out += resolve(Intent(Settings.ACTION_SETTINGS))
        out += resolve(Intent(Intent.ACTION_DIAL))
        runCatching { context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage }.getOrNull()?.let { out += it }
        runCatching { Telephony.Sms.getDefaultSmsPackage(context) }.getOrNull()?.let { out += it }
        runCatching { context.getSystemService(InputMethodManager::class.java)?.enabledInputMethodList?.map { it.packageName } }.getOrNull()?.let { out += it }
        return out
    }

    /** Launchable apps on the phone, for the allowed-apps list (label, package). */
    fun launchableApps(context: Context): List<Pair<String, String>> {
        val pm = context.packageManager
        return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.loadLabel(pm).toString() to it.activityInfo.packageName }
            .distinctBy { it.second }
            .sortedBy { it.first }
    }

    /** Usage Access (to know which app is in front). */
    fun hasUsageAccess(context: Context): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
        @Suppress("DEPRECATION")
        val mode = if (Build.VERSION.SDK_INT >= 29) ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        else ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** "Display over other apps" (to show the blocking screen over a locked app). */
    fun canShowOverApps(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun ready(context: Context) = hasUsageAccess(context) && canShowOverApps(context)

    /** The app most recently brought to the foreground, from the usage events of the last [windowMs]. */
    fun foregroundPackage(context: Context, now: Long = System.currentTimeMillis(), windowMs: Long = 10_000): String? {
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return null
        val events = usm.queryEvents(now - windowMs, now + 1_000) ?: return null
        val e = UsageEvents.Event()
        var last: String? = null
        var lastTime = Long.MIN_VALUE
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            @Suppress("DEPRECATION")
            val resumed = e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            if (resumed && e.timeStamp >= lastTime) { last = e.packageName; lastTime = e.timeStamp }
        }
        return last
    }
}

/**
 * Runs only during a focus session, as a foreground service with an ongoing notification. Every
 * second it checks which app is in front and shows the blocking screen over apps that are not allowed.
 */
class FocusMonitorService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var essentials: Set<String> = emptySet()
    private var lastBlocked = 0L
    private var lastBlockedPkg: String? = null

    companion object {
        const val CHANNEL = "focus"
        private const val NOTIFICATION_ID = 4300

        fun start(context: Context) {
            runCatching { ContextCompat.startForegroundService(context, Intent(context, FocusMonitorService::class.java)) }
        }

        fun stop(context: Context) { context.stopService(Intent(context, FocusMonitorService::class.java)) }
    }

    private val tick = object : Runnable {
        override fun run() {
            if (!check()) { stopSelf(); return }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "وضع التركيز", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 7, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val minutes = ((applicationContext.container.prefs.focusEndAt - System.currentTimeMillis()).coerceAtLeast(0) + 59_999) / 60_000
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("وضع التركيز مفعّل")
            .setContentText("بقي ${ar(minutes)} دقيقة — التطبيقات المشتّتة مقفلة")
            .setOngoing(true).setSilent(true).setContentIntent(open).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(NOTIFICATION_ID, n)
        essentials = FocusPolicy.essentials(this)
        handler.removeCallbacks(tick)
        handler.post(tick)
        return START_STICKY
    }

    /** One check. Returns false when the session is over (the service then stops). */
    fun check(now: Long = System.currentTimeMillis()): Boolean {
        val prefs = applicationContext.container.prefs
        if (prefs.focusEndAt <= now) { if (prefs.focusEndAt != 0L) prefs.focusEndAt = 0L; return false }
        if (essentials.isEmpty()) essentials = FocusPolicy.essentials(this)
        val pkg = FocusPolicy.foregroundPackage(this, now) ?: return true
        if (!FocusPolicy.isBlocked(pkg, packageName, true, essentials, prefs.focusAllowed)) { lastBlockedPkg = null; return true }
        // Show the block screen again if the student returns to the locked app, without a tight loop.
        if (pkg == lastBlockedPkg && now - lastBlocked < 3000) return true
        lastBlocked = now; lastBlockedPkg = pkg
        startActivity(Intent(this, BlockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra(BlockActivity.EXTRA_PACKAGE, pkg))
        return true
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        super.onDestroy()
    }
}
