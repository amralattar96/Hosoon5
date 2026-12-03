package com.alhusun.khamsa.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.icu.util.IslamicCalendar
import android.icu.util.ULocale
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.alhusun.khamsa.R
import com.alhusun.khamsa.data.HusunRepository
import com.alhusun.khamsa.domain.BadgeDef
import com.alhusun.khamsa.domain.Levels
import com.alhusun.khamsa.quran.ar
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

object Dates {
    private val arLocale = Locale.forLanguageTag("ar")

    fun gregorian(d: LocalDate): String = ar(d.format(DateTimeFormatter.ofPattern("d MMMM yyyy", arLocale)))
    fun dayName(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("EEEE", arLocale))
    fun short(d: LocalDate): String = ar(d.format(DateTimeFormatter.ofPattern("d MMM", arLocale)))

    private val hijriMonths = listOf("محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة")

    fun hijri(d: LocalDate): String {
        val cal = IslamicCalendar(ULocale("ar@calendar=islamic-umalqura"))
        cal.calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
        cal.timeInMillis = d.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return "${ar(cal.get(IslamicCalendar.DAY_OF_MONTH))} ${hijriMonths[cal.get(IslamicCalendar.MONTH)]} ${ar(cal.get(IslamicCalendar.YEAR))} هـ"
    }
}

/** Records the student's own recitation to app-private storage (never uploaded). */
class Recorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var file: File? = null
    private var startedAt = 0L

    fun start(target: File) {
        stopSilently()
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        r.setAudioEncodingBitRate(96_000)
        r.setAudioSamplingRate(44_100)
        r.setOutputFile(target.absolutePath)
        r.prepare()
        r.start()
        recorder = r
        file = target
        startedAt = System.currentTimeMillis()
    }

    /** Stops and returns (file, duration ms), or null if nothing usable was recorded. */
    fun stop(): Pair<File, Long>? {
        val r = recorder ?: return null
        val f = file
        val dur = System.currentTimeMillis() - startedAt
        recorder = null
        return try {
            r.stop(); r.release()
            if (f != null && f.length() > 0) f to dur else null
        } catch (_: RuntimeException) {
            r.release(); f?.delete(); null
        }
    }

    private fun stopSilently() { runCatching { recorder?.stop() }; runCatching { recorder?.release() }; recorder = null }
}

/** Simple player for the student's recordings. */
class RecordingPlayer {
    private var mp: MediaPlayer? = null
    var playingPath: String? = null
        private set

    fun play(file: File, onDone: () -> Unit) {
        stop()
        mp = MediaPlayer().apply {
            setDataSource(file.absolutePath)
            setOnCompletionListener { stop(); onDone() }
            prepare(); start()
        }
        playingPath = file.absolutePath
    }

    fun stop() { mp?.run { runCatching { stop() }; release() }; mp = null; playingPath = null }
}

