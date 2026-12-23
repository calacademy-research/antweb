#!/usr/bin/env python3
"""The Claude review covers the whole pull request, however large (.github/scripts/claude_review.py; Brian Fisher,
2026-12-21: with the new API credit, use the reviews fully). No network: GitHub and the Batch API are fakes.

Until now one request held at most DIFF_CAP characters of diff and TOTAL_CAP characters of diff plus full files, and a
larger pull request was reviewed only in part ("Diff truncated to the most-changed files"). Now the files are split
into parts, every part is one request of ONE message batch, and the answers are combined into one comment.

Checks: the split keeps whole files, respects the caps of one request, keeps a directory together and a test file with
the source it names; a pull request under the caps makes one request with the same prompt and the same comment as
before; three parts make three requests in one batch and one combined comment (tokens and cost summed); each part's
prompt says "part i of n" and names the files of the other parts without their diffs; blocking in any part blocks; a
part that failed makes the review incomplete (never "No blocking issues"); over MAX_PARTS parts the comment lists the
files that were not reviewed; a combined comment over COMMENT_LIMIT keeps every blocking finding and says what was
trimmed; a later run collects the batch named in the comment, also when it was split differently; nothing is sent when there
is no text. The release
gate's own parser (tools/release/gate.py review_state) reads every combined comment.
Run: python3 tests/unit/test_claude_review_parts.py
"""
import contextlib
import importlib.util
import io
import json
import os
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / ".github" / "scripts"))
import claude_batch as cb  # noqa: E402
import claude_review as cr  # noqa: E402

spec = importlib.util.spec_from_file_location("gate", ROOT / "tools/release/gate.py")
gate = importlib.util.module_from_spec(spec)
spec.loader.exec_module(gate)

URL = cb.BATCH_URL
BID = "msgbatch_01TestParts"
SHA = "0123456789abcdef0123456789abcdef01234567"
RID = f"review-pr5-{SHA[:12]}"
SFX = "aaaaaaaaaaaa"
REAL_CAPS = (cr.DIFF_CAP, cr.TOTAL_CAP, cr.FILE_CAP, cr.COMMENT_LIMIT)
USAGE = {"input_tokens": 100_000, "output_tokens": 20_000}   # $0.40 at the batch price


def fl(name, patch_chars, changes=10, status="modified"):
    """A changed file as the GitHub API lists it, with a patch of about patch_chars characters."""
    patch = None if patch_chars is None else ("@@ -1 +1 @@\n" + f"+{name} " + "x" * max(0, patch_chars - len(name) - 15))
    return {"filename": name, "status": status, "additions": changes, "deletions": 0, "changes": changes, "patch": patch}


def message(text, usage=USAGE, stop="end_turn"):
    return {"type": "message", "model": cr.MODEL, "stop_reason": stop, "usage": usage,
            "content": [{"type": "thinking", "thinking": "x"}, {"type": "text", "text": text}]}


class FakeAPI:
    """The batch endpoints: the batch has ended at the first poll; answer(custom_id, prompt) gives each request's
    result line ("text" = a succeeded message with that text, a dict = the result itself)."""

    def __init__(self, answer=lambda cid, prompt: "No blocking issues"):
        self.answer, self.calls, self.requests = answer, [], []

    def __call__(self, method, url, api_key, body=None, timeout=120):
        self.calls.append((method, url))
        if method == "POST" and url == URL:
            self.requests = body["requests"]
            return 200, json.dumps({"id": BID})
        if method == "GET" and url == f"{URL}/{BID}":
            return 200, json.dumps({"id": BID, "processing_status": "ended", "results_url": f"{URL}/{BID}/results"})
        if method == "GET" and url == f"{URL}/{BID}/results":
            out = []
            for r in reversed(self.requests):   # the API gives the results in any order
                got = self.answer(r["custom_id"], r["params"]["messages"][0]["content"])
                out.append({"custom_id": r["custom_id"],
                            "result": got if isinstance(got, dict) else {"type": "succeeded", "message": message(got)}})
            return 200, "\n".join(json.dumps(x) for x in out) + "\n"
        raise AssertionError(f"unexpected call {method} {url}")

    def posts(self):
        return sum(1 for m, u in self.calls if m == "POST" and u == URL)


