---
name: review-loop
description: Use when someone asks to review code changes, run a code review, apply review findings, or verify that tests actually test something (mutation check). Codifies the project review standard - reviews loop until a clean round, fixes get re-reviewed, new tests are mutation-checked.
---

## What This Skill Does

Codifies the two-part Klang quality standard (introduced 2026-08-02):

1. **The review loop** — a fix produced by a review is itself an unreviewed change. Reviews repeat until a clean round,
   a wall, or a needed user decision. One round is never enough.
2. **Mutation-checked tests** — a green test proves nothing until it has been RED for the right reason. Every new test
   must demonstrably be able to fail.

Apply this standard whenever reviewing changes or writing tests — including when the built-in
`/code-review` or `/simplify` produce findings (their output enters the same loop at step 3).

---

## Standard 1 — The Review Loop

### The loop

1. **Collect the change set** with `review-pack` (`/console-tools`): `full.diff`, from round 2 on also `delta.diff`.
2. **Review round**: spawn **FRESH** reviewer agents, one per charter, from the rung the loop's level and the
   code's tier name (the effort ladder below), in parallel.
   **Round 1 is BLIND**: the task description, the change set, and the constraints list — nothing
   else.
   **Every consecutive round runs in TWO PHASES with the same fresh agent** (maintainer,
   2026-08-28: review FIRST, previous results AFTER):
   - *Phase 1 — review.* The agent gets the full current diff, the constraints, and the fix delta
     marked as the primary target — and deliberately NOT the previous round's findings. Pure fresh
     eyes on the current state.
   - *Phase 2 — reconcile.* Send the SAME agent the previous round's findings verbatim plus the
     triage of each (fix / reject+reason / parked). For every phase-1 finding that overlaps a
     settled one, the agent must either WITHDRAW it (the rejection reason stands) or STICK TO IT by
     naming what is factually wrong in the rejection reason. It also states, per previously-FIXED
     finding, whether the fix actually holds in the current diff.
   The coordinator triages the reconciled result. Fresh-eyes value and settled-stays-settled,
   without anchoring the review itself.
    - **Coding reviewer** — ALWAYS (prompt template below).
    - **Audio-engineer reviewer** — when the change touches `audio_be` / `audio_bridge` /
      `audio_fe` / `audio_jsworklet` / sprudel voice data / any DSP or wire path (prompt template below).
3. **Triage every finding** into exactly one of:
    - **fix** — apply it. **Only CRITICAL and MAJOR findings feed the loop.** MINORs are collected
      and either applied once as a single batch WITHOUT a re-review round, or handed to the user
      as a list — they never trigger another round on their own;
    - **reject** — with a stated reason (philosophy rejections must name the rule: raw-Motor no-clamping, reverb
      `ANTI_DENORMAL` exception, documented HPF bias, …);
    - **user-decision** — park it for the user (design fork, tradeoff, by-ear sound question).
4. **Apply the fixes**; run the affected tests (Gradle sequentially — see Gotchas). New tests written here fall under
   Standard 2.
5. **If a CRITICAL/MAJOR fix was applied → go to 2** in the two-phase shape. MINOR-only rounds do
   not loop.

### Termination — the loop stops ONLY on

- **Clean round** — a round returns zero CRITICAL/MAJOR findings → done, report (remaining
  MINORs go to the user as a batch list with a recommendation each).
- **User decision needed** — STOP, present the parked decision (s) crisply, wait. Do not guess.
- **Wall** — no progress: a finding oscillates between rounds, reviewers contradict each other, or a fix is impossible
  without breaking something else → STOP, present the state honestly.
- **Safety valve** — **2 rounds** without a clean round: STOP and consult the maintainer with the
  open findings (maintainer instruction, 2026-08-28; was 5, which let fix-churn feed itself).

### Rules

- **Fresh agents every round.** A reviewer that saw round N is anchored for round N+1 — never reuse one across rounds.
  (Fresh AGENT, informed PROMPT: the round-context pack of step 2 travels to the new agent.)
