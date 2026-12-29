#!/usr/bin/env python3
"""Before a full end-to-end run of a pull request with the label full-e2e: wait, on GitHub, until
  1. branch staging holds this pull request's head and its "Deploy Staging" run succeeded four minutes ago, and
  2. the code review of this same head has no blocking issue (rule of 27 Dec 2026).
Every other run (quick runs, the nightly run, runs by hand, correction runs) does not wait.

Why (Brian Fisher, 29 Dec 2026): this wait used to be a script in a chat's workspace, which is stopped when the chat's
turn ends, so a staged pull request sat without its full run until somebody looked. Now staging a head and adding the
label is all that is needed; the run starts by itself.

Exit 0: go on. Exit 1: the review blocks, the staging deploy failed, or nothing was ready in time (said in an ::error::).
Environment: GH_TOKEN, REPO, EVENT, LABELLED (true when the pull request has the label), PR, HEAD; WAIT_MINUTES (default 80).
Staging must be this head or a commit that merges it directly (as the staging step makes it).
Tests: tests/unit/test_wait_ready.py."""
import datetime
import json
import os
import re
import subprocess
import sys
import time

SETTLE_SECONDS = 240      # the site loads its caches after a deploy
# A line that opens with "Blocking" at any heading level, in bold, or after "Part 4 of 4:"; "No blocking issues" is not one.
BLOCKS = re.compile(r"^\s*(#+\s*|\*\*)?((part \d+ of \d+|review)\s*:\s*)?blocking\b", re.I | re.M)
NO_BLOCK = re.compile(r"\bno blocking issues\b", re.I)
REVIEWER = "github-actions[bot]"   # the review workflow posts with the workflow token; a person's comment is no review


def must_wait(event, labelled):
    """Every run of a pull request that has the label full-e2e is a full run (the step "Choose the tests"), so every
    one of them waits: the one the label starts and the one a later push starts."""
    return event == "pull_request" and str(labelled).lower() == "true"


def review(comment_bodies, head):
    """clean, blocks, unclear or none (no review of this head yet), from the bodies of the pull request's comments in
    the order GitHub gives them (oldest first): the newest review of this head decides. A review without a verdict this
    script knows is "unclear" and starts no full run."""
    short = head[:7]
    for body in reversed(list(comment_bodies)):
        if isinstance(body, dict):   # a comment with its author: only the review workflow's own comments count
            if body.get("author") != REVIEWER:
                continue
            body = body.get("body") or ""
        if "claude-review" not in body or "claude-review-stale" in body:
            continue
        if ("Automatic review of " + short) not in body:
            continue
        if BLOCKS.search(body):
            return "blocks"
        return "clean" if NO_BLOCK.search(body) else "unclear"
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


class Refused(Exception):
    """GitHub answered that the request itself is wrong or not allowed: waiting does not help."""


def _api(path, *more):
    done = subprocess.run(["gh", "api", path] + list(more), capture_output=True, text=True)
    if done.returncode != 0:
        m = re.search(r"HTTP (4\d\d)", done.stderr or "")
        if m and m.group(1) != "429":
            raise Refused("%s: %s" % (path, (done.stderr or "").strip()[:200]))
        raise subprocess.CalledProcessError(done.returncode, "gh api " + path)
    return done.stdout


def main():
    env = os.environ
    if not must_wait(env.get("EVENT", ""), env.get("LABELLED", "")):
        print("no wait: not a full run of a pull request with the label full-e2e")
        return 0
    repo, pr, head = env["REPO"], env["PR"], env["HEAD"]
    until = time.time() + 60 * int(env.get("WAIT_MINUTES", "80"))
    last, staging_sha = None, "?"
    while True:
        now = datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
        try:
            commit = json.loads(_api("repos/%s/commits/staging" % repo))
            staging_sha = commit.get("sha", "?")
            # the deploy workflow's own runs of that commit: a list of all runs on staging can leave it out
            runs = json.loads(_api("repos/%s/actions/workflows/deploy-staging.yaml/runs?head_sha=%s&per_page=5" % (repo, staging_sha)))["workflow_runs"]
            # every page of comments, oldest first, one JSON text a line
            lines = _api("repos/%s/issues/%s/comments?per_page=100" % (repo, pr), "--paginate", "--jq", ".[] | {author: .user.login, body: .body} | @json")
            bodies = [json.loads(line) for line in lines.splitlines() if line.strip()]
            site, rev = staged(commit, runs, head, now), review(bodies, head)
        except Refused as e:
            print("::error::GitHub refused a request, no full run: %s" % e)
            return 1
        except (subprocess.CalledProcessError, ValueError, KeyError, OSError) as e:   # GitHub did not answer: try again
            site, rev = "wait", "none"
            print("no answer from GitHub (%s), trying again" % type(e).__name__, flush=True)
        if (site, rev) != last:
            print("%s  staging (%s): %s  code review of %s: %s" % (now, staging_sha[:8], site, head[:7], rev), flush=True)
            last = (site, rev)
        if rev == "blocks":
            print("::error::the code review of %s has a blocking issue: no full run. Fix what is real and push." % head[:7])
            return 1
        # "unclear" (a review of this head without a verdict this script knows) waits like "none": the comment may be
        # completed; the message at the end says which it was.
        if site == "failed":
            print("::error::the staging deploy of this head failed: no full run")
            return 1
        if site == "ready" and rev == "clean":
            return 0
        if time.time() > until:
            print("::error::not ready in time (staging is at %s: %s; code review of %s: %s): no full run. %s" % (staging_sha[:8], site, head[:7], rev,
                  "The review has neither a line that opens with Blocking nor the words no blocking issues: read it." if rev == "unclear"
                  else "Stage the head and ask for the review; a push or adding the label again starts the wait anew."))
            return 1
        time.sleep(30)


if __name__ == "__main__":
    sys.exit(main())
