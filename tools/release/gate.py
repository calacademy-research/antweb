#!/usr/bin/env python3
"""Release gate: may this pull request be merged to master (which deploys production)?

    python3 tools/release/gate.py PR_NUMBER [--nightly-checked] [--daily-update-checked] [--daily-update-ended] [--no-review "reason"]

Prints one line per check and then GATE OPEN or GATE CLOSED (exit 0 or 1). Claude runs it before every merge
and pastes the result into the pull request. The checks (decided by Brian Fisher, 2026-11-05; docs in
tools/release/README.md):

 1. tests     The "Tests" workflow (compile, unit tests) passed on the PR head.
 2. staging   The FULL end-to-end run of the PR head finished while staging had the head's code (the last staging
              deploy before the run was of the head, or of the "merge -s ours" staging commit with the head's files:
              staging_had_head); a failed test is allowed only if check 3 lists it. A PR that changes only files outside the site (NO_SITE_PATHS:
              docs, unit tests, production smoke and speed checks, release tools, the place tools run only by hand)
              needs no staging run.
              A full run that failed only because of its tests needs no second full run: when only test files changed
              since (never the site, the tests' helpers or recorded pages), a correction run of the failed and the
              corrected tests completes it (tools/release/correction.py; Brian Fisher, 2026-12-26).
 3. known     Every failure of that run is in tests/e2e/known-failures.toml, and no entry there has expired.
 4. nightly   A PR that changes nightly code (NIGHTLY_PATHS) has run through a staging nightly: --nightly-checked,
              or a PR comment line "nightly-checked: <head sha>", says Claude read the morning compute.log for this
              commit and the morning tests passed.
 5. review    The latest Claude review comment is for the head commit and starts "No blocking issues";
              --no-review "reason" when there is none (for example, the review credit is used up).
 6. window    Not between 04:45 and the end of today's daily update (Brian Fisher, 2026-11-24: "the merge gate should
              have logic that makes sense"; before, a fixed clock closed it until 08:15 though the update ended at
              05:55). From 04:45 Pacific the gate is closed until dailyUpdate.do says the run that started today has
              ended (finished or failed), and at the latest until 08:15, when check 8 alone decides. When the page
              cannot be read inside the window (from Claude's workspace it cannot; the HTML form of the page has
              no date and never opens it), --daily-update-ended says a person read on dailyUpdate.do that the run
              that started today has ended; it opens the window from 05:15 on (the run starts at 05:00, so none
              has ended before). The same floor holds when the gate reads the status itself: no run of today
              opens the window before 05:15, so a scheduled run that fails at 05:03 waits until 05:15 too. It is not --daily-update-checked ("not running", true also before today's run
              starts). Without it the window stays closed until 08:15.
 7. rollback  The PR text has a "Rollback:" line.
 8. daily     The daily update is not running on production now (dailyUpdate.do?format=json, the latest run's state).
              When the page cannot be read (Cloudflare challenge, no network, unexpected answer) the check fails as
              "unknown - check dailyUpdate.do by hand"; --daily-update-checked (the page was read by hand) lets it pass.

 (Checks 9 and 10 run after a deploy: the production smoke run and the morning check, docs/runbook.md.)
11. testfirst A PR that changes code brings a test that FAILED on the code before the change (Brian Fisher, 2026-12-05,
              after Joe Russack's review): the "Test first" workflow passed on the head (tools/release/test_first.py:
              unit and Java tests red on base and green on the head), or an e2e run of the head failed in test
              functions the PR adds or changes while staging had master's code (a recent master commit's tree), or
              Brian's account commented "Test-first: exempt <head sha> (Brian <date>: <words>)". Docs, tests and the version
              files alone need nothing.

12. class     The PR text has a line "Class: N, because ..." and N is the class the gate works out from the changed files
              (CLASS_RULES below), or higher. A lower N fails. The checks of the higher of the two apply.
13. agreed    The PR text has a line "Agreed by Brian: <date>, <his words>".
14. yes       Class 3 only: a line "Brian's yes: <date>, <his words>" in the PR text, or in a comment of a member or
              collaborator, after he was shown in plain words what changes, how many records, and how to undo it.

15. defs      A PR that changes source, pages (JSP), scripts or the API (DEFINITION_PATHS) has a line "Definitions:"
              in its text that names the settled definitions it uses (the "### " headings of docs/definitions.md at
              the head; an unknown name fails), or "Definitions: none (no count, label, list or filter changes)"
              (Brian Fisher, 2026-12-23 08:46). The Claude review checks the change against the file (check 5).

The three classes (Brian Fisher's merge rule of 2026-12-23; the highest class of any changed file is the PR's):
 Class 1 DISPLAY  layout, CSS, wording, links, how existing records are shown. Check 2 takes, besides a full run, the
                  pull request's own quick run (the tests of the changed areas, tests/e2e/areas.toml) when it ran
                  while staging had the head: start it again (Re-run) once the head is staged.
 Class 2 RESULTS  search, counts, maps, API output, daily-update code: every check as before (the FULL run).
 Class 3 DATA     writes to records, database structure, logins, permissions, security, server settings: as class 2,
                  plus check 14.

Read-only: it only reads the GitHub API (through the gh command line tool), the repository, and one GET of the
production daily update status (no sign-in).
"""
import argparse
import ast
import datetime as dt
import fnmatch
import importlib.util
import io
import json
import os
import re
import subprocess
import sys
import tarfile
import tomllib
import urllib.error
import urllib.request
from pathlib import Path
from zoneinfo import ZoneInfo

REPO = "calacademy-research/antweb"
ROOT = Path(__file__).resolve().parents[2]
KNOWN_FAILURES = ROOT / "tests/e2e/known-failures.toml"
PACIFIC = ZoneInfo("America/Los_Angeles")
CLOSED_FROM, CLOSED_UNTIL = dt.time(4, 45), dt.time(8, 15)
REVIEW_MARKER = "<!-- claude-review -->"
REVIEW_BOT = "github-actions[bot]"   # the account the review workflow posts as
MAX_KNOWN_DAYS = 7
# Check 8. The JSON form needs no sign-in (DailyUpdateAction); the HTML page needs a curator login and, like every page,
# is behind Cloudflare's challenge, so the gate reads the JSON. ANTWEB_DAILY_UPDATE_URL points it elsewhere (for
# example an SSH tunnel to Tomcat's local port, http://127.0.0.1:18081/dailyUpdate.do?format=json).
DAILY_UPDATE_URL = os.environ.get("ANTWEB_DAILY_UPDATE_URL", "https://www.antweb.org/dailyUpdate.do?format=json")
DAILY_UPDATE_TIMEOUT = 20
UNKNOWN_DAILY = "unknown - check dailyUpdate.do by hand"

# Code the nightly run executes (UtilDataAction's sets, the Scheduler, the counts and lists it fills). A PR that
# changes one of these waits for a staging nightly (check 4): 2026-11-03 count check, 2026-11-04 subfamilies,
# 2026-11-06 set 4 past the pool's 60 minutes were all found that way.
NIGHTLY_PATHS = [
    "src/org/calacademy/antweb/util/UtilDataAction.java",
    "src/org/calacademy/antweb/util/Scheduler.java",
    "src/org/calacademy/antweb/util/SchedulerCall.java",
    "src/org/calacademy/antweb/home/*Count*Db.java",
    "src/org/calacademy/antweb/home/Place*Db.java",
    "src/org/calacademy/antweb/home/PlaceSpecimens.java",   # the Specimens of every place page (2026-12-24)
    "src/org/calacademy/antweb/home/PlaceTotals.java",
    "src/org/calacademy/antweb/home/ObjectMapDb.java",      # the stored maps of taxa, places and groups (29 Dec 2026)
    "src/org/calacademy/antweb/home/GeolocaleDb.java",
    "src/org/calacademy/antweb/home/BioregionDb.java",
    "src/org/calacademy/antweb/home/MuseumDb.java",
    "src/org/calacademy/antweb/home/StatisticsDb.java",
    "src/org/calacademy/antweb/home/TaxonSetDb.java",
    "src/org/calacademy/antweb/home/TaxonDb.java",
    "src/org/calacademy/antweb/home/ParentRows.java",
    "src/org/calacademy/antweb/upload/SpecimenNameUpdate.java",
    "src/org/calacademy/antweb/upload/SpeciesListUploader.java",
    "src/org/calacademy/antweb/upload/SpeciesListUpload.java",
    "src/org/calacademy/antweb/upload/SpellingHistory*.java",
    "src/org/calacademy/antweb/upload/TaxonWorks*.java",
    "src/org/calacademy/antweb/ListView.java",
    "WEB-INF/struts-configDbAnt.xml",
]


