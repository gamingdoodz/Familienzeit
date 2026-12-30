package de.gamingdoodz.familienzeit

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.compose.runtime.snapshots.Snapshot
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import de.gamingdoodz.familienzeit.daten.AbgleichZustand
import de.gamingdoodz.familienzeit.daten.Abo
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Moeglichkeit
import de.gamingdoodz.familienzeit.daten.Umfrage
import de.gamingdoodz.familienzeit.daten.UmfrageAntwort
import de.gamingdoodz.familienzeit.daten.UmfrageGeheimnis
import de.gamingdoodz.familienzeit.daten.UmfrageInhalt
import de.gamingdoodz.familienzeit.daten.Umfragen
import de.gamingdoodz.familienzeit.daten.Zettel
import de.gamingdoodz.familienzeit.daten.Zusage
import de.gamingdoodz.familienzeit.daten.Zustandsmelder
import de.gamingdoodz.familienzeit.konto.Familien
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.konto.Rolle
import de.gamingdoodz.familienzeit.konto.Server
import de.gamingdoodz.familienzeit.konto.ServerFehler
import de.gamingdoodz.familienzeit.konto.Tresor
import de.gamingdoodz.familienzeit.konto.Verschluesselung
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/**
 * Abgleich von Ende zu Ende: mehrere „Handys“ (je eigenes Konto, eigene Datenbank) gegen ein frisches PocketBase
 * mit dem Datenmodell und den Hooks aus server/. Läuft im Workflow „Build“ (Umgebungsvariable FZ_TEST_SERVER),
 * sonst wird er übersprungen.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AbgleichTest {
    private val geraete = mutableListOf<Geraet>()
    private val tag = LocalDate.now().plusDays(3)

    @Before fun vorbereiten() {
        assumeTrue("Kein Test-Server", !System.getProperty("familienzeit.testserver").isNullOrBlank())
        val app = ApplicationProvider.getApplicationContext<Application>()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        Zustandsmelder.starten(CoroutineScope(SupervisorJob() + Dispatchers.Default))
        // Server erreichbar? Sonst gleich mit der echten Ursache abbrechen
        try {
            val v = java.net.URL(Server.ADRESSE + "/api/health").openConnection() as java.net.HttpURLConnection
            assertEquals(200, v.responseCode)
            v.disconnect()
        } catch (e: Exception) {
            throw AssertionError("Test-Server nicht erreichbar: $e", e)
        }
    }

    @After fun aufraeumen() {
        Server.umleitung = null
        geraete.forEach { it.scope.cancel() }
    }

    /** Ein Handy: eigene Einstellungen, Datenbank und Dateien. */
    inner class Geraet(val name: String, vorher: (suspend (Konto) -> Unit)? = null) {
        private val basis = ApplicationProvider.getApplicationContext<Application>()
        val ctx: Context = object : ContextWrapper(basis) {
            override fun getSharedPreferences(n: String, mode: Int): SharedPreferences = basis.getSharedPreferences("$name-$n", mode)
            override fun getDatabasePath(n: String): File = basis.getDatabasePath("$name-$n")
            override fun getFilesDir(): File = File(basis.filesDir, name).apply { mkdirs() }
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val konto = Konto(ctx)

        init {
            // [vorher]: was mit dem Konto passiert ist, bevor diese App-Version zum ersten Mal abgleicht
            if (vorher != null) runBlocking { Thread.sleep(3_300); konto.start(); vorher(konto) }
        }

        val kalender = Kalender(ctx, konto, scope)

        init {
            // Anmelden ist auf dem Server gebremst (2 in 3 Sekunden)
            if (vorher == null) {
                Thread.sleep(3_300)
                runBlocking { konto.start() }
            }
            assertNotNull("$name hat kein Konto", konto.nutzerId)
            geraete += this
        }

        fun abgleichen(): Boolean = runBlocking { kalender.abgleichen(vonHand = true) }

        fun termine(): List<Termin> = kalender.daten.termine

        fun termin(titel: String): Termin? = termine().firstOrNull { it.titel == titel }

        fun ichAlsPerson(): Person = kalender.daten.personen.first { it.nutzer == konto.nutzerId }
    }

    /** Wartet, bis die Bedingung stimmt (Abgleich läuft teils nebenher). */
    private fun warte(was: String, sekunden: Int = 20, bedingung: () -> Boolean) {
        val ende = System.currentTimeMillis() + sekunden * 1000L
        while (System.currentTimeMillis() < ende) {
            Snapshot.sendApplyNotifications()
            if (bedingung()) return
            Thread.sleep(200)
        }
        fail("Zeit abgelaufen: $was")
    }

    /** A gründet, B (Erwachsener) tritt bei. */
    private fun familie(): Pair<Geraet, Geraet> {
        val a = Geraet("a${System.nanoTime()}")
        runBlocking { a.konto.familieGruenden("Familie Test", "Anna") }
        warte("A hat Familie und eigene Person") { a.abgleichen() && a.kalender.daten.personen.any { it.nutzer == a.konto.nutzerId } }
        val b = beitreten(a, Rolle.ERWACHSENER, "Ben")
        return a to b
    }

    private fun beitreten(a: Geraet, rolle: Rolle, name: String): Geraet {
        val code = runBlocking { a.konto.einladen(rolle) }.code
        val b = Geraet("${name.lowercase()}${System.nanoTime()}")
        assertFalse("wartet erst auf die Bestätigung", runBlocking { b.konto.beitreten(code, name) })
        einlassen(a, b.konto)
        assertEquals(a.konto.familieId, b.konto.familieId)
        assertEquals(rolle, b.konto.rolle)
        // Den Familienschlüssel gibt ein Handy der Familie beim Abgleich weiter (in echt: Einladen-Bildschirm oder nächstes Öffnen)
        warte("$name sieht die Familie") { a.abgleichen(); b.abgleichen() && b.kalender.daten.personen.any { it.nutzer == b.konto.nutzerId } }
        return b
    }

    /** Der Ersteller bestätigt, das andere Handy sieht nach. */
    private fun einlassen(a: Geraet, wer: Konto) {
        a.abgleichen()
        assertTrue(runBlocking { a.konto.beitrittBestaetigen(a.konto.beitritte.single { it.id == wer.nutzerId }) })
        runBlocking { wer.sperreNachsehen() }
        assertNull(wer.wartetAuf)
    }

    private fun speichern(g: Geraet, t: Termin): Termin = runBlocking { g.kalender.terminSpeichern(t) }

    // ---------------------------------------------------------------------------------------------

    /** Weitere Familie auf demselben Handy: eigenes Konto, eigene Daten, ein Code holt beide zurück, Löschen nimmt beide mit. */
    @Test fun weitereFamilieAufDemselbenHandy() {
        val (a, _) = familie()
        val f = Geraet("f${System.nanoTime()}")
        runBlocking { f.konto.familieGruenden("Freunde", "Fritz") }
        warte("F hat Familie") { f.abgleichen() && f.kalender.daten.personen.any { it.nutzer == f.konto.nutzerId } }
        speichern(f, Termin("", "Grillen bei Fritz", tag))
        assertTrue(f.abgleichen())

        val familien = Familien(a.ctx)
        val w = runBlocking { familien.neuerPlatz() }
        assertEquals(1, w.platz)
        Thread.sleep(3_300)
        val code = runBlocking { f.konto.einladen(Rolle.ERWACHSENER) }.code
        runBlocking { w.beitreten(code, "Anna") }
        familien.aufnehmen(w.platz)
        assertEquals(listOf(w), familien.wartende)
        einlassen(f, w)
        assertTrue(familien.wartende.isEmpty())
        assertEquals(f.konto.familieId, w.familieId)
        assertTrue("Eigene Familie bleibt", a.konto.hatFamilie && a.konto.familieId != w.familieId)
        assertNotEquals(a.konto.nutzerId, w.nutzerId)
        assertEquals(a.konto.code, w.code)

        // Eigene Datenbank: Termine der Freunde nur dort
        val wk = Kalender(a.ctx, w, a.scope)
        warte("Termine der Freunde kommen an") { f.abgleichen(); runBlocking { wk.abgleichen(vonHand = true) } && wk.daten.termine.any { it.titel == "Grillen bei Fritz" } }
        a.abgleichen()
        assertNull(a.termin("Grillen bei Fritz"))

        // Neues Handy: der eine Code holt beide Familien
        val n = Geraet("n${System.nanoTime()}")
        val neu = Familien(n.ctx)
        runBlocking { neu.haupt.wiederherstellen(a.konto.code!!) }
        assertEquals(a.konto.familieId, neu.haupt.familieId)
        assertTrue(neu.neustart)
        assertEquals(listOf(0, 1), neu.plaetze)
        assertEquals(f.konto.familieId, neu.konto(1).familieId)
        assertEquals("Freunde", neu.konto(1).familienName)

        // Alles löschen: beide Konten weg, F hat nur noch sich selbst
        Thread.sleep(3_300)
        assertTrue(runBlocking { neu.allesLoeschen() })
        Thread.sleep(3_300)
        runBlocking { f.konto.mitgliederLaden() }
        assertEquals(1, f.konto.mitglieder.size)
    }

    /** „Wer kommt?“: A fragt, B und ein Gast über den Link antworten, der Server sieht nur Verschlossenes. */
    @Test fun werKommt() {
        val (a, b) = familie()
        val t = speichern(a, Termin("", "Sommerfest", tag, von = LocalTime.of(15, 0)))
        assertTrue(a.abgleichen())
        warte("B hat den Termin") { b.abgleichen(); b.termin("Sommerfest") != null }
        val ua = a.kalender.umfragen
        val ub = b.kalender.umfragen
        val neuBeiA = mutableListOf<Umfragen.Neu>()
        ua.neues = { neuBeiA += it }
        val u = runBlocking { ua.anlegen(Umfrage.mitTermin(UmfrageInhalt(zusage = true, von = "Anna"), t), t.ende) }
        warte("B sieht die Frage") { b.abgleichen(); ub.liste.size == 1 }
        val beiB = ub.liste.single()
        assertEquals("Sommerfest", beiB.inhalt.titel)
        assertEquals(u.geheimnis, beiB.geheimnis)
        runBlocking { ub.antworten(beiB, UmfrageAntwort("", "", "Ben", Zusage.JA, 2)) }

        // Gast: gleicher Weg wie die Webseite. Ohne freigegebenen Link gibt es nichts zu sehen.
        val pfad = "/api/familienzeit/umfrage/" + UmfrageGeheimnis.kennung(u.geheimnis)
        assertEquals(404, runCatching { runBlocking { Server.anfrage("GET", pfad) } }.exceptionOrNull().let { (it as ServerFehler).status })
        runBlocking { ua.aendern(u, aussen = true) }
        val gast = runBlocking { Server.anfrage("GET", pfad) }
        assertFalse("Sommerfest" in gast.toString())
        val antwort = Verschluesselung.verschluesseln(UmfrageGeheimnis.schluessel(u.geheimnis), Umfrage.aad(u.id, "antwort"), UmfrageAntwort("", "", "Oma", Zusage.NEIN).text())
        runBlocking { Server.anfrage("POST", pfad, JSONObject().put("schein", "s".repeat(32)).put("inhalt", antwort)) }
        warte("A sieht beide Antworten") { a.abgleichen(); ua.liste.single().antworten.size == 2 }
        assertEquals("2 kommen, 1 nicht", ua.liste.single().ergebnis())
        assertEquals(setOf(b.konto.nutzerId, ""), neuBeiA.mapNotNull { it.antwort?.user }.toSet())

        // Termin umbenannt: die Seite für Gäste zieht mit
        speichern(a, t.copy(titel = "Gartenfest"))
        warte("Frage heißt neu") { a.abgleichen(); ua.liste.single().inhalt.titel == "Gartenfest" }
        // Termin gelöscht: Frage und Antworten sind auf dem Server weg
        runBlocking { a.kalender.endgueltigLoeschen(t.id) }
        warte("alles weg") { a.abgleichen(); ua.liste.isEmpty() }
    }

    /** Anonyme Abstimmung: drei stimmen ab, danach gibt es Zahlen, aber nirgends Konten oder Namen. */
    @Test fun anonymAbstimmen() {
        val (a, b) = familie()
        val ua = a.kalender.umfragen
        val ub = b.kalender.umfragen
        val i = UmfrageInhalt(zusage = false, von = "Anna", frage = "Wohin?", moeglich = listOf(Moeglichkeit("1", "See"), Moeglichkeit("2", "Berge")), anonym = true)
        val u = runBlocking { ua.anlegen(i, null, aussen = true) }
        runBlocking { ua.antworten(ua.liste.single(), UmfrageAntwort("", "", "Anna", wahl = setOf("1"))) }
        warte("B sieht die Frage") { b.abgleichen(); ub.liste.size == 1 }
        assertFalse(ub.liste.single().gestimmt)
        runBlocking { ub.antworten(ub.liste.single(), UmfrageAntwort("", "", "Ben", wahl = setOf("1"))) }
        // Zwei Stimmen: nur die Zahl
        assertEquals(2, ub.liste.single().stimmen)
        assertTrue(ub.liste.single().antworten.isEmpty())
        // Umentscheiden auf demselben Handy zählt nicht doppelt
        runBlocking { ub.antworten(ub.liste.single(), UmfrageAntwort("", "", "Ben", wahl = setOf("2"))) }
        assertEquals(setOf("2"), ub.liste.single().eigeneWahl)
        assertEquals(2, ub.liste.single().stimmen)

        val gast = Verschluesselung.verschluesseln(UmfrageGeheimnis.schluessel(u.geheimnis), Umfrage.aad(u.id, "antwort"), UmfrageAntwort("", "", "", wahl = setOf("1")).text())
        runBlocking { Server.anfrage("POST", "/api/familienzeit/umfrage/" + UmfrageGeheimnis.kennung(u.geheimnis), JSONObject().put("schein", "s".repeat(32)).put("inhalt", gast)) }
        warte("A sieht das Ergebnis") { a.abgleichen(); ua.liste.single().antworten.size == 3 }
        val fertig = ua.liste.single()
        assertEquals(listOf(2, 1), fertig.inhalt.moeglich.map { fertig.stimmen(it).size })
        assertTrue(fertig.antworten.all { it.user.isEmpty() && it.name.isEmpty() && it.geaendert == null })
        assertTrue(fertig.gestimmt)
        // Der Server gibt auch roh nichts heraus, was auf ein Konto zeigt
        val roh = runBlocking { b.konto.anfrage("GET", "/api/familienzeit/umfragen?v=2") }.getJSONArray("umfragen").getJSONObject(0)
        assertEquals(listOf("inhalt"), roh.getJSONArray("antworten").getJSONObject(0).keys().asSequence().toList())
    }

    /**
     * „Auch zeigen in“: Anna ist in zwei Gruppen und teilt einen Termin. Ben (nur Gruppe 1) ändert und löscht das Original,
     * Fritz (nur Gruppe 2) sieht die Kopie, aber nichts über die Herkunft.
     */
    @Test fun terminInZweiGruppenZeigen() {
        val (a, b) = familie()
        val f = Geraet("f${System.nanoTime()}")
        runBlocking { f.konto.familieGruenden("Freunde", "Fritz") }
        warte("F hat Familie") { f.abgleichen() && f.kalender.daten.personen.any { it.nutzer == f.konto.nutzerId } }
        val a2 = beitreten(f, Rolle.ERWACHSENER, "Anna")
        val gruppen = de.gamingdoodz.familienzeit.daten.Gruppenabgleich(listOf(a.kalender, a2.kalender)).apply { start() }
        fun beiF() = f.kalender.daten.termine.filter { "Essen" in it.titel }

        val essen = speichern(a, Termin("", "Essen", tag, von = LocalTime.of(18, 0), bis = LocalTime.of(20, 0), personen = listOf(a.ichAlsPerson().id)))
        speichern(a, Termin("", "Privates", tag))
        assertEquals(listOf(a2.kalender), gruppen.ziele(a.kalender))
        runBlocking { gruppen.setzen(a.kalender, essen.id, a2.kalender, true) }
        assertTrue(gruppen.zeigt(a.kalender.termin(essen.id)!!, a2.kalender))
        warte("F sieht die Kopie") { a.abgleichen(); a2.abgleichen(); f.abgleichen(); beiF().size == 1 }
        val kopie = beiF().single()
        assertTrue(kopie.kopie && kopie.geteiltIn.isEmpty() && kopie.personen.isEmpty())
        assertNull(f.termin("Privates"))
        // Auch der Verweis liegt nur verschlüsselt auf dem Server
        val roh = runBlocking { a.konto.anfrage("GET", "/api/collections/events/records/${essen.id}") }
        assertTrue(roh.getString("geteilt").startsWith("fz1:"))

        // Ben ändert das Original, ohne die andere Gruppe zu kennen
        warte("B sieht das Original") { b.abgleichen() && b.termin("Essen") != null }
        speichern(b, b.termin("Essen")!!.copy(titel = "Essen verschoben", von = LocalTime.of(19, 0)))
        assertTrue(b.abgleichen())
        warte("F sieht die Änderung") { a.abgleichen(); a2.abgleichen(); f.abgleichen(); beiF().singleOrNull()?.titel == "Essen verschoben" }
        assertEquals(LocalTime.of(19, 0), beiF().single().von)

        // Ben löscht, holt zurück
        runBlocking { b.kalender.inPapierkorb(essen.id) }
        assertTrue(b.abgleichen())
        warte("Bei F weg") { a.abgleichen(); a2.abgleichen(); f.abgleichen(); beiF().isEmpty() }
        runBlocking { b.kalender.ausPapierkorb(essen.id) }
        assertTrue(b.abgleichen())
        warte("Bei F wieder da") { a.abgleichen(); a2.abgleichen(); f.abgleichen(); beiF().size == 1 }

        // Ben trägt Verweise von Hand ein: in der anderen Gruppe passiert nichts
        val fremd = f.konto.familieId!!
        val arzt = speichern(f, Termin("", "Arzt", tag))
        assertTrue(f.abgleichen())
        speichern(b, Termin("", "Müll", tag, geteiltIn = mapOf(fremd to "x")))
        speichern(b, b.termin("Müll")!!.copy(titel = "Müll 2", geteiltIn = mapOf(fremd to arzt.id)))
        assertTrue(b.abgleichen())
        warte("A kennt den Termin") { a2.abgleichen(); a.abgleichen() && a.termin("Müll 2") != null }
        a2.abgleichen(); a.abgleichen(); a2.abgleichen(); f.abgleichen()
        assertNotNull(f.termin("Arzt"))
        assertTrue(f.termine().none { "Müll" in it.titel })

        // Nicht mehr teilen
        runBlocking { gruppen.setzen(a.kalender, essen.id, a2.kalender, false) }
        warte("Bei F endgültig weg") { a.abgleichen(); a2.abgleichen(); f.abgleichen(); beiF().isEmpty() }
        assertNotNull(a.termin("Essen verschoben"))
    }

    /** Ende-zu-Ende: auf dem Server liegt nur Geheimtext, die Handys der Familie lesen alles. */
    @Test fun aufDemServerNurGeheimtext() {
        val (a, b) = familie()
        assertEquals(Tresor.Stand.BEREIT, a.kalender.tresor.stand(a.konto.familieId!!))
        assertEquals(Tresor.Stand.BEREIT, b.kalender.tresor.stand(b.konto.familieId!!))
        val t = speichern(a, Termin("", "Arzt Lena", tag, von = LocalTime.of(8, 30), bis = LocalTime.of(9, 0), ort = "Praxis Dr. Sommer", notiz = "Impfpass"))
        assertTrue(a.abgleichen())
        val roh = runBlocking { a.konto.anfrage("GET", "/api/collections/events/records/${t.id}") }
        assertTrue(roh.getString("title").startsWith("fz1:"))
        for (w in listOf("Arzt", "Sommer", "Impfpass", tag.toString())) assertFalse(w, roh.toString().contains(w))
        assertEquals("", roh.optString("start_at"))
        assertTrue(b.abgleichen())
        val beiB = b.termin("Arzt Lena")!!
        assertEquals("Praxis Dr. Sommer", beiB.ort)
        assertEquals("Impfpass", beiB.notiz)
        assertEquals(LocalTime.of(8, 30), beiB.von)
        // Personen, die der Server lesbar angelegt hat (neues Mitglied), werden verschlüsselt nachgereicht
        a.abgleichen(); b.abgleichen()
        val personen = runBlocking { a.konto.anfrage("GET", "/api/collections/persons/records?perPage=50") }.getJSONArray("items")
        for (i in 0 until personen.length()) assertTrue(personen.getJSONObject(i).getString("name").startsWith("fz1:"))
        assertTrue(a.kalender.daten.personen.any { it.name == "Ben" })
        // Lesbares nimmt der Server nicht mehr an
        try {
            runBlocking { a.konto.anfrage("PATCH", "/api/collections/events/records/${t.id}", JSONObject().put("note", "lesbar")) }
            fail("Server nahm Lesbares an")
        } catch (e: ServerFehler) {
            assertEquals(423, e.status)
        }
    }

    private fun feed(url: String): String = java.net.URL(Server.ADRESSE + "/abo/" + url.substringAfter("/abo/")).readText()

    private fun nichtsMehr(url: String) {
        val v = java.net.URL(Server.ADRESSE + "/abo/" + url.substringAfter("/abo/")).openConnection() as java.net.HttpURLConnection
        assertEquals(404, v.responseCode)
        v.disconnect()
    }

    /** Abo-Links: der Server kennt weder Adresse noch Inhalt, der Link zeigt trotzdem alles. Einzeln befristen und sperren. */
    @Test fun aboLinkNurMitDemLinkLesbar() {
        val (a, b) = familie()
        val t = a.kalender.tresor
        speichern(a, Termin("", "Turnen", tag, von = LocalTime.of(8, 30), bis = LocalTime.of(9, 0), ort = "Halle Süd"))
        assertTrue(a.abgleichen())
        runBlocking {
            Abo.anlegen(a.konto, t, "", "Oma", Instant.now().plusSeconds(86_400))
            assertTrue(a.kalender.aboFuellen())
            Abo.anlegen(a.konto, t, "", "", null)
            assertTrue(a.kalender.aboFuellen())
        }
        val roh = runBlocking { a.konto.anfrage("GET", "/api/familienzeit/abo?v=2") }.toString()
        val links = runBlocking { Abo.laden(a.konto, t) }
        assertEquals(2, links.size)
        val oma = links.first { it.name == "Oma" }
        val andere = links.first { it.name == "" }
        assertNotNull(oma.bis)
        assertNull(andere.bis)
        for (l in links) {
            assertTrue(feed(l.url!!).contains("Turnen"))
            assertFalse(roh.contains(l.url!!.substringAfter("/abo/").removeSuffix(".ics")))
        }
        assertFalse(roh.contains("Oma"))
        // Fremde Links sieht niemand, auch nicht in der Familie
        assertTrue(runBlocking { Abo.laden(b.konto, b.kalender.tresor) }.isEmpty())
        // Änderungen kommen mit dem nächsten Abgleich an
        speichern(a, Termin("", "Zahnarzt", tag))
        warte("Neuer Termin im Abo") { a.abgleichen() && feed(oma.url!!).contains("Zahnarzt") }
        // Abgelaufen: keine Termine mehr. Verlängern: wieder da, gleiche Adresse
        runBlocking { Abo.ablauf(a.konto, oma, Instant.now().plusSeconds(3)) }
        Thread.sleep(4_500)
        assertFalse(feed(oma.url!!).contains("Turnen"))
        assertTrue(feed(andere.url!!).contains("Turnen"))
        runBlocking { Abo.ablauf(a.konto, oma, null); a.kalender.aboFuellen() }
        assertTrue(feed(oma.url!!).contains("Turnen"))
        // Neue Adresse, dann nur diesen sperren
        runBlocking { Abo.erneuern(a.konto, t, oma); a.kalender.aboFuellen() }
        nichtsMehr(oma.url!!)
        val neu = runBlocking { Abo.laden(a.konto, t) }.first { it.name == "Oma" }
        assertTrue(feed(neu.url!!).contains("Turnen"))
        runBlocking { Abo.sperren(a.konto, neu) }
        nichtsMehr(neu.url!!)
        assertTrue(feed(andere.url!!).contains("Turnen"))
    }

    /** Ein Link von früher läuft unter derselben Adresse weiter, nur kennt der Server sie danach nicht mehr. */
    @Test fun alterAboLinkBleibtUndWirdVerschlossen() {
        var url = ""
        val a = Geraet("abo${System.nanoTime()}") { k ->
            k.familieGruenden("Familie Test", "Anna")
            url = k.anfrage("POST", "/api/familienzeit/abo", JSONObject().put("person", "").put("aktion", "holen")).getString("url")
        }
        warte("Familie verschlüsselt") { a.abgleichen() && a.kalender.tresor.stand(a.konto.familieId!!) == Tresor.Stand.BEREIT }
        speichern(a, Termin("", "Turnen", tag, von = LocalTime.of(8, 30), bis = LocalTime.of(9, 0)))
        warte("Link umgestellt") { a.abgleichen() && runBlocking { Abo.laden(a.konto, a.kalender.tresor) }.single().umgestellt }
        val link = runBlocking { Abo.laden(a.konto, a.kalender.tresor) }.single()
        assertEquals(url, link.url)
        assertNull("Bisherige Links laufen ohne Ende weiter", link.bis)
        warte("Termin im alten Link") { a.abgleichen() && feed(url).contains("Turnen") }
        assertFalse(runBlocking { a.konto.anfrage("GET", "/api/familienzeit/abo?v=2") }.toString().contains(url.substringAfter("/abo/").removeSuffix(".ics")))
    }

    /** Behauptet der Server, die Familie sei nicht verschlüsselt, schickt das Handy trotzdem nichts Lesbares. */
    @Test fun serverKannVerschluesselungNichtAbschalten() {
        val (a, _) = familie()
        val fam = a.konto.familieId!!
        val k = a.kalender.tresor.schluessel(fam)!!
        val gelogen = JSONObject().put("id", "").put("pub", a.konto.schluesselpaar().second).put("alle", false)
        assertEquals(Tresor.Stand.WARTET, runBlocking { a.kalender.tresor.nachAbgleich(fam, gelogen) }.stand)
        assertEquals(Tresor.Stand.BEREIT, a.kalender.tresor.stand(fam))
        org.junit.Assert.assertArrayEquals(k, a.kalender.tresor.schluessel(fam))
        // Schlüssel nur an Mitglieder: ein untergeschobenes Konto bekommt keinen
        val fremd = JSONObject().put("id", Verschluesselung.schluesselId(k)).put("pub", a.konto.schluesselpaar().second).put("alle", true)
            .put("fehlen", org.json.JSONArray().put(JSONObject().put("user", "fremd0000000000").put("pub", Verschluesselung.schluesselpaar().second)))
        assertTrue(runBlocking { a.kalender.tresor.nachAbgleich(fam, fremd) }.neuDabei.isEmpty())
    }

    /** Stufe 2: auch Personen, Fälligkeit und wer eingetragen hat sind verschlüsselt, eine ältere App stört nicht. */
    @Test fun serverSiehtAuchPersonenUndTageNicht() {
        val (a, b) = familie()
        val fam = a.konto.familieId!!
        assertEquals(2, a.kalender.tresor.stufe(fam))
        assertEquals(2, b.kalender.tresor.stufe(fam))
        val pa = a.ichAlsPerson().id
        val pb = b.ichAlsPerson().id
        fun roh(coll: String, id: String) = runBlocking { a.konto.anfrage("GET", "/api/collections/$coll/records/$id") }
        val t = speichern(a, Termin("", "Turnen", tag, personen = listOf(pa), bringt = pb))
        a.abgleichen()
        val amServer = roh("events", t.id).toString()
        for (w in listOf(pa, pb, a.konto.nutzerId!!)) assertFalse(amServer.contains(w))
        b.abgleichen()
        assertEquals(listOf(pa), b.termin("Turnen")!!.personen)
        assertEquals(pb, b.termin("Turnen")!!.bringt)
        assertEquals(a.konto.nutzerId, b.termin("Turnen")!!.geaendertVon)

        // Ein Handy mit älterer App ändert die Personen und legt eine Aufgabe an (beides lesbar): kommt an, wird dann verschlüsselt
        runBlocking { b.konto.anfrage("PATCH", "/api/collections/events/records/${t.id}", JSONObject().put("persons", org.json.JSONArray().put(pb))) }
        val k = b.kalender.tresor.schluessel(fam)!!
        val aufgabe = "aufgabe" + System.nanoTime().toString().takeLast(8).padStart(8, '0')
        runBlocking {
            b.konto.anfrage(
                "POST", "/api/collections/tasks/records",
                JSONObject().put("id", aufgabe).put("family", fam).put("stars", 2).put("due", tag.toString())
                    .put("title", Verschluesselung.verschluesseln(k, "tasks/$aufgabe/title", "Müll")),
            )
        }
        warte("A verschlüsselt, was die ältere App lesbar geschickt hat") {
            a.abgleichen(); a.abgleichen()
            roh("events", t.id).let { it.getString("offen").isEmpty() && it.getJSONArray("persons").length() == 0 } &&
                roh("tasks", aufgabe).let { it.getString("due").isEmpty() && it.getString("created_by").isEmpty() }
        }
        assertEquals(listOf(pb), a.kalender.termin(t.id)!!.personen)
        assertEquals(pb, a.kalender.termin(t.id)!!.bringt)
        b.abgleichen()
        assertEquals(listOf(pb), b.kalender.termin(t.id)!!.personen)
        val beiB = b.kalender.aufgaben.first { it.id == aufgabe }
        assertEquals("Müll", beiB.titel)
        assertEquals(tag, beiB.tag)
        assertEquals(2, beiB.sterne)
        assertEquals(b.konto.nutzerId, beiB.von)
        // Zur Ruhe gekommen: es wird nicht immer wieder neu verschlüsselt
        a.abgleichen()
        val stand = roh("events", t.id).getString("updated")
        a.abgleichen(); b.abgleichen(); a.abgleichen()
        assertEquals(stand, roh("events", t.id).getString("updated"))
        assertEquals(0, a.kalender.wartend)
    }

    /** Pinnwand: kommt an, der Server sieht weder Text noch Tag noch wer, Abgelaufenes nimmt ein Handy ganz ab. */
    @Test fun zettelAnDerPinnwand() {
        val (a, b) = familie()
        val z = runBlocking { a.kalender.zettelSpeichern(Zettel("", "Schlüssel liegt bei Oma", tag)) }
        assertEquals(a.konto.nutzerId, a.kalender.zettel.single().von)
        assertTrue(a.abgleichen())
        assertEquals(0, a.kalender.wartend)
        val roh = runBlocking { a.konto.anfrage("GET", "/api/collections/notes/records/${z.id}") }.toString()
        for (w in listOf("Schlüssel", "Oma", tag.toString(), a.konto.nutzerId!!)) assertFalse(w, roh.contains(w))
        assertTrue(b.abgleichen())
        val beiB = b.kalender.zettel.single()
        assertEquals("Schlüssel liegt bei Oma", beiB.text)
        assertEquals(tag, beiB.bis)
        assertEquals(a.konto.nutzerId, beiB.von)
        assertNotNull(beiB.erstellt)
        // B verlängert, A sieht es; wer ihn geschrieben hat, bleibt
        runBlocking { b.kalender.zettelSpeichern(beiB.copy(bis = tag.plusDays(4))) }
        b.abgleichen(); a.abgleichen()
        assertEquals(tag.plusDays(4), a.kalender.zettel.single().bis)
        assertEquals(a.konto.nutzerId, a.kalender.zettel.single().von)
        // Abgelaufen: verschwindet auf allen Handys und auf dem Server
        runBlocking { a.kalender.zettelSpeichern(a.kalender.zettel.single().copy(bis = LocalDate.now().minusDays(2))) }
        a.abgleichen(); b.abgleichen()
        assertTrue(a.kalender.zettel.isEmpty() && b.kalender.zettel.isEmpty())
        val rest = runBlocking { a.konto.anfrage("GET", "/api/collections/notes/records") }
        assertEquals(0, rest.getInt("totalItems"))
    }

    @Test fun terminKommtBeimAnderenAn() {
        val (a, b) = familie()
        val t = speichern(a, Termin("", "Turnen", tag, von = LocalTime.of(15, 0), bis = LocalTime.of(16, 0), personen = listOf(a.ichAlsPerson().id), erinnerungen = listOf(15)))
        assertTrue(a.abgleichen())
        assertEquals(0, a.kalender.wartend)
        assertTrue(b.abgleichen())
        val beiB = b.termin("Turnen")
        assertNotNull(beiB)
        assertEquals(t.id, beiB!!.id)
        assertEquals(LocalTime.of(15, 0), beiB.von)
        assertEquals(listOf(a.ichAlsPerson().id), beiB.personen)
        assertEquals(a.konto.nutzerId, beiB.erstelltVon)
    }

    @Test fun gleichzeitigeÄnderungenAnVerschiedenenFeldernBleibenErhalten() {
        val (a, b) = familie()
        val t = speichern(a, Termin("", "Kita", tag))
        a.abgleichen(); b.abgleichen()
        // Beide ändern, bevor sie voneinander wissen
        Server.umleitung = "http://127.0.0.1:9"
        speichern(a, a.kalender.termin(t.id)!!.copy(ort = "Kita Sonnenschein"))
        speichern(b, b.kalender.termin(t.id)!!.copy(notiz = "Hausschuhe mitbringen"))
        Server.umleitung = null
        assertTrue(a.abgleichen())
        assertTrue(b.abgleichen())
        assertTrue(a.abgleichen())
        for (g in listOf(a, b)) {
            val x = g.kalender.termin(t.id)!!
            assertEquals(g.name, "Kita Sonnenschein", x.ort)
            assertEquals(g.name, "Hausschuhe mitbringen", x.notiz)
        }
    }

    @Test fun offlineAngelegtesGehtSpäterRaus() {
        val (a, b) = familie()
        Server.umleitung = "http://127.0.0.1:9"
        speichern(a, Termin("", "Zahnarzt", tag, von = LocalTime.of(9, 0), bis = LocalTime.of(9, 30)))
        assertFalse(a.abgleichen())
        assertEquals(AbgleichZustand.OFFLINE, a.kalender.zustand)
        assertEquals(1, a.kalender.wartend)
        assertNotNull("offline sofort sichtbar", a.termin("Zahnarzt"))
        // Noch offline weiter bearbeitet: bleibt eine einzige Änderung
        speichern(a, a.termin("Zahnarzt")!!.copy(titel = "Zahnarzt Lena"))
        assertEquals(1, a.kalender.wartend)
        Server.umleitung = null
        assertTrue(a.abgleichen())
        assertEquals(0, a.kalender.wartend)
        assertEquals(AbgleichZustand.AKTUELL, a.kalender.zustand)
        b.abgleichen()
        assertNotNull(b.termin("Zahnarzt Lena"))
        assertNull(b.termin("Zahnarzt"))
    }

    /** Im Laden ohne Empfang: abhaken, dazuschreiben, App neu öffnen. Zu Hause schreibt inzwischen jemand weiter. */
    @Test fun einkaufImFunkloch() {
        val (a, b) = familie()
        runBlocking { a.kalender.einkaufEintragen("2 l Milch, Brot, Eier") }
        a.abgleichen(); b.abgleichen()
        fun id(k: Kalender, titel: String) = k.einkauf.first { it.titel == titel }.id
        assertEquals(3, b.kalender.einkauf.size)

        Server.umleitung = "http://127.0.0.1:9"
        runBlocking {
            a.kalender.einkaufAbhaken(id(a.kalender, "Milch"), true)
            a.kalender.einkaufAbhaken(id(a.kalender, "Brot"), true)
            a.kalender.einkaufEintragen("Käse")
        }
        assertFalse(a.abgleichen())
        assertEquals("sofort zu sehen", setOf("Milch", "Brot"), a.kalender.einkauf.filter { it.erledigt }.map { it.titel }.toSet())
        // App im Laden geschlossen und wieder geöffnet, immer noch ohne Empfang
        val neu = Kalender(a.ctx, a.konto, a.scope)
        warte("Liste ist nach dem Neustart da") { neu.geladen }
        assertEquals(4, neu.einkauf.size)
        assertEquals(2, neu.einkauf.count { it.erledigt })
        assertEquals(3, neu.wartend)
        assertFalse(runBlocking { neu.abgleichen(vonHand = true) })
        assertEquals(AbgleichZustand.OFFLINE, neu.zustand)

        Server.umleitung = null
        runBlocking { b.kalender.einkaufEintragen("Butter") }
        assertTrue(b.abgleichen())
        assertTrue(runBlocking { neu.abgleichen(vonHand = true) })
        b.abgleichen()
        assertEquals(0, neu.wartend)
        for (k in listOf(neu, b.kalender)) {
            assertEquals(listOf("Brot", "Butter", "Eier", "Käse", "Milch"), k.einkauf.map { it.titel }.sorted())
            assertEquals(setOf("Milch", "Brot"), k.einkauf.filter { it.erledigt }.map { it.titel }.toSet())
        }
    }

    /** Schlechter Empfang: Der Server bekommt die Änderung, aber seine Antwort kommt nie an. Nichts doppelt, nichts weg. */
    @Test fun antwortGehtUnterwegsVerloren() {
        val (a, b) = familie()
        runBlocking { a.kalender.einkaufEintragen("Milch, Brot") }
        assertTrue(a.abgleichen())
        java.net.ServerSocket(0).use { tor ->
            // Reicht jede Anfrage weiter und legt auf, statt die Antwort zurückzugeben
            Thread {
                while (true) {
                    val von = runCatching { tor.accept() }.getOrNull() ?: break
                    runCatching {
                        von.use {
                            val ein = java.io.BufferedInputStream(von.getInputStream())
                            val kopf = StringBuilder()
                            while (!kopf.endsWith("\r\n\r\n")) kopf.append(ein.read().also { z -> check(z >= 0) }.toChar())
                            val laenge = Regex("(?i)content-length: (\\d+)").find(kopf)?.groupValues?.get(1)?.toInt() ?: 0
                            val inhalt = ein.readNBytes(laenge)
                            val ziel = java.net.URL(System.getProperty("familienzeit.server"))
                            java.net.Socket(ziel.host, ziel.port).use { s ->
                                s.getOutputStream().apply {
                                    write(kopf.toString().replace(Regex("(?i)connection: keep-alive"), "Connection: close").toByteArray(Charsets.ISO_8859_1))
                                    write(inhalt)
                                    flush()
                                }
                                s.getInputStream().readBytes()
                            }
                        }
                    }
                }
            }.apply { isDaemon = true }.start()
            Server.umleitung = "http://127.0.0.1:${tor.localPort}"
            runBlocking {
                a.kalender.einkaufEintragen("Käse, Eier")
                a.kalender.einkaufAbhaken(a.kalender.einkauf.first { it.titel == "Milch" }.id, true)
            }
            assertFalse(a.abgleichen())
            assertEquals(3, a.kalender.wartend)
            Server.umleitung = null
        }
        // Angekommen ist es trotzdem schon
        b.abgleichen()
        assertEquals(4, b.kalender.einkauf.size)
        // Der Server nimmt nur wenige Stapel pro Sekunde an, darum notfalls noch einmal
        warte("A hat alles übertragen") { a.abgleichen() }
        b.abgleichen()
        for (g in listOf(a, b)) {
            assertEquals(g.name, listOf("Brot", "Eier", "Käse", "Milch"), g.kalender.einkauf.map { it.titel }.sorted())
            assertEquals(g.name, listOf("Milch"), g.kalender.einkauf.filter { it.erledigt }.map { it.titel })
            assertEquals(g.name, 0, g.kalender.wartend)
        }
    }

    @Test fun papierkorbZurückholenUndEndgültigLöschen() {
        val (a, b) = familie()
        val t = speichern(a, Termin("", "Schwimmen", tag))
        a.abgleichen()
        runBlocking { a.kalender.inPapierkorb(t.id) }
        a.abgleichen(); b.abgleichen()
        assertNull(b.termin("Schwimmen"))
        assertEquals(listOf(t.id), b.kalender.daten.papierkorb.map { it.id })
        runBlocking { b.kalender.ausPapierkorb(t.id) }
        b.abgleichen(); a.abgleichen()
        assertNotNull(a.termin("Schwimmen"))
        runBlocking { a.kalender.inPapierkorb(t.id) }
        runBlocking { a.kalender.endgueltigLoeschen(t.id) }
        a.abgleichen(); b.abgleichen()
        assertNull(b.kalender.termin(t.id))
        assertTrue(b.kalender.daten.papierkorb.isEmpty())
    }

    @Test fun alteTermineRäumenSichAufUndKommenZurück() {
        val (a, b) = familie()
        val frueher = LocalDate.now().minusYears(3)
        speichern(a, Termin("", "Ausflug", frueher))
        speichern(a, Termin("", "Einschulung", frueher))
        speichern(a, Termin("", "Geburtstag von Nora", frueher))
        speichern(a, Termin("", "Zahnarzt", tag))
        a.abgleichen(); b.abgleichen()
        assertNotNull("Ab Werk bleibt alles", b.termin("Ausflug"))

        // B stellt ein, A räumt beim nächsten Abgleich auf
        runBlocking { b.konto.behaltenAendern(1) }
        a.abgleichen()
        assertEquals(1, a.konto.behalten)
        assertEquals(setOf("Ausflug", "Einschulung"), a.kalender.daten.papierkorb.map { it.titel }.toSet())
        assertNotNull(a.termin("Zahnarzt"))
        assertTrue("Geburtstag bleibt", a.termine().any { "Nora" in it.titel })
        b.abgleichen()
        assertEquals(2, b.kalender.daten.papierkorb.size)
        assertTrue("Kein Hinweis über Aufgeräumtes", b.kalender.daten.papierkorb.all { it.geaendertVon == null })

        // Zurückgeholtes und nachträglich Eingetragenes bleibt
        runBlocking { b.kalender.ausPapierkorb(b.kalender.daten.papierkorb.first { it.titel == "Einschulung" }.id) }
        speichern(b, Termin("", "Umzug", frueher))
        b.abgleichen(); a.abgleichen(); b.abgleichen()
        assertNotNull(a.termin("Einschulung"))
        assertNotNull(a.termin("Umzug"))
        assertEquals(listOf("Ausflug"), a.kalender.daten.papierkorb.map { it.titel })

        // Länger behalten: Aufgeräumtes kommt von selbst zurück
        runBlocking { a.konto.behaltenAendern(5) }
        a.abgleichen(); b.abgleichen()
        assertNotNull(b.termin("Ausflug"))
        assertTrue(b.kalender.daten.papierkorb.isEmpty())
    }

    @Test fun kindSiehtAllesDarfAberNichtsÄndern() {
        val (a, _) = familie()
        speichern(a, Termin("", "Ballett", tag))
        a.abgleichen()
        val k = beitreten(a, Rolle.KIND, "Kim")
        assertNotNull(k.termin("Ballett"))
        assertFalse(k.konto.darfSchreiben)
        try {
            speichern(k, Termin("", "Party", tag))
            fail("Kind durfte speichern")
        } catch (e: ServerFehler) {
            assertEquals(403, e.status)
        }
    }

    @Test fun rolleGeändertZiehtBeimAbgleichMit() {
        val (a, b) = familie()
        runBlocking { a.konto.mitgliederLaden() }
        val ben = a.konto.mitglieder.first { it.id == b.konto.nutzerId }
        runBlocking { a.konto.rolleAendern(ben, Rolle.KIND) }
        warte("B ist jetzt Kind") { b.abgleichen() && b.konto.rolle == Rolle.KIND }
        assertFalse(b.konto.darfSchreiben)
    }

    @Test fun entferntesMitgliedVerliertDieDaten() {
        val (a, b) = familie()
        speichern(a, Termin("", "Geheimtreffen", tag))
        a.abgleichen(); b.abgleichen()
        assertNotNull(b.termin("Geheimtreffen"))
        runBlocking { a.konto.mitgliederLaden() }
        runBlocking { a.konto.entfernen(a.konto.mitglieder.first { it.id == b.konto.nutzerId }) }
        b.abgleichen()
        warte("B ohne Familie und ohne Daten") { b.konto.familieId == null && b.kalender.daten.termine.none { it.titel == "Geheimtreffen" } }
        assertEquals("Du bist nicht mehr in der Familie.", b.konto.hinweis)
    }

    /** Beitritt bestätigen: vorher sieht der Neue nichts und hat keinen Schlüssel. Ablehnen, zurückziehen, abschalten. */
    @Test fun beitrittBestaetigen() {
        val a = Geraet("a${System.nanoTime()}")
        runBlocking { a.konto.familieGruenden("Familie Test", "Anna") }
        warte("A hat Familie") { a.abgleichen() && a.kalender.daten.personen.isNotEmpty() }
        val fam = a.konto.familieId!!
        speichern(a, Termin("", "Grillen", tag)); a.abgleichen()
        val gemeldet = mutableListOf<List<String>>()
        a.konto.beitritteGeladen = { wer -> gemeldet += wer.map { it.name } }
        fun code() = runBlocking { a.konto.einladen(Rolle.KIND) }.code

        val b = Geraet("b${System.nanoTime()}")
        val antworten = mutableListOf<Pair<Boolean, String>>()
        b.konto.beitrittEntschieden = { dabei, familie -> antworten += dabei to familie }
        assertFalse(runBlocking { b.konto.beitreten(code(), "Ben") })
        assertEquals(fam, b.konto.wartetAuf)
        assertTrue(b.konto.wartetText.orEmpty().contains("Familie Test"))
        a.abgleichen()
        assertEquals(listOf("Ben"), gemeldet.last())
        assertEquals(Rolle.KIND, a.konto.beitritte.single().rolle)
        b.abgleichen()
        assertNull(b.konto.familieId)
        assertNull(b.termin("Grillen"))
        assertNull("kein Schlüssel", b.kalender.tresor.schluessel(fam))
        assertTrue(antworten.isEmpty())

        // Ablehnen: B erfährt es
        runBlocking { a.konto.beitrittAblehnen(a.konto.beitritte.single()) }
        assertTrue(gemeldet.last().isEmpty())
        b.abgleichen()
        assertNull(b.konto.wartetAuf)
        assertEquals("Deine Anfrage bei „Familie Test“ wurde nicht bestätigt.", b.konto.hinweis)
        assertEquals(listOf(false to "Familie Test"), antworten)

        // Zurückziehen: ohne Meldung
        assertFalse(runBlocking { b.konto.beitreten(code(), "Ben") })
        runBlocking { b.konto.anfrageZurueckziehen() }
        a.abgleichen()
        assertTrue(a.konto.beitritte.isEmpty())
        assertNull(b.konto.hinweis)

        // Bestätigen: alles da
        assertFalse(runBlocking { b.konto.beitreten(code(), "Ben") })
        a.abgleichen()
        assertTrue(runBlocking { a.konto.beitrittBestaetigen(a.konto.beitritte.single()) })
        warte("B sieht den Kalender") { a.abgleichen(); b.abgleichen(); b.termin("Grillen") != null }
        assertEquals("Familie Test", b.konto.familienName)
        assertEquals(Rolle.KIND, b.konto.rolle)
        assertEquals(true to "Familie Test", antworten.last())
        assertEquals(2, antworten.size)

        // Abgeschaltet: gleich dabei
        assertEquals(false, a.konto.beitrittFrei)
        runBlocking { a.konto.beitrittFreiAendern(true) }
        assertEquals(true, a.konto.beitrittFrei)
        val c = Geraet("c${System.nanoTime()}")
        assertTrue(runBlocking { c.konto.beitreten(code(), "Clara") })
        assertEquals(fam, c.konto.familieId)
    }

    /** Sperren: sofort draußen, auch mit Einladung nicht zurück, Neues unlesbar. Entsperren: alles wieder da, auch der Abo-Link. */
    @Test fun sperrenUndEntsperren() {
        val (a, b) = familie()
        val fam = a.konto.familieId!!
        speichern(a, Termin("", "Grillen", tag))
        warte("B sieht Grillen") { a.abgleichen(); b.abgleichen(); b.termin("Grillen") != null }
        val person = b.ichAlsPerson().id
        runBlocking { Abo.anlegen(b.konto, b.kalender.tresor, "", "Für Oma", null) }
        assertTrue(b.abgleichen())
        val url = runBlocking { Abo.laden(b.konto, b.kalender.tresor) }.single().url!!
        fun feed(): String? = runCatching { java.net.URL(Server.ADRESSE + "/abo/" + url.substringAfterLast("/")).readText() }.getOrNull()
        assertTrue(feed().orEmpty().contains("Grillen"))
        val alt = b.kalender.tresor.schluessel(fam)!!

        runBlocking { a.konto.mitgliederLaden() }
        runBlocking { a.konto.sperren(a.konto.mitglieder.first { it.id == b.konto.nutzerId }) }
        assertEquals(listOf(person), a.konto.gesperrte.map { it.person })
        b.abgleichen()
        warte("B ist draußen, ohne Daten") { b.konto.familieId == null && b.termin("Grillen") == null }
        assertEquals(fam, b.konto.gesperrtIn)
        assertTrue(b.konto.sperrText.orEmpty().contains("Familie Test"))
        assertNull("Abo-Link ruht", feed())
        warte("A hat einen neuen Schlüssel") { a.abgleichen(); a.kalender.tresor.schluessel(fam)?.contentEquals(alt) == false }
        speichern(a, Termin("", "Ohne Ben", tag)); a.abgleichen()
        val code = runBlocking { a.konto.einladen(Rolle.ERWACHSENER) }.code
        try {
            runBlocking { b.konto.beitreten(code, "Ben") }
            fail("Gesperrter konnte beitreten")
        } catch (e: ServerFehler) {
            assertTrue(e.message.orEmpty().contains("gesperrt"))
        }
        b.abgleichen()
        assertNull(b.konto.familieId)

        assertTrue(runBlocking { a.konto.entsperren(a.konto.gesperrte.single()) })
        assertTrue(a.konto.gesperrte.isEmpty())
        warte("B ist wieder da und sieht auch Neues", 40) { a.abgleichen(); b.abgleichen(); b.konto.familieId == fam && b.termin("Grillen") != null && b.termin("Ohne Ben") != null }
        assertNull(b.konto.gesperrtIn)
        assertEquals("Familie Test", b.konto.familienName)
        assertEquals(Rolle.ERWACHSENER, b.konto.rolle)
        assertEquals("gleiche Person", person, b.ichAlsPerson().id)
        warte("Abo-Link geht wieder, mit derselben Adresse") { b.abgleichen(); feed().orEmpty().contains("Ohne Ben") }
        assertEquals("Für Oma", runBlocking { Abo.laden(b.konto, b.kalender.tresor) }.single().name)
    }

    @Test fun nachDemEntfernenNeuerSchlüssel() {
        val (a, b) = familie()
        val c = beitreten(a, Rolle.ERWACHSENER, "Clara")
        val fam = a.konto.familieId!!
        val vorher = speichern(a, Termin("", "Vor dem Wechsel", tag, ort = "Zuhause"))
        a.abgleichen(); b.abgleichen(); c.abgleichen()
        val alt = b.kalender.tresor.schluessel(fam)!!
        runBlocking { a.konto.mitgliederLaden() }
        runBlocking { a.konto.entfernen(a.konto.mitglieder.first { it.id == b.konto.nutzerId }) }
        // A wechselt den Schlüssel, C bekommt den neuen
        warte("neuer Schlüssel bei A und C") {
            a.abgleichen(); c.abgleichen()
            val ka = a.kalender.tresor.schluessel(fam)
            val kc = c.kalender.tresor.schluessel(fam)
            ka != null && kc != null && !ka.contentEquals(alt) && ka.contentEquals(kc)
        }
        val neu = a.kalender.tresor.schluessel(fam)!!
        assertEquals("Vor dem Wechsel", c.termin("Vor dem Wechsel")?.titel)
        // Altes wurde mit dem neuen Schlüssel neu verschlüsselt
        warte("neu verschlüsselt") {
            a.abgleichen(); c.abgleichen()
            val roh = runBlocking { a.konto.anfrage("GET", "/api/collections/events/records/${vorher.id}") }
            Verschluesselung.entschluesseln(neu, Verschluesselung.aad("events", vorher.id, "title"), roh.getString("title")) == "Vor dem Wechsel"
        }
        // Neues kann der alte Schlüssel nicht lesen
        val danach = speichern(c, Termin("", "Nach dem Wechsel", tag))
        assertTrue(c.abgleichen())
        assertTrue(a.abgleichen())
        assertNotNull(a.termin("Nach dem Wechsel"))
        val roh = runBlocking { a.konto.anfrage("GET", "/api/collections/events/records/${danach.id}") }
        assertNull(Verschluesselung.entschluesseln(alt, Verschluesselung.aad("events", danach.id, "title"), roh.getString("title")))
    }

    @Test fun personGelöschtWährendAndererOfflineBearbeitet() {
        val (a, b) = familie()
        val oma = runBlocking { a.kalender.personSpeichern(Person("", "Oma", 4, "👵")) }
        val t = speichern(a, Termin("", "Abholen", tag))
        a.abgleichen(); b.abgleichen()
        // B (offline) trägt Oma ein und ändert den Titel, A löscht Oma inzwischen
        Server.umleitung = "http://127.0.0.1:9"
        speichern(b, b.kalender.termin(t.id)!!.copy(titel = "Abholen Kita", personen = listOf(oma.id), holtAb = oma.id))
        Server.umleitung = null
        runBlocking { a.kalender.personLoeschen(oma.id) }
        assertTrue(a.abgleichen())
        b.abgleichen()
        val x = b.kalender.termin(t.id)!!
        assertEquals("Titeländerung darf nicht verloren gehen", "Abholen Kita", x.titel)
        assertTrue(x.personen.isEmpty())
        assertNull(x.holtAb)
        assertNull(b.kalender.hinweis)
    }

    @Test fun wiederherstellenAufNeuemHandy() {
        val (a, _) = familie()
        speichern(a, Termin("", "Urlaub", tag, tag.plusDays(6)))
        a.abgleichen()
        val code = a.konto.code!!
        val neu = Geraet("neu${System.nanoTime()}")
        runBlocking { neu.konto.wiederherstellen(code) }
        assertEquals(a.konto.nutzerId, neu.konto.nutzerId)
        assertEquals(a.konto.familieId, neu.konto.familieId)
        assertEquals(Rolle.ERSTELLER, neu.konto.rolle)
        warte("Termine auf dem neuen Handy") { neu.abgleichen() && neu.termin("Urlaub") != null }
        assertEquals(tag.plusDays(6), neu.termin("Urlaub")!!.ende)
    }

    /** Gerda mit zwei Handys angemeldet: zweites Handy holt das Konto vom ersten, der Rest geht von selbst auf. */
    @Test fun zweiHandysDerselbenPersonWerdenEine() {
        val (a, b) = familie()
        val b2 = beitreten(a, Rolle.ERWACHSENER, "Ben")
        val alteId = b2.konto.nutzerId!!
        val altePerson = b2.ichAlsPerson()
        speichern(b2, Termin("", "Zahnarzt", tag, personen = listOf(altePerson.id)))
        assertTrue(b2.abgleichen())
        Thread.sleep(3_300)
        runBlocking { b2.konto.wiederherstellen(b.konto.code!!) }
        assertEquals(b.konto.nutzerId, b2.konto.nutzerId)
        assertEquals(a.konto.familieId, b2.konto.familieId)
        warte("Altes Konto nicht mehr in der Familie") {
            runBlocking { a.konto.mitgliederLaden() }
            a.konto.mitglieder.none { it.id == alteId }
        }
        // Ohne Zusammenlegen von Hand: Ben einmal, der Termin hängt an Bens Person
        val ben = b.ichAlsPerson()
        warte("A sieht Ben einmal, Termin bei Ben") {
            b2.abgleichen()
            a.abgleichen() && a.kalender.daten.personen.count { it.name == "Ben" } == 1 &&
                a.termin("Zahnarzt")?.personen == listOf(ben.id)
        }
    }

    /** Drei Handys, eine Person. Eins wird getrennt (z. B. fürs Kind): die anderen merken nichts. */
    @Test fun dreiHandysEinePersonUndEinesTrennen() {
        val (a, b) = familie()
        val code = b.konto.code!!
        val b2 = Geraet("zwei${System.nanoTime()}")
        runBlocking { b2.konto.wiederherstellen(code) }
        val b3 = Geraet("drei${System.nanoTime()}")
        runBlocking { b3.konto.wiederherstellen(code) }
        listOf(b2, b3).forEach { assertEquals(b.konto.nutzerId, it.konto.nutzerId) }
        warte("Drittes Handy hat die Familie") { b3.abgleichen() && b3.kalender.daten.personen.any { it.nutzer == b.konto.nutzerId } }
        speichern(b3, Termin("", "Vom dritten Handy", tag))
        warte("Alle sehen den Termin, Ben nur einmal") {
            b3.abgleichen()
            b.abgleichen() && b2.abgleichen() && a.abgleichen() &&
                b.termin("Vom dritten Handy") != null && b2.termin("Vom dritten Handy") != null &&
                a.kalender.daten.personen.count { it.name == "Ben" } == 1
        }
        b3.konto.diesesHandyTrennen()
        assertNull(b3.konto.familieId)
        assertNull(b3.konto.nutzerId)
        // Die anderen Handys arbeiten weiter
        speichern(b, Termin("", "Nach dem Trennen", tag))
        assertTrue(b.abgleichen())
        warte("B2 und A bekommen ihn") { b2.abgleichen() && a.abgleichen() && b2.termin("Nach dem Trennen") != null && a.termin("Nach dem Trennen") != null }
        runBlocking { a.konto.mitgliederLaden() }
        assertEquals(2, a.konto.mitglieder.size)
    }

    /**
     * Handy verloren: auf einem anderen eigenen Handy unter „Meine Geräte“ abmelden. Das verlorene kommt nicht mehr
     * rein und vergisst alles, der alte Code gilt nach dem Erneuern nicht mehr, der neue holt Konto und Schlüssel.
     */
    @Test fun verlorenesHandyAbmeldenUndNeuerCode() {
        val (a, b) = familie()
        val alterCode = b.konto.code!!
        val weg = Geraet("weg${System.nanoTime()}")
        runBlocking { weg.konto.wiederherstellen(alterCode) }
        warte("Zweites Handy hat die Familie") { weg.abgleichen() && weg.kalender.daten.personen.any { it.nutzer == b.konto.nutzerId } }
        val liste = runBlocking { b.konto.geraeteLaden() }
        assertEquals(2, liste.size)
        assertEquals(1, liste.count { it.diesesHandy })
        runBlocking { b.konto.geraetAbmelden(liste.first { !it.diesesHandy }) }
        // Das verlorene Handy kommt nicht mehr an die Familie und vergisst alles
        warte("Verlorenes Handy ist abgemeldet") { weg.abgleichen(); weg.konto.familieId == null }
        assertNull(weg.konto.nutzerId)
        assertTrue(weg.kalender.daten.termine.isEmpty())
        // B arbeitet weiter (meldet sich mit dem eigenen Gerätezugang neu an) und bekommt einen neuen Code
        assertTrue(b.abgleichen())
        Thread.sleep(3_300)
        val neuerCode = runBlocking { b.konto.codeErneuern() }
        assertNotEquals(alterCode, neuerCode)
        assertEquals(neuerCode, b.konto.code)
        speichern(b, Termin("", "Nach dem Verlust", tag))
        warte("A bekommt den Termin") { b.abgleichen() && a.abgleichen() && a.termin("Nach dem Verlust") != null }
        // Alter Code geht nirgends mehr, der neue holt Konto und Familienschlüssel auf ein neues Handy
        val neu = Geraet("neu${System.nanoTime()}")
        Thread.sleep(3_300)
        try {
            runBlocking { neu.konto.wiederherstellen(alterCode) }
            fail("Alter Code darf nicht mehr gehen")
        } catch (_: ServerFehler) {
        }
        Thread.sleep(3_300)
        runBlocking { neu.konto.wiederherstellen(neuerCode) }
        assertEquals(b.konto.nutzerId, neu.konto.nutzerId)
        warte("Neues Handy liest den Kalender") { b.abgleichen(); neu.abgleichen() && neu.termin("Nach dem Verlust") != null }
    }

    @Test fun erstellerLöschtKontoFamilieIstWeg() {
        val (a, b) = familie()
        speichern(a, Termin("", "Geheim", tag))
        a.abgleichen()
        runBlocking { a.konto.kontoLoeschen() }
        assertNull(a.konto.familieId)
        b.abgleichen()
        warte("B ohne Familie") { b.konto.familieId == null && b.termin("Geheim") == null }
    }

    @Test fun vieleTermineKommenVollständigAn() {
        val (a, b) = familie()
        // Mehr als ein Stapel (50) und mehr als eine Abgleich-Seite (300)
        runBlocking { repeat(320) { a.kalender.terminSpeichern(Termin("", "Termin $it", tag.plusDays(it.toLong() % 40))) } }
        warte("alle gesendet", 60) { a.abgleichen() && a.kalender.wartend == 0 }
        b.abgleichen()
        assertEquals(320, b.termine().count { it.titel.startsWith("Termin ") })
    }
}
