# Prüft die Zugriffsregeln gegen ein frisches PocketBase (siehe .github/workflows/server.yml).
# Rollen, fremde Familien, Einladungen, Konto löschen. Pausen wegen der eingebauten Anfrage-Bremse.
import json, urllib.request, urllib.parse, sys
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
s,h=roh("/"); check("Nackte Adresse führt zur Web-Oberfläche", s==200 and "<html" in h.lower())
s,h=roh("/gibtsnicht"); check("Unbekannte Seite bleibt 404", s==404)
s,d=req("POST","/api/familienzeit/beitreten",{"code":inv["code"]},Bt); check("B tritt bei", s==200 and me(Bt)["family"]==fid)
s,d=req("POST","/api/familienzeit/beitreten",{"code":inv["code"]},C); check("Code nur einmal", s!=200)
s,_=req("GET",f"/api/familienzeit/einladung/{inv['code']}"); check("Vorschau nach Benutzung 404", s==404)
s,h=roh(f"/e/{inv['code']}"); check("Seite nach Benutzung 404", s==404)
s,inv2=req("POST","/api/collections/invites/records",{"family":fid,"role":"kind"},A)
s,_=req("POST","/api/familienzeit/beitreten",{"code":inv2["code"].lower()},K); check("Kind tritt bei", s==200 and me(K)["role"]=="kind")
s,p=req("POST","/api/collections/persons/records",{"family":fid,"name":"Lena","color":"#FF8800"},Bt); check("Person anlegen", s==200)
s,_=req("POST","/api/collections/persons/records",{"family":fid,"name":"X"},K); check("Kind darf nicht anlegen", s!=200)
# ---------- Personen der Mitglieder und Fotos ----------
s,l=req("GET","/api/collections/persons/records?perPage=50",None,Bt)
mp={x["user"]:x for x in l.get("items",[]) if x["user"]}
check("Mitglieder haben eigene Person", set(mp)=={aid,bid,kid} and len({x["color"] for x in mp.values()})==3)
s,_=req("PATCH",f"/api/collections/users/records/{bid}",{"name":"Bea"},Bt)
s,pb=req("GET",f"/api/collections/persons/records/{mp[bid]['id']}",None,Bt); check("Name zieht in Person mit", pb.get("name")=="Bea")
import subprocess, base64
png=base64.b64decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGP4z8AAAAMBAQDJ/pLvAAAAAElFTkSuQmCC")
open("/tmp/f.png","wb").write(png)
def hoch(pid,tok): return subprocess.run(["curl","-s","-X","PATCH","-H","Authorization: "+tok,"-F","photo=@/tmp/f.png;type=image/png",B+f"/api/collections/persons/records/{pid}"],capture_output=True,text=True).stdout
fo=json.loads(hoch(p["id"],Bt) or "{}"); check("Foto hochladen", bool(fo.get("photo")))
def code(url): return subprocess.run(["curl","-s","-o","/dev/null","-w","%{http_code}",url],capture_output=True,text=True).stdout
check("Foto ohne Token nicht abrufbar", code(B+f"/api/files/persons/{p['id']}/{fo.get('photo')}")!="200")
s,ft=req("POST","/api/files/token",None,K)
check("Foto mit Token abrufbar", code(B+f"/api/files/persons/{p['id']}/{fo.get('photo')}?token={ft.get('token')}")=="200")
check("Kind lädt kein Foto hoch", "photo" not in json.loads(hoch(p["id"],K) or "{}"))
s,_=req("PATCH",f"/api/collections/persons/records/{p['id']}",{"photo":""},Bt); check("Foto entfernen", s==200 and _.get("photo")=="")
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
s,x=req("PATCH",f"/api/collections/events/records/{e['id']}",{"title":"Turnen neu","persons":["geloeschtxxxxxx"],"brings":"geloeschtxxxxxx"},A); check("gelöschte Person fällt still weg", s==200 and x.get("title")=="Turnen neu" and x.get("persons")==[] and x.get("brings")=="")
s,_=req("PATCH",f"/api/collections/events/records/{e['id']}",{"title":"Turnen"},A)
s,_=req("PATCH",f"/api/collections/events/records/{e['id']}",{"family":f2["id"]},A); check("Familie wechseln verboten", s!=200)
s,_=req("PATCH",f"/api/collections/events/records/{e['id']}",{"title":"Kita"},K); check("Kind darf nicht ändern", s!=200)
# ---------- Vorlagen ----------
s,v=req("POST","/api/collections/templates/records",{"family":fid,"title":"Turnen","symbol":"🤸","start_time":"15:30","duration_min":90,"persons":[p["id"]],"picks_up":p["id"],"repeat":"weekly","reminders":[30],"sort":1},Bt)
check("Vorlage anlegen", s==200 and v.get("start_time")=="15:30" and v.get("picks_up")==p["id"] and v.get("repeat")=="weekly")
if s!=200: print(v)
s,_=req("POST","/api/collections/templates/records",{"family":fid,"title":"x","start_time":"25:00"},Bt); check("Vorlage falsche Uhrzeit abgelehnt", s!=200)
s,_=req("POST","/api/collections/templates/records",{"family":fid,"title":"x","brings":pc["id"]},Bt); check("fremde Person in Vorlage verboten", s!=200)
s,_=req("POST","/api/collections/templates/records",{"family":fid,"title":"x"},K); check("Kind legt keine Vorlage an", s!=200)
s,l=req("GET","/api/collections/templates/records",None,K); check("Kind sieht Vorlagen", l.get("totalItems")==1)
s,l=req("GET","/api/collections/templates/records",None,C); check("Fremder sieht keine Vorlagen", l.get("totalItems")==0)
# ---------- Einkaufsliste ----------
s,ek=req("POST","/api/collections/shopping/records",{"family":fid,"title":"Milch","amount":"2 l","category":"kuehl","created_by":kid},Bt)
check("Einkauf anlegen", s==200 and ek.get("created_by")==bid and ek.get("done")==False)
s,x=req("PATCH",f"/api/collections/shopping/records/{ek['id']}",{"done":True,"created_by":aid},A); check("Einkauf abhaken", s==200 and x.get("done")==True and x.get("created_by")==bid)
s,_=req("POST","/api/collections/shopping/records",{"family":fid,"title":"Eis"},K); check("Kind trägt nichts ein", s!=200)
s,_=req("PATCH",f"/api/collections/shopping/records/{ek['id']}",{"done":False},K); check("Kind hakt nicht ab", s!=200)
s,l=req("GET","/api/collections/shopping/records",None,K); check("Kind sieht Einkaufsliste", l.get("totalItems")==1)
s,l=req("GET","/api/collections/shopping/records",None,C); check("Fremder sieht keine Einkaufsliste", l.get("totalItems")==0)
s,_=req("PATCH",f"/api/collections/shopping/records/{ek['id']}",{"done":False},C); check("Fremder ändert nichts", s!=200)
# ---------- Aufgaben und Haken ----------
s,ta=req("POST","/api/collections/tasks/records",{"family":fid,"title":"Zimmer aufräumen","persons":[p["id"]],"due":"2026-12-14","repeat":"daily","stars":2},A)
check("Aufgabe anlegen", s==200 and ta.get("created_by")==aid and ta.get("stars")==2)
s,_=req("POST","/api/collections/tasks/records",{"family":fid,"title":"x","persons":[pc["id"]]},A); check("fremde Person in Aufgabe verboten", s!=200)
s,_=req("POST","/api/collections/tasks/records",{"family":fid,"title":"Eis"},K); check("Kind legt keine Aufgabe an", s!=200)
s,_=req("PATCH",f"/api/collections/tasks/records/{ta['id']}",{"stars":5},K); check("Kind ändert keine Sterne", s!=200)
s,_=req("PATCH",f"/api/collections/tasks/records/{ta['id']}",{"mode":"turns"},A); check("Aufgabe abwechselnd", s==200 and _.get("mode")=="turns")
s,_=req("PATCH",f"/api/collections/tasks/records/{ta['id']}",{"mode":"quatsch"},A); check("unbekannte Aufteilung verboten", s!=200)
s,_=req("PATCH",f"/api/collections/tasks/records/{ta['id']}",{"mode":""},A); check("Aufgabe wieder jeder für sich", s==200 and _.get("mode")=="")
s,hk=req("POST","/api/collections/task_log/records",{"family":fid,"task":ta["id"],"person":p["id"],"day":"2026-12-14","stars":5},K)
check("Kind hakt ab, Sterne vom Server", s==200 and hk.get("stars")==2 and hk.get("created_by")==kid)
if s!=200: print(hk)
s,hb=req("POST","/api/collections/task_log/records",{"family":fid,"task":ta["id"],"person":p["id"],"day":"2026-12-15"},Bt); check("B hakt ab", s==200)
s,_=req("POST","/api/collections/task_log/records",{"family":fid,"task":ta["id"],"day":"14.12.2026"},Bt); check("Haken mit falschem Tag abgelehnt", s!=200)
s,_=req("POST","/api/collections/task_log/records",{"family":f2["id"],"task":ta["id"],"day":"2026-12-14"},C); check("Fremder hakt nicht ab", s!=200)
s,_=req("PATCH",f"/api/collections/task_log/records/{hk['id']}",{"stars":5},A); check("Haken nicht änderbar", s!=200)
s,_=req("DELETE",f"/api/collections/task_log/records/{hb['id']}",None,K); check("Kind nimmt fremden Haken nicht weg", s!=204)
s,_=req("DELETE",f"/api/collections/task_log/records/{hb['id']}",None,A); check("Erwachsener nimmt Haken weg", s==204)
s,l=req("GET","/api/collections/task_log/records",None,C); check("Fremder sieht keine Haken", l.get("totalItems")==0)
s,l=req("GET","/api/collections/tasks/records",None,C); check("Fremder sieht keine Aufgaben", l.get("totalItems")==0)
# ---------- Essensplan ----------
s,ml=req("POST","/api/collections/meals/records",{"family":fid,"day":"2026-12-16","slot":"abend","title":"Spaghetti","ingredients":"Nudeln, 500 g Hack"},Bt)
check("Gericht anlegen", s==200 and ml.get("created_by")==bid)
s,_=req("POST","/api/collections/meals/records",{"family":fid,"day":"16.12.","title":"x"},Bt); check("Gericht mit falschem Tag abgelehnt", s!=200)
s,_=req("POST","/api/collections/meals/records",{"family":fid,"day":"2026-12-17","title":"Eis"},K); check("Kind plant kein Essen", s!=200)
s,_=req("PATCH",f"/api/collections/meals/records/{ml['id']}",{"title":"Pizza"},K); check("Kind ändert kein Essen", s!=200)
s,l=req("GET","/api/collections/meals/records",None,K); check("Kind sieht Essensplan", l.get("totalItems")==1)
s,l=req("GET","/api/collections/meals/records",None,C); check("Fremder sieht keinen Essensplan", l.get("totalItems")==0)
# ---------- Wichtige Infos ----------
s,inf=req("POST","/api/collections/infos/records",{"family":fid,"title":"Kinderarzt","phone":"0221 123456","note":"Mo-Fr 8-12","pinned":True},A)
check("Info anlegen", s==200 and inf.get("created_by")==aid)
s,x=req("PATCH",f"/api/collections/infos/records/{inf['id']}",{"frist":"2027-03-31|42|24"},A); check("Info mit Frist", s==200 and x.get("frist")=="2027-03-31|42|24")
s,_=req("POST","/api/collections/infos/records",{"family":fid,"title":"x"},K); check("Kind legt keine Info an", s!=200)
s,_=req("PATCH",f"/api/collections/infos/records/{inf['id']}",{"phone":"110"},K); check("Kind ändert keine Info", s!=200)
s,l=req("GET","/api/collections/infos/records",None,K); check("Kind sieht Infos", l.get("totalItems")==1)
s,l=req("GET","/api/collections/infos/records",None,C); check("Fremder sieht keine Infos", l.get("totalItems")==0)
# ---------- Pinnwand ----------
s,zt=req("POST","/api/collections/notes/records",{"family":fid,"title":"Schlüssel liegt bei Oma","bis":"2099-01-02","created_by":kid},A)
check("Zettel anpinnen", s==200 and zt.get("created_by")==aid and zt["bis"]=="2099-01-02")
s,_=req("POST","/api/collections/notes/records",{"family":fid,"title":"x"},K); check("Kind pinnt keinen Zettel an", s!=200)
s,_=req("PATCH",f"/api/collections/notes/records/{zt['id']}",{"title":"x"},K); check("Kind ändert keinen Zettel", s!=200)
s,_=req("DELETE",f"/api/collections/notes/records/{zt['id']}",None,K); check("Kind nimmt keinen Zettel ab", s!=204)
s,_=req("POST","/api/collections/notes/records",{"family":fid,"title":"x","bis":"morgen"},A); check("Zettel mit falschem Tag abgelehnt", s!=200)
s,l=req("GET","/api/collections/notes/records",None,K); check("Kind sieht Zettel", l.get("totalItems")==1)
s,l=req("GET","/api/collections/notes/records",None,C); check("Fremder sieht keine Zettel", l.get("totalItems")==0)
s,_=req("POST","/api/collections/notes/records",{"family":fid,"title":"x"},C); check("Fremder pinnt nichts an", s!=200)
s,ab=req("GET","/api/familienzeit/abgleich?n=",None,K); check("Abgleich bringt Zettel", len(ab.get("notes",[]))==1 and "pinnwand" in ab["kann"])
s,ab=req("GET","/api/familienzeit/abgleich",None,K); check("ältere App bekommt keine Zettel", ab.get("notes")==[])
# ---------- Abgleich ----------
s,ab=req("GET","/api/familienzeit/abgleich",None,K); check("Abgleich Kind sieht alles", s==200 and len(ab["events"])==1 and len(ab["persons"])==4 and ab["ich"]["family"]==fid and ab["lage"] in ("frei","sparsam","pause") and ab["mehr"]==False)
check("Abgleich bringt Vorlagen", len(ab["templates"])==1 and ab["templates"][0]["title"]=="Turnen")
check("Abgleich bringt Aufgaben und Haken", len(ab.get("tasks",[]))==1 and len(ab.get("task_log",[]))==1 and ab["task_log"][0]["day"]=="2026-12-14")
check("Abgleich bringt Essensplan", len(ab.get("meals",[]))==1 and ab["meals"][0]["title"]=="Spaghetti")
check("Abgleich bringt Infos", len(ab.get("infos",[]))==1 and ab["infos"][0]["phone"]=="0221 123456")
check("Abgleich bringt Einkaufsliste", len(ab.get("shopping",[]))==1 and ab["shopping"][0]["title"]=="Milch")
stand_e=ab["events"][0]["updated"]
s,ab=req("GET","/api/familienzeit/abgleich",None,C); check("Abgleich Fremder sieht nichts", s==200 and ab["events"]==[] and all(x["family"]!=fid for x in ab["persons"]) and ab["ich"]["family"]!=fid)
s,_=req("GET","/api/familienzeit/abgleich"); check("Abgleich ohne Konto verboten", s in (401,403))
# ---------- Wer sieht das? (private Termine) ----------
T0={"start_at":"2026-12-20 15:00:00.000Z","end_at":"2026-12-20 16:00:00.000Z"}
s,_=req("POST","/api/collections/events/records",{"family":fid,"title":"Fremd gesetzt","sicht":"ich","sicht_von":bid,**T0},A); check("sicht_von setzt nur der Server", s!=200)
s,pi=req("POST","/api/collections/events/records",{"family":fid,"title":"Nur für A","sicht":"ich",**T0},A); check("Nur ich anlegen", s==200 and pi.get("sicht_von")==aid)
s,po=req("POST","/api/collections/events/records",{"family":fid,"title":"Geschenk für Bea","sicht":"ohne","sicht_ohne":[mp[bid]["id"]],**T0},A); check("Alle außer anlegen", s==200 and po.get("sicht_ohne")==[mp[bid]["id"]])
s,ps=req("POST","/api/collections/events/records",{"family":fid,"title":"Vor mir selbst","sicht":"ohne","sicht_ohne":[mp[aid]["id"]],**T0},A); check("vor sich selbst verbergen geht nicht", s==200 and ps.get("sicht")=="" and ps.get("sicht_ohne")==[])
def titel(tok):
    s,l=req("GET","/api/collections/events/records?perPage=200",None,tok); return {x["title"] for x in l.get("items",[])}