# The class of a pull request (Brian Fisher's merge rule, 2026-12-23): 1 DISPLAY, 2 RESULTS, 3 DATA. Each changed file
# gets the class of the FIRST rule below whose pattern matches its path (fnmatch: * also crosses "/"); the pull request
# gets the highest class of its files. The class 3 rules stand first, so where two rules match the higher one decides.
# A file that no rule matches is class 3 ("if unsure, use the higher and say why"): add a rule for it here.
CLASS_NAMES = {1: "DISPLAY", 2: "RESULTS", 3: "DATA"}
CLASS_RULES = [
    # documentation is display wherever it lies (README.md of a tool, docs of the docker setup)
    (1, "*.md"),
    # ---- class 3, DATA: writes records, database structure, logins, permissions, security, server settings ----
    # database structure (db/upgrade) and the lookup tables loaded into it. A db/upgrade/**.sql that only ADDS new
    # empty tables or columns outside RECORD_TABLES is class 2 (upgrade_class; Brian Fisher, 2026-12-23 07:40)
    (3, "db/*"),
    (3, "*.sql"),                            # SQL scripts, wherever they lie
    (3, "src/*/upload/*"),                   # specimen, species list, image and TaxonWorks uploads
    (3, "src/*[Uu]pload*"),                  # upload code elsewhere (imageUploader, *UploadDb.java, UploadMgr)
    (3, "src/*/curate/*"),                   # curator tools: they save logins, groups, projects, places, species lists
    (3, "src/*Login*"),                      # logins
    (3, "src/*Password*"),                   # passwords and their reset
    (3, "src/*Curator*"),                    # curator accounts and what they may do
    (3, "src/*ApiKey*"),                     # API keys
    (3, "src/*Token*"),                      # remember-me and form tokens
    (3, "src/*Csrf*"),                       # the form token check
    (3, "src/*Turnstile*"),                  # the robot check on forms
    (3, "src/*Security*"),                   # security
    (3, "src/*Permission*"),                 # permissions
    (3, "src/*Access*"),                     # who may see or change what (SpeciesListAccess)
    (3, "src/*Session*"),                    # sessions (SessionRequestFilter, EditSessionAction)
    (3, "src/*Filter.java"),                 # servlet filters: every request passes them (remember-me, JSP allow list)
    (3, "WEB-INF/struts-config*.xml"),       # which action answers an address, and the roles it asks for
    (3, "WEB-INF/web.xml"),                  # filters, security constraints
    (3, "docker/*"),                         # the containers: Tomcat, MySQL, Caddy, the API image, crontab
    (3, "docker-compose*.yml"),              # the containers' settings
    (3, "*Caddyfile*"),                      # the web server in front of the site
    (3, "*Dockerfile*"),                     # an image's build, wherever it lies
    (3, "*.dockerignore"),                   # what goes into an image
    (3, ".github/workflows/deploy*.yaml"),   # the deploys to production and staging
    (3, ".github/scripts/deploy.sh"),        # what a deploy runs on the server
    (3, ".github/known_hosts"),              # the servers' pinned host keys
    (3, "bin/*"),                            # server scripts (dumps, restart checker, clean-up)
    (3, "etc/*"),                            # server settings
    (3, "*.cron"),                           # cron lines installed on a server
    (3, "*crontab*"),                        # the container's crontab
    (3, "api/*keys*"),                       # the API's keys
    (3, "api/*load_*"),                      # loads measurement records into the database
    (3, "api/*deploy*"),                     # the API's deploy script
    (3, "tools/place/*"),                    # place tools: they correct place records
    (3, "tools/data/*"),                     # data correction tools and their lists
    (3, "tools/staging/*"),                  # staging refresh, scrub and test accounts
    (3, "tools/api/*"),                      # test API key and the usage login
    (3, "tools/imagepick/*"),                # image scores written every night
    # ---- class 2, RESULTS: reads data, can change the numbers, lists and maps people see ----
    *((2, p) for p in NIGHTLY_PATHS),        # code of the daily update (it also waits for a staging run of it: check 4)
    (2, "src/*/search/*"),                   # search
    (2, "src/*Count*"),                      # counts
    (2, "src/*Map*.java"),                   # maps
    (2, "web/maps/*"),                       # the map pages and their scripts
    (2, "api/*"),                            # the Python API
    # every other source file. A Java file is class 3 when its changed lines write to records (java_sql_class)
    (2, "src/*"),
    (2, "WEB-INF/*"),                        # libraries, message texts, tag libraries: every page uses them
    (2, "META-INF/*"),                       # the web application's manifest
    (2, "build.xml"),                        # how the site is compiled
    (2, "tools/*"),                          # release tooling and other tools (unsure between 1 and 2: the higher)
    (1, ".github/workflows/tests.yaml"),     # only runs the unit tests: nearly every display PR adds a step to it
    (1, ".github/workflows/test-first.yaml"),  # only runs tests (check 11)
    (2, ".github/*"),                        # workflows other than the deploys, their scripts and settings
    # ---- class 1, DISPLAY: layout, CSS, wording, links, how existing records are shown ----
    # pages (JSP), scripts, styles, images, documents. The pages that log in or upload go one class up: a form
    # token or a field that is dropped there breaks what the full run tests (review of #545)
    (2, "web/*[Ll]ogin*"),
    (2, "web/*[Uu]pload*"),
    (1, "web/*"),
    (1, "docs/*"),                           # documentation
    (1, "doc/*"),                            # old documentation
    (1, "tests/*"),                          # unit, end-to-end and smoke tests
    (1, "test/*"),                           # Java unit tests
    (1, "release-notes/*"),                  # release notes
    (1, ".version"),                         # the version shown in the header
    (1, ".gitignore"),                       # what git leaves out
]
# Java files of class 2 are judged by the changed lines of the pull request's diff (java_sql_class): class 3 when one
# writes to a table that holds records, changes or removes structure, or writes to a table the gate cannot name. The
# curator actions under curate/ write through other classes without SQL of their own: class 3 by their path above.
JAVA_SQL = "src/*.java"
# Database upgrade files that are read at the head (upgrade_class): class 2 when every statement only adds something new
# and empty (CREATE TABLE, ALTER TABLE ... ADD COLUMN / ADD KEY) to a table that holds no records; class 3 otherwise
# (Brian Fisher, 2026-12-23 07:40: "adding new empty columns or tables that hold no specimen, taxon, image or place
# records (such as feedback) is class 2, not class 3. Changing or removing existing columns stays class 3").
UPGRADE_SQL = "db/upgrade/*.sql"
# The tables that hold records (docs/data-model.md, section 2, the tables of sections 3 to 7: names and specimens,
# places, species lists of places, images, page text; of section 8 the uploads and what they fill; of section 9 the
# accounts: logins and groups are class 3 too). A statement on one of them, or with a foreign key to one, is class 3.
RECORD_TABLES = {
    "specimen", "taxon", "homonym", "taxon_prop",
    "geolocale", "project", "museum", "bioregion", "statistics", "place_update",
    "geolocale_taxon", "proj_taxon", "museum_taxon", "bioregion_taxon", "geolocale_taxon_dispute", "proj_taxon_dispute",
    "geolocale_taxon_log", "geolocale_taxon_log_detail", "proj_taxon_log", "proj_taxon_log_detail",
    "taxon_set_parked", "place_genus_curation", "place_specimen_name", "list_removal_log",
    "image", "group_image", "image_upload", "image_uploaded", "image_upload_refused", "image_like", "place_image_count",
    "imaging_progress", "imaging_unimaged", "artist", "copyright", "license", "artist_group", "measurement",
    "description_edit", "description_hist", "description_homonym", "event",
    "upload", "upload_line", "worldants_upload", "specimen_name_update", "distribution_outlier",
    "distribution_outlier_answer", "genus_concept_rule", "object_map",
    "ant_group", "group_count", "login", "login_project", "login_country", "password_reset", "remember_token", "api_key",
}
# ... and their relatives: any table with one of these in its name (image_score, specimen_backup_2026, adm1, country)
RECORD_ROOTS = ("specimen", "taxon", "homonym", "image", "imaging", "geolocale", "place", "adm1", "country", "museum",
                "bioregion", "project", "proj_", "description", "upload", "login", "group", "password", "token", "api_key",
                "species", "dwc", "darwin_core", "object_")

# A class 1 pull request that changes how the quick run chooses its tests needs the full run (check 2).
E2E_SELECTION_FILES = ["tests/e2e/areas.toml", "tests/e2e/areas.py", "tests/e2e/select_tests.py", "tests/e2e/conftest.py",
                       ".github/workflows/e2e.yaml"]
# Check 15 (Brian Fisher, 2026-12-23 08:46: "a pull request that changes a count, label, list or filter names the
# definitions it uses"). The settled definitions are the "### " headings of DEFINITIONS_FILE; a pull request that
# changes one of DEFINITION_PATHS (what can show a count, label, list or filter) needs the "Definitions:" line.
DEFINITIONS_FILE = "docs/definitions.md"
DEFINITION_PATHS = ["src/*", "web/*.jsp", "web/*.js", "api/*"]
DEFINITIONS_LINE = re.compile(r"(?im)^\W*definitions\W*:(.*)$")
DEFINITIONS_NONE = "Definitions: none (no count, label, list or filter changes)"
CLASS_LINE = re.compile(r"(?im)^\W*class\W*:\W*([0-9]+)(.*)$")
AGREED_LINE = re.compile(r"(?im)^\W*agreed by brian\W*:(.*)$")
YES_LINE = re.compile(r"(?im)^\W*brian['\u2019`]s yes\W*:(.*)$")
YES_NEEDS = ("show Brian in plain words what changes, how many records, and how to undo it; then add his answer to the "
             "pull request text as a line \"Brian's yes: <date>, <his words>\"")

# Files that are not part of the site: a PR that changes only these needs no staging run (check 2). Production smoke
# and speed checks, unit tests, docs and the release tools run on GitHub or by hand, never on the site. So do the place
# tools that are only ever run by hand (tested by tests/unit; review of #393): not the place report the host's cron runs
# every day (place_daily.py, place_corrections.py, coordinate_country.py, adm1_shape_map.csv, its skip file and the
# cron line), which writes to the database, so it keeps the staging run. tests/e2e is not here: e2e tests run against
# staging.
HAND_RUN_PLACE_TOOLS = ["iso_states.py", "build_iso3166_2.py", "iso3166_2.tsv", "iso3166_countries.tsv", "english_names.tsv", "country_rename.py",
                        "island_countries.py", "place_fix.py", "empty_states.py", "adm1_boxes_gadm.py"]
