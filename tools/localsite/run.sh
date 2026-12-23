#!/usr/bin/env bash
# Local AntWeb test site for helpers: no Docker, no network. See docs/runbook.md, "Local test site for helpers".
#
#   tools/localsite/run.sh start     build what changed, start MySQL and Tomcat, load the small data set (first time)
#   tools/localsite/run.sh refresh   after editing: copy web/, recompile src/ if it changed, restart Tomcat if needed
#   tools/localsite/run.sh stop      stop Tomcat and MySQL
#   tools/localsite/run.sh status    what runs, and the address
#   tools/localsite/run.sh logs [N]  the last N (default 60) lines of the Tomcat and AntWeb logs
#   tools/localsite/run.sh seed      empty the database and load the small data set again (restarts Tomcat)
#   tools/localsite/run.sh e2e ARGS  chosen end-to-end tests against it: run.sh e2e tests/e2e/test_browser.py -k code_list
#   tools/localsite/run.sh shoot ... screenshots (tools/localsite/shoot.py): run.sh shoot --as admin /curate.do
#   tools/localsite/run.sh env       shell lines for running pytest yourself: eval "$(tools/localsite/run.sh env)"
#   tools/localsite/run.sh mysql     a mysql prompt on the local database (or: run.sh mysql -e "select ...")
#
# Needs: java 21, javac, mysqld, the Tomcat 10 jars in /usr/share/java (Ubuntu: libtomcat10-java), and root in a
# throwaway workspace, because AntWeb reads fixed paths (/usr/local/antweb, /usr/local/tomcat, /antweb/deploy,
# database host "mysql"). The script makes those as symbolic links into its state folder and refuses to touch
# anything there that it did not make. Never run this on a server.
set -euo pipefail

REPO="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
HERE="$REPO/tools/localsite"
STATE="${ANTWEB_LOCAL_HOME:-/var/tmp/antweb-localsite}"
PORT="${ANTWEB_LOCAL_PORT:-18080}"
URL="http://127.0.0.1:$PORT"
DBADDR="${ANTWEB_LOCAL_DB_ADDR:-127.0.0.2}"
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

say() { echo "localsite: $*"; }
die() { echo "localsite: $*" >&2; exit 1; }

