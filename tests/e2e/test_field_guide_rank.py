"""The field guide checks the rank it is asked for, as the list page does (2026-12-31), on the running site. Anonymous
and read-only."""
import pytest

from public_pages import assert_ok, fetch


@pytest.mark.parametrize("rank", ["nonsense", "subgenus", "Genus"])
def test_a_rank_the_field_guide_cannot_show_gets_the_list_pages_answer(rank):
    path = "/fieldGuide.do?countryName=Comoros&rank=" + rank
    r = fetch(path)
    assert r.status_code < 500, (path, r.status_code)
    assert "invalid rank:" + rank in r.text, path


def test_the_field_guide_of_a_place_still_opens_for_a_rank_it_shows():
    path = "/fieldGuide.do?countryName=Comoros&rank=genus"
    r = fetch(path)
    assert_ok(r, path)
    assert "invalid rank" not in r.text
    assert "Field Guide" in r.text or "field guide" in r.text.lower()
