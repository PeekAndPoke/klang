#!/usr/bin/env python3
"""Tries many versions of one sound inside its song: renders them side by side, measures them, writes listening files.

  soundlab.py run <plan.json>       render, print the scorecard, write the listening files
  soundlab.py code <song>           print a song's KlangScript code, to copy the exact text for an edit
  soundlab.py engine                build the renderer now (run does it by itself when the engine's source changed)

plan:
  {"song": "DerSchmetterling",      a built-in song (its Kotlin file name), or a path to a .klang file
   "part": "snare.apply(snare_arrange)",   the sound under test, as it stands in the song's stack; found exactly once
                                    (a short name found more than once: give its indentation too, "    lowtom")
   "from": 0, "cycles": 18,         where in the song and how much; the beginning by default
   "rpm": 36,                       only for a .klang file; a built-in song brings its own
   "today": true,                   also render the song as it is, named "today"
   "blind": false,                  true: listening files named A, B, C ... in random order, the names in KEY.txt
   "out": "tmp/soundlab/snare-1",   the output folder, from the repo root
   "variants": {
     "less metal": {"set": {"snareMetal": 0.35}},                    a new value for a `let` line
     "new kick":   {"edits": [["x.sound(old)", "x.sound(new)"]],     exact text, each found exactly once
                    "before": [["let metalSnare = ", "let new = ..."]]}}}   text put in front of an anchor

The song is never written to: every version is a copy in <out>/work.

What each version gets: three renders (the mix, the mix without the part, the part alone), all with the same pinned seed.
The scorecard shows, per frequency band, what a hit of the part adds to the finished mix. Negative numbers are what it
takes away from the others through the limiter. No agent can listen: the numbers explain, the maintainer's ear decides.
The listening files are matched in loudness (all turned down to the quietest), so none wins by being louder.

Why it is fast: Gradle starts once per engine change, not once per render. Its classpath is kept in tmp/soundlab/engine,
and the renderer is started on it directly, several at once at low priority. When an engine source is newer than that
classpath, the engine is built first (under the build lock), so a render never plays an old engine. An edit in
`builtinsongs/` needs no build: the song's code is read from the file.

Needs numpy, ffmpeg (for loudness) and a JDK (JAVA_HOME, or java on the PATH).
"""
import argparse
import concurrent.futures
import json
import os
import random
import re
import shutil
import subprocess
import sys
import time
import wave
from pathlib import Path

import numpy as np

ROOT = Path(__file__).resolve().parents[3]
SONGS = "apps/common/src/commonMain/kotlin/builtinsongs"
ENGINE = ROOT / "tmp/soundlab/engine"
MAIN_CLASS = "io.peekandpoke.klang.studio.CliKt"
RATE = 48000
BANDS = [(25, 45), (45, 100), (100, 300), (300, 700), (700, 1500), (1500, 3000), (3000, 5000), (5000, 9000), (9000, 16000)]
WINDOWS = [("0-50 ms", 0.0, 0.05), ("50-150 ms", 0.05, 0.15)]

INIT_SCRIPT = """gradle.taskGraph.whenReady {
    allTasks.filterIsInstance<JavaExec>().filter { it.name == "runCli" }.forEach { task ->
        File(System.getenv("SOUNDLAB_CLASSPATH")).writeText(task.classpath.asPath)
    }
}
"""


class LabError(Exception):
    """Something in the plan or on the machine that the person running the tool can fix."""


# The song's code ------------------------------------------------------------------------------------------------------


def read_song(name, root=ROOT):
    """The KlangScript code of a song and its tempo (None for a .klang file, which has no tempo of its own)."""
    path = Path(name)

    if path.suffix == ".klang":
        path = path if path.is_absolute() else root / path

        if not path.is_file():
            raise LabError(f"no such file: {path}")

        return path.read_text(), None

    path = root / SONGS / f"{name}.kt"

    if not path.is_file():
        known = ", ".join(sorted(p.stem for p in (root / SONGS).glob("*.kt")))
        raise LabError(f"no built-in song {name}; there are: {known}")

    return song_code(path.read_text(), name)


def song_code(kotlin, name="the song"):
    codes = re.findall(r'\bcode\s*=\s*"""(.*?)"""', kotlin, re.S)
    tempo = re.search(r"\brpm\s*=\s*([\d.]+)", kotlin)

    if len(codes) != 1 or not tempo:
        raise LabError(f"{name}: expected one code block and an rpm, found {len(codes)} and {'one' if tempo else 'none'}")

    code = codes[0].replace("${'$'}", "$")

    if "${" in code:
        raise LabError(f"{name}: the code holds a Kotlin template; give the finished code as a .klang file")

    return code, float(tempo.group(1))


