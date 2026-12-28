package de.gamingdoodz.familienzeit.ui.scanner

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.Size
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Eigener QR-Scanner (Kamera + ZXing), ganz ohne Google-Dienste.
 * Kamera über CameraX, Lesen mit ZXing – alles auf dem Handy, nichts wird gespeichert oder verschickt.
 * Die Kamera-Erlaubnis fragt nur dieser Bildschirm ab.
 */
class ErsatzScannerActivity : ComponentActivity() {

    /** Startet den Scanner (Eingabe: kann man den Code auch eintippen?), Ergebnis ist der gelesene Text oder null (abgebrochen). */
    object Vertrag : ActivityResultContract<Boolean, String?>() {
        override fun createIntent(context: Context, input: Boolean) =
            Intent(context, ErsatzScannerActivity::class.java).putExtra(EINTIPPEN, input)
        override fun parseResult(resultCode: Int, intent: Intent?): String? =
            if (resultCode == RESULT_OK) intent?.getStringExtra(TEXT) else null
    }

    private var zustand by mutableStateOf(ScannerZustand.WARTET)

    private val frage = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        zustand = when {
            ok -> ScannerZustand.KAMERA
            shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) -> ScannerZustand.ABGELEHNT
            else -> ScannerZustand.GESPERRT // „Nicht mehr fragen“: nur noch in den Einstellungen
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        if (kameraErlaubt()) zustand = ScannerZustand.KAMERA
        else if (savedInstanceState == null) frage.launch(Manifest.permission.CAMERA)
        else zustand = ScannerZustand.ABGELEHNT

        setContent {
            FamilienZeitTheme(dunkel = true) {
                ErsatzScannerOberflaeche(
                    zustand = zustand,
                    vorschau = { KameraVorschau(onGelesen = ::fertig) },
                    onErlauben = {
                        if (zustand == ScannerZustand.GESPERRT) einstellungenOeffnen()
                        else frage.launch(Manifest.permission.CAMERA)
                    },
                    onSchliessen = { finish() },
                    eintippen = intent.getBooleanExtra(EINTIPPEN, true),
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Zurück aus den Einstellungen mit erteilter Erlaubnis: gleich loslegen
        if (zustand != ScannerZustand.KAMERA && kameraErlaubt()) zustand = ScannerZustand.KAMERA
    }

    private fun kameraErlaubt() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun einstellungenOeffnen() {
        runCatching {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        }
    }

    private fun fertig(text: String) {
        if (isFinishing) return
        setResult(RESULT_OK, Intent().putExtra(TEXT, text))
        finish()
    }

    private companion object {
        const val TEXT = "text"
        const val EINTIPPEN = "eintippen"
    }
}

/** Kamerabild mit laufender QR-Erkennung. */
@Composable
private fun KameraVorschau(onGelesen: (String) -> Unit) {
    val context = LocalContext.current
    val besitzer = LocalLifecycleOwner.current
    val gelesen by rememberUpdatedState(onGelesen)
    val controller = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
            imageAnalysisBackpressureStrategy = ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
            imageAnalysisResolutionSelector = ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                )
                .build()
        }
    }
    DisposableEffect(besitzer) {
        val ausfuehrer = Executors.newSingleThreadExecutor()
        val hauptfaden = ContextCompat.getMainExecutor(context)
        val fertig = AtomicBoolean(false)
        controller.setImageAnalysisAnalyzer(ausfuehrer) { bild ->
            bild.use {
                if (fertig.get()) return@use
                val ebene = it.planes.firstOrNull() ?: return@use
                val puffer = ebene.buffer.apply { rewind() }
                val daten = ByteArray(puffer.remaining()).also { d -> puffer.get(d) }
                val text = QrLeser.lies(daten, it.width, it.height, ebene.rowStride)
                if (text != null && fertig.compareAndSet(false, true)) hauptfaden.execute { gelesen(text) }
            }
        }
        controller.bindToLifecycle(besitzer)
        // Geräte nur mit Frontkamera (manche Tablets, Laptops mit Android): die nehmen
        controller.initializationFuture.addListener({
            runCatching {
                if (!controller.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) &&
                    controller.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                ) controller.cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
            }
        }, hauptfaden)
        onDispose {
            controller.clearImageAnalysisAnalyzer()
            controller.unbind()
            ausfuehrer.shutdown()
        }
    }
    AndroidView(
        factory = {
            PreviewView(it).apply {
                // TextureView: läuft auch auf ungewöhnlichen Geräten (z. B. Android-Unterstützung auf Sailfish)
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
                this.controller = controller
            }
        },
        modifier = Modifier.fillMaxSize(),
    )
}
