package com.alhusun.khamsa

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alhusun.khamsa.focus.BlockActivity
import com.alhusun.khamsa.focus.FocusPolicy
import com.alhusun.khamsa.focus.FocusMonitorService
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(application = TestHusunApp::class, sdk = [34])
class FocusTest {
    private val app: HusunApp = ApplicationProvider.getApplicationContext()

    @Test fun policyNeverBlocksEssentials() {
        val own = app.packageName
        val essentials = setOf("com.example.launcher")
        assertFalse(FocusPolicy.isBlocked("com.example.game", own, active = false, essentials, emptySet()))
        assertTrue(FocusPolicy.isBlocked("com.example.game", own, active = true, essentials, emptySet()))
        assertFalse(FocusPolicy.isBlocked("com.example.game", own, true, essentials, setOf("com.example.game")))
        assertFalse(FocusPolicy.isBlocked(own, own, true, essentials, emptySet()))
        assertFalse(FocusPolicy.isBlocked("com.example.launcher", own, true, essentials, emptySet()))
        for (p in listOf("com.android.systemui", "com.android.settings", "com.google.android.dialer", "com.google.android.apps.messaging", "com.google.android.deskclock", "com.android.server.telecom"))
            assertFalse(p, FocusPolicy.isBlocked(p, own, true, essentials, emptySet()))
    }

    private var clock = System.currentTimeMillis()
    private fun open(pkg: String) {
        clock += 5_000
        shadowOf(app.getSystemService(android.app.usage.UsageStatsManager::class.java)).addEvent(
            org.robolectric.shadows.ShadowUsageStatsManager.EventBuilder.buildEvent()
                .setPackage(pkg).setTimeStamp(clock).setEventType(android.app.usage.UsageEvents.Event.MOVE_TO_FOREGROUND).build()
        )
    }

    @Test fun serviceShowsBlockScreenOnlyDuringASession() {
        val service = Robolectric.buildService(FocusMonitorService::class.java).create().get()
        val shadowApp = shadowOf(app)
        // No session: the service stops and nothing is blocked.
        app.container.prefs.focusEndAt = 0
        open("com.example.game")
        assertFalse(service.check(clock))
        assertNull(shadowApp.nextStartedActivity)
        // Session running: a game is blocked …
        app.container.prefs.focusEndAt = clock + 60 * 60_000
        assertTrue(service.check(clock))
        val started = shadowApp.nextStartedActivity
        assertEquals(BlockActivity::class.java.name, started.component?.className)
        assertEquals("com.example.game", started.getStringExtra(BlockActivity.EXTRA_PACKAGE))
        // … the dialer and this app are not …
        open("com.google.android.dialer"); service.check(clock)
        open(app.packageName); service.check(clock)
        assertNull(shadowApp.nextStartedActivity)
        // … nor an app the student allowed.
        app.container.prefs.focusAllowed = setOf("com.example.quran.tafsir")
        open("com.example.quran.tafsir"); service.check(clock)
        assertNull(shadowApp.nextStartedActivity)
        // Going back to the game shows the lock screen again.
        open("com.example.game")
        service.check(clock)
        assertEquals(BlockActivity::class.java.name, shadowApp.nextStartedActivity.component?.className)
        // Session over: the service stops and the session is cleared.
        assertFalse(service.check(app.container.prefs.focusEndAt + 1))
        assertEquals(0L, app.container.prefs.focusEndAt)
    }

    @Test fun noAccessibilityServiceSoPlayProtectAllowsInstall() {
        val pm = app.packageManager
        val services = pm.getPackageInfo(app.packageName, android.content.pm.PackageManager.GET_SERVICES).services.orEmpty()
        assertTrue(services.none { it.permission == "android.permission.BIND_ACCESSIBILITY_SERVICE" })
        val perms = pm.getPackageInfo(app.packageName, android.content.pm.PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty().toList()
        // Permissions Play Protect's fraud protection blocks for sideloaded apps must not be requested.
        for (p in listOf("android.permission.READ_SMS", "android.permission.RECEIVE_SMS", "android.permission.RECEIVE_MMS", "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"))
            assertFalse(p, p in perms)
    }
}

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestHusunApp::class, sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class FocusScreenTest {
    private val app: HusunApp = ApplicationProvider.getApplicationContext()
    init { runBlocking { app.container.db.reset().all(); app.container.prefs.focusEndAt = 0; app.container.prefs.theme = 1 } }

    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun waitText(t: String) = rule.waitUntil(30_000) { rule.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun click(t: String, exact: Boolean = false) { val n = rule.onAllNodesWithText(t, substring = !exact).onFirst(); runCatching { n.performScrollTo() }; n.performClick(); rule.waitForIdle() }

    @Test fun startAndEndSessionFromInsideTheApp() {
        waitText("اليوم ")
        click("المزيد")
        click("وضع التركيز")
        waitText("الأذونات المطلوبة")
        // Without the permissions, starting explains how to enable them.
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(false)
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.STARTED)
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        waitText("✗ الظهور فوق التطبيقات")
        click("ابدأ جلسة")
        waitText("يحتاج وضع التركيز إذنين")
        click("حسنًا")
        // Grant both (as the user would in system settings) and come back.
        val opsClass = android.app.AppOpsManager::class.java
        val op = opsClass.getMethod("strOpToOp", String::class.java).invoke(null, android.app.AppOpsManager.OPSTR_GET_USAGE_STATS) as Int
        shadowOf(app.getSystemService(android.app.AppOpsManager::class.java)).setMode(op, android.os.Process.myUid(), app.packageName, android.app.AppOpsManager.MODE_ALLOWED)
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(true)
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.STARTED)
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        waitText("✓ الظهور فوق التطبيقات")
        click("٣٠ دقيقة")
        click("ابدأ جلسة")
        waitText("الجلسة جارية")
        assertTrue(app.container.prefs.focusEndAt > System.currentTimeMillis() + 25 * 60_000)
        rule.waitForIdle(); captureScreenRoboImage("build/outputs/roborazzi/31_focus_session.png")
        // The monitoring service runs during the session.
        assertEquals(FocusMonitorService::class.java.name, shadowOf(app).nextStartedService?.component?.className)
        click("إنهاء الجلسة الآن")
        click("إنهاء", exact = true)
        rule.waitUntil(30_000) { app.container.prefs.focusEndAt == 0L }
    }
}
