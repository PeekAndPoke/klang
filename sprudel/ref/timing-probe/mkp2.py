import sys
src,dst=sys.argv[1],sys.argv[2]
rids=set(l.rstrip("\n").split("|",1)[1].rsplit("|",3)[0] for l in open("probe-p2r3ref.txt") if l.startswith("R|"))
with open(dst,"w") as o:
    for l in open(src):
        c=l.split("|",1)[0]
        if c in ("A","G","M","P","Q") or (c=="R" and l.rstrip("\n").split("|",1)[1].rsplit("|",3)[0] in rids): o.write(l)
