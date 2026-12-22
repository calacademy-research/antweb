#!/usr/bin/env python3
"""shoot.py: screenshots of AntWeb's main page types for an eyetest (visual review), laptop and phone width.

Why: Brian Fisher, 2026-12-07, after Vera de Kok's report that "Cite this page" took no clicks: our tests read the
page HTML, not what is on screen. Joe Russack's eyetest / eyedev skill (calacademy-research/cas-ai, skills/eyetest):
a real browser takes a screenshot of each page, and Claude reads every screenshot and describes it in one sentence
before calling anything passed. This script takes the screenshots; the review is the reading. It also records, for
each page, the controls whose middle is covered by another element (the "Cite this page" kind of bug) and the
page's JavaScript errors, in index.tsv next to the screenshots.

    python3 tools/eyetest/shoot.py --base https://staging.antweb.org --out eyetest-out [--only species,genus]

Run by .github/workflows/eyetest.yaml (on demand, against staging through the same SSH tunnel as the e2e tests);
the screenshots come back as the run's artifact. Anonymous visitor only (no login). Read-only: GET requests.
tests/unit/test_eyetest_shoot.py tests the page list and the file names without a browser.
"""
import argparse
import os
import re
import sys

# (key, address, what a visitor should see). One of each main page type.
PAGES = [
    ("home", "/", "home page: search, AntWeb in numbers, recent images"),
    ("species", "/description.do?genus=pheidole&species=megacephala&rank=species", "species page with images and map"),
    ("genus", "/description.do?genus=strumigenys&rank=genus", "genus page: overview and species list links"),
    ("subfamily", "/description.do?subfamily=formicinae&rank=subfamily", "subfamily page"),
    ("specimen", "/specimen.do?code=casent0005904", "specimen page: images, data, map"),
    ("images", "/images.do?genus=strumigenys&species=emmae&rank=species", "species images page"),
    ("browse", "/browse.do?genus=tetramorium&species=bicarinatum&rank=species", "species specimens list"),
    ("country", "/country.do?name=Madagascar", "country page: numbers and lists"),
    ("adm1", "/adm1.do?name=California&country=United%20States", "state page"),
    ("bioregion", "/bioregion.do?name=Malagasy", "bioregion page"),
    ("genus_list", "/taxonomicPage.do?rank=genus&countryName=Madagascar", "genus list of a country"),
    ("species_list", "/taxonomicPage.do?rank=species&countryName=Comoros", "species list of a country"),
    ("museum", "/museum.do?code=CASC", "museum page"),
    ("search", "/advSearch.do", "advanced search form"),
    ("search_results", "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&genus=mystrium&resultRank=specimen&output=list", "search results"),
    ("view_images", "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen&output=viewImages&searchType=equals&name=Mystrium%20rogeri", "View images: one row a specimen, every image, photographer and date"),
    ("view_images_codes", "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen&output=viewImages&specimenCodeSearchType=equals&specimenCode=CASENT0001154%0ACASENT0001069%0ACASENT0001154%0ANO-MATCH-EXAMPLE", "View images of pasted codes: every code accounted for, in order"),
    ("compare_images", "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen&output=compareImages&searchType=equals&name=Mystrium%20rogeri%0AMystrium%20mysticum", "Compare images: species side by side"),
    ("statistics", "/statsPage.do", "statistics page"),
    ("imaging", "/imagingProgress.do", "imaging progress page"),
    ("about", "/about.do", "about page"),
    ("api", "/api.do", "API page"),
    # pages whose body left a container open until 2026-12-08 (the full-width footer sat in a narrow box)
    ("cite", "/citing_antweb.jsp", "How to cite AntWeb"),
    ("endemic", "/endemic.do?geolocaleId=1", "endemic species list of a place"),
    ("map", "/bigMap.do?specimen=casent0005904", "map page of a specimen"),
    ("introduced", "/introduced.do?bioregionName=Malagasy", "introduced species list of a bioregion"),
    # Compare images (2026-12-10): three species side by side; then head, profile and dorsal of each specimen
    ("compare", "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen&output=compareImages&searchType=equals&name=Mystrium+rogeri%0AMystrium+mysticum%0AMystrium+voeltzkowi", "Compare images: head images of three species side by side"),
    ("compare_all", "/advancedSearch.do?searchMethod=advancedSearch&advanced=true&family=formicidae&resultRank=specimen&output=compareImages&searchType=equals&name=Mystrium+rogeri%0AMystrium+mysticum%0AMystrium+voeltzkowi#view=all", "Compare images, All three: head, profile and dorsal of each specimen"),
]

WIDTHS = [("laptop", 1280, 900), ("phone", 390, 844)]

# Controls a visitor clicks: header links, menus, page tools, buttons.
CONTROLS = ("a[href], button, input[type=submit], input[type=button], #cite, [role=button]")

