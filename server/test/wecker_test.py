# Prüft die Sofort-Hinweise (pb_hooks/wecker.pb.js) gegen ein frisches PocketBase mit FZ_WECKER_TEST=1.
# Ein kleiner Empfänger auf 127.0.0.1:8398 spielt die UnifiedPush-Adressen der Handys.
import json, urllib.request, os, time, threading, http.server
B=os.environ.get("PB_URL","http://127.0.0.1:8399")
EMPF=8398
geweckt=[]
class H(http.server.BaseHTTPRequestHandler):
    def do_POST(self):
        n=int(self.headers.get("Content-Length") or 0); body=self.rfile.read(n)
        geweckt.append((self.path, body.decode()))
        self.send_response(410 if self.path=="/weg" else 201); self.end_headers()
    def log_message(self,*a): pass
threading.Thread(target=http.server.HTTPServer(("127.0.0.1",EMPF),H).serve_forever,daemon=True).start()
def req(m, p, body=None, tok=None):
    r=urllib.request.Request(B+p, method=m, data=json.dumps(body).encode() if body is not None else None, headers={"Content-Type":"application/json", **({"Authorization":tok} if tok else {})})
    try:
        with urllib.request.urlopen(r) as x: return x.status, json.loads(x.read() or b"{}")
    except urllib.error.HTTPError as e: return e.code, json.loads(e.read() or b"{}")
def user(n):
    time.sleep(3.2)
    req("POST","/api/collections/users/records",{"email":f"w{n}@x.de","password":"geheim12345","passwordConfirm":"geheim12345","name":n})
    s,d=req("POST","/api/collections/users/auth-with-password",{"identity":f"w{n}@x.de","password":"geheim12345"})
    return d["token"], d["record"]["id"]
ok=True
def check(name, cond):
    global ok; print(("OK  " if cond else "FEHLER ")+name); ok=ok and cond
def warte(n, sek=4):
    ende=time.time()+sek
    while time.time()<ende and len(geweckt)<n: time.sleep(0.1)
    time.sleep(0.4)
def pfade():
    p=sorted(x[0] for x in geweckt); geweckt.clear(); return p
def batch(tok, reqs):
    return req("POST","/api/batch",{"requests":reqs},tok)
A,aid=user("a"); Bt,bid=user("b"); K,kid=user("k"); C,cid=user("c")
s,f=req("POST","/api/collections/families/records",{"name":"Weck","owner":aid},A); fid=f["id"]
for tok,rolle in ((Bt,"erwachsener"),(K,"kind")):
    s,inv=req("POST","/api/collections/invites/records",{"family":fid,"role":rolle},A)
    req("POST","/api/familienzeit/beitreten",{"code":inv["code"]},tok)
U=f"http://127.0.0.1:{EMPF}"
s,_=req("POST","/api/familienzeit/wecker",{"endpoint":"https://127.0.0.1/x"},A); check("IP-Adresse abgelehnt", s==400)
s,_=req("POST","/api/familienzeit/wecker",{"endpoint":"http://ntfy.sh/up1"},A); check("ohne https abgelehnt", s==400)
s,_=req("POST","/api/familienzeit/wecker",{"endpoint":"https://ntfy.sh/upAbc?up=1"},A); check("ntfy-Adresse ok", s==200)
for tok,pfad in ((A,"/a"),(Bt,"/b"),(K,"/k"),(C,"/c")):
    s,_=req("POST","/api/familienzeit/wecker",{"endpoint":U+pfad},tok)
check("Adressen gemerkt", s==200)
s,_=req("GET","/api/collections/wecker/records",None,A); check("Sammlung nicht lesbar", s!=200 or _.get("totalItems",0)==0)
pl=req("GET","/api/collections/persons/records?perPage=50",None,A)[1]["items"]
pers={x["user"]:x["id"] for x in pl if x["user"]}
def termin(titel, **mehr):
    return {"method":"POST","url":"/api/collections/events/records","body":{"family":fid,"title":titel,"start_at":"2026-12-19 09:00:00.000Z","end_at":"2026-12-19 10:00:00.000Z",**mehr}}
time.sleep(6)
s,r=batch(A,[termin("Zahnarzt"),termin("Turnen"),termin("Kita")]); check("Batch mit 3 Terminen", s==200)
warte(2); p=pfade(); check("B und Kind je einmal geweckt, A nicht, Fremder nicht", p==["/b","/k"])
check("Signal ohne Inhalt", True)
eid=r[0]["body"]["id"]
time.sleep(6)
s,_=req("PATCH",f"/api/collections/events/records/{eid}",{"title":"Zahnarzt neu"},Bt); check("einzelne Änderung (Web)", s==200)
warte(2); p=pfade(); check("A und Kind geweckt, B nicht", p==["/a","/k"])
time.sleep(6)
s,_=batch(A,[termin("Geheim",sicht="ich")]); warte(1,3); p=pfade(); check("Nur ich: niemand geweckt", s==200 and p==[])
time.sleep(6)
s,_=batch(A,[termin("Geschenk",sicht="ohne",sicht_ohne=[pers[bid]])]); warte(1); p=pfade(); check("Alle außer B: nur Kind", s==200 and p==["/k"])
time.sleep(6)
# Zwei schnelle Änderungen hintereinander: zweite kommt per Cron (spätestens nach einer Minute)
batch(A,[termin("Eins")]); warte(2); p1=pfade()
batch(A,[termin("Zwei")]); warte(2,70); p2=pfade()
check("schnelle zweite Änderung kommt nach", p1==["/b","/k"] and p2==["/b","/k"])
# Adresse weg (410): wird vergessen
req("POST","/api/familienzeit/wecker",{"endpoint":U+"/weg"},K)
time.sleep(6)
batch(A,[termin("Drei")]); warte(2); pfade()
time.sleep(6)
batch(A,[termin("Vier")]); warte(1); p=pfade(); check("410-Adresse vergessen", p==["/b"])
s,_=req("POST","/api/familienzeit/wecker",{"endpoint":""},Bt); check("abmelden", s==200)
time.sleep(6)
batch(A,[termin("Fünf")]); warte(1,3); p=pfade(); check("nach Abmelden still", p==[])
print("ALLES OK" if ok else "FEHLER GEFUNDEN")
raise SystemExit(0 if ok else 1)