class World:
    """review() with fake GitHub calls: the files of the pull request, the full text of each, the comment."""

    def __init__(self, files, full_chars=0, api=None, comment=None):
        self.files, self.posted, self.banners, self.comment = files, [], [], comment
        self.api = api or FakeAPI()
        self.full_chars = full_chars
        self.summary = ""
        self.definitions, self.definitions_asked = None, None

    def run(self):
        pull = {"title": "t", "body": "b", "head": {"sha": SHA, "repo": {"full_name": "o/r"}}}
        saved = {k: getattr(cr, k) for k in ("gh", "gh_paged", "gh_raw", "find_comment", "write_comment", "set_banner",
                                             "summary")}
        saved_send, saved_hex = cb.send, cr.secrets.token_hex
        cr.gh = lambda method, path, token, body=None, accept=None: (pull, "")
        cr.gh_paged = lambda path, token: self.files
        def raw(path, token):
            if "/contents/docs/definitions.md?" in path:   # the settled definitions, when the repository has them
                self.definitions_asked = path
                if self.definitions is None:
                    raise OSError("HTTP 404")
                return self.definitions, None
            return ("f" * self.full_chars if self.full_chars else "class A {}", None)
        cr.gh_raw = raw
        cr.find_comment = lambda repo, pr, token: self.comment
        cr.write_comment = lambda repo, pr, token, body, existing: self.posted.append(body)
        cr.set_banner = lambda repo, pr, token, text: self.banners.append(text)
        cr.summary = lambda lines: setattr(self, "summary", self.summary + "\n".join(lines) + "\n")
        cb.send = self.api
        cr.secrets.token_hex = lambda n: SFX
        os.environ["REPO_CONTEXT"] = "ctx"
        os.environ.pop("RUN_URL", None)
        out = io.StringIO()
        try:
            with contextlib.redirect_stdout(out):
                code = cr.review("test-key", "t", "o/r", "5", SHA[:7])
        finally:
            for k, v in saved.items():
                setattr(cr, k, v)
            cb.send, cr.secrets.token_hex = saved_send, saved_hex
        self.log = out.getvalue()
        return code


def small_caps():
    """Caps small enough to read the test data: 1,500 characters of diff and 4,800 in all per request."""
    cr.DIFF_CAP, cr.TOTAL_CAP, cr.FILE_CAP = 1500, 4800, 1500


def real_caps():
    cr.DIFF_CAP, cr.TOTAL_CAP, cr.FILE_CAP, cr.COMMENT_LIMIT = REAL_CAPS


def gate_reads(body):
    """(ok, text) of the release gate's check 5 for this comment, posted by the review workflow's account."""
    return gate.review_state([{"body": body, "user": {"login": gate.REVIEW_BOT}}], SHA)


def units_of(files, full_chars=0):
    saved = cr.gh_raw
    cr.gh_raw = lambda path, token: ("f" * full_chars, None)
    try:
        return cr.collect_units("o/r", files, "t", SHA)
    finally:
        cr.gh_raw = saved


def three_part_files():
    """Three directories of 1,200 characters of diff each: over the 1,500 cap two by two, so three parts."""
    return [fl("src/a/One.java", 600, 30), fl("src/a/Two.java", 600, 5), fl("src/b/Three.java", 1200, 20),
            fl("web/c/four.jsp", 700, 8), fl("web/c/five.jsp", 500, 2)]


def test_the_caps_and_the_part_limit():
    assert REAL_CAPS == (150_000, 480_000, 150_000, 60_000), REAL_CAPS
    assert cr.MAX_PARTS == 12
    # twelve full parts at the batch price: about $7
    assert 6.5 < cr.MAX_PARTS * cr.upper_estimate(cr.TOTAL_CAP, cr.MAX_TOKENS) < 7.5


