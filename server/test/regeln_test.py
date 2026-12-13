# Prüft die Zugriffsregeln gegen ein frisches PocketBase (siehe .github/workflows/server.yml).
# Rollen, fremde Familien, Einladungen, Konto löschen. Pausen wegen der eingebauten Anfrage-Bremse.
import json, urllib.request, sys
import os
B=os.environ.get("PB_URL","http://127.0.0.1:8399")
def req(m, p, body=None, tok=None):
    r=urllib.request.Request(B+p, method=m, data=json.dumps(body).encode() if body is not None else None, headers={"Content-Type":"application/json", **({"Authorization":tok} if tok else {})})
    try:
        with urllib.request.urlopen(r) as x: return x.status, json.loads(x.read() or b"{}")
    except urllib.error.HTTPError as e: return e.code, json.loads(e.read() or b"{}")
import time
def user(n):
    time.sleep(3.2)
    req("POST","/api/collections/users/records",{"email":f"{n}@x.de","password":"geheim12345","passwordConfirm":"geheim12345","name":n})
    s,d=req("POST","/api/collections/users/auth-with-password",{"identity":f"{n}@x.de","password":"geheim12345"})
    return d["token"], d["record"]["id"]
def me(t): return req("POST","/api/collections/users/auth-refresh",None,t)[1]["record"]
ok=True
def check(name, cond):
    global ok; print(("OK  " if cond else "FEHLER ")+name); ok=ok and cond
A,aid=user("a"); Bt,bid=user("b"); C,cid=user("c"); K,kid=user("k")
s,f=req("POST","/api/collections/families/records",{"name":"Muster","owner":aid},A); check("Familie gründen", s==200)
fid=f["id"]; check("A ist Ersteller", me(A)["role"]=="ersteller" and me(A)["family"]==fid)
s,_=req("POST","/api/collections/families/records",{"name":"Zweite","owner":aid},A); check("zweite Familie verboten", s!=200)
s,_=req("PATCH",f"/api/collections/users/records/{aid}",{"role":"kind"},A); check("Rolle selbst ändern verboten", s!=200)
s,inv=req("POST","/api/collections/invites/records",{"family":fid,"role":"erwachsener","code":"AAAAAAAA"},A); check("Einladung", s==200 and len(inv["code"])==8 and inv["code"]!="AAAAAAAA"); print(inv.get("expires"))
s,_=req("POST","/api/collections/invites/records",{"family":fid,"role":"erwachsener"},C); check("Fremder lädt nicht ein", s!=200)
def roh(p):
    try:
        with urllib.request.urlopen(B+p) as x: return x.status, x.read().decode()
    except urllib.error.HTTPError as e: return e.code, e.read().decode()
