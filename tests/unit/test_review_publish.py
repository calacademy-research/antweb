#!/usr/bin/env python3
"""tools/review/publish_release.py: the release's folder, the last 10 releases, the README, and a whole publish into
a local repository (before, after, one more page, an eleventh release).

Run: python3 tests/unit/test_review_publish.py   (also in .github/workflows/tests.yaml)
"""
import importlib.util
import json
import os
import shutil
import subprocess
import tempfile
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
spec = importlib.util.spec_from_file_location("publish_release", os.path.join(ROOT, "tools/review/publish_release.py"))
pr = importlib.util.module_from_spec(spec)
spec.loader.exec_module(pr)

A, B, HEAD = "a" * 40, "b" * 40, "c" * 40


def meta(label, sha, **more):
    m = {"label": label, "sha": sha, "scope": "all", "only": "", "extra": "", "started_utc": "2026-12-23 10:00:00",
         "run": "77", "pages": ["home"], "tasks": ["task_box_genus"], "pictures": 2, "changed_files": ["web/index-body.jsp"],
         "changed_pages": ["home"], "why": {"home": ["web/index-body.jsp"]}, "max_height": 12000,
         "header_commit_at_start": sha[:7], "header_commit_at_end": sha[:7]}
    m.update(more)
    return m


class Choices(unittest.TestCase):

    def test_folder_is_the_utc_day_and_the_short_commit(self):
        self.assertEqual(pr.choose_folder([], A, [], "2026-12-23"), ("2026-12-23-aaaaaaaa", None))

    def test_a_later_run_of_the_same_release_finds_its_folder_even_on_another_day(self):
        self.assertEqual(pr.choose_folder(["2026-12-22-aaaaaaaa", "2026-12-21-bbbbbbbb"], A, [], "2026-12-23"), ("2026-12-22-aaaaaaaa", None))

    def test_pictures_taken_before_the_merge_join_the_release(self):
        # before: filed under the pull request's head; after: the merge commit, whose second parent is that head
        self.assertEqual(pr.choose_folder(["2026-12-22-cccccccc"], A, [HEAD], "2026-12-23"), ("2026-12-22-aaaaaaaa", "2026-12-22-cccccccc"))

    def test_bad_input_is_refused(self):
        for sha in ("", "master", "../x", "abc"):
            with self.assertRaises(ValueError):
                pr.choose_folder([], sha, [], "2026-12-23")
        with self.assertRaises(ValueError):
            pr.choose_folder([], A, [], "today")

    def test_only_the_newest_ten_stay(self):
        order = ["r%02d" % n for n in range(1, 13)]
        self.assertEqual(pr.to_delete(order), ["r01", "r02"])
        self.assertEqual(pr.to_delete(order[:10]), [])
        self.assertEqual(pr.KEEP, 10)

    def test_one_more_page_is_not_a_main_run(self):
        self.assertTrue(pr.is_main_run(meta("after", A)))
        self.assertFalse(pr.is_main_run(meta("after", A, extra='["/about.do"]')))
        self.assertFalse(pr.is_main_run(meta("after", A, only="home")))

    def test_readme_says_what_was_shot_and_what_failed(self):
        text = pr.readme("2026-12-23-aaaaaaaa", A, meta("before", A, scope="changed"),
                         meta("after", A, failed=["home phone: HTTP 500"], doubt="The header shows x",
                              unmapped=[["web/curate/x.jsp", "used by /curate.do"]], changed_pages_cut=["about"], cap=20),
                         more_after=["more-99"], previous="2026-12-22-bbbbbbbb")
        for part in ("### Before", "### After", "web/index-body.jsp", "home phone: HTTP 500", "The header shows x",
                     "web/curate/x.jsp", "about", "after/more-99/", "2026-12-22-bbbbbbbb/after/", "inputs[extra]", "2 pictures"):
            self.assertIn(part, text)
        self.assertIn("No pictures yet.", pr.readme("f", A, None, meta("after", A)))
        self.assertNotIn("\u2014", text)


def run(cwd, *args):
    return subprocess.run(["git"] + list(args), cwd=cwd, capture_output=True, text=True, check=True).stdout


