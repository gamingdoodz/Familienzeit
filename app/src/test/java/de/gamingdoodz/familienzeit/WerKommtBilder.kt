package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Beispieldaten
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Moeglichkeit
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Umfrage
import de.gamingdoodz.familienzeit.daten.UmfrageAntwort
import de.gamingdoodz.familienzeit.daten.UmfrageInhalt
import de.gamingdoodz.familienzeit.daten.UmfragenQuelle
import de.gamingdoodz.familienzeit.daten.Zusage
import de.gamingdoodz.familienzeit.ui.kalender.WerKommtBildschirm
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime

/** Umfragen ohne Server: alles gleich auf dem „Handy“. */
internal class TestUmfragen(start: List<Umfrage>) : UmfragenQuelle {
    override var liste by mutableStateOf(start)
    private var nr = 0
    private val verdeckt = mutableMapOf<String, MutableList<UmfrageAntwort>>()
    private fun tausche(u: Umfrage, neu: (Umfrage) -> Umfrage) {
        liste = liste.map { if (it.id == u.id) neu(it) else it }
    }

    override suspend fun laden() = Unit
    override suspend fun anlegen(inhalt: UmfrageInhalt, ende: LocalDate?, aussen: Boolean, zeigen: Boolean): Umfrage =
        Umfrage("neu${nr++}", ICH, "g".repeat(32), inhalt, aussen, zeigen).also { liste = liste + it }
    override suspend fun antworten(u: Umfrage, antwort: UmfrageAntwort?) =
        if (u.anonym) tausche(u) { x ->
            // Wie der Server: Ergebnis erst ab drei Stimmen
            val alle = verdeckt.getOrPut(x.id) { (x.antworten.ifEmpty { List(x.stimmen) { UmfrageAntwort("", "", "", wahl = setOf("1")) } }).toMutableList() }
            if (x.gestimmt) alle.remove(UmfrageAntwort("", "", "", wahl = x.eigeneWahl.orEmpty()))
            antwort?.let { alle += UmfrageAntwort("", "", "", wahl = it.wahl) }
            x.copy(antworten = if (alle.size >= Umfrage.ANONYM_AB) alle.toList() else emptyList(), stimmen = alle.size, gestimmt = antwort != null, eigeneWahl = antwort?.wahl.orEmpty())
        } else tausche(u) { x -> x.copy(antworten = x.antworten.filter { it.user != ICH } + listOfNotNull(antwort?.copy(id = "a${nr++}"))) }
    override suspend fun aendern(u: Umfrage, aussen: Boolean?, zeigen: Boolean?, beendet: Boolean?) =
        tausche(u) { it.copy(aussen = aussen ?: it.aussen, zeigen = zeigen ?: it.zeigen, beendet = beendet ?: it.beendet) }
    override suspend fun antwortLoeschen(u: Umfrage, a: UmfrageAntwort) = tausche(u) { x -> x.copy(antworten = x.antworten - a) }
    override suspend fun loeschen(u: Umfrage) { liste = liste.filter { it.id != u.id } }

