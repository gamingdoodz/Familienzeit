// Hilfsfunktionen für die Hooks (wird mit require geladen, ist selbst kein Hook).

const CODE_ZEICHEN = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // ohne 0/O und 1/I, gut vorzulesen

// Android App Links: Paketname und SHA-256 des Signierzertifikats (Upload-Schlüssel, Release „test“).
// Kommt die App über Play App Signing in den Store, den Fingerabdruck aus der Play Console ergänzen.
const PAKET = "de.gamingdoodz.familienzeit"
const FINGERABDRUECKE = [
  "51:CD:51:32:D1:50:FD:1B:14:CB:5B:ED:98:9C:82:9C:E5:CE:07:20:15:68:F0:92:7B:A3:16:66:8D:43:40:5D",
]
// Wo es die App gibt (später der Play Store)
const HERUNTERLADEN = "https://familienzeit-app.duckdns.org/laden/FamilienZeit.apk"

// Kontakt für Impressum, Datenschutzerklärung und Store (eine Stelle zum Ändern). Der Name kommt aus anbieter() unten.
const KONTAKT = "hitradar.app@gmail.com"
// Ladungsfähige Anschrift fürs Impressum (§ 18 MStV), mehrzeilig mit \n. Leer = Zeile wird weggelassen.
// Gleicher Wert in app/…/ui/einstellungen/Impressum.kt (ANSCHRIFT).
const ANSCHRIFT = ""

// Gemeinsames Aussehen der Webseiten (Einladung, Konto löschen): hell und dunkel, ohne fremde Dateien
const STIL = `:root{--hg:#F5FAF8;--karte:#FFFFFF;--text:#171D1B;--leise:#3F4946;--prim:#1F6B5E;--aufprim:#fff;--cont:#A6F2E0;--kasten:#E3EAE7;--rand:#BEC9C5;--akzent:#8A5A2B;--akzentc:#FFDCC0;
--a:#F28B66;--b:#5DA9E9;--c:#F5C04A;--d:#9C7FE0}
@media (prefers-color-scheme:dark){:root{--hg:#0F1513;--karte:#1B2220;--text:#DEE4E1;--leise:#BEC9C5;--prim:#8AD5C4;--aufprim:#003730;--cont:#005046;--kasten:#2A3230;--rand:#3F4946;--akzent:#F2BC8A;--akzentc:#6B3F14}}
*{box-sizing:border-box}html,body{margin:0;min-height:100%}
body{font-family:system-ui,-apple-system,"Segoe UI",Roboto,sans-serif;background:var(--hg);color:var(--text);display:flex;justify-content:center;align-items:flex-start;padding:24px 18px 40px;min-height:100vh;overflow-x:hidden}
.hof{position:fixed;inset:-20vh -20vw auto;height:70vh;background:radial-gradient(closest-side,color-mix(in srgb,var(--prim) 22%,transparent),transparent);pointer-events:none}
.bild{position:relative;height:150px;width:100%;max-width:420px;margin:8px auto 0}
.bild i{position:absolute;border-radius:50%;animation:schweben 3.2s ease-in-out infinite alternate}
.bild i:nth-child(1){width:74px;height:74px;left:calc(50% - 98px);top:34px;background:var(--a)}
.bild i:nth-child(2){width:86px;height:86px;left:calc(50% - 6px);top:22px;background:var(--b);animation-delay:-1.6s}
.bild i:nth-child(3){width:52px;height:52px;left:calc(50% - 46px);top:88px;background:var(--c);animation-delay:-.8s}
.bild i:nth-child(4){width:42px;height:42px;left:calc(50% + 60px);top:94px;background:var(--d);animation-delay:-2.4s}
.bild b{position:absolute;left:calc(50% - 22px);top:74px;width:40px;height:40px;border-radius:50%;background:var(--hg);display:grid;place-items:center;color:var(--a);font-size:20px}
@keyframes schweben{from{transform:translateY(-6px)}to{transform:translateY(6px)}}
main{position:relative;width:100%;max-width:440px;text-align:center}
.karte{background:var(--karte);border-radius:32px;padding:28px 22px 24px;box-shadow:0 1px 2px rgba(0,0,0,.06),0 12px 40px rgba(31,107,94,.12);animation:rein .6s cubic-bezier(.2,.8,.2,1) both}
@keyframes rein{from{opacity:0;transform:translateY(16px) scale(.98)}}
.von{margin:0 0 6px;color:var(--prim);font-weight:600;font-size:17px}
h1{margin:0 0 12px;font-size:32px;line-height:1.15;letter-spacing:-.5px;overflow-wrap:anywhere}
.info{margin:0 0 26px;color:var(--leise);font-size:16px;display:flex;gap:10px;justify-content:center;align-items:center;flex-wrap:wrap}
.pille{background:var(--akzentc);color:var(--text);border-radius:99px;padding:4px 12px;font-size:14px;font-weight:600}
.text{color:var(--leise);font-size:17px;line-height:1.5;margin:0}
.knopf{display:block;background:var(--prim);color:var(--aufprim);text-decoration:none;font-weight:600;font-size:18px;padding:19px;border-radius:99px;transition:transform .15s}
.knopf:active{transform:scale(.97)}
.code-box{margin-top:22px;background:var(--hg);border-radius:24px;padding:18px 14px 8px}
.klein{margin:0 0 14px;color:var(--leise);font-size:14px}
.code{display:flex;gap:6px;justify-content:center}
.k{flex:1;max-width:42px;height:54px;border-radius:14px;background:var(--kasten);display:grid;place-items:center;font:600 24px ui-monospace,"Roboto Mono",monospace;animation:kipp .5s cubic-bezier(.2,.8,.2,1) both;animation-delay:calc(.25s + var(--i)*45ms)}
@keyframes kipp{from{opacity:0;transform:translateY(10px) rotateX(60deg)}}
.luecke{width:6px}
.leise{margin-top:10px;background:none;border:0;color:var(--prim);font:600 15px inherit;font-family:inherit;padding:10px 14px;border-radius:99px;cursor:pointer}
.leise:active{background:color-mix(in srgb,var(--prim) 12%,transparent)}
.frist{margin:20px 0 0;color:var(--akzent);font-weight:600;font-size:15px}
.laden{margin:14px 0 0;color:var(--leise);font-size:14px}.laden a{color:var(--prim);font-weight:600}
footer{margin-top:22px;color:var(--leise);font-size:13px;opacity:.8}
@media (prefers-reduced-motion:reduce){*{animation:none!important}}
`

