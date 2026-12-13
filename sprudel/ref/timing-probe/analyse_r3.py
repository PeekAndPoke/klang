import sys,collections
NOW=sys.argv[1] if len(sys.argv)>1 else "now"
def load(v):
    d={}
    for l in open(f"probe-{v}.txt"):
        cat,rest=l.rstrip("\n").split("|",1)
        if cat=="A":
            x,h,s,c,n,o,key=rest.split("|",6); d[("A",x,h,s,c)]=(int(n),int(o),key)
        else:
            i,n,o,key=rest.rsplit("|",3) if cat!="M" else rest.split("|",3)
            d[(cat,i)]=(n,o,key)
    return d
R,B,M,N=load("p2r3ref"),load("p2r3base"),load("p2r3main"),load(NOW)
# A
site=collections.OrderedDict(); newB=[]; newM=[]
for k in R:
    if k[0]!="A": continue
    _,x,h,s,c=k
    o=R[("A",x,"none",s,c)][2] if h in ("l1t","e1t") else R[k][2]
    b,m,n=B[k][2]==o,M[k][2]==o,N[k][2]==o
    v=site.setdefault(s,collections.Counter()); v["all"]+=1; v["base"]+=b; v["main"]+=m; v["now"]+=n
    v["outB"]+=B[k][1]>0; v["outM"]+=M[k][1]>0; v["outN"]+=N[k][1]>0
    if b and not n: newB.append((k,N[k][0],B[k][0]))
    if m and not n: newM.append((k,N[k][0],M[k][0]))
tot=collections.Counter()
print("A site all base main now | outside base main now")
for s,v in site.items():
    tot.update(v); print(s,v["all"],v["base"],v["main"],v["now"],"|",v["outB"],v["outM"],v["outN"])
print("total",tot["all"],tot["base"],tot["main"],tot["now"],"|",tot["outB"],tot["outM"],tot["outN"])
print("newly wrong vs base:",len(newB)); [print("  ",k[1:],"now",n,"base",b) for k,n,b in newB]
print("newly wrong vs main:",len(newM)); [print("  ",k[1:],"now",n,"main",m) for k,n,m in newM]
# control sweep
res=collections.OrderedDict(); gnew=[]
for cat in ("G","P"):
    for k in [k for k in R if k[0]==cat]:
        i=k[1]; dec=("zoom" in i or "linger" in i)
        q=(M if dec else R)[("Q",i)][2]
        def norm(x): return ",".join(("None" if v in ("null","None") else str(float(v))) for v in x.split(","))
        o=norm(q); b=norm(B[k][2])==o; m=norm(M[k][2])==o; n=norm(N[k][2])==o
        v=res.setdefault(cat,collections.Counter()); v["all"]+=1; v["base"]+=b; v["main"]+=m; v["now"]+=n
        v["newB"]+=(b and not n); v["newM"]+=(m and not n)
        if (b or m) and not n: gnew.append((cat,i,"base" if b else "", "main" if m else ""))
for c,v in res.items(): print("control",c,dict(v))
print("control newly wrong:",len(gnew)); [print("  ",g) for g in gnew[:60]]
def judge(i,n,key):
  try:
    return judge0(i,n,key)
  except Exception:
    return False
def judge0(i,n,key):
    n=int(n)
    if i.startswith("major1"): return n==0
    if i.startswith("major2"): return n==12
    if i.startswith("major3"): return n==68
    if i.startswith("major5"): return n==442
    if i.startswith("major4."): return float(key.strip("[]")) < 0.01
    if i.startswith("major4b"): return key not in ("None","null") and float(key) < 0.01
    if i.startswith("major6"): return key=="[4.0, 4.0, 4.0, 4.0, 1.0, 1.0, 1.0, 1.0]" or key=="[4, 4, 4, 4, 1, 1, 1, 1]"
    if i.startswith("r1.l3t"):
        ps=[p.split("=") for p in key.strip("[]").split(", ")]
        return all(v!="null" and int(v)==round(float(t)-0.5+0.5)%4 for t,v in ps) if True else False
    if i.startswith("r1.gain"): return n==0
print("M cases: base main now")
for k in [k for k in M if k[0]=="M"]:
    print("  ",k[1],"|",judge(k[1],*[B[k][0],B[k][2]]),judge(k[1],M[k][0],M[k][2]),judge(k[1],N[k][0],N[k][2]), "| now:",N[k][0],N[k][2][:90])
