/// <reference path="../pb_data/types.d.ts" />
// Anonyme Abstimmungen (siehe pb_hooks/umfrage.pb.js): Stimmen liegen ohne Konto in umfrage_antworten, auch die der Familie.
// - anonym: gilt ab dem Anlegen und lässt sich nicht mehr ändern.
// - gestimmt: Konten, die schon abgestimmt haben, damit niemand doppelt abstimmt. Immer sortiert, damit die Reihenfolge
//   nicht verrät, wer welche Stimme abgegeben hat.

migrate((app) => {
  const c = app.findCollectionByNameOrId("umfragen")
  c.fields.add(new BoolField({ name: "anonym" }))
  c.fields.add(new TextField({ name: "gestimmt", max: 4000 }))
  app.save(c)
}, (app) => {
  const c = app.findCollectionByNameOrId("umfragen")
  c.fields.removeByName("anonym")
  c.fields.removeByName("gestimmt")
  app.save(c)
})