const ROLLEN = { erwachsener: "Erwachsener", kind: "Kind" }

function esc(t) {
  return String(t == null ? "" : t).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c])
}

// Personenfarben wie in der App (PersonFarben, helle Fassung), in dieser Reihenfolge vergeben
const FARBEN = ["#D32F2F", "#E65100", "#B28704", "#2E7D32", "#00838F", "#1565C0", "#6A1B9A", "#C2185B", "#6D4C41", "#546E7A"]

// Weitere Familien auf einem Handy: deren Konten sind aus dem Passwort des Hauptkontos abgeleitet
// (gleiche Rechnung wie Ableitung.kt in der App): HMAC-SHA256 über "familie-<nr>", je Byte ein Code-Zeichen.
const WEITERE_PLAETZE = 4
function weitererZugang(passwort, nr) {
  const hex = $security.hs256("familie-" + nr, passwort)
  let text = ""
  for (let i = 0; i < 24; i++) text += CODE_ZEICHEN[parseInt(hex.substr(i * 2, 2), 16) % CODE_ZEICHEN.length]
  return { kennung: text.slice(0, 8), passwort: text.slice(8) }
}

// Konten der weiteren Familien zum Hauptpasswort (nur die, die es gibt und deren Passwort stimmt).
function weitereKonten(app, passwort) {
  const liste = []
  for (let nr = 1; nr <= WEITERE_PLAETZE; nr++) {
    const z = weitererZugang(passwort, nr)
    let u = null
    try { u = app.findAuthRecordByEmail("users", z.kennung.toLowerCase() + "@geraet.invalid") } catch (_) {}
    if (u && u.validatePassword(z.passwort)) liste.push(u)
  }
  return liste
}

// Passwort fürs Anmelden: aus dem Passwort im Wiederherstellungscode abgeleitet (gleiche Rechnung wie
// Verschluesselung.anmeldePasswort in der App), damit der Server den Code selbst nicht sieht.
// Ältere Konten melden sich noch mit dem Code-Passwort an, bis die App umgestellt hat.
function anmeldePasswort(passwort) {
  const hex = $security.hs256("anmelden", passwort)
  let text = ""
  for (let i = 0; i < 16; i++) text += CODE_ZEICHEN[parseInt(hex.substr(i * 2, 2), 16) % CODE_ZEICHEN.length]
  return text
}

function passwortStimmt(u, codePasswort) {
  return !!u && (u.validatePassword(anmeldePasswort(codePasswort)) || u.validatePassword(codePasswort))
}

