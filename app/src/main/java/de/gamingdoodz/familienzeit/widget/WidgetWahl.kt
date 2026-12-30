package de.gamingdoodz.familienzeit.widget

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateMapOf
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import de.gamingdoodz.familienzeit.ui.gestalten.Kachel

/** Ansichten der Kalender-Widgets. Beim Einrichten wählbar, später über „Einstellungen“ am Widget änderbar. */
enum class Ansicht(val bild: String, val titel: String, val text: String) {
    HEUTE("☀️", "Termine heute", "Was heute noch kommt, danach morgen"),
    WOCHE("📅", "Woche", "Die nächsten 7 Tage mit allen Terminen"),
    PLANER("🧑‍🤝‍🧑", "Planer", "Tage als Zeilen, jede Person eine Spalte"),
    MONAT("📆", "Monat", "Der ganze Monat auf einen Blick, zum Blättern"),
    TERMINE("📋", "Nächste Termine", "Alles, was in den nächsten 4 Wochen ansteht"),
    FAMILIE("👨‍👩‍👧", "Wer hat was", "Für jede Person der nächste Termin"),
    ;

    /** Bei dieser Ansicht kann man eine Person wählen. */
    val mitPerson: Boolean get() = this != FAMILIE && this != PLANER
}

/**
 * Was für ein einzelnes Widget gewählt ist.
 * [ansicht] null = die Ansicht, mit der das Widget angelegt wurde. [person] null = ganze Familie.
 * [versatz] Monate vor oder zurück (nur Monat). [countdown] gewählter Termin (nur Countdown-Widget).
 */
data class Wahl(
    val ansicht: Ansicht? = null,
    val person: String? = null,
    val versatz: Int = 0,
    val countdown: String? = null,
    /** Nur Knöpfe-Widget. null = noch nichts gewählt. */
    val kacheln: List<Kachel>? = null,
)

/**
 * Einstellungen je Widget, auf dem Handy gespeichert. Als Compose-Zustand, damit sich das Widget
 * sofort neu zeichnet, wenn sich etwas ändert (wie bei den Kalenderdaten).
 */
object WidgetWahl {
    private const val DATEI = "widget_wahl"
    private var speicher: SharedPreferences? = null
    private val stand = mutableStateMapOf<Int, Wahl>()

    /** Einmal aus dem Speicher holen (vor dem Zeichnen aufrufen). */
    @Synchronized
    fun laden(context: Context) {
        if (speicher != null) return
        val s = context.applicationContext.getSharedPreferences(DATEI, Context.MODE_PRIVATE)
        s.all.forEach { (k, v) ->
            val nr = k.removePrefix("w_").toIntOrNull() ?: return@forEach
            stand[nr] = lesen(v as? String ?: return@forEach)
        }
        speicher = s
    }

    /** Wahl für das Widget mit der Nummer [nr] (liest Zustand: Änderungen zeichnen neu). */
    fun von(nr: Int): Wahl = stand[nr] ?: Wahl()

    fun setzen(context: Context, nr: Int, wahl: Wahl) {
        laden(context)
        stand[nr] = wahl
        speicher?.edit()?.putString("w_$nr", schreiben(wahl))?.apply()
    }

    /** Widget vom Startbildschirm entfernt. */
    fun entfernen(context: Context, nummern: IntArray) {
        laden(context)
        val e = speicher?.edit() ?: return
        nummern.forEach { stand.remove(it); e.remove("w_$it") }
        e.apply()
    }

    // Einfaches Format: ansicht|person|versatz|countdown|kacheln (mit Komma)
    private fun schreiben(w: Wahl) = listOf(w.ansicht?.name.orEmpty(), w.person.orEmpty(), w.versatz.toString(), w.countdown.orEmpty(), w.kacheln?.joinToString(",") { it.name }.orEmpty()).joinToString("|")

    private fun lesen(s: String): Wahl {
        val t = s.split('|')
        return Wahl(
            ansicht = Ansicht.entries.firstOrNull { it.name == t.getOrNull(0) },
            person = t.getOrNull(1)?.ifBlank { null },
            versatz = t.getOrNull(2)?.toIntOrNull() ?: 0,
            countdown = t.getOrNull(3)?.ifBlank { null },
            kacheln = t.getOrNull(4)?.ifBlank { null }?.split(',')?.mapNotNull { Kachel.aus(it) },
        )
    }
}

/** Pfeile im Monats-Widget: einen Monat vor oder zurück, 0 = zurück zu heute. */
class MonatBlaettern : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val nr = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        val schritt = parameters[SCHRITT] ?: 0
        WidgetWahl.laden(context)
        val w = WidgetWahl.von(nr)
        val neu = if (schritt == 0) 0 else (w.versatz + schritt).coerceIn(-24, 24)
        WidgetWahl.setzen(context, nr, w.copy(versatz = neu))
        Widgets.neuZeichnen(context, glanceId)
    }

    companion object {
        val SCHRITT = ActionParameters.Key<Int>("schritt")
    }
}