- **Comment/KDoc findings only when the text is factually WRONG** (would mislead the next reader) —
  never for completeness or style. Prose churn is the documented failure mode of this loop: each
  round's fixes write new text, the next round critiques the new text, and the loop feeds itself.
- **Scope by risk.** The full two-reviewer loop is for changes touching DSP/production code.
  Test-only or doc-only portions get ONE reviewer or none — mutation checks (Standard 2) already
  guard tests harder than a reviewer can.
- *(provisional)* **The light lane for look tuning** (weekly meeting 2026-10-30, Klang-Research's proposal): look
  tuning done at the maintainer's word, at the screen, takes no review round. It ships a screenshot at 1x and at 2x
  (`/console-tools`, Screenshots), a mutation-checked spec for any logic in it, and the maintainer's word in the commit
  message. The diff decides, not judgment: a new branch, field, stream, state or public member takes the normal round,
  and `.claude/**`, `CLAUDE.md`, the engine (`audio_be`, `audio_bridge`) and the wire never take the lane.
- **Never silently drop a finding.** Every finding ends as fix / reject+reason / user-decision.
- **A rule with a closed list is reviewed by table** (2026-09-18, ledger): when a change lands or
  edits a rule that enumerates cases (which door is in which list, which stage has which gate),
  the reviewer brief asks for a table of EVERY case against the rule's clauses, read from the
  code. Three rounds of prose review missed what one table found in a pass.
- **A new stage or source comes with its probe tables** (2026-11-10, KLANG-00420): the audio brief names the DSP
  probes that apply (`audio/ref/verification.md`, "The probes") and carries their output; a fixed probe finding
  lands with a spec that calls the probe's measuring function with a threshold.
- **A cached config is reviewed for the non-finite input** (2026-09-18, ledger): for every
  `configure` / `update` on the audio thread that compares an incoming value against a stored one
  and rebuilds on a mismatch, the audio reviewer answers: what happens when the incoming value is
  NaN (self-unequal, so a raw compare never settles), what is STORED afterwards, and does the
  mismatch branch allocate. The rule for the code: compare and store SUBSTITUTED values, never the
  raw input. A change that touches one such stage asks the reviewer to sweep the others.
- **A claim about what existing code DOES, or about a fact a record holds (a count, a number, a status),
  is verified by reading the code or the record before it is written anywhere** (2026-09-19, rewritten
  2026-09-24 after the third recurrence, widened 2026-09-28 to facts after a writer's doubt about two counts
  went into public text unverified and turned both wrong, ledger): a plan, a task doc, a brief, a reviewer's
  remark, a worker's doubt, a fix round's KDoc, and a table written during a design walk with the maintainer
  alike. The walk is where it keeps escaping, because a decision is being made and the code is not open:
  write the decision, and mark any sentence about current behaviour UNVERIFIED until someone has read
  the code, then brief the implementer to confirm or refute it before building on it. A correction of
  such a claim is CLOSED only by a repo-wide grep for its phrasing (not a fix of the file it was found
  in), run and its result recorded before the fix is reported: step 3d(ii) corrected two copies and
  left a third in the rule's own home, found one round later. Repo-wide includes `.claude/skills/` (the references agents write patches from):
  a brief that splits the grep between implementer (code) and coordinator (docs) names the skills in the
  coordinator's half (step 5b (b), 2026-09-25: the music-writing reference still taught the old default).
  A rule stated in many places in different words is not closed by grepping one phrasing (step 9 (c),
  2026-09-27: the teardown-fade rule took six rounds, each finding another paraphrase that was wrong in its
  own way): grep its mechanism words (the field, the flag, the door), name ONE home for the full statement,
  and make every other copy a pointer to it or one short sentence verified once and reused verbatim.
- **An audibility claim that reaches the maintainer is measured on the isolated voice and verified first**
  (2026-09-26, twice in one day: step 7's "about 10 cents per hit" was sub-cent, step 10's "vibrato 15 to 30 cents,
  up to 7 cents per note" was about 1 cent): a detune, level or onset figure measured on the full mix (cross-correlation,
  1 ms frames over noise) mixes other voices and noise statistics into it. The implementer measures the changed
  voice soloed and names the metric and its resolution; the coordinator relays the audio reviewer's verified numbers,
  never the implementer's first ones, and a listening note says what changed (a texture, other dice), not a number
  nobody checked. **A claim about a frequency response is a sweep, never a few points** (2026-10-10, ledger, a
  recurrence): "an equal-level clean `parallel` dips by about 4 dB" was measured at 16 and 20 kHz only, and a dense
  sweep found notches of -28 to -38 dB between them, after the maintainer had chosen on the wrong figure. Sweep a grid
  fine enough to see a notch (or derive the response analytically) and state the grid with the number.
- **A figure the maintainer approved is part of the decision** (2026-10-10, ledger): a change that moves it (a
  latency, a cost, a level) goes back to the maintainer before it lands, even when the change looks like a refinement.
  The IIR oversampler's upper stages moved from 4 to 6 coefficients after the maintainer had approved the 4-coefficient
  latencies, and the figures were only corrected afterwards.
- **A decision that REPLACES an expression lists every clause of the old one** (2026-09-26, ledger, a
  recurrence of 2026-09-25): when a brief or an approved plan swaps one evaluator, lifetime source, default or
  formula for another (state for a stateless law, `max(tail ?: 0, release)` for "the tree alone"), it first
  writes out the OLD expression's clauses and implicit defaults (floors, initial values, fallbacks, `?:`
  arms) and marks each one kept, changed by a named decision, or gone. A clause nobody named is kept.