// Ende-zu-Ende-Verschlüsselung: diese Felder dürfen in verschlüsselten Familien nur verschlüsselt ("fz1:…") kommen,
// die gebündelten (Zeiten, Geburtstag) nur leer (sie stehen verschlüsselt in "geheim"). Gleiche Liste in Geheimfelder.kt.
const GEHEIM_TEXT = {
  events: ["title", "location", "note", "geteilt"],
  templates: ["title", "location", "note", "symbol"],
  persons: ["name", "symbol"],
  shopping: ["title", "amount", "category", "note"],
  tasks: ["title"],
  meals: ["title", "ingredients"],
  infos: ["title", "phone", "note", "symbol", "frist"],
  notes: ["title"],
}
const GEHEIM_BUENDEL = {
  events: ["start_at", "end_at", "all_day", "repeat", "repeat_until", "skip_dates", "reminders", "time_zone", "countdown"],
  persons: ["birthday"],
}

// Stufe 2 (Migration 1700000019): auch das kommt verschlüsselt, sobald alle in der Familie eine App haben, die das kann.
// Bündel bei Terminen in "geheim2", sonst in "geheim". Gleiche Liste in Geheimfelder.kt und web/daten.js.
const GEHEIM2 = {
  events: ["persons", "brings", "picks_up"],
  templates: ["start_time", "duration_min", "all_day", "persons", "brings", "picks_up", "repeat", "reminders"],
  tasks: ["persons", "due", "repeat", "mode"],
  task_log: ["person", "day"],
  meals: ["day", "slot"],
  shopping: [],
  infos: [],
  notes: ["bis"],
}
const buendel2 = (coll) => (coll === "events" ? "geheim2" : "geheim")
const STUNDE = 3600 * 1000

// Merkt am Konto, was seine App kann (kann: 2 = Stufe 2, Abgleich mit v=3; 3 = Abo-Links ohne lesbare Kopie, v=4; 0 = ältere
// App) oder dass eine ältere da war (höchstens alle 6 Stunden gespeichert).
function appMerken(app, auth, kann) {
  try {
    const alt = Date.parse(auth.getString("alt_zuletzt").replace(" ", "T"))
    if (kann ? auth.getInt("kann") >= kann : Date.now() - alt < 6 * STUNDE) return
    const u = app.findRecordById("users", auth.id)
    if (kann) u.set("kann", Math.max(u.getInt("kann"), kann))
    else u.set("alt_zuletzt", new DateTime())
    app.save(u)
  } catch (err) {
    console.log("App merken:", err)
  }
}

// Stufe 2 beginnt, wenn alle Mitglieder die neue App haben und zwei Tage lang keine ältere mehr da war (zweites Handy).
// Bildschirme halten sie nur auf, solange wirklich noch eine alte Seite offen ist.
function stufePruefen(app, famRec, mitglieder) {
  if (famRec.getInt("stufe") >= 2) return 2
  const bereit = mitglieder.every((m) => {
    const alt = Date.parse(m.getString("alt_zuletzt").replace(" ", "T"))
    if (Date.now() - alt < 48 * STUNDE) return false
    return m.getBool("bildschirm") || m.getInt("kann") >= 2
  })
  if (!bereit) return 1
  famRec.set("stufe", 2)
  app.save(famRec)
  return 2
}

// Stufe 2 beim Speichern: Kommt das Bündel verschlüsselt, vergisst der Server, wer eingetragen und geändert hat.
// Schickt eine ältere App etwas lesbar, geht nichts verloren: "offen" merkt sich die Felder bis zum nächsten Verschlüsseln.
function stufe2Speichern(e, neu) {
  const r = e.record
  const coll = r.collection().name
  if (!GEHEIM2[coll]) return
  let f = null
  try { f = e.app.findRecordById("families", r.getString("family")) } catch (_) {}
  if (!f || f.getInt("stufe") < 2) return
  const body = e.requestInfo().body || {}
  if ("offen" in body && body[buendel2(coll)]) {
    r.set("offen", "")
    // Kinder nehmen nur eigene Haken zurück: dafür muss der Server bei ihnen wissen, von wem der Haken ist
    let kind = false
    if (coll === "task_log") try { kind = e.app.findRecordById("users", r.getString("created_by")).getString("role") === "kind" } catch (_) {}
    if (r.collection().fields.getByName("created_by") && !kind) r.set("created_by", "")
  } else {
    const da = neu ? [] : r.original().getString("offen").split(",").filter((x) => x)
    for (const k of GEHEIM2[coll]) if (k in body && da.indexOf(k) < 0) da.push(k)
    r.set("offen", da.join(","))
  }
  if (coll === "events") {
    if (body.geaendert) r.set("updated_by", "")
    else r.set("geaendert", "")
  }
}

