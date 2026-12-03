package com.alhusun.khamsa

import com.alhusun.khamsa.data.Changelog
import com.alhusun.khamsa.data.ReleaseNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ChangelogTest {
    private val bundled = Changelog.parse(File("src/main/assets/changelog.json").readText())

    @Test fun bundledChangelogIsNewestFirstAndMatchesAppVersion() {
        assertTrue(bundled.size >= 2)
        assertEquals(bundled, bundled.sortedByDescending { Changelog.versionKey(it.version) })
        val gradle = File("build.gradle.kts").readText()
        val versionName = Regex("versionName = \"([^\"]+)\"").find(gradle)!!.groupValues[1]
        assertEquals(versionName, bundled.first().version)
        assertTrue(bundled.all { it.date.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) && it.changes.isNotEmpty() })
    }

    @Test fun unseenDotLogic() {
        assertTrue(Changelog.hasUnseen(bundled, ""))
        assertTrue(Changelog.hasUnseen(bundled, "1.0.0"))
        assertFalse(Changelog.hasUnseen(bundled, bundled.first().version))
        assertTrue(Changelog.versionKey("1.10.0") > Changelog.versionKey("1.9.9"))
    }

    @Test fun githubReleasesMergeWithoutDuplicates() {
        val json = """[{"tag_name":"v8.2.0","name":"x","body":"- إضافة\n- تحسين","published_at":"2027-01-05T10:00:00Z","draft":false},
                       {"tag_name":"v1.1.0","body":"dup","published_at":"2026-12-01T10:00:00Z"},
                       {"tag_name":"v9.0.0","draft":true}]"""
        val online = Changelog.parseGitHub(json)
        assertEquals(listOf("8.2.0", "1.1.0"), online.map { it.version })
        assertEquals(listOf("إضافة", "تحسين"), online.first().changes)
        val merged = Changelog.merge(bundled, online)
        assertEquals("8.2.0", merged.first().version)
        assertEquals(1, merged.count { it.version == "1.1.0" })
        assertEquals(ReleaseNote::class, merged.first()::class)
    }
}