- **Every byte-identity claim names its render** (2026-09-18, ledger): made on the final tree,
  exercising the changed path. A render that predates the last edit, or a song that never calls
  the changed door, backs nothing.
- **A rung renders its predicted rows, in parallel; the step ends on one full corpus** (maintainer,
  2026-09-25: the serial full-corpus render per rung was the bottleneck, ~9.5 minutes each). Each rung
  renders the rows it predicts to move plus one or two control rows it predicts IDENTICAL; the full
  corpus renders once before the step is reported, to catch the moves nobody predicted. Renders run as
  plain `java` on a classpath captured by one locked Gradle run and snapshotted, several at a time,
  never one Gradle run per row. A new render tool proves itself first: the same sha as the serial
  render on the same tree.
- **The effort ladder: the level follows the findings, not the round number** (maintainer, 2026-10-25,
  Mission Control's MC-00033, merged from the blueprint `ea3a129`; before it, the ladder went by round
  number, 2026-09-18). Each rung is an agent definition in `.claude/agents/` with model and effort pinned; spawn it
  without `model` and `effort`, a per-call value would override the pin. The three rungs and their names are the blueprint's, the same
  in every repo (maintainer, 2026-11-13, Mission Control `9310bcc`; three since 2026-11-19, `fc29a57`); a name says model
  and effort, not the level:

  | rung | reviewers | how to spawn |
  |---|---|---|
  | 1 | `opus`, high | `subagent_type: reviewer-opus-high` |
  | 2 | `opus`, xhigh | `subagent_type: reviewer-opus-xhigh` |
  | 3 (the top) | `opus`, max | `subagent_type: reviewer-opus-max` |

  All three rungs are Opus since 2026-12-10 (maintainer: "1. opus high 2. opus xhigh 3. opus max"); from
  2026-11-13 to 2026-12-10 rungs 2 and 3 were Fable at medium and high (`reviewer-fable-medium`,
  `reviewer-fable-high`, deleted), and from 2026-11-13 to 2026-11-19 a rung 4 existed, `reviewer-fable-xhigh`.
  Each rung is pinned in its definition, never the session's effort. A definition added, renamed or removed may
  not be picked up at once: if a spawn fails, try again later, and ask for a restart only if it still fails.

  A loop has a level, 1 to 3, and the code's tier maps the level to a rung: **standard** code runs rungs 1, 2, 3;
  **strict** code runs rungs 2, 3, 3 (its levels 2 and 3 are the same rung). Strict in Klang is the mandatory mutation scope below (`audio_be`,
  `audio_bridge`, the wire codecs, sprudel's pattern and timing core, the KSP processors); everything else is
  standard. A change that touches any strict code is strict as a whole. The mutation items that apply "regardless
  of module" (a regression guard, a threshold) do not make a change strict: they decide the mutation check, not
  the rungs. Level 1 is the floor.

  - **A round with any CRITICAL or MAJOR, fixed or rejected, raises the next round one level**, to 3 at
    most. A reconcile-only round after rejections goes UP too: rejecting must never be cheaper than fixing.
  - **A round with only MINORs and NITs is clean, and the loop stops.** A round that runs after a clean
    round anyway (a MINOR batch the maintainer asked to have re-reviewed) runs one level DOWN, never below
    the floor.
  - **The level belongs to the loop**, not to a charter: a MAJOR from the coding or the audio reviewer
    raises both next rounds.
  - **The ledger records each round's level.** The next step of the same task starts at the floor (maintainer,
    2026-11-19; before, one level below where the last loop ended, which kept a task that had once reached the
    top running there). The one exception: it starts at the last loop's level if that loop stopped without a
    clean round (valve, wall, maintainer decision) and the step touches one of its modules. **New work arriving
    between rounds** (a refactor the maintainer asks for) **is a new step, not the next round** (KLANG-00325, 2026-10-25: a
    round 3 at max ran after a clean round 2 because the briefs called MINORs unclean, `_incidents.md`).
  - Round 1 stays blind whatever its level. The safety valve counts rounds that were not clean, whatever
    their level.

  Why a ladder: a round that is not clean means the previous level missed something or the fix delta
  introduced something, and both call for more scrutiny of a SMALLER target (the delta). A clean round
  means the target is calm, and paying the top level for it is waste. The implementer of a fix round
  stays at the session effort unless the round found a CRITICAL, then it is briefed on `opus` with the
  reviewer definitions' discipline restated in the prompt.
