package de.gamingdoodz.familienzeit.ui.daten

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract.CommonDataKinds.Event
import android.provider.ContactsContract.Data
import android.provider.ContactsPickerSessionContract
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Kontakte
import de.gamingdoodz.familienzeit.daten.Stammbaum
import de.gamingdoodz.familienzeit.daten.Umzug
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Name des Wegs: Kachel unter Importieren, Seitentitel und Hilfe. */
const val KONTAKTE_TITEL = "Aus den Kontakten"

/**
 * Kontakte aussuchen mit der Auswahl von Android (ab 17). Sie zeigt nur Kontakte mit einem Datum und gibt einmalig nur
 * die angetippten heraus. READ_CONTACTS braucht FamilienZeit dafür nicht und soll es auch nie bekommen: Google Play
 * verlangt für diese Berechtigung eine Begründung, und das ganze Adressbuch geht die App nichts an.
 */
internal object KontaktAuswahl {
    /** Mehr erlaubt Android auf einmal nicht. */
    const val HOECHSTENS = 100

    val moeglich: Boolean get() = Build.VERSION.SDK_INT >= 37

    @RequiresApi(37)
    private fun ab17(): Intent = Intent(ContactsPickerSessionContract.ACTION_PICK_CONTACTS)
        .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        .putExtra(ContactsPickerSessionContract.EXTRA_PICK_CONTACTS_SELECTION_LIMIT, HOECHSTENS)
        .putStringArrayListExtra(ContactsPickerSessionContract.EXTRA_PICK_CONTACTS_REQUESTED_DATA_FIELDS, arrayListOf(Event.CONTENT_ITEM_TYPE))

    fun intent(): Intent = if (Build.VERSION.SDK_INT >= 37) ab17() else throw ActivityNotFoundException()

    /** Name und Geburtstag der ausgewählten Kontakte, oder null, wenn die Auswahl nicht mehr gilt. */
    suspend fun lesen(context: Context, auswahl: Uri): Stammbaum.Datei? = withContext(Dispatchers.IO) {
        runCatching {
            val spalten = arrayOf(Data.LOOKUP_KEY, Data.DISPLAY_NAME_PRIMARY, Data.MIMETYPE, Event.START_DATE, Event.TYPE, Event.LABEL)
            // Eigene Filter lässt Android hier nicht zu
            context.contentResolver.query(auswahl, spalten, null, null, null)?.use { c ->
                val ereignisse = buildList {
                    while (c.moveToNext()) {
                        if (c.getString(2) != Event.CONTENT_ITEM_TYPE) continue
                        val eigenes = c.getString(5)?.lowercase().orEmpty()
                        add(
                            Kontakte.Ereignis(
                                kontakt = c.getString(0) ?: c.getString(1).orEmpty(),
                                name = c.getString(1),
                                datum = c.getString(3),
                                geburtstag = c.getInt(4) == Event.TYPE_BIRTHDAY || "geburtstag" in eigenes || "birthday" in eigenes,
                            ),
                        )
                    }
                }
                Kontakte.ausEreignissen(ereignisse)
            }
        }.getOrNull()
    }
}

private val TEILEN = Umzug.Anleitung(
    Umzug.Weg.TEXT,
    listOf(
        "Öffne deine Kontakte.",
        "Halte einen Kontakt gedrückt und tippe die anderen an.",
        "Tippe auf „Teilen“ und wähle FamilienZeit. Fragt das Handy nach der Art, nimm „Datei“ oder „VCF“.",
    ),
)

/** Erklärt, was gleich passiert. [auswahl]: Android zeigt die Kontakte selbst, sonst geht es über Teilen. */
@Composable
internal fun KontakteAnleitung(auswahl: Boolean, onKontakte: () -> Unit, onDatei: () -> Unit) {
    val context = LocalContext.current
    var keineApp by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                if (auswahl) {
                    "Android zeigt dir gleich deine Kontakte, bei denen ein Datum steht. Tippe an, wessen Geburtstag in den Kalender soll, höchstens ${KontaktAuswahl.HOECHSTENS} auf einmal."
                } else {
                    "Teile die Kontakte, deren Geburtstag in den Kalender soll, mit FamilienZeit."
                },
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            if (!auswahl) Anleitung(TEILEN)
            Hinweis(
                if (auswahl) {
                    "FamilienZeit bekommt nur Name und Datum der Kontakte, die du antippst. Dein Adressbuch sieht die App nicht."
                } else {
                    "FamilienZeit liest nur Name und Geburtstag der Kontakte, die du teilst. Dein Adressbuch sieht die App nicht."
                },
            )
            if (keineApp) Hinweis("Die Kontakte ließen sich nicht öffnen. Öffne sie bitte selbst.")
        }
        Unterleiste {
            Column(Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        if (auswahl) {
                            onKontakte()
                        } else {
                            val oeffnen = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CONTACTS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            keineApp = runCatching { context.startActivity(oeffnen) }.isFailure
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    KnopfText(if (auswahl) "Kontakte auswählen" else "Kontakte öffnen", style = MaterialTheme.typography.titleMedium)
                }
                TextButton(onClick = onDatei, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    KnopfText("Kontaktdatei auswählen (.vcf)")
                }
            }
        }
    }
}
