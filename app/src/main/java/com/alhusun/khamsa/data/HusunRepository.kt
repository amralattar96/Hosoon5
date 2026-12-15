package com.alhusun.khamsa.data

import android.content.Context
import com.alhusun.khamsa.Prefs
import com.alhusun.khamsa.domain.Badges
import com.alhusun.khamsa.domain.BadgeDef
import com.alhusun.khamsa.domain.Levels
import com.alhusun.khamsa.domain.MemoState
import com.alhusun.khamsa.domain.MemoUnit
import com.alhusun.khamsa.domain.PageRange
import com.alhusun.khamsa.domain.PlanConfig
import com.alhusun.khamsa.domain.PlanEngine
import com.alhusun.khamsa.domain.PlannedTask
import com.alhusun.khamsa.domain.TaskType
import com.alhusun.khamsa.domain.pageCount
import com.alhusun.khamsa.domain.pages
import com.alhusun.khamsa.quran.QuranData
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class DayStat(val date: LocalDate, val total: Int, val done: Int, val committed: Boolean)

data class ProgressStats(
    val memorizedPages: Int,
    val completedJuz: List<Int>,
    val percent: Double,
    val streak: Int,
    val bestStreak: Int,
    val points: Int,
    val reviewedPages: Int,
    val committedDays: Int,
    val weekPagesNew: Int,
    val weekPagesReviewed: Int,
    val weekCommitment: Int,
    val monthPagesNew: Int,
    val monthPagesReviewed: Int,
    val monthCommitment: Int,
    val expectedFinish: LocalDate?,
    val weakCount: Int,
    val correctTests: Int,
    val totalTests: Int,
)

const val FIRST_PAGE = 3

private suspend fun AppDatabase.withTransactionCompat(block: suspend () -> Unit) = withTransaction { block() }

