package com.alhusun.khamsa

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasSetTextAction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alhusun.khamsa.data.ProfileEntity
import com.alhusun.khamsa.data.Rating
import com.alhusun.khamsa.domain.TaskType
import com.alhusun.khamsa.notify.ReminderScheduler
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** A brand-new user goes through onboarding and lands on day 1 of the plan (page 3). */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestHusunApp::class, sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class OnboardingScreensTest {
    init {
        val app: HusunApp = ApplicationProvider.getApplicationContext()
        runBlocking { app.container.db.reset().all(); app.container.prefs.theme = 1 }
    }

    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun shot(name: String) { rule.waitForIdle(); com.github.takahirom.roborazzi.captureScreenRoboImage("build/outputs/roborazzi/$name.png") }
    private fun waitText(t: String) = rule.waitUntil(30_000) { rule.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun next() { rule.onAllNodesWithText("التالي").onFirst().performClick(); rule.waitForIdle() }

    @Test fun onboardingCreatesDay1Plan() {
        waitText("مرحبًا بك")
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("مريم")
        shot("10_onboarding_name")
        next()
        shot("11_onboarding_level")
        next()
        shot("12_onboarding_pace")
        next(); next()
        shot("13_onboarding_times")
        next()
        rule.onAllNodesWithText("ابدأ على بركة الله").onFirst().performClick()
        waitText("اليوم ١ من الخطة")
        shot("14_home_day1")
        val app: HusunApp = ApplicationProvider.getApplicationContext()
        val tasks = runBlocking {
            val pid = app.container.repo.activeProfile()!!.id
            app.container.repo.ensureDay(pid)
        }
        assertEquals("3:0", tasks.first { it.type == TaskType.NEW_MEMO.id }.units)
    }
}

/** Night mode Mushaf and the badge congratulation when Juz 1 is completed. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestHusunApp::class, sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class NightAndBadgeScreensTest {
    init {
        val app: HusunApp = ApplicationProvider.getApplicationContext()
        val c = app.container
        runBlocking {
            c.db.reset().all()
            c.prefs.theme = 2
            c.prefs.lastPage = 21
            val start = LocalDate.now().minusDays(18)
            val pid = c.repo.createProfile(ProfileEntity(name = "عبد الرحمن", startDate = start.toEpochDay()), emptySet(), setOf(1, 2), ReminderScheduler.defaultTimes())
            for (i in 0 until 18) {
                val t = c.repo.ensureDay(pid, start.plusDays(i.toLong()))
                t.filter { it.type != TaskType.NEW_MEMO.id }.forEach { c.repo.completeTask(it.id) }
                c.repo.completeTask(t.first { it.type == TaskType.NEW_MEMO.id }.id, Rating.MASTERED)
            }
            c.repo.ensureDay(pid)
        }
    }

    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun shot(name: String) { rule.waitForIdle(); com.github.takahirom.roborazzi.captureScreenRoboImage("build/outputs/roborazzi/$name.png") }
    private fun waitText(t: String) = rule.waitUntil(30_000) { rule.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Test fun nightModeAndJuzBadge() {
        waitText("اليوم ")
        shot("15_home_night")
        // Memorize page 21, the last page of Juz 1: mark done and rate.
        // The new-memorization card is the last one on the page: scroll to it.
        rule.onAllNodes(androidx.compose.ui.test.hasScrollAction()).onFirst()
            .performScrollToNode(androidx.compose.ui.test.hasText("الحفظ الجديد"))
        rule.waitForIdle()
        val app: HusunApp = ApplicationProvider.getApplicationContext()
        val memo = runBlocking { app.container.repo.ensureDay(app.container.prefs.activeProfile).first { it.type == TaskType.NEW_MEMO.id } }
        assertEquals("21:0", memo.units)
        rule.onAllNodesWithText("تمّ ✓").fetchSemanticsNodes().size.let { n -> rule.onAllNodesWithText("تمّ ✓")[n - 1].performClick() }
        waitText("كيف كان حفظك")
        shot("16_rating_dialog")
        rule.onAllNodesWithText("متقنة").onFirst().performClick()
        waitText("وسام الهدى")
        shot("17_badge_awarded")
        rule.onAllNodesWithText("الحمد لله").onFirst().performClick()
        rule.onAllNodesWithText("المصحف").onFirst().performClick()
        waitText("الجزء ١")
        shot("18_mushaf_night")
    }
}