    companion object {
        const val ICH = "k_papa"
        private val heute = LocalDate.now()
        val fest = Termin("fest", "Sommerfest", heute.plusDays(5), von = LocalTime.of(15, 0), bis = LocalTime.of(18, 0), ort = "Kita Sonnenblume")
        val daten = Beispieldaten.erzeugen(heute).let { b ->
            // Alle außer Max haben ein eigenes Handy
            Kalenderdaten(b.personen.map { if (it.id == "max") it else it.copy(nutzer = "k_${it.id}") }, listOf(fest))
        }

        private fun mit(i: UmfrageInhalt) = Umfrage.mitTermin(i, fest)
        val zusage = Umfrage(
            "z", ICH, "g".repeat(32), mit(UmfrageInhalt(zusage = true, von = "Papa")), aussen = true,
            antworten = listOf(
                UmfrageAntwort("1", ICH, "Papa", Zusage.JA, 2),
                UmfrageAntwort("2", "", "Oma Inge", Zusage.JA, 2, "Wir bringen Kuchen mit und kommen etwas später"),
                UmfrageAntwort("3", "k_mama", "Mama", Zusage.VIELLEICHT),
                UmfrageAntwort("4", "", "Jonas mit Familie", Zusage.NEIN),
            ),
        )
        private val tage = listOf(5L, 6L, 12L).mapIndexed { i, t ->
            val zeit = if (i == 2) LocalTime.of(18, 0) else null
            Moeglichkeit("${i + 1}", Umfrage.wann(heute.plusDays(t), zeit), heute.plusDays(t), zeit)
        }
        val tag = Umfrage(
            "t", ICH, "g".repeat(32), mit(UmfrageInhalt(zusage = false, von = "Papa", frage = "Welcher Tag passt euch am besten?", moeglich = tage, mehrere = true)), aussen = true,
            antworten = listOf(
                UmfrageAntwort("1", ICH, "Papa", wahl = setOf("1", "3")), UmfrageAntwort("2", "", "Oma Inge", wahl = setOf("3")),
                UmfrageAntwort("3", "k_mama", "Mama", wahl = setOf("2", "3")),
            ),
        )
        val essen = Umfrage(
            "e", "k_mama", "g".repeat(32),
            UmfrageInhalt(zusage = false, von = "Mama", frage = "Was essen wir am Freitag?", moeglich = listOf("Pizza", "Spaghetti mit Tomatensoße", "Pfannkuchen").mapIndexed { i, t -> Moeglichkeit("${i + 1}", t) }),
            antworten = listOf(UmfrageAntwort("1", "k_lena", "Lena", wahl = setOf("1"))),
        )
        val alle = listOf(zusage, tag, essen)
        private fun anonym(id: String, frage: String, vararg m: String) = Umfrage(
            id, "k_mama", "g".repeat(32),
            UmfrageInhalt(zusage = false, von = "Mama", frage = frage, moeglich = m.mapIndexed { i, t -> Moeglichkeit("${i + 1}", t) }, anonym = true),
        )
        /** Zwei Stimmen, noch ohne Ergebnis; fünf Stimmen; auf einem anderen Gerät abgestimmt. */
        val anonyme = listOf(
            anonym("w", "Wer kocht an Silvester?", "Papa", "Mama", "Wir bestellen").copy(stimmen = 2),
            anonym("o", "Wohin im Sommer?", "Meer", "Berge").copy(
                stimmen = 5, gestimmt = true, eigeneWahl = setOf("1"),
                antworten = listOf("1", "2", "1", "1", "2").map { UmfrageAntwort("", "", "", wahl = setOf(it)) },
            ),
            anonym("x", "Haustier anschaffen?", "Ja", "Nein").copy(stimmen = 1, gestimmt = true),
        )
    }
}

