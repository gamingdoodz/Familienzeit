package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Bildwahl
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Jedes Emoji, das die App als Schlüssel benutzt, hat ein gezeichnetes Symbol. */
class BildsymboleTest {
    /** Geteilte Texte (WhatsApp, Einladung) dürfen Emojis enthalten, Textliste liest Häkchen aus eingefügtem Text. */
    private val ausnahmen = setOf("TerminTeilen.kt", "EinladenBildschirm.kt", "Bildsymbole.kt", "Textliste.kt")

    @Test
    fun alleEmojisImCodeHabenEinSymbol() {
        val quellen = File("src/main/java").walkTopDown().filter { it.extension == "kt" && it.name !in ausnahmen }
        val fehlend = mutableSetOf<String>()
        val text = Regex("\"([^\"\\\\]|\\\\.)*\"")
        for (datei in quellen) {
            for (m in text.findAll(datei.readText())) {
                var rest = m.value
                while (true) {
                    val e = Bildwahl.emoji(rest) ?: break
                    if (!Bildsymbole.kennt(e) && !Bildsymbole.istMensch(e)) fehlend += "$e (${datei.name})"
                    rest = rest.substring(rest.indexOf(e) + e.length)
                }
            }
        }
        assertTrue("Ohne Symbol: $fehlend", fehlend.isEmpty())
    }

    @Test
    fun variantenzeichenEgal() {
        assertEquals(Bildsymbole.zeichnung("☀️"), Bildsymbole.zeichnung("☀"))
        assertTrue(Bildsymbole.kennt("🍽️"))
    }

    @Test
    fun menschenZeigenDenBuchstaben() {
        val p = Person("1", "Lena", farbe = 0, symbol = "👧")
        assertTrue(p.istBuchstabe)
        assertEquals("L", p.zeichen)
        val hund = Person("2", "Max", farbe = 0, symbol = "🐶")
        assertFalse(hund.istBuchstabe)
        assertEquals("🐶", hund.zeichen)
    }

    @Test
    fun unbekannteEmojisBekommenErsatz() {
        assertFalse(Bildsymbole.kennt("🦩"))
        assertTrue(Bildsymbole.oderErsatz("🦩") != 0)
        assertTrue(Bildsymbole.istBild("🦩"))
        assertFalse(Bildsymbole.istBild("L"))
    }
}
