package de.gamingdoodz.familienzeit.einstellungen

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Darstellung(val titel: String) {
    SYSTEM("Wie Handy"),
    HELL("Hell"),
    DUNKEL("Dunkel"),
}

/** Einstellungen, die nur auf diesem Handy gelten. */
class Einstellungen(context: Context) {
    private val speicher = context.getSharedPreferences("einstellungen", Context.MODE_PRIVATE)

    var darstellung by mutableStateOf(
        Darstellung.entries.firstOrNull { it.name == speicher.getString(DARSTELLUNG, null) }
            ?: Darstellung.SYSTEM,
    )
        private set

    var hintergrundFarben by mutableStateOf(speicher.getBoolean(HINTERGRUND_FARBEN, false))
        private set

    fun setzeDarstellung(wert: Darstellung) {
        darstellung = wert
        speicher.edit().putString(DARSTELLUNG, wert.name).apply()
    }

    fun setzeHintergrundFarben(wert: Boolean) {
        hintergrundFarben = wert
        speicher.edit().putBoolean(HINTERGRUND_FARBEN, wert).apply()
    }

    private companion object {
        const val DARSTELLUNG = "darstellung"
        const val HINTERGRUND_FARBEN = "hintergrund_farben"
    }
}
