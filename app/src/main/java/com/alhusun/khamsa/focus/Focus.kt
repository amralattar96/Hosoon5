package com.alhusun.khamsa.focus

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.AlarmClock
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import com.alhusun.khamsa.container

/**
 * Focus mode ("وضع التركيز"): during a session, opening any app that is not allowed shows a
 * blocking screen. Essential apps (phone, messages, clock, settings, keyboard, launcher, this app)
 * are never blocked, so the phone itself can always be used.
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

    fun serviceEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val me = ComponentName(context, FocusService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }
}

/** Watches which app comes to the foreground; only acts while a focus session is running. */
class FocusService : AccessibilityService() {
    private var essentials: Set<String> = emptySet()
    private var lastBlocked = 0L

    override fun onServiceConnected() {
        essentials = FocusPolicy.essentials(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val prefs = applicationContext.container.prefs
        val active = prefs.focusEndAt > System.currentTimeMillis()
        if (!active && prefs.focusEndAt != 0L) prefs.focusEndAt = 0L
        if (essentials.isEmpty()) essentials = FocusPolicy.essentials(this)
        val pkg = event.packageName?.toString()
        if (!FocusPolicy.isBlocked(pkg, packageName, active, essentials, prefs.focusAllowed)) return
        val now = System.currentTimeMillis()
        if (now - lastBlocked < 700) return
        lastBlocked = now
        startActivity(Intent(this, BlockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra(BlockActivity.EXTRA_PACKAGE, pkg))
    }

    override fun onInterrupt() {}
}
