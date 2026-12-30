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


def test_every_run_of_a_labelled_pull_request_waits():
    assert w.must_wait("pull_request", "true")
    assert w.must_wait("pull_request", True), "a push to a pull request that has the label is a full run too"
    assert not w.must_wait("pull_request", "false")
    assert not w.must_wait("pull_request", "")
    assert not w.must_wait("schedule", "")
    assert not w.must_wait("workflow_dispatch", "true")


def test_the_review_of_this_head():
    assert w.review([CLEAN], HEAD) == "clean"
    assert w.review([], HEAD) == "none"
    assert w.review(["a comment by a person"], HEAD) == "none"
    assert w.review([CLEAN.replace("203679e", "36904503")], HEAD) == "none", "the review of an older head does not count"
    assert w.review([CLEAN + "\n<!-- claude-review-stale -->"], HEAD) == "none"
    for heading in ("### Blocking issues\n\n1. a fault", "## Blocking\n- a fault", "#### Blocking\n- a fault", "**Blocking**\n- a fault",
                    "Blocking issues in part 4 of 4.\n#### Part 1 of 4: no blocking issues\n#### Part 4 of 4: blocking issues",
                    "## Review: blocking issues"):
        assert w.review([CLEAN.replace("### No blocking issues", heading)], HEAD) == "blocks", heading
    assert w.review([CLEAN.replace("### No blocking issues", "#### Part 1 of 2: no blocking issues\n#### Part 2 of 2: no blocking issues")], HEAD) == "clean"
    assert w.review([CLEAN.replace("### No blocking issues", "### Should fix\n- a point")], HEAD) == "unclear", "a review without a verdict starts no run"


def test_only_the_review_workflow_can_write_a_review():
    by = lambda who, text: {"author": who, "body": text}
    assert w.review([by("github-actions[bot]", CLEAN)], HEAD) == "clean"
    assert w.review([by("somebody", CLEAN)], HEAD) == "none", "a person's comment with the review's marks is no review"
    blocked = CLEAN.replace("### No blocking issues", "### Blocking\n- a fault")
    assert w.review([by("github-actions[bot]", blocked), by("somebody", CLEAN)], HEAD) == "blocks"
    code = open(os.path.join(ROOT, "tools", "release", "wait_ready.py"), encoding="utf-8").read()
    assert "{author: .user.login, body: .body}" in code


def test_the_newest_review_of_a_head_decides():
    blocked = CLEAN.replace("### No blocking issues", "### Blocking\n- a fault")
    assert w.review([blocked, CLEAN], HEAD) == "clean", "the review was run again and is clean now"
    assert w.review([CLEAN, blocked], HEAD) == "blocks", "an older clean review must not hide a newer blocking one"


def test_staging_has_this_head_and_its_deploy_is_four_minutes_old():
    commit = {"sha": "9e33", "parents": [{"sha": HEAD}, {"sha": "old"}]}
    done = [{"name": "Deploy Staging", "head_sha": "9e33", "status": "completed", "conclusion": "success", "updated_at": "2026-12-29T14:12:00Z"}]
    assert w.staged(commit, done, HEAD, now="2026-12-29T14:16:00Z") == "ready"
    assert w.staged(commit, done, HEAD, now="2026-12-29T14:13:00Z") == "wait", "the site needs four minutes after a deploy"
    assert w.staged(commit, [dict(done[0], status="in_progress", conclusion=None)], HEAD, now="2026-12-29T14:16:00Z") == "wait"
    assert w.staged(commit, [dict(done[0], conclusion="failure")], HEAD, now="2026-12-29T14:16:00Z") == "failed"
    assert w.staged({"sha": "9e33", "parents": [{"sha": "another"}]}, done, HEAD, now="2026-12-29T14:16:00Z") == "wait", "staging has another head"
    assert w.staged(commit, [], HEAD, now="2026-12-29T14:16:00Z") == "wait"


def test_it_asks_for_the_deploy_runs_of_the_commit_and_every_page_of_comments():
    code = open(os.path.join(ROOT, "tools", "release", "wait_ready.py"), encoding="utf-8").read()
    assert "actions/workflows/deploy-staging.yaml/runs?head_sha=" in code
    assert os.path.isfile(os.path.join(ROOT, ".github", "workflows", "deploy-staging.yaml"))
    assert '"--paginate"' in code


def test_the_workflow_runs_it_before_the_tests():
    flow = open(os.path.join(ROOT, ".github", "workflows", "e2e.yaml"), encoding="utf-8").read()
    assert "python3 tools/release/wait_ready.py" in flow
    assert "needs: ready" in flow, "the tests do not wait for the job that waits"
    ready = flow.split("\n  ready:\n", 1)[1].split("\n  e2e:\n", 1)[0]
    assert "concurrency" not in ready, "the wait must not hold the queue of staging"
    assert "LABELLED: ${{ contains(github.event.pull_request.labels.*.name, 'full-e2e') }}" in ready


if __name__ == "__main__":
    for name, f in sorted(globals().items()):
        if name.startswith("test_"):
            f()
            print("ok", name)
