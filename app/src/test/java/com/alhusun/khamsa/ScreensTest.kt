package com.alhusun.khamsa

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alhusun.khamsa.data.ProfileEntity
import com.alhusun.khamsa.data.Rating
import com.alhusun.khamsa.domain.MemoUnit
import com.alhusun.khamsa.domain.TaskType
import com.alhusun.khamsa.notify.ReminderScheduler
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * Drives the real app UI (Robolectric, native graphics) through every main screen with a student
 * who has followed the plan for 30 days, and records screenshots to build/outputs/roborazzi.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestHusunApp::class, sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class ScreensTest {

    init {
        // Seed data before the activity starts.
        val app: HusunApp = ApplicationProvider.getApplicationContext()
        val c = app.container
        runBlocking {
            c.db.reset().all()
            val start = LocalDate.now().minusDays(30)
            val pid = c.repo.createProfile(ProfileEntity(name = "عبد الله", startDate = start.toEpochDay()), emptySet(), setOf(1, 2), ReminderScheduler.defaultTimes())
            for (i in 0 until 30) {
                val tasks = c.repo.ensureDay(pid, start.plusDays(i.toLong()))
                tasks.filter { it.type != TaskType.NEW_MEMO.id && i % 6 != 5 }.forEach { c.repo.completeTask(it.id) }
                val memo = tasks.first { it.type == TaskType.NEW_MEMO.id }
                if (i % 9 != 8) c.repo.completeTask(memo.id, if (MemoUnit.decodeAll(memo.units).first().page == 12) Rating.WEAK else Rating.MASTERED)
            }
            c.repo.ensureDay(pid)
            c.db.badges().all(pid).forEach { c.repo.markBadgeSeen(pid, it.badgeId) }
            c.prefs.lastPage = 3
        }
    }

    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun waitText(t: String) = rule.waitUntil(30_000) { rule.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun shot(name: String) { rule.waitForIdle(); rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png") }
    private fun tab(label: String) { rule.onAllNodesWithText(label).onFirst().performClick(); rule.waitForIdle() }

    @Test fun walkThroughScreens() {
        waitText("اليوم ")
        shot("01_home")
        rule.onAllNodesWithText(" ابدأ").onFirst().performClick()
        waitText("المطلوب اليوم")
        shot("02_task_timer")
        rule.activity.onBackPressedDispatcher.let { rule.runOnUiThread { it.onBackPressed() } }
        waitText("اليوم ")

        tab("المصحف")
        waitText("الجزء ١")
        shot("03_mushaf_page3")
        rule.onNodeWithContentDescriptionSafe("وضع التسميع")
        shot("04_memorization_mode")

        tab("الجدول")
        waitText("الختم المتوقع")
        shot("05_plan_weekly")
        tab("شهري")
        shot("06_plan_monthly")

        tab("التقدّم")
        waitText("المستوى")
        shot("07_progress")

        tab("المزيد")
        shot("08_more")
        rule.onAllNodesWithText("الأوسمة والشهادات").onFirst().performClick()
        waitText("وسام الهدى")
        shot("09_badges")
    }

    @Test fun settingsHasNoFirstTubeDayOption() {
        waitText("اليوم ")
        tab("المزيد")
        rule.onAllNodesWithText("الإعدادات").onFirst().performClick()
        waitText("المظهر")
        shot("19_settings")
        org.junit.Assert.assertEquals(0, rule.onAllNodesWithText("الأنبوب الأول", substring = true).fetchSemanticsNodes().size)
    }

    private fun androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, *>.onNodeWithContentDescriptionSafe(desc: String) {
        val nodes = onAllNodes(androidx.compose.ui.test.hasContentDescription(desc)).fetchSemanticsNodes()
        if (nodes.isNotEmpty()) onAllNodes(androidx.compose.ui.test.hasContentDescription(desc)).onFirst().performClick()
        waitForIdle()
        onAllNodesWithText("أظهر الآية التالية").fetchSemanticsNodes().takeIf { it.isNotEmpty() }?.let {
            onAllNodesWithText("أظهر الآية التالية").onFirst().performClick()
            onAllNodesWithText("أظهر الآية التالية").onFirst().performClick()
        }
    }
}
