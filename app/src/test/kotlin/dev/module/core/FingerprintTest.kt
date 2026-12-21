package dev.module.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FingerprintTest {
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