check("A sieht beide", {"Nur für A","Geschenk für Bea"} <= titel(A))
check("B sieht keinen", not ({"Nur für A","Geschenk für Bea"} & titel(Bt)))
check("Kind sieht nur Alle außer Bea", "Geschenk für Bea" in titel(K) and "Nur für A" not in titel(K))
s,_=req("GET",f"/api/collections/events/records/{po['id']}",None,Bt); check("B Einzelabruf 404", s==404)
s,_=req("PATCH",f"/api/collections/events/records/{pi['id']}",{"title":"übernommen"},Bt); check("B ändert nicht", s==404)
s,_=req("PATCH",f"/api/collections/events/records/{pi['id']}",{"sicht":""},Bt); check("B macht nicht öffentlich", s==404)
s,_=req("DELETE",f"/api/collections/events/records/{po['id']}",None,Bt); check("B löscht nicht", s==404)
time.sleep(1)
s,ab=req("GET",f"/api/familienzeit/abgleich?e=",None,Bt)
check("Abgleich B ohne private", s==200 and not ({"Nur für A","Geschenk für Bea"} & {x["title"] for x in ab["events"]}) and "sicht" in ab.get("kann",[]))
check("Abgleich B: verborgen nur Kennung", {pi["id"],po["id"]} <= {x["id"] for x in ab.get("verborgen",[])} and all(set(x)=={"id","updated"} for x in ab["verborgen"]))
s,ab=req("GET",f"/api/familienzeit/abgleich?e=",None,A); check("Abgleich A mit privaten", {"Nur für A","Geschenk für Bea"} <= {x["title"] for x in ab["events"]} and ab.get("verborgen")==[])
s,x=req("PATCH",f"/api/collections/events/records/{po['id']}",{"sicht":"","sicht_ohne":[]},A); check("wieder für alle", s==200 and "Geschenk für Bea" in titel(Bt))
# Nur für …: nur gewählte Personen (Kind) und wer es eingestellt hat; die Person ohne Handy (Lena) ändert nichts
s,pm=req("POST","/api/collections/events/records",{"family":fid,"title":"Nur für Kind","sicht":"mit","sicht_mit":[mp[kid]["id"],p["id"]],**T0},A); check("Nur für anlegen", s==200 and pm.get("sicht_von")==aid and set(pm.get("sicht_mit",[]))=={mp[kid]["id"],p["id"]})
check("Nur für: A und Kind sehen, B nicht", "Nur für Kind" in titel(A) and "Nur für Kind" in titel(K) and "Nur für Kind" not in titel(Bt))
time.sleep(1)
s,ab=req("GET",f"/api/familienzeit/abgleich?e=",None,Bt); check("Nur für: Abgleich B verborgen", pm["id"] in {x["id"] for x in ab.get("verborgen",[])} and "Nur für Kind" not in {x["title"] for x in ab["events"]})
s,ab=req("GET",f"/api/familienzeit/abgleich?e=",None,K); check("Nur für: Abgleich Kind sichtbar", "Nur für Kind" in {x["title"] for x in ab["events"]})
s,pl=req("POST","/api/collections/events/records",{"family":fid,"title":"Nur für leer","sicht":"mit","sicht_mit":[],**T0},A); check("Nur für ohne Person wird Nur ich", s==200 and pl.get("sicht")=="ich" and pl.get("sicht_von")==aid)
s,x=req("PATCH",f"/api/collections/events/records/{pm['id']}",{"sicht":"mit","sicht_mit":[mp[bid]["id"]]},A); check("Nur für umstellen auf B", s==200 and "Nur für Kind" in titel(Bt) and "Nur für Kind" not in titel(K))
s,x=req("PATCH",f"/api/collections/events/records/{pm['id']}",{"title":"Nur für B geändert"},Bt); check("B (gewählt) darf ändern, Ersteller bleibt", s==200 and x.get("sicht_von")==aid and "Nur für B geändert" in titel(A))
s,x=req("PATCH",f"/api/collections/events/records/{po['id']}",{"sicht":"ich"},A); check("auf Nur ich", s==200 and x.get("sicht_von")==aid and "Geschenk für Bea" not in titel(K))
# Wer zu welcher Person gehört, setzt nur der Server: sonst ließe sich „Wer sieht das?“ umgehen
s,x=req("PATCH",f"/api/collections/persons/records/{mp[kid]['id']}",{"user":bid},Bt); check("Person nicht auf sich umhängen", x.get("user")==kid)
s,x=req("PATCH",f"/api/collections/persons/records/{mp[bid]['id']}",{"user":""},Bt); check("Sich nicht von der Person lösen", x.get("user")==bid)
s,x=req("POST","/api/collections/persons/records",{"family":fid,"name":"Doppelt","user":aid},Bt); check("Neue Person ohne Konto", s==200 and x.get("user")=="")
s,_=req("DELETE",f"/api/collections/persons/records/{x['id']}",None,Bt); s2,_=req("DELETE",f"/api/collections/persons/records/{mp[bid]['id']}",None,Bt); check("Person eines Mitglieds nicht löschen", s==204 and s2==400)
# ---------- Abo-Links (ICS-Feed) ----------
def feed(url, etag=None):
    r=urllib.request.Request(B+"/abo/"+url.split("/abo/")[1], headers={"If-None-Match":etag} if etag else {})
    try:
        with urllib.request.urlopen(r) as x: return x.status, x.read().decode(), x.headers.get("ETag",""), x.headers.get("Content-Type","")
    except urllib.error.HTTPError as e: return e.code, e.read().decode(), "", ""
s,ev2=req("POST","/api/collections/events/records",{"family":fid,"title":"Schwimmen","start_at":"2026-12-14 15:00:00.000Z","end_at":"2026-12-14 16:00:00.000Z","time_zone":"Europe/Berlin","repeat":"weekly","skip_dates":["2026-12-21"]},A)
s,ev3=req("POST","/api/collections/events/records",{"family":fid,"title":"Sommerfest","start_at":"2026-07-01 13:00:00.000Z","end_at":"2026-07-01 15:00:00.000Z","time_zone":"Europe/Berlin"},A)
s,ab1=req("POST","/api/familienzeit/abo",{"person":"","aktion":"holen"},A); check("Abo-Link Familie", s==200 and "/abo/" in ab1.get("url",""))
s,ics,etag,typ=feed(ab1["url"]); check("Feed ohne Konto", s==200 and ics.startswith("BEGIN:VCALENDAR") and "SUMMARY:Turnen" in ics and "Muster" in ics and "text/calendar" in typ)
check("Feed Zeitzone Winter", "DTSTART;TZID=Europe/Berlin:20261214T160000" in ics and "RRULE:FREQ=WEEKLY" in ics and "EXDATE;TZID=Europe/Berlin:20261221T160000" in ics)
check("Feed Zeitzone Sommer", "DTSTART;TZID=Europe/Berlin:20260701T150000" in ics and "BEGIN:VTIMEZONE" in ics)
if "20261214T160000" not in ics: print(ics)
check("Feed ohne private Termine", "Nur für" not in ics and "Geschenk" not in ics)
time.sleep(1.1) # DTSTAMP ist dann ein anderer
# Kein ETag, nie 304: der Webkalender von Sailfish löscht sonst alle Termine (Caddy ändert den ETag beim Packen)
s,ic2,_,_=feed(ab1["url"], '"abc"'); check("Feed immer ganz, ohne ETag", etag=="" and s==200 and "SUMMARY:Turnen" in ic2)
s,ab1b=req("POST","/api/familienzeit/abo",{"person":"","aktion":"holen"},A); check("Abo-Link bleibt gleich", ab1b.get("url")==ab1["url"])
s,l=req("GET","/api/familienzeit/abo",None,A); check("Abo-Links auflisten", s==200 and len(l.get("abos",[]))==1)
s,abp=req("POST","/api/familienzeit/abo",{"person":p["id"],"aktion":"holen"},Bt); s2,icp,_,_=feed(abp.get("url","x/abo/x"))
check("Abo-Link Person", s==200 and s2==200 and "SUMMARY:Turnen" in icp and "Lena" in icp)
uids=lambda x: {l for l in x.split("\r\n") if l.startswith("UID:")}
check("Jeder Abo-Link hat eigene UIDs", uids(ics) and uids(icp) and not uids(ics)&uids(icp))
s,_=req("POST","/api/familienzeit/abo",{"person":p["id"],"aktion":"holen"},C); check("Fremder: kein Abo fremder Person", s==400)
s,_=req("POST","/api/familienzeit/abo",{"person":""}); check("Abo ohne Konto verboten", s in (401,403))
s,abk=req("POST","/api/familienzeit/abo",{"person":"","aktion":"holen"},K); check("Kind darf Abo-Link holen", s==200)
s,ab2=req("POST","/api/familienzeit/abo",{"person":"","aktion":"neu"},A); check("Neuer Abo-Link", s==200 and ab2["url"]!=ab1["url"])
s,_,_,_=feed(ab1["url"]); check("Alter Abo-Link gilt nicht mehr", s==404)
s,_=req("POST","/api/familienzeit/abo",{"person":"","aktion":"aus"},A); s2,_,_,_=feed(ab2["url"]); check("Abo-Link beenden", s==200 and s2==404)
s,_,_,_=feed("x/abo/"+"a"*40+".ics"); check("Unbekannter Abo-Link 404", s==404)
# ---------- Bundesland und Ferien ----------
s,_=req("PATCH",f"/api/collections/families/records/{fid}",{"state":"NW"},K); check("Kind setzt kein Bundesland", s!=200)
s,_=req("PATCH",f"/api/collections/families/records/{fid}",{"state":"NW"},A); check("Ersteller setzt Bundesland", s==200)
s,ab=req("GET","/api/familienzeit/abgleich",None,K); check("Abgleich meldet Bundesland", s==200 and ab["ich"].get("state")=="NW")
# ---------- Alte Termine aufräumen ----------
s,_=req("PATCH",f"/api/collections/families/records/{fid}",{"behalten":1},A); check("Behalten nicht direkt setzbar", s!=200)
s,_=req("POST","/api/familienzeit/behalten",{"jahre":1},K); check("Kind stellt Aufräumen nicht ein", s==403)
s,_=req("POST","/api/familienzeit/behalten",{"jahre":3},A); check("Unbekannte Dauer abgelehnt", s==400)
s,_=req("POST","/api/familienzeit/behalten",{"jahre":2},Bt); check("Erwachsener stellt Aufräumen ein", s==200)
s,ab=req("GET","/api/familienzeit/abgleich",None,K); check("Abgleich meldet Behalten", s==200 and ab["ich"].get("behalten")==2)
s,_=req("POST","/api/familienzeit/behalten",{"jahre":0},A); check("Wieder alles behalten", s==200)
s,al=req("POST","/api/collections/events/records",{"family":fid,"title":"Alt","start_at":"2020-01-01 00:00:00.000Z","end_at":"2020-01-01 00:00:00.000Z","all_day":True},A)
s,au=req("PATCH",f"/api/collections/events/records/{al['id']}",{"raeumen":"auto","deleted_at":"2020-01-01 00:00:00.000Z"},Bt); check("Aufgeräumt: Serverzeit, kein Hinweis", s==200 and au["umgestellt"] and au["updated_by"]==aid and not au["deleted_at"].startswith("2020"))
s,au=req("PATCH",f"/api/collections/events/records/{al['id']}",{"note":"x","raeumen":"nie"},Bt); check("Echte Änderung bleibt Änderung", s==200 and not au["umgestellt"] and au["updated_by"]==bid)
req("PATCH",f"/api/collections/events/records/{al['id']}",{"deleted_at":""},A)
s,fe=roh("/api/familienzeit/ferien"); fj=json.loads(fe) if s==200 else {}
check("Ferien ohne Konto", s==200 and len(fj.get("laender",{}))==16 and fj.get("stand"))
s,_=roh("/api/familienzeit/ferien?stand="+fj.get("stand","")); check("Ferien gleicher Stand 204", s==204)
oid="offline0000001a"
s,b=req("POST","/api/batch",{"requests":[
  {"method":"POST","url":"/api/collections/events/records","body":{"id":oid,"family":fid,"title":"Offline angelegt","start_at":"2026-12-15 00:00:00.000Z","end_at":"2026-12-15 00:00:00.000Z","all_day":True}},
  {"method":"PATCH","url":f"/api/collections/events/records/{e['id']}","body":{"note":"geändert"}}]},A)
check("Stapel mit eigener id", s==200 and isinstance(b,list) and b[0]["body"]["id"]==oid)
# Handy war lange offline: 50 neue Termine in einem Stapel (früher griff die Bremse ab 20)
viele=[{"method":"POST","url":"/api/collections/events/records","body":{"family":fid,"title":f"v{i}","start_at":"2026-12-20 00:00:00.000Z","end_at":"2026-12-20 00:00:00.000Z","all_day":True}} for i in range(50)]
s,b=req("POST","/api/batch",{"requests":viele},A); check("Stapel mit 50 neuen Terminen", s==200 and len(b)==50)
s,_=req("POST","/api/batch",{"requests":[{"method":"POST","url":"/api/collections/events/records","body":{"family":fid,"title":"x","start_at":"2026-12-15 00:00:00.000Z","end_at":"2026-12-15 00:00:00.000Z"}}]},K); check("Stapel Kind verboten", s!=200)
import urllib.parse
s,ab=req("GET","/api/familienzeit/abgleich?e="+urllib.parse.quote(stand_e)+"&g="+urllib.parse.quote(stand_e),None,A)
check("Abgleich nur Neues", s==200 and oid in {x["id"] for x in ab["events"]})
time.sleep(1)
s,_=req("DELETE",f"/api/collections/events/records/{oid}",None,A)
s,ab=req("GET","/api/familienzeit/abgleich?e="+urllib.parse.quote(stand_e)+"&g="+urllib.parse.quote(stand_e),None,A); check("Abgleich meldet Gelöschtes", s==200 and oid in {x["record"] for x in ab["tombstones"]})
# ---------- Papierkorb: Frist zählt ab Serverzeit ----------
heute=time.strftime("%Y-%m-%d", time.gmtime())
s,pk=req("PATCH",f"/api/collections/events/records/{e['id']}",{"deleted_at":"2020-01-01 00:00:00.000Z"},A); check("Papierkorb mit Serverzeit", s==200 and pk["deleted_at"].startswith(heute))
s,pk2=req("PATCH",f"/api/collections/events/records/{e['id']}",{"deleted_at":"2020-01-01 00:00:00.000Z","note":"x"},A); check("Papierkorb-Frist bleibt", s==200 and pk2["deleted_at"]==pk["deleted_at"])
s,_=req("PATCH",f"/api/collections/events/records/{e['id']}",{"deleted_at":""},K); check("Kind holt nicht zurück", s!=200)
s,pk=req("PATCH",f"/api/collections/events/records/{e['id']}",{"deleted_at":""},A); check("Aus Papierkorb zurückholen", s==200 and pk["deleted_at"]=="")
s,_=req("DELETE",f"/api/collections/events/records/{e['id']}",None,Bt); check("B löscht Termin", s==204)
s,l=req("GET","/api/collections/tombstones/records?filter="+urllib.parse.quote("coll='events'"),None,A); check("Löschliste", l.get("totalItems")==2)
s,l=req("GET","/api/collections/tombstones/records?filter="+urllib.parse.quote("coll='task_log'"),None,A); check("Löschliste kennt Haken", l.get("totalItems")==1)
s,_=req("POST","/api/familienzeit/mitglied",{"user":kid,"aktion":"rolle","role":"erwachsener"},Bt); check("B kein Ersteller", s!=200)
s,_=req("POST","/api/familienzeit/mitglied",{"user":kid,"aktion":"entfernen"},A); check("Ersteller entfernt Kind", s==200 and me(K)["family"]=="")
s,_,_,_=feed(abk["url"]); check("Abo-Link des Entfernten gilt nicht mehr", s==404)
s,pk=req("GET",f"/api/collections/persons/records/{mp[kid]['id']}",None,A); check("Person des Entfernten bleibt ohne Konto", s==200 and pk["user"]=="")
s,_=req("DELETE",f"/api/collections/users/records/{aid}",None,A); check("Ersteller löscht Konto", s==204)
check("B ohne Familie", me(Bt)["family"]=="" and me(Bt)["role"]=="")
s,l=req("GET","/api/collections/persons/records",None,C); check("Fremdfamilie unberührt", l.get("totalItems")==2)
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
s,h=roh("/datenschutz"); check("Datenschutzseite", s==200 and "Datenschutzerklärung" in h and "Frankfurt" in h and "/konto-loeschen" in h and "Ende-zu-Ende" in h)
def gesperrt(p):
    with urllib.request.urlopen(B+p) as x: return "noindex" in (x.headers.get("X-Robots-Tag") or "") and 'content="noindex' in x.read().decode()
