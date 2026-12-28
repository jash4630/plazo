package app.plazo

import app.plazo.i18n.TEXTS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextsTest {
    private fun slots(text: String) = Regex("\\{\\d\\}").findAll(text).map { it.value }.toSet()

    @Test fun todasLasTraduccionesTienenTextoYLosMismosDatos() = TEXTS.forEach { (es, other) ->
        assertTrue(es, other.first.isNotBlank() && other.second.isNotBlank())
        assertEquals(es, slots(es), slots(other.first))
        assertEquals(es, slots(es), slots(other.second))
    }
}
