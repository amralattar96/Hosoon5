package com.alhusun.khamsa

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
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
        rule.onAllNodesWithText("ابدأ ورد اليوم").onFirst().performClick()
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
        shot("05a_plan_today_table")
        tab("أسبوعي")
        shot("05_plan_weekly")
        tab("شهري")
        shot("06_plan_monthly")

        tab("الاختبار")
        waitText("اختر الآية التالية")
        shot("07a_test_modes")

        // Progress moved into "المزيد" (the bottom bar now has the Test tab).
        tab("المزيد")
        rule.onAllNodesWithText("التقدّم والإنجاز").onFirst().performScrollTo().performClick()
        waitText("المستوى")
        shot("07_progress")
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        waitText("نقطة البداية")
        shot("08_more")
        rule.onAllNodesWithText("نقطة البداية").onFirst().performScrollTo().performClick()
        waitText("المعاينة")
        shot("08b_starting_point")
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        waitText("الأوسمة والشهادات")
        rule.onAllNodesWithText("الأوسمة والشهادات").onFirst().performScrollTo().performClick()
        waitText("وسام الهدى")
        shot("09_badges")
    }

    @Test fun settingsHasNoFirstTubeDayOption() {
        waitText("اليوم ")
        tab("المزيد")
        rule.onAllNodesWithText("الإعدادات").onFirst().performScrollTo().performClick()
        waitText("المظهر")
        shot("19_settings")
        org.junit.Assert.assertEquals(0, rule.onAllNodesWithText("الأنبوب الأول", substring = true).fetchSemanticsNodes().size)
    }

    @Test fun portionsLiveInMoreAndRecalculateThePlan() {
        waitText("اليوم ")
        // Nothing about portions or speed remains in Settings.
        tab("المزيد")
        rule.onAllNodesWithText("الإعدادات").onFirst().performScrollTo().performClick()
        waitText("المظهر")
        for (t in listOf("سرعة الحفظ", "القراءة المستمرة", "مراجعة القريب")) org.junit.Assert.assertEquals(t, 0, rule.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().size)
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        waitText("تعديل الأوراد")
        rule.onAllNodesWithText("تعديل الأوراد").onFirst().performScrollTo().performClick()
        waitText("المعاينة")
        shot("20_portions")
        // Fortress 1 from 2 juz to 1 juz: the student types the amount (2 hizb).
        rule.onNode(androidx.compose.ui.test.hasTestTag("amount_reading")).performTextReplacement("٢")
        waitText("ختمة كل ٣٠ يومًا")
        // An amount out of range is flagged and blocks saving until corrected.
        rule.onNode(androidx.compose.ui.test.hasTestTag("amount_near")).performTextReplacement("500")
        waitText("صحّح المقادير")
        rule.onAllNodesWithText("حفظ").onFirst().assertIsNotEnabled()
        rule.onNode(androidx.compose.ui.test.hasTestTag("amount_near")).performTextReplacement("20")
        rule.onNode(androidx.compose.ui.test.hasTestTag("amount_new_pages")).performTextReplacement("1.5")
        rule.onNode(androidx.compose.ui.test.hasTestTag("amount_new_pages")).performTextReplacement("1")
        // Fortress 2: the student types the number of weekly-prep pages.
        rule.onNode(androidx.compose.ui.test.hasTestTag("amount_weekly_pages")).performScrollTo().performTextReplacement("10")
        rule.waitForIdle()
        shot("20b_portions_typed")
        rule.onAllNodesWithText("حفظ").onFirst().performClick()
        val app: HusunApp = androidx.test.core.app.ApplicationProvider.getApplicationContext()
        fun todayReading() = runBlocking {
            val p = app.container.repo.activeProfile()!!
            app.container.db.tasks().day(p.id, java.time.LocalDate.now().toEpochDay()).firstOrNull { it.type == TaskType.READING.id && it.status == 0 }
        }
        // Saving regenerates today's pending tasks with the new amount (let the main thread run while waiting).
        var tries = 0
        while (todayReading()?.extra2 != 2 && tries++ < 600) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.waitForIdle(); Thread.sleep(100)
        }
        val reading = todayReading()!!
        org.junit.Assert.assertEquals(20, runBlocking { app.container.repo.activeProfile()!!.weeklyPrepHalves })
        org.junit.Assert.assertEquals(15, reading.minutes)
        org.junit.Assert.assertEquals(2, reading.extra2)
    }

    @Test fun updatesListInMoreWithNewDot() {
        waitText("اليوم ")
        tab("المزيد")
        waitText("التحديثات")
        org.junit.Assert.assertEquals(1, rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("تحديث جديد")).fetchSemanticsNodes().size)
        rule.onAllNodesWithText("التحديثات").onFirst().performScrollTo().performClick()
        waitText("الإصدار " + com.alhusun.khamsa.quran.ar(BuildConfig.VERSION_NAME))
        shot("21_updates")
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        waitText("الإعدادات")
        rule.waitForIdle()
        org.junit.Assert.assertEquals(0, rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("تحديث جديد")).fetchSemanticsNodes().size)
    }

    @Test fun scheduleTableIsInteractive() {
        waitText("اليوم ")
        tab("الجدول")
        waitText("إنجاز اليوم")
        val app: HusunApp = androidx.test.core.app.ApplicationProvider.getApplicationContext()
        val pid = runBlocking { app.container.repo.activeProfile()!!.id }
        fun today() = runBlocking { app.container.db.tasks().day(pid, LocalDate.now().toEpochDay()) }
        fun status(type: TaskType) = today().first { it.type == type.id }.status
        fun idleUntil(cond: () -> Boolean) {
            var n = 0
            while (!cond() && n++ < 600) { org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.waitForIdle(); Thread.sleep(50) }
        }
        val reading = rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("لم تتم: القراءة المستمرة (حدرًا)")).onFirst()
        reading.performClick()
        idleUntil { status(TaskType.READING) == 1 }
        org.junit.Assert.assertEquals(1, status(TaskType.READING))
        waitText("إنجاز اليوم: ١ من")
        shot("22_table_checked")
        // Untick reverses it.
        rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("تمّت: القراءة المستمرة (حدرًا)")).onFirst().performClick()
        idleUntil { status(TaskType.READING) == 0 }
        org.junit.Assert.assertEquals(0, status(TaskType.READING))
        // New memorization asks for the self-rating, then the page is memorized and the streak counts today.
        val before = runBlocking { app.container.db.memorized().all(pid).size }
        rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("لم تتم: الحفظ الجديد")).onFirst().performScrollTo().performClick()
        waitText("كيف كان حفظك")
        rule.onAllNodesWithText("متقنة").onFirst().performClick()
        idleUntil { runBlocking { app.container.db.memorized().all(pid).size } == before + 1 }
        org.junit.Assert.assertEquals(1, status(TaskType.NEW_MEMO))
        org.junit.Assert.assertEquals(before + 1, runBlocking { app.container.db.memorized().all(pid).size })
        val streak = runBlocking { app.container.repo.streaks(pid).first }
        org.junit.Assert.assertTrue(streak >= 1)
        // Persists after reopening the app.
        rule.activityRule.scenario.recreate()
        waitText("اليوم ")
        org.junit.Assert.assertEquals(1, status(TaskType.NEW_MEMO))
    }

    @Test fun mushafEditionsAndReciterLibrary() {
        waitText("اليوم ")
        val app: HusunApp = androidx.test.core.app.ApplicationProvider.getApplicationContext()
        tab("المصحف")
        waitText("الجزء ١")
        rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("المصاحف والقرّاء")).onFirst().performClick()
        waitText("مصحف التجويد الملوّن")
        shot("27_library_editions")
        rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("اختيار مصحف التجويد الملوّن")).onFirst().performScrollTo().performClick()
        rule.waitForIdle()
        org.junit.Assert.assertEquals(3, app.container.prefs.mushafEdition)
        // Reciters: search, open details, make default.
        rule.onAllNodesWithText("القرّاء").onFirst().performClick()
        waitText("سور كاملة")
        rule.onAllNodes(androidx.compose.ui.test.hasSetTextAction()).onFirst().performTextInput("الحصري")
        rule.waitForIdle()
        shot("28_library_reciters_search")
        rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("القارئ محمود خليل الحصري (مرتل) 128kbps")).onFirst().performScrollTo().performClick()
        waitText("اجعله القارئ الافتراضي")
        shot("29_reciter_detail")
        rule.onAllNodesWithText("اجعله القارئ الافتراضي").onFirst().performClick()
        var n = 0
        while (runBlocking { app.container.repo.activeProfile()!!.reciter } != "Husary_128kbps" && n++ < 600) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.waitForIdle(); Thread.sleep(50)
        }
        org.junit.Assert.assertEquals("Husary_128kbps", runBlocking { app.container.repo.activeProfile()!!.reciter })
        // Both choices persist after reopening; the Mushaf shows the tajweed edition.
        rule.activityRule.scenario.recreate()
        // The restored details screen shows the saved default.
        waitText("هذا هو القارئ الافتراضي")
        // Back to the Mushaf (details → library → Mushaf), which now shows the tajweed edition.
        repeat(2) { rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }; rule.waitForIdle() }
        org.junit.Assert.assertEquals(3, app.container.prefs.mushafEdition)
        org.junit.Assert.assertEquals("Husary_128kbps", runBlocking { app.container.repo.activeProfile()!!.reciter })
        waitText("دليل ألوان التجويد")
        rule.onAllNodesWithText("دليل ألوان التجويد").onFirst().performClick()
        waitText("إقلاب")
        shot("30_mushaf_tajweed")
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