- **Final report** lists: rounds run; per round the findings and their outcomes; the parked user decisions on top.

### Reviewer prompt templates

Coding reviewer (fill the brackets, attach the diff):

> You are a fresh-eyes code reviewer for the Klang project — round [N]; focus especially on
> [the fix delta since the previous round]. (Prior-round findings are deliberately withheld until
> the reconcile phase.) Review the attached diff for: correctness,
> hidden regressions, API consistency, missing test coverage, convention adherence (project
> code-style: braces always, no FQCN, no `Long`/boxed types in audio paths, exhaustive `when`,
> NaN-guard comments), and SURPLUS: what does this change add that the need did not ask for
> (a helper half nothing calls yet, a parameter, a mapping, a branch), and could it be removed or
> deferred? Complexity is the stone rule; a removal is a valid finding. Return a numbered findings list: severity (CRITICAL/MAJOR/MINOR),
> `file:line`, and a concrete failure scenario each. "NO FINDINGS" is a valid answer; do not pad.
>
> **Verdict (fixed text, keep it):** a round is clean when it has zero CRITICAL and zero MAJOR findings;
> MINORs and NITs do not make it unclean. End with that verdict.

Audio-engineer reviewer:

> You are a fresh-eyes audio/DSP reviewer for the Klang project — round [N]; focus on
> [the fix delta since the previous round]. (Prior-round findings arrive in the reconcile phase.) Review the attached diff for: numerical stability (NaN guards, denormal
> handling per house convention), per-sample cost in hot paths (no allocation, no boxing),
> sound preservation (defaults must be behavior-identical), click/zipper risk on parameter
> changes (ramps/crossfades), cycle-boundary correctness. House philosophy: the engine is
> intentionally raw — do NOT propose safety clamps on user-facing params; coerce only where the
> project already coerces. Also SURPLUS: a mechanism more elaborate than the audible problem
> needs (a glide is a safety net against clicks, not a loudness keeper). Return findings as severity + `file:line` + failure scenario.
> "NO FINDINGS" is a valid answer; do not pad.
>
> **Verdict (fixed text, keep it):** a round is clean when it has zero CRITICAL and zero MAJOR findings;
> MINORs and NITs do not make it unclean. End with that verdict.

