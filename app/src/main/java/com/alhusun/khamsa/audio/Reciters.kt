package com.alhusun.khamsa.audio

import android.content.Context
import android.net.Uri
import java.io.File

data class Reciter(val id: String, val name: String, val style: String)

/** Per-ayah recitations from everyayah.com. Sheikh Muhammad Siddiq Al-Minshawi (Murattal) is the default. */
object Reciters {
    const val DEFAULT = "Minshawy_Murattal_128kbps"
    const val BASE_URL = "https://everyayah.com/data"

    val list = listOf(
        Reciter(DEFAULT, "محمد صديق المنشاوي", "مرتّل"),
        Reciter("Minshawy_Mujawwad_192kbps", "محمد صديق المنشاوي", "مجوّد"),
        Reciter("Husary_128kbps", "محمود خليل الحصري", "مرتّل"),
        Reciter("Husary_Muallim_128kbps", "محمود خليل الحصري", "المصحف المعلّم"),
        Reciter("Abdul_Basit_Murattal_192kbps", "عبد الباسط عبد الصمد", "مرتّل"),
        Reciter("Abdullah_Basfar_192kbps", "عبد الله بصفر", "مرتّل"),
        Reciter("Alafasy_128kbps", "مشاري راشد العفاسي", "مرتّل"),
        Reciter("Muhammad_Ayyoub_128kbps", "محمد أيوب", "مرتّل"),
        Reciter("Saood_ash-Shuraym_128kbps", "سعود الشريم", "مرتّل"),
        Reciter("Abdurrahmaan_As-Sudais_192kbps", "عبد الرحمن السديس", "مرتّل"),
        Reciter("Maher_AlMuaiqly_64kbps", "ماهر المعيقلي", "مرتّل"),
        Reciter("Yasser_Ad-Dussary_128kbps", "ياسر الدوسري", "مرتّل"),
    )

    /** Full per-ayah catalog (everyayah.com), installed at start-up; the list above is the short recommended set. */
    @Volatile var catalog: List<AyahReciter> = emptyList()

    fun of(id: String) = list.firstOrNull { it.id == id }
        ?: catalog.firstOrNull { it.id == id }?.let { Reciter(it.id, it.ar, "${it.style} • ${it.bitrate}") }
        ?: list.first()
    fun label(id: String) = of(id).let { "${it.name} (${it.style})" }

    private fun fileName(sura: Int, ayah: Int) = "%03d%03d.mp3".format(sura, ayah)

    fun dir(context: Context, reciter: String) = File(context.filesDir, "audio/$reciter")
    fun localFile(context: Context, reciter: String, sura: Int, ayah: Int) = File(dir(context, reciter), fileName(sura, ayah))
    fun remoteUrl(reciter: String, sura: Int, ayah: Int) = "$BASE_URL/$reciter/${fileName(sura, ayah)}"

    /** Local file if downloaded, otherwise the streaming URL. */
    fun uri(context: Context, reciter: String, sura: Int, ayah: Int): Uri {
        val f = localFile(context, reciter, sura, ayah)
        return if (f.exists() && f.length() > 0) Uri.fromFile(f) else Uri.parse(remoteUrl(reciter, sura, ayah))
    }
}