NO_SITE_PATHS = [
    "docs/*", "release-notes/*", "tools/release/*", "tests/unit/*", "tests/smoke/*",
    *("tools/place/" + f for f in HAND_RUN_PLACE_TOOLS),
    ".github/workflows/prod-*.yaml", ".github/workflows/release-gate.yaml",
]

# Check 4 by a PR comment: Claude writes a line "nightly-checked: <head sha>" once the staging nightly ran that commit
# clean (morning compute.log and tests read). Tied to the sha, so it never passes another commit (reviews of ae01dd6
# and c3e1f3c: a label could stay on a newer or an older head); only members and collaborators count.
NIGHTLY_MARK = re.compile(r"^nightly-checked:\s*([0-9a-f]{7,40})\b", re.M)
TRUSTED = {"OWNER", "MEMBER", "COLLABORATOR"}


# check 11 shares its rules (what is code, the exemption line, which files are e2e tests) with the Test first workflow
_spec = importlib.util.spec_from_file_location("test_first", Path(__file__).with_name("test_first.py"))
test_first = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(test_first)

# check 2 shares its rules for a correction run (test files only) with the End-to-end tests workflow
_spec = importlib.util.spec_from_file_location("correction", Path(__file__).with_name("correction.py"))
correction = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(correction)


# ---- the checks, as plain functions (tests/unit/test_release_gate.py) ----

def nightly_checked_by_comment(comments, head):
    """True when a member or collaborator wrote "nightly-checked: <sha>" for this head (the sha, or its first 7 or more
    characters)."""
    for c in comments:
        if c.get("author_association") not in TRUSTED:
            continue
        for m in NIGHTLY_MARK.finditer(c.get("body") or ""):
            if head.startswith(m.group(1)):
                return True
    return False


def e2e_while_staged(e2e_start, e2e_end, staging_runs, tree_of, head_tree):
    """True when staging had the head's code for the whole full e2e run: the newest staging deploy that finished before
    the run started deployed the head's tree and succeeded, and no deploy of another tree started before the run ended
    (reviews of 7c371b0 and bf87d37: a PR staged before or during the run would otherwise pass check 2 for another PR).
    A deploy of the head's own commit has the head's tree, so it counts the same way."""
    stamp = lambda r: r.get("updated_at") or r.get("created_at") or ""
    before = [r for r in staging_runs if r.get("status", "completed") == "completed" and stamp(r) <= e2e_start]
    if not before:
        return False
    last = max(before, key=stamp)
    if last.get("conclusion") != "success" or tree_of(last["head_sha"]) != head_tree:
        return False
    # deploys that ran into the test run: created before it ended and not finished when it started (review of 1832d16:
    # one created before the last finished but still running at the start)
    during = [r for r in staging_runs if r is not last and (r.get("created_at") or "") <= e2e_end
              and not (r.get("status", "completed") == "completed" and stamp(r) <= e2e_start)]
    return all(tree_of(r["head_sha"]) == head_tree for r in during)


def no_site_code(files):
    """True when every changed file is outside the site (NO_SITE_PATHS): staging has nothing to run."""
    top_md = lambda f: "/" not in f and f.endswith(".md")   # README.md and the like: top level only (review of bf87d37)
    return bool(files) and all(top_md(f) or any(fnmatch.fnmatch(f, p) for p in NO_SITE_PATHS) for f in files)


def staged_by_tree(head_tree, staging_runs, tree_of):
    """The successful Deploy Staging run whose commit has the PR head's tree, or None. Claude pushes a PR to staging as
    a "merge -s ours" commit on top of the staging branch: a different commit with the same files (the PR head's tree),
    so the run is never for the head's own sha (2026-11-17: check 2 was closed by hand on every PR)."""
    # the newest deploy of that tree decides: a failed redeploy after a good one is not passed (review of c3e1f3c)
    for run in sorted(staging_runs, key=lambda r: r.get("created_at") or "", reverse=True):
        if run.get("status", "completed") == "completed" and tree_of(run["head_sha"]) == head_tree:
            return run if run.get("conclusion") == "success" else None
    return None

def window_closed(now):
    """True between 04:45 and 08:15 Pacific, the hours in which the daily update usually runs."""
    t = now.astimezone(PACIFIC).time()
    return CLOSED_FROM <= t < CLOSED_UNTIL


def todays_update_ended(status, headers, text, now):
    """("ended" | "not ended" | "unread", detail) for today's (Pacific) daily update, from the status JSON.
    "ended": the newest run started today and has ended, finished or failed. "not ended": the answer says it is
    running, or that the newest run is not today's (today's has not started). "unread": anything the gate cannot
    read a date from (no JSON, a challenge, a login page, the HTML page, an unknown state): only then may a person's
    reading stand in. The date is the first 10 characters of "started", which DailyUpdateAction writes in Pacific
    local time without an offset (DailyUpdate.iso)."""
    state, detail = daily_update_state(status, headers, text)
    if state == "unknown":
        return "unread", detail
    if state == "running":
        return "not ended", detail
    try:
        runs = json.loads(text)["runs"]
    except (ValueError, KeyError, TypeError):
        return "unread", "the answer is not the status JSON, so it has no start date (only the JSON opens the window)"
    if not runs:
        return "not ended", "no daily update recorded yet: today's has not started"
    started = str(runs[0].get("started") or "")
    today = now.astimezone(PACIFIC).date().isoformat()
    # the run of the window: started today at or after 04:45. A run started by hand at 01:30 is today's by date,
    # but the scheduled 05:00 run is still to come (review of effb987)
    if started[:10] != today or started[11:16] < CLOSED_FROM.strftime("%H:%M"):
        return "not ended", f"today's daily update has not started (the latest started {started or 'unknown'} Pacific)"
    return "ended", detail


# The daily update starts at 05:00: no scheduled run of today has ended before 05:15 (both paths). The floor rests on
# the 05:00 run being listed as running by 05:15; when its row is written was not checked for this floor, so a row
# written later than that (Tomcat restarting at 05:00) is not covered: check 8 is the rest.
BY_HAND_FROM = dt.time(5, 15)


def window_check(now, fetch, ended_by_hand=False):
    """(ok, text) for check 6. Outside 04:45 to 08:15 Pacific: open. Inside: open only once today's daily update has
    ended; fetch() returns (status, headers, text) or raises. ended_by_hand (--daily-update-ended): a person read on
    dailyUpdate.do that the run that started today has ended; used only when the gate could not read the status
    itself ("unread"), and not before 05:15. It is a flag of its own: --daily-update-checked says "not running",
    which is also true before today's run starts."""
    if not window_closed(now):
        return True, "outside the daily update window (04:45 to 08:15 Pacific)"
    try:
        answer = fetch()
    except Exception as e:  # no network, DNS, timeout, proxy refusal: only the fetch, so a fault in the reading shows
        state, detail = "unread", f"no answer ({e.__class__.__name__}: {str(e)[:120]})"
    else:
        state, detail = todays_update_ended(*answer, now)
    early = now.astimezone(PACIFIC).time() < BY_HAND_FROM
    if state == "ended" and early:   # a run started by hand at 04:46 that ended at 04:55: the 05:00 run is still to come
        return False, f"04:45 to 08:15 Pacific: a run of today has ended ({detail}), but before 05:15 the 05:00 run is still to come"
    if state == "ended":
        return True, f"today's daily update has ended ({detail})"
    if state == "unread":
        if ended_by_hand and not early:
            return True, f"today's daily update has ended: read by hand (--daily-update-ended; here: {detail[:60]})"
        return False, (f"04:45 to 08:15 Pacific and the daily update status could not be read ({detail}); when "
                       "dailyUpdate.do shows that the run started today has ended, rerun with --daily-update-ended "
                       "(from 05:15) and, for check 8, --daily-update-checked; otherwise open at 08:15")
    return False, f"04:45 to 08:15 Pacific and today's daily update has not ended ({detail}); open when it ends, at the latest 08:15"


def daily_update_state(status, headers, text):
    """("running" | "not running" | "unknown", detail) from one answer of dailyUpdate.do (format=json, or the HTML page).

    Conservative: only an answer that clearly says the latest run is not running gives "not running"; anything else
    (a Cloudflare challenge, a login page, an error, a state the gate does not know, a run with no end) is "unknown"
    or "running"."""
    h = {str(k).lower(): str(v) for k, v in (headers or {}).items()}
    text = text or ""
    if h.get("cf-mitigated", "").lower() == "challenge" or any(
            t in text for t in ("Just a moment", "cf-chl", "challenge-platform")):
        return "unknown", f"Cloudflare challenge (HTTP {status})"
    if status != 200:
        return "unknown", f"HTTP {status}"
    try:
        data = json.loads(text)
    except ValueError:
        data = None
    if data is None:
        # the HTML page (util/dailyUpdate-body.jsp, DailyUpdateAction.runCard): the latest run's state is in
        # <p id="daily-update-state" data-state="running|ok|failed">
        m = re.search(r'<[^>]*\bid="daily-update-state"[^>]*>', text)
        if m:
            sm = re.search(r'\bdata-state="([a-z]+)"', m.group(0))
            state = sm.group(1) if sm else ""
        elif 'id="daily-update-none"' in text:
            return "not running", "no daily update recorded yet"
        else:
            return "unknown", "the answer is neither the daily update JSON nor its page (a login page?)"
        if state == "running":
            return "running", "the page says the daily update is running"
        if state in ("ok", "failed"):
            return "not running", f"latest daily update {'finished' if state == 'ok' else 'failed'} (page)"
        return "unknown", f"unexpected state {state!r} on the page"
    runs = data.get("runs") if isinstance(data, dict) else None
    if not isinstance(runs, list):
        return "unknown", "no runs list in the JSON"
    if not runs:
        return "not running", "no daily update recorded yet"
    run = runs[0]   # newest first (DailyUpdateAction.load)
    if not isinstance(run, dict):
        return "unknown", "unexpected run in the JSON"
    state, started, ended = run.get("state"), run.get("started"), run.get("ended")
    if state == "running":
        return "running", f"the daily update started {started} Pacific is running"
    if state == "ok" and ended:
        return "not running", f"latest daily update {started} to {ended} Pacific finished"
    if state == "failed":
        # a failed run has ended (or stopped with the server); merging does not race it
        return "not running", f"latest daily update (started {started} Pacific) failed, not running"
    return "unknown", f"unexpected state {state!r} (ended {ended!r}) in the JSON"


