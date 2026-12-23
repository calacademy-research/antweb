#!/usr/bin/env python3
"""Screenshots of pages of the local test site (tools/localsite/run.sh), as a visitor or logged in.

    python3 tools/localsite/shoot.py [--as admin|uploader|noupload] [--out DIR] [--name KEY] PATH [PATH...]

PATH is an address on the site ("/", "/description.do?genus=mystrium&rank=genus") or a key of tools/eyetest/shoot.py's
page list ("home", "genus", ...; "all" for the whole list; pages whose data the small data set lacks show as empty).
Each page is taken at 1440 px and 390 px wide, full page. For every page the script prints the HTTP status, the
JavaScript errors, the title and the file names; read each screenshot before calling a change good
(claude/visual-check-before-merge.md). Pictures of ants are grey boxes: the local site has no image files.
"""
import argparse
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.join(HERE, "..", "eyetest"))
import localsite_browser  # noqa: E402

WIDTHS = [("1440", 1440, 900), ("390", 390, 844)]
ROLES = {"admin": "ANTWEB_TEST_ADMIN", "uploader": "ANTWEB_TEST_UPLOADER", "noupload": "ANTWEB_TEST_NOUPLOAD"}


def accounts():
    out = {}
    path = os.path.join(localsite_browser.STATE, "accounts.env")
    if os.path.isfile(path):
        for line in open(path):
            if "=" in line and not line.startswith("#"):
                k, v = line.rstrip("\n").split("=", 1)
                out[k] = v
    return out


def slug(path):
    import hashlib
    s = re.sub(r"[^A-Za-z0-9]+", "_", path).strip("_") or "home"
    return s if len(s) <= 60 else s[:50] + "_" + hashlib.md5(path.encode()).hexdigest()[:6]


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("paths", nargs="+")
    ap.add_argument("--as", dest="role", choices=sorted(ROLES))
    ap.add_argument("--base", default=os.environ.get("ANTWEB_URL", "http://127.0.0.1:" + os.environ.get("ANTWEB_LOCAL_PORT", "18080")))
    ap.add_argument("--out", default="localsite-shots")
    ap.add_argument("--name", help="file name key (one PATH only)")
    ap.add_argument("--wait", type=int, default=600, help="milliseconds to wait after load (default 600)")
    a = ap.parse_args()
    if not re.match(r"https?://(127\.0\.0\.1|localhost)(:\d+)?$", a.base):
        sys.exit("shoot.py is for the local test site only (for staging use tools/eyetest/shoot.py)")
    try:
        import shoot as eyetest
        known = {k: p for k, p, _ in eyetest.PAGES}
    except Exception:
        known = {}
    todo = []
    for p in a.paths:
        if p == "all":
            todo += list(known.items())
        elif p in known:
            todo.append((p, known[p]))
        else:
            todo.append((a.name if a.name and len(a.paths) == 1 else slug(p), p if p.startswith("/") else "/" + p))
    os.makedirs(a.out, exist_ok=True)
    from playwright.sync_api import sync_playwright
    bad = 0
    with sync_playwright() as pw:
        browser = pw.chromium.launch()
        for wname, w, h in WIDTHS:
            ctx = localsite_browser.route_vendor(browser.new_context(viewport={"width": w, "height": h}))
            ctx.set_default_timeout(60000)
            page = ctx.new_page()
            if a.role:
                acc = accounts()
                user, pw_ = acc.get(ROLES[a.role] + "_USER"), acc.get(ROLES[a.role] + "_PASSWORD")
                if not user:
                    sys.exit("no local accounts: run tools/localsite/run.sh start first")
                r = ctx.request.post(a.base + "/login.do", form={"userName": user, "password": pw_, "isSubmit": "true"})
                body = ctx.request.get(a.base + "/").text()
                if r.status >= 400 or user not in body and "logout" not in body.lower():
                    sys.exit(f"login as {a.role} failed (HTTP {r.status})")
            for key, path in todo:
                errors = []
                handler = lambda e: errors.append(str(e).splitlines()[0][:160])  # noqa: E731
                page.on("pageerror", handler)
                resp = page.goto(a.base + path, wait_until="load")
                page.wait_for_timeout(a.wait)
                name = f"{key}{'_' + a.role if a.role else ''}_{wname}.png"
                page.screenshot(path=os.path.join(a.out, name), full_page=True)
                wide = page.evaluate("document.documentElement.scrollWidth > window.innerWidth + 1")
                status = resp.status if resp else 0
                bad += status >= 400 or bool(errors)
                print(f"{status} {name}  title={page.title()[:60]!r}" + ("  SCROLLS SIDEWAYS" if wide else "")
                      + ("  JS errors: " + " | ".join(errors[:3]) if errors else ""))
                page.remove_listener("pageerror", handler)
            ctx.close()
        browser.close()
    print(f"screenshots in {os.path.abspath(a.out)}")
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    main()