Paste [`audio-constraints.md`](audio-constraints.md) (the engine's deliberate decisions) into every
audio-engineer prompt and into any audio brief; a reviewer without it files findings that would make
the engine worse.

---

## Standard 2 — Mutation-check every new test

A green test proves nothing until it has been RED for the right reason.

### Protocol (per new test)

Run it as a `mutate` campaign (`/console-tools`): its baseline is GREEN, each mutant is MUTATE and RED, its
hash-verified restore and final run are RESTORE, its table is the REPORT. What stays yours:
1. **MUTATE** ONE targeted thing that should break the tested behavior. **Prefer mutating the code under test** (flip
   an operator, off-by-one a constant, drop a term, swap a branch); the test's inputs are the fallback.
2. **RED for the right reason**: `expect_message` names the failure you expect. A SURVIVED mutant means a toothless
   test (fix it and run again); KILLED-OTHER, KILLED-BY-COMPILE and NOT-RUN prove nothing.
3. **REPORT** one line per test: `mutation-checked: <what was mutated> → red ✓` (the campaign's row).
A worker that takes over from a stopped one runs `mutate.py restore <backup dir>` first (2026-09-25, ledger).

### Scope — two tiers (maintainer, 2026-08-28)

Mutation checking pays where the test's ORACLE IS INDIRECT (you cannot tell from reading the test
whether the assertion binds the behaviour) or where production failure is SILENT. Where the
assertion IS the specification, readable one-to-one, the check is near-tautological.

- **MANDATORY** (full protocol): tests in `audio_be`, `audio_bridge`, the wire codecs and their
  round-trips, the sprudel pattern/timing core (queryArc, event structure, CycleTime, scheduling),
  and **all KSP processors** (`klangscript-ksp`, `sprudel-ksp`, `audio-wire-codec-ksp` — a wrong
  processor emits silently wrong GENERATED code). Plus, regardless of module: every regression
  guard born from a real bug, and every threshold/metric-based assertion (rms, d2, tolerance
  bands) — thresholds are where self-deception hides.
- **LIGHT** (one targeted mutation, or none, at judgment): direct-oracle surface tests
  (value-in → field-out DSL plumbing, klangscript registration/intel), UI, docs, tooling.
  The one exception worth keeping: when a surface test claims to cover a SPECIFIC door among
  several, do the single deletion-mutation of that door (this caught a test asserting the right
  value through the wrong door while the claimed door was deletable).
- **Universal, both tiers:** a test must never derive its expected value or threshold from the
  same constant or expression it guards (self-reference produced the worst survivor: a bound that
  followed a 60× widening of the constant under test). The restore discipline is unchanged.
- **Not** a retrofit mandate for the existing suite — mutation-check old tests opportunistically
  when a change touches them.

### What deserves a test at all (maintainer, 2026-08-28)

- **No value-echo tests.** A test that restates a constant (`preset.x shouldBe 0.05`) is a
  change-detector, not a guard: it fails only on intentional edits and cannot tell a good one from
  a bad one. Where a value matters, guard the BEHAVIOUR it buys (render the thing, assert the
  audible property) — and only where the stakes warrant it.
- **No test for what a lower layer already guarantees** (maintainer, 2026-10-03). A removed parameter needs no
  "is refused" row (`tremolo(sync = 4)` throwing): KlangScript refuses an unknown named argument, and its own suite
  tests that. Such a row restates the language, not the change.
- **Coverage findings are judged case by case.** Sometimes the code is expressive enough that a
  test adds nothing. A reviewer finding of the form "X is untested" must name a failure the test
  would catch that READING THE CODE cannot; otherwise it is rejected without ceremony.

### Why this exists

The project has shipped toothless guards before: `vowel(floor = ...)` was a silent no-op (the live path never received the
value — caught only by a later review), and Triangle `flankSamples` was proven a no-op only by a render-effect guard.
Mutation checking is the antidote: it tests the test.

---

## Standard 3: every escape closes one hole (deterministic self-improvement, maintainer, 2026-09-18)

The loop improves itself without experiments. The unit is not a rate over many rounds (the sample
stays too small to estimate one) but a single escaped defect: every CRITICAL or MAJOR that a
review round finds is something the stage before it let through, and each one is classified and
closed ONCE, deterministically, so the same class cannot escape the same way again.

**Classify each CRITICAL/MAJOR by what would have caught it earlier**, and make that thing exist:

| class | what let it through | the fix to the process |
|---|---|---|
| brief | the implementer was not told a constraint or a decided rule | a line in the brief template of `/agent-fleet` or in the rules register |
| checklist | the reviewer template does not ask the question | an item in the `/dsl-design` or `/review-loop` checklist, with the failing scenario as its example |
| test | no test class could see it (a mutation would have stayed green) | a mandatory test pattern for that kind of change (a parity render, a defaults-sync spec, an identity spec) |
| design | it should have been decided before implementing | a "decide before implementing" line in the task doc's step template |
| tooling | a mechanical check would have caught it | a tool in `console/tools/` (`/console-tools`) or a pre-commit grep |

**The signal that a rule failed is recurrence, not a rate.** If a finding of a class that already
has a rule escapes again, the rule's TEXT failed (it was not where the agent read, or it did not
name the scenario), and it is rewritten, not re-stated. One recurrence is enough to act on; that is
what makes the loop deterministic at n = 1.

