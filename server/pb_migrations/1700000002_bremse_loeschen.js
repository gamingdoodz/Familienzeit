/// <reference path="../pb_data/types.d.ts" />
// Bremse für das Löschen im Web: höchstens 10 Versuche pro Minute und Adresse.
migrate((app) => {
  const s = app.settings()
  const regeln = []
  for (const r of s.rateLimits.rules) if (r.label !== "/api/familienzeit/konto-loeschen") regeln.push(r)
  regeln.push({ label: "/api/familienzeit/konto-loeschen", maxRequests: 10, duration: 60, audience: "" })
  s.rateLimits.rules = regeln
  app.save(s)
}, (app) => {
  const s = app.settings()
  const regeln = []
  for (const r of s.rateLimits.rules) if (r.label !== "/api/familienzeit/konto-loeschen") regeln.push(r)
  s.rateLimits.rules = regeln
  app.save(s)
})
