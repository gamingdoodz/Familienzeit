/// <reference path="../pb_data/types.d.ts" />
// Pinnwand: kurze Zettel für die ganze Familie („Schlüssel liegt bei Oma“), die nach ein paar Tagen von selbst verschwinden.
// Sehen darf die ganze Familie, schreiben und abnehmen nur Erwachsene. created_by setzt der Server.
// bis = letzter Tag, an dem der Zettel hängt; ab Stufe 2 steht er verschlüsselt in "geheim". Abnehmen tun die Handys,
// der Server löscht nur, was liegen bleibt (familie.pb.js, nachts).

const IN_FAMILIE = '@request.auth.id != "" && @request.auth.family != "" && family = @request.auth.family'
const DARF_SCHREIBEN = IN_FAMILIE + ' && @request.auth.role != "kind"'
const OHNE_WECHSEL = ' && (@request.body.family:isset = false || @request.body.family = family)'

migrate((app) => {
  try { app.findCollectionByNameOrId("notes"); return } catch (_) {}
  const families = app.findCollectionByNameOrId("families")
  const users = app.findCollectionByNameOrId("users")
  app.save(new Collection({
    type: "base",
    name: "notes",
    listRule: IN_FAMILIE,
    viewRule: IN_FAMILIE,
    createRule: DARF_SCHREIBEN,
    updateRule: DARF_SCHREIBEN + OHNE_WECHSEL,
    deleteRule: DARF_SCHREIBEN,
    fields: [
      { name: "family", type: "relation", collectionId: families.id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "title", type: "text", required: true, min: 1, max: 3000 },
      { name: "bis", type: "text", max: 10, pattern: "^(\\d{4}-\\d{2}-\\d{2})?$" },
      { name: "geheim", type: "text", max: 10000 },
      { name: "offen", type: "text", max: 300 },
      { name: "created_by", type: "relation", collectionId: users.id, maxSelect: 1, cascadeDelete: false },
      { name: "created", type: "autodate", onCreate: true, onUpdate: false },
      { name: "updated", type: "autodate", onCreate: true, onUpdate: true },
    ],
    indexes: ["CREATE INDEX idx_notes_family_updated ON notes (family, updated)"],
  }))
}, (app) => {
  try { app.delete(app.findCollectionByNameOrId("notes")) } catch (_) {}
})
