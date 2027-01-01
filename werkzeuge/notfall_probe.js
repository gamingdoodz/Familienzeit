// Browser-Teil von notfall_probe.sh: bedient /web/notfall.html wie ein Mensch am Handy
const { chromium, devices } = require("playwright")
const { execFileSync } = require("child_process")
const { createHash, createPublicKey } = require("crypto")
const fs = require("fs"), http = require("http"), path = require("path")
const [, , hier, t] = process.argv
const web = path.join(hier, "server/pb_hooks/web")
const spki = createPublicKey(fs.readFileSync(`${t}/s.pem`)).export({ type: "spki", format: "der" })
const probe = createHash("sha256").update(spki).digest("hex")
const TYP = { ".html": "text/html; charset=utf-8", ".js": "text/javascript", ".css": "text/css", ".svg": "image/svg+xml", ".ttf": "font/ttf" }
// Gleiche Regeln wie der Server (bildschirm.pb.js), nur der erwartete Schlüssel ist der Wegwerf-Schlüssel
const csp = /Content-Security-Policy", "(default-src 'self'[^"]+)"/.exec(fs.readFileSync(path.join(hier, "server/pb_hooks/bildschirm.pb.js"), "utf8"))[1]
const server = http.createServer((q, r) => {
  const d = path.join(web, path.basename(q.url))
  if (!fs.existsSync(d)) { r.writeHead(404); return r.end() }
  let inhalt = fs.readFileSync(d)
  if (d.endsWith("notfall.js")) inhalt = String(inhalt).replace(/const ECHT = "[0-9a-f]{64}"/, `const ECHT = "${probe}"`)
  r.writeHead(200, { "Content-Type": TYP[path.extname(d)] || "text/plain", "Content-Security-Policy": csp })
  r.end(inhalt)
})
const verschliesse = (code, schluessel, empfaenger, aus) => execFileSync("bash", [path.join(hier, "werkzeuge/schluessel_verschliessen.sh"), empfaenger, aus],
  { env: { ...process.env, CODE: code, SCHLUESSEL: fs.readFileSync(schluessel, "utf8") }, stdio: ["ignore", "pipe", "pipe"] }).toString()
const zippe = (ziel, ...dateien) => execFileSync("python3", ["-c", "import sys,zipfile,os\nz=zipfile.ZipFile(sys.argv[1],'w')\nfor f in sys.argv[2:]: z.write(f,os.path.basename(f))", ziel, ...dateien])

;(async () => {
  await new Promise((g) => server.listen(0, "127.0.0.1", g))
  const url = `http://127.0.0.1:${server.address().port}/web/notfall.html`
  const browser = await chromium.launch()
  const handy = await browser.newContext({ ...devices["Galaxy S9+"], permissions: ["clipboard-read", "clipboard-write"] })
  let s = await handy.newPage()
  const fehler = []
  const horche = (x) => { x.on("pageerror", (e) => fehler.push(e.message)); x.on("console", (m) => m.type() === "error" && fehler.push(m.text())) }
  horche(s)
  const sieht = (id, text) => s.waitForFunction(([i, x]) => document.getElementById(i).textContent.includes(x), [id, text], { timeout: 20000 })
    .catch(async () => { throw new Error(`Erwartet „${text}“, da steht: ${await s.textContent("#" + id)}`) })
  const lade = async (knopf, ziel) => { const [d] = await Promise.all([s.waitForEvent("download"), s.click(knopf)]); await d.saveAs(ziel); return d.suggestedFilename() }

  await s.goto(url)
  await s.click("#kopieren"); await sieht("kopiert", "Kopiert")
  const code = await s.evaluate(() => navigator.clipboard.readText())
  const protokoll = verschliesse(code, `${t}/s.pem`, `${t}/s-e.pem`, `${t}/schluessel.p7m`)
  const pem = fs.readFileSync(`${t}/s.pem`, "utf8")
  if (pem.split("\n").slice(1, -2).some((z) => protokoll.includes(z) || fs.readFileSync(`${t}/schluessel.p7m`, "latin1").includes(z))) throw new Error("Schlüssel lesbar")
  zippe(`${t}/schluessel-verschlossen.zip`, `${t}/schluessel.p7m`)
  // Android hat die Seite inzwischen geschlossen: neu öffnen, der Code gilt weiter
  await s.close(); s = await handy.newPage(); horche(s); await s.goto(url)
  await s.setInputFiles("#verschlossen", `${t}/schluessel-verschlossen.zip`); await sieht("abgeholt", "richtige Schlüssel")
  const name = await lade("#speichern", `${t}/familienzeit-schluessel.txt`)
  if (name !== "familienzeit-schluessel.txt") throw new Error(name)

  fs.writeFileSync(`${t}/code.zip`, "nur zur Probe")
  zippe(`${t}/sicherung-heute.zip`, `${t}/code.zip`, `${t}/sicherung.p7m`)
  await s.setInputFiles("#schluessel", `${t}/falsch.pem`); await s.setInputFiles("#sicherung", `${t}/sicherung-heute.zip`)
  await s.click("#pruefen"); await sieht("geprueft", "anderer Schlüssel")
  await s.setInputFiles("#schluessel", `${t}/familienzeit-schluessel.txt`)
  fs.writeFileSync(`${t}/halb.p7m`, fs.readFileSync(`${t}/sicherung.p7m`).subarray(0, 100000))
  await s.setInputFiles("#sicherung", `${t}/halb.p7m`); await s.click("#pruefen"); await sieht("geprueft", "nicht vollständig")
  await s.setInputFiles("#sicherung", `${t}/sicherung-heute.zip`); await s.click("#pruefen"); await sieht("geprueft", "Alles passt")
  if (process.env.BILD) await s.screenshot({ path: process.env.BILD, fullPage: true })
  await lade("#offen", `${t}/geoeffnet.zip`)

  // Ein fremder Browser kann mit der öffentlichen Datei nichts anfangen
  s = await (await browser.newContext()).newPage(); await s.goto(url); await s.click("#kopieren"); await sieht("kopiert", "opi")
  await s.setInputFiles("#verschlossen", `${t}/schluessel-verschlossen.zip`); await sieht("abgeholt", "anderen Code")

  // Falscher Schlüssel oder kaputter Code: nichts herausgeben
  for (const [c, k, e] of [[code, "falsch.pem", "s-e.pem"], [code.slice(0, 300), "s.pem", "s-e.pem"], [code.slice(0, 520), "s.pem", "s-e.pem"]]) {
    let ging = true
    try { verschliesse(c, `${t}/${k}`, `${t}/${e}`, `${t}/nichts.p7m`) } catch (_) { ging = false }
    if (ging || fs.existsSync(`${t}/nichts.p7m`)) throw new Error("hätte scheitern müssen")
  }
  if (fehler.length) throw new Error(fehler.join("\n"))
  await browser.close(); server.close()
})().catch((e) => { console.error(e); process.exit(1) })
