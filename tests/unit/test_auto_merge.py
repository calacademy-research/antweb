#!/usr/bin/env python3
"""Approved pull requests merge themselves when the release gate opens (Brian Fisher 2026-12-10: "I approve the
auto-merge"). Until now a PR went live only if a Claude session was running when its last check finished; a
restarted session or a used-up usage limit left approved, green work waiting for hours.

The release-gate workflow (master's copy, on every finished Tests, End-to-end, Deploy Staging, Claude review or Test
first run, and every hour) gates each open PR. A PR with the label "approved" whose gate exits 0 (GATE OPEN) is
merged at the head that was gated. A merge made with the workflow's own token starts no push workflow, so the
workflow starts Deploy itself (and Release when .version changed); Production smoke run follows Deploy as usual.

Run: python3 tests/unit/test_auto_merge.py
"""
import os
import re
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class AutoMergeTest(unittest.TestCase):

    def setUp(self):
        self.wf = read(".github/workflows/release-gate.yaml")

    def test_merges_only_approved_prs_with_an_open_gate_at_the_gated_head(self):
        wf = self.wf
        self.assertIn('APPROVED_LABEL: approved', wf)
        i = wf.index('python3 tools/release/gate.py "$pr" > /tmp/gate.txt')
        m = wf.index('/merge"', i)
        between = wf[i:m]
        self.assertIn('"$code" = 0', between)                    # only after GATE OPEN
        self.assertIn('$APPROVED_LABEL', between)                 # only with the label
        self.assertIn('-f sha="$head"', wf[m:m + 300])           # at the head that was gated
        self.assertIn('merge_method=merge', wf[m:m + 300])

    def test_starts_deploy_and_release_itself(self):
        wf = self.wf
        self.assertIn("actions/workflows/deploy.yaml/dispatches", wf)
        self.assertIn("actions/workflows/release.yaml/dispatches", wf)
        self.assertRegex(read(".github/workflows/deploy.yaml"), r"on:\n  push:\n    branches:\n      - master\n  workflow_dispatch:")

    def test_permissions_allow_the_merge_and_the_dispatch(self):
        perms = self.wf[self.wf.index("permissions:"):self.wf.index("jobs:")]
        for p in ("contents: write", "pull-requests: write", "actions: write", "statuses: write"):
            self.assertIn(p, perms, p)

    def test_master_code_only(self):
        # the gate and this workflow always run from master: a PR cannot merge itself by changing them
        self.assertIn("ref: master", self.wf)
        self.assertNotIn("pull_request_target", re.sub(r"#.*", "", self.wf))


if __name__ == "__main__":
    unittest.main()