s,h=roh("/impressum"); check("Impressum", s==200 and "Impressum" in h and "<b>gamingdoodz</b>" in h and "mailto:" in h)
check("Impressum und Datenschutz für Suchmaschinen gesperrt", gesperrt("/impressum") and gesperrt("/datenschutz"))
def anbieter(name, k):
    r=urllib.request.Request(B+"/api/familienzeit/anbieter", data=json.dumps({"name":name}).encode(), headers={"X-Forwarded-For":"10.9.0.2","Content-Type":"application/json","X-Abruf":k})
    try:
        with urllib.request.urlopen(r) as x: return x.status, json.loads(x.read())
    except urllib.error.HTTPError as e: return e.code, {}
s,_=anbieter("Fremd","falsch"); check("Anbieter nur mit Schlüssel", s==403)
if os.environ.get("ABRUF_TEST"):
    import hashlib as hl
    n="Erika Müster <b>"; s,d=anbieter(n,os.environ["ABRUF_TEST"]); check("Anbieter hinterlegen", s==200 and d["anbieter"]==hl.sha256(n.encode()).hexdigest())
    check("Name im Impressum und Datenschutz", all("Erika Müster &lt;b&gt;" in roh(p)[1] for p in ("/impressum","/datenschutz")))
lesbar="-".join((kenn+pw)[i:i+4] for i in range(0,24,4)).lower()
s,d=req("POST","/api/familienzeit/konto-loeschen",{"code":lesbar,"pruefen":True}); check("Löschen prüfen", s==200 and d.get("name")=="Opa" and d.get("familie")=="Opas Familie" and d.get("ersteller") is True and d.get("mitglieder")==1)
s,_=req("POST","/api/familienzeit/konto-loeschen",{"code":kenn+"A"*16}); check("falscher Code löscht nicht", s==400)
s,_=req("POST","/api/familienzeit/konto-loeschen",{"code":"ABC"}); check("kurzer Code abgelehnt", s==400)
s,_=req("POST","/api/collections/users/auth-refresh",None,O); check("Konto noch da", s==200)
# Weitere Familie auf demselben Handy: Konto aus dem Hauptpasswort abgeleitet (wie Ableitung.kt / lib.js)
import hmac, hashlib
roh1=hmac.new(pw.encode(),b"familie-1",hashlib.sha256).digest(); z1="".join(Z[x%32] for x in roh1[:24])
time.sleep(3.2)
req("POST","/api/collections/users/records",{"email":z1[:8].lower()+"@geraet.invalid","password":z1[8:],"passwordConfirm":z1[8:],"name":"Opa"})
s,d=req("POST","/api/collections/users/auth-with-password",{"identity":z1[:8].lower()+"@geraet.invalid","password":z1[8:]}); W=d["token"]; wid=d["record"]["id"]
s,fw=req("POST","/api/collections/families/records",{"name":"Freunde","owner":wid},W); check("weitere Familie mit abgeleitetem Konto", s==200)
time.sleep(1)
s,d=req("POST","/api/familienzeit/konto-loeschen",{"code":kenn+pw,"pruefen":True}); check("Löschen prüfen zeigt weitere Familie", s==200 and d.get("weitere")==[{"familie":"Freunde","ersteller":True}])
import hmac
def ableiten(p,text,n): return "".join("ABCDEFGHJKLMNPQRSTUVWXYZ23456789"[b%32] for b in hmac.new(p.encode(),text.encode(),hashlib.sha256).digest()[:n])
s,d=req("POST","/api/familienzeit/konto-loeschen",{"kennung":kenn,"passwort":"X"*16,"pruefen":True}); check("Abgeleitet falsch: nichts", s==400)
s,d=req("POST","/api/familienzeit/konto-loeschen",{"code":kenn+pw}); check("Löschen im Web", s==200 and d.get("geloescht") is True)
s,_=req("GET",f"/api/collections/families/records/{fw['id']}",None,C); check("weitere Familie auch weg", s==404)
time.sleep(3.2)
s,_=req("POST","/api/collections/users/auth-with-password",{"identity":kenn.lower()+"@geraet.invalid","password":pw}); check("Konto weg", s==400)
s,_=req("GET",f"/api/collections/families/records/{fo['id']}",None,C); check("Familie weg", s==404)

# ---------- Ende-zu-Ende-Verschlüsselung (der Server sieht nur Geheimtext) ----------
import hashlib, hmac
V1,v1=user("v1"); V2,v2=user("v2"); VK,vk=user("vk")
s,fv=req("POST","/api/collections/families/records",{"name":"Tresor","owner":v1},V1); fvid=fv["id"]
s,iv=req("POST","/api/collections/invites/records",{"family":fvid,"role":"erwachsener"},V1); req("POST","/api/familienzeit/beitreten",{"code":iv["code"]},V2)
s,iv=req("POST","/api/collections/invites/records",{"family":fvid,"role":"kind"},V1); req("POST","/api/familienzeit/beitreten",{"code":iv["code"]},VK)
s,d=req("GET","/api/familienzeit/abgleich?v=2&nur=tresor",None,V1)
check("Tresor-Lage im Abgleich", s==200 and d.get("tresor",{}).get("id")=="" and d["tresor"]["alle"] is False and "events" in d and d["events"]==[])
s,d=req("GET","/api/familienzeit/abgleich",None,V1); check("alte App bekommt keine Tresor-Lage", s==200 and "tresor" not in d)
s,_=req("POST","/api/familienzeit/tresor/start",{"id":"0123456789abcdef"},V1); check("Start erst, wenn alle die neue App haben", s==409)
pubs={}
for t,i in ((V1,v1),(V2,v2),(VK,vk)):
    pubs[i]="PUB-"+i+"-"+"x"*80
    s,_=req("PATCH",f"/api/collections/users/records/{i}",{"pub":pubs[i]},t)
check("öffentlicher Schlüssel am Konto", me(V2).get("pub")==pubs[v2])
s,_=req("PATCH",f"/api/collections/families/records/{fvid}",{"schluessel":"0123456789abcdef"},V1); check("Kennung nicht direkt setzbar", s!=200)
s,_=req("POST","/api/familienzeit/tresor/start",{"id":"0123456789abcdef"},VK); check("Kind startet nicht", s==403)
s,ev0=req("POST","/api/collections/events/records",{"family":fvid,"title":"Vorher lesbar","start_at":"2026-12-20 10:00:00.000Z","end_at":"2026-12-20 11:00:00.000Z"},V2)
s,d=req("POST","/api/familienzeit/tresor/start",{"id":"0123456789abcdef"},V2); check("Start", s==200 and d.get("id")=="0123456789abcdef")
s,d=req("POST","/api/familienzeit/tresor/start",{"id":"fedcba9876543210"},V1); check("Start nur einmal (Kennung bleibt)", s==200 and d.get("id")=="0123456789abcdef")
s,d=req("GET","/api/familienzeit/abgleich?v=2&nur=tresor",None,V2); tl=d.get("tresor",{})
fp=lambda x: hashlib.sha256(x.encode()).hexdigest()[:16]
check("alle brauchen noch einen Schlüssel", tl.get("id")=="0123456789abcdef" and {f["user"] for f in tl.get("fehlen",[])}=={v1,v2,vk})
for i in (v1,v2,vk):
    s,_=req("POST","/api/collections/schluessel/records",{"family":fvid,"user":i,"art":"geraet","fuer":fp(pubs[i]),"inhalt":"EINGEPACKT-"+"y"*40},V2)
check("Schlüssel weitergeben (auch Kind)", s==200)
s,_=req("POST","/api/collections/schluessel/records",{"family":fvid,"user":v1,"art":"geraet","fuer":fp(pubs[v1]),"inhalt":"NOCHMAL-"+"y"*40},V2); check("doppelt abgelehnt", s==400)
s,_=req("POST","/api/collections/schluessel/records",{"family":fvid,"user":v1,"art":"code","fuer":"0123456789abcdef","inhalt":"CODE-"+"z"*40},V2); check("Code-Kopie nur fürs eigene Konto", s!=200)
s,_=req("POST","/api/collections/schluessel/records",{"family":fvid,"user":v2,"art":"code","fuer":"0123456789abcdef","inhalt":"CODE-"+"z"*40},V2); check("Code-Kopie anlegen", s==200)
s,_=req("POST","/api/collections/schluessel/records",{"family":fvid,"user":cid,"art":"geraet","fuer":"0123456789abcdef","inhalt":"X"*40},V2); check("kein Schlüssel für Fremde", s!=200)
s,d=req("GET","/api/familienzeit/abgleich?v=2&nur=tresor",None,V1); tl=d.get("tresor",{})
check("Lage: nichts fehlt, meine Kopie da", tl.get("fehlen")==[] and [m["art"] for m in tl.get("meine",[])]==["geraet"])
s,l=req("GET","/api/collections/schluessel/records",None,V1); check("Code-Kopie anderer unsichtbar", s==200 and all(x["art"]=="geraet" for x in l["items"]))
s,l=req("GET","/api/collections/schluessel/records",None,C); check("Fremde sehen keine Schlüssel", s==200 and l["totalItems"]==0)
s,_=req("POST","/api/collections/events/records",{"family":fvid,"title":"Lesbar"},V1); check("lesbarer Titel abgelehnt (423)", s==423)
s,_=req("POST","/api/collections/events/records",{"family":fvid,"title":"fz1:abc","start_at":"2026-12-20 10:00:00.000Z"},V1); check("lesbare Zeit abgelehnt", s==423)
s,ev=req("POST","/api/collections/events/records",{"family":fvid,"title":"fz1:abc","location":"","geheim":"fz1:zeiten"},V1); check("verschlüsselter Termin", s==200 and ev.get("start_at")=="" and ev.get("updated_by")==v1)
s,_=req("PATCH",f"/api/collections/events/records/{ev['id']}",{"note":"Klartext"},V1); check("lesbare Notiz abgelehnt", s==423)
s,_=req("PATCH",f"/api/collections/events/records/{ev['id']}",{"geteilt":"{}"},V1); check("lesbarer Verweis auf andere Gruppe abgelehnt", s==423)
s,x=req("PATCH",f"/api/collections/events/records/{ev['id']}",{"geteilt":"fz1:x"},V1); check("Verweis auf andere Gruppe verschlüsselt", s==200 and x.get("geteilt")=="fz1:x")
s,_=req("PATCH",f"/api/collections/events/records/{ev['id']}",{"deleted_at":"2026-12-17 08:00:00.000Z"},V1); check("Papierkorb geht weiter", s==200)
s,e2=req("PATCH",f"/api/collections/events/records/{ev0['id']}",{"title":"fz1:neu","location":"","note":"","geheim":"fz1:z","start_at":"","end_at":"","all_day":False,"repeat":"","repeat_until":"","skip_dates":None,"reminders":None,"time_zone":"","countdown":False},V1)
check("Umstellung: wer zuletzt geändert hat bleibt", s==200 and e2.get("updated_by")==v2 and e2.get("umgestellt") is True and e2.get("start_at")=="")
s,e3=req("PATCH",f"/api/collections/events/records/{ev0['id']}",{"title":"fz1:neu2"},V1); check("echte Änderung danach", s==200 and e3.get("updated_by")==v1 and e3.get("umgestellt") is False)
s,_=req("POST","/api/collections/shopping/records",{"family":fvid,"title":"Milch"},V1); check("Einkauf lesbar abgelehnt", s==423)
s,_=req("POST","/api/collections/shopping/records",{"family":fvid,"title":"fz1:milch","amount":"fz1:2l","note":"fz1:blau"},V1); check("Einkauf verschlüsselt, mit Notiz", s==200 and _.get("note")=="fz1:blau")
s,_=req("POST","/api/collections/shopping/records",{"family":fvid,"title":"fz1:milch","note":"die blaue"},V1); check("Notiz am Einkauf lesbar abgelehnt", s==423)
s,pl=req("GET","/api/collections/persons/records?perPage=50",None,V1); pv=pl["items"][0]
s,_=req("PATCH",f"/api/collections/persons/records/{pv['id']}",{"birthday":"2015-03-01 00:00:00.000Z"},V1); check("lesbarer Geburtstag abgelehnt", s==423)
s,_=req("PATCH",f"/api/collections/persons/records/{pv['id']}",{"name":"fz1:name","geheim":"fz1:geb","birthday":""},V1); check("Person verschlüsselt", s==200)
enc=b"FZ1\x00"+os.urandom(64); open("/tmp/f.bin","wb").write(enc)
fo2=json.loads(subprocess.run(["curl","-s","-X","PATCH","-H","Authorization: "+V1,"-F","photo=@/tmp/f.bin;type=application/octet-stream",B+f"/api/collections/persons/records/{pv['id']}"],capture_output=True,text=True).stdout or "{}")
check("verschlüsseltes Foto hochladen", bool(fo2.get("photo")))
# Abo-Link in verschlüsselter Familie: nur die Kopie des Handys
s,abv=req("POST","/api/familienzeit/abo",{"person":"","aktion":"holen"},V1)
s,icv,_,_=feed(abv["url"]); check("Abo ohne Kopie: nur ein Hinweis", s==200 and "BEGIN:VCALENDAR" in icv and "fz1:" not in icv and icv.count("BEGIN:VEVENT")==1 and "UID:wartet-" in icv)
s,d=req("GET","/api/familienzeit/abgleich?v=2&nur=tresor",None,V1); check("Abo in der Lage", d["tresor"]["abos"]==[{"person":"","stand":""}])
kopie={"personen":{pv["id"]:{"id":pv["id"],"name":"Lena","birthday":"2015-03-01 00:00:00.000Z"}},"termine":[{"id":"t1","title":"Turnen","start_at":"2026-12-20 15:00:00.000Z","end_at":"2026-12-20 16:00:00.000Z","all_day":False,"time_zone":"Europe/Berlin","persons":[pv["id"]],"location":"Halle; Eingang B, links","note":"","repeat":"","repeat_until":"","skip_dates":[]}]}
s,_=req("POST","/api/familienzeit/abo",{"person":"","aktion":"kopie","kopie":kopie,"stand":"abc"},V1); check("Abo-Kopie ablegen", s==200)
s,icv,_,_=feed(abv["url"]); check("Abo zeigt die Kopie", s==200 and "SUMMARY:Turnen" in icv and "Geburtstag Lena" in icv and "Tresor" in icv and "UID:wartet-" not in icv)
check("Strichpunkt und Komma maskiert", "LOCATION:Halle\\; Eingang B\\, links" in icv)
s,_=req("POST","/api/familienzeit/abo",{"person":"","aktion":"kopie","kopie":kopie},V2); check("Kopie nur für eigenen Link", s==404)
s,d=req("GET","/api/familienzeit/abgleich?v=2&nur=tresor",None,V1); check("Stand der Kopie", d["tresor"]["abos"][0]["stand"]=="abc")
# Link für eine Person: der Server behält nur, was der Link zeigt, auch wenn eine ältere App alles schickt
time.sleep(1)
s,abp=req("POST","/api/familienzeit/abo",{"person":pv["id"],"aktion":"holen"},V1)
voll={"personen":{**kopie["personen"],"oma":{"id":"oma","name":"Oma Erna","birthday":"1950-05-05 00:00:00.000Z"},"opa":{"id":"opa","name":"Opa Karl","birthday":"1948-04-04 00:00:00.000Z"}},
  "termine":[{**kopie["termine"][0],"picks_up":"oma"},{**kopie["termine"][0],"id":"t2","title":"Skat","persons":["opa"]}]}
