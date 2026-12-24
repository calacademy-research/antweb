#!/usr/bin/env bash
# Sets the day the "lists of names" default of API v4 went live (api_v4.NAMES_SINCE) in the four places that give it:
# api/v3.1/api_v4.py, web/documentation/api/apiV3_1-body.jsp, web/llms.txt and docs/flows/api.md.
#   bash tools/api/set-names-since.sh 2027-01-05
# Run it in a checkout before the merge, then commit. tests/unit/test_api_taxon_lists.py checks that the four agree.
# It changes files in the checkout only; never run it on a server.
set -euo pipefail
new="${1:-}"
case "$new" in [0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]) ;; *) echo "usage: $0 YYYY-MM-DD" >&2; exit 2 ;; esac
cd "$(dirname "${BASH_SOURCE[0]}")/../.."
old="$(sed -n "s/^NAMES_SINCE = '\\(.*\\)'$/\\1/p" api/v3.1/api_v4.py)"
[ -n "$old" ] || { echo "NAMES_SINCE not found in api/v3.1/api_v4.py" >&2; exit 1; }
sed -i "s/^NAMES_SINCE = '$old'$/NAMES_SINCE = '$new'/" api/v3.1/api_v4.py
sed -i "s|<b>Lists of names</b> (since $old)|<b>Lists of names</b> (since $new)|" web/documentation/api/apiV3_1-body.jsp
sed -i "s|^\\*\\*Lists of names (since $old):\\*\\*|**Lists of names (since $new):**|" web/llms.txt
sed -i "s|^\\*\\*Live since:\\*\\* $old |**Live since:** $new |" docs/flows/api.md
echo "lists of names: live since $old -> $new"
grep -c "since $new" web/documentation/api/apiV3_1-body.jsp web/llms.txt
grep -c "Live since:\\*\\* $new" docs/flows/api.md
