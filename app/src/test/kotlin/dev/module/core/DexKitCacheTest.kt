package dev.module.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DexKitCacheTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun keepsResultsUntilTheStampChanges() {
        val file = File(folder.root, "cache/results")
        DexKitCache(file, "v1").apply {
            putString("method", "La;->b(I)V")
            putStringList("list", listOf("La;", "Lb;"))
            putStringList("empty", emptyList())
        }

        val same = DexKitCache(file, "v1")
        assertEquals("La;->b(I)V", same.getString("method", null))
        assertEquals(listOf("La;", "Lb;"), same.getStringList("list", null))
        assertEquals(emptyList<String>(), same.getStringList("empty", null))
        assertEquals(setOf("method", "list", "empty"), same.getAllKeys().toSet())
        assertEquals(setOf("results", "results.lock"), file.parentFile!!.list()!!.toSet())

        val updated = DexKitCache(file, "v2")
        assertNull(updated.getString("method", null))
        same.clearAll()
        assertEquals(emptySet<String>(), same.getAllKeys().toSet())
    }

    @Test
    fun keepsResultsOfOtherProcesses() {
        val file = File(folder.root, "results")
        val first = DexKitCache(file, "v1")
        val second = DexKitCache(file, "v1")
        first.putString("a", "1")
        second.putString("b", "2")

        assertEquals(setOf("a", "b"), DexKitCache(file, "v1").getAllKeys().toSet())
    }
}
