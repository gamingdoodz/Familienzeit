package de.gamingdoodz.familienzeit.ui.personen

import de.gamingdoodz.familienzeit.ui.theme.Dialog
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

/** Größe der fertigen Fotos (quadratisch). Klein genug für den Server, scharf genug für große Bilder. */
const val FOTO_GROESSE = 512

/** Bild aus Galerie oder Kamera laden: verkleinert und richtig herum gedreht. Null, wenn es nicht geht. */
fun bildLaden(context: Context, uri: Uri, maxSeite: Int = 2048): Bitmap? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val quelle = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(quelle) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val groesste = max(info.size.width, info.size.height)
            if (groesste > maxSeite) {
                val f = maxSeite.toFloat() / groesste
                decoder.setTargetSize((info.size.width * f).toInt().coerceAtLeast(1), (info.size.height * f).toInt().coerceAtLeast(1))
            }
        }
    } else {
        val masse = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, masse) }
        var teiler = 1
        while (max(masse.outWidth, masse.outHeight) / (teiler * 2) >= maxSeite) teiler *= 2
        val bild = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = teiler })
        } ?: return@runCatching null
        val drehung = context.contentResolver.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
        if (drehung == 0f) bild else Bitmap.createBitmap(bild, 0, 0, bild.width, bild.height, Matrix().apply { postRotate(drehung) }, true)
    }
}.getOrNull()

/** Ausschnitt [quelle] (in Bildpunkten) als quadratisches JPEG. */
private fun ausschneiden(bild: Bitmap, quelle: Rect): ByteArray {
    val fertig = Bitmap.createBitmap(FOTO_GROESSE, FOTO_GROESSE, Bitmap.Config.ARGB_8888)
    android.graphics.Canvas(fertig).drawBitmap(
        bild,
        quelle,
        Rect(0, 0, FOTO_GROESSE, FOTO_GROESSE),
        Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG),
    )
    return ByteArrayOutputStream().use { aus ->
        fertig.compress(Bitmap.CompressFormat.JPEG, 88, aus)
        aus.toByteArray()
    }
}

/**
 * Ausschnitt für das runde Personenbild wählen: mit zwei Fingern zoomen, mit einem verschieben,
 * doppelt tippen zoomt hinein oder zurück. Der Kreis ist immer ganz mit Bild gefüllt.
 */
@Composable
fun FotoZuschnitt(bild: Bitmap, onFertig: (ByteArray) -> Unit, onAbbrechen: () -> Unit) {
    val bildCompose = remember(bild) { bild.asImageBitmap() }
    val scope = rememberCoroutineScope()
    var zoom by remember { mutableFloatStateOf(1f) }
    var versatz by remember { mutableStateOf(Offset.Zero) }
    var arbeitet by remember { mutableStateOf(false) }
    val erscheinen = remember { Animatable(0f) }
    LaunchedEffect(Unit) { erscheinen.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow)) }

    Dialog(
        onDismissRequest = onAbbrechen,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize().background(Color(0xFF0B0F0E))) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val dichte = LocalDensity.current
                val breite = with(dichte) { maxWidth.toPx() }
                val hoehe = with(dichte) { maxHeight.toPx() }
                val kreis = min(breite, hoehe) * 0.8f
                val mitte = Offset(breite / 2f, hoehe / 2f)
                // Grundmaßstab: Bild deckt den Kreis gerade ganz ab
                val grund = kreis / min(bild.width, bild.height).toFloat()

                fun begrenzt(o: Offset, z: Float): Offset {
                    val s = grund * z
                    val maxX = max(0f, (bild.width * s - kreis) / 2f)
                    val maxY = max(0f, (bild.height * s - kreis) / 2f)
                    return Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
                }

                Canvas(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(bild) {
                            detectTransformGestures { _, schub, faktor, _ ->
                                val z = (zoom * faktor).coerceIn(1f, 6f)
                                zoom = z
                                versatz = begrenzt(versatz + schub, z)
                            }
                        }
                        .pointerInput(bild) {
                            detectTapGestures(onDoubleTap = {
                                if (zoom > 1.4f) {
                                    zoom = 1f
                                    versatz = Offset.Zero
                                } else {
                                    zoom = 2.2f
                                    versatz = begrenzt(versatz, zoom)
                                }
                            })
                        }
                        .graphicsLayer {
                            alpha = erscheinen.value
                            scaleX = 0.92f + 0.08f * erscheinen.value
                            scaleY = scaleX
                        },
                ) {
                    val s = grund * zoom
                    withTransform({
                        translate(mitte.x + versatz.x, mitte.y + versatz.y)
                        scale(s, s, pivot = Offset.Zero)
                    }) {
                        drawImage(bildCompose, topLeft = Offset(-bild.width / 2f, -bild.height / 2f))
                    }
                    // Abdunkeln außerhalb des Kreises
                    val loch = Path().apply {
                        fillType = PathFillType.EvenOdd
                        addRect(ComposeRect(0f, 0f, size.width, size.height))
                        addOval(ComposeRect(mitte, kreis / 2f))
                    }
                    drawPath(loch, Color.Black.copy(alpha = 0.62f))
                    drawCircle(Color.White.copy(alpha = 0.9f), radius = kreis / 2f, center = mitte, style = Stroke(2.dp.toPx()))
                }

                Column(
                    Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp),
                ) {
                    Text(
                        "Ausschnitt wählen",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Mit zwei Fingern zoomen, mit einem verschieben",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = onAbbrechen,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            modifier = Modifier.weight(1f).height(56.dp),
                        ) { KnopfText("Abbrechen") }
                        Button(
                            onClick = {
                                if (arbeitet) return@Button
                                arbeitet = true
                                val s = grund * zoom
                                val seite = kreis / s
                                val mx = bild.width / 2f - versatz.x / s
                                val my = bild.height / 2f - versatz.y / s
                                val links = (mx - seite / 2f).coerceIn(0f, bild.width - seite)
                                val oben = (my - seite / 2f).coerceIn(0f, bild.height - seite)
                                val quelle = Rect(
                                    links.toInt(),
                                    oben.toInt(),
                                    (links + seite).toInt().coerceAtMost(bild.width),
                                    (oben + seite).toInt().coerceAtMost(bild.height),
                                )
                                scope.launch {
                                    val jpeg = withContext(Dispatchers.Default) { ausschneiden(bild, quelle) }
                                    onFertig(jpeg)
                                }
                            },
                            modifier = Modifier.weight(1f).height(56.dp),
                        ) { KnopfText("Übernehmen") }
                    }
                }
            }
        }
    }
}
