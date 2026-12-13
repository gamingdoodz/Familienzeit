/// <reference path="../pb_data/types.d.ts" />
// Abgleich: Die Standard-Bremse erlaubt nur 20 neue Einträge in 5 Sekunden, auch innerhalb eines Stapels.
// War ein Handy länger offline (oder kommt später ein Import), scheiterte so jeder Stapel mit mehr als 20 neuen
// Terminen. Für angemeldete Geräte gilt deshalb eine großzügigere Grenze; neue Konten (Gäste) bleiben gebremst.
const NEU = [
  { label: "*:create", maxRequests: 20, duration: 5, audience: "@guest" },
  { label: "*:create", maxRequests: 400, duration: 10, audience: "@auth" },
]

migrate((app) => {
  const s = app.settings()
  const regeln = []
  for (const r of s.rateLimits.rules) if (r.label !== "*:create") regeln.push(r)
  for (const r of NEU) regeln.push(r)
  s.rateLimits.rules = regeln
  app.save(s)
}, (app) => {
  const s = app.settings()
  const regeln = []
  for (const r of s.rateLimits.rules) if (r.label !== "*:create") regeln.push(r)
  regeln.push({ label: "*:create", maxRequests: 20, duration: 5, audience: "" })
  s.rateLimits.rules = regeln
  app.save(s)
})
