// Notfall-Kopie: holt den Sicherungsschlüssel verschlossen bei GitHub ab und prüft Schlüssel und Sicherung.
// Alles bleibt im Browser. Der Workflow „Schlüssel abholen“ verschließt den Schlüssel für einen Code, den nur dieser
// Browser wieder öffnen kann. Beides, Schlüssel und Sicherung, liegt als CMS vor (openssl cms, AES-256-CBC, RSA-OAEP).
"use strict"
// SHA-256 des öffentlichen Teils (server/aussensicherung/empfaenger.pem), der Test vergleicht beide
const ECHT = "34d62b28ff9c9dc0f0ea97b1a5c8a71d574fe1e4d7d85e7d68bbb0fffb1b3fdc"
const $ = (id) => document.getElementById(id)
const OAEP = { name: "RSA-OAEP", hash: "SHA-1" } // so verschlüsselt openssl mit rsa_padding_mode:oaep

class Hinweis extends Error {}
function melde(id, text, gut) { $(id).textContent = text; $(id).className = "meldung " + (gut ? "gut" : "schlecht") }
async function versuche(id, tun) {
  try { await tun() } catch (e) { melde(id, e instanceof Hinweis ? e.message : "Das hat nicht geklappt. Ist es die richtige Datei?") }
}
const b64 = (bytes) => { let s = ""; for (const b of bytes) s += String.fromCharCode(b); return btoa(s) }
const vonB64 = (s) => Uint8Array.from(atob(s.replace(/\s/g, "")), (c) => c.charCodeAt(0))

// ---------- Schlüsselpaar für die Abholung: nicht auslesbar, überlebt das Wechseln zu GitHub ----------
function lager(tun) {
  return new Promise((gut, schlecht) => {
    const auf = indexedDB.open("notfall", 1)
    auf.onupgradeneeded = () => auf.result.createObjectStore("s")
    auf.onerror = () => schlecht(auf.error)
    auf.onsuccess = () => {
      const t = auf.result.transaction("s", "readwrite"), anfrage = tun(t.objectStore("s"))
      t.oncomplete = () => { auf.result.close(); gut(anfrage.result) }
      t.onerror = () => schlecht(t.error)
    }
  })
}
async function paar() {
  const da = await lager((s) => s.get("paar"))
  if (da) return da
  const neu = await crypto.subtle.generateKey({ ...OAEP, modulusLength: 3072, publicExponent: new Uint8Array([1, 0, 1]) }, false, ["encrypt", "decrypt"])
  await lager((s) => s.put(neu, "paar"))
  return neu
}

// ---------- Dateien ----------
// Artefakte kommen als ZIP: den Eintrag mit der passenden Endung herausholen
function zipListe(d) {
  const v = new DataView(d.buffer, d.byteOffset, d.length)
  let e = d.length - 22
  while (e >= 0 && v.getUint32(e, true) !== 0x06054b50) e--
  if (e < 0) throw new Hinweis("Die Datei ist nicht vollständig. Bitte noch einmal herunterladen.")
  const liste = []
  for (let n = v.getUint16(e + 10, true), p = v.getUint32(e + 16, true); n > 0; n--) {
    const name = v.getUint16(p + 28, true)
    liste.push({
      name: new TextDecoder().decode(d.subarray(p + 46, p + 46 + name)), art: v.getUint16(p + 10, true),
      laenge: v.getUint32(p + 20, true), start: v.getUint32(p + 42, true),
    })
    p += 46 + name + v.getUint16(p + 30, true) + v.getUint16(p + 32, true)
  }
  return liste
}
async function zipInhalt(d, x) {
  const v = new DataView(d.buffer, d.byteOffset, d.length)
  const p = x.start + 30 + v.getUint16(x.start + 26, true) + v.getUint16(x.start + 28, true)
  const roh = d.subarray(p, p + x.laenge)
  if (x.art === 0) return roh
  return new Uint8Array(await new Response(new Blob([roh]).stream().pipeThrough(new DecompressionStream("deflate-raw"))).arrayBuffer())
}
const istZip = (d) => d[0] === 0x50 && d[1] === 0x4b
async function datei(id, endung, fehlt) {
  const f = $(id).files[0]
  if (!f) throw new Hinweis(fehlt)
  const d = new Uint8Array(await f.arrayBuffer())
  if (!istZip(d)) return d
  const x = zipListe(d).find((x) => x.name.endsWith(endung))
  if (!x) throw new Hinweis("In dieser Datei ist nicht das Richtige. Hast du die passende heruntergeladen?")
  return zipInhalt(d, x)
}
function sichern(teile, name) {
  const a = document.createElement("a")
  a.href = URL.createObjectURL(new Blob(teile, { type: "application/octet-stream" }))
  a.download = name
  a.click()
  setTimeout(() => URL.revokeObjectURL(a.href), 60000)
}

