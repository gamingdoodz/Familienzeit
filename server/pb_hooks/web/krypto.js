// Ende-zu-Ende-Verschlüsselung im Browser (WebCrypto), gleiche Rechnung wie Verschluesselung.kt in der App:
// - Felder: "fz1:" + Base64(Nonce 12 Byte + AES-256-GCM-Geheimtext), Zusatzdaten = "sammlung/id/feld".
// - Familienschlüssel kommt eingepackt vom Handy: "öffentlicher Einmal-Schlüssel.Geheimtext",
//   ECDH P-256 → HKDF-SHA256 (Salz 32 Nullen, "FamilienZeit-Einpacken") → AES-GCM mit Zusatzdaten "familie/konto".
// - Der private Schlüssel dieses Browsers ist nicht auslesbar (bleibt in IndexedDB), die Familienschlüssel auch nicht.
"use strict"
;(function () {
  const PRAEFIX = "fz1:"
  const t = new TextEncoder()
  const d = new TextDecoder()
  const sub = crypto.subtle

  const b64 = (buf) => {
    const b = new Uint8Array(buf)
    let s = ""
    for (let i = 0; i < b.length; i += 0x8000) s += String.fromCharCode.apply(null, b.subarray(i, i + 0x8000))
    return btoa(s).replace(/=+$/, "")
  }
  const ausB64 = (s) => {
    s = String(s).replace(/-/g, "+").replace(/_/g, "/")
    while (s.length % 4) s += "="
    const bin = atob(s)
    const b = new Uint8Array(bin.length)
    for (let i = 0; i < bin.length; i++) b[i] = bin.charCodeAt(i)
    return b
  }
  const hex = (buf) => Array.from(new Uint8Array(buf), (x) => x.toString(16).padStart(2, "0")).join("")
  const sha256 = async (bytes) => new Uint8Array(await sub.digest("SHA-256", bytes))
  const verbinden = (a, b) => { const c = new Uint8Array(a.length + b.length); c.set(a); c.set(b, a.length); return c }

  // ---------- kleiner Speicher (IndexedDB) für Schlüssel ----------
  let dbVersprechen = null
  function db() {
    if (!dbVersprechen) dbVersprechen = new Promise((ok, fehler) => {
      const r = indexedDB.open("familienzeit", 1)
      r.onupgradeneeded = () => r.result.createObjectStore("schluessel")
      r.onsuccess = () => ok(r.result)
      r.onerror = () => fehler(r.error)
    })
    return dbVersprechen
  }
  async function ablage(art, schluessel, wert) {
    const x = (await db()).transaction("schluessel", art === "lesen" ? "readonly" : "readwrite").objectStore("schluessel")
    const r = art === "lesen" ? x.get(schluessel) : art === "weg" ? x.delete(schluessel) : x.put(wert, schluessel)
    return new Promise((ok, fehler) => { r.onsuccess = () => ok(r.result); r.onerror = () => fehler(r.error) })
  }

  // ---------- Schlüsselpaar dieses Browsers ----------
  async function schluesselpaar() {
    let p = await ablage("lesen", "paar")
    if (!p) {
      const neu = await sub.generateKey({ name: "ECDH", namedCurve: "P-256" }, false, ["deriveBits"])
      const pub = b64(await sub.exportKey("spki", neu.publicKey))
      p = { privat: neu.privateKey, pub }
      await ablage("schreiben", "paar", p)
    }
    return p
  }

  /** Fingerabdruck wie Verschluesselung.fingerabdruck: SHA-256 über den Base64-Text, 16 Hex-Zeichen. */
  async function fingerabdruck(pub) { return hex(await sha256(t.encode(pub))).slice(0, 16) }

  async function schluesselId(roh) {
    return hex(await sha256(verbinden(t.encode("FamilienZeit-Schluessel-Id"), roh))).slice(0, 16)
  }

  async function hkdf(geheim, info) {
    const basis = await sub.importKey("raw", geheim, "HKDF", false, ["deriveKey"])
    return sub.deriveKey({ name: "HKDF", hash: "SHA-256", salt: new Uint8Array(32), info: t.encode(info) }, basis, { name: "AES-GCM", length: 256 }, false, ["decrypt"])
  }

  async function gcmAuf(k, aad, daten) {
    return new Uint8Array(await sub.decrypt({ name: "AES-GCM", iv: daten.subarray(0, 12), additionalData: t.encode(aad), tagLength: 128 }, k, daten.subarray(12)))
  }
  async function gcm(k, aad, klar) {
    const iv = crypto.getRandomValues(new Uint8Array(12))
    const c = new Uint8Array(await sub.encrypt({ name: "AES-GCM", iv, additionalData: t.encode(aad), tagLength: 128 }, k, klar))
    return verbinden(iv, c)
  }

  /** Eingepackten Familienschlüssel öffnen → {id, k} oder null. */
  async function auspacken(inhalt, aad) {
    try {
      const [pubText, geheim] = String(inhalt).split(".")
      const { privat } = await schluesselpaar()
      const einmal = await sub.importKey("spki", ausB64(pubText), { name: "ECDH", namedCurve: "P-256" }, false, [])
      const bits = new Uint8Array(await sub.deriveBits({ name: "ECDH", public: einmal }, privat, 256))
      const hk = await hkdf(bits, "FamilienZeit-Einpacken")
      const roh = await gcmAuf(hk, aad, ausB64(geheim))
      if (roh.length !== 32) return null
      const id = await schluesselId(roh)
      const k = await sub.importKey("raw", roh, "AES-GCM", false, ["encrypt", "decrypt"])
      roh.fill(0)
      return { id, k }
    } catch (_) {
      return null
    }
  }

  // ---------- Familienschlüssel merken (bis zu 4, der neueste zuerst; ältere zum Lesen nach einem Wechsel) ----------
  async function familienSchluessel(familie) { return (await ablage("lesen", "fam_" + familie)) || [] }
  async function merken(familie, eintrag) {
    const alle = (await familienSchluessel(familie)).filter((e) => e.id !== eintrag.id)
    alle.unshift(eintrag)
    await ablage("schreiben", "fam_" + familie, alle.slice(0, 4))
  }

  async function vergessen() {
    try {
      const x = (await db()).transaction("schluessel", "readwrite").objectStore("schluessel")
      x.clear()
    } catch (_) {}
  }

  const istVerschluesselt = (w) => typeof w === "string" && w.startsWith(PRAEFIX)

  /** Text öffnen: probiert alle Schlüssel. Lesbares kommt unverändert zurück, Unlesbares als null. */
  async function oeffnen(schluessel, aad, wert) {
    if (!istVerschluesselt(wert)) return wert
    const daten = ausB64(wert.slice(PRAEFIX.length))
    for (const s of schluessel) {
      try { return d.decode(await gcmAuf(s.k, aad, daten)) } catch (_) {}
    }
    return null
  }

  async function verschliessen(k, aad, text) {
    if (!text) return ""
    return PRAEFIX + b64(await gcm(k, aad, t.encode(text)))
  }

  /** Foto öffnen: Kopf "FZ1\0" + Nonce + Geheimtext. Unverschlüsselte Dateien kommen unverändert zurück. */
  async function dateiOeffnen(schluessel, aad, bytes) {
    const b = new Uint8Array(bytes)
    if (!(b.length > 16 && b[0] === 70 && b[1] === 90 && b[2] === 49 && b[3] === 0)) return b
    for (const s of schluessel) {
      try { return await gcmAuf(s.k, aad, b.subarray(4)) } catch (_) {}
    }
    return null
  }

  window.FZKrypto = { schluesselpaar, fingerabdruck, auspacken, familienSchluessel, merken, vergessen, oeffnen, verschliessen, dateiOeffnen, istVerschluesselt, b64 }
})()
