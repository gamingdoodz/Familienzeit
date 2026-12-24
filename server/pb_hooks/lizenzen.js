// Seite „Lizenzen und Quellen“ (https://…/lizenzen): freie Bausteine von App, Web-Oberfläche und Server.
// Wird mit require geladen, ist selbst kein Hook. Die App hat dieselbe Liste offline (Lizenzen.kt).
// Neue Bibliothek, Schrift oder Datenquelle: hier, in Lizenzen.kt und in werkzeuge/lizenzwache.json eintragen.

module.exports = function lizenzSeite(lib) {
  const zeile = (name, wofuer, lizenz, link) =>
    `<li><b>${name}</b> · ${wofuer}<br>Lizenz: <a href="${link}" rel="noopener">${lizenz}</a></li>`
  return `<!doctype html>
<html lang="de"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<meta name="theme-color" content="#1F6B5E">
<meta name="description" content="Freie Bausteine, Schriften, Symbole und Daten, die FamilienZeit nutzt, mit ihren Lizenzen.">
<title>Lizenzen und Quellen · FamilienZeit</title>
<style>
${lib.STIL}
.karte{text-align:left}
h1{font-size:28px;text-align:center}
h2{font-size:19px;margin:26px 0 8px}
p,li{font-size:16px;line-height:1.55;color:var(--leise)}
ul{margin:0;padding-left:22px}
li{margin:8px 0}
b{color:var(--text)}
a{color:var(--prim)}
</style></head>
<body><div class="hof"></div><main>
<div class="karte">
<h1>Lizenzen und Quellen</h1>
<p>FamilienZeit ist kostenlos und nutzt diese freien Bausteine und Daten. Danke an alle, die sie teilen! Den vollständigen Lizenztext zeigt die App unter Einstellungen → Über die App → Lizenzen und Quellen.</p>

<h2>In der App</h2>
<ul>
${zeile("Android Jetpack und Compose", "Oberfläche, Widgets, Hintergrund, Kamera · Google LLC", "Apache 2.0", "https://www.apache.org/licenses/LICENSE-2.0")}
${zeile("Kotlin", "Programmiersprache · JetBrains s.r.o.", "Apache 2.0", "https://www.apache.org/licenses/LICENSE-2.0")}
${zeile("ZXing", "QR-Codes für Einladungen", "Apache 2.0", "https://github.com/zxing/zxing/blob/master/LICENSE")}
${zeile("Vosk und Sprachmodell vosk-model-small-de-0.15", "Spracheingabe ohne Google · Alpha Cephei Inc., mit Kaldi und OpenFst", "Apache 2.0", "https://github.com/alphacep/vosk-api/blob/master/COPYING")}
${zeile("OpenBLAS", "Rechenteil der Spracheingabe", "BSD 3-Clause", "https://github.com/OpenMathLib/OpenBLAS/blob/develop/LICENSE")}
${zeile("JNA", "Verbindung zur Spracheingabe", "Apache 2.0", "https://github.com/java-native-access/jna/blob/master/LICENSE")}
${zeile("PaddleOCR", "Termine vom Foto: Texterkennung auf dem Handy · PaddlePaddle-Autoren", "Apache 2.0", "https://github.com/PaddlePaddle/PaddleOCR/blob/main/LICENSE")}
${zeile("ONNX Runtime", "Rechenteil der Texterkennung · Microsoft", "MIT", "https://github.com/microsoft/onnxruntime/blob/main/LICENSE")}
</ul>

<h2>In App und Web-Oberfläche</h2>
<ul>
${zeile("Phosphor Icons", "Symbole", "MIT", "https://github.com/phosphor-icons/core/blob/main/LICENSE")}
${zeile("Nunito", "Schrift", "SIL Open Font License 1.1", "/web/nunito-ofl.txt")}
${zeile("Fredoka", "Schrift im Design Bunt", "SIL Open Font License 1.1", "/web/fredoka-ofl.txt")}
${zeile("Inter", "Schrift im Design Klar", "SIL Open Font License 1.1", "/web/inter-ofl.txt")}
${zeile("Pacifico", "Schrift auf den Grußkarten", "SIL Open Font License 1.1", "https://github.com/googlefonts/Pacifico/blob/main/OFL.txt")}
${zeile("QR Code Generator", "QR-Code in der Web-Oberfläche · Kazuhiko Arase", "MIT", "https://github.com/kazuhikoarase/qrcode-generator/blob/master/LICENSE")}
</ul>

<h2>Server</h2>
<ul>
${zeile("PocketBase", "Datenbank und Schnittstelle", "MIT", "https://github.com/pocketbase/pocketbase/blob/master/LICENSE.md")}
</ul>

<h2>Daten</h2>
<ul>
${zeile("Schulferien", "OpenHolidays API (openholidaysapi.org)", "ODbL 1.0", "https://opendatacommons.org/licenses/odbl/1-0/")}
${zeile("Orte und Ortsteile für den Müllkalender", "© <a href=\"https://www.openstreetmap.org/copyright\" rel=\"noopener\">OpenStreetMap-Mitwirkende</a>, über OpenPLZ API", "ODbL 1.0", "https://opendatacommons.org/licenses/odbl/1-0/")}
${zeile("Rezeptvorschläge im Essensplan", "<a href=\"https://de.wikibooks.org/wiki/Kochbuch\" rel=\"noopener\">Wikibooks-Kochbuch</a> · Wikibooks-Mitwirkende, nur Name und Zutaten, vereinfacht", "CC BY-SA 4.0", "https://creativecommons.org/licenses/by-sa/4.0/deed.de")}
${zeile("Abfallbetriebe", "Waste Collection Schedule · Steffen Zimmermann", "MIT", "https://github.com/mampfes/hacs_waste_collection_schedule/blob/master/LICENSE")}
</ul>
<p>Die daraus erzeugten Verzeichnisse stehen ebenfalls unter der ODbL 1.0 (die Rezeptliste unter CC BY-SA 4.0) und sind hier frei abrufbar: <a href="/daten/ferien.json">Schulferien</a>, <a href="/daten/abfall-orte.json">Orte für den Müllkalender</a>, <a href="/daten/rezepte.json">Rezeptliste</a>. Feiertage berechnet die App selbst. Abholtermine für den Müllkalender holt das Handy direkt beim Abfallbetrieb der Gemeinde.</p>
</div>
<footer>FamilienZeit · <a href="/datenschutz">Datenschutz</a> · <a href="/impressum">Impressum</a></footer>
</main></body></html>`
}
