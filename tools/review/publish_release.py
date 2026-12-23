#!/usr/bin/env python3
"""publish_release.py: file a run's review pictures on the branch release-shots, one folder a release.

    <UTC date>-<short sha>/before/...   <UTC date>-<short sha>/after/...   <UTC date>-<short sha>/README.md

Why a branch: a reviewer's session can fetch a branch but cannot download a workflow run's artifact (as the eyetest
workflow's branch eyetest-shots, 2026-12-08). Run by the publish job of .github/workflows/prod-review-shots.yaml and
eyetest.yaml (target=production); it never talks to the site, only to git.

    python3 tools/review/publish_release.py --shots <the artifact's folder> --remote <git URL> [--branch release-shots] [--keep 10]

- The folder is found by the release's commit (or the head of its pull request, meta.json "aliases": pictures taken
  before the merge land in the same folder as those after it), else it is made with the day of the run.
- A full run replaces the label's pictures; a run for one more page or click (inputs only or extra) goes to
  <label>/more-<run>/ and replaces nothing.
- Only the newest KEEP releases stay (releases.tsv is the order); the branch has one commit and no history, so the
  removed pictures leave the repository. Only the new files are uploaded: the commit is built on a blob-less clone.
tests/unit/test_review_publish.py tests the choices and a whole publish into a local repository.
"""
import argparse
import json
import os
import re
import shutil
import subprocess
import sys

KEEP = 10
BRANCH = "release-shots"
FOLDER = re.compile(r"^\d{4}-\d{2}-\d{2}-[0-9a-f]{7,12}$")


def short(sha):
    sha = (sha or "").strip().lower()
    if not re.fullmatch(r"[0-9a-f]{7,40}", sha):
        raise ValueError("not a commit: %r" % (sha,))
    return sha[:8]


def choose_folder(existing, sha, aliases, day):
    """(folder, folder to rename from or None). `existing`: the branch's release folders; `day`: YYYY-MM-DD (UTC)."""
    if not re.fullmatch(r"\d{4}-\d{2}-\d{2}", day):
        raise ValueError("not a day: %r" % (day,))
    for name in existing:
        if FOLDER.match(name) and name.endswith("-" + short(sha)):
            return name, None
    for alias in aliases or ():
        for name in existing:
            if FOLDER.match(name) and name.endswith("-" + short(alias)):
                # pictures taken before the merge, filed under the pull request's head: the release's own name now
                return name[:11] + short(sha), name
    return "%s-%s" % (day, short(sha)), None


def is_main_run(meta):
    """A run of the usual set (replaces the label's pictures), not one more page or click for a reviewer."""
    return not (meta.get("only") or "").strip() and not (meta.get("extra") or "").strip()


def to_delete(order, keep=KEEP):
    """The release folders beyond the newest `keep` (order: oldest first)."""
    return order[:-keep] if keep > 0 and len(order) > keep else []


def _part(label, meta, more):
    if not meta:
        return ["### %s" % label.capitalize(), "", "No pictures yet.", ""]
    out = ["### %s" % label.capitalize(), "",
           "- Taken %s UTC, workflow run %s; the page header showed commit %s at the start and %s at the end."
           % (meta.get("started_utc", "?"), meta.get("run") or "?", meta.get("header_commit_at_start") or "none",
              meta.get("header_commit_at_end") or "none"),
           "- %d pictures (desktop 1,440 px and phone 390 px wide, full page, cut at %s px): `%s/`, one line a picture in `%s/index.tsv`."
           % (meta.get("pictures", 0), format(int(meta.get("max_height", 12000)), ","), label, label),
           "- Pages (%d): %s" % (len(meta.get("pages", [])), ", ".join(meta.get("pages", [])) or "none"),
           "- Tasks, a picture after each step (%d): %s" % (len(meta.get("tasks", [])), ", ".join(meta.get("tasks", [])) or "none")]
    if meta.get("doubt"):
        out.append("- **%s**" % meta["doubt"])
    if meta.get("failed"):
        out.append("- **Failed (%d):** %s" % (len(meta["failed"]), "; ".join(meta["failed"][:40])))
    if meta.get("notes"):
        out.append("- Controls not present, a note and not a failure (%d): %s" % (len(meta["notes"]), "; ".join(meta["notes"][:40])))
    if meta.get("stopped_requests"):
        out.append("- Requests stopped because they were not GET or named a forbidden address: %d (meta.json)." % len(meta["stopped_requests"]))
    for m in more:
        out.append("- One more page or click, asked later: `%s/%s/`" % (label, m))
    return out + [""]


