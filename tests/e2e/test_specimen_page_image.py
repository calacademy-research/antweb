"""The image beside a specimen page's details (specimen-body.jsp, Specimen.getPageImageKey; 2026-12-10).

Before, only profile image number 1 was shown, so a specimen whose profile is number 2 looked image-less until
"Images" was clicked (Bradley Reynolds, 2026-12-10: antweb1008429 and antweb1008430, Hypoponera punctatissima,
Hawaii; head, dorsal and label number 1, profile number 2). Now: profile, head, dorsal (lowest number first), another
view of the ant, else a label image captioned "Label image".
Anonymous and read-only. Unit tests of the choice: test/org/calacademy/antweb/SpecimenPageImageTest.java.
"""
import re

import pytest

from public_pages import assert_ok, imaged_specimen, specimen_page

PAGE_IMAGE = re.compile(r'id="specimen_page_image"[^>]*data-shot="([a-z]+)(\d+)"')


def test_an_imaged_specimen_shows_a_view_of_the_ant():
    code = imaged_specimen()
    r, page = specimen_page(code)
    assert_ok(r, f"specimen.do?code={code}")
    m = PAGE_IMAGE.search(page)
    assert m, f"{code}: no image beside the details"
    assert m.group(1) != "l", f"{code}: shows a label image although it has images of the ant"
    assert "specimen_page_image_caption" not in page


NO_PROFILE_1 = ("antweb1008429", "antweb1008430")


@pytest.mark.parametrize("code", NO_PROFILE_1)
def test_a_specimen_without_profile_1_shows_its_profile_2(code):
    r, page = specimen_page(code)
    if r.status_code != 200 or "Specimen: " not in page:
        pytest.skip(f"{code}: no such specimen on this site")
    m = PAGE_IMAGE.search(page)
    assert m, f"{code}: has images of the ant, but none beside the details"
    assert m.group(1) == "p", m.group(0)
    assert "specimen_page_image_caption" not in page
