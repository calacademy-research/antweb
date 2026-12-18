#!/bin/bash
# Installs the /mnt/antweb mount command from git on antweb-prod (2026-12-18; docs/runbook.md, "Storage mounts").
# Run as root from the project folder: bash tools/server/install-rclone-unit.sh
# 1. keeps the unit as it is now in /root/rclone.service.before-<date> (what `systemctl cat rclone` shows);
# 2. installs tools/server/rclone-antweb.conf as the drop-in /etc/systemd/system/rclone.service.d/antweb.conf and the
#    log rotation; 3. reloads systemd. It does NOT restart rclone: that is a separate step (AntWeb must restart after
#    it, 2 to 4 minutes), so it can be done at a quiet time.
# Rollback: rm /etc/systemd/system/rclone.service.d/antweb.conf; systemctl daemon-reload; then the same restart.
set -euo pipefail
cd "$(dirname "$0")/../.."
stamp=$(date +%Y%m%d-%H%M)
systemctl cat rclone > "/root/rclone.service.before-$stamp"
echo "kept: /root/rclone.service.before-$stamp"
mkdir -p /etc/systemd/system/rclone.service.d
install -m 644 tools/server/rclone-antweb.conf /etc/systemd/system/rclone.service.d/antweb.conf
install -m 644 tools/server/rclone-antweb.logrotate /etc/logrotate.d/rclone-antweb
systemctl daemon-reload
systemctl show rclone -p ExecStart --no-pager | tr ';' '\n' | grep -o -E -- "--vfs-cache-max-size [^ ]+|--timeout [^ ]+|--log-file [^ ]+"
echo "installed; takes effect at: systemctl restart rclone && docker restart antweb_antweb_1"
