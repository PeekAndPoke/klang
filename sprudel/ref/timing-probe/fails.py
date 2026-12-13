import xml.etree.ElementTree as E,sys,glob
for p in sorted(glob.glob(sys.argv[1]+'/TEST-*.xml')):
    t=E.parse(p)
    for tc in t.getroot().iter('testcase'):
        f=tc.find('failure')
        if f is not None:
            print('##',tc.get('classname').split('.')[-1],'>',tc.get('name')[:100]); print('   ',(f.get('message') or '').replace('\n',' | ')[:300])