COVERED_JS = """(sel) => {
  const out = [];
  for (const e of document.querySelectorAll(sel)) {
    const r = e.getBoundingClientRect();
    if (r.width < 4 || r.height < 4) continue;
    const st = getComputedStyle(e);
    if (st.visibility === 'hidden' || st.display === 'none' || st.pointerEvents === 'none') continue;
    const x = r.left + r.width / 2, y = r.top + r.height / 2;
    let cx = x, cy = y;
    if (x < 0 || y < 0 || x >= innerWidth || y >= innerHeight) {
      // below the first screen (a footer link, a lower "Cite this page"): scroll it to the middle, then look
      e.scrollIntoView({block: 'center', inline: 'center'});
      const r2 = e.getBoundingClientRect();
      cx = r2.left + r2.width / 2; cy = r2.top + r2.height / 2;
      if (cx < 0 || cy < 0 || cx >= innerWidth || cy >= innerHeight) continue;
    }
    const hit = document.elementFromPoint(cx, cy);
    if (!hit || hit === e || e.contains(hit) || hit.contains(e)) continue;
    const label = (e.innerText || e.value || e.getAttribute('aria-label') || e.id || e.tagName).trim().slice(0, 40);
    const by = hit.id ? '#' + hit.id : (hit.className && typeof hit.className === 'string' ? '.' + hit.className.split(' ')[0] : hit.tagName);
    out.push(label + ' (covered by ' + by + ')');
  }
  scrollTo(0, 0);
  return out.slice(0, 20);
}"""


def file_name(n, key, width_name):
    """'03-genus-laptop.png': numbered in page order, so a reader goes through them in order."""
    if not re.fullmatch(r"[a-z0-9_]+", key) or not re.fullmatch(r"[a-z]+", width_name):
        raise ValueError("bad key or width: %r %r" % (key, width_name))
    return "%02d-%s-%s.png" % (n, key, width_name)


def number(key):
    """The page's place in PAGES (from 1): the same file name in a full run and with --only."""
    return [k for k, _, _ in PAGES].index(key) + 1


def cell(text):
    """One index.tsv cell: tabs and line breaks (a link's text, an error message) would split the row."""
    return re.sub(r"[\t\r\n]+", " ", text or "").strip()


def chosen(only):
    keys = [k for k, _, _ in PAGES]
    if not only:
        return list(PAGES)
    want = [w.strip() for w in only.split(",") if w.strip()]
    unknown = [w for w in want if w not in keys]
    if unknown:
        raise SystemExit("unknown page(s): %s (known: %s)" % (", ".join(unknown), ", ".join(keys)))
    return [p for p in PAGES if p[0] in want]


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--base", required=True)
    ap.add_argument("--out", default="eyetest-out")
    ap.add_argument("--only", default="")
    a = ap.parse_args(argv)
    pages = chosen(a.only)
    from playwright.sync_api import sync_playwright
    os.makedirs(a.out, exist_ok=True)
    args = []
    rules = os.environ.get("ANTWEB_BROWSER_HOST_RULES")
    if rules:
        args.append("--host-resolver-rules=" + rules)
    rows = ["file\tpage\turl\tstatus\tjs_errors\tcovered_controls\twhat_to_see"]
    failed, unchecked = [], []
    with sync_playwright() as p:
        b = p.chromium.launch(args=args)
        for width_name, w, h in WIDTHS:
            ctx = b.new_context(viewport={"width": w, "height": h},
                                ignore_https_errors=bool(os.environ.get("ANTWEB_BROWSER_IGNORE_HTTPS_ERRORS")))
            for key, path, what in pages:
                pg = ctx.new_page()
                errors = []
                pg.on("pageerror", lambda e, errors=errors: errors.append(str(e)[:120]))
                name = file_name(number(key), key, width_name)
                status = ""
                try:
                    r = pg.goto(a.base.rstrip("/") + path, wait_until="load", timeout=90000)
                    status = str(r.status) if r else ""
                    try:
                        pg.wait_for_load_state("networkidle", timeout=15000)
                    except Exception:
                        pass
                    # the screenshot first: the covered check scrolls controls into view, which also moves lists
                    # that scroll sideways, and a screenshot taken after it showed them cut off (2026-12-08)
                    pg.screenshot(path=os.path.join(a.out, name), full_page=True)
                    try:
                        covered = pg.evaluate(COVERED_JS, CONTROLS)
                    except Exception as e:   # the screenshot exists: say what failed, and fail the run
                        covered = ["(covered check failed: %s)" % str(e).splitlines()[0][:100]]
                        unchecked.append(name)
                except Exception as e:
                    covered = ["(page failed: %s)" % str(e).splitlines()[0][:100]]
                    failed.append(name)  # no screenshot: a missing PNG must not pass
                if not status.startswith("2") and name not in failed:
                    failed.append(name)
                    if name in unchecked:   # one error line per page: it did not load
                        unchecked.remove(name)
                rows.append("\t".join(cell(x) for x in [name, key, path, status, " | ".join(errors), " | ".join(covered), what]))
                print(name, status, "errors:%d" % len(errors), "covered:%d" % len(covered), flush=True)
                pg.close()
            ctx.close()
        b.close()
    with open(os.path.join(a.out, "index.tsv"), "w", encoding="utf-8") as f:
        f.write("\n".join(rows) + "\n")
    if failed:
        # the run must not look green when pages did not load (a dropped tunnel, a restart)
        print("::error::%d page(s) did not load: %s" % (len(failed), ", ".join(failed)), flush=True)
    if unchecked:
        print("::error::covered check failed on %d page(s) (screenshots taken): %s" % (len(unchecked), ", ".join(unchecked)), flush=True)
    return 1 if failed or unchecked else 0


if __name__ == "__main__":
    sys.exit(main())