s,_=req("POST","/api/familienzeit/abo",{"person":pv["id"],"aktion":"kopie","kopie":voll,"stand":"p1"},V1); check("Personen-Kopie ablegen", s==200)
s,icv,_,_=feed(abp["url"]); check("Personen-Link vollständig", s==200 and "SUMMARY:Turnen" in icv and "Holt ab: Oma Erna" in icv and "Geburtstag Lena" in icv)
check("Personen-Link ohne Fremdes", "Skat" not in icv and "Opa" not in icv and "Geburtstag Oma" not in icv)
s,icv,_,_=feed(abv["url"]); check("Familien-Link unverändert", s==200 and "SUMMARY:Turnen" in icv and "Geburtstag Lena" in icv)
s,_=req("POST","/api/familienzeit/abo",{"person":pv["id"],"aktion":"aus"},V1); check("Personen-Link aus", s==200)
# ---------- Abo-Links ohne lesbare Kopie (Migration 1700000021) ----------
import sqlite3
def geheimnis(g): return hashlib.sha256(("FamilienZeit-Abo-Kennung:"+g).encode()).hexdigest()
def zu(g, daten): # wie Abo.kt: AES-256-GCM, Schlüssel aus dem Geheimnis, Base64(Nonce + Geheimtext)
    js="""const c=require("crypto");const [g,t]=JSON.parse(require("fs").readFileSync(0,"utf8"));
const k=c.createHash("sha256").update("FamilienZeit-Abo-Schluessel:"+g).digest("hex").slice(0,32),n=c.randomBytes(12),x=c.createCipheriv("aes-256-gcm",k,n);
process.stdout.write(Buffer.concat([n,x.update(t,"utf8"),x.final(),x.getAuthTag()]).toString("base64"))"""
    return subprocess.run(["node","-e",js],input=json.dumps([g,json.dumps(daten)]),capture_output=True,text=True,check=True).stdout
def abos(tok): return req("GET","/api/familienzeit/abo?v=2",None,tok)[1]["abos"]
def abo(tok,aktion,**k): return req("POST","/api/familienzeit/abo",{"aktion":aktion,**k},tok)
def inDatei(text):
    """Steht der Text irgendwo in den Abo-Einträgen der Datenbank?"""
    if not os.environ.get("PB_DATEN"): return False
    with sqlite3.connect(f"file:{os.environ['PB_DATEN']}/data.db?mode=ro",uri=True) as db:
        return any(text in str(z) for z in db.execute("SELECT * FROM abos"))
time.sleep(1)
altG=abv["url"].split("/abo/")[1][:-4]; altId=abos(V1)[0]["id"]
check("Vorher: Geheimnis und Kopie lesbar", not os.environ.get("PB_DATEN") or (inDatei(altG) and inDatei("Halle")))
L1="fz1:"+"L"*60
s,_=abo(V1,"umstellen",id=altId,kennung=geheimnis("falsch"),link=L1,inhalt=zu(altG,kopie),stand="n1"); check("Umstellen nur mit passendem Geheimnis", s==400)
s,_=abo(V2,"umstellen",id=altId,kennung=geheimnis(altG),link=L1,inhalt=zu(altG,kopie),stand="n1"); check("Umstellen nur eigener Link", s==404)
s,_=abo(V1,"umstellen",id=altId,kennung=geheimnis(altG),link="{}",inhalt=zu(altG,kopie),stand="n1"); check("Geheimnis nie lesbar ablegen", s==400)
s,_=abo(V1,"umstellen",id=altId,kennung=geheimnis(altG),link=L1,inhalt=zu(altG,kopie),stand="n1"); check("Link umstellen", s==200)
s,icv,_,_=feed(abv["url"]); check("Bisherige Adresse läuft weiter", s==200 and "SUMMARY:Turnen" in icv and "Geburtstag Lena" in icv)
check("Datenbank: weder Geheimnis noch Termine", not inDatei(altG) and not inDatei("Turnen") and not inDatei("Halle") and not inDatei("Lena"))
s,_=abo(V1,"umstellen",id=altId,kennung=geheimnis(altG),link=L1,inhalt="",stand=""); s2,icv,_,_=feed(abv["url"]); check("Zweites Umstellen ändert nichts", s==200 and "SUMMARY:Turnen" in icv)
a=abos(V1); check("Liste ohne Adresse, mit verschlossenem Link", len(a)==1 and a[0].get("link")==L1 and "url" not in a[0] and a[0].get("bis")=="")
s,l=req("GET","/api/familienzeit/abo",None,V1); check("Ältere App bekommt einen Hinweis", "aktualisieren" in l["abos"][0]["url"])
s,d=req("GET","/api/familienzeit/abgleich?v=4&nur=tresor",None,V1); check("Lage: umgestellte getrennt", d["tresor"]["abos"]==[] and d["tresor"]["abosNeu"]==[{"id":altId,"person":"","stand":"n1","link":L1}])
time.sleep(1)
s,_=abo(V1,"kopie",person="",kopie=kopie); check("Keine lesbare Kopie mehr", s==404)
s,_=abo(V1,"holen",person=""); check("Neue App im Konto: keine lesbaren Links mehr", s==400)
kopie3=json.loads(json.dumps(kopie)); kopie3["termine"][0]["title"]="Klettern"
s,_=abo(V2,"inhalt",id=altId,inhalt=zu(altG,kopie3),stand="n2"); check("Fremde Kopie nicht ändern", s==404)
s,_=abo(V1,"inhalt",id=altId,inhalt=zu(altG,kopie3),stand="n2"); s2,icv,_,_=feed(abv["url"]); check("Kopie auffrischen", s==200 and "SUMMARY:Klettern" in icv)
g1,g2,g3=("a1"*20,"b2"*20,"c3"*20); url=lambda g: "x/abo/"+g+".ics"
bald=time.strftime("%Y-%m-%d %H:%M:%S.000Z",time.gmtime(time.time()+5*86400))
s,n1=abo(V1,"anlegen",person="",kennung=geheimnis(g1),link=L1,inhalt=zu(g1,kopie),stand="x",bis=bald); s2,n2=abo(V1,"anlegen",person="",kennung=geheimnis(g2),link=L1,inhalt=zu(g2,kopie),stand="x")
check("Zwei Links für dieselben Termine", s==200 and s2==200 and n1["id"]!=n2["id"])
s,icv,_,_=feed(url(g1)); check("Hinweis vor dem Ablauf", s==200 and "SUMMARY:Turnen" in icv and "UID:endet-" in icv)
s,icv,_,_=feed(url(g2)); check("Ohne Ablauf kein Hinweis", s==200 and "UID:endet-" not in icv)
s,_=abo(V1,"sperren",id=n2["id"]); s2,_,_,_=feed(url(g2)); s3,_,_,_=feed(url(g1)); check("Einzeln sperren", s==200 and s2==404 and s3==200)
time.sleep(1)
s,_=abo(V1,"ablauf",id=n1["id"],bis="2020-01-01 00:00:00.000Z"); check("Ablauf in der Vergangenheit abgelehnt", s==400)
s,_=abo(V1,"ablauf",id=n1["id"],bis=time.strftime("%Y-%m-%d %H:%M:%S.000Z",time.gmtime(time.time()+3))); time.sleep(4)
s2,icv,_,_=feed(url(g1)); check("Abgelaufen: nur ein Hinweis", s==200 and s2==200 and icv.count("BEGIN:VEVENT")==1 and "UID:abgelaufen-" in icv and "Turnen" not in icv)
s,d=req("GET","/api/familienzeit/abgleich?v=4&nur=tresor",None,V1); check("Abgelaufene bekommen keine Kopie", [x["id"] for x in d["tresor"]["abosNeu"]]==[altId])
s,_=abo(V1,"ablauf",id=n1["id"],bis=""); s2,icv,_,_=feed(url(g1)); check("Verlängern", s==200 and "SUMMARY:Turnen" in icv)
s,_=abo(V1,"erneuern",id=n1["id"],kennung=geheimnis(g3),link=L1,inhalt=zu(g3,kopie),stand="y"); s2,_,_,_=feed(url(g1)); s3,icv,_,_=feed(url(g3)); check("Neues Geheimnis, altes ungültig", s==200 and s2==404 and "SUMMARY:Turnen" in icv)
s,_=abo(C,"sperren",id=n1["id"]); check("Fremder sperrt nicht", s==404)
s,_=abo(V1,"sperren",id=n1["id"]); s2,_=abo(V1,"sperren",id=altId); check("Alle Links aus", s==200 and s2==200 and abos(V1)==[])
# ---------- Stufe 2: auch Personen, Fälligkeit, Tage und wer eingetragen hat ----------
fam2=lambda t: req("GET",f"/api/collections/families/records/{fvid}",None,t)[1].get("stufe")
s,tk0=req("POST","/api/collections/tasks/records",{"family":fvid,"title":"fz1:muell","persons":[pv["id"]],"due":"2026-12-20","repeat":"weekly","stars":2},V2); check("Stufe 1: Aufgabe mit lesbarem Tag", s==200 and tk0["created_by"]==v2)
s,d=req("GET","/api/familienzeit/abgleich?v=3&nur=tresor",None,V1); check("Stufe 2 wartet auf alle", d["tresor"].get("stufe")==1)
req("GET","/api/familienzeit/abgleich?v=3&nur=tresor",None,V2); req("GET","/api/familienzeit/abgleich?v=3&nur=tresor",None,VK)
s,d=req("GET","/api/familienzeit/abgleich?v=3&nur=tresor",None,V1); check("alte App (vor Kurzem) hält Stufe 2 auf", d["tresor"].get("stufe")==1 and me(V1).get("kann")==3 and me(V1).get("alt_zuletzt")!="")
s,_=req("PATCH",f"/api/collections/users/records/{v1}",{"alt_zuletzt":""},V1); check("alt_zuletzt setzt nur der Server", s!=200)
s,_=req("PATCH",f"/api/collections/families/records/{fvid}",{"stufe":2},V1); check("Stufe setzt nur der Server", s!=200)
if os.environ.get("PB_DATEN"): # zwei Tage vorspulen
    import sqlite3
    q=sqlite3.connect(os.environ["PB_DATEN"]+"/data.db",timeout=10); q.execute("UPDATE users SET alt_zuletzt='2026-01-01 00:00:00.000Z' WHERE alt_zuletzt!=''"); q.commit(); q.close()
    s,d=req("GET","/api/familienzeit/abgleich?v=3&nur=tresor",None,V1); check("Stufe 2 startet von selbst", d["tresor"].get("stufe")==2 and fam2(V1)==2)
    voll={"geheim":"fz1:b","offen":""}
    s,t2=req("PATCH",f"/api/collections/tasks/records/{tk0['id']}",{**voll,"persons":[],"due":"","repeat":"","mode":""},V1); check("Aufgabe umgestellt: nichts mehr lesbar", s==200 and t2["persons"]==[] and t2["due"]=="" and t2["created_by"]=="" and t2["stars"]==2)
    s,h2=req("POST","/api/collections/task_log/records",{"family":fvid,"task":tk0["id"],"person":"","day":"",**voll},V1); check("Haken verschlüsselt, Sterne vom Server", s==200 and h2["day"]=="" and h2["created_by"]=="" and h2["stars"]==2)
    s,hk=req("POST","/api/collections/task_log/records",{"family":fvid,"task":tk0["id"],"person":"","day":"",**voll},VK); check("Haken vom Kind bleibt zugeordnet", s==200 and hk["created_by"]==vk)
    s,_=req("DELETE",f"/api/collections/task_log/records/{h2['id']}",None,VK); check("Kind nimmt fremden Haken nicht zurück", s!=204 and s!=200)
    s,x=req("PATCH",f"/api/collections/task_log/records/{hk['id']}",voll,V1); check("Haken vom Kind umstellen: bleibt zugeordnet", s==200 and x["created_by"]==vk)
    s,_=req("PATCH",f"/api/collections/task_log/records/{hk['id']}",voll,VK); check("Kind ändert keine Haken", s!=200)
    s,_=req("PATCH",f"/api/collections/task_log/records/{hk['id']}",{"stars":5},V1); check("Sterne am Haken fest", s!=200)
    s,_=req("POST","/api/collections/task_log/records",{"family":fvid,"task":tk0["id"],"day":"morgen"},V1); check("falscher Tag weiter abgelehnt", s!=200)
    s,es=req("POST","/api/collections/meals/records",{"family":fvid,"title":"fz1:nudeln","day":"","slot":"",**voll},V1); check("Essen ohne lesbaren Tag", s==200 and es["day"]=="" and es["created_by"]=="")
    s,vo=req("POST","/api/collections/templates/records",{"family":fvid,"title":"fz1:turnen","start_time":"","duration_min":0,"all_day":False,"persons":[],"repeat":"","reminders":None,**voll},V1); check("Vorlage verschlüsselt", s==200)
    for c,t in (("shopping","fz1:milch"),("infos","fz1:arzt"),("notes","fz1:zettel")):
        s,x=req("POST",f"/api/collections/{c}/records",{"family":fvid,"title":t,**voll},V1); check(c+": wer eingetragen hat ist weg", s==200 and x["created_by"]=="")
    s,_=req("POST","/api/collections/infos/records",{"family":fvid,"title":"fz1:tuev","frist":"2027-03-31|42|24"},V1); check("lesbare Frist abgelehnt", s==423)
    s,x=req("POST","/api/collections/infos/records",{"family":fvid,"title":"fz1:tuev","frist":"fz1:x"},V1); check("Frist verschlüsselt", s==200 and x.get("frist")=="fz1:x")
    s,x=req("PATCH",f"/api/collections/shopping/records/{req('GET','/api/collections/shopping/records?filter='+urllib.parse.quote('created_by!=\"\"'),None,V1)[1]['items'][0]['id']}",{"done":True},V1); check("nur Abhaken lässt den Rest", s==200 and x["created_by"]==v1)
    s,t3=req("POST","/api/collections/events/records",{"family":fvid,"title":"fz1:abc","geheim":"fz1:z","geheim2":"fz1:p","persons":[],"brings":"","picks_up":"","offen":"","geaendert":"fz1:ich","sicht":"mit","sicht_mit":[next(x["id"] for x in pl["items"] if x["user"]==v1)]},V1)
    check("Termin Stufe 2: niemand lesbar, Sichtbarkeit bleibt beim Server", s==200 and t3["created_by"]=="" and t3["updated_by"]=="" and t3["sicht"]=="mit" and t3["sicht_von"]==v1)
    s,_=req("GET",f"/api/collections/events/records/{t3['id']}",None,V2); check("„Nur für …“ hält der Server weiter zurück", s==404)
    # ältere App in der Familie: nichts wird abgelehnt, nichts geht verloren
    s,x=req("PATCH",f"/api/collections/events/records/{ev['id']}",{"title":"fz1:abc","geheim":"fz1:z","geheim2":"fz1:p","persons":[],"brings":"","picks_up":"","offen":"","geaendert":"fz1:ich","umgestellt":True,"deleted_at":""},V1)
    s,x=req("PATCH",f"/api/collections/events/records/{ev['id']}",{"persons":[pv["id"]]},V2); check("ältere App ändert Personen: gemerkt", s==200 and x["offen"]=="persons" and x["persons"]==[pv["id"]] and x["geheim2"]=="fz1:p" and x["updated_by"]==v2 and x["geaendert"]=="")
    s,x=req("PATCH",f"/api/collections/events/records/{ev['id']}",{"picks_up":""},V2); check("auch Geleertes gemerkt", s==200 and x["offen"]=="persons,picks_up")
    s,x=req("PATCH",f"/api/collections/events/records/{ev['id']}",{"geheim2":"fz1:q","persons":[],"brings":"","picks_up":"","offen":"","geaendert":"fz1:er","umgestellt":True},V1); check("wieder verschlüsselt, kein Hinweis", s==200 and x["offen"]=="" and x["persons"]==[] and x["updated_by"]=="" and x["umgestellt"] is True)
    s,x=req("PATCH",f"/api/collections/events/records/{ev['id']}",{"title":"fz1:neu","geaendert":"fz1:ich"},V1); check("echte Änderung: Hinweis", s==200 and x["umgestellt"] is False and x["updated_by"]=="")
    s,x=req("PATCH",f"/api/collections/tasks/records/{tk0['id']}",{"due":"2026-12-24"},V2); check("ältere App ändert Aufgabe", s==200 and x["offen"]=="due" and x["due"]=="2026-12-24")
    s,d=req("GET","/api/familienzeit/abgleich?v=2",None,V2); check("ältere App gleicht weiter ab, Stufe bleibt", s==200 and d["tresor"]["stufe"]==2 and len(d["tasks"])==1 and fam2(V1)==2)