def fetch_daily_update(url=None):
    """One GET of the daily update status; (status, headers, text). Errors (no network, DNS, timeout) raise OSError."""
    req = urllib.request.Request(url or DAILY_UPDATE_URL, method="GET",
                                 headers={"User-Agent": "antweb-release-gate", "Accept": "application/json"})
    try:
        with urllib.request.urlopen(req, timeout=DAILY_UPDATE_TIMEOUT) as r:
            return r.status, dict(r.headers), r.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        return e.code, dict(e.headers or {}), (e.read().decode("utf-8", "replace") if e.fp else "")


def once(fetch):
    """fetch() made once: the same answer, or the same exception, on every call (checks 6 and 8 share one GET)."""
    answer = []

    def get():
        if not answer:
            try:
                answer.append(fetch())
            except Exception as e:
                answer.append(e)
        if isinstance(answer[0], Exception):
            raise answer[0]
        return answer[0]
    return get


def daily_update_checks(now, fetch, ended_by_hand, checked_by_hand):
    """((ok, text) of check 6, (ok, text) of check 8) from one GET of the daily update status: each flag reaches its
    own check only (--daily-update-ended check 6, --daily-update-checked check 8)."""
    status = once(fetch)
    return window_check(now, status, ended_by_hand), daily_check(status, checked_by_hand)


def daily_check(fetch, checked_by_hand):
    """(ok, text) for check 8. fetch() returns (status, headers, text) or raises."""
    try:
        answer = fetch()
    except Exception as e:  # no network, DNS, timeout, proxy refusal: only the fetch, so a fault in the reading shows
        state, detail = "unknown", f"no answer ({e.__class__.__name__}: {str(e)[:120]})"
    else:
        state, detail = daily_update_state(*answer)
    if state == "running":
        return False, f"the daily update is running on production ({detail}); wait until it ends"
    if state == "not running":
        return True, detail
    if checked_by_hand:
        return True, f"{UNKNOWN_DAILY} ({detail}); passed with --daily-update-checked (read by hand)"
    return False, f"{UNKNOWN_DAILY} ({detail}); when it is not running, rerun with --daily-update-checked"


def safe_gh(find):
    """(what find() gives, None), or (None, why) when GitHub did not answer: a failed gh call is a failed check 11,
    not a gate that stops without output for the other checks (review of #427). Used for the red e2e run on staging
    and for a Dependabot PR's commits (pr_author)."""
    try:
        return find(), None
    except (subprocess.CalledProcessError, json.JSONDecodeError, OSError) as e:   # not KeyError, TypeError: our faults
        detail = (getattr(e, "stderr", None) or str(e)).strip().splitlines()
        return None, f"{type(e).__name__}: {detail[-1] if detail else ''}"[:200]


def pr_author(opener, fetch_commits):
    """(author, error) to judge check 11 by: the opener; for a Dependabot PR what test_first.bump_author makes of the
    PR's commits (fetch_commits: every page of pulls/N/commits), and why they could not be read (reviews of #431)."""
    if opener != test_first.DEPENDABOT:
        return opener, None
    commits, error = safe_gh(fetch_commits)
    return (None, error) if error else (test_first.bump_author(opener, commits), None)


def test_first_state(files, exempt_words, tf_runs, red_staging_run, e2e_error=None, author=None, lookup_error=None,
                     commits_error=None):
    """(ok, text) for check 11. exempt_words: Brian's words from his exemption comment, or None; tf_runs: the "Test
    first" runs of the head, oldest first; red_staging_run: an e2e run of the head that failed in the PR's changed e2e
    test functions while staging had master's code, or None; author: what pr_author gives; lookup_error: why the
    search for that e2e run could not be made; commits_error: why a Dependabot PR's commits could not be read."""
    if not test_first.needs_test(files, author):
        if test_first.needs_test(files):
            return True, "Dependabot bump of dependency files only: no test needed (standing rule, Brian 2026-12-06)"
        return True, "no code changed (docs, tests, version files): no test needed"
    if exempt_words:
        return True, f"exempt: {exempt_words}"
    if commits_error and not test_first.needs_test(files, test_first.DEPENDABOT):   # only where the rule could pass it
        return False, f"could not read the PR's commits for the Dependabot rule ({commits_error}); run the gate again"
    if e2e_error:
        return False, f"could not read the PR's e2e tests ({e2e_error}); fix them, or Brian's exemption comment"
    own = [f for f in files if f in test_first.CHECK_FILES]
    if own:
        return False, (f"changes the test-first check itself ({', '.join(own)}), whose run then proves nothing: "
                       "Brian's exemption comment after reading the change")
    # only the pull_request runs of the workflow file count (a workflow_dispatch run takes any base; review of f44ab47)
    tf_runs = [r for r in tf_runs if r.get("event") == "pull_request" and r.get("path") == test_first.CHECK_FILES[1]]
    done = [r for r in tf_runs if r.get("status") == "completed" and r.get("conclusion") != "cancelled"]
    if done and done[-1].get("conclusion") == "success":
        return True, f"Test first passed, run {done[-1]['id']}"
    if red_staging_run:
        return True, f"red on staging with master's code: e2e run {red_staging_run['id']}"
    if lookup_error:
        return False, f"could not look for a red e2e run on staging ({lookup_error}); run the gate again"
    if not done:
        return False, "no finished Test first run for the head"
    return False, (f"Test first {done[-1]['conclusion']} (run {done[-1]['id']}): add a test that fails on the code "
                   "before the change, or an e2e run while staging has master's code, or Brian's exemption comment")


def changed_e2e_functions(pr_files, content_of):
    """The test function names (the part after the last ::) that the PR adds or changes in tests/e2e/test_*.py, from
    each file's patch (GitHub's PR files list) and its text at the head (content_of(path))."""
    names = set()
    for f in pr_files:
        if f.get("status") not in ("added", "modified") or not fnmatch.fnmatch(f["filename"], test_first.E2E):
            continue
        lines = test_first.added_lines(f.get("patch") or "")
        names |= {i.rsplit("::", 1)[-1] for i in test_first.changed_test_functions(content_of(f["filename"]), lines)}
    return names


def safe_changed_e2e_functions(pr_files, content_of):
    """(names, error): changed_e2e_functions, with an unreadable file or a gh error as check 11's failure instead of a
    gate run that does not finish (review of 9791f9f)."""
    for f in pr_files:
        if f.get("status") in ("added", "modified") and fnmatch.fnmatch(f["filename"], test_first.E2E):
            try:
                ast.parse(content_of(f["filename"]))
            except Exception as e:   # SyntaxError, or the contents API failing
                return set(), f"{f['filename']}: {type(e).__name__}"
    return changed_e2e_functions(pr_files, content_of), None


def unique_e2e_names(names, pr_paths, root=ROOT):
    """The names that no other e2e file (of master's checkout at root) defines as a test: a failure annotation names a
    test without its file, so a repeated name cannot say which test failed (review of 6e798a6)."""
    others = set()
    for f in sorted(Path(root).glob("tests/e2e/test_*.py")):
        if str(f.relative_to(root)) in pr_paths:
            continue
        try:
            tree = ast.parse(f.read_text(encoding="utf-8", errors="replace"))
        except SyntaxError:
            continue
        others |= {n.name for n in ast.walk(tree) if isinstance(n, (ast.FunctionDef, ast.AsyncFunctionDef))}
    return {n for n in names if n not in others}


def red_on_base_staging(failed, changed_functions):
    """True when a failed e2e test is one the PR adds or changes. The run's annotations name tests without their file
    ("test_y", "TestX::test_y", "test_y[param]": review of #427), so they are matched by function name."""
    return any(n.split("[", 1)[0].rsplit("::", 1)[-1] in changed_functions for n in failed)


# ---- the class of a pull request (checks 12 to 14, and what check 2 asks for) ----

def file_class(path):
    """(class, pattern) of the first rule of CLASS_RULES that matches the path; (3, None) when none does."""
    for cls, pattern in CLASS_RULES:
        if fnmatch.fnmatchcase(path, pattern):
            return cls, pattern
    return 3, None


def record_table(name):
    """True for a table that holds specimen, taxon, image or place records, uploads or accounts (RECORD_TABLES), or
    is named after one (RECORD_ROOTS)."""
    name = (name or "").strip("`\"").split(".")[-1].strip("`\"").lower()
    return name in RECORD_TABLES or any(root in name for root in RECORD_ROOTS)


_SQL_NAME = r"((?:[`\"]?\w+[`\"]?\.)?[`\"]?\w+[`\"]?)"
_ADD_ONLY = re.compile(r"add\s+(?:column\s+)?(?!(?:constraint|primary|foreign|partition|check|fulltext|spatial)\b)\w|"
                       r"add\s+(?:unique\s+)?(?:key|index)\b", re.I)