**What stays a judgement call, set by the maintainer and revisited on evidence:** the effort
ladder, the opening line, the safety valve. The recurrence ledger is the evidence: when round 1
keeps letting through classes that already have a rule, the problem is the tier of round 1, not
the rules.

**The ledger lives in `escape-ledger.md`**, the sibling of this file: one row per escape, the
class it was filed under, and what each one changed. The coordinator appends a row when a step
commits. Open it when you are filing an escape, and BEFORE writing a brief for a change of a kind
that has escaped before, because a repeat is what tells you a rule's text failed rather than its
reader.

## Gotchas

- **Kotlin/JS browser tests: one TeamCity line per module, 1 MB max** (2026-09-27). Kotlin's Karma reporter
  wrote every service message with no newline, so a module's whole run was ONE line of about 250 bytes per test; over
  1 MB the plugin drops it ("too long teamcity service message") and one test's result is lost (an empty failure).
  Printed output does not count, only the test count and name lengths; the line length also swings about 15 KB with the
  random `flowId`, so it fails intermittently near the limit. Fixed by `karma.config.d/one-teamcity-message-per-line.js`
  in `sprudel` and `audio_be` (the file says why); a module growing toward about 4000 JS tests gets the same file.
- **A scripted rename must know what a word is.** A door name that is also an English word (`voices`,
  `spread`, `vibrato`, `compressor`, `body`) rewritten by a bare regex lands in KDoc prose, Lexikon
  strings, tutorial text and even a Kotlin function name (batch G, 2026-09-07: 215 prose sites).
  Rewrite reads only in a call context (an argument, a `.mul(` chain) and let a reviewer grep the
  dotted paths afterwards; the compiler cannot tell prose from code inside a string.
- **Reviewers may run Gradle, under the lock** (maintainer, 2026-10-04): a doubt settled by a run beats a guess; a
  mutant runs as one `mutate` campaign in one lock call (`/agent-fleet`, "Reviewers may build").
- **A refused mutant goes to the worker** (maintainer, 2026-10-16; it replaces the provisional 2026-10-11 rule that
  reviewers only name mutants). Reviewers run their own mutants, each as a `mutate` campaign in one lock call.
  When the safety check refuses a reviewer's call (it has flagged an `rm` that was not
  there, three times in the 2026-10-15 batch, against many calls that passed), the reviewer does not rephrase it: it
  names the mutant and the result it expects in its findings, and the worker runs it in the next fix round. A scratch
  copy (`git archive` inside one lock call) is fine for a measurement.
- **Snapshot the working tree only inside a lock call** (2026-10-08; `review-pack` too). A blind pair runs side by side, and a
  mutation check lives in the REAL tree for the length of its lock call. Reviewer B of tidy step 11 (b) and (c) copied
  the tree without the lock while reviewer A had `polarity = -1.0` mutated in, and its "new side" carried the mutant.
  Copy or `git archive` plus the uncommitted files inside one `console/with-build-lock.sh bash -c` call, and check the
  copy against `git diff HEAD` there.
