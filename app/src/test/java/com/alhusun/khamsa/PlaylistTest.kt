package com.alhusun.khamsa

import com.alhusun.khamsa.audio.Playlist
import com.alhusun.khamsa.quran.AyahKey
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistTest {
    @Test fun basmalaBeforeSurahsExceptFatihaAndTawbah() {
        val p = Playlist.build(listOf(AyahKey(1, 1), AyahKey(2, 1), AyahKey(9, 1), AyahKey(114, 1)))
        assertEquals(listOf("1:1", "2:0", "2:1", "9:1", "114:0", "114:1"), p.map { "${it.sura}:${it.ayah}" })
        // The basmala is played from Al-Fatiha's first file.
        assertEquals(1 to 1, p[1].fileSura to p[1].fileAyah)
    }

    @Test fun repeatAyahAndPageForNightlyPreparation() {
        val page = listOf(AyahKey(2, 6), AyahKey(2, 7))
        assertEquals(listOf("2:6", "2:6", "2:6", "2:7", "2:7", "2:7"), Playlist.build(page, repeatEach = 3).map { "${it.sura}:${it.ayah}" })
        val tenTimes = Playlist.build(page, repeatAll = 10)
        assertEquals(20, tenTimes.size)
        assertEquals(20, tenTimes.map { it.mediaId }.toSet().size) // unique ids for the player
        assertEquals(2, Playlist.build(page, repeatAll = 0).size) // loop mode handled by the player
    }
}
