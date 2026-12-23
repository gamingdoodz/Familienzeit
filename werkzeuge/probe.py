import base64,hashlib,json,os,subprocess,time,urllib.request,urllib.error
B="https://familienzeit-app.duckdns.org/api/familienzeit/lieferung"
def a(w,d=None,t="application/octet-stream"):
    for v in range(8):
        try:
            with urllib.request.urlopen(urllib.request.Request(B+w,data=d,headers={"X-Abruf":os.environ["ABRUF"].strip(),"Content-Type":t}),timeout=90) as x: return json.loads(x.read())
        except urllib.error.HTTPError as e:
            print("HTTP",e.code,w,flush=True)
            if e.code<429: raise
        except OSError as e: print(e,w,flush=True)
        time.sleep(3)
    raise SystemExit("weg")
s=a(""); print("STAND",json.dumps(s),flush=True)
def g(*x): return subprocess.run(["git",*x],check=True,capture_output=True,text=True).stdout.strip()
g("fetch","-q","--depth","1","origin","main"); c,z=g("log","-1","--format=%H %ct","FETCH_HEAD").split()
if s["server"]["commit"] and int(z)>s["server"]["zeit"]:
    g("archive","--format=tar.gz","-9",f"--add-virtual-file=LIEFERUNG:{c} {z}\n","-o","/tmp/p","FETCH_HEAD","server","app/src/main/resources/rezepte.json")
    with open(os.open("/tmp/k",os.O_WRONLY|os.O_CREAT,0o600),"w") as f: f.write(os.environ["SCHLUESSEL"].strip()+"\n")
    subprocess.run("openssl dgst -sha256 -sigopt rsa_padding_mode:pss -sign /tmp/k -out /tmp/sig /tmp/p; rm /tmp/k",shell=True,check=True)
    b=open("/tmp/p","rb").read(); n=len(b)//10+1; T=[b[i:i+n] for i in range(0,len(b),n)]; print("STAND",len(b),len(T),flush=True); t=time.time()
    for i,x in enumerate(T): a(f"/server.tar.gz/{i}",x); print("STAND Stück",i,round(time.time()-t),flush=True)
    print("STAND",a("/server.tar.gz/fertig",json.dumps({"sha256":hashlib.sha256(b).hexdigest(),"teile":len(T),"unterschrift":base64.b64encode(open("/tmp/sig","rb").read()).decode()}).encode(),"application/json"))