// Werte aus dem Anfrage-Körper können Go-Objekte sein (z. B. Datum), darum auch über JSON prüfen.
function istLeer(w) {
  if (w === undefined || w === null || w === "" || w === false || (Array.isArray(w) && w.length === 0)) return true
  let j = ""
  try { j = JSON.stringify(w) } catch (_) {}
  return j === '""' || j === "null" || j === "[]" || j === "false" || j === "{}"
}

// true = Familie ist verschlüsselt (und alles Geschützte kam verschlüsselt), wirft 423 bei Lesbarem.
function geheimPruefen(e) {
  const coll = e.record.collection().name
  const fam = e.record.getString("family")
  let f = null
  try { f = e.app.findRecordById("families", fam) } catch (_) {}
  if (!f || !f.getString("schluessel")) return false
  const body = e.requestInfo().body || {}
  for (const k of GEHEIM_TEXT[coll] || []) {
    if (!(k in body)) continue
    const w = body[k]
    if (w !== null && w !== "" && String(w).indexOf("fz1:") !== 0) throw new ApiError(423, "Diese Familie ist verschlüsselt.")
  }
  for (const k of GEHEIM_BUENDEL[coll] || []) {
    if (k in body && !istLeer(body[k])) throw new ApiError(423, "Diese Familie ist verschlüsselt.")
  }
  return true
}


// Termin nur neu verschlüsselt (Umstellung bestehender Termine)? Dann ist es keine Änderung, über die die Familie
// einen Hinweis bekommen soll (siehe familie.pb.js: „wer zuletzt geändert hat“ bleibt, umgestellt = true).
function nurUmstellung(e) {
  const body = e.requestInfo().body || {}
  const keys = Object.keys(body)
  const erlaubt = GEHEIM_TEXT.events.concat(GEHEIM_BUENDEL.events, GEHEIM2.events, ["geheim", "geheim2", "geaendert", "offen", "umgestellt"])
  if (!keys.length || !keys.every((k) => erlaubt.indexOf(k) >= 0)) return false
  if (body.umgestellt === true) return true // die App sagt es selbst (Stufe 2, Schlüsselwechsel)
  if (String(e.record.original().getString("title")).indexOf("fz1:") === 0) return false
  return String(e.record.getString("title")).indexOf("fz1:") === 0
}

// Nur aufgeräumt (alter Termin in den Papierkorb oder wieder zurück, siehe families.behalten)? Auch das meldet kein Handy.
function nurAufgeraeumt(e) {
  const keys = Object.keys(e.requestInfo().body || {})
  return keys.indexOf("raeumen") >= 0 && keys.every((k) => ["raeumen", "deleted_at", "geaendert"].indexOf(k) >= 0)
}

// Lage der Verschlüsselung für den Abgleich: Kennung, mein öffentlicher Schlüssel, meine eingepackten Schlüssel,
// wer noch einen braucht, ob alle Mitglieder die neue App haben, meine Abo-Links: abos = noch nicht umgestellt
// (Person und Stand der lesbaren Kopie), abosNeu = Kopie nur mit dem Link zu öffnen (ohne abgelaufene).
function tresorLage(app, auth, fam) {
  const famRec = app.findRecordById("families", fam)
  const id = famRec.getString("schluessel")
  const mitglieder = app.findRecordsByFilter("users", "family = {:f}", "", 0, 0, { f: fam })
  const lage = { id, wechsel: !!id && famRec.getBool("wechsel"), pub: auth.getString("pub"), alle: mitglieder.every((m) => !!m.getString("pub")), meine: [], fehlen: [], abos: [], abosNeu: [] }
  if (!id) return lage
  lage.stufe = stufePruefen(app, famRec, mitglieder)
  for (const r of app.findRecordsByFilter("schluessel", "family = {:f} && user = {:u}", "", 0, 0, { f: fam, u: auth.id })) {
    lage.meine.push({ art: r.getString("art"), fuer: r.getString("fuer"), inhalt: r.getString("inhalt") })
  }
  for (const m of mitglieder) {
    const pub = m.getString("pub")
    if (!pub) continue
    const fuer = $security.sha256(pub).slice(0, 16)
    let da = null
    try { da = app.findFirstRecordByFilter("schluessel", "user = {:u} && art = 'geraet' && fuer = {:p}", { u: m.id, p: fuer }) } catch (_) {}
    if (!da) lage.fehlen.push({ user: m.id, pub })
  }
  for (const a of app.findRecordsByFilter("abos", "user = {:u} && family = {:f}", "", 20, 0, { u: auth.id, f: fam })) {
    if (a.getString("token")) { lage.abos.push({ person: a.getString("person"), stand: a.getString("kopie_stand") }); continue }
    const bis = Date.parse(a.getString("bis").replace(" ", "T"))
    if (bis <= Date.now()) continue
    lage.abosNeu.push({ id: a.id, person: a.getString("person"), stand: a.getString("kopie_stand"), link: a.getString("link") })
  }
  return lage
}

