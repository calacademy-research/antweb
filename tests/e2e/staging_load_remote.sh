#!/bin/sh
# Runs on staging during a full e2e run (tests/e2e/staging_load.py): one line a minute, for at most 150 minutes,
# "HH:MM load1 available_MB swap_used_MB". Reads /proc and free only.
i=0
while [ $i -lt 150 ]; do
  echo "$(date +%H:%M) $(cut -d' ' -f1 /proc/loadavg) $(free -m | awk '/^Mem:/{a=$7} /^Swap:/{s=$3} END{print a, s}')"
  i=$((i+1))
  sleep 60
done