def test_split_keeps_whole_files_and_respects_the_caps():
    small_caps()
    try:
        files = [fl(f"src/d{d}/F{i}.java", 400, changes=d * 10 + i) for d in range(6) for i in range(3)]
        units = units_of(files, full_chars=500)
        parts, unreviewed = cr.split_parts(units)
        assert len(parts) > 1 and unreviewed == []
        names = [u["name"] for p in parts for u in p]
        assert sorted(names) == sorted(f["filename"] for f in files), "every file is in exactly one part"
        for p in parts:
            diff = sum(len(u["block"]) for u in p)
            full = sum(len(u["full"]) for u in p)
            assert diff <= cr.DIFF_CAP and diff + full <= cr.TOTAL_CAP, (diff, full)
            for u in p:   # whole files: the unit holds the file's whole diff block and its whole text
                f = u["f"]
                assert u["block"] == f"diff --git a/{f['filename']} b/{f['filename']}\n{f['patch']}\n" and len(u["full"]) == 500
        # a directory that fits one request stays in one part
        for d in range(6):
            assert len({i for i, p in enumerate(parts) for u in p if u["name"].startswith(f"src/d{d}/")}) == 1
    finally:
        real_caps()


def test_a_test_file_goes_with_the_source_it_names():
    small_caps()
    try:
        files = [fl("tests/unit/test_alpha.py", 500), fl("tests/unit/test_beta.py", 500), fl("tools/x/alpha.py", 700),
                 fl("tools/y/beta.py", 700), fl("test/org/FooTest.java", 500), fl("src/org/Foo.java", 700)]
        parts, _ = cr.split_parts(units_of(files))
        where = {u["name"]: i for i, p in enumerate(parts) for u in p}
        assert where["tests/unit/test_alpha.py"] == where["tools/x/alpha.py"]
        assert where["tests/unit/test_beta.py"] == where["tools/y/beta.py"]
        assert where["test/org/FooTest.java"] == where["src/org/Foo.java"]
        assert len(parts) == 3
    finally:
        real_caps()


def test_a_file_whose_own_diff_is_over_the_cap_is_still_reviewed():
    small_caps()
    try:
        units = units_of([fl("src/Big.java", 4000), fl("src/Small.java", 100)])
        parts, unreviewed = cr.split_parts(units)
        big = next(u for p in parts for u in p if u["name"] == "src/Big.java")
        assert big["cut"] and len(big["block"]) <= cr.DIFF_CAP and "not shown" in big["block"]
        assert unreviewed == [] and sum(len(p) for p in parts) == 2
    finally:
        real_caps()


def test_a_small_pull_request_is_one_request_with_the_same_prompt_and_comment():
    files = [{"filename": "a.java", "status": "modified", "additions": 1, "deletions": 0, "changes": 1,
              "patch": "@@ -1 +1 @@\n-x\n+y"},
             {"filename": "b.java", "status": "added", "additions": 7, "deletions": 2, "changes": 9,
              "patch": "@@ -0,0 +1 @@\n+z"}]
    w = World(files)
    assert w.run() == 0
    assert w.api.posts() == 1 and len(w.api.requests) == 1 and w.api.requests[0]["custom_id"] == RID
    s = SFX
    expected = (f"Tag suffix for this message: {s}\n\nAbout this repository: ctx\n\n<pr_title_{s}>t</pr_title_{s}>\n\n"
                f"<pr_description_{s}>\nb\n</pr_description_{s}>\n\n"
                f"<changed_files_{s}>\nmodified  +1     -0     a.java\nadded     +7     -2     b.java\n</changed_files_{s}>\n\n"
                f"<diff_{s}>\ndiff --git a/a.java b/a.java\n@@ -1 +1 @@\n-x\n+y\ndiff --git a/b.java b/b.java\n@@ -0,0 +1 @@\n+z\n\n"
                f"</diff_{s}>\n\n<full_files_{s}>\n=== b.java ===\nclass A {{}}\n=== a.java ===\nclass A {{}}\n\n</full_files_{s}>")
    params = w.api.requests[0]["params"]
    assert params["messages"][0]["content"] == expected, params["messages"][0]["content"]
    assert params["model"] == cr.MODEL and params["system"] == cr.SYSTEM and params["max_tokens"] == cr.MAX_TOKENS
    assert w.posted == [f"{cr.MARKER}\n### Claude review\n\nNo blocking issues\n\n<sub>Automatic review of {SHA[:7]} by "
                        f"`{cr.MODEL}`. Updated on every push.</sub>"], w.posted
    assert "$0.400" in w.summary and "- Parts:" not in w.summary
    assert gate_reads(w.posted[0])[0] is True


