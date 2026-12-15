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

/** «نقطة البداية» rows in «تعديل الأوراد» on screen (acceptance tests 6, 7, 14, 15, 16). */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestHusunApp::class, sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class WirdStartScreenTest {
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
        c.db.tasks().day(pid, LocalDate.now().toEpochDay()).firstOrNull { it.type == TaskType.READING.id && it.status == 0 }
    }

    @Test fun rowsShowPositionsAndReadingStartsAtJuz7() {
        openPortions()
        shot("50_wird_start_rows")
        // 6: every wird shows its quantity and its starting point (juz, page, surah).
        for ((w, label) in listOf(
            Wird.READING to "الجزء ١ – صفحة ١ – سورة الفاتحة", Wird.PREP to "صفحة ٢٠١", Wird.FAR to "الأنبوب",
            Wird.NEAR to "صفحة ١٨١", Wird.NEW_MEMO to "صفحة ٢٠١",
        )) {
            row(w).performScrollTo()
            waitText(label)
        }
        // 7: reading from juz 7 → page 121.
        row(Wird.READING).performScrollTo().performClick()
        waitText("نقطة بداية القراءة المستمرة")
        inDialog("٧").performScrollTo().performClick()
        waitText("صفحة ١٢١ — سورة المائدة")
        shot("51_wird_picker")
        inDialog("متابعة").performClick()
        waitText("تأكيد نقطة بداية القراءة المستمرة")
        waitText("من: الجزء ١ – صفحة ١")
        waitText("إلى: الجزء ٧ – صفحة ١٢١ – سورة المائدة")
        shot("52_wird_confirm")
        inDialog("تأكيد").performClick()
        waitText("الجزء ٧ – صفحة ١٢١ – سورة المائدة")
        rule.waitUntil(10_000) { todayReading()?.let { PageRange.decodeAll(it.ranges).pages().first() } == 121 }
        // 15: «استعادة الموضع الحالي» brings it back to the progress position.
        rule.onAllNodes(hasContentDescription("استعادة الموضع الحالي: القراءة المستمرة")).onFirst().performScrollTo().performClick()
        waitText("يعود ورد القراءة المستمرة")
        inDialog("تأكيد").performClick()
        rule.waitUntil(10_000) { todayReading()?.let { PageRange.decodeAll(it.ranges).pages().first() } == 1 }
        // The save has finished once the positions reload (the restore action disappears).
        rule.waitUntil(10_000) { rule.onAllNodes(hasContentDescription("استعادة الموضع الحالي: القراءة المستمرة")).fetchSemanticsNodes().isEmpty() }
        waitText("الجزء ١ – صفحة ١ – سورة الفاتحة")
        assertFalse(runBlocking { c.repo.hasWirdOverrides(c.repo.profile(pid)!!) })
    }

    @Test fun nearBeyondTheFrontWarnsAndCancelSavesNothing() {
        openPortions()
        val before = runBlocking { c.repo.profile(pid) }
        row(Wird.NEAR).performScrollTo().performClick()
        waitText("نقطة بداية مراجعة القريب")
        inDialog("١١").performScrollTo().performClick() // juz 11 starts after the last memorized page (200)
        inDialog("متابعة").performClick()
        waitText("تنبيه: هذه النافذة تتجاوز آخر صفحة حفظتها")
        waitText("تأكيد رغم التنبيه")
        shot("53_wird_warning")
        inDialog("إلغاء").performClick()
        rule.waitForIdle()
        assertEquals(before, runBlocking { c.repo.profile(pid) })
    }
}
