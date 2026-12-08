"""The API documentation (web/documentation/api/apiV3_1-body.jsp, api.do) tells a program what to do when refused.

2026-12-07: a researcher's script kept retrying after HTTP 403 answers from the site's protection; every refused
request counted again and the block grew to weeks, on both sites. The page explained 429 only. It now says that a 403
means the address was blocked: stop the script (retrying extends the block) and write to antweb@antweb.org.
"""
import os
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


class ApiDocsRefusalsTest(unittest.TestCase):

    def test_403_means_stop_and_write(self):
        page = open(os.path.join(ROOT, "web/documentation/api/apiV3_1-body.jsp"), encoding="utf-8").read()
        para = next((p for p in page.split("<p") if "HTTP 403" in p), "")
        self.assertTrue(para, "a paragraph explains HTTP 403")
        self.assertIn("stop", para.lower())
        self.assertIn("retry", para.lower())
        self.assertIn("antweb@antweb.org", para)

    def test_429_still_explained(self):
        page = open(os.path.join(ROOT, "web/documentation/api/apiV3_1-body.jsp"), encoding="utf-8").read()
        self.assertIn("HTTP 429 (Too Many Requests)", page)
        self.assertIn("Retry-After", page)


if __name__ == "__main__":
    unittest.main()
