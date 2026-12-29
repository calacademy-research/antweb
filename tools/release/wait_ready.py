#!/usr/bin/env python3
"""Before a full end-to-end run that the label full-e2e asked for: wait, on GitHub, until
  1. branch staging holds this pull request's head and its "Deploy Staging" run succeeded four minutes ago, and
  2. the code review of this same head has no blocking issue (rule of 27 Dec 2026).
Every other run (quick runs, the nightly run, runs by hand, correction runs) does not wait.

Why (Brian Fisher, 29 Dec 2026): this wait used to be a script in a chat's workspace, which is stopped when the chat's
turn ends, so a staged pull request sat without its full run until somebody looked. Now staging a head and adding the
label is all that is needed; the run starts by itself.

Exit 0: go on. Exit 1: the review blocks, the staging deploy failed, or nothing was ready in time (said in an ::error::).
Environment: GH_TOKEN, REPO, EVENT, ACTION, LABEL, PR, HEAD; WAIT_MINUTES (default 80).
Tests: tests/unit/test_wait_ready.py."""
import datetime
import json
import os
import re
import subprocess
import sys
import time

SETTLE_SECONDS = 240      # the site loads its caches after a deploy
BLOCKS = re.compile(r"^(#+ .*: )?blocking issues|^### Blocking|^#+ .*\bblocking issues\b", re.I | re.M)
NO_BLOCK = re.compile(r"^#+ *No blocking issues", re.I | re.M)


def must_wait(event, action, label):
    return event == "pull_request" and action == "labeled" and label == "full-e2e"


def review(comment_bodies, head):
    """clean, blocks or none (no review of this head yet), from the bodies of the pull request's comments."""
    short = head[:7]
    for body in comment_bodies:
        if "claude-review" not in body or "claude-review-stale" in body:
            continue
        if ("Automatic review of " + short) not in body:
            continue
        if NO_BLOCK.search(body):
            return "clean"
        return "blocks" if BLOCKS.search(body) else "clean"
    return "none"


def _time(text):
    return datetime.datetime.strptime(text, "%Y-%m-%dT%H:%M:%SZ").replace(tzinfo=datetime.timezone.utc)


def staged(staging_commit, runs, head, now):
    """ready, wait or failed: staging's newest commit merges this head, and its deploy succeeded SETTLE_SECONDS ago."""
    if head not in [p.get("sha") for p in staging_commit.get("parents", [])] and staging_commit.get("sha") != head:
        return "wait"
    mine = [r for r in runs if r.get("name") == "Deploy Staging" and r.get("head_sha") == staging_commit.get("sha")]
    if not mine:
        return "wait"
    run = mine[0]
    if run.get("status") != "completed":
        return "wait"
    if run.get("conclusion") != "success":
        return "failed"
    return "ready" if (_time(now) - _time(run["updated_at"])).total_seconds() >= SETTLE_SECONDS else "wait"


def _api(path, jq=None):
    cmd = ["gh", "api", path] + (["--jq", jq] if jq else [])
    return subprocess.run(cmd, capture_output=True, text=True, check=True).stdout


def main():
    env = os.environ
    if not must_wait(env.get("EVENT", ""), env.get("ACTION", ""), env.get("LABEL", "")):
        print("no wait: not a full run asked for by the label full-e2e")
        return 0
    repo, pr, head = env["REPO"], env["PR"], env["HEAD"]
    until = time.time() + 60 * int(env.get("WAIT_MINUTES", "80"))
    last = None
    while True:
        now = datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
        try:
            commit = json.loads(_api("repos/%s/commits/staging" % repo))
            runs = json.loads(_api("repos/%s/actions/runs?branch=staging&per_page=10" % repo))["workflow_runs"]
            bodies = json.loads(_api("repos/%s/issues/%s/comments?per_page=100" % (repo, pr), "[.[].body]"))
            site, rev = staged(commit, runs, head, now), review(bodies, head)
        except (subprocess.CalledProcessError, ValueError, KeyError) as e:   # GitHub did not answer: try again
            site, rev = "wait", "none"
            print("no answer from GitHub (%s), trying again" % type(e).__name__)
        if (site, rev) != last:
            print("%s  staging: %s  code review of %s: %s" % (now, site, head[:7], rev), flush=True)
            last = (site, rev)
        if rev == "blocks":
            print("::error::the code review of %s has a blocking issue: no full run. Fix what is real and push." % head[:7])
            return 1
        if site == "failed":
            print("::error::the staging deploy of this head failed: no full run")
            return 1
        if site == "ready" and rev == "clean":
            return 0
        if time.time() > until:
            print("::error::not ready in time (staging: %s, code review: %s): no full run. Stage the head and ask for the review, then add the label again." % (site, rev))
            return 1
        time.sleep(30)


if __name__ == "__main__":
    sys.exit(main())