s,v=req("GET",f"/api/familienzeit/einladung/{inv['code'][:4]}-{inv['code'][4:].lower()}"); check("Vorschau ohne Konto", s==200 and v.get("familie")=="Muster" and v.get("von")=="a" and v.get("mitglieder")==1 and v.get("rolle")=="erwachsener")
s,h=roh(f"/e/{inv['code']}"); check("Einladungsseite", s==200 and "Muster" in h and inv["code"][:4] in h)
s,h=roh("/e/ZZZZZZZZ"); check("Seite unbekannter Code 404", s==404 and "gilt nicht mehr" in h)
s,a=req("GET","/.well-known/assetlinks.json"); check("App-Links-Datei", s==200)
s,d=req("POST","/api/familienzeit/beitreten",{"code":inv["code"]},Bt); check("B tritt bei", s==200 and me(Bt)["family"]==fid)
s,d=req("POST","/api/familienzeit/beitreten",{"code":inv["code"]},C); check("Code nur einmal", s!=200)
s,_=req("GET",f"/api/familienzeit/einladung/{inv['code']}"); check("Vorschau nach Benutzung 404", s==404)
s,h=roh(f"/e/{inv['code']}"); check("Seite nach Benutzung 404", s==404)
s,inv2=req("POST","/api/collections/invites/records",{"family":fid,"role":"kind"},A)
s,_=req("POST","/api/familienzeit/beitreten",{"code":inv2["code"].lower()},K); check("Kind tritt bei", s==200 and me(K)["role"]=="kind")
s,p=req("POST","/api/collections/persons/records",{"family":fid,"name":"Lena","color":"#FF8800"},Bt); check("Person anlegen", s==200)
s,_=req("POST","/api/collections/persons/records",{"family":fid,"name":"X"},K); check("Kind darf nicht anlegen", s!=200)
s,_=req("POST","/api/collections/persons/records",{"family":fid,"name":"X"},C); check("Fremder darf nicht anlegen", s!=200)
s,e=req("POST","/api/collections/events/records",{"family":fid,"title":"Turnen","start_at":"2026-12-14 15:00:00.000Z","end_at":"2026-12-14 16:00:00.000Z","persons":[p["id"]],"brings":p["id"],"created_by":cid},A); check("Termin anlegen", s==200 and e["created_by"]==aid); 
if s!=200: print(e)
s,l=req("GET","/api/collections/events/records",None,K); check("Kind sieht Termine", l.get("totalItems")==1)
s,l=req("GET","/api/collections/events/records",None,C); check("Fremder sieht nichts", l.get("totalItems")==0)
s,_=req("GET",f"/api/collections/events/records/{e['id']}",None,C); check("Fremder Einzelabruf 404", s==404)
s,l=req("GET","/api/collections/users/records",None,C); check("Fremder sieht nur sich", l.get("totalItems")==1)
s,l=req("GET","/api/collections/users/records",None,Bt); check("B sieht Familie (3)", l.get("totalItems")==3 and all("email" not in u or u["email"]=="" or u["id"]==bid for u in l["items"]))
s,f2=req("POST","/api/collections/families/records",{"name":"Fremd","owner":cid},C)
s,pc=req("POST","/api/collections/persons/records",{"family":f2["id"],"name":"Fremdkind"},C)
s,_=req("POST","/api/collections/events/records",{"family":fid,"title":"x","start_at":"2026-12-14 15:00:00.000Z","end_at":"2026-12-14 16:00:00.000Z","persons":[pc["id"]]},A); check("fremde Person im Termin verboten", s!=200)
s,_=req("PATCH",f"/api/collections/events/records/{e['id']}",{"family":f2["id"]},A); check("Familie wechseln verboten", s!=200)
s,_=req("PATCH",f"/api/collections/events/records/{e['id']}",{"title":"Kita"},K); check("Kind darf nicht ändern", s!=200)
# ---------- Abgleich ----------
s,ab=req("GET","/api/familienzeit/abgleich",None,K); check("Abgleich Kind sieht alles", s==200 and len(ab["events"])==1 and len(ab["persons"])==1 and ab["ich"]["family"]==fid and ab["lage"] in ("frei","sparsam","pause") and ab["mehr"]==False)
stand_e=ab["events"][0]["updated"]
s,ab=req("GET","/api/familienzeit/abgleich",None,C); check("Abgleich Fremder sieht nichts", s==200 and ab["events"]==[] and all(x["family"]!=fid for x in ab["persons"]) and ab["ich"]["family"]!=fid)
s,_=req("GET","/api/familienzeit/abgleich"); check("Abgleich ohne Konto verboten", s in (401,403))
oid="offline0000001a"
s,b=req("POST","/api/batch",{"requests":[
  {"method":"POST","url":"/api/collections/events/records","body":{"id":oid,"family":fid,"title":"Offline angelegt","start_at":"2026-12-15 00:00:00.000Z","end_at":"2026-12-15 00:00:00.000Z","all_day":True}},
  {"method":"PATCH","url":f"/api/collections/events/records/{e['id']}","body":{"note":"geändert"}}]},A)
