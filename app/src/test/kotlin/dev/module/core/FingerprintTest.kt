package dev.module.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.reflect.KProperty

private object CacheKey {
    operator fun getValue(thisRef: Any?, property: KProperty<*>): String = property.cacheKey
}

private val sample by CacheKey

class FingerprintTest {
    /** The key relies on Kotlin internals, so a Kotlin update could break it. */
    @Test
    fun cacheKeyNamesTheProperty() {
        assertEquals("dev.module.core.FingerprintTestKt.sample.getSample()Ljava/lang/String;", sample)
    }

    @Test
    fun acceptsExactlyOneMatch() {
        assertEquals("La;", listOf("La;").onlyMatch("player"))

        val none = assertThrows(FingerprintException::class.java) { emptyList<String>().onlyMatch("player") }
        assertTrue(none.message!!.contains("'player' matches nothing"))

        val many = assertThrows(FingerprintException::class.java) { listOf("La;", "Lb;").onlyMatch("player") }
        assertTrue(many.message!!.contains("'player' matches 2"))
        assertTrue(many.message!!.contains("La;") && many.message!!.contains("Lb;"))
    }
}