def test_three_parts_are_three_requests_in_one_batch_and_one_comment():
    small_caps()
    try:
        prompts = {}

        def answer(cid, prompt):
            prompts[cid] = prompt
            return "No blocking issues\n\n**Should fix**\n- finding of " + cid[-5:]

        w = World(three_part_files(), api=FakeAPI(answer))
        assert w.run() == 0
    finally:
        real_caps()
    ids = [r["custom_id"] for r in w.api.requests]
    assert w.api.posts() == 1 and ids == [f"{RID}-p1of3", f"{RID}-p2of3", f"{RID}-p3of3"], ids
    assert all(cb.CUSTOM_ID.match(i) for i in ids)
    assert len(w.banners) == 1 and "in progress" in w.banners[0] and "3 parts" in w.banners[0]
    # each prompt: which part it is, its own files' diffs only, the names of the files of the other parts
    p1, p2, p3 = (prompts[i] for i in ids)
    assert "part 1 of 3" in p1 and "part 2 of 3" in p2 and "part 3 of 3" in p3
    assert "diff --git a/src/a/One.java" in p1 and "diff --git a/src/a/Two.java" in p1
    assert "diff --git a/src/b/Three.java" in p2 and "diff --git a/web/c/four.jsp" in p3
    for own, prompt in (("src/a/", p1), ("src/b/", p2), ("web/c/", p3)):
        other = prompt.split(f"<other_files_{SFX}>")[1].split(f"</other_files_{SFX}>")[0]
        listed = [line.split()[-1] for line in other.strip().splitlines()]
        assert sorted(listed) == sorted(f["filename"] for f in three_part_files() if not f["filename"].startswith(own))
        assert prompt.count("diff --git") == sum(1 for f in three_part_files() if f["filename"].startswith(own))
    # one comment: verdict first (what the gate reads), parts, tokens and cost summed, then each part under its files
    assert len(w.posted) == 1
    body = w.posted[0]
    assert body.startswith(f"{cr.MARKER}\n### Claude review\n\nNo blocking issues in any of the 3 parts.\n"), body[:200]
    assert "reviewed in 3 parts" in body and "300,000 input, 60,000 output" in body and "$1.200" in body
    h1, h2, h3 = (body.index(f"#### Part {i} of 3") for i in (1, 2, 3))
    assert h1 < h2 < h3
    assert "`src/a/One.java`, `src/a/Two.java`" in body[h1:h2] and "`src/b/Three.java`" in body[h2:h3]
    assert "`web/c/four.jsp`" in body[h3:] and "finding of p1of3" in body[h1:h2] and "finding of p3of3" in body[h3:]
    assert f"Automatic review of {SHA[:7]} by `{cr.MODEL}`" in body and body.endswith("Updated on every push.</sub>")
    assert gate_reads(body) == (True, f"no blocking issues ({SHA[:7]})")
    # the job summary: the parts, and tokens and cost summed
    assert "- Parts: 3" in w.summary and "$1.200" in w.summary and "300,000 input, 60,000 output" in w.summary
    assert w.summary.count("100,000 input, 20,000 output tokens, $0.400") == 3 and w.summary.count(" holds ") == 3


def test_blocking_in_any_part_blocks():
    small_caps()
    try:
        answer = lambda cid, prompt: ("**Blocking**\n- `src/b/Three.java:4` wrong\n\n**Minor**\n- small"  # noqa: E731
                                      if cid.endswith("p2of3") else "No blocking issues")
        w = World(three_part_files(), api=FakeAPI(answer))
        assert w.run() == 0
    finally:
        real_caps()
    body = w.posted[0]
    assert body.startswith(f"{cr.MARKER}\n### Claude review\n\nBlocking issues in part 2 of 3.\n"), body[:200]
    assert "#### Part 2 of 3: blocking issues" in body and "#### Part 1 of 3: no blocking issues" in body
    ok, text = gate_reads(body)
    assert ok is False and "Blocking issues in part 2 of 3" in text, text
    assert cr.is_blocking("**Blocking**: x") and not cr.is_blocking("**No blocking issues**\n\nShould fix")


