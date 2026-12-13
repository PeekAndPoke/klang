import xml.etree.ElementTree as E,sys,re
def load(p):
    d={}
    for tc in E.parse(p).getroot().iter('testcase'):
        f=tc.find('failure'); n=tc.get('name').replace('[jvm]','')
        if f is None: d[n]=(0,'')
        else:
            m=f.get('message') or ''
            k=re.search(r'The following (\d+) assertions failed',m)
            d[n]=(int(k.group(1)) if k else 1, m)
    return d
labels=sys.argv[1:]
D={l:load(f'soft-{l}.xml') for l in labels}
names=list(D[labels[0]].keys())
print('failing assertions per test:', ' / '.join(labels))
tot={l:0 for l in labels}
for n in names:
    v=[D[l].get(n,(None,))[0] for l in labels]
    for l,x in zip(labels,v): tot[l]+=x or 0
    if any(v): print(' ', ' / '.join(str(x) for x in v), '|', n[:110])
print('total', tot, 'tests failing', {l:sum(1 for n in names if D[l][n][0]) for l in labels})