link() {  # link <path> <target>: a symbolic link we own, or stop
  local path="$1" target="$2"
  if [ -L "$path" ]; then
    [ "$(readlink "$path")" = "$target" ] && return 0
    case "$(readlink "$path")" in */antweb-localsite/*|"$STATE"/*) rm "$path" ;; *) die "$path is a link to $(readlink "$path"), not made by this script; not touching it" ;; esac
  elif [ -e "$path" ]; then
    die "$path exists and was not made by this script (is this a real AntWeb machine?); not touching it"
  fi
  mkdir -p "$(dirname "$path")"; ln -s "$target" "$path"
}

preflight() {
  [ "$(id -u)" = 0 ] || die "needs root (fixed paths under /usr/local and /antweb); use a throwaway workspace"
  case "$(hostname)" in antweb-prod|staging|antcat-*) die "this is a server ($(hostname)); the local test site is for workspaces only" ;; esac
  if [ -d /root/antweb ] || [ -d /root/antweb-next ]; then die "found /root/antweb*: this looks like an AntWeb server; refusing"; fi
  command -v java >/dev/null && command -v javac >/dev/null || die "java and javac are needed"
  command -v mysqld >/dev/null || die "mysqld is needed (apt-get install mysql-server-core-8.0)"
  ls "$TOMCAT_JARS"/tomcat10-catalina.jar >/dev/null 2>&1 || die "Tomcat 10 jars not in $TOMCAT_JARS (apt-get install libtomcat10-java)"
  mkdir -p "$STATE" "$TOMCAT"/{conf,logs/detail,work,temp,lib,webapps} "$DEPLOY/etc"
  # /usr/local/antweb: a link into the state folder; where a plain folder is already there (AntWeb's Java unit
  # tests write logs to /usr/local/antweb/web/log), the web app is built inside it and nothing of theirs is removed.
  if [ -d /usr/local/antweb ] && [ ! -L /usr/local/antweb ]; then WEBAPP=/usr/local/antweb; else link /usr/local/antweb "$WEBAPP"; fi
  link /usr/local/tomcat "$TOMCAT"
  link /antweb/deploy "$DEPLOY"
  ln -sfn "$REPO/doc" "$DEPLOY/doc"
  # AntWeb's code has the database address mysql:3306 built in. The local MySQL listens on 127.0.0.2:3306 (its own
  # loopback address, so a MySQL already on 127.0.0.1:3306 is left alone) and /etc/hosts names it "mysql".
  if ! grep -qE "^$DBADDR[[:space:]]+mysql\b" /etc/hosts; then
    grep -qE '[[:space:]]mysql\b' /etc/hosts && die "/etc/hosts already names a host mysql; not changing it"
    echo "$DBADDR mysql   # antweb-localsite" >> /etc/hosts
  fi
}

tomcat_cp() {
  local cp="$STATE/launcher"
  for j in "$TOMCAT_JARS"/tomcat10-*.jar; do case "$j" in *~*|*i18n*) ;; *) cp="$cp:$j" ;; esac; done
  for j in "$TOMCAT_JARS"/eclipse-jdt-core.jar "$TOMCAT_JARS"/ecj.jar; do [ -e "$j" ] && cp="$cp:$j"; done
  echo "$cp"
}

conf_sum() { { cat "$WEBAPP"/WEB-INF/*.xml "$WEBAPP"/WEB-INF/classes/*.properties 2>/dev/null || true; ls "$WEBAPP/WEB-INF/lib" 2>/dev/null || true; } | md5sum; }

build() {
  mkdir -p "$WEBAPP/WEB-INF/classes" "$WEBAPP/WEB-INF/lib" "$STATE/launcher"
  # 1. static files and JSPs (what build.xml "prepare" does). Generated folders in the web app are kept.
  cp -ru "$REPO/web/." "$WEBAPP/"
  mkdir -p "$WEBAPP"/{images,workingDir,web/log/upload,web/log/specimen,web/log/worldants,web/log/detail,web/upload,web/genInc,web/curator,web/speciesList/world,web/data,forwards}
  # 2. classes (build.xml "compile"): every source, when any source is newer than the last build
  local stamp="$STATE/classes.stamp" changed=""
  if [ ! -e "$stamp" ] || [ -n "$(find "$REPO/src" "$REPO/WEB-INF/lib" -newer "$stamp" -print -quit)" ]; then
    say "compiling src/ (about a minute)"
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
  sed "s/@PORT@/$PORT/" "$HERE/server.xml" > "$TOMCAT/conf/server.xml"
  if [ ! -e "$STATE/launcher/Launcher.class" ] || [ "$HERE/Launcher.java" -nt "$STATE/launcher/Launcher.class" ]; then
    javac -nowarn -d "$STATE/launcher" -cp "$TOMCAT_JARS/tomcat10-catalina.jar" "$HERE/Launcher.java"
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
    --explicit-defaults-for-timestamp=OFF --innodb-buffer-pool-size=128M --secure-file-priv="" \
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
  mkdir -p "$STATE/vendor"
  local p
  for p in $(python3 "$HERE/localsite_browser.py" --packages); do
    [ -d "$STATE/vendor/$p/package" ] && continue
    ( cd "$STATE/vendor" && rm -rf "$p" && mkdir -p "$p" && tgz="$(npm pack --silent "$p" 2>/dev/null | tail -1)" \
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
  local t0=$SECONDS
  cd "$TOMCAT"
  TZ=America/Los_Angeles setsid nohup java -Xms256m -Xmx1500m -Djava.awt.headless=true \
      -Dcatalina.base=/usr/local/tomcat -Dcatalina.home=/usr/local/tomcat -Djava.io.tmpdir="$TOMCAT/temp" \
      -Duser.timezone=America/Los_Angeles -Dfile.encoding=UTF-8 \
      -cp "$(tomcat_cp)" Launcher >> "$TOMCAT/logs/catalina.out" 2>&1 < /dev/null &
  echo $! > "$TCPID"
  cd "$REPO"
  say "starting Tomcat, waiting for AntWeb to load its caches"
  for _ in $(seq 1 180); do
    tomcat_up || { tail -20 "$TOMCAT/logs/catalina.out" >&2; die "Tomcat stopped; see: tools/localsite/run.sh logs"; }
    if ready; then say "ready after $((SECONDS - t0)) s: $URL"; return 0; fi
    sleep 1
  done
  die "AntWeb did not become ready in 3 minutes; see: tools/localsite/run.sh logs"
}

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
    tomcat_stop
    if [ -e "$MYPID" ]; then mysqladmin --socket="$MYSOCK" -u root shutdown 2>/dev/null || kill "$(cat "$MYPID")" 2>/dev/null || true; fi
    say "stopped" ;;
  status)
    tomcat_up && say "Tomcat runs (pid $(cat "$TCPID"))" || say "Tomcat is not running"
    mysql_up && say "MySQL runs (socket $MYSOCK, $DBADDR:3306)" || say "MySQL is not running"
    if tomcat_up && ready; then say "AntWeb answers at $URL"; else say "AntWeb does not answer at $URL"; exit 1; fi ;;
  logs)
    n="${2:-60}"
    for f in "$TOMCAT/logs/catalina.out" "$TOMCAT/logs/antweb.log"; do echo "== $f"; tail -n "$n" "$f" 2>/dev/null || true; done ;;
  env)
    [ -e "$ACCOUNTS" ] || die "no accounts yet: run start first"
    echo "export ANTWEB_URL=$URL ANTWEB_LOCAL_HOME=$STATE PYTHONPATH=$HERE\${PYTHONPATH:+:\$PYTHONPATH}"
    echo "set -a; . $ACCOUNTS; set +a" ;;
  e2e)   # run.sh e2e tests/e2e/test_browser.py -k "code_list"   (any pytest arguments)
    shift; [ -e "$ACCOUNTS" ] || die "no accounts yet: run start first"
    set -a; . "$ACCOUNTS"; set +a
    cd "$REPO" && ANTWEB_URL="$URL" ANTWEB_LOCAL_HOME="$STATE" PYTHONPATH="$HERE${PYTHONPATH:+:$PYTHONPATH}" \
      exec python3 -m pytest -p localsite_browser -p no:cacheprovider "$@" ;;
  shoot)
    shift; ANTWEB_URL="$URL" ANTWEB_LOCAL_HOME="$STATE" exec python3 "$HERE/shoot.py" "$@" ;;
  mysql)
    shift; mysql_up || die "MySQL is not running"; my ant "$@" ;;
  url) echo "$URL" ;;
  *) sed -n '2,14p' "$0" | sed 's/^# \{0,1\}//'; exit 2 ;;
esac
