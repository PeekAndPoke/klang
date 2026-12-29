#!/usr/bin/env python3
"""Tests of soundlab without the renderer: python3 console/tools/soundlab/test_soundlab.py"""
import os
import random
import sys
import tempfile
import unittest
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import soundlab as lab  # noqa: E402


def tone(freq, seconds, level=0.5):
    mono = level * np.sin(2 * np.pi * freq * np.arange(int(seconds * lab.RATE)) / lab.RATE)
    return np.stack([mono, mono], axis=1)


class SongCode(unittest.TestCase):
    def test_reads_the_code_and_the_tempo(self):
        code, rpm = lab.song_code('rpm = 36.0,\n code = """let a = 1 // ${\'$\'}x"""')
        self.assertEqual(("let a = 1 // $x", 36.0), (code, rpm))

    def test_refuses_a_kotlin_template(self):
        with self.assertRaises(lab.LabError):
            lab.song_code('rpm = 36.0, code = """${other}"""')

    def test_every_built_in_song_is_read_or_refused_with_a_reason(self):
        read = 0

        for path in (lab.ROOT / lab.SONGS).glob("*.kt"):
            try:
                read += bool(lab.read_song(path.stem)[0])
            except lab.LabError:
                pass

        self.assertGreater(read, 0)

    def test_an_edit_must_hit_exactly_once(self):
        self.assertEqual("a x c", lab.swap("a b c", "b", "x"))

        for code in ("a c", "b b"):
            with self.assertRaises(lab.LabError):
                lab.swap(code, "b", "x")

    def test_a_knob_keeps_its_comment_and_its_namesakes(self):
        code = "let kick = 1.07    // loud?\nlet kickLevel = 2\n"
        self.assertEqual("let kick = 0.5    // loud?\nlet kickLevel = 2\n", lab.set_knob(code, "kick", 0.5))

        with self.assertRaises(lab.LabError):
            lab.set_knob(code, "snare", 1)

    def test_a_variant_applies_everything_it_names(self):
        spec = {"set": {"a": 2}, "edits": [["old", "new"]], "before": [["let b", "let c = 3"]]}
        self.assertEqual("let a = 2\nlet c = 3\n\nlet b = new", lab.make_variant("let a = 1\nlet b = old", spec))

        with self.assertRaises(lab.LabError):
            lab.make_variant("x", {"edit": []})

    def test_the_seed_is_pinned_and_the_section_moved(self):
        self.assertEqual("export song = x.seed(pure(0.5))\n", lab.finish("export song = x.seed(sineOfDay)", 0))
        self.assertTrue(lab.finish("export song = x", 8).endswith("\nsong.early(8)\n"))

        with self.assertRaises(lab.LabError):
            lab.finish("stack(a)", 8)


class Engine(unittest.TestCase):
    def test_a_newer_source_or_a_lost_part_asks_for_a_build(self):
        with tempfile.TemporaryDirectory() as folder:
            jar, source, classpath = (Path(folder) / n for n in ("a.jar", "A.kt", "classpath.txt"))
            self.assertIsNotNone(lab.stale_reason(classpath, []))
            jar.write_text("")
            source.write_text("")
            classpath.write_text(str(jar))
            os.utime(source, (100, 100))
            os.utime(classpath, (200, 200))
            self.assertIsNone(lab.stale_reason(classpath, [source]))
            os.utime(source, (300, 300))
            self.assertIn("A.kt", lab.stale_reason(classpath, [source]))
            jar.unlink()
            self.assertIn("a.jar", lab.stale_reason(classpath, []))

    def test_only_parts_that_exist_are_kept(self):
        with tempfile.TemporaryDirectory() as folder:
            self.assertEqual(folder, lab.existing_parts(os.pathsep.join([folder, folder + "/never"])))

    def test_songs_and_tests_are_no_engine_sources(self):
        names = [str(p.relative_to(lab.ROOT)) for p in lab.engine_sources()]
        self.assertTrue(any(n.startswith("audio_be/src/commonMain/") for n in names))
        self.assertFalse([n for n in names if n.startswith(lab.SONGS) or "Test/" in n or "/jsMain/" in n])


class Measuring(unittest.TestCase):
    def test_finds_each_hit_once(self):
        track = np.zeros((lab.RATE * 2, 2))

        for start in (0.5, 1.0, 1.6):
            i = int(start * lab.RATE)
            track[i:i + 4800] = tone(200, 0.1)

        found = [h / lab.RATE for h in lab.find_hits(track)]
        self.assertEqual(3, len(found))
        np.testing.assert_allclose(found, [0.5, 1.0, 1.6], atol=0.002)
        self.assertEqual([], lab.find_hits(np.zeros((1000, 2))))

    def test_leaks_of_the_band_are_no_hits(self):
        rate, silent = lab.RATE, np.zeros((lab.RATE * 6, 2))
        without = tone(200, 6, 0.1)
        mix = without.copy()
        mix[rate * 3:] += tone(500, 3, 0.1)
        hits = [100, rate * 3, rate * 4, rate * 5 + 10]
        self.assertEqual(hits[1:], lab.drop_leaks(hits, silent, mix, without))
        # the band still sounds in the render of the part alone: the part's first two seconds go too
        self.assertEqual(hits[3:], lab.drop_leaks(hits, without, mix, without))
        self.assertEqual([], lab.drop_leaks(hits, silent, without, without))

    def test_a_tone_lands_in_its_band_and_twice_the_level_is_6_db(self):
        quiet, loud = (lab.band_power(tone(1000, 0.2, level), [0], 0.0, 0.05) for level in (0.2, 0.4))
        self.assertEqual((700, 1500), lab.BANDS[int(np.argmax(quiet))])
        self.assertAlmostEqual(6.02, float(lab.to_db(loud)[4] - lab.to_db(quiet)[4]), places=1)

    def test_a_window_past_the_end_is_left_out(self):
        self.assertIsNone(lab.band_power(tone(1000, 0.02), [0], 0.0, 0.05))

    def test_a_steady_tone_does_not_swing_and_a_pulsing_one_does(self):
        steady = tone(1000, 2)
        pulse = steady * np.where(np.arange(len(steady)) // 6000 % 2, 1.0, 0.5)[:, None]
        self.assertLess(lab.loudness_swing(steady), 0.2)
        self.assertAlmostEqual(6.0, lab.loudness_swing(pulse), delta=0.5)

    def test_files_are_only_turned_down(self):
        gains = lab.matching_gains({"a": -11.0, "b": -17.02})
        self.assertAlmostEqual(0.5, gains["a"], places=3)
        self.assertEqual(1.0, gains["b"])

    def test_a_wav_survives_the_round_trip(self):
        with tempfile.TemporaryDirectory() as folder:
            path, sound = Path(folder) / "a.wav", tone(440, 0.1)
            lab.write_wav(path, sound)
            np.testing.assert_allclose(lab.read_wav(path), sound, atol=1e-4)


class Names(unittest.TestCase):
    def test_plain_names_make_file_names_and_blind_ones_hide(self):
        self.assertEqual({"less metal": "less-metal"}, lab.listening_names(["less metal"], False))
        orders = {tuple(lab.listening_names(["x", "y", "z"], True, random.Random(i))[n] for n in "xyz") for i in range(20)}
        self.assertTrue(all(sorted(o) == ["A", "B", "C"] for o in orders))
        self.assertGreater(len(orders), 1)


if __name__ == "__main__":
    unittest.main()
