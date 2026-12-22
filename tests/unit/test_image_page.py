"""The large image page (bigPicture.do, web/bigPicture-body.jsp) and the specimen Images tab (specimenImages.do,
web/specimenImages-body.jsp), reviewers' findings of 2026-12-21, read from the templates.

Image page: "Date Uploaded: null" for an image without a date, and a time nobody needs; no way to step between a
specimen's images; "Back" was the browser's back; thumbnails without names; no licence beside the image; "View
Highest Resolution" opened a TIFF without saying so; the image had no alt text. Images tab: thumbnails without names.

The rules (names, order, the day, alt text) are org.calacademy.antweb.ImageShots, tested in
test/org/calacademy/antweb/ImageShotsTest.java; in a browser: tests/e2e/test_specimen_pages.py and
tests/e2e/test_browser_clicks.py (arrow keys).
"""
import os
import re
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace", newline="") as f:
        return f.read()


class ImagePageTest(unittest.TestCase):

    def setUp(self):
        self.big = read("web/bigPicture-body.jsp")
        self.tab = read("web/specimenImages-body.jsp")

    def test_no_date_line_without_a_date_and_no_time(self):
        self.assertNotIn("<%= date %>", self.big, "the raw database value: null, or a date with its time")
        line = next(l for l in self.big.splitlines() if "Date Uploaded:" in l)
        self.assertIn("uploadDay", line)
        self.assertIn("ImageShots.uploadDay(", self.big)
        self.assertRegex(self.big, r"if \(!uploadDay\.isEmpty\(\)\) \{ %>\s*<li><b>Date Uploaded:")

    def test_previous_and_next_links_and_arrow_keys(self):
        self.assertIn("ImageShots.ordered(", self.big)
        self.assertIn("ImageShots.previous(", self.big)
        self.assertIn("ImageShots.next(", self.big)
        self.assertRegex(self.big, r'<a id="image_prev" rel="prev" href="<%= Html\.escAttr\(')
        self.assertRegex(self.big, r'<a id="image_next" rel="next" href="<%= Html\.escAttr\(')
        script = self.big[self.big.index('<script id="image_keys">'):]
        script = script[:script.index("</script>")]
        for word in ('"keydown"', "ArrowLeft", "ArrowRight", "image_prev", "image_next"):
            self.assertIn(word, script)
        # typing in a search box, or a browser shortcut (Alt+Left is Back), must not change the image
        for word in ("altKey", "ctrlKey", "metaKey", "input", "textarea", "select", "isContentEditable"):
            self.assertIn(word, script)
        self.assertNotIn("src=", script, "no library")

    def test_back_goes_to_the_specimen(self):
        self.assertNotIn("history.back()", self.big)
        # the Overview, or the Images tab the image was opened from (SpecimenShow.backUrl, 2026-12-21)
        self.assertIn('<a id="back_to_specimen" href="<%= Html.escAttr(org.calacademy.antweb.util.SpecimenShow.backUrl(', self.big)
        self.assertIn('">Back to specimen</a>', self.big)

    def test_thumbnails_are_named_and_the_current_one_marked(self):
        thumbs = self.big[self.big.index("shotsToShow"):self.big.index('id="photo_metadata"')]
        self.assertIn('class="shot_cell', thumbs)
        self.assertIn("ImageShots.label(thisKey)", thumbs)
        self.assertIn('aria-current="true"', thumbs)
        self.assertIn("shot_label current", thumbs)
        css = read("web/common/antweb.css")
        for selector in (".shot_cell {", ".shot_cell .shot_label {", ".shot_cell .shot_label.current {"):
            self.assertIn(selector, css)

    def test_licence_line_under_the_image(self):
        after = self.big[self.big.index('class="big_picture"'):]
        line = after[after.index('id="image_licence"'):]
        line = line[:line.index("</p>")]
        self.assertLess(after.index('id="image_licence"'), after.index("/common/imageUse.jsp"), "right under the image")
        self.assertIn("Html.esc(photographer)", line)
        self.assertIn("License.URL", line)
        self.assertIn("License.NAME", line)
        self.assertIn('rel="license"', line)
        licence = read("src/org/calacademy/antweb/util/License.java")
        self.assertIn('NAME = "CC BY 4.0"', licence)
        self.assertIn('URL = "https://creativecommons.org/licenses/by/4.0/"', licence)

    def test_original_file_is_labelled_and_a_large_jpeg_offered(self):
        self.assertNotIn("View Highest Resolution", self.big)
        self.assertIn("ImageShots.originalLabel(", self.big)
        jpeg = next(l for l in self.big.splitlines() if 'id="large_jpeg"' in l)
        self.assertIn("theImage.getHighres()", jpeg)
        self.assertIn(">Large JPEG</a>", jpeg)
        self.assertLess(self.big.index('id="large_jpeg"'), self.big.index('id="original_file"'))

    def test_the_image_has_alt_text(self):
        img = re.search(r'<div class="big_picture">\s*<img [^\n]*', self.big).group(0)
        self.assertIn('alt="<%= Html.escAttr(ImageShots.alt(', img)

    def test_exif_and_debug_lines_stay_admin_only(self):
        admin = self.big.index("if (LoginMgr.isAdmin(request)) { %>")
        for marker in ("<li><b>EXIF data:</b></li>", "<li><b>image:</b></li>", "<li><%= theImage %></li>"):
            self.assertGreater(self.big.index(marker), admin, marker)
        self.assertNotIn("isDirectory", self.big)

    def test_line_endings_kept(self):
        for name, text in (("bigPicture-body.jsp", self.big), ("specimenImages-body.jsp", self.tab)):
            self.assertEqual(text.count("\n"), text.count("\r\n"), name + " has CRLF line endings throughout")

    def test_images_tab_names_each_thumbnail(self):
        grid = self.tab[self.tab.index("for (String shot : shotsToShow)"):self.tab.index("/common/imagesDefinition.jsp")]
        self.assertEqual(grid.count('<div class="shot_cell'), 2, "both views (all images, and the cropped grid)")
        self.assertEqual(grid.count('<div class="shot_label"><%= Html.esc(ImageShots.label(thisKey)) %></div>'), 2)
        phone = read("web/common/responsive.css")
        self.assertIn("#page_data .shot_cell {", phone)
        self.assertIn("#page_data .shot_cell .slide.medium {", phone)

    def test_image_dir_link_is_spaced_and_admin_only(self):
        line = next(l for l in self.tab.splitlines() if "Image Dir" in l)
        self.assertIn("Go to: <a ", line)
        before = self.tab[:self.tab.index("Image Dir")]
        self.assertIn("if (LoginMgr.isAdmin(request)) { %>", before[-400:])


if __name__ == "__main__":
    unittest.main()
