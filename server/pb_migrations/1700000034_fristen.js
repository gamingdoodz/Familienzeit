/// <reference path="../pb_data/types.d.ts" />
// Fristen an wichtigen Infos (TÜV, Ausweis, Verträge): infos.frist = „Tag|Tage vorher|Monate bis zur nächsten“,
// von der App verschlüsselt wie der Titel. Erinnern tun die Handys selbst, der Server kennt keine Frist.

migrate((app) => {
  const infos = app.findCollectionByNameOrId("infos")
  if (!infos.fields.getByName("frist")) infos.fields.add(new TextField({ name: "frist", max: 400 }))
  app.save(infos)
}, (app) => {
  const infos = app.findCollectionByNameOrId("infos")
  infos.fields.removeByName("frist")
  app.save(infos)
})