- **A refused action stays refused, in your scripts too** (2026-10-09). When the safety check refuses a command (an
  `rm -rf`, a git write), check every script you already wrote for the same action before you run it again. Pitch
  step 3b's audio reviewer had an `rm -rf` refused, then ran an older runner script that still held it; nothing
  existed to delete, but a refused action went ahead. Clear output with `find ... -delete` on a named folder.
  Nor a reduced or rephrased form of it (2026-10-10: the harness worker had a combined build-and-snapshot lock call
  refused, then ran the snapshot part alone; harmless, but the refusal was meant to reach the coordinator). Stop and
  report the refusal; the coordinator takes it to the maintainer.
- **Gradle: never run two builds concurrently** — corrupts the sprudel KSP cache; recover with
  `:sprudel:clean`.
- Single spec: `./gradlew :module:jvmTest --tests fully.qualified.SpecName` — UNQUOTED FQCN, no wildcards
  (quoted/wildcard filters match nothing). **One `--tests` per run**: chaining several was seen
  to match nothing at all (2026-07-03, 2026-09-06). Its `No tests found` exit once read as three spurious RED
  verdicts (2026-08-20); `mutate` and `test-digest` read it as NOT-RUN or MISSING, never as a kill.
- **A frontend watcher blocks Gradle only in CONTINUOUS mode** (maintainer, 2026-09-09). What the
  build lock cannot serialize against is a build that keeps rebuilding on its own, which means
  `-t` or `--continuous`. A plain `jsBrowserDevelopmentRun` is not that, so it does not block you.
  Check `ps aux | grep gradle | grep -- "-t \|--continuous"`, not the bare process name. The old
  rule read the process name alone and stalled a whole round of work for nothing.
- Don't fuss over whitespace/blank-line findings — codefactor.io auto-fixes formatting.
- **Generated batches: review the prose, trust the structure.** Across 88 script-generated accessor
  objects (2026-09-07) the reviewers found zero read/update or parameter slips; every finding was
  in the KDoc, the examples, or a claim about the engine. Point the reviewer at meaning
  (engine gates, units, sign, direction), and let the specs and mutation checks cover structure.
- **Background Gradle chains get killed under memory pressure.** The harness stops a background
  command when the machine runs low; a foreground run of the same chain survives. Before a long
  chain, stop the project's own Kotlin compile daemon (the one whose marker file says
  `klangengine`, 4 to 5 GB when warm); Gradle respawns it. Never `pkill -f` a pattern that also
  matches your own shell's command line.

## Changelog

- **2026-12-10**: the rungs are Opus at high, xhigh and max (maintainer, in the coordinator's session:
  "1. opus high 2. opus xhigh 3. opus max"): `reviewer-opus-xhigh` and `reviewer-opus-max` are new,
  `reviewer-fable-medium` and `reviewer-fable-high` are deleted. Levels, tiers and the rules of the ladder are
  unchanged. A deviation from Mission Control's blueprint names, reported there.
