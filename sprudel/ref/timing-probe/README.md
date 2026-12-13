# Timing probe (scratch tools, kept for reference)

The tools behind the timing measurements of 2026-12-12 and 13 (KLANG-00508, the doubles experiment, the finer T).
Kept on this branch only; not on main. The Kotlin specs carry a `.txt` suffix so they never compile here.

- `probe/ProbeSpec.kt.txt`: the composition sweep, split queries, nudges, slot law. `probe23/` is its variant with
  steps of 23 and 29.
- `SongOnsetProbeSpec.kt.txt`: every onset of every built-in song over 64 cycles.
- The scripts: `table.py` and `comp.py` score a probe output against a reference, `songs.py` compares two song dumps
  as multisets, `setT.py` swaps T, the `*.sh` files are the run scripts (with the worktree's own lock file and low
  priority).

To run: copy a spec to `sprudel/src/jvmTest/kotlin/` without the `.txt`, set its output path (an absolute path near
its end) and run it under `console/with-build-lock.sh` without incremental Kotlin compilation. The exact reference
is 54f4e7d90 with `T = 670442572800`; the 23/29 reference is main with T times 667. Paths inside the scripts point
at the worktree they ran in; adjust them.
