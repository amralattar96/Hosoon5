package com.alhusun.khamsa

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import com.alhusun.khamsa.audio.AudioController
import com.alhusun.khamsa.data.AppDatabase
import com.alhusun.khamsa.data.HusunRepository
import com.alhusun.khamsa.notify.Notifications
import com.alhusun.khamsa.notify.ReminderScheduler
import com.alhusun.khamsa.quran.QuranData
import com.alhusun.khamsa.work.MaintenanceWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

open class HusunApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.appScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { com.alhusun.khamsa.audio.Reciters.catalog = com.alhusun.khamsa.audio.ReciterCatalog.everyAyah(this@HusunApp) }
        }
        Notifications.createChannels(this)
        MaintenanceWorker.schedule(this)
        container.appScope.launch { container.scheduler.rescheduleAll() }
    }
}

val Context.container: AppContainer get() = (applicationContext as HusunApp).container

/** Device-wide settings. Per-student settings live in the profiles table. */
class Prefs(context: Context) {
    private val sp: SharedPreferences = context.getSharedPreferences("husun", Context.MODE_PRIVATE)
    private val _changes = MutableStateFlow(0)
    val changes: StateFlow<Int> = _changes.asStateFlow()
    private fun bump() { _changes.value++ }

    var activeProfile: Long
        get() = sp.getLong("activeProfile", 0L)
        set(v) { sp.edit().putLong("activeProfile", v).apply(); bump() }
    /** 0 follow system, 1 light, 2 dark (night mode) */
    var theme: Int
        get() = sp.getInt("theme", 0)
        set(v) { sp.edit().putInt("theme", v).apply(); bump() }
    /** Mushaf edition (quran/Editions.kt): 2 current Madinah print, 1 the 1405H print, 3 colour tajweed, 4 imla'i script */
    var mushafEdition: Int
        get() = sp.getInt("edition", 2)
        set(v) { sp.edit().putInt("edition", v).apply(); bump() }
    var textScale: Float
        get() = sp.getFloat("textScale", 1f)
        set(v) { sp.edit().putFloat("textScale", v).apply(); bump() }
    /** Reading mode: false = exact Mushaf page (15 lines), true = flowing text with adjustable size */
    var textMode: Boolean
        get() = sp.getBoolean("textMode", false)
        set(v) { sp.edit().putBoolean("textMode", v).apply(); bump() }
    var playbackSpeed: Float
        get() = sp.getFloat("speed", 1f)
        set(v) { sp.edit().putFloat("speed", v).apply(); bump() }
    /** Chosen full-surah recitation (mp3quran.net moshaf id), 0 = none. */
    var surahMoshaf: Int
        get() = sp.getInt("surahMoshaf", 0)
        set(v) { sp.edit().putInt("surahMoshaf", v).apply(); bump() }
    var lastPage: Int
        get() = sp.getInt("lastPage", 1)
        set(v) { sp.edit().putInt("lastPage", v).apply() }
    var serverUrl: String
        get() = sp.getString("serverUrl", "") ?: ""
        set(v) { sp.edit().putString("serverUrl", v.trim().trimEnd('/')).apply(); bump() }
    var token: String
        get() = sp.getString("token", "") ?: ""
        set(v) { sp.edit().putString("token", v).apply(); bump() }
    var username: String
        get() = sp.getString("username", "") ?: ""
        set(v) { sp.edit().putString("username", v).apply(); bump() }
    var lastSync: Long
        get() = sp.getLong("lastSync", 0)
        set(v) { sp.edit().putLong("lastSync", v).apply(); bump() }
    /** Last app version whose notes the user opened in "التحديثات". */
    var lastSeenRelease: String
        get() = sp.getString("lastSeenRelease", "") ?: ""
        set(v) { sp.edit().putString("lastSeenRelease", v).apply(); bump() }
    /** The student agreed to use the system speech service when no on-device recognizer exists. */
    var allowSystemSpeech: Boolean
        get() = sp.getBoolean("allowSystemSpeech", false)
        set(v) { sp.edit().putBoolean("allowSystemSpeech", v).apply(); bump() }
    /** Focus mode: end of the running session (epoch ms), 0 when none. */
    var focusEndAt: Long
        get() = sp.getLong("focusEndAt", 0L)
        set(v) { sp.edit().putLong("focusEndAt", v).apply(); bump() }
    /** Extra apps the student allows during focus sessions. */
    var focusAllowed: Set<String>
        get() = sp.getStringSet("focusAllowed", emptySet()) ?: emptySet()
        set(v) { sp.edit().putStringSet("focusAllowed", v.toSet()).apply(); bump() }
    var autoSync: Boolean
        get() = sp.getBoolean("autoSync", true)
        set(v) { sp.edit().putBoolean("autoSync", v).apply(); bump() }
    /** The home card «بدأت الحفظ قبل كده؟» was closed for this student. */
    /** «مصحف التفسير الموضوعي الملون»: show the colour legend under the page (default on). */
    var themeLegend: Boolean
        get() = sp.getBoolean("themeLegend", true)
        set(v) { sp.edit().putBoolean("themeLegend", v).apply(); bump() }
    /** Tint intensity: false = «خفيف» (default), true = «متوسط». */
    var themeTintMedium: Boolean
        get() = sp.getBoolean("themeTintMedium", false)
        set(v) { sp.edit().putBoolean("themeTintMedium", v).apply(); bump() }
    /** Legend collapsed/expanded, remembered per student. */
    fun themeLegendCollapsed(pid: Long) = sp.getBoolean("themeLegendCollapsed_$pid", false)
    fun setThemeLegendCollapsed(pid: Long, v: Boolean) { sp.edit().putBoolean("themeLegendCollapsed_$pid", v).apply(); bump() }
    fun startPointCardDismissed(pid: Long) = sp.getBoolean("spCard_$pid", false)
    fun dismissStartPointCard(pid: Long) { sp.edit().putBoolean("spCard_$pid", true).apply(); bump() }
}

