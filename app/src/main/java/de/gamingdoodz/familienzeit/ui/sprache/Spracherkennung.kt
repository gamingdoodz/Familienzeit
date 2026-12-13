package de.gamingdoodz.familienzeit.ui.sprache

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Was die Spracheingabe gerade tut. */
enum class SprachZustand { BEREIT, HOERT, DENKT, FEHLER, OHNE }

/**
 * Spracherkennung des Handys, ohne fremde Bibliothek und ohne eigenen Server.
 * Wenn möglich auf dem Gerät (Android 12+), sonst über den Erkennungsdienst des Handys mit „lieber offline“.
 * Es wird nur zugehört, solange der Knopf aktiv ist; Aufnahmen speichert die App nicht.
 */
class Spracherkennung(private val context: Context) {
    var zustand by mutableStateOf(SprachZustand.BEREIT)
        private set
    /** Lautstärke 0 bis 1, für das pulsierende Mikrofon. */
    var pegel by mutableFloatStateOf(0f)
        private set
    /** Was bisher verstanden wurde (während des Sprechens). */
    var teilText by mutableStateOf("")
        private set
    var fehler by mutableStateOf<String?>(null)
        private set
    /** Fertig verstanden: mögliche Sätze, wahrscheinlichster zuerst. Neue Liste bei jedem Ergebnis. */
    var ergebnis by mutableStateOf<List<String>>(emptyList())
        private set

    private var erkenner: SpeechRecognizer? = null
    private var aufGeraet = Build.VERSION.SDK_INT >= 31 &&
        runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)

    /** Gibt es auf diesem Handy überhaupt eine Spracherkennung? */
    val verfuegbar: Boolean
        get() = aufGeraet || runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)

    fun starten() {
        loesen()
        fehler = null
        teilText = ""
        pegel = 0f
        if (!verfuegbar) {
            zustand = SprachZustand.OHNE
            return
        }
        val e = try {
            if (aufGeraet && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            else SpeechRecognizer.createSpeechRecognizer(context)
        } catch (_: Exception) {
            if (aufGeraet) { aufGeraet = false; starten() } else zustand = SprachZustand.OHNE
            return
        }
        erkenner = e
        e.setRecognitionListener(Zuhoerer())
        val absicht = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }
        zustand = SprachZustand.HOERT
        try {
            e.startListening(absicht)
        } catch (_: Exception) {
            fehlerMelden(5)
        }
    }

    /** Fertig gesprochen: jetzt auswerten. */
    fun stoppen() {
        if (zustand == SprachZustand.HOERT) {
            zustand = SprachZustand.DENKT
            pegel = 0f
            runCatching { erkenner?.stopListening() }
        }
    }

    /** Ganz aufhören (Blatt geschlossen). */
    fun beenden() {
        loesen()
        if (zustand == SprachZustand.HOERT || zustand == SprachZustand.DENKT) zustand = SprachZustand.BEREIT
        pegel = 0f
    }

    private fun loesen() {
        erkenner?.let { runCatching { it.cancel() }; runCatching { it.destroy() } }
        erkenner = null
    }

    private fun fehlerMelden(code: Int) {
        // Erkennung auf dem Gerät klappt nicht (z. B. Sprache nicht geladen): einmal den normalen Dienst versuchen
        if (aufGeraet && code !in setOf(6, 7, 9)) {
            aufGeraet = false
            starten()
            return
        }
        loesen()
        pegel = 0f
        zustand = SprachZustand.FEHLER
        fehler = when (code) {
            6, 7 -> "Ich habe nichts verstanden. Tippe aufs Mikrofon und sprich noch mal."
            9 -> "Ohne Erlaubnis für das Mikrofon geht es nicht. Du kannst den Termin auch tippen."
            1, 2, 4, 11 -> "Die Spracherkennung braucht gerade Internet. Du kannst den Satz auch tippen."
            8 -> "Die Spracherkennung ist gerade beschäftigt. Versuch es gleich noch mal."
            3 -> "Das Mikrofon ist gerade nicht frei."
            12, 13 -> "Deutsch ist für die Spracherkennung noch nicht geladen. Du kannst den Satz tippen."
            else -> "Die Spracherkennung hat nicht geklappt. Versuch es noch mal oder tippe den Satz."
        }
    }

    private inner class Zuhoerer : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) { zustand = SprachZustand.HOERT }
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) {
            // ungefähr -2 (leise) bis 10 (laut)
            pegel = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
        }
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() {
            zustand = SprachZustand.DENKT
            pegel = 0f
        }
        override fun onError(error: Int) = fehlerMelden(error)
        override fun onResults(results: Bundle?) {
            val liste = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().filter { it.isNotBlank() }
            loesen()
            pegel = 0f
            if (liste.isEmpty()) {
                fehlerMelden(7)
            } else {
                zustand = SprachZustand.BEREIT
                ergebnis = liste.toList()
            }
        }
        override fun onPartialResults(partialResults: Bundle?) {
            partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { if (it.isNotBlank()) teilText = it }
        }
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