def _split_top(text, sep):
    """text cut at each sep that is not inside brackets."""
    parts, depth, start = [], 0, 0
    for i, ch in enumerate(text):
        depth += (ch == "(") - (ch == ")")
        if ch == sep and depth == 0:
            parts.append(text[start:i])
            start = i + 1
    return parts + [text[start:]]


def upgrade_class(sql):
    """(class, why) of a database upgrade file from its SQL. Class 2 only when every statement adds something new and
    empty to a table that holds no records: CREATE TABLE (not from a select or like another table), or ALTER TABLE
    whose every part is ADD COLUMN, ADD KEY or ADD INDEX; no foreign key to a record table. Anything else (DROP,
    MODIFY, CHANGE, RENAME, UPDATE, DELETE, INSERT, a statement on a record table, SQL the gate does not know, no
    text) is class 3, with the statement that decided it."""
    if sql is None:
        return 3, "could not be read at the head (removed?), so the higher class"
    text = re.sub(r"/\*.*?\*/", " ", sql, flags=re.S)
    text = re.sub(r"(?m)(--|#).*$", " ", text)
    text = re.sub(r"'(?:[^'\\]|\\.|'')*'", "''", text)    # the texts of defaults and comments say nothing
    added = []
    for statement in (" ".join(part.split()) for part in text.split(";")):
        if not statement:
            continue
        short = statement[:60]
        m = re.match(r"(?i)create\s+table\s+(?:if\s+not\s+exists\s+)?" + _SQL_NAME + r"\s*\((.*)$", statement)
        if m:
            if re.search(r"(?i)\bselect\b", statement):
                return 3, f"a table filled from a select is not empty: {short}"
        else:
            m = re.match(r"(?i)alter\s+table\s+" + _SQL_NAME + r"\s+(.*)$", statement)
            if not m:
                return 3, f"not only new empty tables or columns: {short}"
            for part in _split_top(m.group(2), ","):
                if not _ADD_ONLY.match(part.strip()):
                    return 3, f"changes or removes what exists, or is not known to the gate: {' '.join(part.split())[:60]}"
        if record_table(m.group(1)):
            return 3, f"on a table that holds records ({m.group(1)}): {short}"
        ref = next((t for t in re.findall(r"(?i)\breferences\s+" + _SQL_NAME, statement) if record_table(t)), None)
        if ref:
            return 3, f"a foreign key to a table that holds records ({ref}): {short}"
        added.append(m.group(1).strip("`\""))
    if not added:
        return 3, "no SQL statement found, so the higher class"
    return 2, "only adds new empty tables or columns, none on a table that holds records (" + ", ".join(dict.fromkeys(added)) + ")"


_JAVA_NAME = r"([`\w.\u00a7]+)"
_JAVA_CONCAT_NAME = re.compile(r'"\s*\+\s*([A-Za-z_]\w*)\s*\+\s*"')
_JAVA_SQL = [   # (kind, pattern) on a string of the code, one space between words
    ("create", re.compile(r"(?i)\bcreate\s+(?:temporary\s+)?table\s+(?:if\s+not\s+exists\s+)?" + _JAVA_NAME)),
    ("alter", re.compile(r"(?i)\balter\s+table\s+" + _JAVA_NAME + r"(.*)$")),
    ("structure", re.compile(r"(?i)\b(?:drop|truncate|rename)\s+table\b|\bdrop\s+(?:index|view|database|column)\b|"
                             r"\bcreate\s+(?:unique\s+)?index\b()")),
    ("rows", re.compile(r"(?i)\binsert\s+(?:ignore\s+)?into\s+" + _JAVA_NAME)),
    ("rows", re.compile(r"(?i)\breplace\s+into\s+" + _JAVA_NAME)),
    ("rows", re.compile(r"(?i)\bdelete\s+(?:[\w\u00a7]+\s+)?from\s+" + _JAVA_NAME + r"((?:\s+[\w\u00a7]+)?(?:\s+(?:inner\s+|left\s+)?join\s+[`\w.\u00a7]+)*)")),
    ("rows", re.compile(r"(?i)\bupdate\s+" + _JAVA_NAME + r"\b(.{0,160}?)\bset\s+[`\w.\u00a7]+\s*=")),
]
_JAVA_ADD = re.compile(r"(?i)add(?:\s+column)?\s*(?:$|(?!(?:constraint|primary|foreign|partition|check|fulltext|spatial)\b)\w)|"
                       r"add\s+(?:unique\s+)?(?:key|index)\b")


def _java_strings(lines, constants):
    """The strings of some lines of Java, each as the code builds it: "a " + NAME + " b" and "a " + "b" (also across
    lines) joined, a String constant of the file put in for its name, any other name as \u00a7name\u00a7. Comment lines
    are left out."""
    code = "\n".join(l for l in lines if not l.lstrip().startswith(("*", "//", "/*")))

    def name(m):
        value = constants().get(m.group(1))
        return value if value is not None else "\u00a7" + m.group(1) + "\u00a7"
    for _ in range(50):   # "a" + X + "b" + Y + "c": one name per pass
        code, n = _JAVA_CONCAT_NAME.subn(name, code)
        if not n:
            break
    code = re.sub(r'"\s*\+\s*"', "", code)
    return [" ".join(t.split()) for t in re.findall(r'"((?:[^"\\]|\\.)*)"', code)]


def _java_writes(strings):
    """(class, why, tables): 3 and why for the first SQL write in the strings that is class 3; else 2, None and the
    tables without records that the strings write to (rows, or new empty tables and columns)."""
    tables = []
    for text in strings:
        for kind, pattern in _JAVA_SQL:
            for m in pattern.finditer(text):
                short = m.group(0)[:60]
                if kind == "structure":
                    return 3, f"changes or removes database structure: {short}", []
                names = [m.group(1)]
                if kind == "rows" and m.lastindex and m.lastindex > 1:   # the tables joined in an update or delete
                    names += re.findall(r"[`\w.\u00a7]+", m.group(2))
                for n in names:
                    if "\u00a7" in n:
                        return 3, f"writes to a table not known ({n.strip(chr(167))}) from the changed lines: {short}", []
                    if record_table(n):
                        return 3, f"writes to a table that holds records ({n.strip('`')})", []
                if kind == "create" and re.search(r"(?i)\bselect\b", text):
                    return 3, f"a table filled from a select is not empty: {short}", []
                if kind == "alter":
                    for part in _split_top(m.group(2), ","):
                        if part.strip() and not _JAVA_ADD.match(part.strip()):
                            return 3, f"changes or removes what exists, or is not known to the gate: alter table {m.group(1)} {part.strip()[:40]}", []
                tables.append(m.group(1).strip("`"))
    return 2, None, list(dict.fromkeys(tables))


def java_sql_class(patch, content=None):
    """(class, why) of a Java file from the patch of the pull request's diff (GitHub's PR files list). Class 3 when an
    added or removed line, or an unchanged line GitHub shows next to one (the cheap form of "the method it touches"),
    has in a string an SQL write that is class 3: rows written to a table that holds records (record_table), structure
    changed or removed, a table the lines do not name. Without a patch (None: GitHub gives none for too large a diff)
    the whole file at the head is judged that way. Class 2 otherwise; why then names the tables without records it writes to or adds empty
    tables and columns to (Brian Fisher, 2026-12-23 07:40), or is None. content(): the file's text at the head, asked
    only when a string is built with a name, to read the file's String constants (TABLE = "feedback")."""
    known = {}

    def constants():
        if not known:
            text = (content() if content else None) or ""
            known.update({"": ""}, **dict(re.findall(r'\bString\s+(\w+)\s*=\s*"([^"]*)"\s*;', text)))
        return known
    if patch is None:
        text = content() if content else None
        if text is None:
            return 3, "no patch from GitHub (the diff is too large) and the file could not be read at the head: the higher class"
        known.update({"": ""}, **dict(re.findall(r'\bString\s+(\w+)\s*=\s*"([^"]*)"\s*;', text)))
        cls, why, _ = _java_writes(_java_strings(text.splitlines(), constants))
        if cls == 3:
            return 3, "no patch from GitHub (the diff is too large), so the whole file counts, and a line of it " + why
        return 2, "no patch from GitHub (the diff is too large): the whole file was read, no class 3 SQL write in it"
    lines = [l for l in patch.splitlines() if not l.startswith(("@@", "+++", "---", "\\"))]
    changed = [l[1:] for l in lines if l.startswith(("+", "-"))]
    # added and removed lines apart: a removed line and its replacement are two forms of one statement
    for part in ([l[1:] for l in lines if l.startswith("+")], [l[1:] for l in lines if l.startswith("-")]):
        cls, why, _ = _java_writes(_java_strings(part, constants))
        if cls == 3:
            return 3, "a changed line " + why
    if changed:
        cls, why, _ = _java_writes(_java_strings([l[1:] for l in lines if not l.startswith("-")], constants))
        if cls == 3:
            return 3, "changed next to a line that " + why
    tables = _java_writes(_java_strings(changed, constants))[2]
    if tables:
        return 2, "its changed lines write only to tables without records, or add new empty tables or columns (" + ", ".join(tables) + ")"
    return 2, None