def test_a_part_that_failed_makes_the_review_incomplete():
    small_caps()
    try:
        errored = {"type": "errored", "error": {"error": {"type": "overloaded_error", "message": "busy"}}}
        w = World(three_part_files(), api=FakeAPI(lambda cid, prompt: errored if cid.endswith("p3of3") else "No blocking issues"))
        code = w.run()
    finally:
        real_caps()
    assert code == 1, "the run is red: part of the pull request was not reviewed"
    body = w.posted[0]
    assert "Review incomplete: part 3 of 3 could not be reviewed" in body.splitlines()[3], body[:300]
    assert "#### Part 3 of 3: not reviewed" in body and "overloaded_error" in body
    assert gate_reads(body)[0] is False, "an incomplete review never opens the gate"
    # every part failed: no review to post, the notice as for one request
    small_caps()
    try:
        w = World(three_part_files(), api=FakeAPI(lambda cid, prompt: errored))
        code = w.run()
    finally:
        real_caps()
    assert code == 1 and w.posted == [] and "not reviewed" in w.banners[-1].lower() and "overloaded_error" in w.banners[-1]


def test_over_twelve_parts_the_comment_lists_the_files_not_reviewed():
    small_caps()
    try:
        # fourteen directories of one 1,200-character diff each: fourteen parts; d03 and d07 have the fewest changed lines
        files = [fl(f"src/d{d:02}/F.java", 1200, changes=(1 if d in (3, 7) else 50 + d)) for d in range(14)]
        w = World(files)
        assert w.run() == 0
    finally:
        real_caps()
    assert w.api.posts() == 1 and len(w.api.requests) == 12
    assert [r["custom_id"] for r in w.api.requests] == [f"{RID}-p{i}of12" for i in range(1, 13)]
    sent = "".join(r["params"]["messages"][0]["content"].split(f"<diff_{SFX}>")[1] for r in w.api.requests)
    assert "diff --git a/src/d03/F.java" not in sent and "diff --git a/src/d07/F.java" not in sent
    assert sent.count("diff --git") == 12
    body = w.posted[0]
    top = body.split("#### Part 1 of 12")[0]
    assert "2 files were NOT reviewed" in body.splitlines()[3], body[:300]
    assert "**Not reviewed**" in top and "`src/d03/F.java`, `src/d07/F.java`" in top, top
    assert "12 parts" in top and "Not reviewed" in w.summary and "src/d03/F.java" in w.summary
    assert gate_reads(body)[0] is True   # as before for a truncated diff: the verdict is about what was reviewed


def test_a_combined_comment_over_the_limit_keeps_blocking_findings_and_says_what_was_trimmed():
    blocking = "**Blocking**\n- `a.java:1` " + "b" * 3000 + " END-OF-BLOCKING\n\n**Should fix**\n" + "- should\n" * 6000
    quiet = "No blocking issues\n\n**Minor**\n" + "- minor finding\n" * 6000
    infos = [{"index": 1, "total": 3, "files": ["a.java"], "text": blocking, "error": None},
             {"index": 2, "total": 3, "files": ["b.java"], "text": quiet, "error": None},
             {"index": 3, "total": 3, "files": ["c.java"], "text": "No blocking issues", "error": None}]
    text = cr.combine_parts(infos, [], 10, 20, "$0.100")
    assert len(text) <= cr.COMMENT_LIMIT, len(text)
    assert "END-OF-BLOCKING" in text and "too long for one GitHub comment" in text
    assert "shortened in parts 1 and 2" in text, text[:600]
    assert text.count("- should\n") < 6000 and text.count("- minor finding\n") < 6000
    assert text.count("- should\n") > 100 and text.count("- minor finding\n") > 100, "the room left is used"
    body = f"{cr.MARKER}\n### Claude review\n\n{text}\n\n<sub>Automatic review of {SHA[:7]} by `m`.</sub>"
    assert gate_reads(body)[0] is False and "Blocking issues in part 1 of 3" in gate_reads(body)[1]
    # under the limit nothing is trimmed
    short = cr.combine_parts([dict(i, text="No blocking issues\n\n- note") for i in infos], [], 10, 20, "$0.100")
    assert "too long" not in short and short.count("- note") == 3