- **2026-11-19**: the ladder costs less (maintainer, through Mission Control `fc29a57`, confirmed in this repo: "Yes
  please update the review skill and the xhigh reviewer"): the xhigh rung is gone, the top rung is `fable` high;
  standard code runs rungs 1, 2, 3, strict code 2, 3, 3; `reviewer-fable-xhigh` is deleted. A new step starts at the
  floor, at the last loop's level only when that loop stopped without a clean round. Rung 1 stays `opus` high.
- **2026-11-13**: the blueprint's four rungs, with its agent names (maintainer: "Go ahead, take over the blueprint's
  four rungs"; Mission Control `9310bcc`): rung 1 `reviewer-opus-high`, rung 2 `reviewer-fable-medium`, rung 3
  `reviewer-fable-high`, rung 4 `reviewer-fable-xhigh`; standard code runs rungs 1, 2, 4, strict code 2, 3, 4.
  `reviewer-high` is renamed `reviewer-opus-high`, `reviewer-max` is gone. The "no Fable" rule of 2026-10-24 ends.
- **2026-10-30**: the light lane for look tuning, provisional (weekly meeting, MC-00017). The fixer level, the top
  rung's two charters and "stop and simplify" wait for Mission Control's MC-00036.
- **2026-10-24**: the top rung is Opus 5.5 at max effort, one reviewer, no Fable (maintainer: "No more Fable
  reviewers, instead we will use Opus reviewers on max effort", then "Opus max on the highest review tier. The two
  lower ones stay as they are"). `reviewer-xhigh` (fable) is renamed `reviewer-max` and repinned; the Opus plus
  Fable experiment (KLANG-00328) is suspended. Rounds 1 and 2 unchanged.
- **2026-10-25**: the effort ladder follows the findings, not the round number (maintainer, merged from
  Mission Control's blueprint, MC-00033 `ea3a129`): levels 1 to 3 (session, `reviewer-high`, `reviewer-max`),
  a CRITICAL or MAJOR raises the next round, a clean round stops the loop, new work between rounds is a new
  step; the fixed verdict line in both brief templates. The cause: KLANG-00325's round 3 at max after a clean
  round 2 (`_incidents.md`).

- **2026-09-28**: the ladder stops at xhigh (maintainer: "rounds 3+ on fable with xhigh, no max
  anywhere"). `reviewer-max` is deleted; `reviewer-xhigh` serves round 3 and every later round.

- **2026-09-27**: the audio backend constraints list moved here as `audio-constraints.md`, from the
  audio backend audit brief (§7), which closed that day.

- **2026-09-20**: Standard 3's ledger moved to `escape-ledger.md`, the sibling of this file
  (maintainer: reading the standard should not carry the whole record). The method, the five
  classes and the recurrence rule stay here; the 38 rows live next door. Nothing was dropped.

- **2026-09-18**: the effort ladder per round (round 2 `reviewer-high`, round 3 `reviewer-xhigh`,
  round 4 and later `reviewer-max`, agent definitions in `.claude/agents/`).

- **2026-08-28** — Loop tightened after the envelope-ownership review ran 5 rounds. Evidence both
  ways, recorded honestly: the loop's catches were decisive (the IgniteRenderer onset bug behind
  the guitar knocks, the teardown-fade off-by-one, the shared-envelope leak — all reviewer finds),
  but rounds 3-5 were largely prose churn on text the previous round's fixes had just written, plus
  re-litigation of settled rejections. Changes, per the maintainer: round 1 blind; every later
  round carries the previous findings + triage + fix delta; only CRITICAL/MAJOR loop (MINORs batch
  or go to the user); comment findings only when factually wrong; scope by risk; safety valve cut
  from 5 rounds to 2, then consult. Order refined same day: consecutive rounds are TWO-PHASE —
  the agent reviews first WITHOUT the previous findings, then reconciles against them (withdraw, or
  stick to its judgement by naming what is factually wrong in the rejection reason). Review first,
  context after: fresh eyes stay fresh, and settled findings still stay settled.
- **2026-09-07** — Evidence for the two-phase reconcile from the accessor sweep (four batches, eight
  rounds): the reconcile phase twice proved a triage REASON factually wrong (a file the triage said
  did not exist, an engine claim the triage repeated), and each time the correction mattered.
  Reviewers also caught an inverted engine direction (ducking) that a fix had introduced. Keep the
  phase; it is where triage errors surface.
- **2026-08-28** — Standard 2 scope split into MANDATORY (core: audio_be/audio_bridge/wire/sprudel
  timing core/KSP processors, regression guards and threshold assertions anywhere) and LIGHT
  (direct-oracle surface, UI/docs), per the maintainer; plus two testing principles: no value-echo
  tests, and coverage findings judged case by case ("sometimes the code is expressive enough that
  a test will not add any value"). First loop run under the tightened rules (the E1/E2/E10 change
  set) converged in exactly 2 rounds with zero CRITICAL/MAJOR in round 2 — the two-phase reconcile
  produced clean withdraw/stick verdicts and no re-litigation.

