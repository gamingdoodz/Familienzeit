package de.gamingdoodz.familienzeit

import android.Manifest
import android.app.Activity
import android.content.ContentProviderOperation
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Event
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.gamingdoodz.familienzeit.daten.Kontakte
import de.gamingdoodz.familienzeit.ui.daten.KontaktAuswahl
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Geburtstage aus echten Android-Kontakten (Namen erfunden): die Auswahl von Android 17 ohne Zugriff auf das
 * Adressbuch, und die Kontaktdatei, die Android beim Teilen schreibt.
 */
@RunWith(AndroidJUnit4::class)
class KontakteAuswaehlen {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val app = instr.targetContext

    /** Kontakte anlegen und löschen darf nur der Test selbst, nicht die App. */
    private fun <T> alsHelfer(was: () -> T): T {
        instr.uiAutomation.adoptShellPermissionIdentity(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)
        try {
            return was()
        } finally {
            instr.uiAutomation.dropShellPermissionIdentity()
        }
    }

    private val roh = mutableListOf<Uri>()

    private fun anlegen(name: String, tag: String?) {
        val ops = arrayListOf(
            ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null).withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null).build(),
        )
        fun angabe(art: String, vararg werte: Pair<String, Any>) {
            ops += ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0).withValue(ContactsContract.Data.MIMETYPE, art)
                .also { b -> werte.forEach { (k, v) -> b.withValue(k, v) } }.build()
        }
        angabe(StructuredName.CONTENT_ITEM_TYPE, StructuredName.DISPLAY_NAME to name)
        if (tag != null) angabe(Event.CONTENT_ITEM_TYPE, Event.START_DATE to tag, Event.TYPE to Event.TYPE_BIRTHDAY)
        roh += app.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)[0].uri!!
    }

    @Before fun kontakte() = alsHelfer {
        anlegen("Nora Berger", "1992-03-05")
        anlegen("Jörg Sommer", "--05-01")
        anlegen("Praxis Winter", null)
    }

    @After fun aufraeumen() = alsHelfer { roh.forEach { app.contentResolver.delete(it, null, null) } }

    @Test fun geteilteKontaktdatei() {
        val datei = alsHelfer {
            val schluessel = app.contentResolver.query(ContactsContract.Contacts.CONTENT_URI, arrayOf(ContactsContract.Contacts.LOOKUP_KEY), null, null, null)!!
                .use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
            val uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_MULTI_VCARD_URI, Uri.encode(schluessel.joinToString(":")))
            app.contentResolver.openInputStream(uri)!!.use { Kontakte.lesen(it) }
        }
        assertNotNull("Android schreibt keine lesbare Kontaktdatei", datei)
        val nach = datei!!.menschen.associateBy { it.anzeige }
        assertEquals(setOf("Nora Berger", "Jörg Sommer"), nach.keys)
        assertEquals(LocalDate.of(1992, 3, 5), nach["Nora Berger"]!!.geburt)
        assertFalse(nach["Jörg Sommer"]!!.jahrBekannt)
    }

    @Test fun auswahlVonAndroid() {
        assumeTrue("Gibt es erst ab Android 17", KontaktAuswahl.moeglich)
        assertEquals(android.content.pm.PackageManager.PERMISSION_DENIED, app.checkSelfPermission(Manifest.permission.READ_CONTACTS))
        val activity = instr.startActivitySync(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
        val fertig = CountDownLatch(1)
        var ergebnis: ActivityResult? = null
        lateinit var start: ActivityResultLauncher<Intent>
        instr.runOnMainSync {
            start = activity.activityResultRegistry.register("kontakte-test", ActivityResultContracts.StartActivityForResult()) {
                ergebnis = it
                fertig.countDown()
            }
            start.launch(KontaktAuswahl.intent())
        }
        tippe("Nora Berger", Regex("Nora Berger.*"))
        assertTrue("Kontakt ohne Datum steht zur Auswahl", knoten().none { "Praxis Winter" in text(it) })
        tippe("Bestätigen", Regex("(?i)(done|add|select|share|ok|fertig|hinzufügen|auswählen|teilen|weiter|next|continue|allow|confirm)( \\(?\\d+\\)?.*)?"))
        assertTrue("Keine Antwort der Auswahl\n${bildschirm()}", fertig.await(20, TimeUnit.SECONDS))
        assertEquals(Activity.RESULT_OK, ergebnis!!.resultCode)
        val datei = runBlocking { KontaktAuswahl.lesen(app, ergebnis!!.data!!.data!!) }
        assertNotNull("Auswahl ließ sich nicht lesen", datei)
        assertEquals(listOf("Nora Berger" to LocalDate.of(1992, 3, 5)), datei!!.menschen.map { it.anzeige to it.geburt })
        instr.runOnMainSync { start.unregister(); activity.finish() }
    }

    private fun text(n: AccessibilityNodeInfo) = (n.text ?: n.contentDescription ?: "").toString()

    private fun knoten(): List<AccessibilityNodeInfo> = buildList {
        fun lauf(n: AccessibilityNodeInfo?) {
            if (n == null) return
            add(n)
            for (i in 0 until n.childCount) lauf(n.getChild(i))
        }
        lauf(instr.uiAutomation.rootInActiveWindow)
    }

    private fun bildschirm() = knoten().joinToString("\n") { "${it.packageName} ${it.className} „${text(it)}“ klickbar=${it.isClickable} an=${it.isEnabled}" }

    private fun tippe(was: String, muster: Regex) {
        repeat(40) {
            Thread.sleep(500)
            // Der Text sitzt oft in einer Zeile, die selbst angetippt werden will
            val ziel = knoten().filter { n -> n.packageName != app.packageName && muster.matches(text(n).trim()) }
                .firstNotNullOfOrNull { n -> generateSequence(n) { it.parent }.firstOrNull { it.isClickable && it.isEnabled } }
            if (ziel?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) return
        }
        throw AssertionError("„$was“ nicht gefunden\n${bildschirm()}")
    }
}
