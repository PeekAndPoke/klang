#!/usr/bin/env python3
"""Tests for docs_lint_local.py's personal-profile rule. Run: python3 test_docs_lint_local.py"""
import os
import sys
import tempfile
import unittest
from unittest import mock

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import docs_lint_local  # noqa: E402


def findings(text):
    lines = text.splitlines()
    return [msg for _, _, msg in docs_lint_local.personal_profiles("x.md", lines)]


class PersonalProfile(unittest.TestCase):

    def test_profiles_are_found(self):
        for link in [
            "https://lk.linkedin.com/in/someone",
            "https://www.linkedin.com/in/someone/",
            "https://www.xing.com/profile/Some_One",
            "https://www.facebook.com/some.one",
            "https://instagram.com/some_one",
            "https://www.tiktok.com/@someone",
            "https://x.com/someone",
            "https://twitter.com/someone",
            "https://mobile.twitter.com/someone",
            "https://www.threads.net/@someone",
            "https://bsky.app/profile/someone.bsky.social",
            "https://mastodon.social/@someone",
            "https://www.facebook.com/watchmaker.joe",
        ]:
            with self.subTest(link=link):
                self.assertEqual(len(findings(f"- Commentary: {link}")), 1)

    def test_work_and_shares_are_not_profiles(self):
        for line in [
            "- Paper: https://www.linkedin.com/pulse/some-article",
            "- A post: https://instagram.com/p/Cabc123",
            "- Share: https://www.facebook.com/sharer/sharer.php?u=x",
            "- Tweet button: https://twitter.com/intent/tweet?text=x",
            "- https://theasc.com/articles/terror-through-lighting",
            "- https://zystrix.com/djammincabs.htm",
            "- https://x.com/someone/status/123",
            "- https://twitter.com/someone/status/123",
            "- https://bsky.app/profile/a.bsky.social/post/3k",
            "- https://mastodon.social/@a/1123",
            "- https://www.tiktok.com/@a/video/1",
            "- https://www.threads.net/@a/post/C1",
            "- https://www.facebook.com/watch/?v=1",
            "- https://www.facebook.com/photo.php?fbid=1",
            "- https://www.facebook.com/someone/videos/123",
            "- https://www.masteringthemix.com/blogs/learn/advanced-limiting-techniques",
        ]:
            with self.subTest(line=line):
                self.assertEqual(findings(line), [])

    def test_profile_ok_lets_a_line_pass(self):
        self.assertEqual(findings("Our own: https://mastodon.social/@klang <!-- profile-ok -->"), [])

    def test_the_rule_runs_on_dated_history_too(self):
        with tempfile.TemporaryDirectory() as root:
            path = os.path.join(root, "docs", "tasks-archive", "2026-12", "old.md")
            os.makedirs(os.path.dirname(path))
            with open(path, "w", encoding="utf-8") as f:
                f.write("- Source: https://www.linkedin.com/in/someone\n")
            with mock.patch.object(sys, "argv", ["docs_lint.py", path]):
                found = list(docs_lint_local.checks(root, [path]))
            self.assertEqual([msg.split(":")[0] for _, _, msg in found], ["personal-profile"])


if __name__ == "__main__":
    unittest.main()
