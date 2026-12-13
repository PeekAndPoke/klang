import sys,collections
# songs.py <label> <factor>: song lines as multisets per song, the variant scaled back to main ticks
L,F=sys.argv[1],int(sys.argv[2])
def rd(f,scale):
    exact=collections.Counter(); rounded=collections.Counter()
    for l in open(f):
        p=l.rstrip('\n').split(' ')
        if l.startswith('SONG') or len(p)<4: continue
        b,d=int(p[1]),int(p[2]); rest=' '.join(p[3:])
        exact[(p[0],b/scale,d/scale,rest)]+=1
        rounded[(p[0],int(b/scale+0.5),int(d/scale+0.5),rest)]+=1
    return exact,rounded
me,mr=rd('songs-main.txt',1); ve,vr=rd(f'songs-{L}.txt',F)
n=sum(mr.values())
print('event lines',n,sum(vr.values()))
print('exactly F times main:',sum((me&ve).values()),'| equal after rounding to a main tick:',sum((mr&vr).values()),'| differ by a main tick or more:',sum((mr-vr).values()),'(main side)',sum((vr-mr).values()),'(variant side)')
diff=collections.Counter(k[0] for k in (mr-vr).elements())
print(diff.most_common(8))
for k in list((mr-vr).elements())[:4]: print('  main only',k)
for k in list((vr-mr).elements())[:4]: print('  variant only',k)
