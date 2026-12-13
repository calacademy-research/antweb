<%-- The release number of AntWeb (semver, bumped by the release PR together with .version; CI checks they match).
     Statically included by layouts/layout.jsp, which shows it in the site footer; AntwebUtil.getReleaseNum() reads
     the first quoted text of this file, so this comment holds no quote characters. Docs: docs/RELEASING.md. Tests:
     tests/e2e/test_header_version.py. --%><% antwebRelease = "9.5.0"; %>
