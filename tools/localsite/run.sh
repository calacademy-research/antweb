#!/usr/bin/env bash
# Local AntWeb test site for helpers: no Docker, no network. See docs/runbook.md, "Local test site for helpers".
#
#   run.sh [--repo DIR] [--name NAME] COMMAND
#     --repo DIR    the worktree to build and serve (default: the checkout this script is in)
#     --name NAME   the instance (default: "default"). Each instance has its own state folder
#                   /var/tmp/antweb-localsite/NAME, its own web port, its own MySQL and data, its own build.
#                   Several instances run side by side. Give NAME on every command for that instance.
#
#   start     build what changed, start MySQL and Tomcat, load the small data set (first time); prints the address
#   refresh   after editing: copy web/, recompile src/ if it changed, restart Tomcat if needed
#   stop      stop this instance's Tomcat and MySQL
#   status    what runs, and the address          list   all instances: name, address, worktree
#   logs [N]  the last N (default 60) lines of the Tomcat and AntWeb logs
#   seed      empty the database and load the small data set again (restarts Tomcat)
#   shoot ... screenshots (tools/localsite/shoot.py): run.sh --name x shoot --as admin /curate.do
#   e2e ARGS  chosen end-to-end tests against it: run.sh --name x e2e tests/e2e/test_browser.py -k pasted_code
#   env       shell lines for running pytest yourself: eval "$(run.sh --name x env)"
#   mysql     a mysql prompt on the instance's database (or: run.sh mysql -e "select ...")
#
# How instances stay apart: AntWeb's code has fixed paths (/usr/local/antweb, /usr/local/tomcat, /antweb/deploy/etc)
# and a fixed database address (mysql:3306, database ant). Each Tomcat therefore runs in its own mount namespace
# (unshare -m, needs root), where those paths are the instance's folders and /etc/hosts names the instance's own
# MySQL (its own loopback address, 127.0.0.N:3306) "mysql". Nothing outside the state folder is changed, apart from
# three empty folders made as mount points. Needs: java 21, javac, mysqld, the Tomcat 10 jars in /usr/share/java
# (Ubuntu: libtomcat10-java), root in a throwaway workspace. Never run this on a server.
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO="$(cd "$HERE/../.." && pwd)"
NAME="default"
REPO_GIVEN=""
args=()
while [ $# -gt 0 ]; do
  case "$1" in
    --repo) REPO="$(cd "$2" && pwd)"; REPO_GIVEN=1; shift 2 ;;
    --name) NAME="$2"; shift 2 ;;
    --) shift; args+=("$@"); break ;;
    *) args+=("$1"); shift; if [ ${#args[@]} -ge 1 ]; then case "${args[0]}" in e2e|shoot|mysql) args+=("$@"); break ;; esac; fi ;;
  esac
done
set -- "${args[@]:-}"
case "$NAME" in *[!A-Za-z0-9_-]*|"") echo "localsite: --name takes letters, digits, - and _" >&2; exit 2 ;; esac

ROOT="${ANTWEB_LOCAL_ROOT:-/var/tmp/antweb-localsite}"
STATE="$ROOT/$NAME"
VENDOR="$ROOT/vendor"
WEBAPP="$STATE/webapp"
TOMCAT="$STATE/tomcat"
DEPLOY="$STATE/deploy"
MYDATA="$STATE/mysql"
MYSOCK="$STATE/mysql.sock"
MYPID="$STATE/mysql.pid"
TCPID="$STATE/tomcat.pid"
ACCOUNTS="$STATE/accounts.env"      # local test logins; made at seed time, chmod 600, never printed
TOMCAT_JARS=/usr/share/java
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS 2>/dev/null || true

say() { echo "localsite[$NAME]: $*"; }
die() { echo "localsite[$NAME]: $*" >&2; exit 1; }

# PORT, DBADDR and REPO of an instance are fixed when it is first started (instance.env).
load_instance() {
  [ -e "$STATE/instance.env" ] || return 1
  local repo_now="$REPO"
  # shellcheck disable=SC1091
  . "$STATE/instance.env"
  if [ -n "$REPO_GIVEN" ] && [ "$repo_now" != "$REPO" ]; then
    die "instance $NAME serves $REPO; for $repo_now use another --name (or stop it and remove $STATE)"
  fi
  URL="http://127.0.0.1:$PORT"
}

allocate() {  # a free web port and a loopback address no other instance has
  mkdir -p "$STATE"
  exec 9>"$ROOT/alloc.lock"; flock 9
  python3 - "$ROOT" "$NAME" "$REPO" "${ANTWEB_LOCAL_PORT:-}" > "$STATE/instance.env.new" <<'PY'
import glob, os, re, socket, sys
root, name, repo, want = sys.argv[1:5]
ports, addrs = set(), set()
for f in glob.glob(os.path.join(root, "*", "instance.env")):
    t = open(f).read()
    ports |= {int(x) for x in re.findall(r"^PORT=(\d+)", t, re.M)}
    addrs |= set(re.findall(r"^DBADDR=(\S+)", t, re.M))
def free(addr, port):
    s = socket.socket()
    try:
        s.bind((addr, port)); return True
    except OSError:
        return False
    finally:
        s.close()
port = next(p for p in ([int(want)] if want else []) + list(range(18080, 18180)) if p not in ports and free("127.0.0.1", p))
addr = next(a for a in (f"127.0.0.{n}" for n in range(2, 250)) if a not in addrs and free(a, 3306))
import shlex
print(f"PORT={port}\nDBADDR={addr}\nREPO={shlex.quote(repo)}")
PY
  mv "$STATE/instance.env.new" "$STATE/instance.env"
  flock -u 9
}

preflight() {
  [ "$(id -u)" = 0 ] || die "needs root (mount namespaces); use a throwaway workspace"
  case "$(hostname)" in antweb-prod|staging|antcat-*) die "this is a server ($(hostname)); the local test site is for workspaces only" ;; esac
  if [ -d /root/antweb ] || [ -d /root/antweb-next ]; then die "found /root/antweb*: this looks like an AntWeb server; refusing"; fi
  command -v java >/dev/null && command -v javac >/dev/null || die "java and javac are needed"
  command -v mysqld >/dev/null || die "mysqld is needed (apt-get install mysql-server-core-8.0)"
  command -v unshare >/dev/null || die "unshare (util-linux) is needed"
  ls "$TOMCAT_JARS"/tomcat10-catalina.jar >/dev/null 2>&1 || die "Tomcat 10 jars not in $TOMCAT_JARS (apt-get install libtomcat10-java)"
  [ -d "$REPO/src" ] && [ -d "$REPO/web" ] || die "$REPO is not an AntWeb checkout"
  mkdir -p "$ROOT"
  load_instance || { allocate; load_instance; }
  mkdir -p "$TOMCAT"/{conf,logs/detail,work,temp,lib,webapps} "$DEPLOY/etc"
  # Mount points only: the instance's folders are mounted over them inside its own namespace.
  local p
  for p in /usr/local/antweb /usr/local/tomcat /antweb/deploy; do
    [ -L "$p" ] && case "$(readlink "$p")" in "$ROOT"/*) rm "$p" ;; esac   # links of the first version of this script
    [ -d "$p" ] || mkdir -p "$p"
  done
  ln -sfn "$REPO/doc" "$DEPLOY/doc"
  { grep -vE '[[:space:]]mysql\b' /etc/hosts || true; echo "$DBADDR mysql"; } > "$STATE/hosts"
}

tomcat_cp() {
  local cp="$ROOT/launcher" j
  for j in "$TOMCAT_JARS"/tomcat10-*.jar; do case "$j" in *~*|*i18n*) ;; *) cp="$cp:$j" ;; esac; done
  for j in "$TOMCAT_JARS"/eclipse-jdt-core.jar "$TOMCAT_JARS"/ecj.jar; do [ -e "$j" ] && cp="$cp:$j"; done
  echo "$cp"
}

conf_sum() { { cat "$WEBAPP"/WEB-INF/*.xml "$WEBAPP"/WEB-INF/classes/*.properties 2>/dev/null || true; ls "$WEBAPP/WEB-INF/lib" 2>/dev/null || true; } | md5sum; }

build() {
  mkdir -p "$WEBAPP/WEB-INF/classes" "$WEBAPP/WEB-INF/lib" "$ROOT/launcher"
  # 1. static files and JSPs (what build.xml "prepare" does). Generated folders in the web app are kept.
  cp -ru "$REPO/web/." "$WEBAPP/"
  mkdir -p "$WEBAPP"/{images,workingDir,web/log/upload,web/log/specimen,web/log/worldants,web/log/detail,web/upload,web/genInc,web/curator,web/speciesList/world,web/data,forwards}
  # 2. classes (build.xml "compile"): every source, when any source is newer than the last build
  local stamp="$STATE/classes.stamp" changed=""
  if [ ! -e "$stamp" ] || [ -n "$(find "$REPO/src" "$REPO/WEB-INF/lib" -newer "$stamp" -print -quit)" ]; then
    say "compiling $REPO/src (about a minute)"
    rm -rf "$WEBAPP/WEB-INF/classes.new"; mkdir -p "$WEBAPP/WEB-INF/classes.new"
    find "$REPO/src" -name '*.java' > "$STATE/sources.txt"
    touch "$STATE/classes.stamp.new"
    javac -nowarn -g -encoding UTF-8 -d "$WEBAPP/WEB-INF/classes.new" \
      -cp "$REPO/WEB-INF/lib/*:$TOMCAT_JARS/tomcat10-servlet-api.jar:$TOMCAT_JARS/tomcat10-jsp-api.jar:$TOMCAT_JARS/tomcat10-el-api.jar" \
      @"$STATE/sources.txt" 2> "$STATE/javac.log" || { grep -v '^Note:' "$STATE/javac.log" | tail -30 >&2; die "src/ does not compile (full output: $STATE/javac.log)"; }
    rm -rf "$WEBAPP/WEB-INF/classes"; mv "$WEBAPP/WEB-INF/classes.new" "$WEBAPP/WEB-INF/classes"
    mv "$STATE/classes.stamp.new" "$stamp"
    changed=1
  fi
  # 3. configuration (build.xml copies WEB-INF xml/tld/properties; the container mounts three files)
  local conf_before; conf_before="$(conf_sum)"
  rm -f "$WEBAPP/WEB-INF/lib/"*.jar; cp "$REPO/WEB-INF/lib/"*.jar "$WEBAPP/WEB-INF/lib/"
  cp "$REPO"/WEB-INF/*.xml "$REPO"/WEB-INF/*.tld "$WEBAPP/WEB-INF/"
  cp "$REPO"/WEB-INF/classes/* "$WEBAPP/WEB-INF/classes/" 2>/dev/null || true
  cp "$REPO/WEB-INF/struts-configDbAnt.xml" "$WEBAPP/WEB-INF/struts-configDb.xml"
  cp "$REPO/etc/log4j2.xml" "$WEBAPP/WEB-INF/classes/log4j2.xml"
  cp "$REPO/docker/antweb/platform.properties" "$WEBAPP/WEB-INF/classes/platform.properties"
  # Staging's settings with the local address. isStageMode=true: the tests are written for staging.
  sed -e "s|^site.protocol=.*|site.protocol=http|" -e "s|^site.domain=.*|site.domain=127.0.0.1:$PORT|" \
      -e "s|^site.imgDomainApp=.*|site.imgDomainApp=127.0.0.1:$PORT|" \
      "$REPO/etc/AppResStageDocker.properties" > "$WEBAPP/WEB-INF/classes/AntwebResources.properties"
  mkdir -p "$WEBAPP/doc"; cp "$REPO/doc/release.txt" "$WEBAPP/doc/" 2>/dev/null || true
  [ "$conf_before" = "$(conf_sum)" ] || changed=1
  # 4. Tomcat: the container's web.xml and context.xml, a local server.xml, the launcher
  cp "$REPO/docker/antweb/tomcat/conf/web.xml" "$REPO/docker/antweb/tomcat/conf/context.xml" "$TOMCAT/conf/"
  if [ ! -e "$ROOT/launcher/Launcher.class" ] || [ "$HERE/Launcher.java" -nt "$ROOT/launcher/Launcher.class" ]; then
    javac -nowarn -d "$ROOT/launcher" -cp "$TOMCAT_JARS/tomcat10-catalina.jar" "$HERE/Launcher.java"
  fi
  git -C "$REPO" rev-parse --short HEAD > "$DEPLOY/etc/git-commit" 2>/dev/null || true
  BUILD_CHANGED="$changed"
}

mysql_up() { [ -S "$MYSOCK" ] && mysqladmin --socket="$MYSOCK" -u root ping >/dev/null 2>&1; }
my() { mysql --socket="$MYSOCK" -u root "$@"; }

mysql_start() {
  mysql_up && return 0
  if [ ! -d "$MYDATA/mysql" ]; then
    say "making an empty MySQL data folder"
    rm -rf "$MYDATA"; mysqld --initialize-insecure --user=root --datadir="$MYDATA" >"$STATE/mysql-init.log" 2>&1 || die "mysqld --initialize failed, see $STATE/mysql-init.log"
  fi
  # Settings from docker/mysql/mysql.cnf, with a small buffer pool.
  setsid nohup mysqld --no-defaults --user=root --datadir="$MYDATA" --socket="$MYSOCK" --pid-file="$MYPID" \
    --bind-address="$DBADDR" --port=3306 --mysqlx=OFF --skip-log-bin --default-time-zone=SYSTEM \
    --sql-mode="STRICT_TRANS_TABLES,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION" \
    --group-concat-max-len=15360 --character-set-server=utf8mb3 --collation-server=utf8mb3_general_ci \
    --explicit-defaults-for-timestamp=OFF --innodb-buffer-pool-size=64M --secure-file-priv="" \
    --log-error="$STATE/mysql.log" >/dev/null 2>&1 < /dev/null &
  for _ in $(seq 1 60); do mysql_up && return 0; sleep 0.5; done
  tail -5 "$STATE/mysql.log" >&2; die "MySQL did not start"
}

seed() {
  say "loading the small data set"
  TZ=America/Los_Angeles python3 "$HERE/seed.py" --repo "$REPO" --socket "$MYSOCK" --accounts "$ACCOUNTS" --db-properties "$DEPLOY/etc/db.properties"
}

vendor() {  # scripts the pages load from cdnjs and unpkg, from the npm registry (once); see localsite_browser.py
  command -v npm >/dev/null || { say "npm not found: pages will run without jQuery and Leaflet"; return 0; }
  mkdir -p "$VENDOR"
  local p
  for p in $(python3 "$HERE/localsite_browser.py" --packages); do
    [ -d "$VENDOR/$p/package" ] && continue
    ( cd "$VENDOR" && rm -rf "$p" && mkdir -p "$p" && tgz="$(npm pack --silent "$p" 2>/dev/null | tail -1)" \
        && tar -xzf "$tgz" -C "$p" && rm -f "$tgz" ) || say "could not fetch $p from the npm registry (pages run without it)"
  done
}

tomcat_up() { [ -e "$TCPID" ] && kill -0 "$(cat "$TCPID")" 2>/dev/null; }

tomcat_stop() {
  tomcat_up || { rm -f "$TCPID"; return 0; }
  local pid; pid="$(cat "$TCPID")"
  kill "$pid" 2>/dev/null || true
  for _ in $(seq 1 30); do kill -0 "$pid" 2>/dev/null || break; sleep 0.5; done
  kill -9 "$pid" 2>/dev/null || true
  rm -f "$TCPID"
}

ready() {  # the app answers and has finished loading its caches
  local body; body="$(curl -s -m 20 "$URL/util.do?action=isBusy" 2>/dev/null || true)"   # what /v3.1/site-check asks
  [ -n "$body" ] || return 1
  curl -s -m 30 "$URL/" 2>/dev/null | grep -qi "initializing" && return 1
  curl -s -m 30 -o /dev/null -w '%{http_code}' "$URL/" 2>/dev/null | grep -q '^200$'
}

tomcat_start() {
  tomcat_up && return 0
  local t0=$SECONDS self=""
  # AntWeb calls itself on http://localhost:8080 once after start (AntwebProps.getThisDomainApp). The instance that
  # finds 8080 free gets it; the others start without (the call fails, a warning in antweb.log, pages work).
  if python3 -c 'import socket,sys; s=socket.socket(); s.bind(("127.0.0.1",8080))' 2>/dev/null; then
    self='<Connector port="8080" address="127.0.0.1" protocol="HTTP/1.1" connectionTimeout="20000" URIEncoding="UTF-8" />'
  fi
  sed -e "s/@PORT@/$PORT/" -e "s|@SELF@|$self|" "$HERE/server.xml" > "$TOMCAT/conf/server.xml"
  cat > "$STATE/tomcat-run.sh" <<EOF
#!/bin/sh
# Inside this instance's own mount namespace: AntWeb's fixed paths are this instance's folders.
mount --bind "$WEBAPP" /usr/local/antweb && mount --bind "$TOMCAT" /usr/local/tomcat \\
  && mount --bind "$DEPLOY" /antweb/deploy && mount --bind "$STATE/hosts" /etc/hosts || exit 3
cd /usr/local/tomcat
exec java -Xms256m -Xmx1200m -Djava.awt.headless=true -Dcatalina.base=/usr/local/tomcat -Dcatalina.home=/usr/local/tomcat \\
  -Djava.io.tmpdir=/usr/local/tomcat/temp -Duser.timezone=America/Los_Angeles -Dfile.encoding=UTF-8 \\
  -cp "$(tomcat_cp)" Launcher
EOF
  TZ=America/Los_Angeles setsid nohup unshare -m --propagation private sh "$STATE/tomcat-run.sh" \
      >> "$TOMCAT/logs/catalina.out" 2>&1 < /dev/null &
  echo $! > "$TCPID"
  say "starting Tomcat, waiting for AntWeb to load its caches"
  for _ in $(seq 1 180); do
    tomcat_up || { tail -20 "$TOMCAT/logs/catalina.out" >&2; die "Tomcat stopped; see: run.sh --name $NAME logs"; }
    if ready; then say "ready after $((SECONDS - t0)) s: $URL  (serving $REPO)"; return 0; fi
    sleep 1
  done
  die "AntWeb did not become ready in 3 minutes; see: run.sh --name $NAME logs"
}

need_instance() { load_instance || die "no such instance; start it first: run.sh --name $NAME [--repo DIR] start"; }

case "${1:-}" in
  start)
    preflight; build; vendor; mysql_start
    [ -e "$STATE/seeded" ] || { seed; touch "$STATE/seeded"; }
    tomcat_start
    echo "$URL" ;;
  refresh)
    preflight; build; mysql_start
    if [ -n "$BUILD_CHANGED" ] || ! tomcat_up; then tomcat_stop; tomcat_start; else say "only pages changed: no restart needed"; fi
    echo "$URL" ;;
  seed)
    preflight; mysql_start; tomcat_stop; seed; touch "$STATE/seeded"; build; tomcat_start; echo "$URL" ;;
  stop)
    need_instance; tomcat_stop
    if [ -e "$MYPID" ]; then mysqladmin --socket="$MYSOCK" -u root shutdown 2>/dev/null || kill "$(cat "$MYPID")" 2>/dev/null || true; fi
    say "stopped" ;;
  status)
    need_instance
    tomcat_up && say "Tomcat runs (pid $(cat "$TCPID")), serving $REPO" || say "Tomcat is not running"
    mysql_up && say "MySQL runs (socket $MYSOCK, $DBADDR:3306)" || say "MySQL is not running"
    if tomcat_up && ready; then say "AntWeb answers at $URL"; else say "AntWeb does not answer at $URL"; exit 1; fi ;;
  list)
    for f in "$ROOT"/*/instance.env; do
      [ -e "$f" ] || continue
      ( . "$f"; d="$(dirname "$f")"; up="stopped"; [ -e "$d/tomcat.pid" ] && kill -0 "$(cat "$d/tomcat.pid")" 2>/dev/null && up="running"
        echo "$(basename "$d")  http://127.0.0.1:$PORT  $up  $REPO" )
    done ;;
  logs)
    need_instance; n="${2:-60}"
    for f in "$TOMCAT/logs/catalina.out" "$TOMCAT/logs/antweb.log"; do echo "== $f"; tail -n "$n" "$f" 2>/dev/null || true; done ;;
  env)
    need_instance; [ -e "$ACCOUNTS" ] || die "no accounts yet: run start first"
    echo "export ANTWEB_URL=$URL ANTWEB_LOCAL_HOME=$STATE ANTWEB_LOCAL_VENDOR=$VENDOR PYTHONPATH=$HERE\${PYTHONPATH:+:\$PYTHONPATH}"
    echo "set -a; . $ACCOUNTS; set +a" ;;
  e2e)   # the tests are those of the instance's worktree
    need_instance; shift; [ -e "$ACCOUNTS" ] || die "no accounts yet: run start first"
    set -a; . "$ACCOUNTS"; set +a
    cd "$REPO" && ANTWEB_URL="$URL" ANTWEB_LOCAL_HOME="$STATE" ANTWEB_LOCAL_VENDOR="$VENDOR" PYTHONPATH="$HERE${PYTHONPATH:+:$PYTHONPATH}" \
      exec python3 -m pytest -p localsite_browser -p no:cacheprovider "$@" ;;
  shoot)
    need_instance; shift
    ANTWEB_URL="$URL" ANTWEB_LOCAL_HOME="$STATE" ANTWEB_LOCAL_VENDOR="$VENDOR" exec python3 "$HERE/shoot.py" "$@" ;;
  mysql)
    need_instance; shift; mysql_up || die "MySQL is not running"; my ant "$@" ;;
  url) need_instance; echo "$URL" ;;
  *) sed -n '2,20p' "$0" | sed 's/^# \{0,1\}//'; exit 2 ;;
esac
