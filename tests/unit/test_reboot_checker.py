"""bin/reboot_checker.sh restarts AntWeb when the application gives no answer three checks running.

On 2026-12-18 production hung from 05:15 to 05:42 (the /mnt/antweb mount stalled during the daily update): every
5-minute check got an empty answer and logged "No action taken" until Brian Fisher restarted it by hand. Now:
- an empty answer is counted (state file outside the container's folders); any other answer clears the count;
- at the third empty answer in a row (15 minutes) the container is restarted, unless it started less than 10
  minutes ago (still loading its caches), and logs/web/restart-notice.txt tells the application, which emails the
  administrators once it is up again (RestartNotice);
- --dry-run shows the count and what it would do, and changes nothing;
- the storage mount /mnt/antweb is probed first (20 s limit, the probe left running if it hangs); at the second hung
  probe in a row (10 minutes) rclone is restarted (systemctl restart rclone), then the container, with a notice.

curl and docker are replaced by small scripts on PATH; no server is needed. Run: python3 tests/unit/test_reboot_checker.py
"""
import datetime
import os
import shutil
import subprocess
import sys
import tempfile
import unittest

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SCRIPT = os.path.join(REPO, "bin", "reboot_checker.sh")

FAKE_CURL = """#!/bin/bash
# answers isRestart with $FAKE_ANSWER and isBusy with $FAKE_BUSY; empty when unset
for a in "$@"; do u="$a"; done
case "$u" in
  *isRestart*) printf '%s' "$FAKE_ANSWER" ;;
  *isBusy*) printf '%s' "$FAKE_BUSY" ;;
esac
"""

FAKE_SYSTEMCTL = """#!/bin/bash
echo "$*" >> "$FAKE_DOCKER_LOG"
"""

FAKE_DOCKER = """#!/bin/bash
echo "$*" >> "$FAKE_DOCKER_LOG"
if [[ "$1" == inspect ]]; then
  if [[ "$*" == *Running* ]]; then echo "${FAKE_RUNNING:-true}"; else echo "$FAKE_STARTED"; fi
fi
"""