class WholePublish(unittest.TestCase):

    def setUp(self):
        self.tmp = tempfile.mkdtemp()
        self.remote = os.path.join(self.tmp, "remote.git")
        run(self.tmp, "init", "-q", "--bare", "-b", "master", self.remote)
        run(self.remote, "config", "uploadpack.allowFilter", "true")
        run(self.remote, "config", "uploadpack.allowAnySHA1InWant", "true")
        self.url = "file://" + self.remote
        self.old = os.getcwd()
        os.chdir(self.tmp)

    def tearDown(self):
        os.chdir(self.old)
        shutil.rmtree(self.tmp, ignore_errors=True)

    def shots(self, m, files):
        d = tempfile.mkdtemp(dir=self.tmp)
        with open(os.path.join(d, "meta.json"), "w") as f:
            json.dump(m, f)
        with open(os.path.join(d, "index.tsv"), "w") as f:
            f.write("key\twidth\n")
        for name, size in files.items():
            with open(os.path.join(d, name), "wb") as f:
                f.write(os.urandom(size))
        return d

    def tree(self):
        return run(self.remote, "ls-tree", "-r", "--name-only", "release-shots").split()

    def test_before_after_more_and_the_eleventh_release(self):
        work = os.path.join(self.tmp, "w")
        # before the merge: the pull request's head; a big picture (over the clone's blob limit) and a small one
        pr.publish(self.shots(meta("before", HEAD, scope="changed", started_utc="2026-12-22 23:50:00"),
                              {"changed-home-desktop.jpg": 300000, "changed-home-phone.jpg": 500}), self.url, work=work)
        self.assertIn("2026-12-22-cccccccc/before/changed-home-desktop.jpg", self.tree())
        # after: the merge commit; the folder takes the release's name, the before pictures stay
        pr.publish(self.shots(meta("after", A, aliases=[HEAD]), {"fixed-home-desktop.jpg": 300000}), self.url, work=work)
        t = self.tree()
        self.assertIn("2026-12-22-aaaaaaaa/before/changed-home-desktop.jpg", t)
        self.assertIn("2026-12-22-aaaaaaaa/after/fixed-home-desktop.jpg", t)
        self.assertIn("2026-12-22-aaaaaaaa/README.md", t)
        self.assertFalse([p for p in t if "cccccccc" in p])
        readme = run(self.remote, "show", "release-shots:2026-12-22-aaaaaaaa/README.md")
        self.assertIn("### Before", readme)
        self.assertNotIn("No pictures yet.", readme)
        # a reviewer asks for one more page: nothing is replaced
        pr.publish(self.shots(meta("after", A, extra='["/about.do"]', run="99"), {"extra-extra_1-desktop.jpg": 800}), self.url, work=work)
        t = self.tree()
        self.assertIn("2026-12-22-aaaaaaaa/after/more-99/extra-extra_1-desktop.jpg", t)
        self.assertIn("2026-12-22-aaaaaaaa/after/fixed-home-desktop.jpg", t)
        self.assertIn("after/more-99/", run(self.remote, "show", "release-shots:2026-12-22-aaaaaaaa/README.md"))
        # a second full "after" run replaces the first one's pictures and keeps the reviewer's
        pr.publish(self.shots(meta("after", A), {"fixed-genus-desktop.jpg": 900}), self.url, work=work)
        t = self.tree()
        self.assertNotIn("2026-12-22-aaaaaaaa/after/fixed-home-desktop.jpg", t)
        self.assertIn("2026-12-22-aaaaaaaa/after/fixed-genus-desktop.jpg", t)
        self.assertIn("2026-12-22-aaaaaaaa/after/more-99/extra-extra_1-desktop.jpg", t)
        self.assertIn("2026-12-22-aaaaaaaa/before/changed-home-desktop.jpg", t)
        # ten more releases: the first one goes, ten stay, and the branch has one commit
        for n in range(10):
            sha = ("%02x" % (n + 16)) * 20
            pr.publish(self.shots(meta("after", sha, started_utc="2026-12-%02d 08:00:00" % (23 + n % 5)), {"fixed-home-desktop.jpg": 700}), self.url, work=work)
        t = self.tree()
        folders = sorted({p.split("/")[0] for p in t if "/" in p})
        self.assertEqual(len(folders), 10)
        self.assertFalse([p for p in t if "aaaaaaaa" in p], "the oldest release is still there")
        self.assertEqual(run(self.remote, "rev-list", "--count", "release-shots").strip(), "1")
        self.assertEqual(len(run(self.remote, "show", "release-shots:releases.tsv").splitlines()), 10)
        self.assertIn("| Release folder |", run(self.remote, "show", "release-shots:README.md"))
        # the previous release is named as the "before" of the fixed set
        last = run(self.remote, "show", "release-shots:releases.tsv").splitlines()[-1].split("\t")[0]
        self.assertIn("/after/`", run(self.remote, "show", "release-shots:%s/README.md" % last))

    def test_nothing_to_publish_is_not_an_error(self):
        empty = tempfile.mkdtemp(dir=self.tmp)
        self.assertEqual(pr.main(["--shots", empty, "--remote", self.url]), 0)

    def test_the_token_is_never_printed(self):
        said = pr.scrub("fatal: unable to access 'https://x-access-token:SECRET@github.com/o/r.git/': The requested URL returned error: 403")
        self.assertNotIn("SECRET", said)
        self.assertIn("https://github.com/o/r.git", said)
        with open(os.path.join(ROOT, "tools/review/publish_release.py")) as f:
            self.assertIn("scrub(r.stderr", f.read())


if __name__ == "__main__":
    unittest.main(verbosity=1)
