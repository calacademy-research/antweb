#!/bin/bash
# Host cron, every 5 minutes: restart the AntWeb container when the app asks for it
# (util.do?action=isRestart answers <b>true</b>).
#
# Which site to ask: the AntWeb container on this server, directly on its local port
# (127.0.0.1:8081 on production and staging). Going through the public address
# reached Cloudflare's challenge page, so the app's answer was never seen.
# ANTWEB_URL overrides it (e.g. ANTWEB_URL=http://127.0.0.1:8081).
# --dry-run: print the URL and the answer, restart nothing, write no log.
#
# No answer at all (2026-12-18): production hung from 05:15 to 05:42 while the /mnt/antweb mount stalled, and every
# check logged "Empty response ... No action taken" until it was restarted by hand. An empty answer is now counted
# (REBOOT_STATE_DIR, default /var/lib/antweb-reboot-checker, root only, outside the container's folders); any
# other answer clears the count. At the EMPTY_LIMIT-th empty answer in a row (3: 15 minutes) the container is
# restarted, unless it started less than STARTING_SECS ago (it loads its caches for 2 to 4 minutes after a start),
# and ../logs/web/restart-notice.txt tells the application, which emails the administrators once it is up again
# (RestartNotice). Uploads cannot be asked about while the app gives no answer: 15 minutes of silence is taken as
# a hang. Test: tests/unit/test_reboot_checker.py.
#
# The storage mount (2026-12-18): /mnt/antweb (rclone, service RCLONE_UNIT) is probed first with MOUNT_PROBE, at
# most MOUNT_PROBE_SECS (20); a probe that has not returned is left running (a process stuck on a dead FUSE mount
# cannot be killed) and counted as hung. At the second hung probe in a row (10 minutes) rclone is restarted, then
# the container (it keeps the dead mount until it restarts), with a notice for the application. Not on a server
# without the rclone service, and not in a dry run.
log_path="../logs/detail/rebootCheck.log"
cd "$(dirname "$0")"

# The log folder belongs to the container's tomcat user. This script runs as root on the host, so it never writes
# through a link (2026-11-02): a link planted as the log file or as its folder could point at any host file.
log_line() {
    local dir
    dir=$(dirname "$log_path")
    if [[ -L "$log_path" || -L "$dir" || -L "$(dirname "$dir")" ]]; then
        echo "reboot_checker: $log_path or its folder is a link; not written" >&2
        return 0
    fi
    echo "$1" >> "$log_path"
}

dry_run=0
[[ "$1" == "--dry-run" ]] && dry_run=1

EMPTY_LIMIT=3
STARTING_SECS=600
state_dir="${REBOOT_STATE_DIR:-/var/lib/antweb-reboot-checker}"

# One run at a time (review of #484): a docker restart of a container stuck on a dead mount can take longer than the
# 5 minutes between runs, and a second run would read the same counts and restart again. A dry run changes nothing
# and takes no lock.
# A lock file that cannot be made (no state folder: not root) gives a warning, and the check runs without the lock.
if [[ $dry_run == 0 ]]; then
    if ! { mkdir -p "$state_dir" && chmod 700 "$state_dir" && [[ ! -L "$state_dir/lock" ]] && exec 9>"$state_dir/lock"; } 2>/dev/null; then
        echo "reboot_checker: cannot make $state_dir/lock; running without the lock" >&2
    elif ! flock -n 9; then
        str="Another check is still running; this one does nothing. $(date)"
        echo "$str"; log_line "$str"
        exit 0
    fi
fi
count_file="$state_dir/empty-count"
notice_file="../logs/web/restart-notice.txt"