class HusunRepository(
    private val context: Context,
    val db: AppDatabase,
    val prefs: Prefs,
    val quran: suspend () -> QuranData,
) {
    private val planMutex = Mutex()

    fun today(): LocalDate = LocalDate.now()

    // ---------------------------------------------------------------- profiles

    fun observeProfiles(): Flow<List<ProfileEntity>> = db.profiles().observeAll()
    fun observeProfile(id: Long): Flow<ProfileEntity?> = db.profiles().observe(id)
    suspend fun profile(id: Long) = db.profiles().get(id)

    suspend fun activeProfile(): ProfileEntity? {
        val id = prefs.activeProfile
        return db.profiles().get(id) ?: db.profiles().all().firstOrNull()?.also { prefs.activeProfile = it.id }
    }

    /**
     * Creates a student profile.
     * @param priorPages pages already memorized before starting (reviewed in the cycle)
     * @param basePages pages known and kept outside the review cycle (Al-Fatiha and page 2 for a start at page 3)
     */
    suspend fun createProfile(profile: ProfileEntity, priorPages: Set<Int>, basePages: Set<Int>, times: List<TaskTimeEntity>): Long {
        val id = db.profiles().insert(profile)
        prefs.activeProfile = id
        val day = profile.startDate
        val rows = ArrayList<MemorizedPageEntity>()
        basePages.forEach { rows += MemorizedPageEntity(id, it, -1, Rating.MASTERED, day, Source.BASE) }
        priorPages.filter { it !in basePages }.sorted().forEachIndexed { i, p ->
            rows += MemorizedPageEntity(id, p, i, Rating.NEEDS_REVIEW, day, Source.PRIOR)
        }
        db.memorized().upsertAll(rows)
        db.taskTimes().upsertAll(times.map { it.copy(profileId = id) })
        checkBadges(id, silent = true)
        return id
    }

    private val createMutex = Mutex()

    /**
     * First launch: creates the first student silently with the book's defaults (Madinah Mushaf,
     * Sheikh Al-Minshawi, start at page 3 with Al-Fatiha and page 2 known), so the app opens directly
     * to the daily plan with no intro screens. Does nothing if a profile already exists.
     */
    suspend fun ensureDefaultProfile(): Long = createMutex.withLock {
        db.profiles().all().firstOrNull()?.let { return@withLock it.id }
        val id = createDefaultProfile("طالب القرآن", 3, emptySet(), setOf(1, 2))
        ensureDay(id)
        id
    }

    /** A student with the default plan settings (used by first launch and "add student"). */
    suspend fun createDefaultProfile(name: String, startPage: Int, prior: Set<Int>, base: Set<Int>): Long =
        createProfile(
            ProfileEntity(name = name, startDate = today().toEpochDay(), level = if (prior.isEmpty()) "beginner" else "some", startPage = startPage),
            prior, base, com.alhusun.khamsa.notify.ReminderScheduler.defaultTimes(),
        )

    suspend fun updateProfile(p: ProfileEntity, regenerateToday: Boolean = true) {
        db.profiles().update(p)
        if (regenerateToday) regenerateDay(p.id, today())
    }

    suspend fun deleteProfile(id: Long) {
        db.recordings().all(id).forEach { File(recordingsDir(id), it.fileName).delete() }
        db.profiles().delete(id)
        db.memorized().deleteAll(id)
        db.fortressAlarms().deleteForProfile(id)
        db.testSessions().deleteForProfile(id)
        db.activityLog().deleteForProfile(id)
        db.halaqa().circles(id).forEach { db.halaqa().deleteEntries(it.id); db.halaqa().deleteCircle(it.id) }
        if (prefs.activeProfile == id) prefs.activeProfile = db.profiles().all().firstOrNull()?.id ?: 0
    }

    fun recordingsDir(pid: Long) = File(context.filesDir, "recordings/$pid").apply { mkdirs() }

    // ---------------------------------------------------------------- state & plan

    fun config(p: ProfileEntity) = PlanConfig(
        halfPagesPerDay = p.halfPagesPerDay,
        readingHizbPerDay = p.readingHizbPerDay,
        listeningHizbPerDay = p.listeningHizbPerDay,
        weeklyPrep = p.weeklyPrep,
        nightlyPrepMinutes = p.nightlyPrepMinutes,
        prePrepMinutes = p.prePrepMinutes,
        weeklyPrepHalves = p.weeklyPrepHalves,
        weeklyPrepMinutes = p.weeklyPrepMinutes,
        nightlyPrepHalves = p.nightlyPrepHalves,
        prePrepHalves = p.prePrepHalves,
        newMemoMinutes = p.newMemoMinutes,
        nearSize = p.nearPages,
        tubeSize = p.farPagesPerDay,
        firstTubeDay = DayOfWeek.of(p.firstTubeDay),
    )

    suspend fun memoState(p: ProfileEntity): MemoState {
        val pages = db.memorized().all(p.id)
        val order = pages.filter { it.source != Source.BASE }.sortedBy { it.seq }.map { it.page }
        val memorized = pages.map { it.page }.toSet()
        return MemoState(
            reviewOrder = order,
            remaining = PlanEngine.memorizationSequence(p.startPage, memorized),
            firstHalfDone = p.firstHalfDone,
            // Per-wird starting points are offsets on top of the progress-derived positions.
            readingHizb = shiftHizb(p.readingHizb, p.readingShift),
            listeningHizb = shiftHizb(p.listeningHizb, p.listeningShift),
            weakPages = pages.filter { it.rating == Rating.WEAK }.map { it.page },
            farCursor = p.farCursor + p.farCursorShift,
            prepOffset = p.prepOffset, farTubeShift = p.farTubeShift, nearOffset = p.nearOffset,
        )
    }

    fun observeDay(pid: Long, date: LocalDate) = db.tasks().observeDay(pid, date.toEpochDay())

    /**
     * Makes sure the plan for [date] exists. Pending tasks from earlier days are rolled over: a missed
     * far review is carried into this day; a missed new page / near review / reading / listening is
     * naturally the same today (the plan is derived from real progress), and today's task is marked
     * as carried over. Missed days therefore never lose memorized pages.
     */
    suspend fun ensureDay(pid: Long, date: LocalDate = today()): List<TaskEntity> = planMutex.withLock {
        val existing = db.tasks().day(pid, date.toEpochDay())
        if (existing.isNotEmpty()) return@withLock existing
        val p = db.profiles().get(pid) ?: return@withLock emptyList()
        if (date.toEpochDay() < p.startDate) return@withLock emptyList()
        generate(p, date, rollOver = true)
    }

    private suspend fun generate(p: ProfileEntity, date: LocalDate, rollOver: Boolean, skipTypes: Set<Int> = emptySet()): List<TaskEntity> {
        val q = quran()
        val state = memoState(p)
        val planned = PlanEngine.planFor(date, state, config(p), { q.juzPages(it) }, { q.hizbPages(it) })
            .filter { it.type.id !in skipTypes }
        val day = date.toEpochDay()
        val out = ArrayList<TaskEntity>()
        val pendingBefore = if (rollOver) db.tasks().pendingBefore(p.id, day) else emptyList()
        val rolledFromByType = HashMap<Int, Long>()
        val updates = ArrayList<TaskEntity>()
        for (old in pendingBefore) {
            val origin = if (old.rolledFrom != 0L) old.rolledFrom else old.date
            if (old.type == TaskType.FAR_REVIEW.id) {
                val sameAsToday = planned.any { it.type == TaskType.FAR_REVIEW && PageRange.encodeAll(it.ranges) == old.ranges }
                if (!sameAsToday) {
                    out += old.copy(id = 0, date = day, status = TaskStatus.PENDING, rolledFrom = origin, sortOrder = sortKey(TaskType.FAR_REVIEW) - 1)
                }
                updates += old.copy(status = TaskStatus.ROLLED)
            } else {
                updates += old.copy(status = if (planned.any { it.type.id == old.type }) TaskStatus.ROLLED else TaskStatus.MISSED)
                if (old.type != TaskType.WEEKLY_PREP.id && old.type != TaskType.NIGHTLY_PREP.id && old.type != TaskType.PRE_PREP.id) {
                    rolledFromByType[old.type] = minOf(rolledFromByType[old.type] ?: Long.MAX_VALUE, origin)
                }
            }
        }
        if (updates.isNotEmpty()) db.tasks().updateAll(updates)
        for (t in planned) out += t.toEntity(p.id, day, rolledFromByType[t.type.id] ?: 0L)
        val ids = db.tasks().insertAll(out)
        return out.mapIndexed { i, t -> t.copy(id = ids[i]) }.sortedBy { it.sortOrder }
    }

    private fun sortKey(t: TaskType) = t.fortress * 10 + t.id

    private fun PlannedTask.toEntity(pid: Long, day: Long, rolledFrom: Long) = TaskEntity(
        profileId = pid, date = day, type = type.id, ranges = PageRange.encodeAll(ranges), units = MemoUnit.encodeAll(units),
        minutes = minutes, pageCount = pageCount, extra = extra, extra2 = extra2, rolledFrom = rolledFrom, sortOrder = sortKey(type),
    )

    /** Recomputes the pending tasks of a day (after a pace or settings change). Completed tasks are kept. */
    suspend fun regenerateDay(pid: Long, date: LocalDate) = planMutex.withLock {
        val p = db.profiles().get(pid) ?: return@withLock
        val existing = db.tasks().day(pid, date.toEpochDay())
        if (existing.isEmpty()) return@withLock
        val doneTypes = existing.filter { it.status == TaskStatus.DONE }.map { it.type }.toSet()
        val rolled = existing.filter { it.status == TaskStatus.PENDING && it.rolledFrom != 0L && it.type == TaskType.FAR_REVIEW.id }
        db.tasks().deletePendingOfDay(pid, date.toEpochDay())
        generate(p, date, rollOver = false, skipTypes = doneTypes)
        if (rolled.isNotEmpty()) db.tasks().insertAll(rolled.map { it.copy(id = 0) })
    }

    // ---------------------------------------------------------------- completing tasks

    /**
     * Marks a task done and applies its effect. For new memorization, [rating] is the student's
     * self-assessment (Rating.*). Returns badges awarded by this action.
     */
    suspend fun completeTask(taskId: Long, rating: Int = Rating.NEEDS_REVIEW): List<BadgeDef> = planMutex.withLock {
        val t = db.tasks().get(taskId) ?: return@withLock emptyList()
        if (t.status == TaskStatus.DONE) return@withLock emptyList()
        val p = db.profiles().get(t.profileId) ?: return@withLock emptyList()
        db.tasks().update(t.copy(status = TaskStatus.DONE, completedAt = System.currentTimeMillis()))
        when (TaskType.of(t.type)) {
            TaskType.NEW_MEMO -> applyNewMemo(p, t, rating)
            // Progress counters exclude the per-wird shift, so a later shift change never rewrites completed work.
            TaskType.READING -> db.profiles().update(p.copy(readingHizb = shiftHizb(t.extra, maxOf(1, t.extra2) - p.readingShift)))
            TaskType.LISTENING -> db.profiles().update(p.copy(listeningHizb = shiftHizb(t.extra, maxOf(1, t.extra2) - p.listeningShift)))
            TaskType.FAR_REVIEW -> if (t.extra == PlanEngine.ROTATION) {
                val s = memoState(p).copy(farCursor = p.farCursor)
                db.profiles().update(p.copy(farCursor = PlanEngine.advanceFarCursor(s, config(p)).farCursor))
            }
            TaskType.WEAK_REVIEW -> PageRange.decodeAll(t.ranges).pages().forEach { resolveWeakInternal(p.id, it, mastered = false) }
            else -> {}
        }
        checkBadges(p.id)
    }

    private suspend fun applyNewMemo(p: ProfileEntity, t: TaskEntity, rating: Int) {
        val units = MemoUnit.decodeAll(t.units)
        var seq = db.memorized().maxSeq(p.id)
        var firstHalf = p.firstHalfDone
        for (u in units) {
            if (u.half == 1) { firstHalf = true; continue }
            firstHalf = false
            val existing = db.memorized().get(p.id, u.page)
            if (existing != null) continue
            seq++
            db.memorized().upsert(
                MemorizedPageEntity(p.id, u.page, seq, rating, t.date, Source.NEW, weakSince = if (rating == Rating.WEAK) t.date else 0)
            )
        }
        db.profiles().update(db.profiles().get(p.id)!!.copy(firstHalfDone = firstHalf))
    }

    /** Undo "Mark as done" for a task of today. */
    suspend fun undoTask(taskId: Long) = planMutex.withLock {
        val t = db.tasks().get(taskId) ?: return@withLock
        if (t.status != TaskStatus.DONE) return@withLock
        val p = db.profiles().get(t.profileId) ?: return@withLock
        when (TaskType.of(t.type)) {
            TaskType.NEW_MEMO -> {
                val units = MemoUnit.decodeAll(t.units)
                for (u in units) if (u.half != 1) {
                    val m = db.memorized().get(p.id, u.page)
                    if (m != null && m.source == Source.NEW && m.memorizedOn == t.date) db.memorized().deletePage(p.id, u.page)
                }
                val first = units.firstOrNull()
                db.profiles().update(p.copy(firstHalfDone = first?.half == 2))
            }
            TaskType.READING -> db.profiles().update(p.copy(readingHizb = shiftHizb(t.extra, -p.readingShift)))
            TaskType.LISTENING -> db.profiles().update(p.copy(listeningHizb = shiftHizb(t.extra, -p.listeningShift)))
            else -> {}
        }
        db.tasks().update(t.copy(status = TaskStatus.PENDING, completedAt = 0))
    }

    // ---------------------------------------------------------------- pages, ratings and weak list

    fun observeMemorized(pid: Long) = db.memorized().observeAll(pid)
    fun observeWeak(pid: Long) = db.memorized().observeWeak(pid)

    suspend fun setRating(pid: Long, page: Int, rating: Int) {
        val m = db.memorized().get(pid, page) ?: return
        db.memorized().upsert(m.copy(rating = rating, weakSince = if (rating == Rating.WEAK) today().toEpochDay() else 0))
        refreshWeakTask(pid)
    }

    /** Completing the review of a weak page removes it from the weak list. */
    suspend fun resolveWeak(pid: Long, page: Int, mastered: Boolean) {
        resolveWeakInternal(pid, page, mastered)
        refreshWeakTask(pid)
    }

    private suspend fun resolveWeakInternal(pid: Long, page: Int, mastered: Boolean) {
        val m = db.memorized().get(pid, page) ?: return
        if (m.rating != Rating.WEAK) return
        db.memorized().upsert(m.copy(rating = if (mastered) Rating.MASTERED else Rating.NEEDS_REVIEW, weakSince = 0, weakReviews = m.weakReviews + 1))
    }

    /** Keeps today's weak-pages task in line with the weak list. */
    private suspend fun refreshWeakTask(pid: Long) = planMutex.withLock {
        val day = today().toEpochDay()
        val tasks = db.tasks().day(pid, day)
        if (tasks.isEmpty()) return@withLock
        val weak = db.memorized().all(pid).filter { it.rating == Rating.WEAK }.map { it.page }.sorted()
        val existing = tasks.firstOrNull { it.type == TaskType.WEAK_REVIEW.id && it.status == TaskStatus.PENDING }
        val doneToday = tasks.any { it.type == TaskType.WEAK_REVIEW.id && it.status == TaskStatus.DONE }
        if (weak.isEmpty()) {
            existing?.let { db.tasks().update(it.copy(status = TaskStatus.DONE, completedAt = System.currentTimeMillis())) }
        } else if (existing != null) {
            db.tasks().update(existing.copy(ranges = PageRange.encodeAll(PageRange.compress(weak)), pageCount = weak.size, minutes = 2 * weak.size))
        } else if (!doneToday) {
            db.tasks().insertAll(listOf(TaskEntity(profileId = pid, date = day, type = TaskType.WEAK_REVIEW.id,
                ranges = PageRange.encodeAll(PageRange.compress(weak)), minutes = 2 * weak.size, pageCount = weak.size, sortOrder = sortKey(TaskType.WEAK_REVIEW))))
        }
    }

    /** Manually marks pages as memorized (e.g. pages memorized outside the plan). */
    suspend fun addPriorPages(pid: Long, pages: Collection<Int>) {
        var seq = db.memorized().maxSeq(pid)
        val day = today().toEpochDay()
        for (pg in pages.sorted()) {
            if (db.memorized().get(pid, pg) != null) continue
            seq++
            db.memorized().upsert(MemorizedPageEntity(pid, pg, seq, Rating.NEEDS_REVIEW, day, Source.PRIOR))
        }
        regenerateDay(pid, today())
        checkBadges(pid)
    }

    // ---------------------------------------------------------------- starting point («نقطة البداية»)

    /** What the plan looks like if the student stopped at Madinah-Mushaf page [page] (3..604) before the app. */
    data class StartPointPreview(
        val page: Int,
        /** pages counted as memorized (3..page) */
        val memorizedCount: Int,
        val juz: Int,
        val sura: Int,
        /** last ayah on the page (where the student stopped) */
        val ayah: Int,
        /** next page to memorize, or null when the whole Quran is memorized (review-only mode) */
        val nextPage: Int?,
        val expectedFinish: LocalDate,
        /** memorized pages after [page] whose mark would be removed (moving the point backward) */
        val unmarkCount: Int,
        /** completed juz that would be newly awarded */
        val newJuz: List<Int>,
    )

    data class StartPointResult(val awarded: List<BadgeDef>, val unmarked: Int)

    /** Profile and memorized rows as they would be after setting the starting point (nothing is saved). */
    private suspend fun startPointRows(p: ProfileEntity, page: Int): Pair<List<MemorizedPageEntity>, List<MemorizedPageEntity>> {
        val today = today().toEpochDay()
        val rows = db.memorized().all(p.id)
        val byPage = rows.associateBy { it.page }
        val removed = rows.filter { it.page > page && it.page >= FIRST_PAGE }
        val keep = ArrayList<MemorizedPageEntity>()
        for (b in 1 until FIRST_PAGE) keep += (byPage[b] ?: MemorizedPageEntity(p.id, b, -1, Rating.MASTERED, today, Source.BASE))
            .copy(seq = -1, source = Source.BASE)
        // Review order follows the Mushaf, so the near window is the 20 pages right before the front.
        (FIRST_PAGE..page).forEachIndexed { i, pg ->
            keep += byPage[pg]?.copy(seq = i) ?: MemorizedPageEntity(p.id, pg, i, Rating.NEEDS_REVIEW, today, Source.PRIOR)
        }
        return keep to removed
    }

    fun startPointDraft(p: ProfileEntity, page: Int) =
        p.copy(startPage = FIRST_PAGE, firstHalfDone = false, farCursor = 0, startingPoint = page)

    suspend fun previewStartingPoint(pid: Long, page: Int): StartPointPreview {
        require(page in FIRST_PAGE..QuranData.PAGES)
        val q = quran()
        val p = db.profiles().get(pid)!!
        val (keep, removed) = startPointRows(p, page)
        val pages = keep.map { it.page }.toSet()
        val state = MemoState(
            reviewOrder = keep.filter { it.source != Source.BASE }.sortedBy { it.seq }.map { it.page },
            remaining = PlanEngine.memorizationSequence(FIRST_PAGE, pages),
            readingHizb = p.readingHizb, listeningHizb = p.listeningHizb,
        )
        val days = PlanEngine.project(today(), state, config(p), { q.juzPages(it) }, { q.hizbPages(it) })
        val already = completedJuz(pid).toSet()
        val last = q.pageAyahs(page).last()
        return StartPointPreview(
            page = page, memorizedCount = page - FIRST_PAGE + 1, juz = q.juzOfPage(page), sura = last.sura, ayah = last.ayah,
            nextPage = state.remaining.firstOrNull(), expectedFinish = PlanEngine.expectedCompletion(days) ?: today(),
            unmarkCount = removed.count { it.source != Source.BASE },
            newJuz = (1..30).filter { j -> j !in already && q.juzPages(j).all { it in pages } },
        )
    }

    /**
     * Sets the starting point: pages 3..[page] become "memorized before the app" (pages already marked keep
     * their rating and date), pages after it are unmarked, and today's plan is rebuilt from page+1.
     * Streaks, task history, tests and reviews are never deleted. Completed-juz badges are awarded once,
     * silently (the caller shows a single message). The change is written to the activity log.
     */
    /**
     * [resetOverrides]: also return every wird to the position derived from progress (the student is asked when
     * per-wird starting points were edited, see [hasWirdOverrides]); false keeps them.
     */
    suspend fun setStartingPoint(pid: Long, page: Int, resetOverrides: Boolean = false): StartPointResult {
        require(page in FIRST_PAGE..QuranData.PAGES)
        val q = quran()
        val unmarked: Int
        planMutex.withLock {
            val p = db.profiles().get(pid) ?: return StartPointResult(emptyList(), 0)
            val (keep, removed) = startPointRows(p, page)
            db.withTransactionCompat {
                removed.forEach { db.memorized().deletePage(pid, it.page) }
                db.memorized().upsertAll(keep)
                db.profiles().update(startPointDraft(p, page).let { if (resetOverrides) it.withoutWirdOverrides() else it })
            }
            unmarked = removed.count { it.source != Source.BASE }
            val last = q.pageAyahs(page).last()
            val before = if (p.startingPoint == 0) "بداية الخطة (صفحة ٣)" else "صفحة ${com.alhusun.khamsa.quran.ar(p.startingPoint)}"
            db.activityLog().insert(ActivityLogEntity(
                profileId = pid, time = System.currentTimeMillis(), kind = "start_point",
                message = "تغيير نقطة البداية من $before إلى صفحة ${com.alhusun.khamsa.quran.ar(page)} — سورة ${q.sura(last.sura).name}، آية ${com.alhusun.khamsa.quran.ar(last.ayah)}" +
                    if (unmarked > 0) " (أُلغيت علامة ${com.alhusun.khamsa.quran.ar(unmarked)} صفحة)" else "",
            ))
        }
        regenerateDay(pid, today())
        return StartPointResult(checkBadges(pid, silent = true), unmarked)
    }

    fun observeActivity(pid: Long) = db.activityLog().observe(pid)

    /** The home card «بدأت الحفظ قبل كده؟» shows while the plan still starts at page 3 with nothing memorized. */
    suspend fun planStartsFromScratch(pid: Long): Boolean {
        val p = db.profiles().get(pid) ?: return false
        return p.startingPoint == 0 && db.memorized().all(pid).none { it.source != Source.BASE }
    }

    // ---------------------------------------------------------------- badges

    fun observeBadges(pid: Long) = db.badges().observe(pid)

    suspend fun completedJuz(pid: Long): List<Int> {
        val q = quran()
        val memorized = db.memorized().all(pid).map { it.page }.toSet()
        return (1..30).filter { j -> q.juzPages(j).all { it in memorized } }
    }

    /** Awards any badge whose condition is met. Returns the newly awarded badges (for the congratulation screen). */
    suspend fun checkBadges(pid: Long, silent: Boolean = false): List<BadgeDef> {
        val juz = completedJuz(pid)
        val ids = ArrayList<String>()
        juz.forEach { ids += "juz_$it" }
        if (juz.size >= 5) ids += "m5"
        if (juz.size >= 15) ids += "m15"
        if (juz.size >= 30) ids += "m30"
        val streak = streaks(pid).first
        if (streak >= 7) ids += "s7"
        if (streak >= 40) ids += "s40"
        val now = System.currentTimeMillis()
        val awarded = ArrayList<BadgeDef>()
        for (id in ids) {
            if (db.badges().insert(BadgeEntity(pid, id, now, seen = silent)) != -1L) Badges.byId(id)?.let { awarded += it }
        }
        return awarded
    }

    suspend fun markBadgeSeen(pid: Long, id: String) = db.badges().markSeen(pid, id)

    // ---------------------------------------------------------------- statistics

    /** Per-day completion for the heatmap. Days of the plan with no tasks generated count as missed. */
    suspend fun dayStats(pid: Long, from: LocalDate, to: LocalDate): List<DayStat> {
        val p = db.profiles().get(pid) ?: return emptyList()
        val tasks = db.tasks().range(pid, from.toEpochDay(), to.toEpochDay()).groupBy { it.date }
        val out = ArrayList<DayStat>()
        var d = from
        while (!d.isAfter(to)) {
            val list = tasks[d.toEpochDay()].orEmpty()
            if (d.toEpochDay() >= p.startDate) out += DayStat(d, list.size, list.count { it.status == TaskStatus.DONE }, committed(list))
            d = d.plusDays(1)
        }
        return out
    }

    /** A day counts toward the streak when the new page was memorized (or, on days without one, most tasks were done). */
    private fun committed(list: List<TaskEntity>): Boolean {
        if (list.isEmpty()) return false
        val memo = list.filter { it.type == TaskType.NEW_MEMO.id }
        if (memo.isNotEmpty()) return memo.any { it.status == TaskStatus.DONE }
        return list.count { it.status == TaskStatus.DONE } * 10 >= list.size * 6
    }

    /** (current streak, best streak, committed days total) */
    suspend fun streaks(pid: Long): Triple<Int, Int, Int> {
        val p = db.profiles().get(pid) ?: return Triple(0, 0, 0)
        val byDay = db.tasks().all(pid).groupBy { it.date }
        val today = today().toEpochDay()
        var best = 0
        var run = 0
        var total = 0
        for (d in p.startDate..today) {
            if (committed(byDay[d].orEmpty())) { run++; total++; best = maxOf(best, run) } else if (d != today) run = 0
        }
        // Today not yet committed does not break the streak.
        return Triple(run, best, total)
    }

    suspend fun stats(pid: Long): ProgressStats {
        val p = db.profiles().get(pid)!!
        val pages = db.memorized().all(pid)
        val juz = completedJuz(pid)
        val tasks = db.tasks().all(pid)
        val done = tasks.filter { it.status == TaskStatus.DONE }
        val reviewTypes = setOf(TaskType.NEAR_REVIEW.id, TaskType.FAR_REVIEW.id, TaskType.WEAK_REVIEW.id)
        val reviewed = done.filter { it.type in reviewTypes }.sumOf { it.pageCount }
        val (streak, best, committedDays) = streaks(pid)
        val tests = db.tests().all(pid)
        val today = today()
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.of(p.firstTubeDay))).toEpochDay()
        val monthStart = today.withDayOfMonth(1).toEpochDay()
        fun window(from: Long): Triple<Int, Int, Int> {
            val w = tasks.filter { it.date in from..today.toEpochDay() }
            val wDone = w.filter { it.status == TaskStatus.DONE }
            val newPages = pages.count { it.source == Source.NEW && it.memorizedOn >= from }
            val rev = wDone.filter { it.type in reviewTypes }.sumOf { it.pageCount }
            val commit = if (w.isEmpty()) 0 else wDone.size * 100 / w.size
            return Triple(newPages, rev, commit)
        }
        val (wn, wr, wc) = window(weekStart)
        val (mn, mr, mc) = window(monthStart)
        val newPages = pages.count { it.source == Source.NEW }
        val prior = pages.count { it.source != Source.NEW }
        val proj = projection(p)
        return ProgressStats(
            memorizedPages = pages.count { it.source != Source.BASE },
            completedJuz = juz,
            percent = pages.size * 100.0 / QuranData.PAGES,
            streak = streak, bestStreak = best,
            points = Levels.points(newPages, prior, reviewed, committedDays, tests.count { it.correct }),
            reviewedPages = reviewed,
            committedDays = committedDays,
            weekPagesNew = wn, weekPagesReviewed = wr, weekCommitment = wc,
            monthPagesNew = mn, monthPagesReviewed = mr, monthCommitment = mc,
            expectedFinish = PlanEngine.expectedCompletion(proj.days) ?: today,
            weakCount = pages.count { it.rating == Rating.WEAK },
            correctTests = tests.count { it.correct }, totalTests = tests.size,
        )
    }

    /** Pages memorized with the plan per week, for the last [weeks] weeks (oldest first). */
    suspend fun weeklyNewPages(pid: Long, weeks: Int = 8): List<Pair<LocalDate, Int>> {
        val p = db.profiles().get(pid) ?: return emptyList()
        val pages = db.memorized().all(pid).filter { it.source == Source.NEW }
        val start = today().with(TemporalAdjusters.previousOrSame(DayOfWeek.of(p.firstTubeDay)))
        return (weeks - 1 downTo 0).map { i ->
            val ws = start.minusWeeks(i.toLong())
            ws to pages.count { it.memorizedOn in ws.toEpochDay()..ws.plusDays(6).toEpochDay() }
        }
    }

    data class Projection(val days: List<PlanEngine.ProjectedDay>, val todayDone: Boolean)

    /**
     * The plan for every remaining day until the whole Quran is memorized, from today (or tomorrow
     * when today's new page is already done). Recomputed from real progress, so missed days and pace
     * changes are reflected automatically.
     */
    suspend fun projection(p: ProfileEntity): Projection {
        val q = quran()
        val today = today()
        val todayTasks = db.tasks().day(p.id, today.toEpochDay())
        val memoDone = todayTasks.any { it.type == TaskType.NEW_MEMO.id && it.status == TaskStatus.DONE }
        val start = maxOf(if (memoDone) today.plusDays(1) else today, LocalDate.ofEpochDay(p.startDate))
        val firstDay = (start.toEpochDay() - p.startDate + 1).toInt()
        val days = PlanEngine.project(start, memoState(p), config(p), { q.juzPages(it) }, { q.hizbPages(it) }, firstDayNumber = firstDay)
        return Projection(days, memoDone)
    }

    /** Today's plan and the expected finish date for a draft of the profile's portions (before saving). */
    suspend fun previewPortions(draft: ProfileEntity): Pair<List<PlannedTask>, LocalDate?> {
        val q = quran()
        val state = memoState(draft)
        val cfg = config(draft)
        val today = planFor(today(), state, cfg, q)
        val days = PlanEngine.project(today(), state, cfg, { q.juzPages(it) }, { q.hizbPages(it) })
        return today to PlanEngine.expectedCompletion(days)
    }

    private fun planFor(date: LocalDate, state: MemoState, cfg: PlanConfig, q: QuranData) =
        PlanEngine.planFor(date, state, cfg, { q.juzPages(it) }, { q.hizbPages(it) })

    // ---------------------------------------------------------------- tests & recordings

    suspend fun recordTest(pid: Long, sura: Int, ayah: Int, page: Int, correct: Boolean) =
        db.tests().insert(TestResultEntity(profileId = pid, date = today().toEpochDay(), sura = sura, ayah = ayah, page = page, correct = correct))

    fun observeTests(pid: Long) = db.tests().observe(pid)
    fun observeTestSessions(pid: Long) = db.testSessions().observe(pid)

    /**
     * Saves a finished random test. Memorized pages with mistakes are added to the weak-pages list
     * (pages already weak stay as they are). Returns the pages newly marked weak.
     */
    suspend fun saveTestSession(s: TestSessionEntity, pagesWithMistakes: Set<Int>): List<Int> {
        val added = ArrayList<Int>()
        for (page in pagesWithMistakes.sorted()) {
            val m = db.memorized().get(s.profileId, page) ?: continue
            if (m.rating != Rating.WEAK) { setRating(s.profileId, page, Rating.WEAK); added += page }
        }
        db.testSessions().insert(s.copy(weakPages = pagesWithMistakes.sorted().joinToString(",")))
        return added
    }
    fun observeRecordings(pid: Long) = db.recordings().observe(pid)

    suspend fun addRecording(r: RecordingEntity) = db.recordings().insert(r)
    suspend fun deleteRecording(r: RecordingEntity) {
        File(recordingsDir(r.profileId), r.fileName).delete()
        db.recordings().delete(r)
    }

    // ---------------------------------------------------------------- weekly summary (reports, halaqa)

    data class WeekSummary(
        val weekStart: LocalDate, val commitment: Int, val pagesMemorized: Int, val pagesReviewed: Int,
        val streak: Int, val tasksDone: Int, val tasksTotal: Int, val totalMemorized: Int, val completedJuz: Int,
    )

    suspend fun weekSummary(pid: Long, anyDayOfWeek: LocalDate = today()): WeekSummary {
        val p = db.profiles().get(pid)!!
        val ws = anyDayOfWeek.with(TemporalAdjusters.previousOrSame(DayOfWeek.of(p.firstTubeDay)))
        val we = minOf(ws.plusDays(6), today())
        val tasks = db.tasks().range(pid, ws.toEpochDay(), we.toEpochDay())
        val done = tasks.filter { it.status == TaskStatus.DONE }
        val pages = db.memorized().all(pid)
        val reviewTypes = setOf(TaskType.NEAR_REVIEW.id, TaskType.FAR_REVIEW.id, TaskType.WEAK_REVIEW.id)
        return WeekSummary(
            weekStart = ws,
            commitment = if (tasks.isEmpty()) 0 else done.size * 100 / tasks.size,
            pagesMemorized = pages.count { it.source == Source.NEW && it.memorizedOn in ws.toEpochDay()..we.toEpochDay() },
            pagesReviewed = done.filter { it.type in reviewTypes }.sumOf { it.pageCount },
            streak = streaks(pid).first,
            tasksDone = done.size, tasksTotal = tasks.size,
            totalMemorized = pages.size,
            completedJuz = completedJuz(pid).size,
        )
    }

    fun weekStartFor(p: ProfileEntity, date: LocalDate = today()): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.of(p.firstTubeDay)))

    suspend fun pageCountOf(ranges: String) = PageRange.decodeAll(ranges).pageCount()

    // ---------------------------------------------------------------- per-wird starting points («نقطة بداية الورد»)

    /** Where each wird starts today. [page] is null when the wird has nothing to start from (e.g. no far pages yet). */
    data class WirdPosition(val wird: Wird, val page: Int?, val hizb: Int = 0, val tube: Int = -1, val overridden: Boolean = false)

    /** What the pickers need: plan order, far pool and the memorization front. */
    data class WirdContext(
        val positions: Map<Wird, WirdPosition>, val sequence: List<Int>, val memorizedCount: Int,
        val farPool: List<Int>, val rotation: Boolean, val tubeSize: Int, val nearSize: Int,
    )

    /** A proposed change: [error] blocks it; [warning] needs an explicit confirmation. Nothing is saved. */
    data class WirdChange(
        val wird: Wird, val from: WirdPosition, val to: WirdPosition, val draft: ProfileEntity,
        val effect: String, val warning: String? = null, val error: String? = null,
    )

    fun hasWirdOverrides(p: ProfileEntity) = p != p.withoutWirdOverrides()

    suspend fun wirdContext(pid: Long): WirdContext {
        val p = db.profiles().get(pid)!!
        return wirdContext(p, memoState(p))
    }

    private suspend fun wirdContext(p: ProfileEntity, st: MemoState): WirdContext {
        val q = quran()
        val cfg = config(p)
        val pool = PlanEngine.farPool(st, cfg)
        val rotation = PlanEngine.tubeCount(pool, cfg) > cfg.tubesPerWeek
        val seq = PlanEngine.planSequence(st)
        val far = when {
            pool.isEmpty() -> WirdPosition(Wird.FAR, null, overridden = p.farTubeShift != 0 || p.farCursorShift != 0)
            rotation -> WirdPosition(Wird.FAR, pool[Math.floorMod(st.farCursor, pool.size)], overridden = p.farCursorShift != 0 || p.farTubeShift != 0)
            else -> {
                val t = PlanEngine.tubeIndexOn(today(), st, cfg)
                WirdPosition(Wird.FAR, PlanEngine.tube(pool, t, cfg).firstOrNull(), tube = t, overridden = p.farTubeShift != 0 || p.farCursorShift != 0)
            }
        }
        val prepPage = if (st.finished) null else PlanEngine.prepState(st).remaining.firstOrNull()
        return WirdContext(
            positions = mapOf(
                Wird.READING to WirdPosition(Wird.READING, q.hizbPages(st.readingHizb).first, st.readingHizb, overridden = p.readingShift != 0),
                Wird.LISTENING to WirdPosition(Wird.LISTENING, q.hizbPages(st.listeningHizb).first, st.listeningHizb, overridden = p.listeningShift != 0),
                Wird.PREP to WirdPosition(Wird.PREP, prepPage, overridden = p.prepOffset != 0),
                Wird.FAR to far,
                Wird.NEAR to WirdPosition(Wird.NEAR, PlanEngine.nearPages(st, cfg).firstOrNull(), overridden = p.nearOffset != 0),
                Wird.NEW_MEMO to WirdPosition(Wird.NEW_MEMO, st.remaining.firstOrNull()),
            ),
            sequence = seq, memorizedCount = st.reviewOrder.size, farPool = pool, rotation = rotation,
            tubeSize = cfg.tubeSize, nearSize = cfg.nearSize,
        )
    }

    /**
     * Previews starting [wird] at [page] (reading/listening: at [hizb], 1..60). Pages must be 1..604. Far review must
     * start inside the far pages; near review beyond the memorization front is allowed after a warning.
     * New memorization goes through the global starting point ([setStartingPoint]).
     */
    suspend fun previewWirdStart(pid: Long, wird: Wird, page: Int = 0, hizb: Int = 0): WirdChange {
        val q = quran()
        val p = db.profiles().get(pid)!!
        val st = memoState(p)
        val ctx = wirdContext(p, st)
        val from = ctx.positions.getValue(wird)
        fun err(m: String) = WirdChange(wird, from, from, p, effect = "", error = m)
        suspend fun at(draft: ProfileEntity, effect: String, warning: String? = null): WirdChange {
            val to = wirdContext(draft, memoState(draft)).positions.getValue(wird)
            return WirdChange(wird, from, to, draft, effect, warning)
        }
        when (wird) {
            Wird.READING, Wird.LISTENING -> {
                if (hizb !in 1..60) return err("اختر حزبًا من ١ إلى ٦٠ (الأجزاء من ١ إلى ٣٠)")
                val name = if (wird == Wird.READING) "القراءة المستمرة" else "الاستماع"
                val effect = "يبدأ ورد $name من ${hizbLabel(q, hizb)} ويكمل بعده يومًا بيوم بالمقدار المحدد، ثم يعود من أول المصحف بعد الختم."
                return if (wird == Wird.READING) at(p.copy(readingShift = Math.floorMod(hizb - p.readingHizb, 60)), effect)
                else at(p.copy(listeningShift = Math.floorMod(hizb - p.listeningHizb, 60)), effect)
            }
            Wird.NEW_MEMO -> return err("الحفظ الجديد يُضبط من «نقطة البداية»")
            else -> {}
        }
        if (page !in 1..QuranData.PAGES) return err("رقم الصفحة يجب أن يكون من ١ إلى ${com.alhusun.khamsa.quran.ar(QuranData.PAGES)}")
        val idx = ctx.sequence.indexOf(page)
        val front = ctx.memorizedCount
        return when (wird) {
            Wird.PREP -> {
                if (st.finished) return err("أتممت الحفظ؛ لا تحضير")
                if (idx < 0) return err("صفحة ${com.alhusun.khamsa.quran.ar(page)} من المحفوظ أصلًا (الفاتحة وأول البقرة)؛ اختر صفحة أخرى")
                val o = idx - front
                at(p.copy(prepOffset = o), "يُحسب التحضير الأسبوعي والليلي والقبلي من صفحة ${com.alhusun.khamsa.quran.ar(page)}" +
                    when { o > 0 -> "، متقدّمًا ${com.alhusun.khamsa.quran.ar(o)} صفحة على الحفظ"; o < 0 -> "، متأخرًا ${com.alhusun.khamsa.quran.ar(-o)} صفحة عن الحفظ"; else -> " مع الحفظ" } +
                    "، ويبقى هذا الفرق ثابتًا مع تقدّم الحفظ.")
            }
            Wird.NEAR -> {
                if (front == 0) return err("لا توجد صفحات محفوظة بعد لمراجعة القريب")
                if (idx < 0) return err("صفحة ${com.alhusun.khamsa.quran.ar(page)} ليست ضمن خطة المراجعة؛ اختر صفحة أخرى")
                val o = idx - PlanEngine.nearStartIndex(st.copy(nearOffset = 0), config(p), 0)
                val len = minOf(config(p).nearSize, front)
                val beyond = idx + len > front
                at(p.copy(nearOffset = o), "تبدأ نافذة مراجعة القريب (${com.alhusun.khamsa.quran.ar(len)} صفحة) من صفحة ${com.alhusun.khamsa.quran.ar(page)}، وتتحرّك مع الحفظ الجديد.",
                    warning = if (beyond) "تنبيه: هذه النافذة تتجاوز آخر صفحة حفظتها، فستراجع صفحات لم تحفظها بعد في الخطة." else null)
            }
            Wird.FAR -> {
                val pool = ctx.farPool
                if (pool.isEmpty()) return err("لا توجد صفحات في مراجعة البعيد بعد؛ تبدأ بعد أن يتجاوز المحفوظ صفحات القريب")
                val pi = pool.indexOf(page)
                if (pi < 0) return err(
                    if (idx >= front || idx < 0) "صفحة ${com.alhusun.khamsa.quran.ar(page)} بعد آخر صفحة حفظتها؛ مراجعة البعيد تكون في المحفوظ فقط"
                    else "صفحة ${com.alhusun.khamsa.quran.ar(page)} في مراجعة القريب الآن، وليست من صفحات البعيد"
                )
                if (ctx.rotation) at(p.copy(farCursorShift = pi - p.farCursor), "تبدأ مراجعة البعيد من صفحة ${com.alhusun.khamsa.quran.ar(page)} وتكمل بعدها ${com.alhusun.khamsa.quran.ar(config(p).tubeSize)} صفحة كل يوم.")
                else {
                    val t = pi / config(p).tubeSize
                    val day = Math.floorMod(today().dayOfWeek.value - p.firstTubeDay, 7)
                    val tube = PlanEngine.tube(pool, t, config(p))
                    at(p.copy(farTubeShift = Math.floorMod(t - day, 7)),
                        "يُراجَع اليوم الأنبوب ${com.alhusun.khamsa.quran.ar(t + 1)} (صفحات ${com.alhusun.khamsa.quran.ar(tube.first())}–${com.alhusun.khamsa.quran.ar(tube.last())}) الذي فيه صفحة ${com.alhusun.khamsa.quran.ar(page)}، ثم تتوالى الأنابيب بالترتيب في الأيام التالية.")
                }
            }
            else -> err("")
        }
    }

    /**
     * Saves a previewed change. Only the wird's offset changes: history, streaks, badges, weak pages, recordings
     * and statistics are untouched. Today's pending task follows at once; a completed one stays and the change
     * applies from tomorrow. Returns false (nothing saved) for a blocked change or an unconfirmed warning.
     */
    suspend fun applyWirdStart(change: WirdChange, confirmedWarning: Boolean = false): Boolean {
        if (change.error != null || (change.warning != null && !confirmedWarning)) return false
        val pid = change.draft.id
        planMutex.withLock {
            val p = db.profiles().get(pid) ?: return false
            val d = change.draft
            db.profiles().update(p.copy(
                readingShift = d.readingShift, listeningShift = d.listeningShift, prepOffset = d.prepOffset,
                farTubeShift = d.farTubeShift, farCursorShift = d.farCursorShift, nearOffset = d.nearOffset,
            ))
            db.activityLog().insert(ActivityLogEntity(
                profileId = pid, time = System.currentTimeMillis(), kind = "wird_start",
                message = "نقطة بداية ${change.wird.title}: ${wirdLabel(change.from)} ← ${wirdLabel(change.to)}",
            ))
        }
        // Today (pending tasks only) and any upcoming day already generated follow the new position.
        for (d in 0L..7L) regenerateDay(pid, today().plusDays(d))
        return true
    }

    /** «استعادة الموضع الحالي»: the wird goes back to the position derived from the student's real progress. */
    suspend fun restoreWird(pid: Long, wird: Wird): WirdChange {
        val p = db.profiles().get(pid)!!
        val from = wirdContext(p, memoState(p)).positions.getValue(wird)
        val draft = when (wird) {
            Wird.READING -> p.copy(readingShift = 0)
            Wird.LISTENING -> p.copy(listeningShift = 0)
            Wird.PREP -> p.copy(prepOffset = 0)
            Wird.FAR -> p.copy(farTubeShift = 0, farCursorShift = 0)
            Wird.NEAR -> p.copy(nearOffset = 0)
            Wird.NEW_MEMO -> p
        }
        val to = wirdContext(draft, memoState(draft)).positions.getValue(wird)
        return WirdChange(wird, from, to, draft, "يعود ورد ${wird.title} إلى موضعه المحسوب من تقدّمك الفعلي.")
    }

    /** «الجزء ٧ – صفحة ١٢١ – سورة المائدة» */
    suspend fun wirdLabel(pos: WirdPosition): String = wirdPositionLabel(quran(), pos)

    private fun hizbLabel(q: QuranData, hizb: Int): String {
        val juz = (hizb + 1) / 2
        return "الجزء ${com.alhusun.khamsa.quran.ar(juz)}" + (if (hizb % 2 == 0) " (الحزب الثاني منه)" else "") +
            " — صفحة ${com.alhusun.khamsa.quran.ar(q.hizbPages(hizb).first)}"
    }
}