# Verlassen: Schlüssel weg
s,_=req("POST","/api/familienzeit/verlassen",None,V2)
s,l=req("GET","/api/collections/schluessel/records?perPage=50",None,V1); check("verlassen nimmt Schlüssel mit", s==200 and all(x["user"]!=v2 for x in l["items"]))
# Schlüsselwechsel nach dem Weggang
s,d=req("GET","/api/familienzeit/abgleich?v=2&nur=tresor",None,V1); check("Wechsel vorgemerkt", d["tresor"].get("wechsel") is True)
s,_=req("PATCH",f"/api/collections/families/records/{fvid}",{"wechsel":False},V1); check("Wechsel nicht direkt änderbar", s!=200)
s,_=req("POST","/api/familienzeit/tresor/wechsel",{"alt":"0123456789abcdef","neu":"1111222233334444"},VK); check("Kind wechselt nicht", s==403)
s,d=req("POST","/api/familienzeit/tresor/wechsel",{"alt":"ffffffffffffffff","neu":"1111222233334444"},V1); check("Wechsel nur mit aktuellem Schlüssel", s==200 and d.get("id")=="0123456789abcdef")
s,d=req("POST","/api/familienzeit/tresor/wechsel",{"alt":"0123456789abcdef","neu":"1111222233334444"},V1); check("Schlüssel gewechselt", s==200 and d.get("id")=="1111222233334444")
s,d=req("POST","/api/familienzeit/tresor/wechsel",{"alt":"1111222233334444","neu":"5555666677778888"},V1); check("nur einmal pro Weggang", s==200 and d.get("id")=="1111222233334444")
s,d=req("GET","/api/familienzeit/abgleich?v=2&nur=tresor",None,V1); tl=d["tresor"]
check("nach dem Wechsel: alte Schlüssel weg, alle brauchen den neuen", tl.get("wechsel") is False and tl.get("id")=="1111222233334444" and tl.get("meine")==[] and {f["user"] for f in tl["fehlen"]}=={v1,vk})
s,_=req("POST","/api/familienzeit/mitglied",{"user":vk,"aktion":"entfernen"},V1)
s,d=req("GET","/api/familienzeit/abgleich?v=2&nur=tresor",None,V1); check("Entfernen merkt Wechsel vor", d["tresor"].get("wechsel") is True)
s,d=req("GET","/api/familienzeit/abgleich?v=2&nur=tresor",None,VK); check("Entfernter sieht keine Lage mehr", "tresor" not in d or not d.get("tresor") or d["tresor"].get("id","")=="")
# Anmelde-Passwort: abgeleitet aus dem Code (gleich wie in der App)
Z="ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
def anmelde(pw): h=hmac.new(pw.encode(),b"anmelden",hashlib.sha256).digest(); return "".join(Z[b%32] for b in h[:16])
kenn2="QRSTUVWX"; pw2="ABCDEFGHJKLMNPQR"
time.sleep(3.2)
s,_=req("POST","/api/collections/users/records",{"email":kenn2.lower()+"@geraet.invalid","password":anmelde(pw2),"passwordConfirm":anmelde(pw2),"name":"Neu"})
s,d=req("POST","/api/familienzeit/konto-loeschen",{"code":kenn2+pw2,"pruefen":True}); check("Löschseite kennt abgeleitetes Passwort", s==200 and d.get("name")=="Neu")
s,d=req("POST","/api/familienzeit/konto-loeschen",{"kennung":kenn2,"passwort":ableiten(pw2,"anmelden",16),"pruefen":True}); check("Löschseite ohne den Code selbst", s==200 and d.get("name")=="Neu")

# ---------- Bildschirme (Web-Oberfläche) ----------
BA,ba=user("ba"); BX,bx=user("bx")
s,fb=req("POST","/api/collections/families/records",{"name":"Wand","owner":ba},BA); fbid=fb["id"]
s,ik=req("POST","/api/collections/invites/records",{"family":fbid,"role":"kind"},BA)
BK,bk=user("bk"); req("POST","/api/familienzeit/beitreten",{"code":ik["code"]},BK)
pubw="MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE"+"A"*52
s,_=req("POST","/api/collections/users/records",{"email":"x1@x.de","password":"geheim12345","passwordConfirm":"geheim12345","bildschirm":True}); check("niemand legt sich als Bildschirm an", s!=200)
s,_=req("POST","/api/collections/users/records",{"email":"x2@x.de","password":"geheim12345","passwordConfirm":"geheim12345","family":fbid}); check("niemand legt sich in eine Familie an", s!=200)
s,_=req("POST","/api/familienzeit/bildschirm/start",{"pub":"kurz"}); check("Start mit falschem Schlüssel abgelehnt", s==400)
s,st=req("POST","/api/familienzeit/bildschirm/start",{"pub":pubw,"geraet":"Chrome <b>Windows</b>"}); check("Bildschirm startet Kopplung", s==200 and len(st.get("code",""))==8 and len(st.get("abhol",""))==40)
s,d=req("POST","/api/familienzeit/bildschirm/abholen",{"code":st["code"],"abhol":st["abhol"]}); check("vor dem Koppeln: warten", s==202 and d.get("wartet") is True)
s,_=req("POST","/api/familienzeit/bildschirm/abholen",{"code":st["code"],"abhol":"falsch"}); check("Abholen mit falschem Geheimnis", s==404)
s,_=req("GET",f"/api/familienzeit/bildschirm/info?code={st['code']}",None,BK); check("Kind verbindet keinen Bildschirm", s==403)
s,_=req("GET",f"/api/familienzeit/bildschirm/info?code={st['code']}",None,BX); check("ohne Familie kein Bildschirm", s==403)
fp=hashlib.sha256(pubw.encode()).hexdigest()[:16]
s,inf=req("GET",f"/api/familienzeit/bildschirm/info?code={st['code'].lower()}",None,BA); check("Info zum Bildschirm", s==200 and inf.get("fp")==fp and "<" not in inf.get("geraet",""))
s,_=req("POST","/api/familienzeit/bildschirm/koppeln",{"code":st["code"],"fp":"0000000000000000","name":"Küche"},BA); check("falscher Fingerabdruck abgelehnt", s==400)
s,kp=req("POST","/api/familienzeit/bildschirm/koppeln",{"code":st["code"],"fp":fp,"name":"Küche","rolle":"erwachsener"},BA); check("Bildschirm verbinden", s==200 and kp.get("name")=="Küche")
s,_=req("POST","/api/familienzeit/bildschirm/koppeln",{"code":st["code"],"name":"Nochmal"},BA); check("Code nur einmal", s==404)
s,zg=req("POST","/api/familienzeit/bildschirm/abholen",{"code":st["code"],"abhol":st["abhol"]}); check("Zugang abholen", s==200 and zg.get("familie")=="Wand" and zg.get("rolle")=="erwachsener")
s,_=req("POST","/api/familienzeit/bildschirm/abholen",{"code":st["code"],"abhol":st["abhol"]}); check("Zugang nur einmal", s==404)
time.sleep(3.2)
s,au=req("POST","/api/collections/users/auth-with-password",{"identity":zg["email"],"password":zg["passwort"]}); W=au.get("token"); check("Bildschirm meldet sich an", s==200 and au["record"]["bildschirm"] is True and au["record"]["family"]==fbid)
s,d=req("GET","/api/familienzeit/abgleich?v=2",None,W); check("Bildschirm gleicht ab", s==200 and d["ich"]["family"]==fbid)
s,l=req("GET","/api/collections/persons/records?perPage=50",None,BA); check("Bildschirm bekommt keine Person", all(x["user"]!=kp["id"] for x in l["items"]))
s,ew=req("POST","/api/collections/events/records",{"family":fbid,"title":"Vom Bildschirm","start_at":"2026-12-20 15:00:00.000Z","end_at":"2026-12-20 16:00:00.000Z"},W); check("Bildschirm (ändern) trägt Termin ein", s==200 and ew.get("created_by")==kp["id"])
s,_=req("PATCH",f"/api/collections/users/records/{kp['id']}",{"bildschirm":False},W); check("Bildschirm-Merkmal fest", s!=200)
s,_=req("POST","/api/collections/families/records",{"name":"X"},W); check("Bildschirm gründet keine Familie", s!=200)
s,_=req("POST","/api/familienzeit/verlassen",None,W); check("Bildschirm verlässt nicht", s==400)
s,v=req("GET",f"/api/familienzeit/einladung/{ik['code']}"); 
s,i2=req("POST","/api/collections/invites/records",{"family":fbid,"role":"erwachsener"},BA)
s,v=req("GET",f"/api/familienzeit/einladung/{i2['code']}"); check("Einladung zählt Bildschirme nicht", v.get("mitglieder")==2)
s,st2=req("POST","/api/familienzeit/bildschirm/start",{"pub":pubw[:-1]+"B"}); s,kp2=req("POST","/api/familienzeit/bildschirm/koppeln",{"code":st2["code"],"name":"Wand","rolle":"kind"},BA)
s,zg2=req("POST","/api/familienzeit/bildschirm/abholen",{"code":st2["code"],"abhol":st2["abhol"]}); time.sleep(3.2)
s,au2=req("POST","/api/collections/users/auth-with-password",{"identity":zg2["email"],"password":zg2["passwort"]}); W2=au2.get("token")
s,_=req("POST","/api/collections/events/records",{"family":fbid,"title":"x","start_at":"2026-12-20 15:00:00.000Z","end_at":"2026-12-20 16:00:00.000Z"},W2); check("Bildschirm (nur ansehen) ändert nichts", s!=200)
s,_=req("POST","/api/familienzeit/bildschirm/trennen",{"user":kp["id"]},BK); check("Kind trennt nicht", s==403)
s,_=req("POST","/api/familienzeit/bildschirm/trennen",{"user":kp["id"]},BX); check("Fremder trennt nicht", s==403)
s,_=req("POST","/api/familienzeit/bildschirm/trennen",{"user":ba},BA); check("nur Bildschirme trennen", s==404)
s,_=req("POST","/api/familienzeit/bildschirm/trennen",{"user":kp["id"]},BA); check("Bildschirm trennen", s==200)
s,_=req("GET","/api/familienzeit/abgleich?v=2",None,W); check("getrennter Bildschirm kommt nicht mehr rein", s==401 or s==404)
s,_=req("POST","/api/familienzeit/bildschirm/trennen",{},W2); check("Bildschirm trennt sich selbst", s==200)
s,st3=req("POST","/api/familienzeit/bildschirm/start",{"pub":pubw}); s,kp3=req("POST","/api/familienzeit/bildschirm/koppeln",{"code":st3["code"],"name":"Flur"},BA)
s,_=req("DELETE",f"/api/collections/families/records/{fbid}",None,BA)
s,_=req("GET",f"/api/collections/users/records/{kp3['id']}",None,BA); check("Familie gelöscht: Bildschirm weg", s==404)
s,h=roh("/k/ABCD2345"); check("Seite zum QR-Code", s==200 and "ABCD" in h and "intent://k/ABCD2345" in h)
s,h=roh("/web/"); check("Web-Oberfläche", s==200 and "FamilienZeit" in h)
s,h=roh("/web/../lib.js"); check("Web ohne Ausbruch", s==404)