empty_count() {
    local n=0
    [[ -f "$count_file" && ! -L "$count_file" ]] && n=$(head -c 10 "$count_file" | tr -cd '0-9')
    echo "${n:-0}"
}
set_count() {
    [[ $dry_run == 1 ]] && return 0
    mkdir -p "$state_dir" && chmod 700 "$state_dir"
    [[ -L "$count_file" ]] && rm -f "$count_file"
    echo "$1" > "$count_file"
}
# Seconds since the container started; a large number when docker cannot say (then it is not "starting").
container_age() {
    local started s
    started=$(docker inspect -f '{{.State.StartedAt}}' antweb_antweb_1 2>/dev/null | tr -d '[:space:]')
    [[ -n "$started" ]] || { echo 999999; return; }
    s=$(date -d "$started" +%s 2>/dev/null) || { echo 999999; return; }
    echo $(( $(date +%s) - s ))
}
# At most MAX_RESTARTS_PER_HOUR restarts for no answer an hour (second review of #484): a cause that comes back after
# every start (MySQL down, say) must not restart AntWeb every 15 minutes for ever.
MAX_RESTARTS_PER_HOUR=2
restarts_file="$state_dir/empty-restarts"
recent_restarts() {
    local now t n=0
    now=$(date +%s)
    [[ -f "$restarts_file" && ! -L "$restarts_file" ]] || { echo 0; return; }
    while read -r t; do [[ "$t" =~ ^[0-9]+$ ]] && (( now - t < 3600 )) && n=$((n + 1)); done < "$restarts_file"
    echo "$n"
}
note_restart() {
    mkdir -p "$state_dir" && chmod 700 "$state_dir"
    local now keep=""
    now=$(date +%s)
    if [[ -f "$restarts_file" && ! -L "$restarts_file" ]]; then
        keep=$(awk -v n="$now" '$1 ~ /^[0-9]+$/ && n - $1 < 3600' "$restarts_file")
    fi
    rm -f "$restarts_file"
    { [[ -n "$keep" ]] && echo "$keep"; echo "$now"; } > "$restarts_file"
}
# Review of #484: a container stopped on purpose (staging refresh, a dump restore, maintenance) also gives no answer;
# it is never started by this script.
container_running() {
    [[ "$(docker inspect -f '{{.State.Running}}' antweb_antweb_1 2>/dev/null | tr -d '[:space:]')" == "true" ]]
}
# The note for the application, written like bin/db-daily-dump.sh writes its status line: a new file of a unique
# name renamed over the old one, so this root script never writes through a link planted in the tomcat-owned folder.
write_notice() {
    local dir tmp
    dir=$(dirname "$notice_file")
    [[ -d "$dir" && ! -L "$dir" ]] || return 0
    tmp=$(mktemp "$dir/.restart-notice.XXXXXX") || return 0
    echo "$1" > "$tmp" && chmod 644 "$tmp" && mv -fT "$tmp" "$notice_file" || rm -f "$tmp"
}

base_url="${ANTWEB_URL:-http://127.0.0.1:8081}"
base_url="${base_url%/}"

MOUNT_LIMIT=2
MOUNT_RESTART_GAP_SECS=3600   # review of #484: at most one mount restart an hour, then only log
mount_count_file="$state_dir/mount-hang-count"
mount_restart_file="$state_dir/mount-last-restart"
probe_pid_file="$state_dir/mount-probe-pid"
rclone_unit="${RCLONE_UNIT:-rclone}"
# Write and read back a small file, like the application's MountCheck: a stat can be answered from rclone's
# directory cache while the mount itself is stuck.
mount_probe="${MOUNT_PROBE:-/bin/sh -c 'date > /mnt/antweb/web/log/specimen/mountcheck-host.txt && cat /mnt/antweb/web/log/specimen/mountcheck-host.txt'}"
probe_secs="${MOUNT_PROBE_SECS:-20}"

read_num() { local n=""; [[ -f "$1" && ! -L "$1" ]] && n=$(head -c 20 "$1" | tr -cd '0-9'); echo "${n:-0}"; }
write_state() { mkdir -p "$state_dir" && chmod 700 "$state_dir"; rm -f "$1"; echo "$2" > "$1"; }

# A probe is known by its pid, its start time (/proc/<pid>/stat field 22) and the boot it ran in, so a pid reused by
# another process (after a reboot, say) is never taken for a stuck probe (second review of #484).
proc_start() { awk '{print $22}' "/proc/$1/stat" 2>/dev/null; }
boot_id() { cat /proc/sys/kernel/random/boot_id 2>/dev/null; }
probe_still_hangs() {
    local pid start boot
    [[ -f "$probe_pid_file" && ! -L "$probe_pid_file" ]] || return 1
    read -r pid start boot < "$probe_pid_file" || return 1
    [[ "$pid" =~ ^[0-9]+$ ]] || return 1
    [[ "$boot" == "$(boot_id)" ]] || return 1
    [[ -n "$start" && "$(proc_start "$pid")" == "$start" ]] || return 1
    kill -0 "$pid" 2>/dev/null
}
# 0: the probe hangs (or the last one still hangs: no new one is started, so stuck probes do not pile up); 1: it answered.
mount_hangs() {
    local i pid
    if probe_still_hangs; then return 0; fi
    # 9>&-: a probe left hanging must not keep this run's lock, or every later run would stop at the lock.
    eval "$mount_probe" >/dev/null 2>&1 9>&- &
    pid=$!
    for (( i = 0; i < probe_secs * 10; i++ )); do
        kill -0 "$pid" 2>/dev/null || { rm -f "$probe_pid_file"; return 1; }
        sleep 0.1
    done
    kill -0 "$pid" 2>/dev/null || { rm -f "$probe_pid_file"; return 1; }
    disown "$pid" 2>/dev/null
    write_state "$probe_pid_file" "$pid $(proc_start "$pid") $(boot_id)"
    return 0
}

