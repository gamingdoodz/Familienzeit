package de.gamingdoodz.familienzeit

import android.Manifest
import android.content.Context
import android.provider.CalendarContract
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Sicht
import de.gamingdoodz.familienzeit.daten.Spiegel
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Wiederholung
import de.gamingdoodz.familienzeit.konto.Familien
import de.gamingdoodz.familienzeit.konto.Konto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime

/**
 * Eigener Kalender „FamilienZeit“ ohne Google-Konto (Kevs Vater, Jolla): mit dem echten Android-Kalender
 * anlegen, Termine hineinschreiben (private bleiben draußen), beim Ausschalten wieder ganz entfernen.
 */
@RunWith(AndroidJUnit4::class)
class HandyKalenderSpiegel {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx: Context = instr.targetContext
    private val platz = 4

    @Test fun eigenerKalender() = runBlocking {
        Spiegel.RECHTE.forEach { instr.uiAutomation.grantRuntimePermission(ctx.packageName, it) }
        assertTrue(Spiegel.RECHTE.contains(Manifest.permission.WRITE_CALENDAR))
        ctx.getSharedPreferences(Familien.name("konto", platz), Context.MODE_PRIVATE).edit()
            .putString("familie", "testfamilie").putString("familien_name", "Gipp").commit()
        ctx.getSharedPreferences(Familien.name("spiegel", platz), Context.MODE_PRIVATE).edit().clear().commit()
        val konto = Konto(ctx, platz)
        val spiegel = Spiegel(ctx, konto, CoroutineScope(SupervisorJob() + Dispatchers.Default))

        val ziel = spiegel.eigenerKalender()
        assertNotNull("Kalender ließ sich nicht anlegen", ziel)
        ziel!!
        assertTrue(ziel.eigen)
        assertEquals("FamilienZeit · Gipp", ziel.name)
        // Zweiter Aufruf legt keinen zweiten an
        assertEquals(ziel.id, spiegel.eigenerKalender()?.id)
        assertTrue("Steht nicht in der Auswahl", spiegel.ziele().any { it.id == ziel.id && it.eigen })
        assertEquals(CalendarContract.ACCOUNT_TYPE_LOCAL, kalenderTyp(ziel.id))

        spiegel.einschalten(ziel)
        val morgen = LocalDate.now().plusDays(1)
        val daten = Kalenderdaten(
            listOf(Person("p1", "Manfred", 0, geburtstag = LocalDate.of(1955, 3, 14))),
            listOf(
                Termin("t1", "Zahnarzt", morgen, von = LocalTime.of(10, 0), bis = LocalTime.of(11, 0), personen = listOf("p1")),
                Termin("t2", "Turnen", morgen, von = LocalTime.of(16, 0), bis = LocalTime.of(17, 0), wiederholung = Wiederholung.WOECHENTLICH),
                Termin("t3", "Geschenk kaufen", morgen, sicht = Sicht.NUR_ICH),
            ),
        )
        spiegel.abgleichen(daten, immer = true)
        assertNull(spiegel.fehler)
        val titel = eintraege(ziel.id)
        assertEquals(setOf("Zahnarzt", "Turnen", "Geburtstag Manfred"), titel.toSet())

        // Ausschalten nimmt den ganzen Kalender wieder weg
        spiegel.ausschalten()
        assertNull("Kalender ist noch da", kalenderTyp(ziel.id))
        assertTrue(spiegel.ziele().none { it.id == ziel.id })
    }

    private fun kalenderTyp(id: Long): String? = ctx.contentResolver.query(
        CalendarContract.Calendars.CONTENT_URI,
        arrayOf(CalendarContract.Calendars.ACCOUNT_TYPE),
        "${CalendarContract.Calendars._ID} = ?",
        arrayOf(id.toString()),
        null,
    )?.use { if (it.moveToFirst()) it.getString(0) else null }

    private fun eintraege(id: Long): List<String> = ctx.contentResolver.query(
        CalendarContract.Events.CONTENT_URI,
        arrayOf(CalendarContract.Events.TITLE),
        "${CalendarContract.Events.CALENDAR_ID} = ? AND ${CalendarContract.Events.DELETED} = 0",
        arrayOf(id.toString()),
        null,
    )?.use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }.orEmpty()
}
