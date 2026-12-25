"""What visits leave in memory (2026-12-25).

Production stopped answering three times on 24 and 25 December 2026: every page view of a robot is a new visit, and every
visit kept its map, with up to 5,000 specimens, for half an hour. No page was wrong, so no test noticed. This one opens
pages of each kind that has a map as 280 separate visits and compares what stays in memory before and after
(Server Status, "What fills the memory"; administrators). Staging only.
"""
import re
from concurrent.futures import ThreadPoolExecutor

import numbers_sample as ns
from antweb import BASE_URL, TIMEOUT, new_session
from staging_accounts import login, needs

PAGES = (
    "/description.do?genus=mystrium&rank=genus&project=allantwebants",
    "/bigMap.do?taxonName=amblyoponinaemystrium",
    "/browse.do?genus=mystrium&rank=genus&project=allantwebants",
    "/images.do?genus=mystrium&rank=genus&project=allantwebants",
    "/description.do?subfamily=amblyoponinae&rank=subfamily&project=allantwebants",
    "/specimen.do?code=casent0100367",
    "/collection.do?name=ANTC2113",
)
VISITS = 40          # of each page
MAX_MAPS = 40        # left by 280 visits; the fault left one with every map page (about 160)
MAX_SPECIMENS = 40_000


def _counts(session, token):
    r = session.post(BASE_URL + "/serverStatus.do?action=memory", data={"_csrf": token}, timeout=TIMEOUT)
    assert r.status_code == 200, r.status_code
    m = re.search(r"Visits: (\d+); maps: (\d+); specimens: (\d+)", ns.text_of(r.text))
    assert m, "Server Status did not list what fills the memory"
    return tuple(int(x) for x in m.groups())


def _visit(path):
    with new_session() as s:      # no cookie: a new visit each time, as robots do
        return path, s.get(BASE_URL + path, timeout=TIMEOUT).status_code


@needs("admin")
def test_visits_leave_no_maps_in_memory():
    s, token, _lid = login("admin")
    before = _counts(s, token)
    with ThreadPoolExecutor(max_workers=4) as pool:
        answers = list(pool.map(_visit, PAGES * VISITS))
    bad = [a for a in answers if a[1] != 200]
    assert len(bad) <= len(answers) // 10, f"too few pages answered to judge: {bad[:5]}"
    after = _counts(s, token)
    print(f"visits {before[0]} -> {after[0]}, maps {before[1]} -> {after[1]}, specimens {before[2]} -> {after[2]}")
    assert after[0] - before[0] >= 100, f"the visits were not separate visits: {before} -> {after}"
    assert after[1] - before[1] <= MAX_MAPS, f"maps stay in memory after the visit's page was sent: {before} -> {after}"
    assert after[2] - before[2] <= MAX_SPECIMENS, f"specimens stay in memory: {before} -> {after}"
