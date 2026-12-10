#!/usr/bin/env python3
"""The site's name is written AntWeb (Brian 2026-12-09): browser-tab titles, headings and page text said "Antweb"
in many places ("Country Comoros - Antweb", "Antweb Statistics"). No page file shows the word "Antweb" any more.

Not changed on purpose (Brian 2026-12-09): the API's name in its JSON answers ("Antweb API v4", read by programs),
log lines, class names and file names. Email subjects, upload-report messages and tooltips set in Java are changed.
"""
import os
import re
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
WORD = re.compile(r"(?<![A-Za-z./\"@_])Antweb(?![A-Za-z.(_]|\s*=)|\"Antweb(?![A-Za-z.(_])|(?<![A-Za-z./])Antweb\"")
# a file name in a link, kept as it is on disk
ALLOWED = ("Submitting_image_files_to_Antweb",)
# Text set in Java that a visitor, a curator or an email reader sees. Log lines and the API's name stay.
JAVA_TEXT = {
    "src/org/calacademy/antweb/util/LogMgrAction.java": [">AntWeb Log</a>", ">AntWeb Info Log</a>"],
    "src/org/calacademy/antweb/util/Emailer.java": ['"AntWeb Server Message"'],
    "src/org/calacademy/antweb/util/AntwebSystem.java": ['String subject = "AntWeb " + message;'],
    "src/org/calacademy/antweb/util/DBStatus.java": ['"AntWeb Server Busy"'],
    "src/org/calacademy/antweb/util/UtilAction.java": ['"Test Message from AntWeb"'],
    "src/org/calacademy/antweb/util/UtilDataAction.java": ['"All AntWeb regenerated"'],
    "src/org/calacademy/antweb/util/QueryManager.java": ["issues for AntWeb developers"],
    "src/org/calacademy/antweb/upload/UploadReportPage.java": ['"AntWeb version"'],
    "src/org/calacademy/antweb/upload/MessageMgr.java": ["Not valid AntWeb Biogeographic Regions", "Not AntWeb valid countries",
                                                         "Not valid AntWeb adm1", "most AntWeb services"],
    "src/org/calacademy/antweb/geolocale/GeolocaleTaxon.java": ["<a title='AntWeb curator'>"],
    "src/org/calacademy/antweb/Source.java": ["<a title='AntWeb curator'>"],
}
JAVA_TITLES = {
    "src/org/calacademy/antweb/PageAction.java": '"AntWeb - " + name',
    "src/org/calacademy/antweb/util/Check.java": '"AntWeb is currently',
    "src/org/calacademy/antweb/util/ListAction.java": '"AntWeb Liked Pictures List"',
    "src/org/calacademy/antweb/util/RecentDescEditsAction.java": '"AntWeb Recent Description Edits"',
    "src/org/calacademy/antweb/search/DescEditSearchAction.java": 'Made to AntWeb"',
    "src/org/calacademy/antweb/search/RecentImageSearchAction.java": 'Uploaded to AntWeb"',
}


def page_files():
    for base, _dirs, files in os.walk(os.path.join(ROOT, "web")):
        for name in files:
            if name.endswith((".jsp", ".jspf", ".html")):
                yield os.path.join(base, name)


class SiteNameSpellingTest(unittest.TestCase):

    def test_no_page_shows_antweb_with_a_small_w(self):
        found = []
        for path in page_files():
            with open(path, encoding="utf-8", errors="replace") as f:
                text = f.read()
            text = re.sub(r"<%--.*?--%>", lambda m: "\n" * m.group(0).count("\n"), text, flags=re.S)
            for n, line in enumerate(text.split("\n"), 1):
                stripped = line.strip()
                if stripped.startswith(("//", "*", "/*", "<!--", "<%@")) or any(a in line for a in ALLOWED):
                    continue
                if WORD.search(line):
                    found.append("%s:%d: %s" % (os.path.relpath(path, ROOT), n, stripped[:90]))
        self.assertEqual(found, [], "\n" + "\n".join(found))

    def test_titles_and_messages_set_in_java(self):
        for rel, wanted in JAVA_TITLES.items():
            with open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace") as f:
                self.assertIn(wanted, f.read(), rel)

    def test_text_set_in_java_for_readers(self):
        for rel, wanted in JAVA_TEXT.items():
            with open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace") as f:
                src = f.read()
            for w in wanted:
                self.assertIn(w, src, rel)
            for old in ("Antweb Server", ">Antweb Log<", ">Antweb Info Log<", "Antweb curator", "Antweb version", "valid Antweb", "Antweb valid", "Antweb services",
                        "from Antweb\"", "Antweb developers", "All Antweb regenerated", '"Antweb " + message'):
                self.assertNotIn(old, src, rel)


if __name__ == "__main__":
    unittest.main()
