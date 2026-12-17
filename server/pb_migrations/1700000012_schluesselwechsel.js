/// <reference path="../pb_data/types.d.ts" />
// Schlüsselwechsel: families.wechsel = jemand hat die verschlüsselte Familie verlassen, das nächste Handy erzeugt
// einen neuen Familienschlüssel (pb_hooks/tresor.pb.js). Nur der Server setzt das Feld.

migrate((app) => {
  const families = app.findCollectionByNameOrId("families")
  if (!families.fields.getByName("wechsel")) families.fields.add(new BoolField({ name: "wechsel" }))
  families.updateRule = '@request.auth.id != "" && owner = @request.auth.id && (@request.body.owner:isset = false || @request.body.owner = owner) && @request.body.schluessel:isset = false && @request.body.wechsel:isset = false'
  app.save(families)
}, (app) => {
  const families = app.findCollectionByNameOrId("families")
  families.fields.removeByName("wechsel")
  families.updateRule = '@request.auth.id != "" && owner = @request.auth.id && (@request.body.owner:isset = false || @request.body.owner = owner) && @request.body.schluessel:isset = false'
  app.save(families)
})
