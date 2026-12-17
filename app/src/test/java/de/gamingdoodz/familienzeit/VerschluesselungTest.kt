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
        val raus = Geheimfelder.zu("shopping", "s1", JSONObject().put("id", "s1").put("title", "Milch").put("amount", "2 l").put("done", true), null, k)
        val ohne = Geheimfelder.auf("shopping", raus, null)
        assertEquals("", ohne.getString("title"))
        assertEquals(true, ohne.getBoolean("done"))
        assertEquals("Milch", Geheimfelder.auf("shopping", raus, k).getString("title"))
        // lesbare Einträge (Familie noch nicht verschlüsselt) gehen unverändert durch
        val lesbar = JSONObject().put("id", "s2").put("title", "Brot")
        assertEquals("Brot", Geheimfelder.auf("shopping", lesbar, k).getString("title"))
    }
}