# ---------- Sperren und Entsperren (Migration 1700000023) ----------
SA,sa=user("sa"); SB,sb=user("sb"); SC,sc=user("sc"); SW,sw=user("sw")
s,fs=req("POST","/api/collections/families/records",{"name":"Sperre","owner":sa},SA); sfid=fs["id"]
def einladung(rolle="erwachsener",tok=None,fam=None): return req("POST","/api/collections/invites/records",{"family":fam or sfid,"role":rolle},tok or SA)[1]["code"]
def bei(code,tok): return req("POST","/api/familienzeit/beitreten",{"code":code},tok)
def verwalten(uid,aktion,tok=None): return req("POST","/api/familienzeit/mitglied",{"user":uid,"aktion":aktion},tok or SA)
def liste(tok=None): return req("GET","/api/familienzeit/sperren",None,tok or SA)
bei(einladung(),SB); bei(einladung("kind"),SC)
def person_von(uid): return [p for p in req("GET","/api/collections/persons/records?perPage=50",None,SA)[1]["items"] if p["user"]==uid]
pb=person_von(sb)[0]["id"]
# B verbindet einen Bildschirm, hat einen Abo-Link und einen privaten Termin
s,st=req("POST","/api/familienzeit/bildschirm/start",{"pub":pubw,"geraet":"Chrome"})
s,kb=req("POST","/api/familienzeit/bildschirm/koppeln",{"code":st["code"],"name":"PC von B","rolle":"erwachsener"},SB)
s,zg=req("POST","/api/familienzeit/bildschirm/abholen",{"code":st["code"],"abhol":st["abhol"]}); time.sleep(3.2)
s,au=req("POST","/api/collections/users/auth-with-password",{"identity":zg["email"],"password":zg["passwort"]}); SBW=au["token"]
s,ab=req("POST","/api/familienzeit/abo",{"person":"","aktion":"holen"},SB); ablink=ab["url"].split("/abo/")[1]
s,_=req("POST","/api/collections/events/records",{"family":sfid,"title":"Privat B","start_at":"2026-12-20 15:00:00.000Z","end_at":"2026-12-20 16:00:00.000Z","sicht":"ich"},SB)
check("Abo-Link von B geht", roh("/abo/"+ablink)[0]==200)
s,_=verwalten(sc,"sperren",SB); check("nur der Ersteller sperrt", s==403)
s,_=verwalten(sa,"sperren"); check("Ersteller sperrt sich nicht selbst", s==400)
s,_=verwalten(bid,"sperren"); check("Fremde lassen sich nicht sperren", s==404)
s,_=verwalten(kb["id"],"sperren"); check("Bildschirm sperren geht nicht einzeln", s==400)
s,_=verwalten(sb,"entsperren"); check("wer nicht gesperrt ist, lässt sich nicht entsperren", s==404)
s,_=verwalten(sb,"sperren"); check("B sperren", s==200)
r=me(SB); check("B ist draußen und erfährt es", r["family"]=="" and r["role"]=="" and r.get("gesperrt")==sfid)
s,d=req("GET","/api/familienzeit/abgleich?v=4",None,SB); check("B bekommt keine Daten", s==200 and d["ich"]["gesperrt"] is True and d["events"]==[] and d["persons"]==[])
s,l=req("GET","/api/collections/events/records",None,SB); check("B liest keine Termine", l.get("items")==[])
s,_=req("POST","/api/collections/events/records",{"family":sfid,"title":"x","start_at":"2026-12-20 15:00:00.000Z","end_at":"2026-12-20 16:00:00.000Z"},SB); check("B ändert nichts", s!=200)
s,d=req("GET","/api/familienzeit/abgleich?v=3",None,SBW); check("Bildschirm von B mitgesperrt", s==200 and d["ich"]["gesperrt"] is True and d["events"]==[])
check("Abo-Link von B ruht", roh("/abo/"+ablink)[0]==404)
check("Person von B bleibt, ohne Konto", person_von(sb)==[] and req("GET",f"/api/collections/persons/records/{pb}",None,SA)[0]==200)
s,d=liste(); check("Liste der Gesperrten", s==200 and [(x["user"],x["name"],x["role"],x["person"],x["bildschirme"]) for x in d["sperren"]]==[(sb,"sb","erwachsener",pb,1)])
check("Liste nur für den Ersteller", liste(SC)[0]==403 and liste(SB)[0]==403)
s,_=req("GET","/api/collections/sperren/records",None,SA); check("Sperren nicht direkt lesbar", s!=200)
s,_=req("PATCH",f"/api/collections/users/records/{sb}",{"family":sfid},SB); check("B holt sich nicht selbst zurück", s!=200)
c=einladung(); s,_=bei(c,SB); check("B kommt auch mit neuer Einladung nicht zurück", s==403)
# Zweites Konto desselben Handys (weitere Familie): auch nicht
SB2,sb2=user("sb2")
for i,(tok,h) in enumerate([(SB,""),(SB2,sb)]): req("POST","/api/familienzeit/geraet/neu",{"geraet":"handy-sperre-00000","name":"H","geheim":str(i)*40,"haupt":h},tok)
s,_=bei(c,SB2); check("auch nicht mit einem zweiten Konto auf demselben Handy", s==403)
s,_=bei(c,SW); check("die Einladung gilt für andere weiter", s==200)
# Entsperren: alles wie vorher, ohne Einladung
s,_=verwalten(sb,"entsperren",SW); check("nur der Ersteller entsperrt", s==403)
s,d=verwalten(sb,"entsperren"); check("B entsperren", s==200 and d["zurueck"] is True)
r=me(SB); check("B ist wieder da, gleiche Rolle", r["family"]==sfid and r["role"]=="erwachsener" and "gesperrt" not in r)
check("gleiche Person, keine zweite", [p["id"] for p in person_von(sb)]==[pb])
s,d=req("GET","/api/familienzeit/abgleich?v=4",None,SB); check("B sieht wieder alles, auch Privates", [x["title"] for x in d["events"]]==["Privat B"])
s,d=req("GET","/api/familienzeit/abgleich?v=3",None,SBW); check("Bildschirm geht wieder", d["ich"]["family"]==sfid and len(d["persons"])>=3)
check("Abo-Link geht wieder", roh("/abo/"+ablink)[0]==200)
check("niemand mehr gesperrt", liste()[1]["sperren"]==[])
# Kind sperren, es gründet inzwischen eine eigene Familie: nur die Sperre fällt weg
verwalten(sc,"sperren"); s,_=req("POST","/api/collections/families/records",{"name":"Eigene","owner":sc},SC); check("Gesperrte gründen eine eigene Familie", s==200)
s,d=verwalten(sc,"entsperren"); check("inzwischen woanders: nur Sperre weg", s==200 and d["zurueck"] is False and me(SC)["family"]!=sfid and liste()[1]["sperren"]==[])
# Andere Familie gelöscht: gesperrte Bildschirme bleiben. Konto des Gesperrten gelöscht: sie gehen mit
verwalten(sb,"sperren"); req("DELETE",f"/api/collections/families/records/{me(SC)['family']}",None,SC)
check("Bildschirm wartet weiter", req("GET","/api/familienzeit/abgleich?v=3",None,SBW)[0]==200)
s,_=req("DELETE",f"/api/collections/users/records/{sb}",None,SB); check("Gesperrter löscht sein Konto", s==204)
check("Sperre und Bildschirm sind mit weg", liste()[1]["sperren"]==[] and req("GET","/api/familienzeit/abgleich?v=3",None,SBW)[0]==401)
# Entfernen nimmt verbundene Bildschirme mit
s,st=req("POST","/api/familienzeit/bildschirm/start",{"pub":pubw,"geraet":"Chrome"})
s,kw=req("POST","/api/familienzeit/bildschirm/koppeln",{"code":st["code"],"name":"PC","rolle":"kind"},SW)
verwalten(sw,"entfernen"); check("Entfernen trennt die verbundenen Bildschirme", req("GET",f"/api/collections/users/records/{kw['id']}",None,SA)[0]==404)

# ---------- Beitritt bestätigen (Migration 1700000024) ----------
# Bis hier traten alle direkt bei: Die Ersteller hatten noch keine App, die bestätigen kann (v=5).
EA,ea=user("ea"); EB,eb=user("eb"); EC,ec=user("ec"); ED,ed=user("ed")
s,fe=req("POST","/api/collections/families/records",{"name":"Tür","owner":ea},EA); efid=fe["id"]
s,_=req("POST","/api/collections/events/records",{"family":efid,"title":"Geheim","start_at":"2026-12-20 15:00:00.000Z","end_at":"2026-12-20 16:00:00.000Z"},EA)
def ein(rolle="erwachsener"): return einladung(rolle,EA,efid)
def neu_bei(code,tok): return req("POST","/api/familienzeit/beitreten",{"code":code,"wartet":True},tok)
def tuer(uid,aktion,tok=None): return verwalten(uid,aktion,tok or EA)
def warten(tok=None): return req("GET","/api/familienzeit/abgleich?v=5",None,tok or EA)[1].get("beitritte")
check("Ab Werk wird gefragt, die alte App des Erstellers noch nicht", fe.get("beitritt_frei") is False and req("GET",f"/api/familienzeit/einladung/{ein()}")[1]["bestaetigen"] is False)
check("Ersteller hat die neue App", warten()==[])
c=ein("kind"); check("Vorschau sagt Bescheid", req("GET",f"/api/familienzeit/einladung/{c}")[1]["bestaetigen"] is True)
s,d=neu_bei(c,EB); check("B wartet", s==200 and d=={"family":"","wartet":True})
r=me(EB); check("B ist nicht in der Familie und weiß, worauf er wartet", r["family"]=="" and r["role"]=="" and r.get("wartet")==efid and r.get("wartet_name")=="Tür")
s,d=req("GET","/api/familienzeit/abgleich?v=5",None,EB); check("B bekommt keine Daten und keinen Schlüssel", s==200 and d["events"]==[] and d["persons"]==[] and "tresor" not in d and "beitritte" not in d)
s,l=req("GET","/api/collections/events/records",None,EB); s2,l2=req("GET","/api/collections/users/records",None,EB); check("B liest nichts aus der Familie", l.get("items")==[] and l2.get("totalItems")==1)
s,l=req("GET","/api/collections/users/records",None,EA); check("noch kein Mitglied, keine Person", l.get("totalItems")==1 and len(req("GET","/api/collections/persons/records",None,EA)[1]["items"])==1)
w=warten(); check("Ersteller sieht die Anfrage", [(x["user"],x["name"],x["role"]) for x in w]==[(eb,"eb","kind")])
s,d=req("GET","/api/familienzeit/beitritte",None,EA); check("Liste nur für den Ersteller", d.get("beitritte")==w and req("GET","/api/familienzeit/beitritte",None,EB)[0]==403)
s,_=neu_bei(c,EC); check("Code ist verbraucht", s==400)
s,d=neu_bei(c,EB); check("derselbe Code noch einmal: wartet weiter", s==200 and d.get("wartet") is True and len(warten())==1)
s,_=tuer(eb,"bestaetigen",EB); check("B bestätigt sich nicht selbst", s==403)
s,_=tuer(eb,"bestaetigen",SA); check("fremder Ersteller bestätigt nicht", s==404)
s,_=req("GET","/api/collections/beitritte/records",None,EA); check("Anfragen nicht direkt lesbar", s!=200)
s,_=req("PATCH",f"/api/collections/users/records/{eb}",{"family":efid},EB); check("B lässt sich nicht selbst herein", s!=200)
s,d=tuer(eb,"bestaetigen"); r=me(EB); check("B bestätigt, mit der Rolle aus der Einladung", s==200 and d["dabei"] is True and r["family"]==efid and r["role"]=="kind" and "wartet" not in r)
s,d=req("GET","/api/familienzeit/abgleich?v=5",None,EB); check("B sieht jetzt den Kalender", len(d["events"])==1 and any(x["user"]==eb for x in d["persons"]) and "beitritte" not in d)
s,d=neu_bei(c,EB); check("derselbe Code danach: schon dabei", s==200 and d["family"]==efid)
s,_=tuer(eb,"bestaetigen"); check("zweimal bestätigen geht nicht", s==404 and warten()==[])
# Ältere App beim Beitretenden: Auskunft als Fehlertext, danach klappt derselbe Code
c=ein(); s,d=bei(c,EC); check("ältere App erfährt, dass sie warten muss", s==409 and "ea" in d["message"] and "bestätigen" in d["message"] and len(warten())==1)
s,_=tuer(ec,"ablehnen"); r=me(EC); check("ablehnen", s==200 and r["family"]=="" and "wartet" not in r and warten()==[])
s,_=bei(c,EC); check("abgelehnt: der Code gilt nicht noch einmal", s==400)
c=ein(); bei(c,EC); tuer(ec,"bestaetigen"); s,d=bei(c,EC); check("ältere App nach dem Bestätigen", s==200 and d["family"]==efid)
s,_=tuer(ec,"entfernen"); s,_=bei(c,EC); check("Entfernte kommen mit dem alten Code nicht zurück", s==400)
# Zurückziehen, neue Anfrage ersetzt die alte, eigene Familie
neu_bei(ein(),ED); s,_=req("POST","/api/familienzeit/verlassen",{},ED); check("Anfrage zurückziehen", s==200 and warten()==[] and "wartet" not in me(ED))
neu_bei(ein(),ED); neu_bei(ein("kind"),ED); check("nur eine Anfrage je Konto, die neueste", [x["role"] for x in warten()]==["kind"])
s,fd=req("POST","/api/collections/families/records",{"name":"Eigene","owner":ed},ED); check("eigene Familie: Anfrage weg", s==200 and warten()==[])
# Abschalten kann es nur der Ersteller
s,_=req("PATCH",f"/api/collections/families/records/{efid}",{"beitritt_frei":True},EB); check("Mitglied schaltet nicht ab", s!=200)
s,x=req("PATCH",f"/api/collections/families/records/{efid}",{"beitritt_frei":True},EA); check("Ersteller schaltet ab", s==200 and x["beitritt_frei"] is True)
s,d=neu_bei(ein(),EC); check("dann ist man gleich drin", s==200 and d=={"family":efid} and me(EC)["family"]==efid)
# Bildschirme verbindet ein Mitglied selbst, sie warten nie
req("PATCH",f"/api/collections/families/records/{efid}",{"beitritt_frei":False},EA)
s,st=req("POST","/api/familienzeit/bildschirm/start",{"pub":pubw,"geraet":"Chrome"})
s,kb=req("POST","/api/familienzeit/bildschirm/koppeln",{"code":st["code"],"name":"Wand","rolle":"kind"},EA); check("Bildschirm ohne Bestätigung", s==200 and warten()==[] and req("GET",f"/api/collections/users/records/{kb['id']}",None,EA)[1]["family"]==efid)
# Wer wartet und sein Konto löscht, ist auch als Anfrage weg
EF,ef=user("ef"); neu_bei(ein(),EF); s,_=req("DELETE",f"/api/collections/users/records/{ef}",None,EF); check("Konto gelöscht: Anfrage weg", s==204 and warten()==[])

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
# ---------- Lieferung und Downloads (laden.pb.js) ----------
import hashlib as _h
def liefern(weg="", body=None, k=os.environ.get("ABRUF_TEST")):
    r=urllib.request.Request(B+"/api/familienzeit/lieferung"+weg, data=json.dumps(body).encode() if body else None, headers={"X-Forwarded-For":"10.9.0.1","Content-Type":"application/json", **({"X-Abruf":k} if k else {})})
    try:
        with urllib.request.urlopen(r) as x: return x.status, json.loads(x.read() or b"{}")
    except urllib.error.HTTPError as e: return e.code, {}
WO="https://release-assets.githubusercontent.com/gibtsnicht"
s,_=liefern(k=None); check("Lieferung ohne Schlüssel verboten", s==403)
s,_=liefern("/FamilienZeit.apk",{"url":WO,"groesse":300000,"sha256":"0"*64},k="falsch"); check("Liefern mit falschem Schlüssel verboten", s==403)
s,_=roh("/laden/server.tar.gz"); check("Server-Code nicht abrufbar", s==404)
s,_=roh("/laden/stand.json"); check("Nur bekannte Dateien abrufbar", s==404)
s,h=roh("/daten/ferien.json"); check("Freie Daten abrufbar", s==200 and h.startswith("{"))
if os.environ.get("ABRUF_TEST"):
    s,_=liefern("/gibtsnicht.zip",{"url":WO,"groesse":300000,"sha256":"0"*64}); check("Unbekannte Datei abgelehnt", s==400)
    for u in ("https://example.org/x","http://release-assets.githubusercontent.com/x","file:///etc/passwd","https://release-assets.githubusercontent.com.example.org/x"):
        s,_=liefern("/FamilienZeit.apk",{"url":u,"groesse":300000,"sha256":"0"*64}); check("Fremde Quelle abgelehnt: "+u, s==400)
    def geliefert(summe):
        # Im Test liegt die Datei schon im Eingang, als hätte der Server sie gerade geladen
        ein=os.path.join(os.environ["PB_DATEN"],"..","eingang"); os.makedirs(ein,exist_ok=True)
        open(f"{ein}/FamilienZeit.apk.{summe}","wb").write(ganz)
        return liefern("/FamilienZeit.apk",{"url":WO,"groesse":300000,"sha256":summe,"build":7})
    s,_=liefern("/FamilienZeit.apk",{"url":WO,"sha256":"0"*64,"groesse":10**10}); check("Zu große Datei abgelehnt", s==400)
    ganz=os.urandom(300_000)
    s,d=geliefert(_h.sha256(ganz).hexdigest()); check("APK geliefert", s==200 and d.get("fertig") is True)
    with urllib.request.urlopen(B+"/laden/FamilienZeit.apk") as x: check("APK abrufbar", x.read()==ganz)
    s,d=req("GET","/api/familienzeit/version"); check("Version der APK", d.get("build")==7)
    s,d=liefern("/FamilienZeit.apk",{"url":WO,"groesse":300000,"sha256":"1"*64,"build":8}); check("Laden beginnt", s==200 and d.get("fertig") is False)
    for _ in range(30):
        time.sleep(1); s,d=liefern("/FamilienZeit.apk",{"url":WO,"groesse":300000,"sha256":"1"*64,"build":8})
        if d.get("fehler"): break
    check("Fehler beim Laden wird gemeldet", bool(d.get("fehler")))
    s,d=req("GET","/api/familienzeit/version"); check("Alte APK bleibt bei Fehler", d.get("build")==7)