// ---------- CMS (EnvelopedData mit einem Empfänger) ----------
function der(d, p = 0, ende = d.length) {
  const teile = []
  while (p < ende) {
    const art = d[p++]
    let n = d[p++]
    if (n === 0x80) throw new Error("Länge offen")
    if (n > 0x80) { let k = n & 0x7f; n = 0; while (k--) n = n * 256 + d[p++] }
    if (p + n > ende) throw new Hinweis("Die Datei ist nicht vollständig. Bitte noch einmal herunterladen.")
    teile.push({ art, d: d.subarray(p, p + n) })
    p += n
  }
  return teile
}
async function oeffne(cms, privat, falsch) {
  const huelle = der(der(der(cms)[0].d)[1].d)[0]
  const teile = der(huelle.d)
  const empfaenger = der(teile.find((t) => t.art === 0x31).d)[0]
  const geheim = der(empfaenger.d).at(-1).d
  const [, verfahren, inhalt] = der(teile.find((t) => t.art === 0x30).d)
  const iv = der(verfahren.d)[1].d
  let daten = inhalt.d
  if (inhalt.art === 0xa0) daten = new Uint8Array(await new Blob(der(daten).map((t) => t.d)).arrayBuffer())
  let roh
  try { roh = await crypto.subtle.decrypt({ name: "RSA-OAEP" }, privat, geheim) } catch (_) { throw new Hinweis(falsch) }
  const aes = await crypto.subtle.importKey("raw", roh, "AES-CBC", false, ["decrypt"])
  return new Uint8Array(await crypto.subtle.decrypt({ name: "AES-CBC", iv }, aes, daten))
}

// Liest den Sicherungsschlüssel und prüft, ob es der echte ist
async function lies(text) {
  const m = /-----BEGIN PRIVATE KEY-----([A-Za-z0-9+/=\s]+)-----END PRIVATE KEY-----/.exec(text)
  if (!m) throw new Hinweis("Das ist nicht der Schlüssel.")
  const k = await crypto.subtle.importKey("pkcs8", vonB64(m[1]), OAEP, true, ["decrypt"])
  const { kty, n, e } = await crypto.subtle.exportKey("jwk", k)
  const offen = await crypto.subtle.importKey("jwk", { kty, n, e }, OAEP, true, ["encrypt"])
  const summe = new Uint8Array(await crypto.subtle.digest("SHA-256", await crypto.subtle.exportKey("spki", offen)))
  if ([...summe].map((b) => b.toString(16).padStart(2, "0")).join("") !== ECHT) throw new Hinweis("Das ist ein anderer Schlüssel. Er passt nicht zu den Sicherungen.")
  return { k, pem: m[0] }
}

// ---------- 1. Schlüssel abholen ----------
let pem = ""
$("kopieren").onclick = () => versuche("kopiert", async () => {
  const code = b64(new Uint8Array(await crypto.subtle.exportKey("spki", (await paar()).publicKey)))
  $("code").value = code
  try {
    await navigator.clipboard.writeText(code)
    melde("kopiert", "Kopiert. Der Code ist nicht geheim.", true)
  } catch (_) {
    $("code").hidden = false
    $("code").select()
    melde("kopiert", "Bitte den Code markieren und kopieren. Er ist nicht geheim.", true)
  }
})
$("verschlossen").onchange = () => versuche("abgeholt", async () => {
  $("speichern").hidden = true
  const d = await datei("verschlossen", ".p7m", "Bitte zuerst die Datei auswählen.")
  const da = await lager((s) => s.get("paar"))
  const neu = "Diese Datei gehört zu einem anderen Code. Bitte noch einmal „Code kopieren“ und den Workflow neu starten."
  if (!da) throw new Hinweis(neu)
  pem = (await lies(new TextDecoder().decode(await oeffne(d, da.privateKey, neu)))).pem
  $("speichern").hidden = false
  melde("abgeholt", "Es ist der richtige Schlüssel. Speichere ihn jetzt.", true)
})
$("speichern").onclick = () => versuche("abgeholt", async () => {
  const text = "FamilienZeit: Schlüssel für die Sicherungen. Geheim halten, niemandem schicken.\n" +
    "Damit lassen sich die Sicherungen öffnen, auch ohne GitHub. Wie das geht, steht in der LIESMICH.txt neben der Sicherung.\n\n" + pem + "\n"
  sichern([text], "familienzeit-schluessel.txt")
  melde("abgeholt", "Gespeichert unter Downloads als „familienzeit-schluessel.txt“. Prüfe die Datei gleich unten.", true)
})

// ---------- 2. Kopie prüfen ----------
let offen = null
$("pruefen").onclick = () => versuche("geprueft", async () => {
  offen = null
  $("offen").hidden = true
  melde("geprueft", "Wird geprüft …", true)
  const { k } = await lies(new TextDecoder().decode(await datei("schluessel", ".txt", "Bitte den Schlüssel auswählen.")))
  const d = await datei("sicherung", ".p7m", "Bitte die Sicherung auswählen.")
  const zip = await oeffne(d, k, "Der Schlüssel öffnet diese Sicherung nicht.")
  const db = zipListe(zip).find((x) => x.name === "data.db")
  if (!db || !new TextDecoder().decode((await zipInhalt(zip, db)).subarray(0, 15)).startsWith("SQLite format 3")) throw new Hinweis("In der Sicherung fehlt die Datenbank.")
  offen = zip
  $("offen").hidden = false
  await lager((s) => s.delete("paar")) // die Abholung ist fertig, der Code wird nicht mehr gebraucht
  melde("geprueft", "Alles passt: Der Schlüssel öffnet die Sicherung, und sie ist vollständig.", true)
})
$("offen").onclick = () => sichern([offen], "familienzeit-sicherung-geoeffnet.zip")
