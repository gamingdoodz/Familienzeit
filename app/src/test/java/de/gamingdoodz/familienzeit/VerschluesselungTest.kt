package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Geheimfelder
import de.gamingdoodz.familienzeit.konto.Verschluesselung
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerschluesselungTest {
    private val k = Verschluesselung.neuerSchluessel()

    @Test fun textHinUndZurueck() {
        val g = Verschluesselung.verschluesseln(k, "events/a/title", "Turnen mit Lena – Halle Süd")
        assertTrue(g.startsWith("fz1:"))
        assertFalse(g.contains("Turnen"))
        assertEquals("Turnen mit Lena – Halle Süd", Verschluesselung.entschluesseln(k, "events/a/title", g))
        // jedes Mal anders (zufällige Nonce)
        assertNotEquals(g, Verschluesselung.verschluesseln(k, "events/a/title", "Turnen mit Lena – Halle Süd"))
    }

    @Test fun vertauschenUndFalscherSchluesselFallenAuf() {
        val g = Verschluesselung.verschluesseln(k, "events/a/title", "Arzt")
        assertNull(Verschluesselung.entschluesseln(k, "events/b/title", g))
        assertNull(Verschluesselung.entschluesseln(k, "events/a/note", g))
        assertNull(Verschluesselung.entschluesseln(Verschluesselung.neuerSchluessel(), "events/a/title", g))
        // Lesbares (vor der Umstellung) bleibt lesbar
        assertEquals("Alt", Verschluesselung.entschluesseln(k, "events/a/title", "Alt"))
        assertEquals("", Verschluesselung.verschluesseln(k, "x", ""))
    }

    @Test fun weitergebenAnEinHandy() {
        val (privat, oeffentlich) = Verschluesselung.schluesselpaar()
        val paket = Verschluesselung.einpacken(k, oeffentlich, "fam/user")
        assertArrayEquals(k, Verschluesselung.auspacken(paket, privat, "fam/user"))
        assertNull(Verschluesselung.auspacken(paket, privat, "fam/anderer"))
        val (fremdPrivat, _) = Verschluesselung.schluesselpaar()
        assertNull(Verschluesselung.auspacken(paket, fremdPrivat, "fam/user"))
        assertEquals(16, Verschluesselung.fingerabdruck(oeffentlich).length)
    }

    @Test fun wiederherstellenMitDemCode() {
        val csk = Verschluesselung.codeSchluessel("ABCDEFGH", "JKLMNPQRSTUVWXYZ")
        val paket = Verschluesselung.mitCodeEinpacken(k, csk, "fam/user/code")
        assertArrayEquals(k, Verschluesselung.mitCodeAuspacken(paket, Verschluesselung.codeSchluessel("ABCDEFGH", "JKLMNPQRSTUVWXYZ"), "fam/user/code"))
        assertNull(Verschluesselung.mitCodeAuspacken(paket, Verschluesselung.codeSchluessel("ABCDEFGH", "JKLMNPQRSTUVWXYA"), "fam/user/code"))
    }

    @Test fun anmeldePasswortWieAmServer() {
        // gleicher Wert wie lib.anmeldePasswort in server/pb_hooks (HMAC-SHA256 über "anmelden")
        val a = Verschluesselung.anmeldePasswort("ABCDEFGHJKLMNPQR")
        assertEquals(16, a.length)
        assertNotEquals("ABCDEFGHJKLMNPQR", a)
        assertEquals(a, Verschluesselung.anmeldePasswort("ABCDEFGHJKLMNPQR"))
    }

    @Test fun fotos() {
        val jpeg = ByteArray(300) { it.toByte() }
        val g = Verschluesselung.dateiVerschluesseln(k, "persons/p/photo", jpeg)
        assertTrue(Verschluesselung.istVerschluesselteDatei(g))
        assertFalse(Verschluesselung.istVerschluesselteDatei(jpeg))
        assertArrayEquals(jpeg, Verschluesselung.dateiEntschluesseln(k, "persons/p/photo", g))
        assertNull(Verschluesselung.dateiEntschluesseln(k, "persons/q/photo", g))
    }

    @Test fun terminFelderAnDerGrenzeZumServer() {
        val lokal = JSONObject()
            .put("id", "t1").put("title", "Kita-Fest").put("location", "Kita").put("note", "")
            .put("start_at", "2026-12-20 10:00:00.000Z").put("end_at", "2026-12-20 12:00:00.000Z").put("all_day", false)
            .put("repeat", "weekly").put("skip_dates", JSONArray().put("2026-12-27")).put("reminders", JSONArray().put(15))
            .put("persons", JSONArray().put("p1")).put("deleted_at", "")
        val raus = Geheimfelder.zu("events", "t1", lokal, null, k)
        val text = raus.toString()
        for (w in listOf("Kita", "2026-12-20", "weekly", "2026-12-27")) assertFalse(w, text.contains(w))
        assertEquals("", raus.getString("start_at"))
        assertEquals(JSONObject.NULL, raus.get("skip_dates"))
        assertEquals("p1", raus.getJSONArray("persons").getString(0)) // Verweise bleiben
        assertTrue(Geheimfelder.nochLesbar("events", lokal))
        assertFalse(Geheimfelder.nochLesbar("events", raus.put("id", "t1")))

        val zurueck = Geheimfelder.auf("events", raus, k)
        assertEquals("Kita-Fest", zurueck.getString("title"))
        assertEquals("2026-12-20 10:00:00.000Z", zurueck.getString("start_at"))
        assertEquals("weekly", zurueck.getString("repeat"))
        assertEquals("2026-12-27", zurueck.getJSONArray("skip_dates").getString(0))
        assertEquals(15, zurueck.getJSONArray("reminders").getInt(0))
        assertFalse(zurueck.has("geheim"))
    }

    @Test fun nachDemSchluesselwechselMitAltemLesbarUndNeuZuVerschluesseln() {
        val neu = Verschluesselung.neuerSchluessel()
        val lokal = JSONObject().put("id", "t1").put("title", "Zahnarzt").put("start_at", "2026-12-20 10:00:00.000Z")
        val mitAltem = Geheimfelder.zu("events", "t1", lokal, null, k).put("id", "t1")
        // ohne alten Schlüssel unlesbar, mit ihm lesbar
        assertEquals("", Geheimfelder.auf("events", mitAltem, neu).getString("title"))
        val offen = Geheimfelder.auf("events", mitAltem, neu, listOf(k))
        assertEquals("Zahnarzt", offen.getString("title"))
        assertEquals("2026-12-20 10:00:00.000Z", offen.getString("start_at"))
        assertTrue(Geheimfelder.veraltet("events", mitAltem, neu, listOf(k)))
        assertFalse(Geheimfelder.veraltet("events", mitAltem, neu, emptyList()))
        // mit dem neuen verschlüsselt: nicht mehr veraltet
        val mitNeuem = Geheimfelder.zu("events", "t1", Geheimfelder.zumNeuVerschluesseln("events", offen), offen, neu).put("id", "t1")
        assertFalse(Geheimfelder.veraltet("events", mitNeuem, neu, listOf(k)))
        assertEquals("Zahnarzt", Geheimfelder.auf("events", mitNeuem, neu).getString("title"))
        // Kaputtes (kein Schlüssel öffnet es) wird nicht überschrieben
        val kaputt = JSONObject().put("id", "t1").put("title", "fz1:AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA")
        assertFalse(Geheimfelder.veraltet("events", kaputt, neu, listOf(k)))
    }

    @Test fun teilAenderungNimmtDasGanzeZeitbuendel() {
        val lokal = JSONObject().put("id", "t1").put("title", "A").put("start_at", "2026-12-20 10:00:00.000Z")
            .put("end_at", "2026-12-20 12:00:00.000Z").put("all_day", false).put("time_zone", "Europe/Berlin")
        // nur das Ende geändert: Beginn und Zeitzone müssen trotzdem ins Bündel
        val raus = Geheimfelder.zu("events", "t1", JSONObject().put("end_at", "2026-12-20 13:00:00.000Z"), lokal, k)
        assertFalse(raus.has("title"))
        val zurueck = Geheimfelder.auf("events", raus.put("id", "t1"), k)
        assertEquals("2026-12-20 10:00:00.000Z", zurueck.getString("start_at"))
        assertEquals("2026-12-20 13:00:00.000Z", zurueck.getString("end_at"))
        assertEquals("Europe/Berlin", zurueck.getString("time_zone"))
        // nur Papierkorb: kein Bündel
        assertFalse(Geheimfelder.zu("events", "t1", JSONObject().put("deleted_at", "x"), lokal, k).has("geheim"))
    }

    @Test fun ohneSchluesselBleibtGeheimesLeer() {
        val raus = Geheimfelder.zu("shopping", "s1", JSONObject().put("id", "s1").put("title", "Milch").put("amount", "2 l").put("note", "Die blaue").put("done", true), null, k)
        assertFalse(raus.toString().contains("blaue"))
        assertEquals("Die blaue", Geheimfelder.auf("shopping", raus, k).getString("note"))
        val ohne = Geheimfelder.auf("shopping", raus, null)
        assertEquals("", ohne.getString("title"))
        assertEquals(true, ohne.getBoolean("done"))
        assertEquals("Milch", Geheimfelder.auf("shopping", raus, k).getString("title"))
        // lesbare Einträge (Familie noch nicht verschlüsselt) gehen unverändert durch
        val lesbar = JSONObject().put("id", "s2").put("title", "Brot")
        assertEquals("Brot", Geheimfelder.auf("shopping", lesbar, k).getString("title"))
    }

    // ---------------- Stufe 2 ----------------

    @Test fun stufe2VerstecktPersonenUndWerEingetragenHat() {
        val felder = JSONObject().put("title", "Turnen").put("start_at", "2026-12-20 10:00:00.000Z").put("persons", JSONArray().put("p1"))
            .put("brings", "p2").put("picks_up", "").put("sicht", "mit").put("sicht_mit", JSONArray().put("p1"))
        val raus = Geheimfelder.zu("events", "t1", felder, null, k, stufe = 2, ich = "konto1", neu = true).put("id", "t1")
        val ohneSicht = JSONObject(raus.toString()).apply { remove("sicht_mit") }.toString()
        for (w in listOf("p1", "p2", "konto1", "Turnen", "2026")) assertFalse(w, ohneSicht.contains("\"$w"))
        assertEquals("p1", raus.getJSONArray("sicht_mit").getString(0)) // wer es sehen darf, muss der Server wissen
        assertEquals("", raus.getString("offen"))
        assertFalse(Geheimfelder.nochLesbar("events", raus, 2))
        val zurueck = Geheimfelder.auf("events", raus, k)
        assertEquals("p1", zurueck.getJSONArray("persons").getString(0))
        assertEquals("p2", zurueck.getString("brings"))
        assertEquals("konto1", zurueck.getString("created_by"))
        assertEquals("konto1", zurueck.getString("updated_by"))
        for (f in listOf("geheim", "geheim2", "geaendert", "offen")) assertFalse(f, zurueck.has(f))
    }

    @Test fun stufe2FuerListen() {
        val lokal = JSONObject().put("id", "a1").put("title", "Müll").put("persons", JSONArray().put("p1")).put("due", "2026-12-20")
            .put("repeat", "weekly").put("mode", "turns").put("stars", 2).put("created_by", "konto1")
        assertFalse(Geheimfelder.nochLesbar("tasks", JSONObject(lokal.toString()).put("title", "")))
        assertTrue(Geheimfelder.nochLesbar("tasks", lokal, 2))
        val um = Geheimfelder.zumNeuVerschluesseln("tasks", lokal, 2)
        val raus = Geheimfelder.zu("tasks", "a1", um, lokal, k, stufe = 2, ich = "konto2").put("id", "a1").put("stars", 2)
        assertFalse(raus.has("umgestellt"))
        assertFalse(Geheimfelder.nochLesbar("tasks", raus, 2))
        val zurueck = Geheimfelder.auf("tasks", raus, k)
        assertEquals("2026-12-20", zurueck.getString("due"))
        assertEquals("turns", zurueck.getString("mode"))
        assertEquals("konto1", zurueck.getString("created_by")) // bleibt, wer es eingetragen hat
        // Einkauf: nur abhaken schickt kein Bündel, neu eintragen schon
        assertFalse(Geheimfelder.zu("shopping", "s1", JSONObject().put("done", true), lokal, k, stufe = 2, ich = "x").has("geheim"))
        assertTrue(Geheimfelder.zu("shopping", "s1", JSONObject().put("title", "Milch"), null, k, stufe = 2, ich = "x", neu = true).has("geheim"))
        // Haken vom Kind: created_by darf lesbar bleiben, ohne dass immer neu verschlüsselt wird
        assertFalse(Geheimfelder.nochLesbar("task_log", JSONObject().put("day", "").put("person", "").put("created_by", "kind"), 2))
    }

    @Test fun aeltereAppLiestStufe2UndIhreAenderungGilt() {
        val felder = JSONObject().put("title", "Turnen").put("start_at", "2026-12-20 10:00:00.000Z").put("persons", JSONArray().put("p1"))
        val server = Geheimfelder.zu("events", "t1", felder, null, k, stufe = 2, ich = "konto1", neu = true).put("id", "t1")
        // ältere App kennt nur "geheim": Personen stehen als Kopie darin
        val alt = JSONObject(Verschluesselung.entschluesseln(k, "events/t1/geheim", server.getString("geheim"))!!)
        assertEquals("p1", alt.getJSONArray("persons").getString(0))
        // sie ändert die Personen lesbar, der Server merkt es sich in "offen"
        server.put("persons", JSONArray().put("p9")).put("offen", "persons").put("updated_by", "konto9").put("geaendert", "")
        assertTrue(Geheimfelder.nochLesbar("events", server, 2))
        val offen = Geheimfelder.auf("events", server, k)
        assertEquals("p9", offen.getJSONArray("persons").getString(0))
        assertEquals("konto9", offen.getString("updated_by"))
        // auch Geleertes gilt
        server.put("persons", JSONArray())
        assertEquals(0, Geheimfelder.auf("events", server, k).getJSONArray("persons").length())
        // nach dem Schlüsselwechsel wird auch das zweite Bündel erkannt
        val neu = Verschluesselung.neuerSchluessel()
        val nur2 = JSONObject().put("id", "t1").put("geheim2", server.getString("geheim2"))
        assertTrue(Geheimfelder.veraltet("events", nur2, neu, listOf(k)))
    }

    @Test fun geloeschtePersonenFallenBeimLesenWeg() {
        val j = JSONObject().put("persons", JSONArray().put("p1").put("weg")).put("brings", "weg").put("picks_up", "p1").put("title", "x")
        Geheimfelder.ohneGeloeschte(j, setOf("p1"))
        assertEquals("[\"p1\"]", j.getJSONArray("persons").toString())
        assertEquals("", j.getString("brings"))
        assertEquals("p1", j.getString("picks_up"))
        assertTrue(Geheimfelder.hatPersonen("events") && Geheimfelder.hatPersonen("task_log"))
        assertFalse(Geheimfelder.hatPersonen("shopping") || Geheimfelder.hatPersonen("persons"))
    }
}