def swap(code, old, new):
    """Replaces a text that must stand exactly once, so an edit can neither miss nor hit a second place."""
    count = code.count(old)

    if count != 1:
        raise LabError(f"found {count} times, expected once: {old!r}")

    return code.replace(old, new)


def set_knob(code, name, value):
    pattern = re.compile(rf"^(let {re.escape(name)}\s*=\s*)([^\s/]+)", re.M)

    if len(pattern.findall(code)) != 1:
        raise LabError(f"expected one line 'let {name} = <value>', found {len(pattern.findall(code))}")

    return pattern.sub(lambda m: f"{m.group(1)}{value}", code)


def make_variant(code, spec):
    unknown = set(spec) - {"set", "edits", "before"}

    if unknown:
        raise LabError(f"unknown in a variant: {', '.join(sorted(unknown))}")

    for name, value in spec.get("set", {}).items():
        code = set_knob(code, name, value)

    for old, new in spec.get("edits", []):
        code = swap(code, old, new)

    for anchor, text in spec.get("before", []):
        code = swap(code, anchor, f"{text}\n\n{anchor}")

    return code


def finish(code, start):
    """The seed pinned (songs take it from the time of day), and the section moved to the start."""
    code = code.replace("sineOfDay", "pure(0.5)").rstrip() + "\n"

    if start == 0:
        return code

    if not re.search(r"^(export|let) (let )?song\b", code, re.M):
        raise LabError("\"from\" needs a song that ends in 'export song = ...'")

    return f"{code}\nsong.early({start})\n"


# The renderer ---------------------------------------------------------------------------------------------------------


def engine_sources(root=ROOT):
    """The files a build of the renderer reads. Tests, browser code and the songs are not among them."""
    listed = subprocess.run(
        ["git", "-C", str(root), "ls-files", "-co", "--exclude-standard", "--", "*.kt", "*.kts", "gradle.properties", "*.toml"],
        capture_output=True, text=True, check=True).stdout.splitlines()
    skip = re.compile(r"(^|/)src/(\w*Test|js\w*|wasm\w*)/|^" + re.escape(SONGS) + "/")

    return [root / f for f in listed if not skip.search(f)]


def stale_reason(classpath, sources):
    if not classpath.is_file():
        return "there is no built renderer yet"

    missing = [p for p in classpath.read_text().split(os.pathsep) if not Path(p).exists()]

    if missing:
        return f"a part of the built renderer is gone: {missing[0]}"

    built = classpath.stat().st_mtime
    newer = [p for p in sources if p.exists() and p.stat().st_mtime > built]

    return f"changed since the last build: {newer[0]} ({len(newer)} file(s))" if newer else None


def existing_parts(classpath):
    return os.pathsep.join(p for p in classpath.split(os.pathsep) if Path(p).exists())


def build_engine():
    ENGINE.mkdir(parents=True, exist_ok=True)
    init, fresh, log = ENGINE / "classpath.init.gradle.kts", ENGINE / "classpath.new", ENGINE / "build.log"
    init.write_text(INIT_SCRIPT)
    fresh.unlink(missing_ok=True)
    started = time.time()

    with open(log, "w") as out:
        done = subprocess.run(
            ["console/with-build-lock.sh", "./gradlew", "-q", "-I", str(init), ":apps:studio:runCli", "--args=--help"],
            cwd=ROOT, stdout=out, stderr=subprocess.STDOUT, env={**os.environ, "SOUNDLAB_CLASSPATH": str(fresh)})

    if done.returncode != 0 or not fresh.is_file():
        raise LabError(f"the engine build failed (exit {done.returncode}); see {log}")

    # Gradle also names folders of modules without Java code or resources, which never exist: a missing one later on
    # would read as a lost build.
    fresh.write_text(existing_parts(fresh.read_text()))
    # Dated to the build's start: a source saved while it ran counts as newer, and is built the next time.
    os.utime(fresh, (started, started))
    fresh.replace(ENGINE / "classpath.txt")
    print(f"engine built in {time.time() - started:.0f} s")


def find_java():
    home = os.environ.get("JAVA_HOME")
    java = str(Path(home) / "bin/java") if home else shutil.which("java")

    if not java or not Path(java).exists():
        raise LabError("no java found; set JAVA_HOME")

    return java


def render(java, classpath, script, cycles, rpm):
    """One render. The command exits 0 on a song that does not compile, so its log and its file are what counts."""
    target, log = script.with_suffix(".wav"), script.with_suffix(".log")
    target.unlink(missing_ok=True)

    with open(log, "w") as out:
        done = subprocess.run(
            ["nice", "-n", "10", java, "-XX:ActiveProcessorCount=2", "-cp", classpath, MAIN_CLASS, "klang:record:wav",
             "--file", str(script), "--cycles", str(cycles), "--rpm", str(rpm), "--tail", "0.3", "-o", str(target)],
            cwd=ROOT, stdout=out, stderr=subprocess.STDOUT)

    if done.returncode != 0 or "Done!" not in log.read_text() or not target.is_file():
        raise LabError(f"the render of {script.stem} failed; see {log}")


