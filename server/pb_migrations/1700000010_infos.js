/// <reference path="../pb_data/types.d.ts" />
// Wichtige Infos der Familie: Kinderarzt, Kita, Schule, Notfallnummern, WLAN, Notizen.
// Sehen darf die ganze Familie, ändern nur Erwachsene. created_by setzt der Server.

const IN_FAMILIE = '@request.auth.id != "" && @request.auth.family != "" && family = @request.auth.family'
const DARF_SCHREIBEN = IN_FAMILIE + ' && @request.auth.role != "kind"'
const OHNE_WECHSEL = ' && (@request.body.family:isset = false || @request.body.family = family)'

migrate((app) => {
  try { app.findCollectionByNameOrId("infos"); return } catch (_) {}
  const families = app.findCollectionByNameOrId("families")
  const users = app.findCollectionByNameOrId("users")
  const infos = new Collection({
    type: "base",
    name: "infos",
    listRule: IN_FAMILIE,
    viewRule: IN_FAMILIE,
    createRule: DARF_SCHREIBEN,
    updateRule: DARF_SCHREIBEN + OHNE_WECHSEL,
    deleteRule: DARF_SCHREIBEN,
    fields: [
      { name: "family", type: "relation", collectionId: families.id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "title", type: "text", required: true, min: 1, max: 120 },
      { name: "phone", type: "text", max: 40 },
      { name: "note", type: "text", max: 2000 },
      { name: "symbol", type: "text", max: 16 },
      { name: "pinned", type: "bool" },
      { name: "created_by", type: "relation", collectionId: users.id, maxSelect: 1, cascadeDelete: false },
      { name: "created", type: "autodate", onCreate: true, onUpdate: false },
      { name: "updated", type: "autodate", onCreate: true, onUpdate: true },
    ],
    indexes: ["CREATE INDEX idx_infos_family_updated ON infos (family, updated)"],
  })
  app.save(infos)
}, (app) => {
  try { app.delete(app.findCollectionByNameOrId("infos")) } catch (_) {}
})
