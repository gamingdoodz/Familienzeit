/// <reference path="../pb_data/types.d.ts" />
// Sofort-Hinweise ohne Firebase: Handys melden eine UnifiedPush-Adresse (z. B. von der App ntfy). Trägt jemand
// einen Termin ein oder ändert ihn, schickt der Server an die anderen nur ein leeres Wecksignal ("1"), ohne Inhalt.
// Das Handy gleicht dann ab und zeigt den Hinweis selbst (alles bleibt Ende-zu-Ende-verschlüsselt).
// - wecker: eine Adresse je Konto, nur der Server liest und schreibt (pb_hooks/wecker.pb.js).

migrate((app) => {
  let w = null
  try { w = app.findCollectionByNameOrId("wecker") } catch (_) {}
  if (w) return
  const users = app.findCollectionByNameOrId("users")
  w = new Collection({
    type: "base",
    name: "wecker",
    listRule: null, viewRule: null, createRule: null, updateRule: null, deleteRule: null,
    fields: [
      { name: "user", type: "relation", collectionId: users.id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "endpoint", type: "text", required: true, max: 1000 },
      { name: "created", type: "autodate", onCreate: true, onUpdate: false },
      { name: "updated", type: "autodate", onCreate: true, onUpdate: true },
    ],
    indexes: ["CREATE UNIQUE INDEX idx_wecker_user ON wecker (user)"],
  })
  app.save(w)
}, (app) => {
  try { app.delete(app.findCollectionByNameOrId("wecker")) } catch (_) {}
})
