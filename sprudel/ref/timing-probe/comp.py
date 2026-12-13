import sys
# comp.py ref cand...: composition rows (A) matching the exact reference, as analyse_r3 counts them
def load(v):
    d={}
    for l in open(f"probe{v}.txt"):
        cat,rest=l.rstrip("\n").split("|",1)
        if cat=="A":
            x,h,s,c,n,o,key=rest.split("|",6); d[(x,h,s,c)]=(int(n),int(o),key)
        if cat=="H":
            x,h,s,c,a,b,e=rest.split("|"); d[("H",x,h,s,c)]=(int(a),int(b),int(e))
    return d
R=load(sys.argv[1])
for v in sys.argv[2:]:
    N=load(v); ok=0; allr=0; h=[0,0,0]
    for k in R:
        if k[0]=="H":
            for i in range(3): h[i]+=N[k][i]
            continue
        x,hh,s,c=k
        o=R[(x,"none",s,c)][2] if hh in ("l1t","e1t") else R[k][2]
        allr+=1; ok+=N[k][2]==o
    print(v,"composition",ok,"of",allr,"| split halves/thirds/shift equal to whole:",*h)