# The application's answers, read before the mount check so that a busy application is not restarted for a slow mount.
page_content=$(curl -s --max-time 10 "$base_url/util.do?action=isRestart")
busy=$(curl -s --max-time 10 "$base_url/util.do?action=isBusy" | head -c 200 | tr -d '\r\n')

if [[ $dry_run == 1 ]]; then
    echo "Mount /mnt/antweb: $(read_num "$mount_count_file") hung probes in a row recorded (a dry run runs no probe)"
elif systemctl cat "$rclone_unit" >/dev/null 2>&1 && mount_hangs; then
    m=$(( $(read_num "$mount_count_file") + 1 ))
    last=$(read_num "$mount_restart_file")
    if (( m >= MOUNT_LIMIT )) && [[ -n "$page_content" && "$busy" == busy:* ]]; then
        write_state "$mount_count_file" "$m"
        str="Warning: mount /mnt/antweb slow or hanging ($m checks in a row), but AntWeb answers and is $busy; not restarting during that work. $(date)"
        echo "$str"; log_line "$str"
    elif (( m >= MOUNT_LIMIT )) && (( $(date +%s) - last < MOUNT_RESTART_GAP_SECS )); then
        write_state "$mount_count_file" "$m"
        str="Warning: mount /mnt/antweb still hangs ($m checks in a row); restarted less than an hour ago, not restarting again. $(date)"
        echo "$str"; log_line "$str"
    elif (( m >= MOUNT_LIMIT )); then
        str="Mount /mnt/antweb hung $m checks in a row. Restarting $rclone_unit, then the container: $(date)"
        echo "$str"; log_line "$str"
        systemctl restart "$rclone_unit"
        systemctl cat rclone-dbarchive >/dev/null 2>&1 && systemctl restart rclone-dbarchive
        rm -f "$mount_count_file" "$count_file" "$probe_pid_file"
        write_state "$mount_restart_file" "$(date +%s)"
        if container_running; then
            docker restart antweb_antweb_1
            write_notice "$(date '+%Y-%m-%dT%H:%M:%S%z') restarted: the storage mount /mnt/antweb gave no answer for $(( m * 5 )) minutes; rclone and AntWeb were restarted by bin/reboot_checker.sh"
        fi
        exit 1
    else
        write_state "$mount_count_file" "$m"
        str="Warning: mount /mnt/antweb gave no answer in $probe_secs s ($m of $MOUNT_LIMIT in a row). $(date)"
        echo "$str"; log_line "$str"
    fi
elif [[ -f "$mount_count_file" ]]; then
    rm -f "$mount_count_file"
fi

now=$(date)

# isRestart already answers false during an upload (including an image upload between two files)
# or a job started from a page. The error page (case#) does not, so ask isBusy too before any
# restart (2026-10-26, a restart cut a curator image upload short). Uploads and background jobs
# make it wait for the next run in 5 minutes; a data job or the nightly run do not, because a set 1
# stuck for 210 minutes is exactly what this script restarts.
is_busy=0
if [[ "$busy" == busy:* ]]; then
    IFS=',' read -ra kinds <<< "${busy#busy:}"
    for kind in "${kinds[@]}"; do
        kind="${kind# }"
        case "$kind" in
            "data job"|"nightly run") ;;
            *) is_busy=1 ;;
        esac
    done
fi

# Any answer at all clears the count of empty answers.
if [[ -n "$page_content" ]] && (( $(empty_count) > 0 )); then set_count 0; fi