/** A short, soft synthesized chime for the badge congratulation (no audio asset needed). */
object Chime {
    fun play() = thread(name = "chime") {
        val rate = 44100
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.5) // C5 E5 G5 C6
        val noteLen = (rate * 0.22).toInt()
        val total = noteLen * notes.size + rate / 2
        val pcm = ShortArray(total)
        notes.forEachIndexed { i, f ->
            val start = i * noteLen
            for (n in 0 until (rate * 0.9).toInt()) {
                val idx = start + n
                if (idx >= total) break
                val t = n.toDouble() / rate
                val env = exp(-4.0 * t) * (if (n < 400) n / 400.0 else 1.0)
                val v = (sin(2 * PI * f * t) + 0.3 * sin(4 * PI * f * t)) * env * 0.18
                pcm[idx] = (pcm[idx] + (v * Short.MAX_VALUE)).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        runCatching {
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep((total * 1000L / rate) + 100)
        }
        track.release()
    }
}

/** Renders and shares completion certificates and progress reports. */
object Sharing {
    private fun shareFile(context: Context, file: File, mime: String, text: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "مشاركة").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun shareText(context: Context, text: String) {
        val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
        context.startActivity(Intent.createChooser(send, "مشاركة").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Certificate for one juz (badge.juz > 0) or for the whole Quran (badge id m30). */
    fun certificate(context: Context, studentName: String, badge: BadgeDef, date: LocalDate): Bitmap {
        val w = 2000
        val h = 1414
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cream = 0xFFFBF6E9.toInt()
        val green = 0xFF14513F.toInt()
        val gold = 0xFFC9A227.toInt()
        c.drawColor(cream)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Borders.
        p.style = Paint.Style.STROKE
        p.color = green; p.strokeWidth = 18f
        c.drawRect(40f, 40f, w - 40f, h - 40f, p)
        p.color = gold; p.strokeWidth = 6f
        c.drawRect(78f, 78f, w - 78f, h - 78f, p)
        // Geometric corner stars.
        for ((x, y) in listOf(130f to 130f, w - 130f to 130f, 130f to h - 130f, w - 130f to h - 130f)) drawStar(c, x, y, 60f, 8, gold, green)
        // Repeating top/bottom ornament band.
        p.style = Paint.Style.FILL
        var x = 260f
        while (x < w - 240f) { drawStar(c, x, 118f, 16f, 8, gold, cream); drawStar(c, x, h - 118f, 16f, 8, gold, cream); x += 70f }

        val amiri = ResourcesCompat.getFont(context, R.font.cairo_regular) ?: Typeface.SERIF
        val amiriBold = ResourcesCompat.getFont(context, R.font.cairo_bold) ?: Typeface.DEFAULT_BOLD
        fun text(s: String, y: Float, size: Float, color: Int, bold: Boolean = false, width: Int = w - 400) {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; textSize = size; typeface = if (bold) amiriBold else amiri }
            val layout = StaticLayout.Builder.obtain(s, 0, s.length, tp, width).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
            c.save(); c.translate((w - width) / 2f, y); layout.draw(c); c.restore()
        }
        val whole = badge.id == "m30"
        text("بسم الله الرحمن الرحيم", 170f, 54f, green)
        text(if (whole) "شهادة إتمام حفظ القرآن الكريم" else "شهادة إتمام حفظ جزء من القرآن الكريم", 270f, 96f, green, bold = true)
        text("بطريقة الحصون الخمسة", 400f, 50f, gold)
        text("يُسعدنا أن نشهد بأن", 500f, 50f, 0xFF333333.toInt())
        text(studentName, 580f, 110f, green, bold = true)
        val what = if (whole) "قد أتمّ — بفضل الله وتوفيقه — حفظ كتاب الله كاملًا، ثلاثين جزءًا"
        else "قد أتمّ — بفضل الله وتوفيقه — حفظ الجزء ${ar(badge.juz)} من القرآن الكريم"
        text(what, 740f, 56f, 0xFF333333.toInt())
        text("ونال «${badge.title}»", 830f, 56f, gold, bold = true)
        text("${Dates.hijri(date)} — الموافق ${Dates.gregorian(date)}", 940f, 44f, 0xFF555555.toInt())
        text("﴿وَلَقَدْ يَسَّرْنَا الْقُرْآنَ لِلذِّكْرِ فَهَلْ مِن مُّدَّكِرٍ﴾", 1040f, 52f, green)
        drawStar(c, w / 2f, 1220f, 70f, badge.design.points, gold, green)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = cream; textSize = 54f; typeface = amiriBold; textAlign = Paint.Align.CENTER }
        c.drawText(if (whole) "٣٠" else ar(badge.juz), w / 2f, 1240f, tp)
        return bmp
    }

    fun drawStar(c: Canvas, cx: Float, cy: Float, r: Float, points: Int, fill: Int, inner: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val path = Path()
        val n = points * 2
        for (i in 0 until n) {
            val rr = if (i % 2 == 0) r else r * 0.62f
            val a = PI * i / points - PI / 2
            val x = cx + (rr * cos(a)).toFloat()
            val y = cy + (rr * sin(a)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        p.color = fill; c.drawPath(path, p)
        p.color = inner; c.drawCircle(cx, cy, r * 0.45f, p)
        p.color = fill; p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.06f
        c.drawOval(RectF(cx - r * 0.35f, cy - r * 0.35f, cx + r * 0.35f, cy + r * 0.35f), p)
    }

    fun shareCertificate(context: Context, studentName: String, badge: BadgeDef, date: LocalDate) {
        val bmp = certificate(context, studentName, badge, date)
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val f = File(dir, "certificate_${badge.id}.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        shareFile(context, f, "image/png", "شهادة ${badge.title} — ${studentName}")
    }

    /**
     * Weekly report for a teacher / parent / friend: only progress numbers, no recordings,
     * no account or device data.
     */
    suspend fun weeklyReport(repo: HusunRepository, pid: Long): String {
        val p = repo.profile(pid) ?: return ""
        val w = repo.weekSummary(pid)
        val stats = repo.stats(pid)
        val level = Levels.of(stats.points)
        return buildString {
            appendLine("📖 تقرير الحصون الخمسة الأسبوعي")
            appendLine("الطالب: ${p.name}")
            appendLine("الأسبوع: من ${Dates.gregorian(w.weekStart)}")
            appendLine("—")
            appendLine("الالتزام بخطة الأسبوع: ${ar(w.commitment)}٪ (${ar(w.tasksDone)} من ${ar(w.tasksTotal)} مهمة)")
            appendLine("صفحات الحفظ الجديد هذا الأسبوع: ${ar(w.pagesMemorized)}")
            appendLine("صفحات المراجعة المنجزة: ${ar(w.pagesReviewed)}")
            appendLine("أيام الالتزام المتتالية: ${ar(w.streak)}")
            appendLine("—")
            appendLine("إجمالي المحفوظ: ${ar(w.totalMemorized)} صفحة (${ar("%.1f".format(Locale.US, stats.percent))}٪)")
            appendLine("الأجزاء المكتملة: ${ar(w.completedJuz)}")
            appendLine("المستوى: ${level.name}")
            stats.expectedFinish?.let { appendLine("الختم المتوقع بإذن الله: ${Dates.gregorian(it)}") }
        }
    }
}