// „Wer sieht das?“ (Migration 1700000014): beim Speichern eines Termins aufräumen. sicht_von setzt nur der Server.
// Bildschirme legen keine privaten Termine an, vor sich selbst verbirgt niemand etwas.
function sichtSetzen(app, e, neu) {
  const r = e.record
  if (!r.collection().fields.getByName("sicht")) return
  const vorher = neu ? null : r.original()
  let sicht = r.getString("sicht")
  if (sicht && (!e.auth || e.auth.getBool("bildschirm"))) sicht = ""
  const mitFeld = !!r.collection().fields.getByName("sicht_mit")
  if (sicht === "mit" && !mitFeld) sicht = "ich" // älterer Server-Stand: lieber zu eng als zu weit
  if (sicht === "mit" && !r.getStringSlice("sicht_mit").filter((id) => id).length) sicht = "ich"
  if (sicht === "ich" || sicht === "mit") {
    // Wer es eingestellt hat, sieht es immer; bleibt beim Bearbeiten durch andere Berechtigte erhalten
    const war = vorher ? vorher.getString("sicht") : ""
    if (!vorher || (war !== "ich" && war !== "mit") || !vorher.getString("sicht_von")) r.set("sicht_von", e.auth.id)
    else r.set("sicht_von", vorher.getString("sicht_von"))
    r.set("sicht_ohne", [])
    if (sicht === "ich" && mitFeld) r.set("sicht_mit", [])
  } else if (sicht === "ohne") {
    let ich = ""
    try { ich = app.findFirstRecordByFilter("persons", "family = {:f} && user = {:u}", { f: r.getString("family"), u: e.auth.id }).id } catch (_) {}
    const ohne = r.getStringSlice("sicht_ohne").filter((id) => id && id !== ich)
    r.set("sicht_ohne", ohne)
    r.set("sicht_von", "")
    if (!ohne.length) sicht = ""
  }
  if (sicht === "ohne" && mitFeld) r.set("sicht_mit", [])
  if (!sicht) {
    r.set("sicht_von", "")
    r.set("sicht_ohne", [])
    if (mitFeld) r.set("sicht_mit", [])
  }
  r.set("sicht", sicht)
}

// Darf dieses Konto den Termin sehen? [ohneKonten]: Person → Konto (persons.user) der Familie, nur bei Bedarf geladen.
function sichtbarFuer(rec, auth, kontoVon) {
  const sicht = rec.getString("sicht")
  if (!sicht) return true
  if (auth.getBool("bildschirm")) return false
  if (sicht === "ich") return rec.getString("sicht_von") === auth.id
  if (sicht === "ohne") return rec.getStringSlice("sicht_ohne").every((p) => kontoVon(p) !== auth.id)
  if (sicht === "mit") return rec.getString("sicht_von") === auth.id || rec.getStringSlice("sicht_mit").some((p) => kontoVon(p) === auth.id)
  return false
}

// Jemand hat eine verschlüsselte Familie verlassen (entfernt, selbst gegangen, Konto gelöscht): das nächste Handy der
// Familie erzeugt einen neuen Familienschlüssel (tresor/wechsel), damit der alte Schlüssel für Neues nichts mehr taugt.
function wechselVormerken(app, fam) {
  if (!fam) return
  try {
    const f = app.findRecordById("families", fam)
    if (!f.getString("schluessel") || f.getBool("wechsel")) return
    f.set("wechsel", true)
    app.save(f)
  } catch (_) {}
}

// ---------- Sperren (Migration 1700000023) ----------
// Sperre dieses Kontos in dieser Familie oder null.
function sperreVon(app, fam, uid) {
  try { return app.findFirstRecordByFilter("sperren", "family = {:f} && user = {:u}", { f: fam, u: uid }) } catch (_) { return null }
}

// Darf dieses Konto nicht (wieder) beitreten? Zählt auch die anderen Konten desselben Handys: Für eine weitere Familie
// legt die App ein eigenes Konto an, sonst käme ein Gesperrter damit über eine neue Einladung zurück.
function istGesperrt(app, fam, uid) {
  const konten = [uid]
  for (const g of app.findRecordsByFilter("geraete", "konto = {:u}", "", 0, 0, { u: uid })) {
    for (const h of app.findRecordsByFilter("geraete", "geraet = {:g}", "", 0, 0, { g: g.getString("geraet") })) {
      for (const k of [h.getString("konto"), h.getString("haupt")]) if (k && konten.indexOf(k) < 0) konten.push(k)
    }
  }
  return konten.some((k) => !!sperreVon(app, fam, k))
}