def pr_class(files, content_of=None, patch_of=None):
    """(class, deciding files, notes) of a pull request from its changed paths: the highest class of any file, the
    files that have it, and why for each file that is not decided by a plain rule (no rule matches; a database
    upgrade file, upgrade_class; a Java file with SQL writes in its changed lines, java_sql_class). content_of(path):
    the file's text at the head, or None when it cannot be read (removed, an API fault). patch_of(path): the file's
    patch in the pull request's diff, "" when nothing in it changed, None when GitHub gives none (too large); without
    patch_of every Java file of class 2 counts as having none."""
    classes, notes = {}, []
    for f in files:
        cls, pattern = file_class(f)
        classes[f] = cls
        if pattern is None:
            notes.append(f"{f}: no rule for this kind of file, so the higher class")
        elif fnmatch.fnmatchcase(f, UPGRADE_SQL):   # always read: what it does is what Brian is shown, or not
            classes[f], why = upgrade_class(content_of(f) if content_of else None)
            notes.append(f"{f}: {why}")
        elif cls == 2 and fnmatch.fnmatchcase(f, JAVA_SQL):
            classes[f], why = java_sql_class(patch_of(f) if patch_of else None,
                                             lambda f=f: content_of(f) if content_of else None)
            if why:
                notes.append(f"{f}: {why}")
    top = max(classes.values(), default=1)
    return top, [f for f in files if classes[f] == top], notes


def class_line(cls, deciding, notes, most=6):
    """The line the gate prints: "Class 2 (RESULTS): file, file" and the reasons that are not a plain rule."""
    shown = ", ".join(deciding[:most]) + (f" and {len(deciding) - most} more" if len(deciding) > most else "")
    return f"Class {cls} ({CLASS_NAMES[cls]}): {shown or 'no files changed'}" + "".join(f"\n  ({n})" for n in notes[:most])


def _words(text):
    """The words of a line of the PR text, without markdown marks; "" for the unfilled template ("<date>, ...")."""
    words = (text or "").strip().strip("*_` \t").strip()
    return "" if re.fullmatch(r"<[^>]*>(\W*<[^>]*>)*", words) else words


def declared_class(body):
    """The number of the first "Class: N" line of the PR text; None without one, for another number than 1 to 3, and
    for the unfilled template "Class: 1, 2 or 3, because ..."."""
    m = CLASS_LINE.search(body or "")
    if not m or m.group(1) not in ("1", "2", "3") or re.match(r"\s*,\s*2\b", m.group(2)):
        return None
    return int(m.group(1))


def class_check(computed, declared):
    """(ok, text) for check 12: the declared class is the computed one or higher."""
    if declared is None:
        return False, f"no 'Class: N, because ...' line in the PR text (the files make it class {computed})"
    if declared < computed:
        return False, (f"the PR text says class {declared}, the changed files make it class {computed} "
                       f"({CLASS_NAMES[computed]}): a lower class is not accepted; correct the line")
    if declared > computed:
        return True, f"the PR text says class {declared}, higher than the files' class {computed}: class {declared} applies"
    return True, f"class {declared} in the PR text, as computed"


def agreed_by_brian(body):
    """The words of the "Agreed by Brian:" line of the PR text, or None when it is missing or empty."""
    return next((w for w in map(_words, AGREED_LINE.findall(body or "")) if w), None)


def brians_yes(body, comments=()):
    """The words of a "Brian's yes:" line in the PR text or in a comment of a member or collaborator, or None."""
    texts = [body or ""] + [c.get("body") or "" for c in comments if c.get("author_association") in TRUSTED]
    return next((w for t in texts for w in map(_words, YES_LINE.findall(t)) if w), None)


def yes_check(cls, words):
    """(ok, text) for check 14: class 3 needs Brian's yes in his words."""
    if cls < 3:
        return True, f"class {cls}: not needed (class 3 only)"
    if words:
        return True, f"Brian's yes: {words[:120]}"
    return False, "class 3 (DATA) needs Brian's yes: " + YES_NEEDS


def needs_definitions(files):
    """True when the PR changes source, a page, a script or the API: what can show a count, label, list or filter."""
    return any(fnmatch.fnmatchcase(f, p) for f in files for p in DEFINITION_PATHS)


def definition_names(text):
    """The names of the settled definitions: the "### " headings of docs/definitions.md."""
    return [m.strip().rstrip("#").strip() for m in re.findall(r"(?m)^###[ \t]+(\S.*)$", text or "")]


def _same_definition(name, heading):
    """A name of the PR text against a heading: the heading itself, or the heading without its part in brackets
    ("Images (settled 2026-10-12)") or after a colon; letter case and spaces do not count."""
    norm = lambda t: " ".join(t.lower().split())
    forms = {norm(heading), norm(re.sub(r"\s*\([^)]*\)\s*$", "", heading)), norm(heading.split(":", 1)[0])}
    return norm(name) in forms


def definitions_check(files, body, definitions):
    """(ok, text) for check 15. definitions: the text of docs/definitions.md at the head, or None when the file is not
    there (yet) or could not be read: the names are then not checked, and the line says so."""
    if not needs_definitions(files):
        return True, "no source, page (JSP), script or API file changed: no line needed"
    lines = [w for w in map(_words, DEFINITIONS_LINE.findall(body or "")) if w]
    if not lines:
        return False, (f"no 'Definitions:' line in the PR text: name the definitions of {DEFINITIONS_FILE} the change "
                       f"uses, or write \"{DEFINITIONS_NONE}\"")
    line = lines[0].rstrip(".").strip()
    if re.match(r"(?i)none\b", line):
        return True, "none (no count, label, list or filter changes, says the PR text; the review checks that)"
    valid = definition_names(definitions)
    if not valid:
        return True, (f"{line[:100]}: not checked, {DEFINITIONS_FILE} " +
                      ("is not in the repository at the head yet (or could not be read)" if definitions is None
                       else "has no '### ' headings"))
    named = [line] if any(_same_definition(line, h) for h in valid) else \
        [n.strip().strip("`*_\"' ").rstrip(".").strip() for n in re.split(r"[,;]", line) if n.strip().strip("`*_\"' .")]
    unknown = [n for n in named if not any(_same_definition(n, h) for h in valid)]
    if unknown:
        return False, (f"not a definition of {DEFINITIONS_FILE}: {', '.join(unknown)[:120]}. The definitions: "
                       + ", ".join(valid))
    return True, f"{', '.join(named)[:120]} ({DEFINITIONS_FILE})"


def run_kind(notes):
    """"full" or "quick": what the run's "e2e timing" annotation says (tests/e2e/conftest.py, E2E_RUN); None without."""
    for a in notes:
        if a.get("title") == "e2e timing":
            m = re.match(r"(full|quick) run", a.get("message") or "")
            if m:
                return m.group(1)
    return None


NIGHT_NOTICE = "e2e night tests"


def night_tests_missing(notes, files, load_areas=None):
    """The slow [night] tests (tests/e2e/areas.toml) that a full run left out although the pull request's files touch
    what they test (Brian Fisher, 2026-12-26 19:34); [] when the run may stand. Worked out from the files, not taken
    from the run."""
    left_out = set()
    for a in notes:
        if a.get("title") == NIGHT_NOTICE:
            left_out |= set((a.get("message") or "").replace("left out:", "").split())
    if not left_out:
        return []
    if load_areas is None:
        spec = importlib.util.spec_from_file_location("e2e_areas", ROOT / "tests/e2e/areas.py")
        mod = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(mod)
        load_areas = mod
    return sorted(left_out - set(load_areas.night_left_out(files)))


def quick_run_counts(cls, files):
    """True when check 2 may take a quick run: class 1 only, and the PR does not change how the quick run chooses
    its tests (E2E_SELECTION_FILES)."""
    return cls == 1 and not any(f in E2E_SELECTION_FILES for f in files)


def e2e_run_accepted(cls, files, run, notes):
    """True when this finished End-to-end tests run of the head is one check 2 can take for the class (whether staging
    had the head while it ran is checked apart). Any class: a full run. Class 1 also: the pull request's own quick run
    (event pull_request: the workflow chose the tests of the changed areas from the PR's files, against staging). A
    quick run started by hand is not taken: the API does not say which site or which changes it was for."""
    kind = run_kind(notes)
    if kind == "full":
        return True
    return kind == "quick" and quick_run_counts(cls, files) and run.get("event") == "pull_request"


def has_rollback(body):
    return bool(re.search(r"(?im)^\W*rollback\W*:", body or ""))


def nightly_files(files):
    return [f for f in files if any(fnmatch.fnmatch(f, p) for p in NIGHTLY_PATHS)]


def review_state(comments, head_sha):
    """(ok, text) for the latest Claude review comment of the PR."""
    # only the review workflow's own comments (review of #330: anyone could post one in that form)
    reviews = [c for c in comments if (c.get("body") or "").startswith(REVIEW_MARKER)
               and (c.get("user") or {}).get("login") == REVIEW_BOT]
    if not reviews:
        return False, "no Claude review comment"
    body = reviews[-1]["body"]
    m = re.search(r"Automatic review of ([0-9a-f]{7,40})", body)
    if not m or not head_sha.startswith(m.group(1)):
        return False, f"the review is of {m.group(1) if m else 'an unknown commit'}, not the head {head_sha[:7]}"
    text = body[len(REVIEW_MARKER):].replace("### Claude review", "", 1).strip()
    # the verdict line, with or without bold (the review of #409 wrote "**No blocking issues**")
    if not text.lstrip("*_ ").startswith("No blocking issues"):
        return False, "the review lists blocking issues: " + text.splitlines()[0][:120]
    return True, f"no blocking issues ({head_sha[:7]})"


def read_known_failures(path=KNOWN_FAILURES):
    if not path.exists():
        return []
    return tomllib.loads(path.read_text()).get("failure", [])


