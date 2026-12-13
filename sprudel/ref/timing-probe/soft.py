f='/opt/dev/peekandpoke/klang-exp-ticks/sprudel/src/commonTest/kotlin/pattern/TickRoundingOnsetSpec.kt'
L=open(f).read().split('\n')
start=next(i for i,l in enumerate(L) if l.startswith('    "a note a tick early inside a seq'))
end=next(i for i in range(start,len(L)) if L[i]=='})')
out=L[:start]; i=start; n=0
while i<end:
    l=L[i]
    if l.startswith('    "') and l.endswith('" {'):
        out.append(l); out.append('        assertSoftly {'); i+=1; n+=1
        while L[i]!='    }':
            out.append(('    '+L[i]) if L[i] else ''); i+=1
        out.append('        }'); out.append('    }'); i+=1
    else:
        out.append(l); i+=1
out+=L[end:]
s='\n'.join(out)
s=s.replace('import io.kotest.assertions.withClue\n','import io.kotest.assertions.assertSoftly\nimport io.kotest.assertions.withClue\n',1)
open(f,'w').write(s)
print(n,'tests; longest',max(len(x) for x in out))