// Mitglied sperren: raus aus der Familie, mit allen Bildschirmen, die es verbunden hat. Eingepackte Schlüssel weg und
// neuer Familienschlüssel wie beim Entfernen (tresor.pb.js), Abo-Links ruhen (abo.pb.js).
function sperren(app, u) {
  const fam = u.getString("family")
  const alle = [u].concat(app.findRecordsByFilter("users", "family = {:f} && bildschirm = true && gekoppelt_von = {:u}", "", 0, 0, { f: fam, u: u.id }))
  app.runInTransaction((tx) => {
    for (const k of alle) {
      let person = ""
      try { person = tx.findFirstRecordByFilter("persons", "family = {:f} && user = {:u}", { f: fam, u: k.id }).id } catch (_) {}
      const s = sperreVon(tx, fam, k.id) || new Record(tx.findCollectionByNameOrId("sperren"))
      s.set("family", fam)
      s.set("user", k.id)
      s.set("role", k.getString("role"))
      s.set("person", person)
      s.set("wegen", k.id === u.id ? "" : u.id)
      tx.save(s)
      k.set("family", "")
      k.set("role", "")
      tx.save(k)
    }
  })
}

// Sperre aufheben: zurück in die Familie mit alter Rolle und Person, auch die Bildschirme. false = das Konto ist
// inzwischen in einer anderen Familie, dann fällt nur die Sperre weg (zurück geht es mit einer neuen Einladung).
function entsperren(app, sperre) {
  const fam = sperre.getString("family")
  const uid = sperre.getString("user")
  let zurueck = false
  app.runInTransaction((tx) => {
    for (const s of tx.findRecordsByFilter("sperren", "family = {:f} && (user = {:u} || wegen = {:u})", "", 0, 0, { f: fam, u: uid })) {
      const k = tx.findRecordById("users", s.getString("user"))
      if (!k.getString("family")) {
        // Erst die Person verknüpfen, sonst entstünde beim Zurückkommen eine zweite
        try {
          const p = tx.findRecordById("persons", s.getString("person"))
          if (p.getString("family") === fam && !p.getString("user")) {
            p.set("user", k.id)
            tx.save(p)
          }
        } catch (_) {}
        k.set("family", fam)
        k.set("role", s.getString("role"))
        tx.save(k)
        if (k.id === uid) zurueck = true
      } else {
        for (const a of tx.findRecordsByFilter("abos", "user = {:u} && family = {:f}", "", 0, 0, { u: k.id, f: fam })) tx.delete(a)
      }
      tx.delete(s)
    }
  })
  return zurueck
}

// ---------- Beitritt bestätigen ----------
// Muss der Ersteller zustimmen? Ja, außer er hat es abgeschaltet oder seine App kann das noch nicht (dann hinge der Neue fest).
function beitrittBestaetigen(app, fam) {
  try {
    const f = app.findRecordById("families", fam)
    return !f.getBool("beitritt_frei") && app.findRecordById("users", f.getString("owner")).getInt("kann") >= 4
  } catch (_) {
    return false
  }
}

// Offene Anfrage dieses Kontos (höchstens eine) oder null
function beitrittVon(app, uid) {
  try { return app.findFirstRecordByFilter("beitritte", "user = {:u}", { u: uid }) } catch (_) { return null }
}

// Wer auf den Ersteller wartet, älteste zuerst
function beitritte(app, fam) {
  return app.findRecordsByFilter("beitritte", "family = {:f}", "created", 0, 0, { f: fam }).map((b) => ({
    user: b.getString("user"),
    name: app.findRecordById("users", b.getString("user")).getString("name"),
    role: b.getString("role"),
    seit: b.getString("created"),
  }))
}

