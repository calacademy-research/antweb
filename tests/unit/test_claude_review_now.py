#!/usr/bin/env python3
"""The Claude review can be sent at once, at the full price, instead of through the batch queue
(.github/scripts/claude_review.py, REVIEW_NOW; Brian Fisher, 29 Dec 2026: "OK", after the batch of a pull request
that was waiting on staging had not ended in 60 minutes). The batch queue (50% of the price) stays the default.
No network: the API is a fake. Run: python3 tests/unit/test_claude_review_now.py"""
import importlib.util
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / ".github" / "scripts"))
import claude_batch as cb  # noqa: E402

spec = importlib.util.spec_from_file_location("claude_review", ROOT / ".github" / "scripts" / "claude_review.py")
cr = importlib.util.module_from_spec(spec)
spec.loader.exec_module(cr)

SHA = "f66c28bea6e2a888a10d2956837909cc1d031094"


def _fakes(comment_body=""):
    calls = []

    def send(method, url, api_key, body=None, timeout=120):
        calls.append((method, url, body))
        if url.endswith("/cancel"):
            return 200, "{}"
        if url == cr.API_URL:
            return 200, json.dumps({"content": [{"type": "text", "text": "No blocking issues"}],
                                    "usage": {"input_tokens": 1000, "output_tokens": 100}, "stop_reason": "end_turn"})
        raise AssertionError("unexpected request: " + url)

    cb.send = send
    cr.find_comment = lambda repo, pr, token: {"body": comment_body} if comment_body else None
    cr.set_banner = lambda *a, **k: None
    return calls


def test_at_once_sends_each_part_to_the_messages_api_and_no_batch():
    calls = _fakes()
    cr.NOW = True
    lines = []
    found, error, batch_id = cr.run_parts("key", "o/r", 557, "t", SHA, [("a", {"model": "m"}), ("b", {"model": "m"})], lines)
    assert error is None and batch_id is None, (error, batch_id)
    assert [c[1] for c in calls] == [cr.API_URL, cr.API_URL], calls
    assert set(found) == {"a", "b"} and all(cb.outcome(r)[0]["stop_reason"] == "end_turn" for r in found.values())
    assert any("full price" in line for line in lines), lines


def test_at_once_cancels_the_batch_that_was_waiting():
    calls = _fakes("<!-- claude-review-batch msgbatch_01ABC %s -->" % SHA)
    cr.NOW = True
    found, error, batch_id = cr.run_parts("key", "o/r", 557, "t", SHA, [("a", {"model": "m"})], [])
    assert error is None and "a" in found
    assert calls[0][1].endswith("/msgbatch_01ABC/cancel"), "the waiting batch is cancelled first, so it is not paid twice: %r" % calls[0][1]


def test_a_request_that_fails_at_once_is_an_error_of_that_part():
    _fakes()
    cb.send = lambda method, url, api_key, body=None, timeout=120: (529, '{"error": {"type": "overloaded_error", "message": "busy"}}')
    cr.NOW = True
    found, error, batch_id = cr.run_parts("key", "o/r", 557, "t", SHA, [("a", {"model": "m"})], [])
    message, why = cb.outcome(found["a"])
    assert message is None and "overloaded" in why, why


def test_the_batch_queue_stays_the_default_and_the_cost_follows():
    assert cr.now_asked({}) is False and cr.now_asked({"REVIEW_NOW": "false"}) is False
    assert cr.now_asked({"REVIEW_NOW": "true"}) is True and cr.now_asked({"REVIEW_NOW": "1"}) is True
    usage = {"input_tokens": 1_000_000, "output_tokens": 0}
    assert abs(cr.cost(usage, batch=True) - cr.cost(usage, batch=False) * cr.BATCH_FACTOR) < 1e-9
    flow = (ROOT / ".github" / "workflows" / "claude-review.yml").read_text()
    assert "REVIEW_NOW: ${{ inputs.now }}" in flow and "now:" in flow


def test_a_reviewed_head_is_not_sent_again_by_the_label():
    done = cr.MARKER + "\n### Claude review\n\nNo blocking issues.\n<sub>Automatic review of f66c28b by `m`.</sub>"
    assert cr.already_reviewed({"body": done}, "f66c28b")
    assert not cr.already_reviewed({"body": done}, "0ae91ac"), "a review of an older head does not count"
    assert not cr.already_reviewed({"body": cr.MARKER + "\n" + cr.STALE_START + "\n> in progress (f66c28b)\n" + cr.STALE_END + "\n" + done.replace("f66c28b", "f0aee35")}, "f66c28b")
    assert not cr.already_reviewed({"body": cr.MARKER + "\n" + cr.STALE_START + "\n> not reviewed\n" + cr.STALE_END + "\nAutomatic review of f66c28b"}, "f66c28b"), "a notice on top means the review below is not current"
    assert not cr.already_reviewed(None, "f66c28b") and not cr.already_reviewed({"body": done}, "?")
    code = (ROOT / ".github" / "scripts" / "claude_review.py").read_text()
    assert 'os.environ.get("EVENT_NAME") == "pull_request"' in code, "a run by hand must still review again"
    assert "EVENT_NAME: ${{ github.event_name }}" in (ROOT / ".github" / "workflows" / "claude-review.yml").read_text()


if __name__ == "__main__":
    for name, f in sorted(globals().items()):
        if name.startswith("test_"):
            f()
            print("ok", name)
