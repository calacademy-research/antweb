# AntWeb operations runbook

Step-by-step procedures for running www.antweb.org and staging.antweb.org. How the pieces fit together: [architecture-overview.md](architecture-overview.md). Written 2026-10-18; the backup restore has not yet been tested end to end (planned in the documentation phase).

## Rules that apply to every procedure

- **Staging first, then production.** Write down the rollback before a change goes live.
- **Every command block starts with the ssh line** of the server it runs on. Run one block at a time and compare the output with what the text says to expect.
  - antweb-prod: `ssh root@165.232.137.86` (project folder `/root/antweb`)
  - staging: `ssh root@165.232.136.170` (project folder `/root/antweb-next`; `/root/antweb` is a link to it, so `/root/antweb/...` paths also work there)
- **Never edit, chmod or otherwise change a tracked file on a server.** git sees a local change and the next deploy fails. Code and file modes change only through GitHub. The settings files in `etc/` are not tracked and may be changed on the server.
- **No secrets in commands, chat, docs or the repo.** Database commands read the login from `etc/db.properties` (pattern below); never put a password on a command line. Never `cat` a file in `etc/` that holds a password, key or token (`db`, `api-db`, `mail`, `turnstile`, `taxonworks`).
- **Avoid 05:00 to 08:00 Pacific on production** for restarts and deploys that restart AntWeb: the nightly sets are running, and a restart stops them.
- **Write tests never run against production.**
- **Before a change of a table (ALTER TABLE, an upgrade script): no background job running.** Uploads and data jobs (`jobStatus.do`) must show none Waiting or Running: a change of `specimen` or `taxon` waits for a running upload or data extract, and the site queues behind the waiting change. Start the script with `set session lock_wait_timeout = 5;` so it gives up after 5 seconds instead (then try again later).
- Deleting or power-cycling a droplet is done only by Brian in the DigitalOcean console. Changing DigitalOcean, Cloudflare, AWS or GitHub settings needs Brian's yes.

Database command pattern (production; on staging use `F=/root/antweb-next/etc/db.properties`):

```
# ssh root@165.232.137.86   (antweb-prod)
F=/root/antweb/etc/db.properties; docker exec -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -u "$(sed -n 's/^user=//p' "$F")" ant -e "select count(*) from specimen;"
```

Before deleting or changing rows, copy them to a dated backup table (for example `create table login_backup_20261018 as select * from login where ...;`).

## Deploy

1. Make the change on a branch and open a pull request into `master` (REST API: `gh api repos/calacademy-research/antweb/pulls -f title=... -f head=<branch> -f base=master -f body=...`).
2. Push the same branch to the `staging` branch. The "Deploy Staging" workflow runs `.github/scripts/deploy.sh` on staging. The end-to-end tests run only for pull requests, so the PR must exist.
3. Wait for both checks on the PR: "Tests" (about 3 minutes) and "End-to-end tests" (about 10 minutes, against staging). Failures: open the Actions run in a browser; the job summary lists the failing test and its first error line.
4. If the change is visible (layout, wording, new pages), Brian looks at the listed staging URLs.
5. Merge: `gh api -X PUT repos/calacademy-research/antweb/pulls/<N>/merge`. The "Deploy" workflow runs `deploy.sh` on antweb-prod.
6. Check production:

```
# ssh root@165.232.137.86   (antweb-prod)
cd /root/antweb && git log -1 --oneline && cat etc/git-commit && docker inspect -f 'StartedAt={{.State.StartedAt}}' antweb_antweb_1
```

Expect the merge commit in both lines. `StartedAt` is the deploy time when AntWeb was restarted, or older when only docs, tests or tools changed (no restart). After a restart the site answers 502 or "initializing" for 2 to 4 minutes; then the header shows the version and the short commit.

What `deploy.sh` decides (see the architecture overview for detail): no restart when only `.github/`, `tests/`, `tools/`, `doc/`, `docs/`, `release-notes/` or top-level `*.md` files changed; image rebuild and new containers when `docker/antweb/`, `docker-compose.yml` or `docker-compose.stage.yml` changed (the old container serves during the build; if the build fails the script stops and the old container keeps running); otherwise `ant deploy` and a restart. Caddy restarts when a Caddyfile changed.

A deploy waits for running uploads, up to 30 minutes. Before any step that restarts AntWeb, `deploy.sh` asks the running application on `http://127.0.0.1:8081/util.do?action=isBusy` (anonymous, read-only, plain text). The answer is `idle` or `busy:` with the kinds of work running: a specimen upload, an image upload (also between two files of an unfinished upload, until 10 minutes without a new file), the TaxonWorks nightly upload, the nightly name update, a background job, a data job or the nightly run. While it is busy the deploy asks again every 30 seconds ("AntWeb is busy: ...; waiting before the restart" in the Deploy log). After 30 minutes in all it restarts anyway, with a warning in the GitHub run ("restarting anyway"): then check the upload. No answer (AntWeb down or starting) means no wait. A deploy that does not restart AntWeb never waits. Check by hand: `curl -s http://127.0.0.1:8081/util.do?action=isBusy` on the server. Added 2026-10-27, after a deploy on 10-26 cut a curator image upload short.

## Production smoke run and morning check

Release gate checks 9 and 10 (added 2026-11-07). Both are **read-only**: GET requests only, never a sign-in, no form data. The write tests (the end-to-end suite) never run against production; `tests/unit/test_smoke_read_only.py` fails a pull request that adds a write, a sign-in or the e2e helpers to `tests/smoke/`. Code: `tests/smoke/prod_smoke.py` (standard library only); its own test with a stand-in server: `tests/unit/test_prod_smoke_logic.py`.

**What runs when**

- **Production smoke run** (workflow "Production smoke run", `.github/workflows/prod-smoke.yaml`): starts when a "Deploy" run on `master` succeeds. It waits until the home page answers (up to 7 minutes after a restart; at once when the deploy did not restart AntWeb), then checks, in under a minute or two: the home page ("AntWeb in numbers"), the Madagascar genus list, the Camponotus maculatus species page, specimen CASENT0103190, a Comoros specimen search and the statistics page (each HTTP 200, no Java stack trace, no error page, the expected text); the header shows `vX.Y.Z · <commit>` with the commit in the server's `etc/git-commit` (normally the merge just deployed; a later deploy that ran meanwhile is reported as a notice); and the API `/v3.1/` and `/v3.1/taxa?genus=camponotus&limit=1&up=1` (JSON, one taxon).
- **Morning check** (workflow "Production morning check", `.github/workflows/prod-morning.yaml`): every day at 16:30 UTC, that is 08:30 Pacific in winter (PST) and 09:30 in summer (PDT). It reads `dailyUpdate.do?format=json` and fails when today's daily update (started today, Pacific) failed, has not ended, or did not start at all; the job log and summary list the steps with their state and times. While `dailyUpdate.do` is not deployed yet (HTTP 404) the check is skipped with a warning.
- **Page speed** (workflow "Production page speed", `.github/workflows/prod-speed.yaml`, since 2026-11-17): five times a day outside the daily update (02:17, 06:17, 10:17, 18:17 and 22:17 UTC), it times the pages that do the most work (`SPEED_PAGES` in `tests/smoke/prod_smoke.py`: a species page, its images and specimens, a genus page and its images, the Myrmicinae page, the Madagascar genus list, a specimen page, the home page). Each has a limit of about twice its usual time; a page over its limit gets a second read, and the run is red when even that is over. A read waits at most three times the page's limit (at least 20 s), so even a hanging production gives a report within the workflow's 30 minutes. A read that gets no answer is tried again after 30 s; when both reads find AntWeb restarting (a deploy, the watchdog or reboot_checker: through the tunnel the connection is closed or reset by the server, then the page says "initializing"), the page is reported as skipped, not slow; a refused connection (the tunnel itself gone) is a failure; a run in which more than half the pages were skipped is red, so an outage is never green. A deploy during a run: the first page to meet the restart waits (once per run, up to 5 minutes) until AntWeb answers and is read again (a slow read right after a restart is a skip, the caches still loading); the pages after it are timed as usual, but a page over its limit in such a run is a skip, not a failure (the caches may still be loading), so the run stays green. Before timing, the run waits (up to 5 minutes) until AntWeb answers, so a run that starts during a restart does not time cold pages; each page must also show its marker text, and an error on one read of a page that was quick on the other is kept in the summary as a warning. A time is AntWeb's own: until the page's first bytes arrive through the tunnel (by then the page's database work is done); the whole read, with the page's transfer to the GitHub runner (Tomcat sends pages uncompressed), is shown beside it in the summary and may take up to three times the limit (work done while a page renders comes after its first bytes). The summary of every run lists each page's time, so the runs are the log of page speed. Why: on 2026-11-17 Jack Longino reported species images pages taking 5 to 10 s, which they had done for about a week (PR #368). A red run: open the page in a browser to confirm, then find the slow query (thread dumps with `jcmd 1 Thread.print` in the antweb container and MySQL's processlist while the page loads). A limit that is too tight for a page that is fine: raise it in `SPEED_PAGES` in a PR.

How they reach the site: Cloudflare's Under Attack Mode challenges robots on the public pages, so these workflows open an SSH tunnel to production (the Deploy workflow's key and the pinned host keys in `.github/known_hosts`) and read the pages from Tomcat's local port `127.0.0.1:8081`, as `deploy.sh` does. The API is read through Cloudflare at https://www.antweb.org/v3.1/ (not challenged). A page that comes back as a Cloudflare challenge is reported as skipped ("not reachable through Cloudflare challenge"), never as passed.

**What a failure means.** The run is red and GitHub emails a failure notice (for the smoke run to the person whose merge started the deploy; for the scheduled morning check and page speed to the GitHub account that pushed the last change to the workflow's schedule line: bpescador, Brian Fisher's account, which pushes the code from this project; he must keep Settings > Notifications > Actions set to email failed workflows). Open the run: the job summary has one line per check, `FAIL` with the reason (HTTP status, stack trace, missing text, wrong commit, or for the morning check the failed or unfinished step). A failed smoke run after a deploy: the new code is live and something users see is broken; check the page in a browser and, if it is the new code, roll back (next section). "AntWeb did not answer within 420 seconds": the site did not come up after the restart; see "Restart" and "Logs". A failed morning check: read compute.log through `logMgr.do`; the site is up but some counts or the TaxonWorks upload may be stale until the next nightly run. Skips (yellow warnings) are not failures but say what was not checked.

**Rerun by hand** (also after fixing something): Actions > "Production smoke run" > Run workflow (branch `master`), or Actions > "Production morning check" > Run workflow, optionally with another day (YYYY-MM-DD, Pacific). From a terminal (REST API): `gh api -X POST repos/calacademy-research/antweb/actions/workflows/prod-smoke.yaml/dispatches -f ref=master`, or for the morning check `.../prod-morning.yaml/dispatches -f ref=master -f 'inputs[day]=2026-11-07'`. Page speed: Actions > "Production page speed" > Run workflow, or `gh api -X POST repos/calacademy-research/antweb/actions/workflows/prod-speed.yaml/dispatches -f ref=master`.

## Production review pictures

Part 1 of "Production review after every release" (Brian Fisher, 2026-12-23). After every release a browser opens www.antweb.org as a visitor and takes pictures, so the review team (task tester, consistency auditor, layout critic) can look at what went live. It runs after the change is live and is no part of the Deploy workflow: it cannot delay or break a merge or a deploy. Code: `tools/review/shoot_release.py` (the pictures), `tools/review/publish_release.py` (the branch), `.github/workflows/prod-review-shots.yaml`; tests: `tests/unit/test_review_shots.py`, `test_review_publish.py`, `test_review_shots_read_only.py`.