module.exports = {
  beitrittBestaetigen,
  beitrittVon,
  beitritte,
  sperreVon,
  istGesperrt,
  sperren,
  entsperren,
  appMerken,
  stufe2Speichern,
  sichtSetzen,
  sichtbarFuer,
  CODE_ZEICHEN,
  wechselVormerken,
  weitererZugang,
  WEITERE_PLAETZE,
  weitereKonten,
  anmeldePasswort,
  passwortStimmt,
  GEHEIM_TEXT,
  GEHEIM_BUENDEL,
  istLeer,
  tresorLage,
  geheimPruefen,
  nurUmstellung,
  nurAufgeraeumt,
  STIL,
  esc,
  FARBEN,

  // Jedes Mitglied mit App hat eine Person im Kalender (mit erster freier Farbe). Gibt die Person zurück.
  personFuerMitglied(app, u) {
    const fam = u.getString("family")
    if (!fam) return null
    try {
      return app.findFirstRecordByFilter("persons", "family = {:f} && user = {:u}", { f: fam, u: u.id })
    } catch (_) {}
    const vorhanden = app.findRecordsByFilter("persons", "family = {:f}", "", 0, 0, { f: fam })
    const belegt = vorhanden.map((p) => p.getString("color").toUpperCase())
    const farbe = FARBEN.find((f) => belegt.indexOf(f) < 0) || FARBEN[vorhanden.length % FARBEN.length]
    const p = new Record(app.findCollectionByNameOrId("persons"))
    p.set("family", fam)
    p.set("name", (u.getString("name") || "Ich").slice(0, 40))
    p.set("color", farbe)
    p.set("user", u.id)
    p.set("sort", vorhanden.length)
    app.save(p)
    return p
  },

  PAKET,
  FINGERABDRUECKE,
  HERUNTERLADEN,
  KONTAKT,
  ANSCHRIFT,

  // Name für Impressum und Datenschutz. Steht nicht im öffentlichen Code: der Workflow „Lieferung“ bringt ihn hierher.
  anbieter(app) {
    try { return toString($os.readFile(`${app.dataDir()}/../anbieter.txt`)).trim() } catch (_) { return "" }
  },

  // Groß, nur erlaubte Zeichen (Strich und Leerzeichen fallen weg)
  sauberCode(code) {
    return String(code || "").toUpperCase().split("").filter((c) => CODE_ZEICHEN.indexOf(c) >= 0).join("").slice(0, 20)
  },

  // Offene Einladung als kleine Vorschau oder null (abgelaufen, benutzt, unbekannt)
  einladung(app, roh) {
    const code = this.sauberCode(roh)
    if (code.length !== 8) return null
    let inv = null
    try {
      inv = app.findFirstRecordByFilter("invites", "code = {:c} && used_at = '' && expires > {:j}", { c: code, j: this.zeit() })
    } catch (_) {}
    if (!inv) return null
    let fam = null, von = null
    try { fam = app.findRecordById("families", inv.getString("family")) } catch (_) {}
    if (!fam) return null
    try { von = app.findRecordById("users", inv.getString("created_by")) } catch (_) {}
    const mitglieder = app.countRecords("users", $dbx.exp("family = {:f} AND bildschirm = false", { f: fam.id }))
    return {
      code,
      familie: fam.getString("name"),
      von: von ? von.getString("name") : "",
      rolle: inv.getString("role"),
      mitglieder,
      bis: inv.getString("expires"),
      bestaetigen: beitrittBestaetigen(app, fam.id), // der Ersteller muss danach noch zustimmen
    }
  },

  // Schöne, schlanke Einladungsseite (hell und dunkel, ohne fremde Dateien)
  einladungsSeite(code, v, nonce) {
    const lesbar = code.slice(0, 4) + "-" + code.slice(4)
    const kaestchen = code.split("").map((c, i) => (i === 4 ? '<span class="luecke"></span>' : "") + `<span class="k" style="--i:${i}">${esc(c)}</span>`).join("")
    const app = `intent://e/${code}#Intent;scheme=familienzeit;package=${PAKET};S.browser_fallback_url=${encodeURIComponent(HERUNTERLADEN)};end`
    const titel = v ? `Einladung in ${v.familie}` : "Einladung nicht mehr gültig"
    const beschreibung = v
      ? `${v.von || "Jemand"} lädt dich in den Familienkalender ein. Gilt 48 Stunden und nur einmal.`
      : "Bitte um eine neue Einladung."
    const inhalt = v ? `
      <p class="von">${esc(v.von || "Jemand")} lädt dich ein</p>
      <h1>${esc(v.familie)}</h1>
      <p class="info"><span class="pille">als ${esc(ROLLEN[v.rolle] || "Mitglied")}</span>${v.mitglieder === 1 ? "1 Mitglied" : v.mitglieder + " Mitglieder"}</p>
      <a class="knopf" id="oeffnen" href="${esc(app)}">In FamilienZeit öffnen</a>
      <div class="code-box">
        <p class="klein">Oder in der App unter „Ich habe einen Einladungscode“ eingeben</p>
        <div class="code" aria-label="Code ${esc(lesbar)}">${kaestchen}</div>
        <button class="leise" id="kopieren" type="button">Code kopieren</button>
      </div>
      <p class="frist" id="frist" data-bis="${esc(v.bis)}">Gilt 48 Stunden und nur einmal</p>
      <p class="laden">Noch keine App? <a href="${esc(HERUNTERLADEN)}">FamilienZeit für Android laden</a></p>` : `
      <p class="von">Schade</p>
      <h1>Diese Einladung gilt nicht mehr</h1>
      <p class="text">Einladungen gelten 48 Stunden und nur einmal. Bitte frag nach einer neuen.</p>`
    return `<!doctype html>
<html lang="de"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<meta name="robots" content="noindex,nofollow">
<meta name="theme-color" content="#1F6B5E">
<meta property="og:title" content="${esc(titel)}">
<meta property="og:description" content="${esc(beschreibung)}">
<meta property="og:site_name" content="FamilienZeit">
<title>${esc(titel)} · FamilienZeit</title>
<style>
${STIL}</style></head>
<body><div class="hof"></div><main>
<div class="bild" aria-hidden="true"><i></i><i></i><i></i><i></i><b>&#10084;</b></div>
<div class="karte">${inhalt}
</div>
<footer>FamilienZeit · Der Familienkalender · <a href="/impressum">Impressum</a></footer>
</main>
<script nonce="${nonce}">
(function(){
var k=document.getElementById("kopieren");
if(k)k.onclick=function(){var t=${JSON.stringify(lesbar)};(navigator.clipboard?navigator.clipboard.writeText(t):Promise.reject()).then(function(){k.textContent="Kopiert ✓";setTimeout(function(){k.textContent="Code kopieren"},2000)},function(){k.textContent=t})};
var f=document.getElementById("frist");
if(f){var bis=Date.parse(f.dataset.bis.replace(" ","T"));var z=function(){var m=Math.floor((bis-Date.now())/60000);if(m<=0){f.textContent="Diese Einladung ist gerade abgelaufen";return}var s=Math.floor(m/60);f.textContent="Gilt noch "+(s>0?s+" Std. ":"")+(m%60)+" Min. · nur einmal"};z();setInterval(z,30000)}
if(!/Android/i.test(navigator.userAgent)){var o=document.getElementById("oeffnen");if(o){o.removeAttribute("href");o.textContent="Bitte auf dem Android-Handy öffnen";o.style.opacity=".6"}}
})();
</script>
</body></html>`
  },

  // ISO-Zeit in PocketBase-Form, z. B. "2026-12-13 19:00:00.000Z"
  zeit(msAbJetzt) {
    return new Date(Date.now() + (msAbJetzt || 0)).toISOString().replace("T", " ")
  },

  fehler(text, status) {
    return new ApiError(status || 400, text)
  },

  // Alle verknüpften Personen müssen zur selben Familie gehören (keine fremden IDs einschleusen)
  // Personen eines Termins/einer Vorlage müssen zur selben Familie gehören. Inzwischen gelöschte Personen
  // (z. B. von einem anderen Handy, während dieses offline war) fallen still weg, damit die übrige Änderung ankommt.
  pruefePersonen(app, record) {
    const fam = record.getString("family")
    for (const feld of ["persons", "brings", "picks_up", "sicht_ohne", "sicht_mit"]) {
      if (!record.collection().fields.getByName(feld)) continue
      const ids = record.getStringSlice(feld)
      const bleiben = []
      for (const id of ids) {
        let p
        try { p = app.findRecordById("persons", id) } catch (_) { p = null }
        if (!p) continue
        if (p.getString("family") !== fam) throw new BadRequestError("Person gehört nicht zu dieser Familie.")
        bleiben.push(id)
      }
      if (bleiben.length !== ids.length) record.set(feld, feld === "persons" || feld === "sicht_ohne" || feld === "sicht_mit" ? bleiben : (bleiben[0] || ""))
    }
  },

  // Lage der Serverabsprache (frei, sparsam oder pause) für die Gruppe "neu", 30 s zwischengespeichert
  lage(app) {
    const jetzt = Date.now()
    const alt = app.store().get("fz_lage")
    if (alt && jetzt - alt.t < 30000) return alt.wert
    let wert = "sparsam" // fehlt die Lage oder ist sie alt: sparsam (Regel der Absprache)
    try {
      const d = JSON.parse(toString($os.readFile("/run/serverabsprache/lage.json")))
      if (d && d.gueltigBis > jetzt) {
        const b = d.budget && (d.budget.familienzeit || d.budget.neu)
        if (b && b.level) wert = b.level
      }
    } catch (_) {}
    app.store().set("fz_lage", { t: jetzt, wert })
    return wert
  },
}