class AppContainer(val context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val prefs = Prefs(context)
    val db: AppDatabase by lazy { AppDatabase.build(context) }

    private var quranEdition = -1
    private var quranDeferred: Deferred<QuranData>? = null
    private val _quranFlow = MutableStateFlow<QuranData?>(null)
    /** The loaded Mushaf for the selected edition (null while loading). */
    val quranFlow: StateFlow<QuranData?> = _quranFlow.asStateFlow()

    @Synchronized
    private fun quranAsync(): Deferred<QuranData> {
        val ed = prefs.mushafEdition
        if (quranDeferred == null || quranEdition != ed) {
            quranEdition = ed
            quranDeferred = appScope.async(Dispatchers.IO) {
                val a = context.assets
                // Text editions (tajweed, imla'i) use the current Madinah print's page numbering.
                val print = if (ed == 1) 1 else 2
                QuranData.load(a.open("quran/suras.tsv"), a.open("quran/ayat.tsv"), a.open(if (print == 1) "quran/layout_v1.tsv" else "quran/layout_v2.tsv"), print)
                    .also { _quranFlow.value = it }
            }
        }
        return quranDeferred!!
    }

    suspend fun quran(): QuranData = quranAsync().await()
    fun preloadQuran() { quranAsync() }

    /** Alternative texts for the text editions, loaded on first use. */
    val tajweedText by lazy { com.alhusun.khamsa.quran.EditionTexts.loadTajweed(context.assets.open("quran/tajweed.tsv")) }
    /** Thematic segmentation of «مصحف التفسير الموضوعي الملون» (assets/quran/themes.json), loaded on first use. */
    val themes by lazy { com.alhusun.khamsa.quran.ThemeData.load(context.assets.open("quran/themes.json")) }
    val imlaeiText by lazy { com.alhusun.khamsa.quran.EditionTexts.loadImlaei(context.assets.open("quran/imlaei.tsv")) }

    val repo: HusunRepository by lazy { HusunRepository(context, db, prefs) { quran() } }
    val scheduler: ReminderScheduler by lazy { ReminderScheduler(context, db, repo) }
    val audio: AudioController by lazy { AudioController(context) }
    /** Bundled release notes (assets/changelog.json), newest first. */
    val releaseNotes by lazy { com.alhusun.khamsa.data.Changelog.parse(context.assets.open("changelog.json").bufferedReader().use { it.readText() }) }
}
