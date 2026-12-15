package com.alhusun.khamsa

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alhusun.khamsa.data.ProfileEntity
import com.alhusun.khamsa.data.Wird
import com.alhusun.khamsa.domain.PageRange
import com.alhusun.khamsa.domain.TaskType
import com.alhusun.khamsa.domain.pages
import com.alhusun.khamsa.notify.ReminderScheduler
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Acceptance test 16 on screen: changing the global «نقطة البداية» asks about per-wird overrides. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestHusunApp::class, sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class WirdOverridesQuestionTest {
    private val app: HusunApp = ApplicationProvider.getApplicationContext()
    private val c = app.container
    private val pid: Long

    init {
        pid = runBlocking {
            c.db.reset().all()
            val id = c.repo.createProfile(ProfileEntity(name = "عبد الله", startDate = LocalDate.now().toEpochDay()), emptySet(), setOf(1, 2), ReminderScheduler.defaultTimes())
            c.repo.setStartingPoint(id, 200) // far pages 3..180, near 181..200, next page 201
            c.repo.ensureDay(id)
            c.prefs.dismissStartPointCard(id)
            id
        }
    }

    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun waitText(t: String) = rule.waitUntil(30_000) { rule.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun shot(name: String) { rule.waitForIdle(); captureScreenRoboImage("build/outputs/roborazzi/$name.png") }
    private fun inDialog(t: String) = rule.onAllNodes(hasText(t) and hasAnyAncestor(isDialog())).onFirst()
    private fun row(w: Wird) = rule.onAllNodes(hasTestTag("wird_start_${w.name}")).onFirst()
    private fun openPortions() {
        waitText("اليوم ")
        rule.onAllNodesWithText("المزيد").onFirst().performClick()
        waitText("تعديل الأوراد")
        rule.onAllNodesWithText("تعديل الأوراد").onFirst().performScrollTo().performClick()
        waitText("المعاينة")
        waitText("الجزء ١ – صفحة ١ – سورة الفاتحة")
    }
    private fun todayReading() = runBlocking {
        c.db.tasks().day(pid, LocalDate.now().toEpochDay()).first { it.type == TaskType.READING.id && it.status == 0 }
    }

    @Test fun globalStartingPointAsksAboutWirdOverrides() {
        runBlocking { c.repo.applyWirdStart(c.repo.previewWirdStart(pid, Wird.READING, hizb = 13)) }
        openPortions()
        // The new-memorization row opens the global «نقطة البداية» (same picker, preview and confirmation).
        row(Wird.NEW_MEMO).performScrollTo().performClick()
        waitText("آخر صفحة حفظتها")
        rule.onAllNodesWithText("ابدأ من هنا").onFirst().performScrollTo().performClick()
        waitText("تأكيد نقطة البداية")
        inDialog("ابدأ من هنا").performClick()
        waitText("نقاط بداية الأوراد")
        shot("54_wird_overrides_question")
        inDialog("الإبقاء على تعديلاتي").performClick()
        // The new global point is saved (third log entry) and the student's per-wird edit is kept.
        // Let the main thread run while the save finishes (as in ScreensTest).
        var tries = 0
        while (runBlocking { c.db.activityLog().all(pid).size } < 3 && tries++ < 600) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.waitForIdle(); Thread.sleep(100)
        }
        assertEquals(3, runBlocking { c.db.activityLog().all(pid).size })
        assertTrue(runBlocking { c.repo.hasWirdOverrides(c.repo.profile(pid)!!) })
        assertEquals(12, runBlocking { c.repo.profile(pid)!!.readingShift })
    }
}
