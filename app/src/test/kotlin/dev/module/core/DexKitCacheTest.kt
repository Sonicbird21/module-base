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
        assertEquals(listOf("results"), file.parentFile!!.list()!!.toList())

        val updated = DexKitCache(file, "v2")
        assertNull(updated.getString("method", null))
        same.clearAll()
        assertEquals(emptySet<String>(), same.getAllKeys().toSet())
    }
}