class RebootChecker(unittest.TestCase):

    def setUp(self):
        self.tmp = tempfile.mkdtemp()
        os.makedirs(os.path.join(self.tmp, "bin"))
        os.makedirs(os.path.join(self.tmp, "logs", "detail"))
        os.makedirs(os.path.join(self.tmp, "logs", "web"))
        os.makedirs(os.path.join(self.tmp, "fake"))
        self.state = os.path.join(self.tmp, "state")
        shutil.copy(SCRIPT, os.path.join(self.tmp, "bin", "reboot_checker.sh"))
        for name, body in (("curl", FAKE_CURL), ("docker", FAKE_DOCKER), ("systemctl", FAKE_SYSTEMCTL)):
            p = os.path.join(self.tmp, "fake", name)
            with open(p, "w") as f:
                f.write(body)
            os.chmod(p, 0o755)
        self.docker_log = os.path.join(self.tmp, "docker.log")
        self.notice = os.path.join(self.tmp, "logs", "web", "restart-notice.txt")
        started = datetime.datetime.now(datetime.timezone.utc) - datetime.timedelta(hours=5)
        self.started = started.strftime("%Y-%m-%dT%H:%M:%S.000000000Z")

    def tearDown(self):
        shutil.rmtree(self.tmp)

    def run_checker(self, answer="", busy="", started=None, *args, probe="true", running="true", extra=None):
        env = dict(os.environ)
        env.update({
            "PATH": os.path.join(self.tmp, "fake") + ":" + env["PATH"],
            "FAKE_ANSWER": answer, "FAKE_BUSY": busy,
            "FAKE_STARTED": started or self.started,
            "FAKE_DOCKER_LOG": self.docker_log,
            "REBOOT_STATE_DIR": self.state,
            "MOUNT_PROBE": probe, "MOUNT_PROBE_SECS": "1", "RCLONE_UNIT": "rclone",
            "FAKE_RUNNING": running,
        })
        env.update(extra or {})
        return subprocess.run(["bash", os.path.join(self.tmp, "bin", "reboot_checker.sh"), *args],
                              env=env, capture_output=True, text=True)

    def restarts(self):
        if not os.path.exists(self.docker_log):
            return 0
        with open(self.docker_log) as f:
            return sum(1 for line in f if line.startswith("restart antweb_antweb_1"))

    def rclone_restarts(self):
        if not os.path.exists(self.docker_log):
            return 0
        with open(self.docker_log) as f:
            return sum(1 for line in f if line.strip() == "restart rclone")

    def count(self):
        p = os.path.join(self.state, "empty-count")
        if not os.path.exists(p):
            return 0
        with open(p) as f:
            return int(f.read().strip() or 0)

    def test_two_empty_answers_restart_nothing(self):
        self.run_checker()
        self.run_checker()
        self.assertEqual(self.restarts(), 0)
        self.assertEqual(self.count(), 2)
        self.assertFalse(os.path.exists(self.notice))

    def test_third_empty_answer_restarts_and_leaves_a_notice(self):
        for _ in range(3):
            r = self.run_checker()
        self.assertEqual(self.restarts(), 1, r.stdout + r.stderr)
        self.assertEqual(self.count(), 0)
        with open(self.notice) as f:
            text = f.read()
        self.assertIn("no answer", text)
        self.assertIn("15 minutes", text)

    def test_an_answer_clears_the_count(self):
        self.run_checker()
        self.run_checker()
        self.run_checker(answer="<b>false</b>")
        self.assertEqual(self.count(), 0)
        self.run_checker()
        self.assertEqual(self.restarts(), 0)

    def test_no_restart_while_the_container_is_starting(self):
        recent = (datetime.datetime.now(datetime.timezone.utc) - datetime.timedelta(minutes=3)) \
            .strftime("%Y-%m-%dT%H:%M:%S.000000000Z")
        for _ in range(4):
            self.run_checker(started=recent)
        self.assertEqual(self.restarts(), 0)
        self.assertGreaterEqual(self.count(), 3)

    def test_dry_run_shows_the_count_and_changes_nothing(self):
        self.run_checker()
        self.run_checker()
        r = self.run_checker("", "", None, "--dry-run")
        self.assertIn("2 empty answers in a row", r.stdout)
        self.assertIn("would restart now", r.stdout)
        self.assertEqual(self.count(), 2)
        self.assertEqual(self.restarts(), 0)

    def test_notice_is_not_written_through_a_link(self):
        target = os.path.join(self.tmp, "elsewhere.txt")
        with open(target, "w") as f:
            f.write("keep\n")
        os.symlink(target, self.notice)
        for _ in range(3):
            self.run_checker()
        with open(target) as f:
            self.assertEqual(f.read(), "keep\n")

    def test_one_hung_mount_probe_restarts_nothing(self):
        r = self.run_checker(answer="<b>false</b>", probe="sleep 5")
        self.assertEqual(self.rclone_restarts(), 0, r.stdout + r.stderr)
        self.assertIn("mount", r.stdout)

    def test_second_hung_mount_probe_restarts_rclone_then_antweb(self):
        self.run_checker(answer="<b>false</b>", probe="sleep 5")
        r = self.run_checker(answer="<b>false</b>", probe="sleep 5")
        self.assertEqual(self.rclone_restarts(), 1, r.stdout + r.stderr)
        self.assertEqual(self.restarts(), 1)
        with open(self.docker_log) as f:
            lines = [l.split()[0] + " " + l.split()[1] for l in f if l.startswith("restart")]
        self.assertEqual(lines, ["restart rclone", "restart rclone-dbarchive", "restart antweb_antweb_1"])
        with open(self.notice) as f:
            self.assertIn("/mnt/antweb", f.read())

    def test_a_working_probe_clears_the_mount_count(self):
        import time
        self.run_checker(answer="<b>false</b>", probe="sleep 2")
        time.sleep(4)   # the stuck probe has ended: the mount answers again
        self.run_checker(answer="<b>false</b>")
        self.run_checker(answer="<b>false</b>", probe="sleep 2")
        self.assertEqual(self.rclone_restarts(), 0)

    def test_dry_run_does_not_restart_rclone(self):
        self.run_checker(answer="<b>false</b>", probe="sleep 5")
        self.run_checker("<b>false</b>", "", None, "--dry-run", probe="sleep 5")
        self.assertEqual(self.rclone_restarts(), 0)

    # review of #484 (2026-12-18)
    def test_a_stopped_container_is_not_started(self):
        for _ in range(4):
            r = self.run_checker(running="false")
        self.assertEqual(self.restarts(), 0, r.stdout)
        self.assertIn("not running", r.stdout)

    def test_mount_restart_at_most_once_an_hour(self):
        for _ in range(6):
            self.run_checker(answer="<b>false</b>", probe="sleep 5")
        self.assertEqual(self.rclone_restarts(), 1)

    def test_dry_run_runs_no_mount_probe(self):
        marker = os.path.join(self.tmp, "probe-ran")
        self.run_checker("<b>false</b>", "", None, "--dry-run", probe="touch " + marker)
        self.assertFalse(os.path.exists(marker))

    def test_no_new_probe_while_the_last_one_hangs(self):
        count = os.path.join(self.tmp, "probes")
        probe = "echo x >> " + count + "; sleep 30"
        self.run_checker(answer="<b>false</b>", probe=probe)
        self.run_checker(answer="<b>false</b>", probe=probe)
        with open(count) as f:
            self.assertEqual(len(f.read().split()), 1)

    def test_empty_start_time_is_not_starting(self):
        for _ in range(3):
            self.run_checker(started=" ")
        self.assertEqual(self.restarts(), 1)

    def test_dry_run_says_restart_now_at_the_third(self):
        self.run_checker()
        self.run_checker()
        r = self.run_checker("", "", None, "--dry-run")
        self.assertIn("would restart now", r.stdout)

    # second review of #484
    def test_a_reused_pid_is_not_a_hanging_probe(self):
        os.makedirs(self.state, exist_ok=True)
        with open(os.path.join(self.state, "mount-probe-pid"), "w") as f:
            f.write(f"{os.getpid()} 1 not-this-boot\n")   # this test's own process: alive, but not a probe
        marker = os.path.join(self.tmp, "probe-ran")
        self.run_checker(answer="<b>false</b>", probe="touch " + marker)
        self.assertTrue(os.path.exists(marker), "a new probe must run")

    def test_no_mount_restart_while_the_app_is_busy(self):
        for _ in range(3):
            r = self.run_checker(answer="<b>false</b>", busy="busy: nightly run", probe="sleep 5")
        self.assertEqual(self.rclone_restarts(), 0, r.stdout)
        self.assertIn("busy", r.stdout)

    def test_empty_answer_restarts_at_most_twice_an_hour(self):
        for _ in range(12):
            self.run_checker()
        self.assertEqual(self.restarts(), 2)

    # third review of #484: isRestart times out but isBusy says an upload runs
    def test_no_restart_for_no_answer_during_an_upload(self):
        for _ in range(4):
            r = self.run_checker(answer="", busy="busy: specimen upload")
        self.assertEqual(self.restarts(), 0, r.stdout)
        self.assertIn("upload", r.stdout)

    # review of #484 after merge: overlapping runs, and an honest dry run
    def test_a_run_while_another_holds_the_lock_does_nothing(self):
        os.makedirs(self.state)
        lock = os.path.join(self.state, "lock")
        holder = subprocess.Popen(["flock", lock, "sleep", "5"])
        try:
            import time
            time.sleep(0.5)
            for _ in range(3):
                r = self.run_checker(answer="<b>true</b>")
        finally:
            holder.kill()
            holder.wait()
        self.assertEqual(self.restarts(), 0, r.stdout + r.stderr)
        self.assertIn("still running", r.stdout)

    def test_a_lock_that_cannot_be_made_does_not_stop_the_check(self):
        # CI's runner is not root and cannot make /var/lib/antweb-reboot-checker: the check must still run.
        blocker = os.path.join(self.tmp, "plainfile")
        open(blocker, "w").close()
        r = self.run_checker(answer="<b>true</b>", extra={"REBOOT_STATE_DIR": os.path.join(blocker, "state")})
        self.assertEqual(self.restarts(), 1, r.stdout + r.stderr)

    def test_dry_run_does_not_promise_a_restart_during_an_upload(self):
        # review of #485: two empty answers while idle, then an upload starts: a real run would not restart
        self.run_checker()
        self.run_checker()
        r = self.run_checker("", "busy: specimen upload", None, "--dry-run")
        self.assertNotIn("would restart now", r.stdout)
        self.assertIn("busy", r.stdout)

    def test_dry_run_does_not_promise_to_start_a_stopped_container(self):
        self.run_checker()
        self.run_checker()
        r = self.run_checker("", "", None, "--dry-run", running="false")
        self.assertNotIn("would restart now", r.stdout)
        self.assertIn("not running", r.stdout)

    def test_dry_run_does_not_promise_a_restart_over_the_hourly_limit(self):
        import time
        os.makedirs(self.state, exist_ok=True)
        now = int(time.time())
        with open(os.path.join(self.state, "empty-restarts"), "w") as f:
            f.write("%d\n%d\n" % (now - 600, now - 300))
        self.run_checker()
        self.run_checker()
        r = self.run_checker("", "", None, "--dry-run")
        self.assertNotIn("would restart now", r.stdout)
        self.assertIn("last hour", r.stdout)

    def test_true_answer_still_restarts_at_once(self):
        self.run_checker(answer="<b>true</b>")
        self.assertEqual(self.restarts(), 1)


if __name__ == "__main__":
    result = unittest.main(exit=False, verbosity=2).result
    sys.exit(0 if result.wasSuccessful() else 1)
