package de.gamingdoodz.familienzeit.ui.personen

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import de.gamingdoodz.familienzeit.daten.Person
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Kleiner Speicher für Personenfotos, damit Listen beim Scrollen nicht neu laden. */
object FotoLader {
    private val speicher = LruCache<String, ImageBitmap>(40)

    fun ausSpeicher(schluessel: String): ImageBitmap? = speicher.get(schluessel)

    fun laden(schluessel: String, datei: File): ImageBitmap? {
        speicher.get(schluessel)?.let { return it }
        val bild = runCatching { BitmapFactory.decodeFile(datei.path)?.asImageBitmap() }.getOrNull() ?: return null
        speicher.put(schluessel, bild)
        return bild
    }
}

/** Foto der Person (geladen im Hintergrund) oder null. */
@Composable
fun fotoVon(person: Person): ImageBitmap? {
    val datei = person.foto
    val schluessel = datei?.let { it.path + ":" + person.fotoStand }
    val bild by produceState(schluessel?.let(FotoLader::ausSpeicher), schluessel) {
        if (schluessel == null || datei == null) {
            value = null
        } else if (value == null) {
            value = withContext(Dispatchers.IO) { FotoLader.laden(schluessel, datei) }
        }
    }
    return bild
}