# Measuring ------------------------------------------------------------------------------------------------------------


def read_wav(path):
    with wave.open(str(path)) as w:
        if (w.getsampwidth(), w.getnchannels(), w.getframerate()) != (2, 2, RATE):
            raise LabError(f"{path}: expected 16 bit stereo at {RATE} Hz")

        return np.frombuffer(w.readframes(w.getnframes()), "<i2").reshape(-1, 2) / 32768.0


def write_wav(path, samples):
    with wave.open(str(path), "wb") as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(np.clip(np.round(samples * 32768), -32768, 32767).astype("<i2").tobytes())


def to_db(power):
    return 10 * np.log10(np.asarray(power) + 1e-12)


def find_hits(alone, gap=0.12):
    """Where the part hits, in samples: each time it rises over an eighth of its peak after a pause of [gap] seconds."""
    level = np.abs(alone).max(axis=1)

    if level.max() < 1e-4:
        return []

    loud = np.nonzero(level > level.max() * 0.12)[0]
    starts = np.concatenate([[True], np.diff(loud) > gap * RATE])

    return loud[starts].tolist()


def drop_leaks(hits, alone, mix, without, fade=2 * RATE):
    """
    Only the hits that are the part's own. A solo fades the others out over 1.5 s, so their first notes leak into the
    render of the part alone. With the seed pinned, the mixes with and without the part are the same until the part
    sounds: hits before that are leaks. When the others were not silent for [fade] by then, its first hits go as well.
    """
    length = min(len(mix), len(without))
    differs = np.nonzero(np.abs(mix[:length] - without[:length]).max(axis=1) > 0.001)[0]


    if not len(differs):
        return []

    first = int(differs[0]) - RATE // 50
    faded = first >= fade and np.abs(alone[first - fade:first]).max() < 0.001

    return [h for h in hits if h >= (first if faded else first + fade)]


def band_power(samples, hits, start, end):
    """The mean power per band in a window after each hit."""
    first, length = int(start * RATE), int((end - start) * RATE)
    fade = np.ones(length)
    fade[-96:] = np.linspace(1, 0, 96)
    freqs = np.fft.rfftfreq(16384, 1 / RATE)
    mono, found = samples.mean(axis=1), []

    for hit in hits:
        piece = mono[hit + first:hit + first + length]

        if len(piece) == length:
            power = np.abs(np.fft.rfft(piece * fade, 16384)) ** 2 / length
            found.append([power[(freqs >= low) & (freqs < high)].sum() for low, high in BANDS])

    return np.mean(found, axis=0) if found else None


