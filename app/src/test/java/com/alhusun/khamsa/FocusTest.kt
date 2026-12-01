package com.alhusun.khamsa

import android.content.ComponentName
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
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
import com.alhusun.khamsa.focus.FocusService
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

    private fun event(pkg: String) = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).apply { packageName = pkg }

    @Test fun serviceShowsBlockScreenOnlyDuringASession() {
        val service = Robolectric.buildService(FocusService::class.java).create().get()
        val shadowApp = shadowOf(app)
        // No session: nothing happens.
        app.container.prefs.focusEndAt = 0
        service.onAccessibilityEvent(event("com.example.game"))
        assertNull(shadowApp.nextStartedActivity)
        // Session running: a game is blocked, the dialer and this app are not.
        app.container.prefs.focusEndAt = System.currentTimeMillis() + 30 * 60_000
        service.onAccessibilityEvent(event("com.example.game"))
        val started = shadowApp.nextStartedActivity
        assertEquals(BlockActivity::class.java.name, started.component?.className)
        assertEquals("com.example.game", started.getStringExtra(BlockActivity.EXTRA_PACKAGE))
        Thread.sleep(800)
        service.onAccessibilityEvent(event("com.google.android.dialer"))
        service.onAccessibilityEvent(event(app.packageName))
        assertNull(shadowApp.nextStartedActivity)
        // The student allowed this app.
        app.container.prefs.focusAllowed = setOf("com.example.quran.tafsir")
        service.onAccessibilityEvent(event("com.example.quran.tafsir"))
        assertNull(shadowApp.nextStartedActivity)
        // Session over: everything opens again and the session is cleared.
        app.container.prefs.focusEndAt = System.currentTimeMillis() - 1
        Thread.sleep(800)
        service.onAccessibilityEvent(event("com.example.game"))
        assertNull(shadowApp.nextStartedActivity)
        assertEquals(0L, app.container.prefs.focusEndAt)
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
        waitText("الإذن المطلوب")
        // Without the permission, starting explains how to enable it.
        click("ابدأ جلسة")
        waitText("فتح الإعدادات")
        click("لاحقًا")
        // Enable the service (as the user would in system settings) and come back.
        Settings.Secure.putString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, ComponentName(app, FocusService::class.java).flattenToString())
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.STARTED)
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        waitText("✓ مفعّل")
        click("٣٠ دقيقة")
        click("ابدأ جلسة")
        waitText("الجلسة جارية")
        assertTrue(app.container.prefs.focusEndAt > System.currentTimeMillis() + 25 * 60_000)
        rule.waitForIdle(); captureScreenRoboImage("build/outputs/roborazzi/31_focus_session.png")
        click("إنهاء الجلسة الآن")
        click("إنهاء", exact = true)
        rule.waitUntil(30_000) { app.container.prefs.focusEndAt == 0L }
    }
}