# ---------- Freigabe in Google Play (Hinweis in der App) ----------
def freigeben(build, k=os.environ.get("ABRUF_TEST")):
    r=urllib.request.Request(B+"/api/familienzeit/freigabe", data=json.dumps({"build":build}).encode(), headers={"X-Forwarded-For":"10.9.0.2","Content-Type":"application/json", **({"X-Abruf":k} if k else {})})
    try:
        with urllib.request.urlopen(r) as x: return x.status
    except urllib.error.HTTPError as e: return e.code
check("Freigabe ohne Schlüssel verboten", freigeben(9,None)==403)
check("Freigabe mit falschem Schlüssel verboten", freigeben(9,"falsch")==403)
if os.environ.get("ABRUF_TEST"):
    play=lambda: req("GET","/api/familienzeit/version")[1].get("play")
    PJ=os.path.join(os.environ["PB_DATEN"],"..","laden","play.json")
    def frueher(stunden):
        a=json.load(open(PJ))
        for f in a: f["seit"]-=stunden*3600
        json.dump(a,open(PJ,"w"))
    check("Freigabe ohne Version abgelehnt", freigeben(0)==400 and freigeben("x")==400)
    check("Freigabe gemeldet, noch kein Hinweis", freigeben(9)==200 and play()==0)
    frueher(17); check("Nach 17 Stunden noch kein Hinweis", play()==0)
    check("Erneut gemeldet, Wartezeit läuft weiter", freigeben(9)==200)
    frueher(2); check("Danach Hinweis auf 9", play()==9)
    check("Neuere Version wartet, 9 bleibt", freigeben(11)==200 and play()==9)
    frueher(19); check("Danach Hinweis auf 11", freigeben(11)==200 and play()==11)
    check("Ältere Einträge aufgeräumt", len(json.load(open(PJ)))==1)
    check("Zurückgezogene Version zählt nicht mehr", freigeben(10)==200 and play()==0)
    s,d=req("GET","/api/familienzeit/version"); check("APK-Version bleibt davon unberührt", d.get("build")==7)
# ---------- Meine Geräte: eigener Zugang pro Handy, abmelden, Code erneuern ----------
import hmac, hashlib, secrets
Z="ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
def ableiten(nachricht, pw, n):
    h=hmac.new(pw.encode(), nachricht.encode(), hashlib.sha256).hexdigest()
    return "".join(Z[int(h[i*2:i*2+2],16)%len(Z)] for i in range(n))
def code_konto(kennung, pw):
    time.sleep(3.2)
    req("POST","/api/collections/users/records",{"email":f"{kennung.lower()}@geraet.invalid","password":ableiten("anmelden",pw,16),"passwordConfirm":ableiten("anmelden",pw,16),"name":"Gerda"})
    s,d=req("POST","/api/collections/users/auth-with-password",{"identity":f"{kennung.lower()}@geraet.invalid","password":ableiten("anmelden",pw,16)})
    return d["token"], d["record"]["id"]
KEN="RENATE22"; PW="".join(secrets.choice(Z) for _ in range(16))
R1,rid=code_konto(KEN,PW)
# weitere Familie desselben Handys (abgeleitetes Konto, Platz 1)
w=ableiten("familie-1",PW,24); time.sleep(3.2)
req("POST","/api/collections/users/records",{"email":f"{w[:8].lower()}@geraet.invalid","password":w[8:],"passwordConfirm":w[8:]})
s,d=req("POST","/api/collections/users/auth-with-password",{"identity":f"{w[:8].lower()}@geraet.invalid","password":w[8:]}); W1,wid=d["token"],d["record"]["id"]
G1=secrets.token_hex(20); G2=secrets.token_hex(20)
s,g1=req("POST","/api/familienzeit/geraet/neu",{"geraet":"handy-eins-000000","name":"Handy 1","geheim":G1},R1); check("Gerät 1 anmelden", s==200 and g1.get("id"))
s,g2=req("POST","/api/familienzeit/geraet/neu",{"geraet":"handy-zwei-000000","name":"Handy 2","geheim":G2},R1); check("Gerät 2 anmelden", s==200)
G2W=secrets.token_hex(20)
s,g2w=req("POST","/api/familienzeit/geraet/neu",{"geraet":"handy-zwei-000000","name":"Handy 2","geheim":G2W,"haupt":rid},W1); check("Gerät 2 auch in weiterer Familie", s==200)
s,d=req("POST","/api/familienzeit/geraet/anmelden",{"id":g2["id"],"geheim":G2}); check("Mit Gerätezugang anmelden", s==200 and d["record"]["id"]==rid and d.get("token")); T2=d.get("token")
s,_=req("POST","/api/familienzeit/geraet/anmelden",{"id":g2["id"],"geheim":G1}); check("Falsches Geheimnis abgelehnt", s==404)
s,l=req("GET","/api/collections/geraete/records",None,R1); check("Meine Geräte: Liste ohne Geheimnis", s==200 and l["totalItems"]==3 and all("geheim" not in x for x in l["items"]))
s,l=req("GET","/api/collections/geraete/records",None,C); check("Fremde sehen keine Geräte", s==200 and l["totalItems"]==0)
s,_=req("POST","/api/familienzeit/geraet/abmelden",{"id":g2["id"]},C); check("Fremder meldet nicht ab", s==404)
s,d=req("POST","/api/familienzeit/geraet/abmelden",{"id":g2["id"]},R1); check("Handy 2 abmelden (mit weiterer Familie)", s==200 and d.get("abgemeldet")==2)
s,_=req("POST","/api/familienzeit/geraet/anmelden",{"id":g2["id"],"geheim":G2}); check("Abgemeldetes Handy kommt nicht mehr rein", s==404)
s,_=req("POST","/api/familienzeit/geraet/anmelden",{"id":g2w["id"],"geheim":G2W}); check("auch nicht in die weitere Familie", s==404)
s,_=req("POST","/api/collections/users/auth-refresh",None,T2); check("Alte Anmeldung ungültig", s!=200)
s,d=req("POST","/api/familienzeit/geraet/anmelden",{"id":g1["id"],"geheim":G1}); check("Handy 1 meldet sich neu an", s==200); R1=d.get("token")
PW2="".join(secrets.choice(Z) for _ in range(16))
A=lambda p: ableiten("anmelden",p,16)
def zug(p,n):
    z=ableiten(f"familie-{n}",p,24); return {"kennung":z[:8],"passwort":z[8:]}
WEITERE=[{"alt":zug(PW,n),"neu":zug(PW2,n)} for n in range(1,5)]
s,_=req("POST","/api/familienzeit/code-neu",{"alt":A(PW2),"neu":A(PW2),"weitere":WEITERE},R1); check("Code erneuern nur mit altem Code", s!=200)
s,d=req("POST","/api/familienzeit/code-neu",{"alt":A(PW),"neu":A(PW2),"weitere":WEITERE},R1); check("Code erneuern", s==200 and d["record"].get("code_stand")==1 and d.get("token")); R1=d.get("token")
s,_=req("POST","/api/collections/users/auth-with-password",{"identity":f"{KEN.lower()}@geraet.invalid","password":ableiten("anmelden",PW,16)}); check("Alter Code gilt nicht mehr", s!=200)
time.sleep(3.2)
s,_=req("POST","/api/collections/users/auth-with-password",{"identity":f"{KEN.lower()}@geraet.invalid","password":ableiten("anmelden",PW2,16)}); check("Neuer Code gilt", s==200)
w2=ableiten("familie-1",PW2,24); time.sleep(3.2)
s,d=req("POST","/api/collections/users/auth-with-password",{"identity":f"{w2[:8].lower()}@geraet.invalid","password":w2[8:]}); check("Weitere Familie hat neuen Zugang", s==200 and d["record"]["id"]==wid)
s,_=req("POST","/api/familienzeit/geraet/anmelden",{"id":g1["id"],"geheim":G1}); check("Handy 1 bleibt angemeldet", s==200)
s,_=req("PATCH",f"/api/collections/users/records/{rid}",{"code_stand":0},R1); check("code_stand nicht selbst setzen", s!=200)


# ---------- Schutz vor Überlastung (schutz.js, Migration 1700000020) ----------
# X-Forwarded-For setzt sonst Caddy: so zählt die Bremse wie bei Anfragen aus dem Internet, jede Adresse für sich.
def von(ip, m, p, body=None, tok=None, daten=None):
    r=urllib.request.Request(B+p, method=m, data=daten if daten is not None else json.dumps(body).encode() if body is not None else None, headers={"Content-Type":"application/json","X-Forwarded-For":ip, **({"Authorization":tok} if tok else {})})
    try:
        with urllib.request.urlopen(r) as x: return x.status, json.loads(x.read() or b"{}")
    except urllib.error.URLError as e:
        if not isinstance(e, urllib.error.HTTPError): return 413, {} # Server legt bei zu Großem gleich auf
        roh_=e.read()
        try: return e.code, json.loads(roh_)
        except ValueError: return e.code, {}
def konto(ip, name):
    p="geheim12345"; s,d=von(ip,"POST","/api/collections/users/records",{"email":f"{name}@schutz.de","password":p,"passwordConfirm":p,"name":name})
    if s!=200: return s,None,None
    s,d=von(ip,"POST","/api/collections/users/auth-with-password",{"identity":f"{name}@schutz.de","password":p}); return s,d.get("token"),d.get("record",{}).get("id")
for w in ("/_/","/api/settings","/api/logs","/api/backups","/api/crons","/api/realtime","/api/collections","/api/collections/_superusers/records","/api/collections/users/auth-methods"):
    s,_=von("10.1.0.1","GET",w); check("von außen zu: "+w, s==404)
for w in ("_superusers/auth-with-password","users/request-password-reset","users/request-verification","users/request-otp","users/auth-with-oauth2"):
    s,_=von("10.1.0.1","POST","/api/collections/"+w,{"email":"a@x.de","identity":"a@x.de","password":"x"}); check("von außen zu: "+w, s==404)
for w in ("/api/health","/api/familienzeit/lage"):
    s,d=von("10.1.0.1","GET",w); check("von außen offen: "+w, s==200)
check("Lage meldet Platz", d.get("platz") in ("ok","knapp","voll"))
s,_=von("10.1.0.2","POST","/api/familienzeit/konto-loeschen",daten=b'{"x":"'+b"y"*100_000+b'"}'); check("Große Anfrage ohne Konto abgelehnt", s==413)
# Einladungscodes raten: nach 30 falschen ist der Anschluss für eine Stunde draußen, andere merken nichts
s,RT,_=konto("10.1.0.5","raten"); erg=[]
c=ein()
for i in range(32):
    falsch="".join("ABCDEFGH"[(i>>(3*k))%8] for k in range(8))
    erg.append((von("10.1.0.5","GET","/api/familienzeit/einladung/"+falsch) if i%2 else von("10.1.0.5","POST","/api/familienzeit/beitreten",{"code":falsch,"wartet":True},RT))[0])
check("Codes raten gebremst", 429 not in erg[:30] and erg[30:]==[429,429])
s1,_=von("10.1.0.5","POST","/api/familienzeit/beitreten",{"code":c,"wartet":True},RT); s2,_=von("10.1.0.6","GET","/api/familienzeit/einladung/"+c); check("auch ein Treffer nützt dann nichts, andere merken nichts", s1==429 and s2==200)
# Höchstens 10 offene Anfragen je Familie, die elfte verbraucht ihre Einladung nicht
viele=[]
for i in range(11):
    c=ein(); s,t,u=konto(f"10.1.1.{i}",f"viele{i}"); viele.append((c,t,u,von(f"10.1.1.{i}","POST","/api/familienzeit/beitreten",{"code":c,"wartet":True},t)[0]))
check("höchstens 10 offene Anfragen", [x[3] for x in viele]==[200]*10+[400] and len(warten())==10)
tuer(viele[0][2],"ablehnen"); s,_=von("10.1.1.10","POST","/api/familienzeit/beitreten",{"code":viele[10][0],"wartet":True},viele[10][1]); check("danach geht die Einladung noch", s==200)
# Massenhaft Konten von einem Anschluss: Schluss nach 100 in 10 Minuten (in Schüben wegen der kurzen Bremse), andere merken nichts
erg=[]
for i in range(106):
    if i and i%18==0: time.sleep(5.1)
    erg.append(von("10.1.0.3","POST","/api/collections/users/records",{"email":f"flut{i}@schutz.de","password":"geheim12345","passwordConfirm":"geheim12345"})[0])
check("Konten-Flut gebremst", erg.count(200)==100 and erg[-1]==429)
s,G,gid=konto("10.1.0.4","g"); check("anderer Anschluss bekommt sein Konto", s==200)
# Große Familie im selben WLAN: 12 Handys gleichen gleichzeitig 10-mal ab, nichts wird gebremst
s,fg=von("10.1.0.4","POST","/api/collections/families/records",{"name":"Groß","owner":gid},G)
from concurrent.futures import ThreadPoolExecutor
with ThreadPoolExecutor(12) as ex: st=list(ex.map(lambda i: von("10.1.0.4","GET","/api/familienzeit/abgleich?v=3",None,G)[0], range(120)))
check("12 Handys im selben WLAN", set(st)=={200})
# Datenflut in eine Familie: irgendwann ist sie voll (507, die App behält die Änderung), Kleines und Löschen geht weiter
gross={"family":fg["id"],"title":"x","note":"n"*6000,"location":"o"*2000,"geheim":"g"*30000,"geheim2":"h"*10000}
st=[]; letzte=None
for i in range(24):
    s,b=von(f"10.1.1.{i}","POST","/api/batch",{"requests":[{"method":"POST","url":"/api/collections/events/records","body":gross}]*50},G); st.append(s)
    if s==200: letzte=b[0]["body"]["id"]
s,_=von("10.1.2.1","POST","/api/collections/events/records",{"family":fg["id"],"title":"noch einer"},G); check("Volle Familie nimmt nichts mehr", s==507 and 200 in st and st[-1]!=200)
s,_=von("10.1.2.1","PATCH",f"/api/collections/events/records/{letzte}",{"title":"klein"},G); check("Volle Familie: Ändern geht", s==200)
s,_=von("10.1.2.1","DELETE",f"/api/collections/events/records/{letzte}",None,G); check("Volle Familie: Löschen geht", s==204)
s,_=von("10.1.2.1","POST","/api/batch",daten=b"{"+b" "*9_000_000+b"}",tok=G); check("Riesige Anfrage abgelehnt", s==413)
# Drei große Anfragen kommen nur halb an und halten ihre Plätze, die vierte wird abgewiesen (hängt so nicht vom Tempo des Rechners ab)
import http.client
voll=json.dumps({"requests":[{"method":"POST","url":"/api/collections/events/records","body":gross}]*50}).encode()
def anfangen(ip):
    c=http.client.HTTPConnection(urllib.parse.urlparse(B).netloc, timeout=60); c.putrequest("POST","/api/batch")
    for k,w in {"Content-Type":"application/json","Content-Length":str(len(voll)),"X-Forwarded-For":ip,"Authorization":G}.items(): c.putheader(k,w)
    c.endheaders(); c.send(voll[:1000]); return c
halb=[anfangen(f"10.1.3.{i}") for i in range(3)]
time.sleep(1)
# Auch die vierte nur halb: Der Server legt nach der Absage gleich auf, beim Weitersenden ginge die Antwort manchmal verloren
c=anfangen("10.1.3.9"); check("Viele große Anfragen zugleich gebremst", c.getresponse().status==503); c.close()
st=[]
for c in halb: c.send(voll[1000:]); st.append(c.getresponse().status); c.close()
check("die ersten drei laufen durch", 503 not in st)
s,_=von("10.1.2.2","POST","/api/batch",{"requests":[{"method":"POST","url":"/api/collections/events/records","body":gross}]*50},G); check("danach geht es weiter", s!=503)
s,H,hid=konto("10.1.0.5","h"); s,fh=von("10.1.0.5","POST","/api/collections/families/records",{"name":"Nachbarn","owner":hid},H)
s,_=von("10.1.0.5","POST","/api/collections/events/records",{"family":fh["id"],"title":"Turnen"},H); check("Andere Familien unberührt", s==200)

