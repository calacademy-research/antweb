"""The images at the top of a specimen page's Overview (specimen-body.jsp, SpecimenShow.overviewShots).

2026-12-10: only profile image number 1 was shown beside the details, so a specimen whose profile is number 2 looked
image-less until "Images" was clicked (Bradley Reynolds: antweb1008429 and antweb1008430, Hypoponera punctatissima,
Hawaii; head, dorsal and label number 1, profile number 2); the page then showed one image: profile, else head,
dorsal, another view, a label.
2026-12-21 (review): that one image was cut to a square, so heads and scale bars were cut off. The Overview now shows
the head, profile, dorsal and label image (the lowest number of each), whole, in a row, each linked to the big image;
a specimen without images says "No images of this specimen".
Anonymous and read-only. Unit tests of the choice: test/org/calacademy/antweb/util/SpecimenShowTest.java.
"""
import re

import pytest

from public_pages import assert_ok, imaged_specimen, specimen_page

SHOT = re.compile(r'<a id="specimen_shot_([a-z])\d+" data-shot="([a-z])(\d+)"[^>]*href="[^"]*bigPicture\.do\?name=[^"]*&amp;shot=([a-z])&amp;number=(\d+)"')


def _shots(page):
    row = re.search(r'<div id="specimen_shots">(.*?)</div>', page, re.S)
    return SHOT.findall(row.group(1)) if row else []


def test_an_imaged_specimen_shows_its_views_in_order():
    code = imaged_specimen()
    r, page = specimen_page(code)
    assert_ok(r, f"specimen.do?code={code}")
    shots = _shots(page)
    assert shots, f"{code}: no images at the top of the Overview"
    kinds = [s[0] for s in shots]
    assert kinds == [k for k in "hpdl" if k in kinds], f"{code}: order {kinds}"
    assert any(k != "l" for k in kinds), f"{code}: only a label image although it has images of the ant"
    for ident, shot, number, link_shot, link_number in shots:
        assert ident == shot == link_shot and number == link_number, (ident, shot, number, link_shot, link_number)
    assert 'id="specimen_no_images"' not in page
    assert 'id="specimen_page_image"' not in page, "the one image cut to a square is back"


NO_PROFILE_1 = ("antweb1008429", "antweb1008430")


@pytest.mark.parametrize("code", NO_PROFILE_1)
def test_a_specimen_without_profile_1_shows_its_profile_2(code):
    r, page = specimen_page(code)
    if r.status_code != 200 or 'id="specimen_tabs"' not in page:
        pytest.skip(f"{code}: no such specimen on this site")
    profile = [s for s in _shots(page) if s[0] == "p"]
    assert profile, f"{code}: has a profile image, but none at the top of the Overview"
    assert profile[0][2] == "2", profile