def readme(folder, sha, before, after, more_before=(), more_after=(), previous=None):
    """README.md of one release: what was shot, the changed files, counts, errors."""
    meta = after or before or {}
    lines = ["# Release %s" % short(sha), "",
             "Pictures of www.antweb.org taken by a browser as a visitor (no login, GET requests only), before and after "
             "the release %s went live. For the review team: task tester, consistency auditor, layout critic." % sha, ""]
    lines += _part("before", before, more_before)
    if previous and not (before and before.get("scope") == "all" and is_main_run(before)):
        lines += ["Before the deploy only the changed pages are taken. For the fixed set and the tasks, the pictures before "
                  "this release are the ones after the release before it: `%s/after/`." % previous, ""]
    lines += _part("after", after, more_after)
    files = meta.get("changed_files") or []
    lines += ["### What the release changed", "",
              "%d files changed%s." % (len(files), (" since " + meta["changed_base"]) if meta.get("changed_base") else "")]
    lines += ["- `%s`" % f for f in files[:200]]
    if len(files) > 200:
        lines.append("- and %d more" % (len(files) - 200))
    lines.append("")
    why = meta.get("why") or {}
    if meta.get("changed_pages"):
        lines += ["Pages taken because they use changed files:", ""]
        lines += ["- %s: %s" % (k, ", ".join(why.get(k, [])[:6]) + (" ..." if len(why.get(k, [])) > 6 else "")) for k in meta["changed_pages"]]
        lines.append("")
    if meta.get("changed_pages_cut"):
        lines += ["**Not taken (cap of %s pages beyond the fixed set):** %s" % (meta.get("cap", "?"), ", ".join(meta["changed_pages_cut"])), ""]
    if meta.get("unmapped"):
        lines += ["**Changed files with no example page (ask for one with the input `extra`):**", ""]
        lines += ["- `%s`: %s" % (u[0], u[1]) for u in meta["unmapped"]]
        lines.append("")
    lines += ["### One more page or click", "",
              "`gh api -X POST repos/calacademy-research/antweb/actions/workflows/prod-review-shots.yaml/dispatches -f ref=master "
              "-f 'inputs[label]=after' -f 'inputs[sha]=%s' -f 'inputs[extra]=[\"/about.do\"]'`" % sha, "",
              "`extra` is a JSON list: an address (\"/page.do?x=1\"), or a list of steps "
              "(`[{\"do\":\"goto\",\"path\":\"/filters.do\"},{\"do\":\"click\",\"sel\":\"#af_submit\"}]`); `only` takes page and task keys. "
              "The pictures land in `%s/after/more-<run>/`." % folder, ""]
    return "\n".join(lines)


def root_readme(rows):
    lines = ["# Production review pictures", "",
             "One folder a release of www.antweb.org, the newest %d: pictures before and after it went live, taken by "
             "`tools/review/shoot_release.py` (docs/runbook.md, \"Production review pictures\"). This branch has one commit; "
             "fetch it with `git fetch origin %s`." % (KEEP, BRANCH), "",
             "| Release folder | Commit | First pictures (UTC) |", "|---|---|---|"]
    lines += ["| [%s](%s/README.md) | %s | %s |" % (r[0], r[0], r[1], r[2]) for r in reversed(rows)]
    return "\n".join(lines) + "\n"


# --- git -------------------------------------------------------------------------------------------------------------

def scrub(text):
    """Never print the remote as given: it holds the token."""
    return re.sub(r"https://[^@\s/]+@", "https://", text or "")


def git(cwd, *args):
    r = subprocess.run(["git"] + list(args), cwd=cwd, capture_output=True, text=True)
    if r.returncode:
        raise SystemExit("git %s failed: %s" % (args[0], scrub(r.stderr.strip())[:600]))
    return r.stdout


def show(work, path):
    r = subprocess.run(["git", "show", "HEAD:" + path], cwd=work, capture_output=True, text=True)
    return r.stdout if r.returncode == 0 else None


