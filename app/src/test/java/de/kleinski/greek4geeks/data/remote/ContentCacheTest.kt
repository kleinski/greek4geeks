package de.kleinski.greek4geeks.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class ContentCacheTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun interruptedUpdateKeepsActiveFilesAndNextUpdateCanReplaceThem() {
        val cache = ContentCache(folder.root)
        val legacy = folder.newFolder("content_cache")
        File(legacy, "manifest.json").writeText("legacy")
        File(cache.prepareUpdate(), "partial.json").writeText("partial update")

        val reopenedCache = ContentCache(folder.root)
        assertEquals(legacy, reopenedCache.activeDirectory())
        val staged = reopenedCache.prepareUpdate()
        assertTrue(staged.list().orEmpty().isEmpty())
        File(staged, "manifest.json").writeText("updated")
        reopenedCache.activate(staged)

        val next = ContentCache(folder.root)
        assertEquals(staged, next.activeDirectory())
        assertEquals("updated", File(staged, "manifest.json").readText())
        assertEquals(legacy, next.prepareUpdate())
        assertEquals("updated", File(next.activeDirectory(), "manifest.json").readText())
        File(legacy, "manifest.json").writeText("next update")
        next.activate(legacy)
        assertEquals("next update", File(ContentCache(folder.root).activeDirectory(), "manifest.json").readText())
    }

    @Test
    fun failedPointerReplacementPreservesLegacyCache() {
        val cache = ContentCache(folder.root)
        val legacy = folder.newFolder("content_cache")
        File(legacy, "manifest.json").writeText("legacy")
        val staged = cache.prepareUpdate()
        folder.newFolder("content_cache_active")

        assertThrows(IOException::class.java) { cache.activate(staged) }
        assertEquals("legacy", File(cache.activeDirectory(), "manifest.json").readText())
    }
}
