import sys,collections,math
VS=sys.argv[1:] if len(sys.argv)>1 else ["r3now","r3main","r3ref","r3base"]
TICK=1/691891200
def load(v):
    d={}
    for l in open(f"probe-{v}.txt"):
        l=l.rstrip("\n"); cat,rest=l.split("|",1)
        if cat=="A":
            x,h,s,c,n,o,key=rest.split("|",6); d[("A",x,h,s,c)]=(int(n),key)
        elif cat=="H":
            x,h,s,c,a,b,e=rest.split("|"); d[("H",x,h,s,c)]=(int(a),int(b),int(e))
        elif cat=="W":
            x,h,s,key=rest.split("|",3); d[("W",x,h,s)]=key
        elif cat in("R","V","U"):
            i,n,o,key=rest.rsplit("|",3); d[(cat,i)]=(int(n),key)
    return d
D={v:load(v) for v in VS}
now,main,ref,base=[D[v] for v in VS]
def pk(key):
    out=[]
    for e in key.split(","):
        if not e: continue
        t,v=e.rsplit(":",1); out.append((float(t),None if v=="null" else int(v)))
    return out
# 1 selector table
print("== selector table (now/main/ref/base)")
for k in sorted(k for k in now if k[0]=="R" and (k[1].startswith("sel.") or k[1].startswith("pickRestart.") or k[1].startswith("euclid.") or k[1].startswith("struct.") or k[1].startswith("nudge."))):
    print(" ",k[1], "/".join(str(D[v].get(k,(None,))[0]) for v in VS), "" if now[k][1]==ref.get(k,(0,""))[1] else "  (key differs from ref)")
for k in ["pickRestart.doubt","pickRestart.shifted","pickRestart.restart2","euclid.rest35","struct.rest35"]:
    for v in VS: print("   ",k,v,D[v][("R",k)][1][:200])
# 2 V rows
print("== V rows (MAJOR 4): now==ref? main==ref?")
for k in sorted(k for k in now if k[0]=="V"):
    print(" ",k[1], "now", now[k][0], "ref", ref[k][0], "main", main[k][0], "| now=ref" if now[k][1]==ref[k][1] else "| NOW!=REF", "main=ref" if main[k][1]==ref[k][1] else "main!=ref")
# 3 nudges
def lost_of(d, k, tol=60):
    ps=k[1].split("."); src=ps[0]; n=int(ps[-1]); pos=ps[-2]; site=".".join(ps[1:-2])
    basek=("U",f"{src}.{site}.{pos}.0")
    exp=[(t+n*TICK,v) for t,v in pk(ref[basek][1]) ]
    exp=[(t,v) for t,v in exp if t>=0 and t<13-1e-9]
    found=pk(d[k][1])
    lost=0
    used=[False]*len(found)
    for t,v in exp:
        ok=False
        for i,(ft,fv) in enumerate(found):
            if not used[i] and fv==v and abs(ft-t)<=tol*TICK+1.5e-6:
                used[i]=True; ok=True; break
        if not ok: lost+=1
    extra=used.count(False)
    return lost,extra
print("== nudges: rows losing notes, notes lost, rows with extra, extra notes")
res={}
for v in VS:
    rows=0;notes=0;xr=0;xn=0
    per={}
    for k in D[v]:
        if k[0]!="U" or k[1].endswith(".0"): continue
        l,e=lost_of(D[v],k); per[k]=(l,e)
        rows+=l>0; notes+=l; xr+=e>0; xn+=e
    res[v]=per
    print(" ",v,"rows lost",rows,"notes lost",notes,"rows extra",xr,"extra",xn, "of",len(per))
worse=[k for k in res[VS[0]] if res[VS[0]][k][0]>res[VS[1]][k][0] or res[VS[0]][k][1]>res[VS[1]][k][1]]
better=[k for k in res[VS[0]] if res[VS[0]][k][0]<res[VS[1]][k][0] or res[VS[0]][k][1]<res[VS[1]][k][1]]
print("  worse than main:",len(worse)); [print("    ",k[1],"now",res[VS[0]][k],"main",res[VS[1]][k],"ref",res[VS[2]][k]) for k in sorted(worse)]
print("  better than main:",len(better))
# 4 split
print("== split queries: inconsistent rows halves/thirds/shift")
for v in VS:
    c=[0,0,0]
    for k in D[v]:
        if k[0]=="H":
            for i in range(3): c[i]+=1-D[v][k][i]
    print(" ",v,c)
for i,nm in enumerate(["halves","thirds","shift"]):
    nw=[k for k in now if k[0]=="H" and now[k][i]==0 and main[k][i]==1]
    nc=[k for k in now if k[0]=="H" and now[k][i]==1 and main[k][i]==0]
    print("  ",nm,"newly inconsistent vs main",len(nw),"newly consistent",len(nc))
    for k in nw[:400]: print("      ",nm,k[1:])
# 5 slot law
print("== slot law (struct4, struct13, struct17, seg4, seg17, euclid38)")
SL={"struct4":[(4,j) for j in range(4)],"struct13":[(13,j) for j in range(13)],"struct17":[(17,j) for j in range(17)],"seg4":[(4,j) for j in range(4)],"seg17":[(17,j) for j in range(17)],"euclid38":[(8,0),(8,3),(8,6)]}
def lawfor(x,h,s,c):
    hh="none" if h in("l1t","e1t") else h
    notes=[]
    for e in ref[("W",x,hh,s)].split(","):
        if not e: continue
        b,en,val=e.split(":"); notes.append((float(b),float(en),None if val=="null" else int(val)))
    exp=[]
    for cyc in range(34):
        for n,j in SL[c]:
            t=cyc+j/n
            cov=[v for b,en,v in notes if b<=t+1e-7 and t+1e-7<en]
            if cov: exp.append((round(t,6),cov[0]))
    return exp
wrong={v:[] for v in VS}
for k in now:
    if k[0]!="A" or k[4] not in SL: continue
    exp=lawfor(k[1],k[2],k[3],k[4])
    for v in VS:
        got=[(round(t,6),val) for t,val in pk(D[v][k][1])]
        ge=sorted(got); ee=sorted(exp)
        ok=len(ge)==len(ee) and all(abs(a[0]-b[0])<2e-6 and a[1]==b[1] for a,b in zip(ge,ee))
        if not ok: wrong[v].append(k)
for v in VS: print(" ",v,"wrong rows",len(wrong[v]),"of",sum(1 for k in now if k[0]=="A" and k[4] in SL), "outside gap:",sum(1 for k in wrong[v] if k[3]!="gap"))
nwm=[k for k in wrong[VS[0]] if k not in wrong[VS[1]]]
print("  newly wrong vs main:",len(nwm)); [print("    ",k[1:]) for k in nwm]
nwr=[k for k in wrong[VS[0]] if k not in wrong[VS[2]]]
print("  wrong now, right in ref:",len(nwr))