def publish(shots, remote, branch=BRANCH, keep=KEEP, work="release-shots-work"):
    with open(os.path.join(shots, "meta.json"), encoding="utf-8") as f:
        meta = json.load(f)
    label, sha = meta["label"], meta["sha"]
    if label not in ("before", "after"):
        raise SystemExit("meta.json: label must be before or after")
    short(sha)
    if os.path.exists(work):
        shutil.rmtree(work)
    r = subprocess.run(["git", "clone", "-q", "--depth", "1", "--filter=blob:limit=200k", "--no-checkout", "--single-branch",
                        "--branch", branch, remote, work], capture_output=True, text=True)
    has_branch = r.returncode == 0
    if not has_branch:
        shutil.rmtree(work, ignore_errors=True)
        os.makedirs(work)
        git(work, "init", "-q", "-b", branch)
        git(work, "remote", "add", "origin", remote)
        print("The branch %s does not exist yet (or could not be cloned): starting it." % branch)
    git(work, "config", "user.name", "github-actions[bot]")
    git(work, "config", "user.email", "41898282+github-actions[bot]@users.noreply.github.com")
    rows = []
    if has_branch:
        git(work, "read-tree", "HEAD")
        rows = [line.split("\t") for line in (show(work, "releases.tsv") or "").splitlines() if line.count("\t") == 2]
    existing = [n for n in git(work, "ls-tree", "-d", "--name-only", "HEAD").split()] if has_branch else []
    rows = [r for r in rows if r[0] in existing]
    for name in sorted(existing):
        if FOLDER.match(name) and name not in [r[0] for r in rows]:
            rows.append([name, name[11:], name[:10]])     # a folder the list lost: keep it, by its name's day
    day = (meta.get("started_utc") or "")[:10]
    folder, old = choose_folder(existing, sha, meta.get("aliases"), day)
    if old and old != folder:
        tree = git(work, "rev-parse", "HEAD:" + old).strip()
        git(work, "rm", "-r", "-q", "--cached", "--", old)
        git(work, "read-tree", "--prefix=" + folder + "/", tree)
        rows = [[folder, sha, r[2]] if r[0] == old else r for r in rows]
        print("Folder %s (pictures taken before the merge) is now %s." % (old, folder))
    if folder not in [r[0] for r in rows]:
        rows.append([folder, sha, meta.get("started_utc", day)])
    rows = [[folder, sha, r[2]] if r[0] == folder else r for r in rows]

    main = is_main_run(meta)
    sub = label if main else "%s/more-%s" % (label, re.sub(r"[^0-9A-Za-z]", "", str(meta.get("run") or "")) or "run")
    listed = git(work, "ls-files", "--", folder + "/" + label + "/").splitlines() if has_branch or old else []
    if main:
        # replace the label's own pictures, keep the reviewer's later ones (more-*)
        gone = [p for p in listed if not p[len(folder) + len(label) + 2:].startswith("more-")]
    else:
        gone = [p for p in listed if p.startswith(folder + "/" + sub + "/")]
    for i in range(0, len(gone), 200):
        git(work, "rm", "-q", "--cached", "--", *gone[i:i + 200])
    dest = os.path.join(work, folder, sub)
    os.makedirs(dest, exist_ok=True)
    count = 0
    for name in sorted(os.listdir(shots)):
        if re.fullmatch(r"[A-Za-z0-9_.-]+\.(jpg|png|tsv|json)", name):
            shutil.copyfile(os.path.join(shots, name), os.path.join(dest, name))
            count += 1
    # --ignore-removal: the work folder holds only this run's files; the others stay as the branch has them
    git(work, "add", "-f", "--ignore-removal", "--", folder + "/" + sub)

    # the release's README from both labels' meta.json
    metas = {}
    for lab in ("before", "after"):
        if lab == label and main:
            metas[lab] = meta
        else:
            text = show(work, "%s/%s/meta.json" % (old or folder, lab)) if has_branch else None
            try:
                metas[lab] = json.loads(text) if text else None
            except ValueError:
                metas[lab] = None
    files = git(work, "ls-files", "--", folder + "/").splitlines()
    more = {lab: sorted({p.split("/")[2] for p in files if p.startswith("%s/%s/more-" % (folder, lab))}) for lab in ("before", "after")}
    names = [r[0] for r in rows]
    previous = names[names.index(folder) - 1] if names.index(folder) > 0 else None
    with open(os.path.join(work, folder, "README.md"), "w", encoding="utf-8") as f:
        f.write(readme(folder, sha, metas["before"], metas["after"], more["before"], more["after"], previous) + "\n")
    git(work, "add", "-f", "--", folder + "/README.md")

    removed = to_delete([r[0] for r in rows], keep)
    for name in removed:
        git(work, "rm", "-r", "-q", "--cached", "--ignore-unmatch", "--", name)
    rows = [r for r in rows if r[0] not in removed]
    with open(os.path.join(work, "releases.tsv"), "w", encoding="utf-8") as f:
        f.write("".join("\t".join(r) + "\n" for r in rows))
    with open(os.path.join(work, "README.md"), "w", encoding="utf-8") as f:
        f.write(root_readme(rows))
    git(work, "add", "-f", "--", "releases.tsv", "README.md")

    tree = git(work, "write-tree", "--missing-ok").strip()
    message = "Review pictures: %s of release %s (run %s)" % (label, short(sha), meta.get("run") or "?")
    commit = git(work, "commit-tree", tree, "-m", message).strip()      # no parent: the branch keeps no history
    git(work, "push", "-q", "--force", "origin", "%s:refs/heads/%s" % (commit, branch))
    print("Published %d files to %s/%s on the branch %s; %d releases kept%s." % (
        count, folder, sub, branch, len(rows), (", removed: " + ", ".join(removed)) if removed else ""))
    return folder, sub


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--shots", required=True)
    ap.add_argument("--remote", default=os.environ.get("PUBLISH_REMOTE", ""))
    ap.add_argument("--branch", default=BRANCH)
    ap.add_argument("--keep", type=int, default=KEEP)
    ap.add_argument("--work", default="release-shots-work")
    a = ap.parse_args(argv)
    if not a.remote:
        raise SystemExit("--remote or PUBLISH_REMOTE is needed")
    if not os.path.exists(os.path.join(a.shots, "meta.json")):
        print("no meta.json in %s: nothing to publish" % a.shots)
        return 0
    publish(a.shots, a.remote, a.branch, a.keep, a.work)
    return 0


if __name__ == "__main__":
    sys.exit(main())
