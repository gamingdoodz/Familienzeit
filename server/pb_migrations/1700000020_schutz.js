/// <reference path="../pb_data/types.d.ts" />
// Schutz vor Überlastung (mit pb_hooks/schutz.pb.js). Alle Grenzen gelten pro Internet-Anschluss, darum so großzügig,
// dass eine große Familie mit vielen Handys im selben WLAN sie nie erreicht.
// Reihenfolge zählt: bei Pfaden mit "/" am Ende gewinnt der erste passende Eintrag, "/" (alles Übrige) steht zuletzt.
const VORNE = [
  { label: "users:create", maxRequests: 100, duration: 600, audience: "" }, // neue Konten; im Mobilfunk teilen sich viele Handys einen Anschluss
  { label: "/api/familienzeit/einladung/", maxRequests: 60, duration: 60, audience: "" },
  { label: "/api/familienzeit/beitreten", maxRequests: 30, duration: 60, audience: "" },
  { label: "/api/familienzeit/bildschirm/start", maxRequests: 30, duration: 600, audience: "" },
  { label: "/api/familienzeit/bildschirm/koppeln", maxRequests: 30, duration: 60, audience: "" },
  { label: "/abo/", maxRequests: 120, duration: 60, audience: "" },
  { label: "/e/", maxRequests: 60, duration: 60, audience: "" },
]
const HINTEN = [{ label: "/", maxRequests: 900, duration: 60, audience: "" }]
const MB = 1024 * 1024

migrate((app) => {
  const s = app.settings()
  const neu = VORNE.concat(HINTEN).map((r) => r.label)
  const bisher = []
  for (const r of s.rateLimits.rules) {
    if (neu.indexOf(r.label) < 0) bisher.push({ label: r.label, maxRequests: r.maxRequests, duration: r.duration, audience: r.audience })
  }
  s.rateLimits.enabled = true
  s.rateLimits.rules = VORNE.concat(bisher, HINTEN)
  s.batch.maxBodySize = 3 * MB
  s.superuserIPs = ["127.0.0.1", "::1"] // Verwalter nur auf dem Server selbst
  s.logs.maxDays = 0 // kein Anfragen-Protokoll in der Datenbank
  app.save(s)
}, (app) => {
  const s = app.settings()
  const neu = VORNE.concat(HINTEN).map((r) => r.label)
  const bleiben = []
  for (const r of s.rateLimits.rules) {
    if (neu.indexOf(r.label) < 0) bleiben.push({ label: r.label, maxRequests: r.maxRequests, duration: r.duration, audience: r.audience })
  }
  s.rateLimits.rules = bleiben
  s.batch.maxBodySize = 0
  s.superuserIPs = []
  s.logs.maxDays = 3
  app.save(s)
})
