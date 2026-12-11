#!/usr/bin/env python3
"""Approved pull requests merge themselves when the release gate opens (Brian Fisher 2026-12-10: "I approve the
auto-merge"). Until now a PR went live only if a Claude session was running when its last check finished; a
restarted session or a used-up usage limit left approved, green work waiting for hours.

The release-gate workflow (master's copy, on every finished Tests, End-to-end, Deploy Staging, Claude review or Test
first run, and every hour) gates each open PR. A PR whose gate exits 0 (GATE OPEN), whose exact head carries the commit
status "approved" written by an approver (APPROVERS), and whose head contains master is merged at the head that was gated. A merge made with the workflow's own token starts no push workflow, so the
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

    def test_merges_only_an_approved_commit_with_an_open_gate_at_the_gated_head(self):
        wf = self.wf
        self.assertIn("APPROVED_CONTEXT: approved", wf)
        i = wf.index('python3 tools/release/gate.py "$pr" > /tmp/gate.txt')
        m = wf.index('/merge"', i)
        between = wf[i:m]
        # approval is a status on the exact head, not a label on the PR (review of 40981e3)
        self.assertIn('commits/$head/statuses', between)
        self.assertIn('[ "$code" = 0 ] && [ "$appr" = success ]', between)
        # only an approver's status counts, never a bot's or a workflow token's (review of 517ab81)
        self.assertIn('.creator.type == \\"User\\"', between)
        self.assertIn("index(\\$who) != null", between)
        self.assertRegex(wf, r"APPROVERS: bpescador\b")
        self.assertNotIn("labels", between)
        # the head contains master's head: what was gated is what lands
        self.assertIn('compare/master...$head', between)
        self.assertIn('[ "$behind" != 0 ]', between)
        self.assertIn('-f sha="$head"', wf[m:m + 300])
        self.assertIn('merge_method=merge', wf[m:m + 300])

    def test_starts_deploy_and_release_itself(self):
        wf = self.wf
        self.assertIn("actions/workflows/deploy.yaml/dispatches", wf)
        self.assertIn("actions/workflows/release.yaml/dispatches", wf)
        self.assertIn('if ! gh api -X POST "repos/$REPO/actions/workflows/deploy.yaml/dispatches"', wf)
        self.assertIn('[ -z "${failed:-}" ]', wf)               # a failed dispatch fails the run
        self.assertIn('files=$(gh api --paginate "repos/$REPO/pulls/$pr/files', wf)
        self.assertNotIn('grep -qx ".version"', wf)                 # grep -q could break the pipe of a paginated list
        self.assertRegex(read(".github/workflows/release.yaml"), r"on:[\s\S]*workflow_dispatch:")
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