def known_failure_problems(entries, today):
    """Entries that are incomplete, expired, or allowed for longer than MAX_KNOWN_DAYS."""
    problems = []
    for e in entries:
        name = e.get("test", "?")
        missing = [k for k in ("test", "reason", "decided_by", "decided", "expires") if not e.get(k)]
        if missing:
            problems.append(f"{name}: missing {', '.join(missing)}")
            continue
        decided, expires = e["decided"], e["expires"]
        # dates only (a TOML datetime is a date subclass and would break the comparisons; review of #330)
        if not all(isinstance(x, dt.date) and not isinstance(x, dt.datetime) for x in (decided, expires)):
            problems.append(f"{name}: decided and expires must be dates (YYYY-MM-DD)")
        elif decided > today:
            problems.append(f"{name}: decided in the future ({decided})")
        elif expires < today:
            problems.append(f"{name}: expired {expires}")
        elif (expires - decided).days > MAX_KNOWN_DAYS:
            problems.append(f"{name}: allowed for {(expires - decided).days} days (at most {MAX_KNOWN_DAYS})")
    return problems


def failed_tests(annotations):
    """The names of the failed tests of an e2e run, from its annotations ("e2e failed tests" notice, "e2e
    failure" errors)."""
    names = set()
    for a in annotations:
        title, msg = a.get("title") or "", a.get("message") or ""
        if title == "e2e failed tests":
            m = re.match(r"\d+ failed: (.*)", msg, re.S)
            if m:
                names.update(n.strip() for n in re.split(r"[,;]", m.group(1)) if n.strip())
        elif title == "e2e failure":
            names.add(msg.split(":", 1)[0].strip())
    return names


def unlisted(failed, entries):
    allowed = {e.get("test", "").split("::")[-1] for e in entries} | {e.get("test", "") for e in entries}
    return sorted(n for n in failed if n not in allowed and n.split("::")[-1] not in allowed)


# ---- GitHub ----

def gh(path):
    """One GET of the GitHub API."""
    out = subprocess.run(["gh", "api", path], capture_output=True, text=True, check=True).stdout
    return json.loads(out) if out.strip() else None


def gh_all(path, key=None):
    """Every page of a list (review of #330: one page of 100 missed files, comments and runs on large PRs). key: the
    list inside each page's object ("workflow_runs", "jobs"); None for a plain list."""
    out = subprocess.run(["gh", "api", "--paginate", path], capture_output=True, text=True, check=True).stdout
    items, dec, i = [], json.JSONDecoder(), 0
    while i < len(out):
        while i < len(out) and out[i].isspace():
            i += 1
        if i >= len(out):
            break
        page, i = dec.raw_decode(out, i)
        items += (page.get(key) or []) if key else (page or [])
    return items


def raw_file(path, ref):
    """A file's text at a commit."""
    return subprocess.run(["gh", "api", "-H", "Accept: application/vnd.github.raw", f"repos/{REPO}/contents/{path}?ref={ref}"],
                          capture_output=True, text=True, check=True).stdout


_TREES = {}


def tree_of(sha):
    """The commit's tree (one API call per commit, kept for the run)."""
    if sha not in _TREES:
        _TREES[sha] = gh(f"repos/{REPO}/commits/{sha}")["commit"]["tree"]["sha"]
    return _TREES[sha]


def staging_had_head(head, run, start=None):
    """Whether staging ran the head's code for the whole full e2e run (e2e_while_staged), from the last staging deploys:
    of the head itself or of its "merge -s ours" staging commit (the head's tree). start: when the run began, if not
    when it was created (a class 1 quick run started again after staging: latest_start)."""
    staging_runs = gh(f"repos/{REPO}/actions/workflows/deploy-staging.yaml/runs?branch=staging&per_page={STAGING_HISTORY}")["workflow_runs"]
    start = start or run["created_at"]
    return e2e_while_staged(start, run.get("updated_at") or start, staging_runs, tree_of, tree_of(head))


def latest_start(run):
    """When the run's latest attempt began: a run started again (Re-run) keeps created_at and gets a new run_started_at.
    The annotations read are the latest attempt's too."""
    return max(run.get("run_started_at") or "", run["created_at"])


STAGING_HISTORY = 15   # staging deploys read for check 2 (the newest ones)


def runs_for(sha, name):
    runs = gh_all(f"repos/{REPO}/actions/runs?head_sha={sha}&per_page=100", "workflow_runs")
    return sorted([r for r in runs if r["name"] == name], key=lambda r: r["created_at"])


def annotations_of(run_id):
    out = []
    for job in gh_all(f"repos/{REPO}/actions/runs/{run_id}/jobs?per_page=100", "jobs"):
        out += gh_all(f"repos/{REPO}/check-runs/{job['id']}/annotations?per_page=100")
    return out


def full_e2e_run(sha):
    """The latest finished FULL e2e run of this commit and its annotations, or (None, [])."""
    for run in reversed(runs_for(sha, "End-to-end tests")):
        if run["status"] != "completed" or run["conclusion"] == "cancelled":
            continue
        notes = annotations_of(run["id"])
        if any((a.get("title") == "e2e timing" and (a.get("message") or "").startswith("full run")) for a in notes):
            return run, notes
    return None, []


QUICK_RUNS_READ = 6   # the newest finished e2e runs of the head read for a class 1 PR


def class1_e2e_run(sha, files, staged):
    """For a class 1 PR: (run, annotations, kind, state). The newest finished e2e run of the head that check 2 can take
    (e2e_run_accepted) and that ran while staging had the head (staged(run, start)); state is "staged". Without one:
    (None, [], None, "not staged") when a run could be taken but none ran while staged, else (None, [], None, "none")."""
    state = "none"
    done = [r for r in reversed(runs_for(sha, "End-to-end tests")) if r["status"] == "completed" and r["conclusion"] != "cancelled"]
    for run in done[:QUICK_RUNS_READ]:
        notes = annotations_of(run["id"])
        if not e2e_run_accepted(1, files, run, notes):
            continue
        kind = run_kind(notes)
        if staged(run, latest_start(run) if kind == "quick" else None):
            return run, notes, kind, "staged"
        state = "not staged"
    return None, [], None, state


def correction_named(notes):
    """(full run's id, set of pytest arguments) from a correction run's own notice, or (None, set())."""
    for a in notes:
        m = re.match(r"of run (\d+): (.+)", a.get("message") or "", re.S) if a.get("title") == correction.NOTICE else None
        if m:
            return m.group(1), set(m.group(2).split())
    return None, set()


def correction_state(head, run, notes, get, notes_of, text_at, e2e_files, staged_as):
    """(ok, text) for one finished correction run of the head (tools/release/correction.py; Brian Fisher, 2026-12-26):
    it passed, and what it claims holds when worked out again here from GitHub: the run it corrects was a FULL run of a
    commit the head follows, staging had that commit for the whole of it, only test files changed since, it ran every
    failed and every corrected test, and staging had the same site while it ran. get(path): the GitHub API; notes_of(run
    id): annotations; text_at(sha): path -> text; e2e_files(sha): {path: text}; staged_as(run, shas): staging had the
    files of one of these commits while the run ran."""
    of, ran = correction_named(notes)
    if of is None:
        return False, "no correction run"
    if run.get("conclusion") != "success":
        return False, f"correction run {run['id']}: {run.get('conclusion')}"
    full = get(f"repos/{REPO}/actions/runs/{of}")
    full_notes = notes_of(of)
    base = full["head_sha"]
    if full.get("name") != "End-to-end tests" or run_kind(full_notes) != "full":
        return False, f"run {of} was not a full run"
    if not staged_as(full, [base]):
        return False, f"staging did not have {base[:7]} for the whole of the full run {of}"
    compare = get(f"repos/{REPO}/compare/{base}...{head}")
    changed = [f["filename"] for f in compare["files"]] + [f["previous_filename"] for f in compare["files"] if f.get("previous_filename")]
    failed, count = correction.failed_functions(full_notes)
    changed, page_tests = correction.settle(changed, text_at(base), text_at(head))   # one added page (D-724)
    wanted = sorted(set(correction.targets(failed, changed, text_at(base), text_at(head), e2e_files(head))) | set(page_tests))
    why = correction.refusal(failed, count, full, changed, compare["status"], wanted,
                             correction.unplaced(full_notes, e2e_files(base)))
    if why:
        return False, why
    left_out = [t for t in wanted if t not in ran and t.split("::", 1)[0] not in ran]
    if left_out:
        return False, "the correction run left out " + ", ".join(left_out[:4])
    if not staged_as(run, [base, head]):
        return False, "staging did not have the same site during the correction run"
    return True, (f"full e2e run {of} of {base[:7]} ({count} failed); since then only test files changed{' and one page was added to the expected ones' if page_tests else ''}; the failed and "
                  f"corrected tests passed, run {run['id']}")