if [[ $dry_run == 1 ]]; then
    echo "URL: $base_url/util.do?action=isRestart"
    echo "isBusy: ${busy:-no answer}"
    if [[ "$page_content" == *"<b>false</b>"* ]]; then echo "Answer: false (no restart)"
    elif [[ "$page_content" == *"<b>true</b>"* ]]; then echo "Answer: true (would restart antweb_antweb_1)"
    elif [[ "$page_content" == *"case#"* ]]; then echo "Answer: case# (would restart antweb_antweb_1)"
    elif [[ -z "$page_content" ]]; then
        n=$(empty_count)
        echo "Answer: empty (app down or unreachable); $n empty answers in a row recorded before this check"
        # the same order as a real run (review of #485): busy, not running, hourly limit, then the count
        if [[ $is_busy == 1 ]]; then
            echo "No action; AntWeb answers isBusy ($busy), so a real run would not restart and would clear the count"
        elif ! container_running; then
            echo "No action; the container is not running, and a real run never starts it"
        elif (( n + 1 >= EMPTY_LIMIT && $(recent_restarts) >= MAX_RESTARTS_PER_HOUR )); then
            echo "No action; already restarted $(recent_restarts) times in the last hour, so a real run would not restart again (check by hand)"
        elif (( n + 1 >= EMPTY_LIMIT )); then echo "No action in a dry run; a real run would restart now (container up $(container_age) s; not if under $STARTING_SECS s or not running)"
        else echo "No action; restart after $EMPTY_LIMIT empty answers in a row"; fi
    else echo "Answer: unexpected (no action). First 300 characters:"; echo "${page_content:0:300}"
    fi
    exit 0
fi

if [[ "$page_content" == *"<b>false</b>"* ]]; then
    str="Diagnostic: 'false' found."
    exit_code=0

elif [[ $is_busy == 1 && ( "$page_content" == *"<b>true</b>"* || "$page_content" == *"case#"* ) ]]; then
    str="Restart wanted but AntWeb is $busy; not restarting now, asking again in 5 minutes. $now"
    exit_code=0
    echo "$str"
    log_line "$str"

elif [[ "$page_content" == *"<b>true</b>"* ]]; then
    str="Diagnostic: 'true' found in reboot_checker.sh. Container restart: $now"
    exit_code=0
    echo "$str"
    log_line "$str"
    docker restart antweb_antweb_1

elif [[ "$page_content" == *"case#"* ]]; then
    str="Diagnostic: 'case#' found in reboot_checker.sh. Container restart: $now"
    exit_code=1
    echo "$str"
    log_line "$str"
    docker restart antweb_antweb_1

elif [[ -z "$page_content" ]]; then
    n=$(( $(empty_count) + 1 ))
    age=$(container_age)
    if [[ $is_busy == 1 ]]; then
        # isRestart gave no answer in 10 s but isBusy did: an upload or a background job runs (third review of #484;
        # the 2026-10-26 rule, never restart during an upload). Not counted.
        set_count 0
        str="isRestart gave no answer, but AntWeb answers isBusy: $busy; not restarting. $now"
        echo "$str"
        log_line "$str"
    elif ! container_running; then
        set_count 0
        str="Empty response: the container is not running (stopped on purpose?); not starting it. $now"
        echo "$str"
        log_line "$str"
    elif (( n >= EMPTY_LIMIT && age >= STARTING_SECS )) && (( $(recent_restarts) >= MAX_RESTARTS_PER_HOUR )); then
        set_count "$n"
        str="Empty response $n times in a row, but the container was already restarted $(recent_restarts) times in the last hour; not restarting again (check by hand). $now"
        echo "$str"
        log_line "$str"
    elif (( n >= EMPTY_LIMIT && age >= STARTING_SECS )); then
        str="Empty response $n times in a row (no answer for $(( n * 5 )) minutes). Container restart: $now"
        echo "$str"
        log_line "$str"
        docker restart antweb_antweb_1
        set_count 0
        note_restart
        write_notice "$(date '+%Y-%m-%dT%H:%M:%S%z') restarted: no answer from the application for $(( n * 5 )) minutes ($n checks in a row by bin/reboot_checker.sh)"
    else
        set_count "$n"
        if (( n >= EMPTY_LIMIT )); then
            str="Warning: Empty response $n times in a row, but the container started $age s ago (loading its caches); not restarting yet. $now"
        else
            str="Warning: Empty response (app may be down), $n of $EMPTY_LIMIT in a row. No action yet. $now"
        fi
        echo "$str"
        log_line "$str"
    fi
    exit_code=1

else
    str="Warning: Unexpected response. No action taken. $now"
    exit_code=1
    echo "$str"
    log_line "$str"
fi

exit $exit_code