check("Stapel mit eigener id", s==200 and isinstance(b,list) and b[0]["body"]["id"]==oid)
s,_=req("POST","/api/batch",{"requests":[{"method":"POST","url":"/api/collections/events/records","body":{"family":fid,"title":"x","start_at":"2026-12-15 00:00:00.000Z","end_at":"2026-12-15 00:00:00.000Z"}}]},K); check("Stapel Kind verboten", s!=200)
import urllib.parse
s,ab=req("GET","/api/familienzeit/abgleich?e="+urllib.parse.quote(stand_e)+"&g="+urllib.parse.quote(stand_e),None,A)
check("Abgleich nur Neues", s==200 and oid in {x["id"] for x in ab["events"]})
time.sleep(1)
s,_=req("DELETE",f"/api/collections/events/records/{oid}",None,A)
s,ab=req("GET","/api/familienzeit/abgleich?e="+urllib.parse.quote(stand_e)+"&g="+urllib.parse.quote(stand_e),None,A); check("Abgleich meldet Gelöschtes", s==200 and oid in {x["record"] for x in ab["tombstones"]})
s,_=req("DELETE",f"/api/collections/events/records/{e['id']}",None,Bt); check("B löscht Termin", s==204)
s,l=req("GET","/api/collections/tombstones/records",None,A); check("Löschliste", l.get("totalItems")==2)
s,_=req("POST","/api/familienzeit/mitglied",{"user":kid,"aktion":"rolle","role":"erwachsener"},Bt); check("B kein Ersteller", s!=200)
s,_=req("POST","/api/familienzeit/mitglied",{"user":kid,"aktion":"entfernen"},A); check("Ersteller entfernt Kind", s==200 and me(K)["family"]=="")
s,_=req("DELETE",f"/api/collections/users/records/{aid}",None,A); check("Ersteller löscht Konto", s==204)
check("B ohne Familie", me(Bt)["family"]=="" and me(Bt)["role"]=="")
s,l=req("GET","/api/collections/persons/records",None,C); check("Fremdfamilie unberührt", l.get("totalItems")==1)
import secrets
time.sleep(3.2)
ge=secrets.token_hex(8)+"@geraet.invalid"; gp=secrets.token_urlsafe(18)
s,_=req("POST","/api/collections/users/records",{"email":ge,"password":gp,"passwordConfirm":gp,"name":"Oma"}); check("Gerätekonto ohne Anmeldung anlegen", s==200)
s,_=req("POST","/api/collections/users/auth-with-password",{"identity":ge,"password":gp}); check("Gerätekonto mit Wiederherstellungscode zurückholen", s==200)
# ---------- Konto löschen im Web (mit Wiederherstellungscode) ----------
Z="ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
kenn="".join(secrets.choice(Z) for _ in range(8)); pw="".join(secrets.choice(Z) for _ in range(16))
time.sleep(3.2)
req("POST","/api/collections/users/records",{"email":kenn.lower()+"@geraet.invalid","password":pw,"passwordConfirm":pw,"name":"Opa"})
s,d=req("POST","/api/collections/users/auth-with-password",{"identity":kenn.lower()+"@geraet.invalid","password":pw}); O=d["token"]; oid=d["record"]["id"]
s,fo=req("POST","/api/collections/families/records",{"name":"Opas Familie","owner":oid},O)
s,h=roh("/konto-loeschen"); check("Löschseite", s==200 and "Konto und Daten löschen" in h and "Wiederherstellungscode" in h)
lesbar="-".join((kenn+pw)[i:i+4] for i in range(0,24,4)).lower()
s,d=req("POST","/api/familienzeit/konto-loeschen",{"code":lesbar,"pruefen":True}); check("Löschen prüfen", s==200 and d.get("name")=="Opa" and d.get("familie")=="Opas Familie" and d.get("ersteller") is True and d.get("mitglieder")==1)
s,_=req("POST","/api/familienzeit/konto-loeschen",{"code":kenn+"A"*16}); check("falscher Code löscht nicht", s==400)
s,_=req("POST","/api/familienzeit/konto-loeschen",{"code":"ABC"}); check("kurzer Code abgelehnt", s==400)
s,_=req("POST","/api/collections/users/auth-refresh",None,O); check("Konto noch da", s==200)
s,d=req("POST","/api/familienzeit/konto-loeschen",{"code":kenn+pw}); check("Löschen im Web", s==200 and d.get("geloescht") is True)
time.sleep(3.2)
s,_=req("POST","/api/collections/users/auth-with-password",{"identity":kenn.lower()+"@geraet.invalid","password":pw}); check("Konto weg", s==400)
s,_=req("GET",f"/api/collections/families/records/{fo['id']}",None,C); check("Familie weg", s==404)

# ---------- Abruf der verschlüsselten Sicherung (Workflow legt Test-Schlüssel und Testdatei an) ----------
def abruf(k):
    r=urllib.request.Request(B+"/api/familienzeit/sicherung", headers={"X-Abruf":k} if k else {})
    try:
        with urllib.request.urlopen(r) as x: return x.status, x.read(), x.headers.get("X-Sicherung-Stand","")
    except urllib.error.HTTPError as e: return e.code, b"", ""
s,_,_=abruf(None); check("Sicherung ohne Schlüssel verboten", s==403)
s,_,_=abruf("falsch"); check("Sicherung mit falschem Schlüssel verboten", s==403)
if os.environ.get("ABRUF_TEST"):
    s,b,st=abruf(os.environ["ABRUF_TEST"]); check("Sicherung abholen", s==200 and b==b"verschluesselt\n" and st.isdigit())
print("ALLES OK" if ok else "FEHLER"); sys.exit(0 if ok else 1)
