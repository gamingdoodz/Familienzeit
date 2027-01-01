// Webseite „Konto und Daten löschen“ (Google Play verlangt sie neben dem Knopf in der App).
// Wird mit require geladen, ist selbst kein Hook. Ohne Anmeldung: man weist sich mit dem Wiederherstellungscode aus.

module.exports = function loeschSeite(lib, nonce) {
  return `<!doctype html>
<html lang="de"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<meta name="theme-color" content="#1F6B5E">
<meta name="description" content="So löschst du dein FamilienZeit-Konto und alle Daten, auch ohne die App.">
<title>Konto und Daten löschen · FamilienZeit</title>
<style>
${lib.STIL}
.karte{text-align:left}
h1{font-size:28px;text-align:center}
h2{font-size:19px;margin:26px 0 8px}
.text{font-size:16px}
ol,ul{margin:0;padding-left:22px;color:var(--leise);font-size:16px;line-height:1.55}
li{margin:4px 0}
b{color:var(--text)}
label{display:block;font-weight:600;margin:20px 0 8px}
input{width:100%;font:600 20px ui-monospace,"Roboto Mono",monospace;letter-spacing:1px;text-transform:uppercase;padding:16px;border-radius:18px;border:2px solid var(--rand);background:var(--hg);color:var(--text)}
input:focus{outline:none;border-color:var(--prim)}
button.knopf{width:100%;border:0;cursor:pointer;font-family:inherit;margin-top:14px}
button.knopf:disabled{opacity:.55;cursor:default}
.gefahr{--prim:#B3261E;--aufprim:#fff}
@media (prefers-color-scheme:dark){.gefahr{--prim:#F2B8B5;--aufprim:#601410}}
.meldung{margin:14px 0 0;padding:14px 16px;border-radius:18px;font-size:16px;line-height:1.45}
.meldung.fehler{background:color-mix(in srgb,#B3261E 14%,transparent)}
.meldung.info{background:var(--hg)}
.fertig{text-align:center;font-size:18px}
.leise{display:block;margin:6px auto 0}
[hidden]{display:none!important}
</style></head>
<body><div class="hof"></div><main>
<div class="karte">
<h1>Konto und Daten löschen</h1>
<p class="text">FamilienZeit braucht keine Anmeldung. Dein Konto gehört zu deinem Handy und lässt sich jederzeit löschen.</p>

<h2>In der App</h2>
<ol><li>FamilienZeit öffnen</li><li>Oben rechts auf die drei Striche, dann auf <b>Einstellungen</b></li><li><b>Konto und Geräte</b> antippen</li><li><b>Konto und Daten löschen</b> wählen und bestätigen</li></ol>

<h2>Hier im Browser</h2>
<p class="text">Du brauchst deinen Wiederherstellungscode (24 Zeichen). Er steht in der App unter <b>Einstellungen → Konto und Geräte → Code ansehen</b>.</p>
<noscript><p class="meldung fehler">Bitte JavaScript einschalten, um hier zu löschen.</p></noscript>
<form id="form" autocomplete="off">
  <label for="code">Wiederherstellungscode</label>
  <input id="code" name="code" inputmode="text" autocapitalize="characters" spellcheck="false" placeholder="ABCD-EFGH-…" maxlength="40" required>
  <button class="knopf" id="pruefen" type="submit">Weiter</button>
</form>
<div id="bestaetigen" hidden>
  <p class="meldung info" id="was"></p>
  <div class="gefahr"><button class="knopf" id="loeschen" type="button">Endgültig löschen</button></div>
  <button class="leise" id="zurueck" type="button">Abbrechen</button>
</div>
<p class="meldung fehler" id="fehler" role="alert" hidden></p>
<p class="meldung info fertig" id="fertig" role="status" hidden>Erledigt. Dein Konto und deine Daten sind gelöscht.</p>

<h2>Was gelöscht wird</h2>
<ul>
<li>Dein Konto mit Namen und Wiederherstellungscode.</li>
<li>Hast du die Familie gegründet, wird die <b>ganze Familie</b> gelöscht: alle Termine, Personen, Fotos, Vorlagen, Einkaufsliste, Aufgaben, Essensplan, wichtige Infos, Zettel der Pinnwand und Einladungen. Die anderen Mitglieder behalten nur ihr leeres Konto.</li>
<li>Bist du Mitglied, wird nur dein Konto gelöscht. Die Termine der Familie bleiben für die anderen erhalten.</li>
</ul>

<h2>Was noch eine Weile bleibt</h2>
<ul>
<li>Verschlüsselte Sicherungen: bis zu 7 Tage auf dem Server und bis zu 30 Tage an einem zweiten Ort, danach werden sie automatisch gelöscht. Eine einzelne verschlüsselte Notfall-Kopie kann der Betreiber bis zu 6 Monate aufbewahren.</li>
<li>Es gibt keine Werbung, kein Tracking und keine Protokolle mit IP-Adressen.</li>
</ul>
</div>
<footer>FamilienZeit · <a href="/datenschutz">Datenschutz</a> · <a href="/impressum">Impressum</a></footer>
</main>
<script nonce="${nonce}">
(function(){
var $=function(i){return document.getElementById(i)};
var code="";
function zeige(id,an){$(id).hidden=!an}
function fehler(t){$("fehler").textContent=t;zeige("fehler",!!t)}
// Der Code bleibt im Browser: daraus entstehen hier die Anmelde-Passwörter (HMAC-SHA256, je Byte ein Zeichen)
var Z="ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
function ableiten(passwort,text,n){
  var t=new TextEncoder();
  return crypto.subtle.importKey("raw",t.encode(passwort),{name:"HMAC",hash:"SHA-256"},false,["sign"])
    .then(function(k){return crypto.subtle.sign("HMAC",k,t.encode(text))})
    .then(function(s){return Array.from(new Uint8Array(s)).slice(0,n).map(function(b){return Z[b%Z.length]}).join("")});
}
function anfrage(koerper){
  return fetch("/api/familienzeit/konto-loeschen",{method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify(koerper)})
    .then(function(r){return r.json().catch(function(){return {}}).then(function(d){if(r.status>=502&&r.status<=504)throw new Error("FamilienZeit ist gerade nicht erreichbar. Bitte später noch einmal. Wenn es eilt, schreib an ${lib.KONTAKT}.");if(!r.ok){var f=new Error(d.message||"Das hat nicht geklappt. Bitte später noch einmal.");f.status=r.status;throw f}return d})});
}
var alt=false;
function senden(pruefen){
  if(alt||!window.crypto||!crypto.subtle)return anfrage({code:code,pruefen:pruefen});
  var pw=code.slice(8);
  return Promise.all([ableiten(pw,"anmelden",16)].concat([1,2,3,4].map(function(n){return ableiten(pw,"familie-"+n,24)}))).then(function(a){
    return anfrage({kennung:code.slice(0,8),passwort:a[0],pruefen:pruefen,weitere:a.slice(1).map(function(z){return {kennung:z.slice(0,8),passwort:z.slice(8)}})});
  }).catch(function(f){
    // Sehr alte App, die sich noch mit dem Code selbst anmeldet: dann kennt der Server ihn ohnehin
    if(f.status!==400||!pruefen)throw f;
    return anfrage({code:code,pruefen:true}).then(function(d){alt=true;return d});
  });
}
$("form").onsubmit=function(ev){
  ev.preventDefault();fehler("");
  code=$("code").value.toUpperCase().replace(/[^A-HJ-NP-Z2-9]/g,"");
  if(code.length!==24){fehler("Der Code hat 24 Zeichen. Bitte genau prüfen.");return}
  $("pruefen").disabled=true;alt=false;
  senden(true).then(function(d){
    var t="Konto „"+(d.name||"ohne Namen")+"“ wird gelöscht.";
    if(d.familie&&d.ersteller)t+=" Du hast die Familie „"+d.familie+"“ gegründet: Sie wird mit allen Terminen gelöscht"+(d.mitglieder>1?", auch für die anderen "+(d.mitglieder-1)+" Mitglieder":"")+".";
    else if(d.familie)t+=" Die Familie „"+d.familie+"“ und ihre Termine bleiben für die anderen erhalten.";
    (d.weitere||[]).forEach(function(w){t+=w.ersteller?" Deine weitere Familie „"+w.familie+"“ hast du gegründet: Sie wird auch gelöscht.":" Aus der weiteren Familie „"+w.familie+"“ wirst du entfernt.";});
    $("was").textContent=t+" Das lässt sich nicht rückgängig machen.";
    zeige("form",false);zeige("bestaetigen",true);$("loeschen").focus();
  },function(e){fehler(e.message)}).then(function(){$("pruefen").disabled=false});
};
$("zurueck").onclick=function(){zeige("bestaetigen",false);zeige("form",true);fehler("")};
$("loeschen").onclick=function(){
  $("loeschen").disabled=true;fehler("");
  senden(false).then(function(){zeige("bestaetigen",false);zeige("fertig",true);code=""},function(e){fehler(e.message);$("loeschen").disabled=false});
};
})();
</script>
</body></html>`
}