- **What runs when.** When a "Deploy" run on `master` succeeds, the workflow "Production review pictures" waits until AntWeb answers and the page header shows the release's commit, then takes the **after** pictures: a fixed set (home, genus Mystrium, Mystrium rogeri, specimen CASENT0172015, Madagascar, the six views of the search Mystrium in Madagascar, Compare images of 14 pasted codes, a map of four names, the log-in page, the small place Mayotte, and Specimens, Species list and View images of a search with only unidentified material), the pages the release changed and every other page that uses the changed code (at most 20 beyond the fixed set; the README names what was left out), and the visitor's tasks with a picture after each step (among them: Download as a visitor, More filters opened, a search that leaves red-flagged specimens out, a search for ants that finds another family, Compare images view by view, the Advanced search links, one click on a split dot of a map, the Show and From switches of View images). Desktop (1,440 px) and phone (390 px) width, full page; a page taller than 12,000 px is cut there and `index.tsv` says so. A full run is at most 190 pictures (a test keeps it under 220) and takes 20 to 40 minutes. Every picture waits until the page is loaded and shows its main heading (an `h1`, or the count line of a search); a picture that is nearly all white is taken once more and, if still white, gets the status `blank` in `index.tsv` and the run is red.
- **Before pictures.** For the fixed set and the tasks, the pictures before a release are the after pictures of the release before it (the release's `README.md` names that folder). For the pages a pull request changes, start a before run when the gate opens, before the merge; it takes the changed pages only and is filed with the release once it is merged:
  `gh api -X POST repos/calacademy-research/antweb/actions/workflows/prod-review-shots.yaml/dispatches -f ref=master -f 'inputs[label]=before' -f 'inputs[scope]=changed' -f 'inputs[sha]=<head commit of the pull request>'`
  A before run that started after the server took the release says "NOT BEFORE PICTURES" in the README, and one that the deploy overtook says so too.
- **Read-only.** The pages are read through the SSH tunnel of the production smoke run (no Cloudflare), without login. The script stops every request that is not a GET before it is sent, and refuses steps and addresses that sign in, send Feedback, upload or belong to curators. The log-in page is only looked at (`/login.do`, alone or with `why=` and `target=`, where a visitor's Download lands); no step can name one of its fields. A redirect of the site is answered by the script, never followed by the browser, which would leave the tunnel for the public address (Cloudflare's check: the blank pictures after Enter in the header box, 2026-12-23). `tests/unit/test_review_shots_read_only.py` fails a pull request that weakens this.
- **Where the pictures are.** On the branch `release-shots`, one folder a release, `<UTC date>-<short commit>/before/` and `.../after/`, the newest 10 releases (the branch has one commit, so removed pictures leave the repository). Fetch them with `git fetch origin release-shots` and read the folder, for example `git show origin/release-shots:README.md` for the list of releases, then `git checkout origin/release-shots -- <folder>` or `git archive origin/release-shots <folder> | tar -x -C /tmp`. Each release has a `README.md` (what was taken, the changed files, counts, failures), and each label an `index.tsv` (one line a picture: key, width, label, address, HTTP status, JavaScript errors, file, the step that produced it, notes) and a `meta.json`.
- **One more page or click.** A reviewer who needs another view asks for it and the workflow runs again; the pictures land in `<folder>/after/more-<run>/` and replace nothing:
  `gh api -X POST repos/calacademy-research/antweb/actions/workflows/prod-review-shots.yaml/dispatches -f ref=master -f 'inputs[label]=after' -f 'inputs[sha]=<release commit>' -f 'inputs[extra]=["/about.do", [{"do":"goto","path":"/filters.do"},{"do":"click","sel":"#af_submit","name":"search"}]]'`
  `extra` is a JSON list: an address, or a list of steps (`goto`, `fill`, `type`, `click`, `press`, `select`, `hover`, `scroll_to`, `drag`, `wait_for`, `list_options`, `wait_map`, `click_dot` for one click on a split dot of the map, `map_view` with `lat`, `lon`, `zoom`); a step's `"see"` says what its picture should show (column `what_to_see`). `inputs[only]=home,task_box_code` repeats pages or tasks by key (the keys are in `tools/review/shoot_release.py`, `PAGES` and `TASKS`). `python3 tools/review/shoot_release.py --base https://www.antweb.org --label after --plan` prints what a run would take, without a browser.
- **A red run.** A page did not load or a step failed (the picture shows the page as it was, and `index.tsv` says "STEP FAILED"): either the site has the fault, or a task's selector no longer fits the page and the task in `TASKS` needs the new one. The pictures are published either way.
- **Trying a branch.** The workflow starts by itself only from `master`. A branch's version runs through "Eyetest screenshots", which is on master: `gh api -X POST repos/calacademy-research/antweb/actions/workflows/eyetest.yaml/dispatches -f ref=<branch> -f 'inputs[target]=production' -f 'inputs[label]=after'`. If the pages come without styles, try `-f 'inputs[route]=caddy'` (the tunnel to the server's port 443 instead of Tomcat's local port).

## Rollback

**Code (the normal rollback).** Revert the merge on a branch and send it through the same flow:

```
git checkout -b revert/pr-<N> origin/master
git revert -m 1 <merge commit>
git push origin revert/pr-<N>
```

Open a PR, push it to `staging`, merge. In an emergency (production broken, staging tests cannot help) Brian may decide to merge the revert without waiting for the end-to-end tests. Never roll back by checking out an older commit on the server: the next deploy expects the checkout to follow `master`.

**Settings switch.** Put the file in `etc/` back as it was (see "Switches"); the application picks it up within a minute (scheduler: at the end of the next nightly run).

**Database change.** Restore from the dated backup table made before the change (each change's PR or to-do note gives the exact statement). For a whole-database problem see "Restore".

## Restart

A restart stops any running upload (it is rolled back and has to be repeated) and any running nightly set. First check that no upload is running: open `https://www.antweb.org/serverStatus.do` as an admin.

```
# ssh root@165.232.137.86   (antweb-prod)
docker restart antweb_antweb_1 && sleep 180 && /root/antweb/bin/reboot_checker.sh --dry-run
```

Expect `Answer: false (no restart)` once the application is up (if it says `empty`, wait another minute and run only the last command again). Caches load for 2 to 4 minutes after the start; pages answer 502 or "initializing" meanwhile.

Other containers: `docker restart antweb_caddy_1` (a few seconds, no cache load), `docker restart antweb_api_1`. Restart MySQL (`antweb_mysql_1`) only when needed and only with AntWeb stopped or idle; AntWeb then needs its own restart.

An admin can also ask for a restart from the Curate page ("Restart server now", `utilData.do?action=setIsRestart`): `reboot_checker.sh` restarts the container within 5 minutes, but not while an upload is running.

## Logs

Production paths; on staging replace `/root/antweb` with `/root/antweb-next` (or use the `/root/antweb` link).

| Log | Where on the host | Also readable |
|---|---|---|
| Nightly run (`compute.log`), admin actions (`admin.log`), TaxonWorks nightly (`taxonworksNightly.log`), 21:00 job (`adminTask.log`), `taxonSetBackup.log` and other application logs | `/root/antweb/logs/web/` (kept across rebuilds; rotated as below) | `https://www.antweb.org/logMgr.do` (admin), e.g. `logMgr.do?action=get&fileName=compute&ext=log` |
| Tomcat console (`catalina.out`: start-up, errors, `startup.sh` warnings) | `docker logs antweb_antweb_1` (last 50 MB) | `logMgr.do?action=tomcatLog` |
| Tomcat files: `catalina.*.log`, `localhost_access_log.*.txt` (180 days), `antweb.log`, `antwebInfo.log`, `detail/` (search, upload, event logs) | `/root/antweb/logs/` | `logMgr.do?action=antwebLog`, `antwebInfoLog` |
| Data logs: `emails.log` (every mail sent or not sent), `messages.txt` (one short line per message page), `longRequest.log` (requests over 10 seconds), `serverBusy.html`, `cCheck.log` (CPU over 90%), `logrotate.log` | `/root/antweb/logbak/` (container `/usr/local/antweb/log`; rotated as below) | `messages.txt`, `longRequest.log`, `cCheck.log` and `serverBusy.html` through logMgr.do; `emails.log` only on the host |
| Upload reports (public, linked from group and upload pages) | `/mnt/antweb/web/log/{upload,specimen,worldants,detail}/` | `https://www.antweb.org/web/log/upload/...` |
| Data extracts made on `dataExtract.do` (not logs: one folder per extract, removed after 30 days, at most 5 GB) | `/root/antweb/logs/extracts/` (container `/usr/local/tomcat/logs/extracts`, outside the web application) | the Data extract page (admin): download, Delete |
| Caddy access log (JSON) | `/root/antweb/docker/caddy/logs/access.log` | |
| Restart checker | `/root/antweb/logs/detail/rebootCheck.log` (only restarts and warnings) | |
| Watchdog | `/var/log/antweb-watchdog.log`; thread dumps in `/root/antweb-watchdog-dumps/` | |
| Daily database dump | `/root/antweb/db-daily-dump.log`; failures also in `/mnt/backup/db/daily/error.log` | |
| Weekly reboot | `journalctl -t weekly-reboot` | |
| API, MySQL, Caddy console | `docker logs antweb_api_1` (likewise `antweb_mysql_1`, `antweb_caddy_1`) | |

```
# ssh root@165.232.137.86   (antweb-prod)
tail -30 /root/antweb/logs/web/compute.log; tail -10 /root/antweb/logs/web/taxonworksNightly.log
```

### Log sizes and rotation

- **Rotation.** `docker/antweb/logrotate.conf` (in the image as `/etc/antweb-logrotate.conf`) runs every day at 03:40 as the user tomcat (`docker/antweb/crontab.txt`). It covers the top-level `*.log` and `*.txt` of `logs/web/` and `logbak/`: a file over 10 MB is rotated once a week, a file over 100 MB at the next daily run. Old copies are compressed at once (`compute.log-20261025-03.gz`, date and hour); 26 are kept per log, older ones are deleted. The report folders (`upload`, `specimen`, `worldants`, `detail`) are never touched. Each run is logged in `logbak/logrotate.log`; its state (when each file was last rotated) is `logbak/.logrotate.state`.
- **A new file waits a week.** logrotate records a file it has not seen before with the date of that run and rotates it by the weekly rule only a week later ("log does not need rotating (log has already been rotated)" in `logrotate.log`). That is why `messages.txt` was not rotated when rotation started on 2026-10-19: 11 GB on staging, 1.8 GB on production by 10-22. Since 2026-10-22 the 100 MB `maxsize` rotates a big file the next day regardless.
- **Size limits in the code.** No log entry is longer than 20,000 characters (`LogMgr.MAX_ENTRY`, cut with "... [cut, N characters]"); upload reports in the report folders are written in full. A message page writes one short line to `messages.txt`: the date, the first 300 characters of the message as plain text, its full length if cut, and the page address without the form token or password values (`MessagePageLog`). The same message is written at most 3 times a day, then "count so far" lines at 100, 1,000, 10,000 ... showings (kept even if AntWeb restarts), and the next day one "summary: shown N times" line gives the day's count (the "You must log in" page shown to bots was millions of lines on production). `longRequest.log` lines hold the time, the address (at most 500 characters) and the start of the user agent. The log viewer (logMgr.do) shows at most 2,000 characters of a line and 5 MB in all.
- **Warning.** After each nightly run (`compute.log`: "Log size check: ok") AntWeb checks for a log file over 1 GB in `logbak/`, `logs/web/` or `logs/`, and the disk over 85%. If so, it emails antweb@antweb.org (forwarded to Brian) every day until fixed, and adds an admin alert (Admin Alert Manager) at most once a week.

### A log grows too big

```
# ssh root@165.232.137.86   (antweb-prod)
ls -laS /root/antweb/logbak | head -15; ls -laS /root/antweb/logs/web | head -15; df -h /
tail -20 /root/antweb/logbak/logrotate.log
```

Expect files well under 100 MB except on the day before a rotation. To rotate now instead of waiting for 03:40 (the same command the crontab runs; it rotates only files due under the rules above and compresses them, which can take a few minutes for a multi-GB file):

```
# ssh root@165.232.137.86   (antweb-prod)
docker exec antweb_antweb_1 setpriv --reuid=tomcat --regid=antweb --init-groups /usr/sbin/logrotate --state /usr/local/antweb/log/.logrotate.state --log /usr/local/antweb/log/logrotate.log /etc/antweb-logrotate.conf; ls -la /root/antweb/logbak
```

Then find what writes so much: `tail -c 2000 <file>` shows the last lines. A single writer filling a log is a bug to fix in the code (as for `messages.txt` on 2026-10-22), not only a file to delete.

**Old leftovers, safe to delete (Brian).** These are not rotated (their names do not end in `.log` or `.txt`) or are no longer written: `longRequest.log.0` (730 MB, last written 2023-12-03), `cCheck.log.0` (219 MB, 2023-12-03) and `cCheck.log` (211 MB, last written 2024-06-21) in `logbak/` on production. Check the dates first, then delete:

```
# ssh root@165.232.137.86   (antweb-prod)
ls -la /root/antweb/logbak/*.log.0 /root/antweb/logbak/cCheck.log
rm /root/antweb/logbak/longRequest.log.0 /root/antweb/logbak/cCheck.log.0 /root/antweb/logbak/cCheck.log
```

Expect the three files listed with those sizes and 2023 or 2024 dates; `rm` prints nothing. (If `cCheck.log` shows a 2026 date, it is being written again: leave it, rotation handles it.) On staging, the same `ls -la /root/antweb-next/logbak/*.log.0` shows whether it has such files.

## Common checks

```
# ssh root@165.232.137.86   (antweb-prod)
docker ps
docker logs antweb_antweb_1 --since 1h 2>&1 | tail -50
df -h / ; free -h ; docker stats --no-stream antweb_antweb_1
/root/antweb/bin/reboot_checker.sh --dry-run
```

Expect four containers `Up` (the API also `(healthy)`), no repeated exceptions in the log, the root disk under 85%, and `Answer: false`.

## Removing names from species lists by hand

Brian Fisher, 2026-11-03 (transparency): a name removed from a country's, adm1's, region's, subregion's or project's
list keeps a record in `list_removal_log` (docs/data-model.md). Curators remove names with the Species List Tool (it
writes the record and the reason itself); the nightly clean-up and the orphan tool write theirs. A one-off data script
that deletes list rows writes the record first, with the same condition as its delete, then deletes, in one session.
Back up the rows to a dated table first, as for any data change.

```
# ssh root@165.232.136.170   (staging; production the same with /root/antweb/etc/db.properties)
F=/root/antweb-next/etc/db.properties; docker exec -i -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -u "$(sed -n 's/^user=//p' "$F")" ant <<'SQL'
insert into list_removal_log (list_type, list_key, taxon_name, source, removed_by_job, reason, removed_at)
  select 'geolocale', l.geolocale_id, l.taxon_name, l.source, 'script 2026-11-03 <name>', '<why, one line>', now()
  from geolocale_taxon l where <condition>;
delete l from geolocale_taxon l where <the same condition>;
SQL
```

Projects: `'project', l.project_name ... from proj_taxon l`. Expect no output; check with
`select removed_by_job, count(*) from list_removal_log group by 1;`. The names then show in the list's view All
specimen names, when specimens of them were collected there, marked "removed from the list by <script> (<date>): <why>".

## Backups

| What | When | Where | Kept |
|---|---|---|---|
| Database dump (`ant`, with routines), `bin/db-daily-dump.sh` from host cron | 01:00 daily | `/mnt/backup/db/daily/YYYY-MM-DD.sql.gz` (about 120 MB); the newest also as `/mnt/backup/db/ant-currentDump.sql.gz` | files older than 7 days are deleted (in practice 8 to 9 daily files are present; 9 on 2026-10-18) |
| Monthly dump, made by `bin/db-daily-dump.sh` (host cron) when the newest monthly dump is over 27 days old; status line `logs/web/db-monthly-status.txt`, checked hourly by MountCheck (since 2026-12-18: the container's `bin/db-monthly-dump.sh` failed from November 2026, unseen, because over the network the MySQL user may not read the function initCap; the last one it made is of 2026-10-01) | 01:00 | `/mnt/backup/db/monthly/YYYY-MM-DD.sql.gz` | 365 days |
| Taxon sets (geolocale, project, museum, bioregion) | Thursdays 03:50 | `/mnt/antweb/web/bak/taxonSets/` | not pruned |
| DigitalOcean droplet backups | daily (antweb-prod, antcat-prod); weekly (staging, antcat-export) | DigitalOcean | 7 days (daily); 28 days (weekly) |

Images, uploaded files and curator files are in DigitalOcean Spaces (`/mnt/antweb`), not on the droplet.

Check that last night's dump exists:

```
# ssh root@165.232.137.86   (antweb-prod)
ls -lh /mnt/backup/db/daily/ | tail -3; tail -3 /root/antweb/db-daily-dump.log
```

Expect today's file, about 120 MB. If `/mnt/backup` is not mounted, the script finds no folder and silently does nothing: check `findmnt /mnt/backup`.

### Restore a dump to staging

This replaces staging's database with a production dump, for a restore test or to refresh staging. It never touches production. The weekly automatic refresh ("Staging refresh", below) does the same with the newest dump; use these steps for one particular date. A restore to production is Brian's decision and is not covered here.

Notes before starting:
- The dump holds personal data (logins, email addresses, password hashes). Keep copies in root-only folders and delete them at the end.
- Pick a time away from 05:00 to 08:00 (nightly), 13:17 (daily end-to-end run) and any staging deploy. Tell anyone using staging.
- The dump was made with `--databases ant`, so it loads into the database `ant` and replaces every table it contains. Tables that exist only on staging stay.
- Accounts that exist only on staging (for example the end-to-end test login) are replaced by production's `login` table. Check step 7.

**Step 1. Make a folder for the dump on staging.**

```
# ssh root@165.232.136.170   (staging)
install -d -m 700 /root/restore && df -h / && ls -la /root/restore
```

Expect an empty folder and at least 10 GB free on `/` (an estimate, not measured).

**Step 2. Copy the chosen dump from production to staging, through your Mac.** Run these two lines on the Mac (not on a server); replace the date.

```
# On your Mac (Terminal), not on a server
scp root@165.232.137.86:/mnt/backup/db/daily/2026-10-18.sql.gz ~/Downloads/ && scp ~/Downloads/2026-10-18.sql.gz root@165.232.136.170:/root/restore/ && rm ~/Downloads/2026-10-18.sql.gz
```

Expect two progress lines of about 120 MB each.

**Step 3. Check the file is complete.**

```
# ssh root@165.232.136.170   (staging)
chmod 600 /root/restore/*.sql.gz && gzip -t /root/restore/2026-10-18.sql.gz && echo OK && gunzip -c /root/restore/2026-10-18.sql.gz | tail -1
```

Expect `OK` and a last line `-- Dump completed on ...`. If either is missing, the file is damaged: pick another day.

**Step 4. Save staging's current database (this is the rollback).**

```
# ssh root@165.232.136.170   (staging)
F=/root/antweb-next/etc/db.properties; docker exec -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysqldump -u "$(sed -n 's/^user=//p' "$F")" --routines --single-transaction --no-tablespaces --default-character-set=utf8mb4 --databases ant | gzip -c > /root/restore/staging-before-restore-$(date +%Y%m%d-%H%M).sql.gz && ls -lh /root/restore
```

Expect a new `staging-before-restore-*.sql.gz` of roughly the same size as the production dump. Do not go on if it is tiny or missing.

**Step 5. Stop AntWeb on staging** (the database stays up), so nothing writes during the load.

```
# ssh root@165.232.136.170   (staging)
docker stop antweb_antweb_1 && docker ps --format '{{.Names}} {{.Status}}'
```

Expect `antweb_antweb_1` missing from the list and the other three `Up`.

**Step 6. Load the dump.** This can take a long time (time not yet measured); leave the window open.

```
# ssh root@165.232.136.170   (staging)
F=/root/antweb-next/etc/db.properties; time (gunzip -c /root/restore/2026-10-18.sql.gz | docker exec -i -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql --default-character-set=utf8mb4 -u "$(sed -n 's/^user=//p' "$F")" ant) && echo LOADED
```

Expect no error lines, then the time taken and `LOADED`. On an error, note the line and go to "Undo" below.

**Step 7. Check the data, then start AntWeb.**

```
# ssh root@165.232.136.170   (staging)
F=/root/antweb-next/etc/db.properties; docker exec -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -u "$(sed -n 's/^user=//p' "$F")" ant -e "select count(*) as specimens from specimen; select max(created) as last_upload from upload; select count(*) as logins from login;"
```

Expect production's numbers and a last upload on or just before the dump date. Then:

```
# ssh root@165.232.136.170   (staging)
docker start antweb_antweb_1 && sleep 240 && /root/antweb-next/bin/reboot_checker.sh --dry-run
```

Expect `Answer: false`. Open https://staging.antweb.org/ and a species page; log in. Run the end-to-end tests on staging (Actions, "End-to-end tests", Run workflow); if the test login no longer exists, Claude recreates it before the run.

**Step 8. Clean up** (after the checks pass):

```
# ssh root@165.232.136.170   (staging)
rm /root/restore/2026-10-18.sql.gz && ls -lh /root/restore
```

Keep `staging-before-restore-*` for a week, then delete it the same way.

**Undo** (staging back to how it was before step 6): stop AntWeb as in step 5, load `staging-before-restore-*.sql.gz` exactly as in step 6, start AntWeb as in step 7.

### Staging refresh

Once a week staging's database is replaced by production's newest nightly dump. This keeps staging's data current and proves every week that production's backups load. The manual procedure above stays for loading one particular date.

How it works (`tools/staging/refresh-from-prod.sh`, runs on staging only):
- It refuses to run unless the host is `staging`, `/etc/antweb-role` says `staging`, the project is `/root/antweb-next`, AntWeb was started from there and the server does not have production's address. It also refuses between 04:45 and 08:15 Pacific (nightly run) and while another refresh runs.
- It reads production's newest daily dump from the Spaces bucket `antweb-dbarchive` (`db/daily/`) with rclone, read only. Nothing is ever written to production or to the bucket. A dump older than 3 days stops the refresh with an error: that means production's nightly backup is failing.
- It checks free disk first (3 times the dump size plus 1 GB) and the dump itself (complete gzip, only the database `ant`, ends with "Dump completed").
- Before loading it saves the test logins (`zztest_uploader`, `zztest_noupload`, `zztest_admin`, the test group, and any login named in `/root/staging-refresh/keep-logins.txt`) with their password hashes, and makes one safety dump of staging's database.
- It stops AntWeb, loads the dump, scrubs personal data (`tools/staging/scrub.sql`: every email becomes `login<id>@example.invalid`, every password a random hash nobody knows, sessions and reset links ended), puts the test logins back with the same password hashes (so the GitHub secrets keep working), adds `zztest_uploader` (which has a new login number after each refresh) to the "Upload as" list of the administrator login(s) named in `/root/staging-refresh/upload-as.txt` (lines `adminLogin=NAME`; without the file: the login `antweb`; a file with only comments or blank lines switches it off; any other line is an error) if it is not there yet, starts AntWeb and waits until it answers on 127.0.0.1:8081. A failure of the "Upload as" step is only a WARNING (add it by hand on the login's page).
- If any step after stopping AntWeb fails, it loads the safety dump again and starts AntWeb: staging is as before.
- On success it deletes the downloaded dump and the safety dump (`--keep-safety` keeps the safety dump until the next refresh).
- Columns staging had that production has not (a migration tried on staging only) are listed as a WARNING; re-apply that `db/upgrade` file if the branch on staging still needs it.
- Log: `journalctl -t staging-refresh` and `/root/staging-refresh/refresh.log`. Exit codes: 0 done, 1 failed (staging put back), 2 refused (not staging, nightly window, or `--no-scrub` with `mail.properties`), 3 another refresh running, 4 production's dump too old, 5 not enough disk, 6 too late (`--not-after`).
- Settings (`etc/`): the refresh changes only the database and never writes to `etc/`. It logs the names of staging's `etc/*.properties` files (never their content), warns when `etc/name-update.properties` is missing (staging runs the name update with `mode=report`), copies the files to `/root/staging-refresh/etc-saved/` before it starts and, at the end of every run, puts back any that went missing (an edited one is left as it is and logged), then deletes the copy. Added 2026-11-04: after the refresh of 2026-11-02 staging had no `etc/name-update.properties`; nothing in the refresh, the cleanup or the deploy deletes `etc/` files, and the cause was not found.
- Mail: staging should have no `etc/mail.properties` (then nothing is sent). With scrubbing no real address is left in any case. `--no-scrub` is refused while `mail.properties` exists.

**Decisions (Brian):** scrubbing is on by default (recommended: staging needs no real emails or password hashes; the end-to-end tests use only the test logins). Schedule: Sundays 02:30 Pacific, after production's 01:00 dump and before the 04:00 weekly reboot; the cron line passes `--not-after 03:15`, so a late run stops before AntWeb is touched. How long the load takes is not yet measured: the first run's log shows it ("Loaded in ...").

#### One-time setup and first refresh

Each step on staging:

```
ssh root@165.232.136.170
```

**Step 1. Mark the server as staging and check the clock.**

```
echo staging > /etc/antweb-role && cat /etc/antweb-role && hostname && timedatectl show -p Timezone --value && ls -l /root/antweb-next/tools/staging/
```

Expect `staging`, `staging`, `America/Los_Angeles`, and `refresh-from-prod.sh` and `cleanup-disk.sh` with `x` in their modes (`-rwxr-xr-x`). If the time zone is different, stop and tell Claude (the cron time assumes Pacific).

**Step 2. Check rclone.**

```
rclone version | head -1; rclone listremotes
```

Expect a version line (if "command not found": `apt-get install -y rclone`) and a list of remotes, possibly empty. If `dbarchive-ro:` is already listed, skip step 3.

**Step 3. Give staging read-only access to production's dumps.** In the DigitalOcean console: Spaces Object Storage, Access Keys, Create Access Key, "Limited access", bucket `antweb-dbarchive`, permission Read; name it `staging-refresh-readonly`. The secret is shown once. Then on staging type the key id and secret at the prompts (the secret is not shown):

```
read -rp 'Spaces access key id: ' K; read -rsp 'Spaces secret key: ' S; echo; rclone config create dbarchive-ro s3 provider=DigitalOcean endpoint=sfo3.digitaloceanspaces.com access_key_id="$K" secret_access_key="$S" acl=private --non-interactive >/dev/null; unset K S; chmod 600 /root/.config/rclone/rclone.conf; rclone lsf dbarchive-ro:antweb-dbarchive/db/daily | tail -3
```

Expect the three newest dump names, for example `2026-10-25.sql.gz`. "AccessDenied": the key is not for that bucket.

**Step 4. Disk report (deletes nothing).**

```
/root/antweb-next/tools/staging/cleanup-disk.sh
```

Expect the disk use, the largest folders, Docker's use, and the safe list with sizes; at the end "Report only: nothing was deleted". Read what it would delete (build cache, dangling images, old dump copies in `/root`, old restore files, `/root/antweb-old-2026-10-13` if no container uses it, rotated logs over 30 days, old watchdog dumps, journal above 100 MB, apt cache). The section "Not on the safe list" is for Brian to decide, by hand.

**Step 5. Free the safe list.**

```
/root/antweb-next/tools/staging/cleanup-disk.sh --apply
```

Expect "deleted ..." lines, then the report again with a lower `Use%`. Docker volumes (the database) and `etc/` are never touched; in `/mnt/antweb` (a plain folder on staging) only image backups older than 14 days (`images/backup`) and upload backups older than 30 days (`web/bak`), and only while `/mnt/antweb` is not a mounted bucket.

**Weekly cleanup (since 2026-10-24).** Staging's disk filled twice in a week (an 11 GB log on 10-22; on 10-24 image and upload backups, build cache and the count check's temporary tables). Install once, on staging only:

```
# ssh root@165.232.136.170   (staging)
install -m 644 /root/antweb-next/tools/staging/staging-cleanup.cron /etc/cron.d/staging-cleanup && cat /etc/cron.d/staging-cleanup | tail -1
```

Expect the cron line (Sundays 02:00). Log: `journalctl -t staging-cleanup`. Remove: `rm /etc/cron.d/staging-cleanup`.

**Step 6. Dry run of the refresh (changes nothing).**

```
/root/antweb-next/tools/staging/refresh-from-prod.sh --dry-run
```

Expect: "Mail: no ... mail.properties", "Dump: newest in ... is YYYY-MM-DD.sql.gz (about 120 MB)", "Dump age: 0 day(s)", "Disk: need about ... MB free; free: ...", the test logins on staging, "Logins used on staging in the last 14 days (not zztest): ...", and "Dry run: nothing was changed." A "Refused" or "ERROR" line says what to fix.

**Step 7. Keep the end-to-end curator login.** The tests also log in with `ANTWEB_TEST_USER` (a curator login, not one of the zztest logins). Its name is among "Logins used on staging in the last 14 days" in step 6. Put it in the keep list (replace `NAME`):

```
install -d -m 700 /root/staging-refresh && echo 'NAME' > /root/staging-refresh/keep-logins.txt && cat /root/staging-refresh/keep-logins.txt
```

Expect the name. That login keeps its staging password (and email, rights, projects) after each refresh; every other login is scrubbed.

**Step 8. First refresh, by hand.** Not between 04:45 and 08:15, not near 13:17 (daily end-to-end run). It runs as a background service, so a dropped ssh connection does not stop it; `--keep-safety` keeps the safety dump for a rollback after checking.

```
systemd-run --unit=staging-refresh-manual --collect /root/antweb-next/tools/staging/refresh-from-prod.sh --keep-safety && journalctl -t staging-refresh -f
```

Expect the steps one by one: download, "Dump checked", "Saved 4 login(s)", "Safety dump done", "Stopping AntWeb", "Loaded in ...", "Scrubbed", four "restored" lines, "Starting AntWeb", "AntWeb answers", "Refresh OK". Then press Ctrl-C (this only stops watching). "Refresh FAILED" means staging was put back; send Claude the lines above it.

**Step 9. Check.** Open https://staging.antweb.org/ and a species page. Then Claude starts the end-to-end tests on staging (they log in with the test logins). If they pass, the safety dump can stay; the next refresh replaces it.

**Step 10. Install the weekly run.**

```
install -m 644 /root/antweb-next/tools/staging/staging-refresh.cron /etc/cron.d/staging-refresh && cat /etc/cron.d/staging-refresh | grep -v '^#'
```

Expect the `SHELL`, `PATH`, `MAILTO` lines and `30 2 * * 0 root /root/antweb-next/tools/staging/refresh-from-prod.sh --not-after 03:15 ...`.

#### Weekly check (Sunday, after 03:30)

```
journalctl -t staging-refresh --since "6 hours ago" --no-pager | tail -5
```

Expect "Refresh OK: staging has production's data of <today>.sql.gz". "production's newest daily dump is N days old" means production's backup is failing: check it (Backups, above).

#### Rollback

Back to staging's database from before the last refresh (only while the safety dump exists: after a failed refresh, after a `--keep-safety` run, or when AntWeb did not answer after the refresh):

```
/root/antweb-next/tools/staging/refresh-from-prod.sh --rollback
```

Expect "Rollback done". Without a safety dump, the fallbacks are the next weekly refresh (staging's data is a copy of production anyway) or DigitalOcean's weekly droplet backup (Brian, in the console). If the test logins ever stop working, `python3 /root/antweb-next/tools/staging/create-test-accounts.py --reset-passwords` makes new passwords for the GitHub secrets.

#### Stop the weekly refresh

```
rm /etc/cron.d/staging-refresh && ls /etc/cron.d/
```

Expect `staging-refresh` no longer listed. To start it again, step 10.

## Drop the old unused tables (2026-10-23)

Brian's yes of 2026-10-22: drop the 14 old tables and 1 view that nothing reads (`docs/data-model.md` section 13, "Dropped already"), each backed up first, and widen `upload.group_name` from varchar(64) to varchar(100) (the width of `ant_group.name`). The SQL is `db/upgrade/8.115/2026-10-23-drop-old-tables-widen-group-name.sql` (pull request #249). The objects: tables `afro_types_tmp`, `artist_copy`, `description`, `favorite_images`, `groups_project`, `homepage`, `image_backup`, `image_count`, `image_count_materialized`, `junkspec`, `proj_taxonT` (capital T), `similar_species`, `synonymy`, `temp_image_artist`; view `darwin_core_2_test`.

**Order.** Staging, then production, on the same day (the weekly staging refresh copies production's database to staging, so a staging-only drop would come back). On production: archive (a), run the file (b) and check (c) first, then Claude merges the pull request (it deploys by itself), then the structure check (c2). Uploads are safe in either order: the new code cuts a group name to the column's real width (read on every upload: 64 before (b), 100 after), and the old code works with the wider column. Running (b) first keeps the time in which the repository and production differ short: between (b) and the deploy, and in the other order until (b) runs, the count check page (`countCheck.do`, "Database structure") lists the 15 objects as removed and `upload.group_name` as retyped; nothing else shows it. Do it after 08:15 Pacific (not during the nightly run) and not while an upload is running: the ALTER holds the `upload` table for a moment.

Commands (b) and staging's (c2) fetch the pull request's files from GitHub into git's FETCH_HEAD (`git fetch ... pull/249/head`). This changes no file in the checkout, and it works before and after the merge. (b) copies the SQL file to `/root/drop-old-tables-20261023.sql` and runs it only if its SHA-256 is the one reviewed (pinned in the command).

### Old tables: staging

**a1. Look before changing anything** (read-only).

```
# ssh root@165.232.136.170   (staging)
F=/root/antweb-next/etc/db.properties; docker exec -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -u "$(sed -n 's/^user=//p' "$F")" ant -e "select table_name, table_type, table_rows, round((data_length + index_length) / 1048576, 1) as mb from information_schema.tables where table_schema = database() and table_name in ('afro_types_tmp','artist_copy','description','favorite_images','groups_project','homepage','image_backup','image_count','image_count_materialized','junkspec','proj_taxonT','similar_species','synonymy','temp_image_artist','darwin_core_2_test') order by table_name; select table_type, count(*) as n from information_schema.tables where table_schema = database() group by table_type; select column_type, is_nullable, character_set_name, collation_name, column_default, column_comment from information_schema.columns where table_schema = database() and table_name = 'upload' and column_name = 'group_name'; select max(char_length(group_name)) as longest_group_name from upload; select table_name as other_view_using_them from information_schema.views where table_schema = database() and table_name <> 'darwin_core_2_test' and view_definition regexp concat(char(96 using utf8mb4), 'ant', char(96 using utf8mb4), '[.]', char(96 using utf8mb4), '(afro_types_tmp|artist_copy|description|favorite_images|groups_project|homepage|image_backup|image_count|image_count_materialized|junkspec|proj_taxonT|similar_species|synonymy|temp_image_artist)', char(96 using utf8mb4)); select table_name, referenced_table_name from information_schema.key_column_usage where table_schema = database() and referenced_table_name in ('afro_types_tmp','artist_copy','description','favorite_images','groups_project','homepage','image_backup','image_count','image_count_materialized','junkspec','proj_taxonT','similar_species','synonymy','temp_image_artist'); select trigger_name, event_object_table from information_schema.triggers where trigger_schema = database() and event_object_table in ('afro_types_tmp','artist_copy','description','favorite_images','groups_project','homepage','image_backup','image_count','image_count_materialized','junkspec','proj_taxonT','similar_species','synonymy','temp_image_artist'); select definer as view_definer from information_schema.views where table_schema = database() and table_name = 'darwin_core_2_test'; show grants;"; df -h /mnt/backup
```

Expect: 15 rows (14 `BASE TABLE`, 1 `VIEW`) with their sizes in MB; the number of tables and views (note it: after (b) there are 14 tables and 1 view fewer); `varchar(64) NO utf8mb3 utf8mb3_general_ci NULL` and an empty comment (the ALTER in (b) writes the whole column definition, so a default or comment would be lost); a longest group name of 64 or less; nothing under `other_view_using_them` (a view that reads one of the tables, written `ant`.`name` in its definition; until 2026-10-23 the check also matched columns of the same name, such as `s`.`image_count` in the API views), no foreign key and no trigger lines; the view's definer; the login's grants; free space on `/mnt/backup` well above the total MB. Stop and paste the output to Claude if the column is not `utf8mb3` / `utf8mb3_general_ci`, if it has a default or a comment, if a view, key or trigger is listed, or if the grants are not `ALL PRIVILEGES ON ant.*` (or more).

**a2. Archive the 15 objects.** On staging `/mnt/backup` is a plain folder on staging's own disk (not production's backup bucket); the archive goes to `/mnt/backup/archive` there too. The command refuses to overwrite an archive that exists.

```
# ssh root@165.232.136.170   (staging)
F=/root/antweb-next/etc/db.properties; A=/mnt/backup/archive/old_tables_20261023.sql.gz; install -d -m 700 /mnt/backup/archive && test ! -e "$A" && (set -o pipefail; docker exec -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysqldump -u "$(sed -n 's/^user=//p' "$F")" --single-transaction --no-tablespaces --skip-triggers --default-character-set=utf8mb4 ant afro_types_tmp artist_copy description favorite_images groups_project homepage image_backup image_count image_count_materialized junkspec proj_taxonT similar_species synonymy temp_image_artist darwin_core_2_test | gzip -c > "$A") && gzip -t "$A" && ls -l "$A" && zgrep -c '^CREATE TABLE' "$A" && zgrep -c 'VIEW `darwin_core_2_test` AS' "$A" && gunzip -c "$A" | tail -1
```

Expect: the file with its size, then `14` (one `CREATE TABLE` per table), `2` (mysqldump writes a stand-in for the view, then its definition) and `-- Dump completed on ...`. These numbers were checked with mysqldump 8.0; staging runs 8.4 like production, so staging's output is the check for production: if it differs, paste it to Claude before going on. Anything else (an error, a number other than 14 and 2, no "Dump completed"): stop, do not run (b), and paste the output to Claude. Nothing in the database has changed. A failed archive stays on disk and the command refuses to overwrite it: before running a2 again (and only if (b) has not run), remove it with `rm /mnt/backup/archive/old_tables_20261023.sql.gz`.

**b. Run the upgrade file.**

```
# ssh root@165.232.136.170   (staging)
F=/root/antweb-next/etc/db.properties; U=/root/drop-old-tables-20261023.sql; test -s /mnt/backup/archive/old_tables_20261023.sql.gz && git -C /root/antweb-next fetch -q origin pull/249/head && git -C /root/antweb-next show FETCH_HEAD:db/upgrade/8.115/2026-10-23-drop-old-tables-widen-group-name.sql > "$U" && echo "2b4a6334c0f5ddbfb2371728fb4bb707bcdefaddc5af33b670e8584045ed01ca  $U" | sha256sum -c && docker exec -i -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -u "$(sed -n 's/^user=//p' "$F")" ant < "$U" && echo DONE
```

Expect `/root/drop-old-tables-20261023.sql: OK` (the file is the reviewed one: its SHA-256 is pinned here), then `DONE`. `FAILED` there means the file on GitHub changed after review: nothing was run; stop and tell Claude. If an error mentions `SYSTEM_USER` or `DEFINER`, the view could not be dropped (it is the last statement: the column and the 14 tables are done); paste it to Claude. Any other error: paste it to Claude; the file can be run again.

**c. Check.**

```
# ssh root@165.232.136.170   (staging)
F=/root/antweb-next/etc/db.properties; docker exec -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -u "$(sed -n 's/^user=//p' "$F")" ant -e "select count(*) as old_objects_left from information_schema.tables where table_schema = database() and table_name in ('afro_types_tmp','artist_copy','description','favorite_images','groups_project','homepage','image_backup','image_count','image_count_materialized','junkspec','proj_taxonT','similar_species','synonymy','temp_image_artist','darwin_core_2_test'); select table_type, count(*) as n from information_schema.tables where table_schema = database() group by table_type; show columns from upload like 'group_name'; select character_set_name, collation_name from information_schema.columns where table_schema = database() and table_name = 'upload' and column_name = 'group_name';"
```

Expect `old_objects_left` 0; 14 tables and 1 view fewer than in a1; `group_name varchar(100) NO`; `utf8mb3 utf8mb3_general_ci`.

**c2. Compare the whole structure with the repository's new snapshot** (read-only; the export command of `docs/data-model.md`).

```
# ssh root@165.232.136.170   (staging)
F=/root/antweb-next/etc/db.properties
sed -n 's/^password=//p' "$F" | docker exec -i antweb_mysql_1 sh -c 'IFS= read -r p; MYSQL_PWD="$p" exec mysql -B -N -u "$1" ant -e "SELECT c.table_name, c.column_name, c.column_type, t.table_type FROM information_schema.columns c JOIN information_schema.tables t USING (table_schema, table_name) WHERE c.table_schema = DATABASE() ORDER BY c.table_name, c.ordinal_position"' sh "$(sed -n 's/^user=//p' "$F")" > /root/live-schema.tsv
git -C /root/antweb-next fetch -q origin pull/249/head && git -C /root/antweb-next show FETCH_HEAD:doc/schema/live-schema-2026-10-23.tsv | diff - /root/live-schema.tsv; echo "diff exit $?"
```

Staging's database is a copy of production from its last weekly refresh, so a few lines may differ (dated backup tables, names with `_bak_`, `_backup_`, `_deleted_` or a date at the end, and anything changed on production since that copy). None of the 15 objects and no `upload group_name` line should appear. Paste the output to Claude.

### Old tables: production

**a1. Look before changing anything** (read-only).

```
# ssh root@165.232.137.86   (antweb-prod)
F=/root/antweb/etc/db.properties; docker exec -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -u "$(sed -n 's/^user=//p' "$F")" ant -e "select table_name, table_type, table_rows, round((data_length + index_length) / 1048576, 1) as mb from information_schema.tables where table_schema = database() and table_name in ('afro_types_tmp','artist_copy','description','favorite_images','groups_project','homepage','image_backup','image_count','image_count_materialized','junkspec','proj_taxonT','similar_species','synonymy','temp_image_artist','darwin_core_2_test') order by table_name; select table_type, count(*) as n from information_schema.tables where table_schema = database() group by table_type; select column_type, is_nullable, character_set_name, collation_name, column_default, column_comment from information_schema.columns where table_schema = database() and table_name = 'upload' and column_name = 'group_name'; select max(char_length(group_name)) as longest_group_name from upload; select table_name as other_view_using_them from information_schema.views where table_schema = database() and table_name <> 'darwin_core_2_test' and view_definition regexp concat(char(96 using utf8mb4), 'ant', char(96 using utf8mb4), '[.]', char(96 using utf8mb4), '(afro_types_tmp|artist_copy|description|favorite_images|groups_project|homepage|image_backup|image_count|image_count_materialized|junkspec|proj_taxonT|similar_species|synonymy|temp_image_artist)', char(96 using utf8mb4)); select table_name, referenced_table_name from information_schema.key_column_usage where table_schema = database() and referenced_table_name in ('afro_types_tmp','artist_copy','description','favorite_images','groups_project','homepage','image_backup','image_count','image_count_materialized','junkspec','proj_taxonT','similar_species','synonymy','temp_image_artist'); select trigger_name, event_object_table from information_schema.triggers where trigger_schema = database() and event_object_table in ('afro_types_tmp','artist_copy','description','favorite_images','groups_project','homepage','image_backup','image_count','image_count_materialized','junkspec','proj_taxonT','similar_species','synonymy','temp_image_artist'); select definer as view_definer from information_schema.views where table_schema = database() and table_name = 'darwin_core_2_test'; show grants;"; findmnt /mnt/backup
```

Expect as on staging; tables and views: 97 and 8 on 2026-10-22 (more tables if dated backups were made since). `findmnt` must show `/mnt/backup` as the rclone mount (`fuse.rclone`), so the archive goes to the Spaces bucket `antweb-dbarchive`. Stop on the same conditions as on staging.

**a2. Archive the 15 objects** to `/mnt/backup/archive/old_tables_20261023.sql.gz` (Spaces bucket `antweb-dbarchive`).

```
# ssh root@165.232.137.86   (antweb-prod)
F=/root/antweb/etc/db.properties; A=/mnt/backup/archive/old_tables_20261023.sql.gz; install -d -m 700 /mnt/backup/archive && test ! -e "$A" && (set -o pipefail; docker exec -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysqldump -u "$(sed -n 's/^user=//p' "$F")" --single-transaction --no-tablespaces --skip-triggers --default-character-set=utf8mb4 ant afro_types_tmp artist_copy description favorite_images groups_project homepage image_backup image_count image_count_materialized junkspec proj_taxonT similar_species synonymy temp_image_artist darwin_core_2_test | gzip -c > "$A") && gzip -t "$A" && ls -l "$A" && zgrep -c '^CREATE TABLE' "$A" && zgrep -c 'VIEW `darwin_core_2_test` AS' "$A" && gunzip -c "$A" | tail -1
```

Expect `14`, `2` and `-- Dump completed on ...`, as on staging. Otherwise stop; nothing has changed (a failed archive: remove it as on staging before trying again, only if (b) has not run).

**b. Run the upgrade file** (before the merge; see "Order").

```
# ssh root@165.232.137.86   (antweb-prod)
F=/root/antweb/etc/db.properties; U=/root/drop-old-tables-20261023.sql; test -s /mnt/backup/archive/old_tables_20261023.sql.gz && git -C /root/antweb fetch -q origin pull/249/head && git -C /root/antweb show FETCH_HEAD:db/upgrade/8.115/2026-10-23-drop-old-tables-widen-group-name.sql > "$U" && echo "2b4a6334c0f5ddbfb2371728fb4bb707bcdefaddc5af33b670e8584045ed01ca  $U" | sha256sum -c && docker exec -i -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -u "$(sed -n 's/^user=//p' "$F")" ant < "$U" && echo DONE
```

Expect `/root/drop-old-tables-20261023.sql: OK`, then `DONE` (`FAILED` or errors: as on staging).

**c. Check.**

```
# ssh root@165.232.137.86   (antweb-prod)
F=/root/antweb/etc/db.properties; docker exec -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -u "$(sed -n 's/^user=//p' "$F")" ant -e "select count(*) as old_objects_left from information_schema.tables where table_schema = database() and table_name in ('afro_types_tmp','artist_copy','description','favorite_images','groups_project','homepage','image_backup','image_count','image_count_materialized','junkspec','proj_taxonT','similar_species','synonymy','temp_image_artist','darwin_core_2_test'); select table_type, count(*) as n from information_schema.tables where table_schema = database() group by table_type; show columns from upload like 'group_name'; select character_set_name, collation_name from information_schema.columns where table_schema = database() and table_name = 'upload' and column_name = 'group_name';"
```

Expect `old_objects_left` 0; 14 tables and 1 view fewer than in a1 (83 and 7 if no dated backup was made since 2026-10-22); `group_name varchar(100) NO`; `utf8mb3 utf8mb3_general_ci`. Then tell Claude: Claude merges #249, and the deploy runs by itself (a few minutes; AntWeb restarts and needs 2 to 4 minutes to load).

**c2. After the deploy: compare the whole structure with the new snapshot** (read-only).

```
# ssh root@165.232.137.86   (antweb-prod)
F=/root/antweb/etc/db.properties
sed -n 's/^password=//p' "$F" | docker exec -i antweb_mysql_1 sh -c 'IFS= read -r p; MYSQL_PWD="$p" exec mysql -B -N -u "$1" ant -e "SELECT c.table_name, c.column_name, c.column_type, t.table_type FROM information_schema.columns c JOIN information_schema.tables t USING (table_schema, table_name) WHERE c.table_schema = DATABASE() ORDER BY c.table_name, c.ordinal_position"' sh "$(sed -n 's/^user=//p' "$F")" > /root/live-schema.tsv
cat /root/antweb/etc/git-commit; diff /root/antweb/doc/schema/live-schema-2026-10-23.tsv /root/live-schema.tsv; echo "diff exit $?"
```

Expect the merged commit, then no diff lines and `diff exit 0` (lines for dated backup tables made since 2026-10-22 may appear; any other line: paste it to Claude). Then open https://www.antweb.org/countCheck.do (admin login): "Database structure" names the snapshot `live-schema-2026-10-23.tsv` and says "No change" (again apart from dated backups, which it leaves out).

### Old tables: rollback

Only if something turns out to need the old tables. Production shown; on staging use `/root/antweb-next/etc/db.properties` and the ssh line `ssh root@165.232.136.170`.

**d1. Restore the 14 tables (with their rows) and the view from the archive.**

```
# ssh root@165.232.137.86   (antweb-prod)
F=/root/antweb/etc/db.properties; A=/mnt/backup/archive/old_tables_20261023.sql.gz; gzip -t "$A" && gunzip -c "$A" | docker exec -i -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql --default-character-set=utf8mb4 -u "$(sed -n 's/^user=//p' "$F")" ant && echo RESTORED
```

Expect `RESTORED`. An error about `DEFINER`, `SET_USER_ID` or `SYSTEM_USER` concerns only the view (it comes last in the archive; the tables are back): the view is not needed by anything. The count check then lists the restored objects as added, until the snapshot is set back (a pull request: Claude).

**d2. Before narrowing `upload.group_name` back to 64:** check that no longer name was stored since (read-only).

```
# ssh root@165.232.137.86   (antweb-prod)
F=/root/antweb/etc/db.properties; docker exec -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -u "$(sed -n 's/^user=//p' "$F")" ant -e "select count(*) as longer_than_64 from upload where char_length(group_name) > 64;"
```

**d3. Narrow the column** only if d2 gave 0 (the code reads the column's width on every upload and cuts to it, so it needs no change). With rows longer than 64 MySQL refuses the ALTER ("Data too long") and changes nothing.

```
# ssh root@165.232.137.86   (antweb-prod)
F=/root/antweb/etc/db.properties; docker exec -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -u "$(sed -n 's/^user=//p' "$F")" ant -e "ALTER TABLE upload MODIFY group_name varchar(64) CHARACTER SET utf8mb3 COLLATE utf8mb3_general_ci NOT NULL; show columns from upload like 'group_name';"
```

Expect `group_name varchar(64) NO`.

Tested 2026-10-22 on a local MySQL 8.0.46 with the 14 tables (production's columns), the view and the `upload` table, as a login with `ALL PRIVILEGES ON ant.*`: a1's queries, the archive (14 and 2, "Dump completed"), the file (twice), c, the restore d1 and the ALTER back d3 (refused while a 81-character name was stored). Dropping the view failed with `SYSTEM_USER` when its definer was root, hence the definer check in a1 and the view last in the file.

## Read-only data checks (decisions of 2026-10-27)

These commands only read: they change nothing and can be run at any time (not during the nightly run, 05:00 to 08:00, to keep the load down). Staging has a copy of production's data from the weekly refresh, so run them there first; the same command on production uses `F=/root/antweb/etc/db.properties` (the database command pattern of the project instructions).

### Upload dates that look wrong

Until 2026-10-27 upload dates were read leniently: "19/10/2013" became 2014-07-10, a day "00" the last day of the month before ("2011-05-00" became 2011-04-30), "2011-02-30" became 2011-03-02. Since then they are read strictly (`docs/flows/specimen-upload.md`, step "Save"). A specimen's stored dates are corrected when its group uploads again (CAS: at the next nightly TaxonWorks upload). This check compares each stored date (`datecollectedstart`, `datecollectedend`, `datedetermined`) with the text typed in the file (`...str`) and counts the ones that do not match it.

```
# ssh root@165.232.136.170   (staging)
F=/root/antweb-next/etc/db.properties; docker exec -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -u "$(sed -n 's/^user=//p' "$F")" ant -e "with d as (select code, access_group, 'collected start' as field, trim(datecollectedstartstr) as typed, datecollectedstart as stored_date from specimen where datecollectedstart is not null and datecollectedstartstr is not null union all select code, access_group, 'collected end', trim(datecollectedendstr), datecollectedend from specimen where datecollectedend is not null and datecollectedendstr is not null union all select code, access_group, 'determined', trim(datedeterminedstr), datedetermined from specimen where datedetermined is not null and datedeterminedstr is not null), r as (select d.*, case when cast(stored_date as char) not regexp '^[0-9]{4}-[0-9]{2}-[0-9]{2}' then 'stored value is not a date' when stored_date > curdate() then 'in the future' when typed regexp '^[0-9]{4}[-/]0{1,2}([-/]0{0,2})?\$' then if(month(stored_date) = 1 and day(stored_date) = 1 and year(stored_date) = left(typed, 4), null, 'month 00 not stored as January 1') when typed regexp '^[0-9]{4}[-/][0-9]{1,2}[-/]0{1,2}\$' then if(day(stored_date) = 1 and year(stored_date) = left(typed, 4), null, 'day 00 not stored as the 1st') when typed regexp '^[0-9]{4}[-/][0-9]{1,2}[-/][0-9]{1,2}\$' then if(year(stored_date) = left(typed, 4) and month(stored_date) = substring_index(substring_index(replace(typed, '/', '-'), '-', 2), '-', -1) and day(stored_date) = substring_index(replace(typed, '/', '-'), '-', -1), null, 'year-month-day not as typed') when typed regexp '^[0-9]{1,2}/[0-9]{1,2}/[0-9]{4}\$' then if(year(stored_date) = right(typed, 4) and ((month(stored_date) = substring_index(typed, '/', 1) and day(stored_date) = substring_index(substring_index(typed, '/', 2), '/', -1)) or (day(stored_date) = substring_index(typed, '/', 1) and month(stored_date) = substring_index(substring_index(typed, '/', 2), '/', -1))), null, 'day/month/year not as typed') when typed regexp '[0-9]{4}' and locate(year(stored_date), typed) = 0 then 'year not in the typed value' else null end as reason from d) select field, reason, count(*) as specimens, count(distinct access_group) as groups_, min(concat(code, ': ', typed, ' -> ', stored_date)) as example from r where reason is not null group by field, reason order by field, reason;"
```

Expect: one line per field and reason with the number of specimens, the number of groups and one example ("code: typed -> stored"), or nothing at all when every stored date matches its text. To see the specimens of one reason, run the same command with the last `select` changed to `select field, reason, access_group, code, typed, stored_date from r where reason is not null order by field, reason, access_group, code limit 500;`. Paste the output to Claude: the fix is a new upload by the group (or the nightly for CAS), not an edit of the rows.

### Specimens with an empty name and the set 2 clean-up

Set 2 starts with a clean-up (`UtilDataAction` action `dataCleanup`: `TaxonDb.deleteSpeciesWithoutSpecimenOrAntcatSource` and `deleteGeneraWithoutSpecimenOrAntcatSource`) that deletes species, subspecies and genus rows of the `taxon` table that are not in the AntCat list (worldants) and have no specimen. It used `taxon_name not in (select taxon_name from specimen)` (genera: `(subfamily, genus) not in (select subfamily, genus from specimen)`), which deletes nothing at all as soon as one specimen has a NULL name (or a NULL subfamily or genus); so did four other cleanups (morphospecies list rows, and after each upload the group's orphan names and indets without specimens). Brian Fisher, 2026-10-27: count first, then decide. 2026-10-29: make them safe with blank names and turn them back on (`home/BlankNameCleanup`, [flows/nightly.md](flows/nightly.md) set 2): the first nightly run after the deploy only previews (compute.log, lines starting "blank-name-safe cleanup preview (2026-10-29)": per cleanup the rows the old and the blank-safe rule delete now, with examples); the run after it deletes. To keep previewing, see "Blank-name clean-up kept in preview" under Switches. This check counts the specimens with a NULL or empty name, subfamily or genus, the rows the clean-up deletes tonight (NOT IN) and the rows the corrected rule (NOT EXISTS, NULL-safe for genera) would delete.

```
# ssh root@165.232.136.170   (staging)
F=/root/antweb-next/etc/db.properties; docker exec -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -u "$(sed -n 's/^user=//p' "$F")" ant -e "select (select count(*) from specimen where taxon_name is null) as specimens_null_name, (select count(*) from specimen where taxon_name = '') as specimens_empty_name, (select count(*) from specimen where subfamily is null or genus is null) as specimens_null_subfamily_or_genus, (select count(*) from taxon t where t.taxarank in ('species', 'subspecies') and t.taxon_name not in (select taxon_name from proj_taxon where project_name = 'worldants') and t.taxon_name not in (select taxon_name from specimen)) as species_deleted_now, (select count(*) from taxon t where t.taxarank in ('species', 'subspecies') and not exists (select 1 from proj_taxon p where p.project_name = 'worldants' and p.taxon_name = t.taxon_name) and not exists (select 1 from specimen s where s.taxon_name = t.taxon_name)) as species_deleted_corrected, (select count(*) from taxon t where t.taxarank = 'genus' and t.taxon_name not in (select taxon_name from proj_taxon where project_name = 'worldants') and (t.subfamily, t.genus) not in (select subfamily, genus from specimen)) as genera_deleted_now, (select count(*) from taxon t left join (select distinct subfamily, genus, 1 as hit from specimen) sg on sg.subfamily <=> t.subfamily and sg.genus <=> t.genus where t.taxarank = 'genus' and sg.hit is null and not exists (select 1 from proj_taxon p where p.project_name = 'worldants' and p.taxon_name = t.taxon_name)) as genera_deleted_corrected\G select taxarank, status, src, count(*) as names, min(taxon_name) as example from (select t.taxarank, t.status, left(t.source, 30) as src, t.taxon_name from taxon t where t.taxarank in ('species', 'subspecies') and not exists (select 1 from proj_taxon p where p.project_name = 'worldants' and p.taxon_name = t.taxon_name) and not exists (select 1 from specimen s where s.taxon_name = t.taxon_name) union all select t.taxarank, t.status, left(t.source, 30), t.taxon_name from taxon t left join (select distinct subfamily, genus, 1 as hit from specimen) sg on sg.subfamily <=> t.subfamily and sg.genus <=> t.genus where t.taxarank = 'genus' and sg.hit is null and not exists (select 1 from proj_taxon p where p.project_name = 'worldants' and p.taxon_name = t.taxon_name)) x group by taxarank, status, src order by names desc limit 50;"
```

Expect: first block, seven numbers. If `specimens_null_name` (or `specimens_null_subfamily_or_genus` for genera) is above 0, the `_now` numbers are 0 (the clean-up deletes nothing tonight) and the `_corrected` numbers are the backlog the corrected rule would delete at once. Then up to 50 lines: the names the corrected rule would delete, by rank, status and source, with one example each. Paste the output to Claude; nothing is deleted until Brian decides.

**Specimens with a blank name, by group** (read-only, 2026-10-29): the specimens whose taxon name, subfamily, genus or species is NULL or empty, per upload group, with one example code each. A blank species alone is usual for old lines identified only to genus.

```
# ssh root@165.232.137.86   (antweb-prod)
F=/root/antweb/etc/db.properties; docker exec -i -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -u "$(sed -n 's/^user=//p' "$F")" ant <<'SQL'
select s.access_group, g.name as group_name, count(*) as specimens,
  sum(s.taxon_name is null) as name_null, sum(s.taxon_name is not null and trim(s.taxon_name) = '') as name_empty,
  sum(s.subfamily is null or trim(s.subfamily) = '') as subfamily_blank, sum(s.genus is null or trim(s.genus) = '') as genus_blank,
  sum(s.species is null or trim(s.species) = '') as species_blank, min(s.code) as example_code
from specimen s left join ant_group g on g.id = s.access_group
where s.taxon_name is null or trim(s.taxon_name) = '' or s.subfamily is null or trim(s.subfamily) = ''
   or s.genus is null or trim(s.genus) = '' or s.species is null or trim(s.species) = ''
group by s.access_group, g.name order by specimens desc;
select count(*) as all_specimens, sum(taxon_name is null or trim(taxon_name) = '') as blank_name,
  sum(subfamily is null or trim(subfamily) = '' or genus is null or trim(genus) = '') as blank_subfamily_or_genus,
  sum(species is null or trim(species) = '') as blank_species
from specimen;
SQL
```

Expect: one line per group that has such specimens (group number and name, the specimens, how many have each blank, an example code), then one line of totals. `blank_name` and `blank_subfamily_or_genus` above 0 are what stopped the old clean-ups.

## Licence of images and data

- 2026-10-29: license CC BY 4.0 for all images and data (Brian Fisher). The text is in one place, `src/org/calacademy/antweb/util/License.java` (pages include `web/common/licenseStatement.jsp`); `tests/unit/test_license_statement.py` fails on older Creative Commons wording.
- The stored texts were updated by the application itself at its first start after the deploy (`LicenseUpdateDb`, from `LoginMgr`): `image_upload.license` and the old `license` table, backups first in `image_upload_license_bak_20261029` and `license_bak_20261029`; the counts are one warning line in the log ("licence set to CC BY 4.0"); later starts change nothing. Record and rollback: `db/upgrade/8.115/2026-10-29-license.sql`.
- The API (`/v3.1/`) states the licence on every reply: header `Link: <https://creativecommons.org/licenses/by/4.0/>; rel="license"`, and a top-level `license` object in JSON data replies.

## Alerts

All alerts email bfisher@calacademy.org.

| Alert | What it usually means | What to do |
|---|---|---|
| CPU above 90% for 1 hour (antweb-prod) | Between 05:00 and 08:00: the nightly sets (expected heavy load). Otherwise a crawler burst or a stuck Java thread. | Common checks. Outside the nightly window: `docker stats --no-stream`; `tail /var/log/antweb-watchdog.log` (the watchdog restarts a stuck thread within the hour). If it persists, restart (above). |
| Memory above 90% for 30 minutes | Java heap growth (Java may use up to 40% of RAM), MySQL, or many API bulk requests (API is capped at 1 GB). | `free -h; docker stats --no-stream`; `grep "heap used" /root/antweb/logs/web/compute.log \| tail -5` shows the heap at the end of each nightly run. Restart AntWeb at a quiet time. If it recurs, `nightlyRestart=true` (Switches) brings back the daily restart. |
| Disk above 85% for 30 minutes | Logs, Docker images or build cache, journal. | "Disk full" below. |
| "Nightly: Scheduler FAILED in set N" (admin alert, and an email from antweb@antweb.org "tonight's nightly run stopped (a set failed)", since 2026-10-27) | A nightly set failed: its open work was rolled back and the sets after it did not run, so that night's counts are not updated (compute.log "Scheduler FAILED in set N ... : <reason>"). | Read compute.log (Log Manager) and the Tomcat log around the time (`docker logs antweb_antweb_1 --since 6h 2>&1 \| grep -i -B2 -A20 "handleException"`). The next nightly (05:00) tries again; to redo the missing sets the same day, an admin runs them one at a time with `schedule.do?action=run&num=N` (N from the failed set to 5) after 08:15. Paste the reason to Claude if it repeats. |
| "Log size check" (email from antweb@antweb.org and an admin alert, after the nightly run) | A log file over 1 GB, or the disk over 85%. | "A log grows too big" (Logs, above). |
| "AntWeb: N places have a wrong bounding box", or "AntWeb: N pairs of places written alike" on a day with only those (email from antweb@antweb.org, once per list of places: emailed again only when the list names a place the last email did not, after a day with nothing listed, or after AntWeb restarts; a list that only gets shorter is not emailed, nor is an email that was lost, so go by the yellow step; daily update step "Box check" yellow, admin alert) | A state's stored box flags many of its own specimens as out of bounds: the upload report would tell curators to change correct records. | "A state's box flags correct specimens" (below). |
| "the CAS upload used an older TaxonWorks archive" (email from antweb@antweb.org and an admin alert, after the 05:00 nightly) | TaxonWorks did not build a new archive within 30 minutes of the nightly's request, so the upload used the previous day's archive: edits made in TaxonWorks since then arrive with the next run. | Usually nothing. If it repeats, check TaxonWorks (the archive link in `etc/taxonworks.properties`) or ask its developers. |
| "Storage mount problem" (email from antweb@antweb.org, hourly check `MountCheck`, at once and every 6 hours while it lasts; one "working again" email) | `/mnt/antweb` cannot be written and read back (file `web/log/specimen/mountcheck-<env>.txt`), or (production) the daily dump's status line `logs/web/db-dump-status.txt` (written by `bin/db-daily-dump.sh`; the app cannot read the root-only `/mnt/backup`) says failed, is over 26 hours old or names a dump under 1 MB. | "Storage mounts (/mnt/antweb, /mnt/backup)" (Emergencies, below). |
| Disk read above 90 MB/s for 1 hour (antweb-prod) | The nightly sets, or a long database scan. | If outside 05:00 to 08:00: running queries with the DB pattern and `show full processlist;`. |
| Uptime: www.antweb.org/v3.1/ down 10 minutes from all regions | Cloudflare cannot reach Caddy or the API (droplet down, Caddy or API stopped, firewall, certificate). This check does not cover Tomcat: AntWeb pages can be down while it passes. | "Site down" below. |
| Uptime: www.antweb.org/v3.1/site-check down 10 minutes from all regions (since 2026-12-18) | Tomcat does not answer: AntWeb's pages are down or hung (Caddy sends this one path, which Cloudflare lets through, to `util.do?action=isBusy`). `bin/reboot_checker.sh` restarts a hung AntWeb after 15 minutes by itself. | "Site down" below; `/root/antweb/bin/reboot_checker.sh --dry-run`. |
| Uptime: www.antcat.org/v1/taxa/429011 | antcat.org is down. | AntCat runbook (AntCat repository and project instructions). |

## Weekly security reboot

Every Sunday `/usr/local/sbin/weekly-reboot` (from `/etc/cron.d/weekly-security-reboot`) reboots the droplet if Ubuntu flags a reboot or a newer kernel is installed than the one running. Times (Pacific): staging 04:00, antweb-prod 04:15. The containers come back by themselves (`restart: unless-stopped`); AntWeb then loads its caches for 2 to 4 minutes. Check on Sunday morning:

```
# ssh root@165.232.137.86   (antweb-prod)
journalctl -t weekly-reboot --no-pager | tail -3; uptime; findmnt /mnt/antweb /mnt/backup; docker ps --format '{{.Names}} {{.Status}}'
```

Expect a log line for today (rebooted or not needed), both Spaces mounts listed, four containers `Up`.

## Restart checker and watchdog

- `bin/reboot_checker.sh` (host cron, every 5 minutes) asks the application on `http://127.0.0.1:8081/util.do?action=isRestart`. It restarts the container when the answer is `true` or the application's error page (`case#`) comes back. The application answers `true` when set 1 of the nightly run has been running for 210 minutes, when an admin asked for a restart, or (only with `nightlyRestart=true`) after the nightly run; never while an upload is running (an image upload counts until it is finished or 10 minutes pass without a new file). Before restarting it also asks `util.do?action=isBusy` and waits for its next run while an upload or a background job is running (this also covers the error page `case#`); a data job or the nightly run does not stop it, so a stuck set 1 is still restarted. `--dry-run` shows both answers. An empty answer (no answer within 10 seconds: the application is down or hung) is counted; any other answer clears the count. At the third empty answer in a row (15 minutes) the container is restarted, unless it started less than 10 minutes ago (it is loading its caches), and `logs/web/restart-notice.txt` is left for the application, which a minute after it is up again emails antweb@antweb.org ("AntWeb production: restarted automatically (no answer)"), adds an admin alert and a compute.log line, and removes the file (`RestartNotice`). The count is in `/var/lib/antweb-reboot-checker/empty-count` (root only). Added 2026-12-18, after production hung from 05:15 to 05:42 (the `/mnt/antweb` mount stalled during the daily update) while every check logged "No action taken". A container that is not running (stopped on purpose: a staging refresh, a dump restore, maintenance) is never started by the script. At most two restarts for no answer an hour; after that it only logs ("check by hand"). One run at a time: a run that finds the previous one still working (a slow `docker restart`) logs "Another check is still running" and does nothing (`flock` on `/var/lib/antweb-reboot-checker/lock`); a dry run takes no lock. Every automatic restart adds its own admin alert. Check without acting: `/root/antweb/bin/reboot_checker.sh --dry-run` (shows the counts; runs no mount probe). Tests: `tests/unit/test_reboot_checker.py`, `RestartNoticeTest`.
- `/root/antweb-watchdog.sh` (root crontab, hourly at :15; not in git) takes two thread CPU samples 30 seconds apart; if one thread is above 95% in both, the container has been up more than 12 hours and there was no watchdog restart in the last 6 hours, it saves a thread dump and restarts the container. Log `/var/log/antweb-watchdog.log`.

Why did the container restart? `grep -h "restart" /root/antweb/logs/detail/rebootCheck.log | tail -3; tail -5 /var/log/antweb-watchdog.log; journalctl -t weekly-reboot --no-pager | tail -2`, and the Deploy runs in GitHub Actions.

## Switches

The files are in `etc/` of the project folder, not tracked by git, read-only for the application. Each file must be readable by group 2000: create it with the commands below. The application re-reads `editor`, `upload-email`, `taxonworks`, `mail`, `turnstile` and `cleanup` within a minute; `scheduler.properties` at the end of the next nightly run.

**Blank-name clean-up kept in preview** (2026-10-29; `home/BlankNameCleanup`): the clean-ups keep their old rules and set 2 writes the preview to compute.log every night. Remove the file to let the blank-safe rules delete from the next run; `blankNameCleanup=on` starts them at once.

```
# ssh root@165.232.137.86   (antweb-prod)
cd /root/antweb/etc && printf 'blankNameCleanup=preview\n' > cleanup.properties && chgrp 2000 cleanup.properties && chmod 640 cleanup.properties && cat cleanup.properties
```

**Upload-complete emails off** (on again: remove the file):

```
# ssh root@165.232.137.86   (antweb-prod)
cd /root/antweb/etc && printf 'enabled=off\n' > upload-email.properties && chgrp 2000 upload-email.properties && chmod 640 upload-email.properties && cat upload-email.properties
```

Expect `enabled=off`. Undo: `rm /root/antweb/etc/upload-email.properties` (production default: on, except group 1, CAS).

**Old page editor for all curators** (CKEditor 3 instead of TinyMCE):

```
# ssh root@165.232.137.86   (antweb-prod)
cd /root/antweb/etc && printf 'pageEditor=ckeditor\n' > editor.properties && chgrp 2000 editor.properties && chmod 640 editor.properties && cat editor.properties
```

Undo: `rm /root/antweb/etc/editor.properties`. One page only: add `pageEditor=ckeditor` to that edit page's address.

**Restart after the nightly run** (off since 2026-10-18):

```
# ssh root@165.232.137.86   (antweb-prod)
cd /root/antweb/etc && printf 'nightlyRestart=true\n' > scheduler.properties && chgrp 2000 scheduler.properties && chmod 640 scheduler.properties && cat scheduler.properties
```

Undo: `rm /root/antweb/etc/scheduler.properties`. compute.log says at the end of each run whether the restart was requested or skipped.

**Stop the nightly TaxonWorks upload.** The file holds a private download link: never print it. Rename it rather than deleting it, so it can be put back:

```
# ssh root@165.232.137.86   (antweb-prod)
cd /root/antweb/etc && mv taxonworks.properties taxonworks.properties.off-$(date +%Y%m%d) && ls -l taxonworks.properties*
```

Undo: `mv taxonworks.properties.off-<date> taxonworks.properties`. Without the file, both the nightly run and the admin's manual run (`/utilData.do?action=taxonWorksNightly`) return "skipped: no /antweb/deploy/etc/taxonworks.properties".

**Stop all outgoing mail** (for example a mail loop): rename `mail.properties` the same way (`mv mail.properties mail.properties.off-$(date +%Y%m%d)`). Messages are then only written to `logbak/emails.log`.

## Open API v4, end v3.1 (the one switch)

Decided by Brian Fisher 2026-11-09: when v4 opens, v3.1 ends. How it works: [flows/api.md](flows/api.md), "The switch". Staging first; production only after a clean full end-to-end run on staging with the switch on.

**Before the switch, on that server:**

- The stored specimens of the islands are moved there (`tools/place/island_countries.py --apply`: "Islands that are their own country", below; the code is in master since 2026-11-12, pull request 345; staging was moved on 2026-11-11): v4's texts say that an island that is its own country is not part of its political parent (Brian Fisher, 2026-11-11), and that is true only once the stored specimens are moved. Staging: the weekly refresh from production (Sundays 02:30) undoes the move until production has it too; run the tool's `--apply` on staging again after a refresh, or wait until production is done.
- This branch is deployed (the test key script comes with it).
- Staging only: the test key and the GitHub secret (steps 2 and 3). Production has no test key: the production smoke run sends none.
- Production only: Cloudflare (last part of this section).

**1. v4 is configured and closed** (expected answer: `closed`; `not configured` means the usage login is missing: run `bash /root/antweb-next/tools/api/setup-usage-login.sh`, then `docker restart antweb_api_1`, and ask again):

```
# ssh root@165.232.136.170   (staging)
curl -sk --resolve staging.antweb.org:443:127.0.0.1 https://staging.antweb.org/v4/ | python3 -c "import json,sys; print(json.load(sys.stdin)['status'])"
```

**2. The test key (staging only).** The command prints the key once (a line starting with `aw_`). It is a secret: do not paste the output into a chat, a document or an email. Copy that one line for step 3, then run `clear`.

```
# ssh root@165.232.136.170   (staging)
python3 /root/antweb-next/tools/api/create-test-key.py
```

**3. The GitHub secret.** In the browser: github.com/calacademy-research/antweb, Settings, Secrets and variables, Actions, New repository secret. Name `ANTWEB_TEST_API_KEY`, value: the key line. Brian pastes it there himself. Then check on the server (this output is safe to share: it shows the first characters only; expected "in the database, admin, active"):

```
# ssh root@165.232.136.170   (staging)
python3 /root/antweb-next/tools/api/create-test-key.py --check
```

**4. The switch.** The file holds passwords: never `cat` it. The first command must print 0 (no such line yet):

```
# ssh root@165.232.136.170   (staging)
grep -c '^v4Open=' /root/antweb-next/etc/api-db.properties
```

```
# ssh root@165.232.136.170   (staging)
cp -p /root/antweb-next/etc/api-db.properties /root/antweb-next/etc/api-db.properties.bak-v4open && printf '\nv4Open=true\n' >> /root/antweb-next/etc/api-db.properties && docker restart antweb_api_1 && sleep 20 && docker logs antweb_api_1 --since 1m 2>&1 | grep "API v4 open"
```

Expected: `API v4 open: True`. Then step 1's command answers `open`, and a v3.1 data route answers 410:

```
# ssh root@165.232.136.170   (staging)
curl -sk -o /dev/null -w '%{http_code}\n' --resolve staging.antweb.org:443:127.0.0.1 "https://staging.antweb.org/v3.1/taxa?genus=camponotus&limit=1&up=1"
```

**5. The full end-to-end run on staging** (workflow "End-to-end tests", full): the API tests now go through `/v4/` with the test key. `test_api.py::test_the_tests_can_reach_the_api` fails with what to do when the secret is missing or refused.

**Rollback (either server):** remove the line and restart; v3.1 is then closed as before (503, `up=1` works again).

```
# ssh root@165.232.136.170   (staging)
sed -i '/^v4Open=/d' /root/antweb-next/etc/api-db.properties && docker restart antweb_api_1 && sleep 20 && docker logs antweb_api_1 --since 1m 2>&1 | grep "API v4 open"
```

**Production** (after staging is clean, with Brian's yes): steps 1 and 4 with `ssh root@165.232.137.86`, `/root/antweb/` in place of `/root/antweb-next/` and `www.antweb.org` in place of `staging.antweb.org`; no steps 2 and 3. Before step 4, in the Cloudflare console for antweb.org (a settings change: Brian's yes first): the rule that keeps `/v3.1/` out of Under Attack Mode and the API rate rule must also cover the path `/v4/` (add `or starts_with(http.request.uri.path, "/v4/")` to each rule's expression; keep `/v3.1/` in both, its front door and its 410 answers are still read). Check from outside afterwards: `https://www.antweb.org/v4/` answers JSON with `"status": "open"`, not a challenge page. The production smoke run and morning check accept both states.

## One-off data repairs

### Locality codes stored URL-encoded

Found 2026-10-22: until then the specimen upload stored every locality code URL-encoded (`Ahi_<5m` as
`Ahi_%3C5m`, `KM55""805` as `KM55%22%22805`, `MontagnedesFrançais_150` as `MontagnedesFran%E7ais_150`):
1,117 specimens in 67 codes on production (Economo Ant Lab 921 in 18 codes, California Academy of Sciences 196 in
49). The upload now stores codes as written (`docs/flows/specimen-upload.md`, section 3b). The old rows are fixed by:

- **CAS (group 1): nothing to do.** The nightly TaxonWorks upload replaces all CAS specimens every night, so the
  first nightly run after the fix is deployed stores the CAS codes plain. Check the next day (below). A code whose
  original had a character outside ISO-8859-1 (a curly apostrophe, stored as `%3F`) comes back with that character.
- **Every other group (Economo Ant Lab): this repair**, or the group's next upload, whichever comes first. The
  repair decodes the stored codes; it cannot restore a character that was stored as `%3F`.

Run after the code fix is deployed (the repaired codes need the new lookups), staging first, outside 05:00 to
08:00 Pacific and not while the group is uploading. The tool is `tools/data/locality_codes.py` (read its header).

1. Preview (read-only). Lists each stored code with its decoded value, group, specimen count and locality names,
   and marks it `ok`, `merge` (the decoded code already belongs to specimens of the same group and locality name:
   after the repair they share one locality page) or `collision` (the decoded code belongs to another group or
   another locality name, ignoring case and accents as MySQL does: left out of the repair, decide by hand).

```
# ssh root@165.232.136.170   (staging)
cd /root/antweb-next && python3 tools/data/locality_codes.py preview --project /root/antweb-next --out /root/loccode-preview-20261022.tsv
```

   Expect a summary (`N stored codes (per group), N specimens`, counts per status and per group) and one line per
   code. Staging holds production's data as of its last refresh, so the numbers should be close to 67 and 1,117.
   Send the output to Claude before going on if any line says `collision`.

2. Write the repair SQL, leaving out CAS (no database access):

```
# ssh root@165.232.136.170   (staging)
cd /root/antweb-next && python3 tools/data/locality_codes.py sql --preview /root/loccode-preview-20261022.tsv --skip-group 1 --out /root/loccode-repair-20261022.sql
```

   Expect `Repair SQL written ...: N stored codes, N specimens` (Economo: about 18 codes, 921 specimens), the
   codes left out, and the rollback statement.

3. Run it. The script first copies `code, access_group, localitycode` of the affected specimens to
   `specimen_localitycode_bak_20261022` (it stops there with "already exists" if the repair ran before), then
   updates each code in one transaction.

```
# ssh root@165.232.136.170   (staging)
F=/root/antweb-next/etc/db.properties; docker exec -i -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -u "$(sed -n 's/^user=//p' "$F")" ant < /root/loccode-repair-20261022.sql
```

   Expect four small results (a heading line and a value line each; `check_counts` says `counts match`): `backed_up` equal to `expected`, `changed` equal to `expected`, and
   `still_encoded_in_repaired_groups` 0 (or the number of specimens of collisions left out in those groups).
   `backed_up` can be larger than `expected` when a code left out as a collision differs from a repaired one only in
   upper and lower case (MySQL compares them as equal); those extra rows are only copied, not changed.
   If `changed` differs from `expected` the script stops with "Subquery returns more than 1 row" before its
   commit, and nothing is changed. Send the output to Claude; to run it again, first
   `drop table specimen_localitycode_bak_20261022;` (the backup table is made before the transaction).

4. Check: the Integrity Check query `query.do?name=encodedLocalityCodes` lists no Economo codes any more, and a
   repaired code opens its locality page with its specimens, for example `locality.do?code=KM55%22%22805`
   (the code `KM55""805`). Map popups of the group link the old code until the next nightly run rebuilds the maps.

5. Then production: the same three commands with `ssh root@165.232.137.86`, `cd /root/antweb`,
   `--project /root/antweb` and `F=/root/antweb/etc/db.properties`.

Rollback (puts every changed code back, from the backup table). Only before the group uploads again: after an
upload it would put the old encoded codes over the new plain ones.

```
# ssh root@165.232.137.86   (antweb-prod; on staging use /root/antweb-next/etc/db.properties)
F=/root/antweb/etc/db.properties; docker exec -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -u "$(sed -n 's/^user=//p' "$F")" ant -e "update specimen s join specimen_localitycode_bak_20261022 b on b.code = s.code and b.access_group = s.access_group set s.localitycode = b.localitycode;"
```

The day after the deploy, check CAS: `query.do?name=encodedLocalityCodes` (or the Integrity Check) should list no
California Academy of Sciences codes once a nightly TaxonWorks upload has run (`taxonworksNightly.log`). Keep the
backup table until the codes have been checked; drop it later (`drop table specimen_localitycode_bak_20261022;`).

### Renaming a country

Brian Fisher, 2026-11-10: AntWeb takes the current country names (Swaziland: Eswatini; Macedonia: North Macedonia; Cape
Verde: Cabo Verde; Czech Republic: Czechia; Ivory Coast: Côte d'Ivoire; Democratic Republic of Congo: Democratic
Republic of the Congo; Turkey: Türkiye). A country's name is kept in more places than its own row: its states, the
specimens, the curators assigned to it, its page text and two count tables. The tool `tools/place/country_rename.py`
(read its header) renames all of them in one transaction, keeps the country's id, and keeps the old name as a
not-valid row that points to the new one, so uploads that write the old name are stored under the new one. Edit
Geolocale's Name field renames the row, its states, its old names, the curators and the page text, but not the
specimens (the country page then shows none) and it keeps no row for the old name: use the tool for a country.

Staging first. Not while an upload or the daily update runs (the tool asks AntWeb and stops), and outside 05:00 to
08:00 Pacific.

The tool is fetched into its own folder, outside AntWeb's checkout (`<commit>`: the commit of the tool to use; the
reports of every run go into the same folder). It finds the project by itself: `/root/antweb` where that is a real
folder with `etc/db.properties` (production), otherwise `/root/antweb-next` (staging, where `/root/antweb` is a link).

1. Report (read-only). For each rename: what was found, and every table with the rows it would change.

```
# ssh root@165.232.136.170   (staging)
mkdir -p /root/antweb-country-rename && curl -fsSL -o /root/antweb-country-rename/country_rename.py https://raw.githubusercontent.com/calacademy-research/antweb/<commit>/tools/place/country_rename.py && python3 /root/antweb-country-rename/country_rename.py
```

   Expect `Renames: 7; possible: 7; specimens that change: N`, then per country one line that says what happens to
   its row (it takes the new name and a row is added for the old name, or it swaps names with the row AntWeb already
   has for the new name) and one line per table. `NOT RENAMED: <why>` means nothing is done for that country (a state
   of the same name under both names, page text under the new name, both names valid): send the output to Claude.
   A note `copy the folder web/speciesList/...` means the country page has an author image stored under the old name.
   The same text is in `/root/antweb-country-rename/<date>-<time>/report.txt`, the numbers in `counts.csv`.

2. Apply. One country first on staging (`--only "Ivory Coast"`: the first valid country with an apostrophe), then all.

```
# ssh root@165.232.136.170   (staging)
python3 /root/antweb-country-rename/country_rename.py --apply --only "Ivory Coast"
```

   Expect the report again, then `Applied. Record and backup tables: country_rename_backup_<date>_<time> and ...`,
   the rollback command, and `Check after the change: ... 0 (as expected)`. If it prints `Nothing changed`, nothing
   was changed (AntWeb busy, an upload ran in between, or the database refused a statement): read the reason.

3. Reload AntWeb's memory at once: sign in as an administrator, open `technical.do`, "Reload the in-memory lists":
   "countries and adm1s (geolocales)" (about 12 seconds), then "logins". Until then the country page counts no
   specimens and an upload stores the name AntWeb has in memory; if an upload did run in between, run step 2 again:
   it finds the rename done and carries the specimens still under the old name.

4. Check: `country.do?name=<new name>` shows the country with its specimens, species list and page text;
   `countries.do` lists the new name; `country.do?name=<old name>` goes to the new name's page (before the
   old-names change of 2026-11-10 is deployed: "This location is Invalid" with a link to the new name); Advanced
   Search by the new country finds the specimens; the species lists of its states open.
   The Not curated column and the totals are counted again by the next daily update; the maps' titles by set 5.

5. Then production: the same commands with `ssh root@165.232.137.86`.

Rollback (puts back every name of the run, from its tables; a specimen only when it still has the new name), then
reload AntWeb's memory as in step 3:

```
# ssh root@165.232.137.86   (antweb-prod; the same on staging)
python3 /root/antweb-country-rename/country_rename.py --rollback country_rename_backup_<date>_<time>
```

Another country later: `--rename "Old name=New name"` (with `--only "Old name"`). Keep the tables
`country_rename_backup_*` until the names have been checked; an administrator drops them later.

### Orphan photos

Orphan photos are photos whose specimen code has no specimen record, so they show on no page (`orphanedImages.do`
lists them). Curators decided, code by code, to delete them (a duplicate) or to move them to the code of the right
specimen. The tool `tools/data/orphan_photos.py` (read its header) carries out a decisions file: for the CAS list of
2026-10 that is `tools/data/orphan_photos_cas_2026-10.tsv` (17 codes to delete, 11 to move; the other 25 codes of
the list stay as they are). The other groups' lists get their own decisions file and the same commands:
casent0005505 (refused on production 2026-10-28: Michele had uploaded mcz1603635w with the same photos at full size) is in `tools/data/orphan_photos_cas_2026-10b.tsv` as a `merge`, run with `--tag c`. EcoFoG's is `tools/data/orphan_photos_ecofog_2026-10.tsv` (Jerome Orivel's answers of 2026-10-28: 147 duplicates
to delete, 25 of them uploaded under the CAS account in 2018-10, so group 1 for those; preview expects
`Accepted: 148 codes to delete` (147 plus the merge's profile) and `1 to move`). Jerome uploads the records of 26 more codes himself; their photos then show and
need nothing. ecofog-hc-0002 (same specimen as ecofog-hc-0002-01, the same photos) is a `merge`: the target has a
profile photo already, so the code's profile is deleted and its head and dorsal photos are moved (preview: `MERGE into
ecofog-hc-0002-01`). A `merge` line works like `move` for a target that has photos: shots the target has are deleted
as duplicates, the others moved; nothing of the target changes.

What it changes: the photo rows (`image`, with their `group_image` and `image_like` rows) and the files in
`/mnt/antweb/images/<code>/` (the four sizes thumbview, low, med, high and the original .tif or .jpg). A moved photo
gets the target's name in every size (`casent0005505_h_1_high.jpg` becomes `mcz1603635w_h_1_high.jpg`, the original
`CASENT0005505_H_1.tif` becomes `MCZ1603635W_H_1.tif`). The upload history (`image_uploaded`) is kept as it is. The
target's specimen page shows the photos at once; taxon, place and home page image numbers follow at the next nightly
run (set 4).

It refuses a code whose state differs from the decision: a code to delete that has a specimen record now, a target
with no record or with photos already, photos of another group. Refused codes are left alone by every step.

Staging's `/mnt/antweb` is a plain folder that most likely does not hold these photos: there the preview says "no
files found" and only the rows change. That is expected and still tests the database part.

Run outside 05:00 to 08:00 Pacific (the nightly run). The tool must be in the checkout (deployed to the server).

1. Preview (read-only). One block per code: `DELETE`, `MOVE to <code>`, `REFUSED (...)` with the reason, or
   `NOTHING TO DO`; its rows (shots and image ids) and its files. Add `--files` to list every file.

```
# ssh root@165.232.136.170   (staging)
cd /root/antweb-next && python3 tools/data/orphan_photos.py preview --project /root/antweb-next --decisions tools/data/orphan_photos_cas_2026-10.tsv
```

   Expect `Accepted: 17 codes to delete (72 rows), 11 to move (45 rows)` (the numbers of the list of 2026-10-24) and no
   `REFUSED`. Send the output to Claude before going on if a code is refused or the numbers differ.

2. Backup. Copies every file that will change to `/mnt/backup/archive/orphan_photos_<date>/images/<code>/` and the
   rows to tables `orphan_photos_bak_<date>_image`, `_group_image`, `_image_like`, `_image_uploaded`, `_specimen`
   (also as TSV files in the `db/` folder next to the images); checks every file size and row count.

```
# ssh root@165.232.136.170   (staging)
cd /root/antweb-next && python3 tools/data/orphan_photos.py backup --project /root/antweb-next --decisions tools/data/orphan_photos_cas_2026-10.tsv
```

   Expect four small checks that each say `ok` (`image_rows 117`, `group_image_rows`, `image_like_rows`,
   `specimen_rows 11`), one `copied` line per file, and `Backup done: ... Manifest: .../manifest.json`.

3. Run. It only starts with a backup of the same photos made in the last 24 hours, shows the SQL, and asks you to
   type `yes`. The rows change in one transaction: a count that differs stops it before the commit, and nothing
   changes. Then the files are deleted or renamed (log: `run.log` in the backup folder). If a file fails, run the
   same command again: it only finishes the files.

```
# ssh root@165.232.136.170   (staging)
cd /root/antweb-next && python3 tools/data/orphan_photos.py run --project /root/antweb-next --decisions tools/data/orphan_photos_cas_2026-10.tsv
```

   Expect the check lines with `ok`, `committed`, one line per file (`deleted ...`, `moved ... -> ...`) and
   `Done: 17 codes deleted, 11 moved`.

4. Check one moved code and one deleted code. The first query should list 4 rows of
   `mcz1603635w` and 4 of `mcz-ent00021675`, none of the old codes; the second `image_count` 4 for both.

```
# ssh root@165.232.136.170   (staging)
F=/root/antweb-next/etc/db.properties; docker exec -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -u "$(sed -n 's/^user=//p' "$F")" ant -e "select image_of_id, shot_type, shot_number from image where image_of_id in ('casent0005505', 'mcz1603635w', 'mczent00021675', 'mcz-ent00021675', 'anic32-066597') order by 1, 2, 3; select code, image_count from specimen where code in ('mcz1603635w', 'mcz-ent00021675');"
ls /mnt/antweb/images/mcz1603635w/ /mnt/antweb/images/anic32-066597/
```

   On staging `ls` most likely says "No such file or directory" for both (no files there). Then open
   https://staging.antweb.org/specimen.do?code=mcz1603635w (the photo boxes show; the pictures themselves only where
   the files exist) and https://staging.antweb.org/orphanedImages.do (none of the 28 codes listed).

5. Then production: the same four blocks with `ssh root@165.232.137.86`, `cd /root/antweb`, `--project /root/antweb`
   and `F=/root/antweb/etc/db.properties`. On production `ls` should list the files of `mcz1603635w` (four sizes per photo and the originals) and say
   "No such file or directory" for `anic32-066597`, and https://www.antweb.org/specimen.do?code=mcz1603635w shows
   the four photos.

Rollback (puts the rows and files back from the backup; the newest backup of the decisions file is used):

```
# ssh root@165.232.137.86   (antweb-prod; on staging: cd /root/antweb-next and --project /root/antweb-next)
cd /root/antweb && python3 tools/data/orphan_photos.py rollback --project /root/antweb --decisions tools/data/orphan_photos_cas_2026-10.tsv
```

   It stops before its commit if an image id was taken by a new upload or a moved row changed since; send the output
   to Claude then. To start again after a backup that stopped half-way, or for a second backup on the same day, add
   `--tag b` to backup, run and rollback (the folder and tables get `_b`). Keep the backup folder and tables until the
   curator has checked the pages; drop the tables later (`drop table orphan_photos_bak_<date>_image, ...`).

### Indet form

Brian Fisher, 2026-10-28: a specimen identified only to genus has one name, `Pheidole (indet)` (in parentheses, so
it sorts first and is never read as a species epithet). Uploads file `indet`, `Indet`, `indet.` and `undet` that way
since 2026-10-28; older uploads left names such as `myrmicinaepheidole indet` next to `myrmicinaepheidole (indet)`.
The tool `tools/data/indet_form.py` (read its header) renames the old form in every table that keys on the name:
taxon, specimen, proj_taxon, geolocale_taxon, bioregion_taxon, museum_taxon, taxon_country, taxon_set_parked,
object_map, the description tables, taxon_prop, favorite_images, similar_species and the dispute tables. Where the
`(indet)` name exists already the two merge: in the taxon and list tables the old row is a duplicate and is deleted
(counts follow at the nightly run); in the other tables a clash stops the run (preview says `REFUSED`).

Two-word `<g> sp.` and `<g> sp` (any case) are indet too and become `<g> (indet)` (Brian Fisher, 2026-10-30;
exactly two words). A morphospecies is never renamed: `<g> sp 1`, `<g> sp-1`, `<g> sp. A`.

Three-word names (Brian Fisher, 2026-10-29; a specimen counts at each rank it is identified to, and no further; the
same rules as the upload, `UploadUtil.indetColumns`; "indet" is indet, undet, `(indet)` or sp.):

- `<g> indet <x>` becomes `<g> (indet)`: species indet, identified only to genus, the subspecies value dropped
  (`myrmicinaeocymyrmex indet karooicus`, SAM group 66, becomes `myrmicinaeocymyrmex (indet)`, merged into it).
- `<g> <sp> indet` becomes `<g> <sp>`: identified to species (`ectatomminaegnamptogenys striatula-complex indet`,
  UTIC group 12, becomes `ectatomminaegnamptogenys striatula-complex`). Where that taxon does not exist yet the old
  taxon row is renamed. Its status is what an upload gives the name: `morphotaxon` for a morphospecies name (a digit,
  `-`, `_`, `( )` or `.`, as striatula-complex), otherwise the old status, except `indetermined` (given only for the
  word indet), which becomes `unrecognized`. Preview shows each name's status old -> new.

Renamed taxon and specimen rows get subspecies null (three-word names) and taxon rank `species`. Names of four words
or more are only listed ("Not handled"). The upload files these lines the same way since 2026-10-29 and lists them
under "Name corrected" (docs/flows/specimen-upload.md), so the next upload of the group does not bring them back.
History is not changed: specimen_name_update, the log_detail tables and
`specimen.original_taxon_name` (the name as uploaded, so `x indet` stays there).

Every step refuses on production without `--production`. Run outside 05:00 to 08:00 Pacific. Staging first.

1. Preview (read-only: select statements only). Per table: rows with an old name, rows that clash, rows deleted
   (merge) or REFUSED; then the names old -> new with their taxon and specimen counts and the status the renamed
   rows get (every three-word name; two-word names up to 25, `--all` for every name). On production (2026-10-29)
   expect:

```
  ectatomminaegnamptogenys striatula-complex indet -> ectatomminaegnamptogenys striatula-complex: 1 taxon, 6 specimens; status indetermined -> morphotaxon
  myrmicinaeocymyrmex indet karooicus -> myrmicinaeocymyrmex (indet): 1 taxon, 1 specimens [+ if that taxon exists]; status indetermined -> indetermined
```


```
# ssh root@165.232.136.170   (staging)
cd /root/antweb-next && python3 tools/data/indet_form.py preview --project /root/antweb-next
```

   Send the output to Claude before going on.

2. Run. Backs up every row with an old or new name to tables `indet_form_bak_<date>_<table>` (and the names to
   `indet_form_bak_<date>_names`), checks each copy, asks for `yes`, then renames in one transaction: a count that
   differs stops it before the commit. Then restart the app so its name cache sees the change.

```
# ssh root@165.232.136.170   (staging)
cd /root/antweb-next && python3 tools/data/indet_form.py run --project /root/antweb-next
docker restart antweb_antweb_1
```

   Expect check lines that say `ok`, `committed`, and `Done: N names renamed`. The preview run again
   says `Names in the old form: 0`.

3. Production: the same with `ssh root@165.232.137.86`, `cd /root/antweb`, `--project /root/antweb --production`.

Rollback (one transaction; refuses when rows with these names changed since the run, for example by an upload;
`--force` to go on anyway):

```
# ssh root@165.232.136.170   (staging; on production cd /root/antweb, --project /root/antweb --production)
cd /root/antweb-next && python3 tools/data/indet_form.py rollback --project /root/antweb-next --date YYYYMMDD
docker restart antweb_antweb_1
```

### Islands that are their own country

Brian Fisher, 2026-11-11: "An oceanic island or archipelago with its own ant fauna is its own country in AntWeb. Its
specimens never count toward the political parent." This round Hawaii (was filed under United States) and Galapagos
Islands (Ecuador); the rule and what the upload does: docs/flows/places.md, "Islands that are their own country". The
tool `tools/place/island_countries.py` (read its header) brings the specimens already stored to the new form once:
`specimen.country` = the island's name where `specimen.island_country` names a valid place flagged as an island. It
also gives the place row "Rodrigues" of Mauritius its valid name. Production on 2026-11-11: 763 specimens of Galapagos
Islands under Ecuador (3 groups, 697 of CAS) and 248 of Hawaii under United States (8 groups, 174 of CAS).

**Order, and why.** (1) Report with the code as it is, to see the islands' bounding boxes and the old state names
the new upload rule reads. (2) Deploy the code. (3) `--apply`. (4) Reload the places. (5) Build the lists and numbers
again, or wait for the daily update, **and reload the places once more when the sets were run by hand**. (6) Checks.
The code goes first because the CAS TaxonWorks upload loads every CAS specimen again each morning: with the old code
it would put the CAS specimens back under the parent. Staging first; on production after 08:15 Pacific and not while
an upload is running (the tool asks AntWeb and stops if one is, or if AntWeb does not answer).

Staging, 2026-11-11: done. 1,011 specimens moved (backup `island_countries_backup_20261111_1710`); sets 2 and 4 and
the list totals run by hand; the four pages equal their lists; Galapagos Islands Endemic 10; the end-to-end run clean.
The Galapagos Islands box was widened on production and staging to `-92.05, -1.4101, -89.2402, 1.70`; 12 specimens
stay outside it (6 at -1.677, -79.645 and 6 at -0.5, -88.0): real data errors, red-flagged at their next upload.

1. Report (read-only: select statements only; it writes its files to a dated folder under
   `/root/antweb-island-countries/`). On staging the code is deployed (since 2026-11-11), so the tool runs from the
   project checkout:

```
# ssh root@165.232.136.170   (staging)
python3 /root/antweb-next/tools/place/island_countries.py --project /root/antweb-next
```

   **On production before the merge** the tool is not in the checkout yet. It is taken from the pull request's branch
   into git's FETCH_HEAD (this changes no file in the checkout), copied to `/root/antweb-island-countries/`, and run
   only if its SHA-256 is the one of the reviewed file, pinned in the command (the pattern of "Drop the old unused
   tables"; `pull/<number>/head` in place of the branch name fetches the same commit once the pull request exists):

```
# ssh root@165.232.137.86   (antweb-prod)
T=/root/antweb-island-countries/island_countries.py; mkdir -p /root/antweb-island-countries && git -C /root/antweb fetch -q origin feat/island-countries && git -C /root/antweb show FETCH_HEAD:tools/place/island_countries.py > "$T" && echo "881cbad727c50db0084373cd7675b8c57d16ff6cd5c07b402257eaaf1d63333a  $T" | sha256sum -c && python3 "$T" --project /root/antweb
```

   Expect `/root/antweb-island-countries/island_countries.py: OK` first (the file is the reviewed one), then the
   report. `FAILED` means the file on GitHub is not the reviewed one: nothing was run; stop and tell Claude. (The
   hash is that of `tools/place/island_countries.py` in the repository; `tests/unit/test_island_countries.py` fails
   when the two differ.) After the merge production runs the tool from its checkout, as staging does.

   Expect "Islands (valid places flagged as islands): Galapagos Islands, Hawaii"; for each island its specimens "to
   move" by present country and group; "region and subregion they get"; "bounding box used at upload: ...; specimens
   with coordinates outside it: N"; under "Old names": "Rodrigues of Mauritius -> the country Rodrigues: ..."; the
   list "Old state names that file an upload's record under a country"; the two lists for a curator; and last "Report
   only: nothing was changed." Send the output to Claude before going on.

   **Stop if specimens lie outside an island's bounding box** and they are not known data errors (`outside_box.csv`
   lists them): from the deploy on, the upload checks an island's specimen against the island's own box (before: the
   parent's) and red-flags those specimens at their next upload. An administrator corrects the island's box first
   (Edit Geolocale, "bounding box fixed"), then the report again. On production 12 are expected, the data errors named
   above.

   **Stop if the list of old state names holds a row marked "NOT EXPECTED".** The new upload files a record under a
   country when its adm1 is, in its country, an old name whose valid name is a valid country and not a state of that
   country. This round expects exactly: Oahu of United States -> Hawaii (row 1017), Galapagos and Galápagos of Ecuador
   -> Galapagos Islands (rows 620 and 2394), and, after step 3, Rodrigues of Mauritius -> Rodrigues (row 691). Any
   other row would move that state's records to another country at their next upload: Brian decides about the row
   (Geolocale Manager) before the code is deployed. The same rows, straight from the database:

```
# ssh root@165.232.136.170   (staging)
F=/root/antweb-next/etc/db.properties; docker exec -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -u "$(sed -n 's/^user=//p' "$F")" ant -e "select a.id, a.name, a.parent, a.valid_name from geolocale a join geolocale c on c.georank = 'country' and c.is_valid = 1 and c.name = a.valid_name where a.georank = 'adm1' and coalesce(a.is_valid, 0) = 0 and a.valid_name <> a.parent and not exists (select 1 from geolocale b where b.georank = 'adm1' and b.parent = a.parent and b.name = a.valid_name and b.is_valid = 1);"
```

   Expect three rows, ids 620, 1017 and 2394 (staging, 2026-11-11, before the apply); after step 3 also 691.

2. Deploy the code (Claude pushes it to staging; on production the merge deploys it). Wait until the site answers
   again (2 to 4 minutes), then check that the United States page says "Hawaii has its own page and is not counted
   here." (https://staging.antweb.org/country.do?name=United+States).

3. Apply. The tool asks AntWeb whether an upload or the daily update is running, writes the backup tables
   `island_countries_backup_<date>_<time>` (every specimen it changes with its old country, region and subregion) and
   `..._geolocale` (the Rodrigues row), compares the backup with the report's count, and changes everything in one
   transaction.

```
# ssh root@165.232.136.170   (staging)
python3 /root/antweb-next/tools/place/island_countries.py --project /root/antweb-next --apply
```

   Expect "Applied. Backup tables: island_countries_backup_... and ..._geolocale.", "Specimens changed: N." (N = the
   report's "Specimens to move in all"), "Old-name rows changed: 1." (the number the update changed, read back; a line
   "LEFT AS IT IS: Rodrigues of Mauritius ..." under it means the row was edited between the report and the update and
   was not set: look at the row, then the report again), the rollback command with the table's name, and
   "Check after the change: specimens still to move or old-name rows not set: 0 (as expected)". Keep the name of
   the backup table. "Nothing changed: AntWeb says "busy ..."": an upload or the daily update is running; run it again
   later. "Nothing changed: AntWeb did not say ...": AntWeb is down or starting; run it again when the site answers
   (`--even-if-busy` goes on without asking: only when AntWeb is stopped on purpose). Run twice it says "Nothing to
   change." and writes no table.

4. Reload the places AntWeb keeps in memory, so the upload knows the Rodrigues row's valid name: sign in as an
   administrator and open `util.do?action=reloadAntwebMgr&name=geolocale` (the Technical page's "Reload the in-memory
   lists", "countries and adm1s (geolocales)"; a restart of AntWeb does the same). Then the report or the query of
   step 1 again: the old state names now include Rodrigues of Mauritius -> Rodrigues (row 691), and nothing else new.

5. The lists and numbers. The species lists of the islands and their parents, Endemic and Introduced, the specimen
   and image numbers and the maps are built again by the next daily update (05:00); until then the pages show
   yesterday's numbers and the count check (`countCheck.do`) reports the two parents and the two islands as different.
   The daily update reloads the places at its end (set 5), so the next morning the pages show the new numbers.
   To have them the same day, an administrator runs in the browser, one after the other and each to its end:
   `utilData.do?action=set2` (lists from specimens, counts, endemic and introduced; about 45 minutes),
   `utilData.do?action=set4` (images, Not curated, imaging progress; about 15 minutes),
   `utilData.do?action=placeViewTotals&param=all` (the totals of the lists), and then **reloads the places again**:
   `util.do?action=reloadAntwebMgr&name=geolocale`. The pages read their numbers from the places held in memory:
   without that last reload they show the old ones although the database has the new (staging, 2026-11-11: the
   Galapagos Islands page said Endemic 0 after set 2 had set the flags, until the reload).

6. Checks, after step 5 (with its reload) or the next daily update.

```
# ssh root@165.232.136.170   (staging)
python3 /root/antweb-next/tools/place/island_countries.py --project /root/antweb-next
```

   Expect for each island "to move: 0" and "already with country <island>" = its specimens; and under "Rows of a
   parent's list that come from specimens only on the island": "none" (the island-only species have left the lists of
   United States and Ecuador). The list above it, "For a curator", names the species that stay on the parent's list
   because a curator, AntCat or another source put them there (`parent_list_rows.csv` in the folder the last line
   names): Brian or a curator decides about those; nothing is deleted.

```
# ssh root@165.232.136.170   (staging)
F=/root/antweb-next/etc/db.properties; docker exec -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -u "$(sed -n 's/^user=//p' "$F")" ant -e "select country, island_country, count(*) from specimen where island_country in ('Hawaii', 'Galapagos Islands') or country in ('Hawaii', 'Galapagos Islands') group by country, island_country; select name, endemic_species_count, specimen_count from geolocale where name in ('Hawaii', 'Galapagos Islands', 'United States', 'Ecuador') and georank = 'country' and is_valid = 1;"
```

   Expect two lines of specimens, Hawaii / Hawaii and Galapagos Islands / Galapagos Islands (no line with United
   States or Ecuador), and for Galapagos Islands an endemic count above 0.

```
# ssh root@165.232.136.170   (staging)
python3 /root/antweb-next/tools/export/specimen_extract.py --countries "United States"
```

   Expect in its text "Islands of these countries that are their own country in AntWeb, NOT in this file: Hawaii", and
   no Hawaii line in the counts per country. Then in the browser: the Hawaii and Galapagos Islands pages (specimens,
   species, Endemic), a Hawaii specimen's page (one line "Island: Hawaii", no United States), `countCheck.do` (no new
   real difference), and the end-to-end tests (`tests/e2e/test_island_countries.py`: none skipped any more).

7. Production: the same six steps with `ssh root@165.232.137.86` and `/root/antweb` in place of `/root/antweb-next`
   (the tool: `python3 /root/antweb/tools/place/island_countries.py --project /root/antweb`). Step 1's report is run
   before the merge with its own command above (fetched and checked against the pinned SHA-256); step 2 is the merge;
   from step 3 on the tool is in the checkout.

Rollback. First the code, then the specimens and the Rodrigues row; both before the next 05:00 (with the new code
live the CAS upload would move the CAS specimens again; with the old code live it files them under the parent by
itself, and the tool is still needed for the other groups' specimens). The revert takes the tool out of the checkout,
so keep a copy outside it first:

```
# ssh root@165.232.136.170   (staging; on production ssh root@165.232.137.86 and /root/antweb)
install -D -m 600 /root/antweb-next/tools/place/island_countries.py /root/antweb-island-countries/island_countries.py && sha256sum /root/antweb-island-countries/island_countries.py
```

   Expect one line with the file's SHA-256 and its path (on production the same hash as in step 1). Then Claude
   reverts the pull request (it deploys by itself; wait until the site answers again). Then the data: a specimen only
   while it still has the values the tool gave it, the Rodrigues row only when the tool changed it and its valid name
   is still the tool's; the tables stay.

```
# ssh root@165.232.136.170   (staging; on production ssh root@165.232.137.86 and /root/antweb)
python3 /root/antweb-island-countries/island_countries.py --project /root/antweb-next --rollback island_countries_backup_<date>_<time>
```

   Expect "Rolled back: N of the N specimens of island_countries_backup_... have their old country again." and "Old-name
   row Rodrigues of Mauritius (id 691): its old valid name is back" ("LEFT AS IT IS" when an administrator changed the
   row since, "this tool did not change it at the apply" when the apply had left it: it is then not touched). Then
   reload the places (step 4) and let the daily update (or step 5, with its reload at the end) build the lists and
   numbers again.

### Places from coordinates (daily place step)

Decided by Brian 2026-11-16 (Claude Doc "Places from coordinates: proposal"): a specimen with coordinates gets the
country and state its coordinates fall in; the curator's value is kept in `specimen.adm1_verbatim`; one week of
reports before anything is applied. Step 1, report mode: `tools/place/place_daily.py` runs
`tools/place/place_corrections.py` (read-only) for every group every morning and keeps its proposals in the table
`place_update`. It never writes to `specimen`. Log: `journalctl -t place-daily`; working folders
`/root/antweb-place-fix/daily/<date>` (14 kept).

Install, staging first (the table, a dry run, a real run, the rows). Not while an upload or data job runs
(`jobStatus.do`) and not 05:00 to 08:15: the file's ALTER needs a moment's lock on `specimen` (capped at 5 s).

```
# ssh root@165.232.136.170   (staging: /root/antweb-next and its etc/db.properties)
F=/root/antweb-next/etc/db.properties; docker exec -i -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -u "$(sed -n 's/^user=//p' "$F")" ant < /root/antweb-next/db/upgrade/9.4.0/2026-11-16-place-update.sql
python3 /root/antweb-next/tools/place/place_daily.py --dry-run
python3 /root/antweb-next/tools/place/place_daily.py
```

Production (the same three, from /root/antweb), then the cron line (09:10 daily):

```
install -m 644 /root/antweb/tools/place/antweb-place-daily.cron /etc/cron.d/antweb-place-daily && grep -v '^#' /etc/cron.d/antweb-place-daily
```

Read a day's report by collection:

```
# ssh root@165.232.137.86
F=/root/antweb/etc/db.properties; docker exec -e MYSQL_PWD="$(sed -n 's/^password=//p' "$F")" antweb_mysql_1 mysql -u "$(sed -n 's/^user=//p' "$F")" ant -e "select upload_group, field, count(*) n from place_update where run_date = curdate() group by upload_group, field order by n desc limit 30;"
```

Every run writes one line to `journalctl -t place-daily`, "place-daily report: ..." or "place-daily FAILED: ...".
Stop it: `rm /etc/cron.d/antweb-place-daily`.

**Step 2, apply mode (built 2026-11-19; switched on only with Brian's yes, after the week of reports).** `--mode apply`
loads the report rows as before, then writes the safe state proposals to `specimen.adm1` (the uploaded value goes to
`adm1_verbatim`): states only (never a country), no other state within the stated error, the country not in
`tools/place/place_daily_skip.txt` (the United Kingdom, French Guiana and three more: see the file), the proposed
name a valid state, the specimen unchanged since the report, the stored state empty or not a valid state, and the
point inside AntWeb's own box of the proposed state (2026-11-25: the first run wrote 81 specimens wrongly from an old
and a mislabeled boundary file; they were corrected the next morning from `place_fix_20261125`). At most 5,000 a run (more: nothing applied, the run says
"apply REFUSED"); once a day. Backup table `place_apply_bak_<yyyymmdd>`; the written rows are in `place_update` (mode
apply). The journal line ends "applied N states (backup ...); left out: <reasons and counts>". Try it first:

```
# ssh root@165.232.136.170, then on production after a good staging day (ssh root@165.232.137.86, /root/antweb)
python3 /root/antweb-next/tools/place/place_daily.py --mode apply --dry-run
```

Switching on (Brian's yes 2026-11-24, after the production dry run: 21,030 states; Fiji and Belize were held in the
skip list for the first run and released the same day, once their boundary files were checked). The cron file in the repository runs `--mode apply`. Two steps on production, in this order:

```
# ssh root@165.232.137.86
# 1. the backlog, once, by hand: more than the daily 5,000, so the limit is raised for this run only
python3 /root/antweb/tools/place/place_daily.py --mode apply --max-apply 20000
# 2. only after its journal line says "applied N states (backup place_apply_bak_<date>)": the cron file
install -m 644 /root/antweb/tools/place/antweb-place-daily.cron /etc/cron.d/antweb-place-daily && grep -v '^#' /etc/cron.d/antweb-place-daily
```

The Academy's specimens are loaded again from TaxonWorks every morning at 05:00, so a state written on one of them is
written again at 09:10 each day until TaxonWorks has it (the load file for TaxonWorks is the lasting fix). Watch the
journal line of the first mornings: if the daily count does not fall under a few hundred, look at which group it is.
A journal line "place-daily FAILED: ... apply REFUSED: N changes, over the limit of 5,000; nothing applied" means a
day brought more than 5,000 new state proposals (a large upload with blank states, or a new boundary file). Nothing was
written and the report rows are there. Read which collection it is (the query above, by `upload_group`); when the
proposals are right, run that day by hand once with `--mode apply --max-apply N`; when they are not, add the country to
`tools/place/place_daily_skip.txt` in a PR. When neither fits (several countries, or right and wrong mixed in one), go
back to report mode with the line below until it is sorted out. Until one of the three, every morning refuses again.

Back to report mode, the fast way (no merge needed): `sed -i 's#place_daily.py --mode apply >/dev/null#place_daily.py >/dev/null#' /etc/cron.d/antweb-place-daily && grep -v '^#' /etc/cron.d/antweb-place-daily`. Put back one day's apply run: first back to report mode
(else the next morning writes the same states again), then
`python3 /root/antweb/tools/place/place_daily.py --rollback 2026-11-24` (the date of the run). It puts back only the
specimens that still have the state that run wrote; a later upload or edit stays; the journal line says how many were
put back and how many kept (counted by the rollback itself, in its transaction); `--dry-run` shows the counts as they stand before it. Roll back the newest apply
run first. A rollback that would put nothing back (no apply run that day, rolled back already, every specimen changed since,
or older than 60 days) or whose backup table is missing is refused. A skip file that cannot be read stops the apply and its dry run
("apply refused"). A failed apply run leaves its backup table `place_apply_bak_<yyyymmdd>` (made before the
transaction) and a rerun the same day stops at it: check `select count(*) from place_update where run_date = '<date>'
and mode = 'apply'` is 0 (no apply rows at all that day), then `DROP TABLE place_apply_bak_<yyyymmdd>` and rerun. An upload deletes and re-inserts its specimens, so `adm1_verbatim` is empty again
after it. The next daily update
recounts the places. Remove it: also `DROP TABLE place_update` (reports only) and
`ALTER TABLE specimen DROP COLUMN adm1_verbatim` (empty until the apply mode).

## One-off image exports

### Pheidole major-worker heads for Jack Longino (2026-10-27)

Jack sent a list of 1,517 Pheidole species in 41 clades (`tools/data/pheidole_clades_longino_2026-10-27.csv`). The
tool `tools/export/pheidole_major_heads.py` (read its header) finds the head images (shot type h) of major workers
(caste `worker`, subcaste `major/soldier`, the site's own major/soldier filter) of each species and writes, per
clade, a folder with the medium-size images named `<clade>_<Genus_species>_<specimen code>.jpg`, an `index.csv`
and a contact sheet PDF (4 x 6 tiles per page), then one zip per clade. `index.csv` (all clades: specimen code,
country, adm1, collection code, locality, photographer, image and specimen links) and `not_found.csv` (species with
no AntWeb name or no major-worker head image, with the reason and close AntWeb names) go with the zips.

It runs on staging (a copy of production's data as of its last refresh), reads the database once, and downloads
the images from static.antweb.org, 4 at a time. It uses only the server's own python3; nothing is installed and no
tracked file changes. Run it outside 05:00 to 08:00 Pacific (staging has 4 GB and the nightly run is heavy then);
the database query is at the start, the downloads after it do not touch the database.

1. Get the tool and Jack's list (expect `1518 ... .csv`: 1,517 species plus the header line).

```
# ssh root@165.232.136.170   (staging)
mkdir -p /root/pheidole_tool/tools/export /root/pheidole_tool/tools/data && cd /root/pheidole_tool && B=https://raw.githubusercontent.com/calacademy-research/antweb/refs/heads/tools/pheidole-export && curl -fsS -o tools/export/pheidole_major_heads.py $B/tools/export/pheidole_major_heads.py && curl -fsS -o tools/data/pheidole_clades_longino_2026-10-27.csv $B/tools/data/pheidole_clades_longino_2026-10-27.csv && wc -l tools/data/*.csv
```

2. Dry run: queries the database, writes `index.csv` and `not_found.csv`, prints a table per clade (species
   listed, species with no AntWeb name, species with images, images) and the size estimate and free disk. Nothing
   is downloaded. Send the output to Claude before going on. If it says "NOT ENOUGH" disk, or that no sample image
   answered, stop there.

```
# ssh root@165.232.136.170   (staging)
cd /root/pheidole_tool && nice python3 tools/export/pheidole_major_heads.py --dry-run
```

   Optional: `--max-per-species 5` limits each species to 5 specimens (add it to steps 2 and 3).

3. Full run, in the background so a closed terminal does not stop it. Check progress with the `tail` line as often
   as you like; it ends with `zips: ...` and `done`. If it stops or the server reboots, run the same command
   again: images already on disk are kept, failed ones are tried again. On a later day add
   `--out /root/pheidole_export_<first day>` (see `ls -d /root/pheidole_export_*`), or it starts a new folder.

```
# ssh root@165.232.136.170   (staging)
cd /root/pheidole_tool && nohup nice -n 10 python3 tools/export/pheidole_major_heads.py > /root/pheidole_export.log 2>&1 &
sleep 60; tail -5 /root/pheidole_export.log
```

4. Check the result: one zip per clade that has images, plus `index.csv` and `not_found.csv`. A
   `download_failures.csv` in the export folder lists images that could not be fetched (run step 3 again).

```
# ssh root@165.232.136.170   (staging)
ls -lh /root/pheidole_export_*/zips/ ; ls /root/pheidole_export_*/download_failures.csv 2>/dev/null
```

5. Copy the zips to the Mac (in Terminal on the Mac, not on the server). They land in `Downloads/pheidole_export`.

```
# on the Mac
mkdir -p ~/Downloads/pheidole_export && scp 'root@165.232.136.170:/root/pheidole_export_*/zips/*' ~/Downloads/pheidole_export/
```

6. Put the folder in Dropbox and share the link with Jack (the zips, `index.csv` and `not_found.csv`).

7. When Jack has the files, free the staging disk:

```
# ssh root@165.232.136.170   (staging)
rm -r /root/pheidole_export_* /root/pheidole_tool /root/pheidole_export.log
```

## Emergencies

### Site down

1. Is it everyone? Check https://www.antweb.org/ and https://www.antweb.org/v3.1/ in a browser. A Cloudflare error page (520 to 526) means Cloudflare cannot get a good answer from the droplet; Caddy's "Not found" or a 502 from Caddy means Caddy is up but the application is not.
2. On the droplet:

```
# ssh root@165.232.137.86   (antweb-prod)
docker ps -a --format '{{.Names}} {{.Status}}'; docker logs antweb_antweb_1 --since 15m 2>&1 | tail -40; /root/antweb/bin/reboot_checker.sh --dry-run; df -h /; free -h
```

3. Decide from the output:
   - `antweb_antweb_1` up less than 4 minutes: it is loading caches; wait.
   - A container `Exited` or `Restarting`: `docker start <name>` and read its `docker logs` for the cause (a missing or unreadable `etc/` file shows as a `startup.sh: WARNING` line).
   - All up but `Answer: empty`: restart AntWeb (above).
   - Disk at 100%: "Disk full".
   - A deploy just ran and failed: see the Deploy run in GitHub Actions; roll back the code.
4. If ssh does not answer, the droplet itself is down: Brian checks it in the DigitalOcean console (power cycle only there).

### Disk full

```
# ssh root@165.232.137.86   (antweb-prod)
df -h /; du -sh /root/antweb/logs /root/antweb/logs/web /root/antweb/logbak /root/antweb/docker/caddy/logs /root/antweb-watchdog-dumps 2>/dev/null; docker system df; journalctl --disk-usage
```

Safe to free: unused Docker build cache and dangling images (`docker builder prune -f; docker image prune -f`); old thread dumps in `/root/antweb-watchdog-dumps/`; rotated logs (`*.gz`) under `/root/antweb/logs/web` and `/root/antweb/logbak` after copying them to `/mnt/backup/logs/` if they may be needed. The journal is capped at 300 MB. Never delete under `/mnt/antweb` or `/mnt/backup` to free local disk (they are Spaces, not the droplet's disk), and never delete Docker volumes without Brian (they hold the database).

### Nightly run stuck

```
# ssh root@165.232.137.86   (antweb-prod)
tail -20 /root/antweb/logs/web/compute.log; tail -10 /root/antweb/logs/web/taxonworksNightly.log; /root/antweb/bin/reboot_checker.sh --dry-run
```

- `Begin set1` with no end: set 1 may wait up to 30 minutes for TaxonWorks and then upload. After 210 minutes (8:30 AM) the application asks for a restart and `reboot_checker.sh` restarts it within 5 minutes, unless an upload is running.
- A later set running far beyond its usual time (2: about 45 min, 3 and 4: about 15, 5: about 50): no automatic restart, except the watchdog for a thread spinning at full CPU. Check that no upload is running (`serverStatus.do`), then restart.
- `Scheduler FAILED (remaining sets skipped)`: the sets after the failing one did not run. An admin can run one set by hand from the Curate page (`schedule.do?action=run&num=<N>`, confirm page). Avoid busy hours; set 5 is heavy and is skipped on staging.

### Upload stuck

While an upload is running, `serverStatus.do` names it, and the application refuses restart requests (so `reboot_checker.sh` waits). The watchdog and a manual `docker restart` still restart. Since 2026-10-20 uploads and admin data jobs started from a page run in the background, one at a time: `jobStatus.do` ("Uploads and data jobs", linked from the Curate page and from Server Status; called "Upload status" until 2026-11-09) lists them with their status and current step, and `serverStatus.do` shows "Background job running" (linked to the running job's page), "Last finished job" (its title, end time, result line and link) and "Image upload in progress" (open Image Uploader batches, the same source as `util.do?action=isBusy`). A restart interrupts the running and waiting jobs; their status pages then say "Interrupted" and the curator uploads again (the upload's transaction is rolled back). Database view: `select id, kind, action, status, login_name, created, step from background_job order by id desc limit 20;`

```
# ssh root@165.232.137.86   (antweb-prod)
tail -30 /root/antweb/logs/detail/upload.log; docker logs antweb_antweb_1 --since 30m 2>&1 | grep -i upload | tail -20
```

If the log shows recent progress, wait: large uploads take a long time. If nothing has moved for a long time (no rule yet; judge from the upload's size), restart AntWeb. The upload is rolled back and the curator repeats it. If it was the nightly TaxonWorks upload, it runs again the next night, or an admin starts it by hand at `/utilData.do?action=taxonWorksNightly`.

### Storage mounts (/mnt/antweb, /mnt/backup)

On 2026-10-22 both production mounts stopped working for 26 hours: the Spaces access key they used had been deleted
(it was believed to be staging's only). Upload reports showed "no longer available", the CAS file copy failed and the
01:00 dump was not written. Since 2026-10-23 the hourly `MountCheck` emails within the hour.

**Rule: before deleting or rotating a Spaces key, check every server that may use it**
(`grep access_key_id /root/.config/rclone/rclone.conf` on each droplet shows the key id, never the secret; compare it
with the Access Key column in the DigitalOcean list). A bucket with a bucket policy (`antweb`) accepts only Full Access keys.

```
# ssh root@165.232.137.86   (antweb-prod)
systemctl status rclone rclone-dbarchive --no-pager | grep -E "Active|error" ; findmnt /mnt/antweb ; findmnt /mnt/backup ; ls -l /mnt/antweb/web/log/specimen/mountcheck-* ; ls -lt /mnt/backup/db/daily | head -3 ; cat /root/antweb/logs/web/db-dump-status.txt
```

- "Input/output error" or a hang: the mount is dead. If rclone's log says the key is unknown (`InvalidAccessKeyId`),
  make a new Full Access key in https://cloud.digitalocean.com/spaces/access_keys, then Brian types it in at a prompt
  (never in chat or a file in git):
  `read -rp 'Key id: ' K; read -rsp 'Secret: ' S; echo; rclone config update digitalocean access_key_id="$K" secret_access_key="$S" >/dev/null; unset K S`
- Since 2026-12-18 `bin/reboot_checker.sh` (every 5 minutes) also writes and reads back `/mnt/antweb/web/log/specimen/mountcheck-host.txt` with a 20-second limit. At the second check in a row with no answer (10 minutes) it restarts `rclone` (and `rclone-dbarchive`), then AntWeb, at most once an hour (later hangs are only logged), and never while AntWeb answers and is busy (an upload, the daily update; then it only logs); while a probe still hangs no new one is started, and the application emails once it is up ("restarted automatically (no answer)"; the email quotes the note, which names the mount). It does not restart for a key error (the probe fails fast, it does not hang): that still needs a new key, below.
- Then `systemctl restart rclone rclone-dbarchive`, check `findmnt` again, and restart AntWeb
  (`docker restart antweb_antweb_1`, 2 to 4 minutes): the container keeps the dead mount until it restarts.
- A dump that was missed: run `/root/antweb/bin/db-daily-dump.sh` by hand (about 2 minutes, about 120 MB).

## Claude audits and PR reviews (Message Batches API, since 2026-10-30)

The scheduled code audits (`.github/workflows/claude-audit.yml`) and the automatic PR reviews (`.github/workflows/claude-review.yml`) send their requests (one each; a large PR's review one per part) to the Anthropic Message Batches API (`.github/scripts/claude_batch.py`), which bills all tokens at 50% of the standard price. The price table and the 0.5 factor are in `.github/scripts/claude_review.py` (`PRICE_*`, `BATCH_FACTOR`). Most batches end within minutes to an hour; the API ends a batch at the latest 24 hours after it was sent, and does not bill requests that errored, expired or were canceled.

- **Audit.** The spend guard (`.github/audit-budget.ini`, ledger.tsv on the `audit-reports` branch) is checked first; a paused audit sends nothing. The run then waits up to 5 hours (polls every 60 s; job limit 340 minutes) and encrypts and pushes the report as before. Ledger kinds: `audit` (cost at the batch price; the note names the batch), `audit-failed` ($0: errored or expired, run fails), `audit-timeout` (not ended in 5 hours: the batch is canceled and the most it can cost is booked; also when the results could not be read; run fails). Nothing is sent again automatically; the next scheduled run audits the next area. A long batch delays the next scheduled audit (one runs at a time). Since 2026-12-21 the audits run on new credit: balance, reserve ($100: audits pause there, reviews go on), expiry and the review estimate are in `.github/audit-budget.ini`; scheduled runs stop after 2027-06-19. Until `boost_until` in that file (2027-01-04) each scheduled run audits `boost_areas` (2) areas, as two requests of one batch with two reports and two ledger lines, to use the credit that expires on 2027-01-05 first. On 5 January read the balance in the Console (Settings, Billing) and set `start` and `start_balance` again: what is left of that credit is lost.
- **Review** (on the `full-e2e` label). The PR comment shows "Review in progress" with the batch id at once and is replaced by the review when the batch ends (polls every 30 s, up to 60 minutes; job limit 75 minutes). Not ended in 60 minutes: the comment says "Review still being processed" with the batch id and the run stops with no second request. To collect it later: Actions, "Claude review", Run workflow, enter the PR number (or add the `full-e2e` label again). A run for the same head commit finds the batch id in the comment and sends nothing new; after a new push it sends a new request. An errored or expired batch is shown at the top of the comment; the next run sends a new request.
- **Large pull requests** (since 2026-12-21). One request holds up to 150,000 characters of diff and 480,000 of diff plus full files. A larger PR is split into parts (whole files; a directory stays together, a test file goes with the source it names), all parts go out as separate requests in the same batch, and the comment combines them: the verdict first ("No blocking issues in any of the N parts", "Blocking issues in part 2 of 3", or "Review incomplete" when a part failed), tokens and cost summed, then each part under a heading with its files. The release gate (check 5) reads that first line as before. At most 12 parts are sent (about $7); above that the 12 with the most changed lines are reviewed and the comment lists the files that were NOT reviewed. A combined review over GitHub's comment size keeps every blocking finding and shortens the others, and says so.
- **Unit tests** (no network): `tests/unit/test_claude_batch.py`, `tests/unit/test_claude_review_parts.py` and `tests/unit/test_claude_audit.py` (Tests workflow).

## Backup facts checked on 2026-10-18

- Production: `/mnt/backup` is the rclone mount of Spaces bucket `antweb-dbarchive` (service `rclone-dbarchive`), `/mnt/antweb` of bucket `antweb` (service `rclone`); both enabled at boot. Check with `findmnt /mnt/backup` (one folder per call).
- Staging: `/mnt/backup` is a plain local folder on staging's own disk (last written October 2025); staging runs no daily dump, so it never touches production's backups.
- `/mnt/backup/db/daily/error.log` holds failures from up to December 2023 only. Since 2026-10-23 the hourly mount check emails when the newest dump is over 26 hours old (Alerts, above).

## A state's box flags correct specimens

The email (since 2026-12-06, Brian Fisher: the old text was not understandable) is worded for a reader who does not
know the check: subject "AntWeb: N places have a wrong bounding box", then what it does to curators, each place with
its numbers, and how to fix it (`BoxCheck.emailBody`). It goes out when the list names a place the last email did not
(kept in memory: once more after a restart); the step is yellow every day until the bounding box is fixed. Places
marked "box checked" or without a bounding box are only on the Daily update page.

The daily box check (`BoxCheck`, since 2026-11-18) lists states whose stored box (bounding box fixed, else bounding box) flags at least 10 and at least 20% of their own specimens with coordinates. The upload report tells curators those records are out of bounds, so a wrong box makes curators change correct data (Betsiboka, Madagascar: Phil Ward, 2026-11-18).

1. Open the Geolocale Manager for the state and compare its box with the state's real extent (the specimens on its map, or the shape file: `tools/place`, `box_check.py` on the server writes every state's stored box against its shape's box).
2. Put the correct box (left, bottom, right, top) in **Bounding box fixed** and save: the place list reloads by itself. For several states at once, back up the rows first (`geolocale_boxes_<date>`) and reload the place list after (`util.do?action=reloadAntwebMgr&name=geolocale`).
3. The next daily update shows "Box check: ok" when no other state is listed.

When the box is right and the flagged specimens are misfiled records (North Dakota 2026-11-19: 25 UTEP specimens near Logan, Utah, and 2 Field Museum specimens in Colorado; Arno, Marshall Islands: 11 specimens of Steve Shattuck's group at one point near Majuro), add the words **box checked** to the state's admin note in the Geolocale Manager, with the date and why. The box check then names the state after "box checked (specimens to correct, no warning)" with its numbers, and the step stays green for it. Remove the words once the records are corrected, so a later wrong box is seen again.

