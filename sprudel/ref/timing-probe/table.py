import sys,subprocess,re,statistics,collections
# table.py <label> <factor>: every measure for one variant, run inside tmp/ft
L,F=sys.argv[1],int(sys.argv[2])
def sh(c): return subprocess.run(c,shell=True,capture_output=True,text=True).stdout
for d in ('digest','digest-js'):
    print(d, ' | '.join(l.strip() for l in open(f'{d}-{L}.txt') if re.search(r'(jvmTest|jsBrowserTest)\s+(EXECUTED|FAILED)\s',l)))
print(sh(f"sed -n '/Failing cases/,/Summary/p' digest-{L}.txt | grep -v '^      '"))
print(sh(f"python3 softcount.py main {L}"))
sh(f"python3 mkp2.py probe-{L}.txt probe-p2{L}.txt")
exec(open('comp.py').read().split('R=load')[0])
for ref,v in (('-r4ref','-'+L),('23-ref23','23-'+L)):
    R=load(ref); N=load(v); comp=a=na=0; h=[0,0,0]; allr=0
    for k in R:
        if k[0]=='H':
            for i in range(3): h[i]+=N[k][i]
            continue
        x,hh,s,c=k; allr+=1
        o=R[(x,'none',s,c)][2] if hh in ('l1t','e1t') else R[k][2]
        comp+=N[k][2]==o
        if hh not in ('l1t','e1t'): na+=1; a+=N[k][2]==R[k][2]
    print(v,'composition',comp,'of',allr,'| no-nudge rows',a,'of',na,'| splits inconsistent',[allr-x for x in h])
print(sh(f"python3 analyse2.py {L} r4main r4ref r3base | grep -A2 '== nudges' | tail -1; python3 analyse2.py {L} r4main r4ref r3base | grep -A1 '== slot law' | tail -1"))
t=[float(x) for x in re.findall(r'time="([0-9.]+)"',open(f'ptime-{L}.txt').read())]
print('ptime',t,'median',round(statistics.median(t),2),'min',min(t))
a=open('songs-main.txt').read().split('\n'); b=open(f'songs-{L}.txt').read().split('\n')
c=collections.Counter(); songs=collections.Counter(); ex=[]
print('song lines', len(a), len(b))
for x,y in zip(a,b):
    if x==y: c['same']+=1; continue
    px,py=x.split(' '),y.split(' ')
    if x.startswith('SONG') or px[0]!=py[0] or px[3:]!=py[3:]: c['other']+=1; songs[px[0]]+=1; ex.append((x,y)); continue
    tb,db,tm,dm=int(py[1]),int(py[2]),int(px[1]),int(px[2])
    if tb==F*tm and db==F*dm: c['scaled-exact']+=1; continue
    eb,ed=tb/F-tm,db/F-dm
    if abs(eb)<=0.5 and abs(ed)<=0.5: c['sub-tick']+=1
    else: c['tick or more']+=1; songs[px[0]]+=1; ex.append((x,y,round(eb,3),round(ed,3)))
print(dict(c), songs.most_common(8))
for e in ex[:8]: print('  ',e)
