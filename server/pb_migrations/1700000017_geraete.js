/// <reference path="../pb_data/types.d.ts" />
// Meine Geräte: Jedes Handy eines Kontos hat einen eigenen Zugang (geraete), damit man ein verlorenes Handy
// einzeln abmelden kann, ohne die anderen. Angemeldet wird nur über pb_hooks/geraete.pb.js.
// - geraete.konto: das Konto (users), geraete.haupt: Hauptkonto bei weiteren Familien desselben Handys,
//   geraete.geraet: Kennung des Handys (gleich für alle Familien auf einem Handy), geheim: SHA-256 des Zugangs.
// - users.code_stand: zählt hoch, wenn der Wiederherstellungscode erneuert wurde (andere Handys sehen: ihr Code ist alt).

migrate((app) => {
  const users = app.findCollectionByNameOrId("users")
  if (!users.fields.getByName("code_stand")) users.fields.add(new NumberField({ name: "code_stand", onlyInt: true, min: 0 }))
  users.updateRule = 'id = @request.auth.id && @request.body.family:isset = false && @request.body.role:isset = false && @request.body.bildschirm:isset = false && @request.body.gekoppelt_von:isset = false && @request.body.code_stand:isset = false'
  users.createRule = '@request.body.family:isset = false && @request.body.role:isset = false && @request.body.bildschirm:isset = false && @request.body.gekoppelt_von:isset = false && @request.body.code_stand:isset = false'
  app.save(users)

  let g = null
  try { g = app.findCollectionByNameOrId("geraete") } catch (_) {}
  if (!g) {
    g = new Collection({
      type: "base",
      name: "geraete",
      listRule: '@request.auth.id != "" && (konto = @request.auth.id || haupt = @request.auth.id)',
      viewRule: '@request.auth.id != "" && (konto = @request.auth.id || haupt = @request.auth.id)',
      createRule: null,
      updateRule: null,
      deleteRule: null,
      fields: [
        { name: "konto", type: "relation", collectionId: users.id, maxSelect: 1, required: true, cascadeDelete: true },
        { name: "haupt", type: "relation", collectionId: users.id, maxSelect: 1, cascadeDelete: false },
        { name: "geraet", type: "text", required: true, min: 16, max: 40 },
        { name: "name", type: "text", max: 60 },
        { name: "geheim", type: "text", required: true, min: 64, max: 64, hidden: true },
        { name: "zuletzt", type: "date" },
        { name: "created", type: "autodate", onCreate: true, onUpdate: false },
        { name: "updated", type: "autodate", onCreate: true, onUpdate: true },
      ],
      indexes: [
        "CREATE INDEX idx_geraete_konto ON geraete (konto)",
        "CREATE INDEX idx_geraete_geraet ON geraete (geraet)",
      ],
    })
    app.save(g)
  }

  // Anmelden mit Gerätezugang bremsen wie das normale Anmelden
  const s = app.settings()
  const regeln = []
  for (const r of s.rateLimits.rules) if (r.label !== "/api/familienzeit/geraet/anmelden" && r.label !== "/api/familienzeit/code-neu") regeln.push(r)
  regeln.push({ label: "/api/familienzeit/geraet/anmelden", maxRequests: 30, duration: 60, audience: "" })
  regeln.push({ label: "/api/familienzeit/code-neu", maxRequests: 5, duration: 60, audience: "" })
  s.rateLimits.rules = regeln
  app.save(s)
}, (app) => {
  try { app.delete(app.findCollectionByNameOrId("geraete")) } catch (_) {}
  const users = app.findCollectionByNameOrId("users")
  users.fields.removeByName("code_stand")
  users.updateRule = 'id = @request.auth.id && @request.body.family:isset = false && @request.body.role:isset = false && @request.body.bildschirm:isset = false && @request.body.gekoppelt_von:isset = false'
  users.createRule = '@request.body.family:isset = false && @request.body.role:isset = false && @request.body.bildschirm:isset = false && @request.body.gekoppelt_von:isset = false'
  app.save(users)
  const s = app.settings()
  s.rateLimits.rules = s.rateLimits.rules.filter((r) => r.label !== "/api/familienzeit/geraet/anmelden" && r.label !== "/api/familienzeit/code-neu")
  app.save(s)
})