/** „Wer kommt?“ und Abstimmungen wie auf Kevs S25 Ultra (384 dp, Schrift 115 %). Dateien „wk_“. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class WerKommtBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun starten(quelle: TestUmfragen, dunkel: Boolean = false, termin: Termin? = TestUmfragen.fest, erwachsen: Boolean = true) {
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel, schrift = 1.15f) {
                key(termin) {
                    WerKommtBildschirm(
                        quelle, TestUmfragen.daten, TestUmfragen.ICH, "Papa", darfSchreiben = erwachsen, termin = termin,
                        onZurueck = {}, onTermin = {}, onVerschieben = {},
                    )
                }
            }
        }
        warten()
    }

    @Test fun zusagen() {
        starten(TestUmfragen(TestUmfragen.alle))
        foto("1_zusagen")
        tippe("Abstimmen")
        foto("2_abstimmen")
        cd("Mehr")
        foto("3_mehr")
    }

    @Test fun dunkel() {
        starten(TestUmfragen(TestUmfragen.alle), dunkel = true)
        foto("1_zusagen_dunkel")
        tippe("Abstimmen")
        foto("2_abstimmen_dunkel")
    }

    /** Noch nichts gefragt: Antippen legt die Umfrage an, danach zurücknehmen. */
    @Test fun ersteAntwort() {
        val q = TestUmfragen(emptyList())
        starten(q)
        foto("4_leer")
        tippe("Ja")
        cd("Eine Person mehr")
        assertEquals("2 kommen", q.liste.single().ergebnis())
        foto("5_ja")
        tippe("Ja")
        assertEquals("", q.liste.single().ergebnis())
    }

    @Test fun abstimmungen() {
        val q = TestUmfragen(TestUmfragen.alle)
        starten(q, termin = null)
        foto("6_alle")
        tippe("Was essen wir am Freitag?")
        foto("6b_offen")
        tippe("Pizza")
        assertEquals(setOf("1"), q.liste.first { it.id == "e" }.antworten.first { it.user == TestUmfragen.ICH }.wahl)
        // Nur eine Antwort erlaubt: die neue ersetzt die alte
        tippe("Pfannkuchen")
        assertEquals(setOf("3"), q.liste.first { it.id == "e" }.antworten.first { it.user == TestUmfragen.ICH }.wahl)
        tippe("Neue Abstimmung")
        foto("7_neu")
        tippe("Was essen wir?")
        val felder = compose.onAllNodes(hasSetTextAction())
        felder[1].performTextInput("Pizza"); felder[2].performTextInput("Salat"); warten()
        tippe("Mehr")
        foto("8_ausgefuellt")
        tippe("Abstimmung starten")
        assertEquals(listOf("Pizza", "Salat"), q.liste.last().inhalt.moeglich.map { it.text })
        foto("9_danach")
    }

    /** Anonym: erst nur die Zahl der Stimmen, ab drei das Ergebnis, nie Namen. */
    @Test fun anonym() {
        val q = TestUmfragen(TestUmfragen.anonyme)
        starten(q, termin = null)
        foto("11_anonym")
        tippe("Wer kocht an Silvester?")
        foto("11b_anonym_offen")
        tippe("Wir bestellen")
        assertEquals(3, q.liste.first { it.id == "w" }.antworten.size)
        foto("12_anonym_ergebnis")
        tippe("Neue Abstimmung")
        tippe("Mehr")
        tippe("Anonym")
        foto("13_anonym_neu")
        val felder = compose.onAllNodes(hasSetTextAction())
        felder[0].performTextInput("Pizza oder Salat?"); felder[1].performTextInput("Pizza"); felder[2].performTextInput("Salat"); warten()
        tippe("Abstimmung starten")
        assertEquals(true, q.liste.last().inhalt.anonym)
    }

    /** Mehrere: zugeklappt untereinander, beendete zuletzt, immer nur eine offen. */
    @Test fun mehrere() {
        val q = TestUmfragen(TestUmfragen.alle + TestUmfragen.anonyme.first().copy(beendet = true, stimmen = 0))
        starten(q, dunkel = true, termin = null)
        assertEquals(0, compose.onAllNodes(hasText("Link verschicken")).fetchSemanticsNodes().size)
        foto("14_mehrere_dunkel")
        tippe("Was essen wir am Freitag?")
        tippe("Welcher Tag passt euch am besten?")
        assertEquals(1, compose.onAllNodes(hasText("Link verschicken")).fetchSemanticsNodes().size)
        tippe("Welcher Tag passt euch am besten?")
        assertEquals(0, compose.onAllNodes(hasText("Link verschicken")).fetchSemanticsNodes().size)
    }

    /** Kinder stimmen mit ab, legen aber nichts an und verschicken nichts. */
    @Test fun kind() {
        starten(TestUmfragen(TestUmfragen.alle), erwachsen = false)
        assertEquals(0, compose.onAllNodes(hasText("Link verschicken")).fetchSemanticsNodes().size)
        foto("10_kind")
    }

    private fun tippe(text: String) {
        compose.onAllNodes(hasText(text) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        warten()
    }

    private fun cd(text: String) {
        compose.onAllNodes(hasContentDescription(text) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        warten()
    }

    private fun warten() {
        repeat(3) { compose.waitForIdle(); compose.mainClock.advanceTimeBy(700) }
        compose.waitForIdle()
    }

    private fun foto(name: String) = captureScreenRoboImage("build/bilder/wk_$name.png")
}

/** Aufgeklapptes Foldable: zwei Spalten. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w882dp-h824dp-land-420dpi")
class WerKommtFoldBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun aufgeklappt() {
        var termin by mutableStateOf<Termin?>(TestUmfragen.fest)
        compose.setContent {
            FamilienZeitTheme(dunkel = false, schrift = 1.15f) {
                key(termin) {
                    WerKommtBildschirm(TestUmfragen(TestUmfragen.alle), TestUmfragen.daten, TestUmfragen.ICH, "Papa", true, termin, {}, {}, {})
                }
            }
        }
        compose.waitForIdle(); compose.mainClock.advanceTimeBy(1500); compose.waitForIdle()
        captureScreenRoboImage("build/bilder/wk_f1_zusagen.png")
        compose.runOnUiThread { termin = null }
        compose.waitForIdle(); compose.mainClock.advanceTimeBy(1500); compose.waitForIdle()
        captureScreenRoboImage("build/bilder/wk_f2_abstimmungen.png")
    }
}
