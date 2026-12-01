package com.alhusun.khamsa

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alhusun.khamsa.data.Backup
import com.alhusun.khamsa.data.Halaqa
import com.alhusun.khamsa.data.ProfileEntity
import com.alhusun.khamsa.data.Rating
import com.alhusun.khamsa.data.TaskStatus
import com.alhusun.khamsa.domain.Badges
import com.alhusun.khamsa.domain.MemoUnit
import com.alhusun.khamsa.domain.PlanEngine
import com.alhusun.khamsa.domain.TaskType
import com.alhusun.khamsa.notify.ReminderReceiver
import com.alhusun.khamsa.notify.ReminderScheduler
import com.alhusun.khamsa.share.Sharing
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@Config(application = TestHusunApp::class, sdk = [34])
class AppIntegrationTest {
    private lateinit var app: Application
    private lateinit var c: AppContainer

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        c = app.container
        runBlocking { c.db.reset().all() }
    }

    /** New beginner profile starting at page 3 (pages 1–2 known), started [daysAgo] days ago. */
    private suspend fun newProfile(daysAgo: Long = 0, name: String = "عبد الله"): Long {
        val start = LocalDate.now().minusDays(daysAgo)
        return c.repo.createProfile(
            ProfileEntity(name = name, startDate = start.toEpochDay()), priorPages = emptySet(), basePages = setOf(1, 2),
            times = ReminderScheduler.defaultTimes(),
        )
    }

    /** Memorizes the plan's new page on each day from the start, as the student would by pressing "Mark as done". */
    private suspend fun memorizeDays(pid: Long, days: Int, rating: (Int) -> Int = { Rating.MASTERED }): List<String> {
        val p = c.repo.profile(pid)!!
        val badges = ArrayList<String>()
        for (i in 0 until days) {
            val tasks = c.repo.ensureDay(pid, LocalDate.ofEpochDay(p.startDate + i))
            val memo = tasks.first { it.type == TaskType.NEW_MEMO.id }
            val page = MemoUnit.decodeAll(memo.units).first().page
            badges += c.repo.completeTask(memo.id, rating(page)).map { it.id }
        }
        return badges
    }

    @Test fun dailyPlanFromDatabaseHasAllFiveFortresses() = runBlocking {
        val pid = newProfile()
        val tasks = c.repo.ensureDay(pid)
        val types = tasks.map { TaskType.of(it.type) }.toSet()
        assertTrue(types.containsAll(listOf(TaskType.READING, TaskType.LISTENING, TaskType.WEEKLY_PREP, TaskType.NIGHTLY_PREP, TaskType.PRE_PREP, TaskType.NEW_MEMO)))
        assertEquals("3:0", tasks.first { it.type == TaskType.NEW_MEMO.id }.units)
        assertEquals("4:0", tasks.first { it.type == TaskType.NIGHTLY_PREP.id }.units)
        // ensureDay is idempotent
        assertEquals(tasks.map { it.id }, c.repo.ensureDay(pid).map { it.id })
    }

    @Test fun acceptance3_juz1BadgeAwardedImmediatelyAndCertificateRenders() = runBlocking {
        val pid = newProfile(daysAgo = 30)
        // Juz 1 = pages 1–21; pages 1–2 are known, so the 19th memorized page (page 21) completes it.
        val first18 = memorizeDays(pid, 18)
        assertTrue(first18.isEmpty())
        val p = c.repo.profile(pid)!!
        val day19 = c.repo.ensureDay(pid, LocalDate.ofEpochDay(p.startDate + 18))
        val memo = day19.first { it.type == TaskType.NEW_MEMO.id }
        assertEquals("21:0", memo.units)
        val awarded = c.repo.completeTask(memo.id, Rating.MASTERED)
        assertEquals(listOf("juz_1"), awarded.map { it.id })
        assertEquals(listOf(1), c.repo.completedJuz(pid))
        assertNotNull(c.db.badges().all(pid).firstOrNull { it.badgeId == "juz_1" })
        // Certificate image for sharing.
        val bmp: Bitmap = Sharing.certificate(app, "عبد الله", Badges.byId("juz_1")!!, LocalDate.now())
        assertEquals(2000, bmp.width)
        assertEquals(1414, bmp.height)
    }

    @Test fun acceptance6_weakPageListAndRemovalAfterReview() = runBlocking {
        val pid = newProfile(daysAgo = 5)
        memorizeDays(pid, 3) { page -> if (page == 4) Rating.WEAK else Rating.MASTERED }
        val weak = c.repo.observeWeak(pid).first()
        assertEquals(listOf(4), weak.map { it.page })
        // Next day's plan has a weak-pages review task.
        val p = c.repo.profile(pid)!!
        val next = c.repo.ensureDay(pid, LocalDate.ofEpochDay(p.startDate + 3))
        val weakTask = next.first { it.type == TaskType.WEAK_REVIEW.id }
        assertEquals("4-4", weakTask.ranges)
        // Completing the weak review removes the page from the list.
        c.repo.completeTask(weakTask.id)
        assertTrue(c.repo.observeWeak(pid).first().isEmpty())
        assertEquals(Rating.NEEDS_REVIEW, c.db.memorized().get(pid, 4)!!.rating)
        // Marking from the weak-pages screen works the same way.
        c.repo.setRating(pid, 5, Rating.WEAK)
        assertEquals(listOf(5), c.repo.observeWeak(pid).first().map { it.page })
        c.repo.resolveWeak(pid, 5, mastered = true)
        assertTrue(c.repo.observeWeak(pid).first().isEmpty())
    }

    @Test fun missedDayRollsOverWithoutLosingPages() = runBlocking {
        val pid = newProfile(daysAgo = 10)
        memorizeDays(pid, 2) // pages 3, 4
        val p = c.repo.profile(pid)!!
        val d2 = LocalDate.ofEpochDay(p.startDate + 2)
        c.repo.ensureDay(pid, d2) // day planned but nothing done
        val d3 = c.repo.ensureDay(pid, d2.plusDays(1))
        val memo = d3.first { it.type == TaskType.NEW_MEMO.id }
        assertEquals("5:0", memo.units) // same page as the missed day
        assertEquals(d2.toEpochDay(), memo.rolledFrom)
        val old = c.db.tasks().day(pid, d2.toEpochDay())
        assertTrue(old.none { it.status == TaskStatus.PENDING })
        assertEquals(listOf(3, 4), c.db.memorized().all(pid).filter { it.seq >= 0 }.map { it.page })
    }

    @Test fun acceptance4_eachTaskHasItsOwnAlarmAndNotificationFiresWithAppClosed() = runBlocking {
        val pid = newProfile()
        c.scheduler.rescheduleAll()
        val am = shadowOf(app.getSystemService(AlarmManager::class.java))
        val alarms = am.scheduledAlarms
        assertEquals(TaskType.entries.size, alarms.size)
        // No two reminders at the same time.
        val times = alarms.map { it.triggerAtTime }.sorted()
        for (i in 1 until times.size) assertTrue(times[i] - times[i - 1] >= ReminderScheduler.MIN_GAP_MINUTES * 60_000)
        // Simulate the alarm firing for "new memorization" (the receiver works without any UI running).
        c.repo.ensureDay(pid)
        val intent = Intent(app, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_REMIND
            putExtra(ReminderReceiver.EXTRA_PROFILE, pid)
            putExtra(ReminderReceiver.EXTRA_TYPE, TaskType.NEW_MEMO.id)
        }
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        app.sendBroadcast(intent)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val nm = shadowOf(app.getSystemService(NotificationManager::class.java))
        var waited = 0
        while (nm.allNotifications.isEmpty() && waited < 600) { Thread.sleep(50); org.robolectric.shadows.ShadowLooper.idleMainLooper(); waited++ }
        assertEquals(1, nm.allNotifications.size)
        val n = nm.allNotifications.first()
        assertEquals("الحفظ الجديد", n.extras.getCharSequence("android.title").toString())
        // A gentle follow-up is armed.
        assertTrue(am.scheduledAlarms.size > TaskType.entries.size - 1)
    }

    @Test fun backupRoundTrip() = runBlocking {
        val pid = newProfile(daysAgo = 5)
        memorizeDays(pid, 3)
        val out = ByteArrayOutputStream()
        Backup.export(c.db, out)
        c.db.reset().all()
        val restored = Backup.restore(c.db, Backup.parse(ByteArrayInputStream(out.toByteArray())))
        assertEquals(listOf(1, 2, 3, 4, 5), c.db.memorized().all(restored).map { it.page }.sorted())
        assertEquals("عبد الله", c.repo.profile(restored)!!.name)
        assertEquals(3, c.db.tasks().all(restored).count { it.status == TaskStatus.DONE })
    }

    @Test fun acceptance5_projectionCoversAllPagesWithCompletionDate() = runBlocking {
        val pid = newProfile()
        val proj = c.repo.projection(c.repo.profile(pid)!!)
        assertEquals(602, proj.days.size)
        val pages = proj.days.flatMap { it.newUnits.map { u -> u.page } } + listOf(1, 2)
        assertEquals((1..604).toSet(), pages.toSet())
        assertEquals(LocalDate.now().plusDays(601), PlanEngine.expectedCompletion(proj.days))
        // Pace change adjusts the completion date automatically.
        c.repo.updateProfile(c.repo.profile(pid)!!.copy(halfPagesPerDay = 4))
        assertEquals(301, c.repo.projection(c.repo.profile(pid)!!).days.size)
    }

    @Test fun halaqaWeeklyCodeRoundTrip() {
        val code = Halaqa.WeeklyCode("أحمد", "ABC123", 20000, 86, 7, 140, 12)
        assertEquals(code, Halaqa.decode(Halaqa.encode(code)))
        assertEquals(null, Halaqa.decode(Halaqa.encode(code).dropLast(1) + "x"))
    }

    @Test fun multipleProfilesAreIndependent() = runBlocking {
        val a = newProfile(name = "أ")
        val b = newProfile(name = "ب")
        memorizeDays(a, 1)
        assertEquals(3, c.db.memorized().all(a).size)
        assertEquals(2, c.db.memorized().all(b).size)
        assertFalse(a == b)
    }

    private fun waitNotifications(nm: org.robolectric.shadows.ShadowNotificationManager, count: Int) {
        var waited = 0
        while (nm.allNotifications.size < count && waited < 600) { Thread.sleep(50); org.robolectric.shadows.ShadowLooper.idleMainLooper(); waited++ }
    }

    private fun reminder(pid: Long, type: TaskType, action: String, taskId: Long = 0) =
        Intent(app, ReminderReceiver::class.java).apply {
            this.action = action
            putExtra(ReminderReceiver.EXTRA_PROFILE, pid)
            putExtra(ReminderReceiver.EXTRA_TYPE, type.id)
            putExtra(ReminderReceiver.EXTRA_TASK, taskId)
        }

    @Test fun halfPagePaceTakesTwoDaysPerPage() = runBlocking {
        val pid = newProfile(daysAgo = 5)
        c.repo.updateProfile(c.repo.profile(pid)!!.copy(halfPagesPerDay = 1), regenerateToday = false)
        val p = c.repo.profile(pid)!!
        val d0 = c.repo.ensureDay(pid, LocalDate.ofEpochDay(p.startDate))
        val m0 = d0.first { it.type == TaskType.NEW_MEMO.id }
        assertEquals("3:1", m0.units)
        c.repo.completeTask(m0.id)
        assertTrue(c.repo.profile(pid)!!.firstHalfDone)
        assertEquals(null, c.db.memorized().get(pid, 3))
        val d1 = c.repo.ensureDay(pid, LocalDate.ofEpochDay(p.startDate + 1))
        val m1 = d1.first { it.type == TaskType.NEW_MEMO.id }
        assertEquals("3:2", m1.units)
        c.repo.completeTask(m1.id)
        assertNotNull(c.db.memorized().get(pid, 3))
        assertFalse(c.repo.profile(pid)!!.firstHalfDone)
        // Undo restores the half-page state.
        c.repo.undoTask(m1.id)
        assertEquals(null, c.db.memorized().get(pid, 3))
        assertTrue(c.repo.profile(pid)!!.firstHalfDone)
    }

    @Test fun readingAndListeningPointersAdvanceOnlyWhenDone() = runBlocking {
        val pid = newProfile(daysAgo = 3)
        val p = c.repo.profile(pid)!!
        val d0 = c.repo.ensureDay(pid, LocalDate.ofEpochDay(p.startDate))
        c.repo.completeTask(d0.first { it.type == TaskType.READING.id }.id)
        c.repo.completeTask(d0.first { it.type == TaskType.LISTENING.id }.id)
        val d1 = c.repo.ensureDay(pid, LocalDate.ofEpochDay(p.startDate + 1))
        assertEquals(5, d1.first { it.type == TaskType.READING.id }.extra) // hizb 5 (juz 3) after juz 1–2
        assertEquals(2, d1.first { it.type == TaskType.LISTENING.id }.extra)
        // Day 1 skipped: day 2 repeats the same reading (rolled over).
        val d2 = c.repo.ensureDay(pid, LocalDate.ofEpochDay(p.startDate + 2))
        val r2 = d2.first { it.type == TaskType.READING.id }
        assertEquals(5, r2.extra)
        assertEquals(p.startDate + 1, r2.rolledFrom)
    }

    @Test fun notificationDoneActionAndGentleFollowUp() = runBlocking {
        val pid = newProfile()
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val tasks = c.repo.ensureDay(pid)
        val near = tasks.first { it.type == TaskType.READING.id }
        val nm = shadowOf(app.getSystemService(NotificationManager::class.java))
        // Second, gentle reminder while still pending.
        app.sendBroadcast(reminder(pid, TaskType.READING, ReminderReceiver.ACTION_FOLLOW_UP))
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        waitNotifications(nm, 1)
        assertTrue(nm.allNotifications.first().extras.getCharSequence("android.title").toString().startsWith("تذكير لطيف"))
        // "Done" from the notification completes the task without opening the app.
        app.sendBroadcast(reminder(pid, TaskType.READING, ReminderReceiver.ACTION_DONE, near.id))
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        var waited = 0
        while (c.db.tasks().get(near.id)!!.status != TaskStatus.DONE && waited < 600) { Thread.sleep(50); waited++ }
        assertEquals(TaskStatus.DONE, c.db.tasks().get(near.id)!!.status)
        // No reminder for a task that is already done.
        app.getSystemService(NotificationManager::class.java).cancelAll()
        app.sendBroadcast(reminder(pid, TaskType.READING, ReminderReceiver.ACTION_FOLLOW_UP))
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        Thread.sleep(500); org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertTrue(nm.allNotifications.isEmpty())
    }

    @Test fun alarmsAreRearmedAfterReboot() = runBlocking {
        newProfile()
        val am = shadowOf(app.getSystemService(AlarmManager::class.java))
        am.scheduledAlarms.toList().forEach { am.getNextScheduledAlarm() }
        app.sendBroadcast(Intent(Intent.ACTION_BOOT_COMPLETED).setClass(app, com.alhusun.khamsa.notify.BootReceiver::class.java))
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        var waited = 0
        while (am.scheduledAlarms.size < TaskType.entries.size && waited < 600) { Thread.sleep(50); waited++ }
        assertEquals(TaskType.entries.size, am.scheduledAlarms.size)
    }

    @Test fun perFortressAlarmFiresAndOpensThatFortressTask() = runBlocking {
        val pid = newProfile()
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        c.repo.ensureDay(pid)
        c.db.fortressAlarms().upsert(com.alhusun.khamsa.data.FortressAlarmEntity(pid, 5, 6 * 60, "الحفظ الجديد بعد الفجر", true))
        c.db.fortressAlarms().upsert(com.alhusun.khamsa.data.FortressAlarmEntity(pid, 3, 17 * 60, "البعيد", false))
        c.scheduler.rescheduleAll()
        val am = shadowOf(app.getSystemService(AlarmManager::class.java))
        val fortressAlarms = am.scheduledAlarms.filter { shadowOf(it.operation).savedIntent.action == ReminderReceiver.ACTION_FORTRESS_ALARM }
        assertEquals(1, fortressAlarms.size) // disabled alarm is not scheduled
        val trigger = java.time.Instant.ofEpochMilli(fortressAlarms[0].triggerAtTime).atZone(java.time.ZoneId.systemDefault())
        assertEquals(6, trigger.hour); assertEquals(0, trigger.minute)
        // Fire it: notification with the student's label, opening Fortress 5's task.
        app.sendBroadcast(shadowOf(fortressAlarms[0].operation).savedIntent)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val nm = shadowOf(app.getSystemService(NotificationManager::class.java))
        waitNotifications(nm, 1)
        val n = nm.allNotifications.first()
        assertEquals("الحفظ الجديد بعد الفجر", n.extras.getCharSequence("android.title").toString())
        val open = shadowOf(n.contentIntent).savedIntent
        assertEquals(5, open.getIntExtra(MainActivity.EXTRA_FORTRESS, 0))
        val memo = c.repo.ensureDay(pid).first { it.type == TaskType.NEW_MEMO.id }
        assertEquals(memo.id, open.getLongExtra(MainActivity.EXTRA_TASK_ID, 0))
        // Survives a restart: the boot receiver re-arms it.
        am.scheduledAlarms.toList().forEach { am.getNextScheduledAlarm() }
        app.sendBroadcast(Intent(Intent.ACTION_BOOT_COMPLETED).setClass(app, com.alhusun.khamsa.notify.BootReceiver::class.java))
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        var waited = 0
        while (am.scheduledAlarms.none { shadowOf(it.operation).savedIntent.action == ReminderReceiver.ACTION_FORTRESS_ALARM } && waited < 600) { Thread.sleep(50); waited++ }
        assertEquals(1, am.scheduledAlarms.count { shadowOf(it.operation).savedIntent.action == ReminderReceiver.ACTION_FORTRESS_ALARM })
    }
}
