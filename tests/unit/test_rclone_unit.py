"""tools/server/rclone-antweb.conf: the mount command of /mnt/antweb on antweb-prod, kept in git since 2026-12-18.

It is a systemd drop-in (/etc/systemd/system/rclone.service.d/antweb.conf) that replaces only ExecStart of the
rclone.service on the server, so the rest of that unit is kept and removing the drop-in is the rollback.

On 2026-12-18 the mount stalled at 05:15 and AntWeb hung until 05:42. The unit then on the server allowed a 60 GB
cache on a 155 GB disk that was at 85% (the cache held 50 GB), waited 5 minutes on an idle connection to Spaces before
retrying, and logged only to syslog at NOTICE (nothing was logged). This unit must:
- keep the cache to 20 GB and 7 days;
- give up on an idle connection to Spaces after 30 s (and on connecting after 15 s);
- log at INFO to /var/log/rclone-antweb.log (rotated by tools/server/rclone-antweb.logrotate);
- keep the mount options the application relies on (uid 2001, gid 2000, allow-other, public-read uploads);
and the install script must put it in the drop-in folder, reload systemd, and keep the command it replaces.
Run: python3 tests/unit/test_rclone_unit.py
"""
import os
import re
import sys
import unittest

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
UNIT = os.path.join(REPO, "tools", "server", "rclone-antweb.conf")
INSTALL = os.path.join(REPO, "tools", "server", "install-rclone-unit.sh")
ROTATE = os.path.join(REPO, "tools", "server", "rclone-antweb.logrotate")


def exec_start():
    text = open(UNIT).read()
    self_reset = re.search(r"^ExecStart=\s*$", text, re.M)
    assert self_reset, "the drop-in must clear the unit's ExecStart first (an empty ExecStart= line)"
    m = re.search(r"^ExecStart=(\S.*?)(?<!\\)\n", text, re.S | re.M)
    return m.group(1).replace("\\\n", " ")


class RcloneUnit(unittest.TestCase):

    def test_no_comment_lines_inside_the_command(self):
        cmd = exec_start()
        self.assertNotIn("#", cmd)

    def test_cache_is_bounded(self):
        cmd = exec_start()
        self.assertIn("--vfs-cache-max-size 20G", cmd)
        self.assertIn("--vfs-cache-max-age 168h", cmd)

    def test_short_network_timeouts(self):
        cmd = exec_start()
        self.assertIn("--timeout 30s", cmd)
        self.assertIn("--contimeout 15s", cmd)

    def test_logs_to_a_file(self):
        cmd = exec_start()
        self.assertIn("--log-file /var/log/rclone-antweb.log", cmd)
        self.assertIn("--log-level INFO", cmd)
        self.assertIn("/var/log/rclone-antweb.log", open(ROTATE).read())

    def test_keeps_the_options_the_application_needs(self):
        cmd = exec_start()
        for opt in ("digitalocean:/antweb /mnt/antweb", "--allow-other", "--uid 2001", "--gid 2000",
                    "--s3-acl public-read", "--vfs-cache-mode full", "--use-server-modtime"):
            self.assertIn(opt, cmd)

    def test_install_keeps_the_old_command_and_reloads(self):
        s = open(INSTALL).read()
        self.assertIn("/etc/systemd/system/rclone.service.d/antweb.conf", s)
        self.assertLess(s.index("systemctl cat rclone >"), s.index("install -m 644"))
        self.assertIn("daemon-reload", s)


if __name__ == "__main__":
    result = unittest.main(exit=False, verbosity=2).result
    sys.exit(0 if result.wasSuccessful() else 1)