def correction_e2e(head, files=()):
    """correction_state of the head's newest finished correction run, or (False, text)."""
    def e2e_files(sha):
        # one fetch instead of a request for each of 140 files
        subprocess.run(["git", "fetch", "-q", "--depth=1", "origin", sha], cwd=ROOT, capture_output=True, text=True, check=True)
        data = subprocess.run(["git", "archive", sha, "tests/e2e"], cwd=ROOT, capture_output=True, check=True).stdout
        with tarfile.open(fileobj=io.BytesIO(data)) as tar:
            return {m.name: tar.extractfile(m).read().decode() for m in tar if m.isfile() and fnmatch.fnmatch(m.name, correction.E2E)}

    def text_at(sha):
        return lambda path: safe_gh(lambda: raw_file(path, sha))[0]

    def staged_as(run, shas):
        return any(staging_had_head(sha, run) for sha in shas)

    for run in reversed(runs_for(head, "End-to-end tests")):
        if run["status"] != "completed" or run["conclusion"] == "cancelled" or run.get("event") != "workflow_dispatch":
            continue
        notes = annotations_of(run["id"])
        if correction_named(notes)[0]:
            missing = night_tests_missing(annotations_of(correction_named(notes)[0]), files)
            if missing:
                return False, "the full run left out tests of what this pull request changes: " + ", ".join(missing[:3])
            return correction_state(head, run, notes, gh, annotations_of, text_at, e2e_files, staged_as)
    return False, "no correction run"


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("pr", type=int)
    ap.add_argument("--daily-update-checked", action="store_true",
                    help="dailyUpdate.do on production was read by hand: the daily update is not running (check 8)")
    ap.add_argument("--daily-update-ended", action="store_true",
                    help="dailyUpdate.do on production was read by hand: the run that started TODAY has ended "
                         "(check 6, inside 04:45 to 08:15 Pacific). Not the same as not running: before today's run "
                         "starts, the page shows yesterday's, ended")
    ap.add_argument("--nightly-checked", action="store_true",
                    help="the morning compute.log and morning tests were read for this commit (check 4); also: "
                         "dailyUpdate.do was read by hand and the daily update is not running (check 8)")
    ap.add_argument("--no-review", metavar="REASON", help="no Claude review, and why (check 5)")
    args = ap.parse_args(argv)

    pr = gh(f"repos/{REPO}/pulls/{args.pr}")
    head = pr["head"]["sha"]
    pr_files = gh_all(f"repos/{REPO}/pulls/{args.pr}/files?per_page=100")
    files = [f["filename"] for f in pr_files]
    results = []

    def check(n, name, ok, text):
        results.append(ok)
        print(f"{n} {name:9} {'PASS' if ok else 'FAIL'}  {text}")

    print(f"Release gate, PR #{args.pr} ({pr['title']}), head {head[:7]}, "
          f"{dt.datetime.now(PACIFIC):%Y-%m-%d %H:%M} Pacific")

    comments = gh_all(f"repos/{REPO}/issues/{args.pr}/comments?per_page=100")
    removed = {f["filename"] for f in pr_files if f.get("status") == "removed"}

    def content_of(path):   # None: removed, or GitHub did not answer (the higher class then)
        return None if path in removed else safe_gh(lambda: raw_file(path, head))[0]

    def patch_of(path):   # None: GitHub gives no patch for a file that is too large (the higher class then)
        f = next(f for f in pr_files if f["filename"] == path)
        return f["patch"] if f.get("patch") is not None else ("" if f.get("changes") == 0 else None)

    computed, deciding, class_notes = pr_class(files, content_of, patch_of)
    declared = declared_class(pr.get("body"))
    cls = max(computed, declared or 0)   # the checks of the higher of the two apply
    print(class_line(computed, deciding, class_notes))

    tests = runs_for(head, "Tests")
    check(1, "tests", bool(tests) and tests[-1]["conclusion"] == "success",
          f"Tests {tests[-1]['conclusion'] or tests[-1]['status']}" if tests else "no Tests run for the head")

    quick_ok, kind, run_state = quick_run_counts(cls, files), "full", None
    if quick_ok and not no_site_code(files):
        # class 1: a full run, or the pull request's own quick run, that ran while staging had the head
        run, notes, kind, run_state = class1_e2e_run(head, files, lambda r, start: staging_had_head(head, r, start))
        kind = kind or "full"
    else:
        run, notes = full_e2e_run(head)   # class 2 and 3 (and class 1 that changes the test selection): the full run
    failed = failed_tests(notes) if run else set()
    entries = read_known_failures()
    missing = night_tests_missing(notes, files) if run and kind == "full" else []
    corrected, correction_text = False, ""
    if not no_site_code(files) and not missing and not (run and run["conclusion"] == "success"):
        corrected, correction_text = safe_gh(lambda: correction_e2e(head, files))[0] or (False, "")
    if correction_text and not corrected and correction_text != "no correction run":
        print("  correction run not accepted: " + correction_text)
    if corrected:
        failed = set()   # the failed tests passed in the correction run
        check(2, "staging", True, correction_text)
    elif no_site_code(files):
        check(2, "staging", True, "no site code changed (" + ", ".join(sorted({Path(f).parts[0] for f in files})[:4]) + "): no staging run needed")
    elif missing:
        check(2, "staging", False, "the full run left out tests of what this pull request changes: " + ", ".join(missing[:3])
              + " (start a full run by hand: it runs every test)")
    elif quick_ok and not run:
        check(2, "staging", False, "class 1: no finished e2e run of the head that ran while staging had the head" +
              (" (the runs found ran before it was staged)" if run_state == "not staged" else "") +
              ": stage the head, then start the pull request's End-to-end tests run again (Re-run), or add the full-e2e label")
    elif quick_ok:
        check(2, "staging", run["conclusion"] == "success" or (bool(failed) and not unlisted(failed, entries)),
              f"class 1: {kind} e2e {run['conclusion']} ({len(failed)} failed) while staged, run {run['id']}")
    elif not run:
        check(2, "staging", False, "no finished full e2e run for the head (add the full-e2e label)" +
              (" (class 1, but it changes how the quick run chooses its tests)" if cls == 1 else ""))
    elif not staging_had_head(head, run):
        check(2, "staging", False, "the head was not on staging for its whole full e2e run, or that run is older than the last "
              f"{STAGING_HISTORY} staging deploys (stage it, then run the full e2e again)")
    else:
        # a failed run passes only with named failures that are all listed: a run that failed without naming its
        # tests (a crash, a collection error) never passes (review of #330)
        check(2, "staging", run["conclusion"] == "success" or (bool(failed) and not unlisted(failed, entries)),
              f"full e2e {run['conclusion']} ({len(failed)} failed), run {run['id']}")

    problems = known_failure_problems(entries, dt.date.today())
    rest = unlisted(failed, entries)
    check(3, "known", not problems and not rest,
          "; ".join(problems + [f"not listed: {', '.join(rest)}"] if rest else problems)
          or f"{len(entries)} known failures listed, none expired")

    nightly = nightly_files(files)
    if nightly and nightly_checked_by_comment(comments, head):
        args.nightly_checked = True   # "nightly-checked: <head sha>" in a PR comment
    check(4, "nightly", not nightly or args.nightly_checked,
          "no nightly code changed" if not nightly else
          ("nightly checked (--nightly-checked)" if args.nightly_checked else
           f"nightly code changed ({', '.join(Path(f).name for f in nightly[:4])}): wait for a staging nightly, "
           "then --nightly-checked or a PR comment \"nightly-checked: <sha>\""))

    if args.no_review:
        check(5, "review", True, f"no review: {args.no_review}")
    else:
        ok, text = review_state(comments, head)
        check(5, "review", ok, text)

    window, daily = daily_update_checks(dt.datetime.now(dt.timezone.utc), fetch_daily_update, args.daily_update_ended, args.daily_update_checked)
    check(6, "window", *window)

    check(7, "rollback", has_rollback(pr.get("body")), "Rollback: line found" if has_rollback(pr.get("body"))
          else "no 'Rollback:' line in the PR text")

    check(8, "daily", *daily)

    exempt_words = test_first.exemption_from_comments(comments, head)
    # the standing rule for Dependabot counts only when every commit is Dependabot's own
    author, commits_error = pr_author((pr.get("user") or {}).get("login"),
                                      lambda: gh_all(f"repos/{REPO}/pulls/{args.pr}/commits?per_page=100"))
    red_run, e2e_error, lookup_error = None, None, None
    if test_first.needs_test(files, author) and not exempt_words:
        changed_functions, e2e_error = safe_changed_e2e_functions(pr_files, lambda path: raw_file(path, head))
        changed_functions = unique_e2e_names(changed_functions, [f["filename"] for f in pr_files])

        def find_red_run():
            # "master's code": the tree of any of the newest master commits (master may move on after the PR branched)
            master_trees = {c["commit"]["tree"]["sha"] for c in gh(f"repos/{REPO}/commits?sha=master&per_page=50")}
            staging_runs = gh(f"repos/{REPO}/actions/workflows/deploy-staging.yaml/runs?branch=staging&per_page={STAGING_HISTORY}")["workflow_runs"]
            for e2e in reversed(runs_for(head, "End-to-end tests")):
                if e2e["status"] != "completed" or e2e["conclusion"] != "failure":
                    continue
                if any(e2e_while_staged(e2e["created_at"], e2e.get("updated_at") or e2e["created_at"], staging_runs,
                                        tree_of, t) for t in master_trees) \
                        and red_on_base_staging(failed_tests(annotations_of(e2e["id"])), changed_functions):
                    return e2e
            return None

        if changed_functions:
            red_run, lookup_error = safe_gh(find_red_run)
    check(11, "testfirst", *test_first_state(files, exempt_words, runs_for(head, "Test first"), red_run, e2e_error,
                                              author, lookup_error, commits_error))

    check(12, "class", *class_check(computed, declared))
    agreed = agreed_by_brian(pr.get("body"))
    check(13, "agreed", bool(agreed), f"Agreed by Brian: {agreed[:120]}" if agreed
          else "no 'Agreed by Brian: <date>, <his words>' line in the PR text")
    check(14, "yes", *yes_check(cls, brians_yes(pr.get("body"), comments)))

    definitions = None
    if needs_definitions(files):   # None: not in the repository at the head (yet), or GitHub did not answer
        definitions = safe_gh(lambda: raw_file(DEFINITIONS_FILE, head))[0]
    check(15, "defs", *definitions_check(files, pr.get("body"), definitions))

    ok = all(results)
    print("GATE OPEN" if ok else "GATE CLOSED")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
