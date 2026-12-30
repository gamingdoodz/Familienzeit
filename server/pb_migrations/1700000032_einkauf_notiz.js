/// <reference path="../pb_data/types.d.ts" />
// Einkaufsliste: freie Notiz an einer Sache („die blaue Packung“). Liegt verschlüsselt (siehe lib.js GEHEIM_TEXT), darum lang genug.

migrate((app) => {
  const c = app.findCollectionByNameOrId("shopping")
  if (!c.fields.getByName("note")) c.fields.add(new TextField({ name: "note", max: 2000 }))
  app.save(c)
}, (app) => {
  const c = app.findCollectionByNameOrId("shopping")
  c.fields.removeByName("note")
  app.save(c)
})
