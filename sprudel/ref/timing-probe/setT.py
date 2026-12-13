import sys
# setT.py <variant>: rewrites T and its KDoc in CycleTime.kt from main's text (V17 or V323)
v=sys.argv[1]
f='/opt/dev/peekandpoke/klang-exp-finer-t/common/src/commonMain/kotlin/math/CycleTime.kt'
s=open(f).read()
V={
 'V17': dict(T='11762150400.0', fac='17', prod='2^10 * 3^3 * 5^2 * 7 * 11 * 13 * 17 = 11762150400', cyc='about 766000 cycles',
   time='106 hours (4.4 days) of playing at 2 cycles per second, far beyond any session', primes='17ths', prod2='1/143, 1/17, 1/51 ...',
   rest='a prime of 19 or more,\n * 7^2, 11^2, 13^2, 17^2,', grid='1750320', big='about 875159', upto='17'),
 'V323': dict(T='223480857600.0', fac='17 * 19', prod='2^10 * 3^3 * 5^2 * 7 * 11 * 13 * 17 * 19 = 223480857600', cyc='about 40300 cycles',
   time='5.6 hours of playing at 2 cycles per second (11.2 hours at 1 cycle per second); past that a tick is no longer exact', primes='17ths, 19ths', prod2='1/143, 1/17, 1/19, 1/323 ...',
   rest='a prime of 23 or more,\n * 7^2, 11^2, 13^2, 17^2, 19^2,', grid='33256080', big='about 16.6 million', upto='19'),
}[v]
R=[
(''' * - IEEE-754 represents every integer up to 2^53 exactly. 2^53 / [T] is about 13.0 million cycles, which is
 *   75 days of playing at 2 cycles per second, far beyond any session.''',
 f''' * - IEEE-754 represents every integer up to 2^53 exactly. 2^53 / [T] is {V['cyc']}, which is
 *   {V['time']}.'''),
(''' * `T = 2^10 * 3^3 * 5^2 * 7 * 11 * 13 = 691891200` (KLANG-00506) represents exactly: dyadic subdivisions down to
 * 1/1024, thirds, ninths and 1/27, fifths and 1/25, sevenths, elevenths, thirteenths, and every product of these
 * (1/6, 1/12, 1/18, 1/36, 1/45, 1/52, 1/99, 1/105, 1/143 ...). Other subdivisions (a prime of 17 or more,
 * 7^2, 11^2, 13^2, 3^4, 5^3,''',
 f''' * `T = {V['prod']}` (KLANG-00506, times {V['fac']} in the finer T
 * experiment) represents exactly: dyadic subdivisions down to 1/1024, thirds, ninths and 1/27, fifths and 1/25,
 * sevenths, elevenths, thirteenths, {V['primes']}, and every product of these (1/6, 1/12, 1/18, 1/36, 1/45, 1/52,
 * 1/99, 1/105, {V['prod2']}). Other subdivisions ({V['rest']} 3^4, 5^3,'''),
('(a stretch by about 51479', f"(a stretch by {V['big']}"),
('''         * Ticks per cycle: 2^10 * 3^3 * 5^2 * 7 * 11 * 13 (KLANG-00506). Highly composite: exact tuplets up to 13
         * and their products, dyadic down to 1/1024. Before KLANG-00506 it was 110100480 (2^20 * 3 * 5 * 7).''',
 f'''         * Ticks per cycle: {V['prod'].split(' = ')[0]} (KLANG-00506, times {V['fac']} in the finer T experiment).
         * Highly composite: exact tuplets up to {V['upto']} and their products, dyadic down to 1/1024. Before KLANG-00506 it was
         * 110100480 (2^20 * 3 * 5 * 7), then 691891200.'''),
('        const val T: Double = 691891200.0\n', f"        const val T: Double = {V['T']}\n"),
('[T] / [GRID_LINES] = 102960.', f"[T] / [GRID_LINES] = {V['grid']}."),
]
for a,b in R:
    if a not in s:
        # V323 on top of V17: start from git main text instead
        raise SystemExit('missing: '+a[:50])
    s=s.replace(a,b)
open(f,'w').write(s)
print('ok',v, max(len(l) for l in s.split('\n')))
