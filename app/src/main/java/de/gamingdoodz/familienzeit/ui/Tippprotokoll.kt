package de.gamingdoodz.familienzeit.ui

import android.content.Context
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Fehlersuche: zeigt oben am Bildschirm, welche Berührungen bei der App ankommen und was mit ihnen passiert.
 * Einschalten unter Einstellungen → Über → „Fehlersuche: Tippen anzeigen“. Nur auf dem Handy, nichts wird gesendet.
 */
object Tippprotokoll {
    private const val SCHLUESSEL = "tippprotokoll"
    var an by mutableStateOf(false)
        private set
    val zeilen = mutableStateListOf<String>()

    fun laden(context: Context) {
        an = context.getSharedPreferences("einstellungen", Context.MODE_PRIVATE).getBoolean(SCHLUESSEL, false)
    }

    fun setzen(context: Context, wert: Boolean) {
        an = wert
        zeilen.clear()
        context.getSharedPreferences("einstellungen", Context.MODE_PRIVATE).edit().putBoolean(SCHLUESSEL, wert).apply()
    }

    fun merken(text: String) {
        if (!an) return
        zeilen.add(0, text)
        while (zeilen.size > 9) zeilen.removeAt(zeilen.lastIndex)
    }

    /** Vom Fenster (MainActivity.dispatchTouchEvent), bevor Compose etwas sieht. */
    fun fenster(e: MotionEvent, behandelt: Boolean) {
        if (!an) return
        val art = when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> "DOWN"
            MotionEvent.ACTION_UP -> "UP"
            MotionEvent.ACTION_CANCEL -> "CANCEL"
            MotionEvent.ACTION_POINTER_DOWN -> "P_DOWN"
            MotionEvent.ACTION_POINTER_UP -> "P_UP"
            else -> return // MOVE nicht, sonst läuft die Liste voll
        }
        val flags = buildList {
            if (e.flags and MotionEvent.FLAG_WINDOW_IS_OBSCURED != 0) add("VERDECKT")
            if (e.flags and MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED != 0) add("TEILW_VERDECKT")
            if (e.flags and 0x20 != 0) add("CANCELED") // FLAG_CANCELED
            val werkzeug = e.getToolType(e.actionIndex)
            if (werkzeug != MotionEvent.TOOL_TYPE_FINGER) add("tool=$werkzeug")
            if (e.classification != MotionEvent.CLASSIFICATION_NONE) add("klasse=${e.classification}")
        }.joinToString(" ")
        merken("Fenster $art ${e.x.toInt()},${e.y.toInt()} ${if (behandelt) "ok" else "NICHT behandelt"} $flags".trim())
    }
}

/** Legt das Protokoll über die App (lässt alle Berührungen durch) und schaut nach, ob Compose sie verbraucht. */
@Composable
fun MitTippprotokoll(inhalt: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        // Final: nachdem alle Knöpfe darunter das Ereignis gesehen haben
                        val e = awaitPointerEvent(PointerEventPass.Final)
                        if (!Tippprotokoll.an) continue
                        val c = e.changes.firstOrNull() ?: continue
                        val art = when (e.type) {
                            PointerEventType.Press -> "Druck"
                            PointerEventType.Release -> "Los"
                            else -> continue
                        }
                        Tippprotokoll.merken("Compose $art ${c.position.x.toInt()},${c.position.y.toInt()} ${if (c.isConsumed) "von Knopf genommen" else "von niemandem genommen"}")
                    }
                }
            },
    ) {
        inhalt()
        if (Tippprotokoll.an) {
            Column(
                Modifier
                    .align(Alignment.TopCenter)
                    .safeDrawingPadding()
                    .padding(8.dp)
                    .fillMaxWidth()
                    .background(Color(0xCC000000), RoundedCornerShape(8.dp))
                    .padding(8.dp)
                    .clearAndSetSemantics {},
            ) {
                Text("Fehlersuche Tippen (neueste oben)", color = Color.Yellow, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                Tippprotokoll.zeilen.forEach {
                    Text(it, color = Color.White, fontSize = 11.sp, lineHeight = 13.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

/** Klick eines Knopfes melden (für die Fehlersuche). */
fun klickGemerkt(name: String) = Tippprotokoll.merken("KLICK: $name")