/** The wirds whose starting point can be edited in «تعديل الأوراد». */
enum class Wird(val title: String) {
    READING("القراءة المستمرة"), LISTENING("الاستماع"), PREP("التحضير"),
    FAR("مراجعة البعيد"), NEAR("مراجعة القريب"), NEW_MEMO("الحفظ الجديد"),
}

fun ProfileEntity.withoutWirdOverrides() =
    copy(readingShift = 0, listeningShift = 0, prepOffset = 0, farTubeShift = 0, farCursorShift = 0, nearOffset = 0)

/** «الجزء ٧ – صفحة ١٢١ – سورة المائدة» (far review in the tube phase: «الأنبوب ٢ – …»). */
fun wirdPositionLabel(q: QuranData, pos: HusunRepository.WirdPosition): String {
    val page = pos.page ?: return when (pos.wird) {
        Wird.FAR -> "لا مراجعة بعيد بعد"
        Wird.NEW_MEMO, Wird.PREP -> "أتممت الحفظ"
        else -> "—"
    }
    val sura = q.sura(q.pageAyahs(page).first().sura).name
    val head = if (pos.wird == Wird.FAR && pos.tube >= 0) "الأنبوب ${com.alhusun.khamsa.quran.ar(pos.tube + 1)} – " else ""
    // Reading/listening start at a hizb: its juz (a juz can start mid-page, e.g. juz 7 on page 121).
    val juz = if (pos.hizb in 1..60) (pos.hizb + 1) / 2 else q.juzOfPage(page)
    return head + "الجزء ${com.alhusun.khamsa.quran.ar(juz)} – صفحة ${com.alhusun.khamsa.quran.ar(page)} – سورة $sura"
}

/** Hizb [h] moved by [by] hizbs, wrapping within 1..60. */
fun shiftHizb(h: Int, by: Int) = Math.floorMod(h - 1 + by, 60) + 1
