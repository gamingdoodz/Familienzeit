// Impressum als Webseite (https://…/impressum), verlinkt aus App, Datenschutz und Play-Eintrag.
// Wird mit require geladen, ist selbst kein Hook. Anschrift und Kontakt stehen in lib.js, der Name kommt aus lib.anbieter().
// Für Suchmaschinen gesperrt, damit der Name dort nicht auftaucht.

module.exports = function impressumSeite(lib, anbieter) {
  const esc = lib.esc || ((s) => s)
  const mail = esc(lib.KONTAKT)
  const anschrift = (lib.ANSCHRIFT || "").trim()
  const name = esc(anbieter || "gamingdoodz")
  const zeilen = [name].concat(anschrift ? anschrift.split("\n").map(esc) : [])
  return `<!doctype html>
<html lang="de"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<meta name="robots" content="noindex,nofollow">
<meta name="theme-color" content="#1F6B5E">
<meta name="description" content="Impressum der App FamilienZeit.">
<title>Impressum · FamilienZeit</title>
<style>
${lib.STIL}
.karte{text-align:left}
h1{font-size:28px;text-align:center}
h2{font-size:19px;margin:26px 0 8px}
p{font-size:16px;line-height:1.55;color:var(--leise);margin:8px 0}
b{color:var(--text)}
a{color:var(--prim)}
</style></head>
<body><div class="hof"></div><main>
<div class="karte">
<h1>Impressum</h1>

<h2>Anbieter</h2>
<p><b>${zeilen.join("<br>")}</b></p>
<p>FamilienZeit ist ein privates, kostenloses Projekt ohne Werbung und ohne Einnahmen.</p>

<h2>Kontakt</h2>
<p>E-Mail: <a href="mailto:${mail}">${mail}</a></p>

<h2>Verantwortlich für den Inhalt</h2>
<p>${name}${anschrift ? ", Anschrift wie oben" : ""}</p>

<h2>Müll-Abholtermine</h2>
<p>Die Abholtermine holt die App direkt beim jeweiligen Abfallbetrieb oder Landkreis ab. Sie stammen von dort und werden unverändert übernommen. Angaben ohne Gewähr: Maßgeblich sind immer die Angaben des Abfallbetriebs.</p>

<h2>Streitschlichtung</h2>
<p>Wir sind nicht verpflichtet und nicht bereit, an einem Streitbeilegungsverfahren vor einer Verbraucherschlichtungsstelle teilzunehmen.</p>
</div>
<footer>FamilienZeit · <a href="/datenschutz">Datenschutz</a> · <a href="/lizenzen">Lizenzen und Quellen</a></footer>
</main></body></html>`
}