def loudness_swing(samples):
    """How much the level moves within half a second, in dB: what is heard as dynamics, or as pumping."""
    mono = samples.mean(axis=1)
    step = RATE // 100
    blocks = (mono[:len(mono) // step * step] ** 2).reshape(-1, step).mean(axis=1)
    level = to_db(np.convolve(blocks, np.ones(4) / 4, "same"))
    spans = [level[i:i + 50] for i in range(0, len(level) - 49, 25)]
    spans = [s for s in spans if s.max() > -50]

    return float(np.mean([np.percentile(s, 95) - np.percentile(s, 5) for s in spans])) if spans else 0.0


def loudness(path):
    out = subprocess.run(["ffmpeg", "-nostats", "-i", str(path), "-af", "ebur128", "-f", "null", "-"],
                         capture_output=True, text=True).stderr
    found = re.findall(r"I:\s+(-?[\d.]+) LUFS", out)

    if not found:
        raise LabError(f"ffmpeg gave no loudness for {path}")

    return float(found[-1])


def matching_gains(levels):
    """Every file turned down to the quietest one: turning up could clip."""
    quietest = min(levels.values())

    return {name: 10 ** ((quietest - level) / 20) for name, level in levels.items()}


def listening_names(names, blind, rng=random):
    if not blind:
        return {name: re.sub(r"[^\w.-]+", "-", name) for name in names}

    shuffled = list(names)
    rng.shuffle(shuffled)

    return {name: chr(ord("A") + i) for i, name in enumerate(shuffled)}


# The run --------------------------------------------------------------------------------------------------------------


def load_plan(path):
    plan = json.loads(Path(path).read_text())
    unknown = set(plan) - {"song", "part", "from", "cycles", "rpm", "today", "blind", "out", "variants"}
    missing = {"song", "part", "out", "variants"} - set(plan)

    if unknown or missing:
        raise LabError(f"the plan: unknown {sorted(unknown)}, missing {sorted(missing)}")

    names = ["today"] * plan.get("today", True) + list(plan["variants"])
    files = listening_names(names, False)

    if "today" in plan["variants"] or len(set(files.values())) != len(names):
        raise LabError("two variants would share a file name, or one is called 'today'")

    if not 1 <= len(names) <= 26:
        raise LabError("a plan holds 1 to 26 versions")

    return plan


def write_scripts(plan, code, work):
    """The three scripts of every version, by version name."""
    versions = {"today": code} if plan.get("today", True) else {}

    for name, spec in plan["variants"].items():
        try:
            versions[name] = make_variant(code, spec)
        except LabError as e:
            raise LabError(f"variant {name!r}: {e}") from None

    part, start, scripts = plan["part"], plan.get("from", 0), {}

    for name, version in versions.items():
        stem = listening_names([name], False)[name]
        scripts[name] = {
            "mix": (work / f"{stem}.mix.klang", version),
            "without": (work / f"{stem}.without.klang", swap(version, part, f"{part}.mute()")),
            "alone": (work / f"{stem}.alone.klang", swap(version, part, f"{part}.solo(1)")),
        }

        for path, text in scripts[name].values():
            path.write_text(finish(text, start))

    return {name: {kind: path for kind, (path, _) in kinds.items()} for name, kinds in scripts.items()}


def print_scorecard(scripts):
    print("\nWhat a hit adds to the finished mix, in dB per band (Hz)\n")
    print(f"{'':30s}" + " ".join(f"{low:>6}" for low, _ in BANDS))

    for name, files in scripts.items():
        mix, without, alone = (read_wav(files[kind].with_suffix(".wav")) for kind in ("mix", "without", "alone"))
        hits = drop_leaks(find_hits(alone), alone, mix, without)

        if not hits:
            print(f"{name:20s} the part is silent in this section")
            continue

        for label, start, end in WINDOWS:
            heard, rest = band_power(mix, hits, start, end), band_power(without, hits, start, end)

            if heard is not None and rest is not None:
                print(f"{name[:19]:20s}{label:10s}" + " ".join(f"{v:6.1f}" for v in to_db(heard) - to_db(rest)))

        print(f"{'':20s}{len(hits)} hits, the first at {hits[0] / RATE:.1f} s; "
              f"alone: peak {20 * np.log10(np.abs(alone).max()):.1f} dB; the mix: swing {loudness_swing(mix):.1f} dB")


def run(plan_path):
    plan = load_plan(plan_path)
    code, own_rpm = read_song(plan["song"])
    rpm = plan.get("rpm", own_rpm)

    if rpm is None:
        raise LabError("a .klang file needs \"rpm\" in the plan")

    out = ROOT / plan["out"]
    work = out / "work"
    work.mkdir(parents=True, exist_ok=True)
    scripts = write_scripts(plan, code, work)
    java, classpath = find_java(), ENGINE / "classpath.txt"
    reason = stale_reason(classpath, engine_sources())

    if reason:
        print(f"building the engine first: {reason}", flush=True)
        build_engine()

    jobs = [path for files in scripts.values() for path in files.values()]
    started = time.time()

    with concurrent.futures.ThreadPoolExecutor(max(1, (os.cpu_count() or 2) // 2)) as pool:
        cycles, parts = plan.get("cycles", 18), classpath.read_text()
        list(pool.map(lambda path: render(java, parts, path, cycles, rpm), jobs))

    print(f"{len(jobs)} renders of {cycles * 60 / rpm:.0f} s in {time.time() - started:.0f} s")
    print_scorecard(scripts)

    levels = {name: loudness(files["mix"].with_suffix(".wav")) for name, files in scripts.items()}
    gains = matching_gains(levels)
    names = listening_names(scripts, plan.get("blind", False))
    print("\nTo listen, all at the same loudness")

    for name in sorted(names, key=names.get):
        target = out / f"{names[name]}.wav"
        write_wav(target, read_wav(scripts[name]["mix"].with_suffix(".wav")) * gains[name])
        print(f"  {target}" + ("" if plan.get("blind") else f"   (was {levels[name]:.1f} LUFS)"))

    if plan.get("blind"):
        (out / "KEY.txt").write_text("".join(f"{names[n]} {n}\n" for n in sorted(names, key=names.get)))
        print(f"  the names: {out / 'KEY.txt'}")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("run").add_argument("plan")
    commands.add_parser("code").add_argument("song")
    commands.add_parser("engine")
    args = parser.parse_args()

    try:
        if args.command == "run":
            run(args.plan)
        elif args.command == "code":
            print(read_song(args.song)[0], end="")
        else:
            build_engine()
    except LabError as e:
        sys.exit(f"soundlab: {e}")


if __name__ == "__main__":
    main()
