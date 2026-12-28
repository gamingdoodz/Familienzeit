/// <reference path="../pb_data/types.d.ts" />
// Alte Termine aufräumen: wie lange die Familie vergangene Termine behält.
// - families.behalten: Jahre, 0 = alles behalten. Setzt nur /api/familienzeit/behalten (Erwachsene), nie die App direkt.
// - events.raeumen: "auto" = die App hat ihn wegen dieser Einstellung in den Papierkorb gelegt, "nie" = bewusst behalten
//   (zurückgeholt oder nachträglich eingetragen), leer = normal.
// Welche Termine alt sind, entscheiden die Handys: Die Zeiten sind verschlüsselt, der Server kennt sie nicht.

const SPERRE = " && @request.body.behalten:isset = false"

migrate((app) => {
  const families = app.findCollectionByNameOrId("families")
  if (!families.fields.getByName("behalten")) families.fields.add(new NumberField({ name: "behalten", onlyInt: true, min: 0, max: 50 }))
  for (const regel of ["createRule", "updateRule"]) if (families[regel].indexOf("behalten:isset") < 0) families[regel] += SPERRE
  app.save(families)

  const events = app.findCollectionByNameOrId("events")
  if (!events.fields.getByName("raeumen")) events.fields.add(new SelectField({ name: "raeumen", maxSelect: 1, values: ["auto", "nie"] }))
  app.save(events)
}, (app) => {
  const families = app.findCollectionByNameOrId("families")
  for (const regel of ["createRule", "updateRule"]) families[regel] = families[regel].replace(SPERRE, "")
  families.fields.removeByName("behalten")
  app.save(families)
  const events = app.findCollectionByNameOrId("events")
  events.fields.removeByName("raeumen")
  app.save(events)
})
