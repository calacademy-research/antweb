"""A full run asked for by the label full-e2e waits by itself, on GitHub, until staging has the pull request's head and
the code review of that head has no blocking issue (tools/release/wait_ready.py; Brian Fisher, 29 Dec 2026: the wait
used to run in a chat's workspace and stopped whenever the chat's turn ended). Rule of 27 Dec 2026: the full run starts
only when the code review of the SAME head has no blocking issue."""
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, os.path.join(ROOT, "tools", "release"))
import wait_ready as w  # noqa: E402

HEAD = "203679e2a09f8d8afbb1dde82a8509dff73f266b"
CLEAN = "<!-- claude-review -->\n### No blocking issues\n\ntext\n<sub>Automatic review of 203679e by `m`.</sub>"


def test_only_the_label_full_e2e_waits():
    assert w.must_wait("pull_request", "labeled", "full-e2e")
    assert not w.must_wait("pull_request", "labeled", "other")
    assert not w.must_wait("pull_request", "synchronize", "")
    assert not w.must_wait("schedule", "", "")
    assert not w.must_wait("workflow_dispatch", "", "")


def test_the_review_of_this_head():
    assert w.review([CLEAN], HEAD) == "clean"
    assert w.review([], HEAD) == "none"
    assert w.review(["a comment by a person"], HEAD) == "none"
    assert w.review([CLEAN.replace("203679e", "36904503")], HEAD) == "none", "the review of an older head does not count"
    assert w.review([CLEAN + "\n<!-- claude-review-stale -->"], HEAD) == "none"
    assert w.review([CLEAN.replace("### No blocking issues", "### Blocking issues\n\n1. a fault")], HEAD) == "blocks"
    assert w.review([CLEAN.replace("### No blocking issues", "## Review: blocking issues")], HEAD) == "blocks"


def test_staging_has_this_head_and_its_deploy_is_four_minutes_old():
    commit = {"sha": "9e33", "parents": [{"sha": HEAD}, {"sha": "old"}]}
    done = [{"name": "Deploy Staging", "head_sha": "9e33", "status": "completed", "conclusion": "success", "updated_at": "2026-12-29T14:12:00Z"}]
    assert w.staged(commit, done, HEAD, now="2026-12-29T14:16:00Z") == "ready"
    assert w.staged(commit, done, HEAD, now="2026-12-29T14:13:00Z") == "wait", "the site needs four minutes after a deploy"
    assert w.staged(commit, [dict(done[0], status="in_progress", conclusion=None)], HEAD, now="2026-12-29T14:16:00Z") == "wait"
    assert w.staged(commit, [dict(done[0], conclusion="failure")], HEAD, now="2026-12-29T14:16:00Z") == "failed"
    assert w.staged({"sha": "9e33", "parents": [{"sha": "another"}]}, done, HEAD, now="2026-12-29T14:16:00Z") == "wait", "staging has another head"
    assert w.staged(commit, [], HEAD, now="2026-12-29T14:16:00Z") == "wait"


def test_the_workflow_runs_it_before_the_tests():
    flow = open(os.path.join(ROOT, ".github", "workflows", "e2e.yaml"), encoding="utf-8").read()
    assert "python3 tools/release/wait_ready.py" in flow
    assert "needs: ready" in flow, "the tests do not wait for the job that waits"
    ready = flow.split("\n  ready:\n", 1)[1].split("\n  e2e:\n", 1)[0]
    assert "concurrency" not in ready, "the wait must not hold the queue of staging"


if __name__ == "__main__":
    for name, f in sorted(globals().items()):
        if name.startswith("test_"):
            f()
            print("ok", name)