def test_a_later_run_collects_the_batch_of_all_parts_without_a_new_request():
    small_caps()
    try:
        first = World(three_part_files())
        assert first.run() == 0
        banner = first.banners[0]
        assert cr.pending_batch({"body": banner}, SHA) == BID
        api = FakeAPI()
        api.requests = [{"custom_id": f"{RID}-p{i}of3", "params": {"messages": [{"content": ""}]}} for i in (1, 2, 3)]
        later = World(three_part_files(), api=api, comment={"body": f"{cr.MARKER}\n{banner}\n{cr.PLACEHOLDER}"})
        assert later.run() == 0
    finally:
        real_caps()
    assert api.posts() == 0 and len(later.posted) == 1
    assert later.posted[0] == first.posted[0]


def test_a_batch_split_differently_by_an_earlier_run_is_still_read():
    """The earlier run could read a file this run cannot (or the other way round), so the parts differ: the batch's
    own part numbers are used, the comment says the files are not known, and nothing new is sent."""
    found = {f"{RID}-p1of2": {"type": "succeeded", "message": message("No blocking issues")},
             f"{RID}-p2of2": {"type": "succeeded", "message": message("**Blocking**: x")}}
    units = units_of(three_part_files())
    got = cr.arrange(found, "5", SHA, [units])            # this run would send one request
    assert [(i, n, names) for i, n, names, _ in got] == [(1, 2, None), (2, 2, None)]
    assert cr.arrange(found, "5", SHA, [units[:1], units[1:2], units[2:]])[1][2] is None   # or three
    assert cr.arrange({RID: {}}, "5", SHA, [units]) is None, "one request's answer is read as before"
    assert cr.arrange({"review-old-id": {}}, "5", SHA, [units]) is None, "an older copy's custom_id too"
    infos = [{"index": i, "total": n, "files": names, "text": cr.extract_text(r["message"]), "error": None}
             for i, n, names, r in got]
    text = cr.combine_parts(infos, [], 1, 2, "$0.001")
    assert text.startswith("Blocking issues in part 2 of 2.") and text.count("Files: not known here") == 2


def test_the_reviewer_checks_counts_labels_lists_and_filters_against_the_settled_definitions():
    """Brian Fisher, 2026-12-23 08:46: "the code review checks the change against the file. A mismatch is a blocker."
    The reviewer sees only what it is sent, so the workflow sends docs/definitions.md of the head with every part."""
    system = " ".join(cr.SYSTEM.split())
    assert "docs/definitions.md" in system and "definitions" in system
    assert "count, label, list or filter" in system
    assert "Blocking" in system and "quote the definition" in system
    assert '"Definitions: none"' in system and "is itself blocking" in system
    assert "read it first" in system.lower()
    files = [{"filename": "web/a.jsp", "status": "modified", "additions": 1, "deletions": 0, "changes": 1,
              "patch": "@@ -1 +1 @@\n-x\n+y"}]
    w = World(files)
    w.definitions = "# Definitions\n\n### Imaged specimen\nA specimen with an image of the ant.\n"
    assert w.run() == 0
    content = w.api.requests[0]["params"]["messages"][0]["content"]
    assert f"<definitions_{SFX}>\n# Definitions\n\n### Imaged specimen\nA specimen with an image of the ant.\n</definitions_{SFX}>" in content, content
    assert content.index(f"<definitions_{SFX}>") < content.index(f"<diff_{SFX}>")
    assert w.definitions_asked.endswith("?ref=" + SHA), w.definitions_asked
    # every part of a large pull request gets it
    small_caps()
    try:
        w = World(three_part_files())
        w.definitions = "### Imaged specimen\n"
        assert w.run() == 0 and len(w.api.requests) == 3
        assert all(f"<definitions_{SFX}>" in r["params"]["messages"][0]["content"] for r in w.api.requests)
    finally:
        real_caps()
    # the repository has no docs/definitions.md yet: the review still runs, the prompt has no such section, and the
    # reviewer is told what that means
    w = World(files)
    assert w.run() == 0 and w.definitions_asked
    assert "definitions_" not in w.api.requests[0]["params"]["messages"][0]["content"]
    assert "no definitions section" in system


def test_nothing_is_sent_when_there_is_no_text():
    w = World([fl("web/image/a.png", None), fl("web/image/b.png", None)])
    assert w.run() == 0
    assert w.api.calls == [] and w.posted == [] and "no text changes" in w.banners[0]


if __name__ == "__main__":
    tests = [v for k, v in sorted(globals().items()) if k.startswith("test_") and callable(v)]
    for t in tests:
        t()
    print(f"claude review parts OK: {len(tests)} tests")