# ---------- „Wer kommt?“: Zusagen und Abstimmungen, auch per Link ohne Konto (umfrage.pb.js) ----------
UT="/api/familienzeit/umfragen"; GAST="/api/familienzeit/umfrage/"; FZ="fz1:"+"A"*60; UK="ab"*32; UID="umfragetest0001"
s,W,wwid=konto("10.2.0.1","wk1"); s,fw=von("10.2.0.1","POST","/api/collections/families/records",{"name":"Umfrage","owner":wwid},W)
s,WK,wkid=konto("10.2.0.2","wk2"); s,iv=von("10.2.0.1","POST","/api/collections/invites/records",{"family":fw["id"],"role":"kind"},W); von("10.2.0.2","POST","/api/familienzeit/beitreten",{"code":iv["code"]},WK)
s,te=von("10.2.0.1","POST","/api/collections/events/records",{"family":fw["id"],"title":"Grillen","start_at":"2027-06-14 15:00:00.000Z","end_at":"2027-06-14 16:00:00.000Z"},W)
def um(body,tok=W,ip="10.2.0.1"): return von(ip,"POST",UT,body,tok)
neu_={"aktion":"anlegen","id":UID,"event":te["id"],"kennung":UK,"link":FZ,"inhalt":FZ,"bis":"2027-08-01 00:00:00.000Z"}
s,l=von("10.2.0.1","GET","/api/familienzeit/abgleich?v=4",None,W); check("Abgleich kennt Umfragen", "umfragen" in l.get("kann",[]) and l.get("umfragen")=="")
s,_=um(neu_,WK,"10.2.0.2"); check("Kind legt keine Umfrage an", s==403)
s,_=um(neu_,H); check("Fremde Familie legt nichts am Termin an", s==404)
s,_=um({**neu_,"inhalt":"Grillen am Samstag"}); check("Umfrage nur verschlossen", s==400)
s,_=um({**neu_,"bis":"2020-01-01 00:00:00.000Z"}); check("Umfrage braucht ein Ende", s==400)
s,_=um(neu_); check("Umfrage anlegen", s==200)
s,l=von("10.2.0.1","GET","/api/familienzeit/abgleich?v=4",None,W); st1=l.get("umfragen"); check("Abgleich meldet Umfrage", bool(st1))
s,_=von("10.2.1.1","GET",GAST+UK); check("Link gilt erst nach der Freigabe", s==404)
s,_=von("10.2.1.1","POST",GAST+UK,{"schein":"s"*32,"inhalt":FZ}); check("Ohne Freigabe keine Antwort", s==404)
s,_=um({"aktion":"aendern","id":UID,"aussen":True},WK,"10.2.0.2"); check("Kind gibt nichts frei", s==403)
s,_=um({"aktion":"aendern","id":UID,"aussen":True}); check("Link freigeben", s==200)
s,g=von("10.2.1.1","GET",GAST+UK); check("Gast sieht nur die verschlossene Frage", s==200 and g["inhalt"]==FZ and set(g)=={"id","inhalt","beendet","zeigen","bis","antworten"})
s,_=von("10.2.1.1","GET",GAST+"cd"*32); check("Falscher Link", s==404)
s,_=von("10.2.1.1","POST",GAST+UK,{"schein":"s"*32,"inhalt":FZ}); check("Gast antwortet", s==200)
s,_=von("10.2.1.1","POST",GAST+UK,{"schein":"s"*32,"inhalt":FZ+"B"}); s2,_=um({"aktion":"antworten","id":UID,"inhalt":FZ},WK,"10.2.0.2"); check("Gast ändert, Kind antwortet", s==200 and s2==200)
s,l=von("10.2.0.1","GET",UT,None,W); an=l["umfragen"][0]["antworten"]; check("Familie sieht beide Antworten", len(an)==2 and {a["user"] for a in an}=={"",wkid} and an[0]["inhalt"]==FZ+"B" and "schein" not in an[0])
s,l=von("10.2.0.1","GET","/api/familienzeit/abgleich?v=4",None,W); check("Abgleich meldet neue Antwort", l.get("umfragen")!=st1)
s,g=von("10.2.1.1","GET",GAST+UK); check("Gast sieht andere Antworten nicht", g["antworten"]==[])
s,_=um({"aktion":"aendern","id":UID,"zeigen":True}); check("Antworten nicht nachträglich offenlegen", s==400)
von("10.2.1.1","POST",GAST+UK,{"schein":"s"*32,"inhalt":""}); um({"aktion":"aendern","id":UID,"zeigen":True}); von("10.2.1.1","POST",GAST+UK,{"schein":"s"*32,"inhalt":FZ}); s,g=von("10.2.1.1","GET",GAST+UK); check("Gast sieht sie nach Freigabe, ohne Konten", len(g["antworten"])==2 and all(isinstance(a,str) for a in g["antworten"]))
s,_=von("10.2.1.1","POST",GAST+UK,{"schein":"t"*32,"inhalt":"Hallo"}); check("Gast schickt nichts Lesbares", s==400)
s,_=von("10.2.1.1","POST",GAST+UK,{"schein":"t"*32,"inhalt":"fz1:"+"A"*1600}); check("Gast schickt nichts Großes", s==400)
s,_=von("10.2.1.1","POST",GAST+UK,{"schein":"kurz","inhalt":FZ}); check("Gast braucht einen Schein", s==400)
s,l=von("10.2.0.5","GET",UT,None,H); check("Fremde Familie sieht keine Umfrage", l.get("umfragen")==[])
s,_=um({"aktion":"loeschen","id":UID},H); check("Fremde Familie löscht nichts", s==404)
for n in ("umfragen","umfrage_antworten"):
    s,_=von("10.2.0.1","GET",f"/api/collections/{n}/records",None,W); check(f"{n} nicht direkt lesbar", s in (400,403,404))
st=[von(f"10.2.2.{i//40}","POST",GAST+UK,{"schein":f"{i:032d}","inhalt":FZ})[0] for i in range(110)]; check("Höchstens 100 Antworten pro Link", st.count(200)==98 and st[-1]==400)
s,l=von("10.2.0.1","GET",UT,None,W); an=l["umfragen"][0]["antworten"]
s,_=um({"aktion":"antwort_weg","id":UID,"antwort":an[-1]["id"]}); s2,l=von("10.2.0.1","GET",UT,None,W); check("Antwort eines Gastes löschen", s==200 and len(l["umfragen"][0]["antworten"])==99)
st=[von("10.2.3.1","GET",GAST+"cd"*32)[0] for i in range(70)]; check("Raten am Link wird gebremst", 429 in st)
um({"aktion":"aendern","id":UID,"beendet":True}); s,_=von("10.2.1.1","POST",GAST+UK,{"schein":"s"*32,"inhalt":FZ}); s2,_=um({"aktion":"antworten","id":UID,"inhalt":FZ}); check("Beendet: keine Antworten mehr", s==400 and s2==400)
s,_=von("10.2.1.1","POST",GAST+UK,{"schein":"s"*32,"inhalt":""}); check("Gast löscht seine Antwort, auch wenn beendet", s==200)
s,_=von("10.2.0.1","PATCH",f"/api/collections/events/records/{te['id']}",{"sicht":"ich"},W); s,l=von("10.2.0.2","GET",UT,None,WK); s2,_=um({"aktion":"antworten","id":UID,"inhalt":FZ},WK,"10.2.0.2"); check("Verborgener Termin: Umfrage auch verborgen", l.get("umfragen")==[] and s2==404)
um({"aktion":"aendern","id":UID,"aussen":False}); s,_=von("10.2.1.1","GET",GAST+UK); check("Link abgeschaltet", s==404)
um({"aktion":"aendern","id":UID,"aussen":True}); von("10.2.0.1","PATCH",f"/api/collections/events/records/{te['id']}",{"deleted_at":"2026-12-28 12:00:00.000Z"},W); s,_=von("10.2.1.1","GET",GAST+UK); check("Termin im Papierkorb: Link gilt nicht", s==404)
s,_=von("10.2.0.1","DELETE",f"/api/collections/events/records/{te['id']}",None,W); s2,l=von("10.2.0.1","GET","/api/familienzeit/abgleich?v=4",None,W); check("Termin weg: Umfrage und Antworten weg", s==204 and l.get("umfragen")=="")
s,_=um({**neu_,"id":"umfragetest0002","event":""}); s2,l=von("10.2.0.2","GET",UT,None,WK); check("Abstimmung ohne Termin", s==200 and [u["event"] for u in l["umfragen"]]==[""])
s,_=um({"aktion":"antworten","id":"umfragetest0002","inhalt":FZ},WK,"10.2.0.2"); s2,_=von("10.2.0.1","POST","/api/familienzeit/mitglied",{"user":wkid,"aktion":"sperren"},W); s3,l=von("10.2.0.2","GET",UT,None,WK); check("Gesperrte sehen keine Umfragen", s==200 and s2==200 and l.get("umfragen")==[] and l.get("stand")=="")
s,_=um({"aktion":"antworten","id":"umfragetest0002","inhalt":FZ},WK,"10.2.0.2"); s2,l=von("10.2.0.1","GET",UT,None,W); check("Gesperrte antworten nicht, ihre Antwort ist weg", s==400 and l["umfragen"][0]["antworten"]==[])
# Anonym: Stimmen ohne Konto, Zeit und Kennung, Ergebnis erst ab 3, nur eine Stimme pro Mitglied
AID="umfragetest0003"; AK="ef"*32; X=lambda c:"fz1:"+c*60
s,WB,wbid=konto("10.2.0.3","wk3"); s,iv=von("10.2.0.1","POST","/api/collections/invites/records",{"family":fw["id"],"role":"erwachsener"},W); von("10.2.0.3","POST","/api/familienzeit/beitreten",{"code":iv["code"]},WB)
s,_=um({**neu_,"id":AID,"event":"","kennung":AK,"aussen":True,"zeigen":True,"anonym":True}); check("Anonyme Abstimmung anlegen", s==200)
def anon(tok=W,ip="10.2.0.1",v="?v=2"): return next((u for u in von(ip,"GET",UT+v,None,tok)[1]["umfragen"] if u["id"]==AID),None)
check("Ältere Apps bekommen anonyme Abstimmungen nicht", anon(v="") is None and anon() is not None)
s,_=um({"aktion":"antworten","id":AID,"inhalt":X("A")}); check("Anonym nur mit Schein", s==400)
s,_=um({"aktion":"antworten","id":AID,"inhalt":X("A"),"schein":"a"*32}); a1=anon(); b1=anon(WB,"10.2.0.3"); check("Eine Stimme: nur die Zahl, kein Inhalt", s==200 and a1["antworten"]==[] and a1["stimmen"]==1 and a1["gestimmt"] is True and b1["gestimmt"] is False)
s,_=um({"aktion":"antworten","id":AID,"inhalt":X("B"),"schein":"b"*32}); check("Kein zweites Mal mit neuem Schein", s==400 and anon()["stimmen"]==1)
s,_=um({"aktion":"antworten","id":AID,"inhalt":X("C"),"schein":"a"*32},WB,"10.2.0.3"); check("Fremder Schein ändert nichts", s==400)
s,_=um({"aktion":"antworten","id":AID,"inhalt":X("D"),"schein":"a"*32}); s2,_=um({"aktion":"antworten","id":AID,"inhalt":X("C"),"schein":"c"*32},WB,"10.2.0.3"); s3,g=von("10.2.1.1","GET",GAST+AK); check("Ändern mit eigenem Schein, Gast sieht nur die Zahl", s==200 and s2==200 and g["anonym"] is True and g["stimmen"]==2 and g["antworten"]==[])
s,_=von("10.2.1.1","POST",GAST+AK,{"schein":"g"*32,"inhalt":X("B")}); a1=anon(); s2,g=von("10.2.1.1","GET",GAST+AK); check("Ab 3 Stimmen das Ergebnis, ohne wer und wann", a1["antworten"]==[{"inhalt":X(c)} for c in "BCD"] and g["antworten"]==[X(c) for c in "BCD"] and "schein" not in json.dumps(a1) and wbid not in json.dumps(a1))
if os.environ.get("PB_DATEN"):
    with sqlite3.connect(f"file:{os.environ['PB_DATEN']}/data.db?mode=ro",uri=True) as db:
        z=db.execute("SELECT user,created,updated FROM umfrage_antworten WHERE umfrage=?",(AID,)).fetchall(); w=db.execute("SELECT gestimmt,created FROM umfragen WHERE id=?",(AID,)).fetchone()
        check("Auch in der Datenbank ohne Konto und Zeit", len(z)==3 and all(r==("",w[1],w[1]) for r in z) and w[0]==",".join(sorted([wwid,wbid])))
s,_=um({"aktion":"antwort_weg","id":AID,"antwort":"x"*15}); s2,_=um({"aktion":"aendern","id":AID,"anonym":False}); check("Anonym bleibt anonym", s==400 and anon()["anonym"] is True)
s,_=um({"aktion":"antworten","id":AID,"inhalt":"","schein":"a"*32}); a1=anon(); s2,_=um({"aktion":"antworten","id":AID,"inhalt":X("E"),"schein":"e"*32}); check("Stimme zurückziehen und neu abstimmen", s==200 and a1["stimmen"]==2 and a1["gestimmt"] is False and s2==200 and anon()["stimmen"]==3)
# ---------- Kopfzeilen, Skripte nur mit Einmal-Kennung, Abgewehrtes wird gezählt ----------
def kopf(p):
    try:
        with urllib.request.urlopen(B+p) as x: return x.headers, x.read().decode()
    except urllib.error.HTTPError as e: return e.headers, e.read().decode()
import re
for p in ("/e/ZZZZZZZZ","/k/ZZZZZZZZ","/konto-loeschen"):
    k1,h1=kopf(p); k2,_=kopf(p); n=re.search(r"script-src 'nonce-(\w{24})'",k1["Content-Security-Policy"] or "")
    check(f"{p}: nur das eigene Skript läuft", bool(n) and h1.count("<script")==1 and f'<script nonce="{n[1]}">' in h1 and n[1] not in k2["Content-Security-Policy"])
k1,_=kopf("/web/"); check("Kopfzeilen zum Schutz", all(k1[x] for x in ("Strict-Transport-Security","X-Content-Type-Options","X-Frame-Options","Referrer-Policy","Permissions-Policy")) and "'unsafe-inline'" not in k1["Content-Security-Policy"].split("script-src")[1].split(";")[0])
s,_=req("GET","/api/collections/persons/records?filter="+urllib.parse.quote("family.abos_via_family.id != ''"),None,W); check("Filter verraten nichts aus gesperrten Sammlungen", s==400)
if os.environ.get("PB_DATEN"):
    s,_=von("10.2.3.1","POST","/api/familienzeit/geraet/anmelden",{"id":"x"*15,"geheim":"y"}); s2,_=von("10.2.3.1","GET","/api/settings"); check("Abgelehnte Anmeldung und gesperrter Weg", s==404 and s2==404)
    warte=time.time()+75; z={}
    while True:
        try: z=next(reversed(json.load(open(os.environ["PB_DATEN"]+"/auffaellig.json")).values()))
        except (OSError,ValueError,StopIteration): pass
        if z.get("anmeldungen") and z.get("wege") or time.time()>warte: break
        time.sleep(5)
    check(f"Abgewehrtes gezählt, ohne Adressen {z}", z.get("anmeldungen",0)>0 and z.get("wege",0)>0 and "10.2." not in open(os.environ["PB_DATEN"]+"/auffaellig.json").read())

s,h=roh("/u"); check("Seite für Gäste", s==200 and "umfrage.js" in h)

print("ALLES OK" if ok else "FEHLER"); sys.exit(0 if ok else 1)
