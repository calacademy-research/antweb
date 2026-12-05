"""Open Graph tags every public page carries (web/layouts/layout.jsp). Vera de Kok (Wikimedia, 2026-12-05): with
og:site_name the Zotero translator behind Wikipedia's Citoid gives a citation its website title ("AntWeb"); og:type
"website" says what the page is. Before, Citoid read a title and an abstract from AntWeb but no site name."""
import re
from pathlib import Path

LAYOUT = Path(__file__).resolve().parents[2] / "web/layouts/layout.jsp"


def meta(prop, text):
    return re.findall(r'<meta\s+property="%s"\s+content="([^"]*)"\s*/>' % re.escape(prop), text)


def test_site_name_and_type():
    text = LAYOUT.read_text(encoding="utf-8", errors="replace")
    assert meta("og:site_name", text) == ["AntWeb"], meta("og:site_name", text)
    assert meta("og:type", text) == ["website"], meta("og:type", text)
    # the tags a page already had stay, once each
    for prop in ("og:image", "og:title", "og:description"):
        assert len(meta(prop, text)) == 1, prop


if __name__ == "__main__":
    test_site_name_and_type()
    print("ok")
