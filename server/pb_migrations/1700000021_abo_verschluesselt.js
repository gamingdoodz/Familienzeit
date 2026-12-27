/// <reference path="../pb_data/types.d.ts" />
// Abo-Links ohne lesbare Kopie (siehe pb_hooks/abo.pb.js): Der Server kennt das Geheimnis eines Links nicht mehr.
// - kennung: SHA-256 des Geheimnisses, daran findet der Server den Link beim Abruf.
// - inhalt: Kopie der Termine, vom Handy mit einem Schlüssel aus dem Geheimnis verschlossen. Zu öffnen nur mit dem Link.
// - link: Geheimnis und Name des Links für die eigenen Handys, verschlossen mit dem Familienschlüssel.
// - bis: Ablauf (leer = ohne Ende).
// token und kopie bleiben nur für Links, die noch keine neue App umgestellt hat (die Adresse bleibt beim Umstellen gleich).

const KENNUNG = "CREATE UNIQUE INDEX idx_abos_kennung ON abos (kennung) WHERE kennung != ''"
const TOKEN = "CREATE UNIQUE INDEX idx_abos_token ON abos (token) WHERE token != ''"

migrate((app) => {
  const abos = app.findCollectionByNameOrId("abos")
  const token = abos.fields.getByName("token")
  token.required = false
  token.min = 0
  const neu = [
    new TextField({ name: "kennung", max: 64, pattern: "^([0-9a-f]{64})?$" }),
    new TextField({ name: "link", max: 2000 }),
    new TextField({ name: "inhalt", max: 5000000 }),
    new DateField({ name: "bis" }),
  ]
  for (const f of neu) if (!abos.fields.getByName(f.name)) abos.fields.add(f)
  abos.indexes = abos.indexes.filter((i) => i.indexOf("idx_abos_token") < 0 && i.indexOf("idx_abos_kennung") < 0).concat([TOKEN, KENNUNG])
  app.save(abos)
}, (app) => {
  // Umgestellte Links haben kein lesbares Geheimnis mehr und gehen beim Zurückdrehen verloren
  for (const r of app.findRecordsByFilter("abos", "token = ''", "", 0, 0)) app.delete(r)
  const abos = app.findCollectionByNameOrId("abos")
  const token = abos.fields.getByName("token")
  token.required = true
  token.min = 32
  abos.indexes = abos.indexes.filter((i) => i.indexOf("idx_abos_token") < 0 && i.indexOf("idx_abos_kennung") < 0)
    .concat(["CREATE UNIQUE INDEX idx_abos_token ON abos (token)"])
  for (const f of ["kennung", "link", "inhalt", "bis"]) abos.fields.removeByName(f)
  app.save(abos)
})
