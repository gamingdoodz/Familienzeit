package de.gamingdoodz.familienzeit.ui.symbole

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.daten.Bildwahl

/**
 * Gezeichnete Bilder statt Emojis. Gespeichert bleiben Emojis (Server, Vorlagen, Personen),
 * gezeigt wird immer das passende Symbol aus [BildsymbolTabelle] oder ein Ersatz.
 */
object Bildsymbole {
    private fun schluessel(zeichen: String) = zeichen.trim().replace("️", "")

    /** Zeichnung zum Emoji oder null, wenn es keine eigene gibt. */
    @DrawableRes
    fun zeichnung(zeichen: String): Int? = BildsymbolTabelle.zeichnung(schluessel(zeichen))

    /** Zeichnung zum Emoji, sonst der Ersatz (Funkeln). */
    @DrawableRes
    fun oderErsatz(zeichen: String): Int = zeichnung(zeichen) ?: BildsymbolTabelle.ersatz

    fun kennt(zeichen: String): Boolean = zeichnung(zeichen) != null

    /** Gesichter von Menschen: dafür zeigen Personen ihren Anfangsbuchstaben. */
    fun istMensch(zeichen: String): Boolean = schluessel(zeichen) in BildsymbolTabelle.menschen

    /** Ist das ein Bild (Emoji) und kein Buchstabe? */
    fun istBild(zeichen: String): Boolean = Bildwahl.emoji(zeichen) != null
}

/** Ein gezeichnetes Bild zu einem gespeicherten Emoji, eingefärbt (z. B. in der Personenfarbe). */
@Composable
fun Bildsymbol(
    zeichen: String,
    modifier: Modifier = Modifier,
    groesse: Dp = 24.dp,
    farbe: Color = LocalContentColor.current,
    beschreibung: String? = null,
) {
    Icon(
        painterResource(Bildsymbole.oderErsatz(zeichen)),
        contentDescription = beschreibung,
        tint = farbe,
        modifier = modifier.size(groesse),
    )
}

/** Bild oder Buchstabe: Emojis werden gezeichnet, Buchstaben als fette Schrift. */
@Composable
fun ZeichenBild(
    zeichen: String,
    groesse: Dp,
    farbe: Color,
    modifier: Modifier = Modifier,
    schriftFaktor: Float = 0.5f,
    textFarbe: Color = farbe,
) {
    if (Bildsymbole.istBild(zeichen)) {
        Bildsymbol(zeichen, modifier, groesse, farbe)
    } else {
        Text(
            zeichen,
            modifier = modifier,
            style = TextStyle(fontSize = (groesse.value * schriftFaktor * 1.6f).sp, fontWeight = FontWeight.ExtraBold, color = textFarbe),
            maxLines = 1,
        )
    }
}

/** Warmes Gold für Sterne (Aufgaben), in Hell und Dunkel gut sichtbar. */
val SternFarbe = Color(0xFFF0A202)

/** Sterne nebeneinander, z. B. 2 = zwei Sterne. Ab 4 als Stern mit Zahl. */
@Composable
fun Sterne(anzahl: Int, groesse: Dp = 16.dp, modifier: Modifier = Modifier, textFarbe: Color = LocalContentColor.current) {
    androidx.compose.foundation.layout.Row(modifier, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        if (anzahl in 1..3) {
            repeat(anzahl) { Icon(Symbole.Stern, contentDescription = null, tint = SternFarbe, modifier = Modifier.size(groesse)) }
        } else if (anzahl > 3) {
            SternZahl(anzahl, groesse, textFarbe = textFarbe)
        }
    }
}

/** Ein Stern mit Zahl daneben: „★ 12“. */
@Composable
fun SternZahl(anzahl: Int, groesse: Dp = 16.dp, modifier: Modifier = Modifier, textFarbe: Color = LocalContentColor.current, stil: TextStyle? = null) {
    androidx.compose.foundation.layout.Row(modifier, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Icon(Symbole.Stern, contentDescription = null, tint = SternFarbe, modifier = Modifier.size(groesse))
        androidx.compose.foundation.layout.Spacer(Modifier.size(4.dp))
        Text(
            "$anzahl",
            style = stil ?: androidx.compose.material3.MaterialTheme.typography.labelLarge,
            color = textFarbe,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}
