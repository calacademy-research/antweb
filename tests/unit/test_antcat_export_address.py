"""Where AntWeb fetches AntCat's names file from (the daily update's AntCat import).

The application downloads http://antcat-export:9090/antcat.antweb.txt (SpeciesListUploader.fetchWorldantsUrl); the
name antcat-export is set by extra_hosts in docker-compose.prod.yml and docker-compose.stage.yml. Since 2026-12-18 the
file is served by antcat-prod on its private address 10.124.0.5 (it has written the file nightly since 2026-12-08,
ready about 01:30 Pacific); the droplet antcat-export (10.124.0.4) is closing. Production and staging must name the
same address, and the flow documents must say where the file comes from.

Run: python3 tests/unit/test_antcat_export_address.py   (also in .github/workflows/tests.yaml)
"""
import os
import re

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
ADDRESS = "10.124.0.5"
OLD = "10.124.0.4"


def read(*path):
    return open(os.path.join(ROOT, *path), encoding="utf-8").read()


def main():
    for name in ("docker-compose.prod.yml", "docker-compose.stage.yml"):
        hosts = re.findall(r'^\s*-\s*"antcat-export:([0-9.]+)"\s*$', read(name), re.M)
        assert hosts == [ADDRESS], f"{name}: antcat-export is {hosts}, expected [{ADDRESS}]"
    java = read("src", "org", "calacademy", "antweb", "curate", "speciesList", "SpeciesListUploader.java")
    assert 'fetchWorldantsUrl = "http://antcat-export:9090/antcat.antweb.txt";' in java, "the application's address changed"
    # a skipped night gives yesterday's file: both downloads (the daily update's and an administrator's) check its age
    assert java.count("HttpUtil.downloadToFile(") == 2, "the names file is downloaded in one place, downloadFresh (dev mode without the limit)"
    assert java.count("downloadFresh(urlLoc, fileLoc)") == 2, "both downloads go through downloadFresh"
    fresh = java[java.index("static String downloadFresh("):]
    assert "StaleFile.MAX_AGE_MS" in fresh[:fresh.index("\n  }")], "downloadFresh gives the age limit to the download (StaleFile)"
    http = read("src", "org", "calacademy", "antweb", "util", "HttpUtil.java")
    assert "lastModified(String" not in http, "the date is read from the GET that brings the file, not a second request"
    for doc in (("docs", "flows", "antcat-to-antweb.md"), ("docs", "flows", "nightly.md")):
        text = read(*doc)
        assert ADDRESS in text, f"{doc[-1]} does not name {ADDRESS}"
        for line in text.splitlines():
            if OLD in line:
                assert "until 2026-12-18" in line, f"{doc[-1]} still gives {OLD} as the source: {line[:120]}"
    print("OK")


if __name__ == "__main__":
    main()
