"""Image tiles say what their two numbers count (visitor reviews, 22 Dec 2026).

On a place's Images tab with Shot: Head (the tile view, taxonChildImageSet.jsp) a tile read "1 Specimen" and
"70 Images": the specimens of the name in the place (its row of the place's list, TaxonSet) beside the images of the
name in all AntWeb (ImagesAnywhere.childImages), unlabelled. Now "1 specimen here · 70 images in AntWeb", from the
numbers the page already has (ImagesAnywhere.tileCounts; no query). The Java rules are in TileCountsTest; this reads
the page and the reader of the end-to-end tests.

Run: python3 tests/unit/test_tile_counts.py
"""
import os
import re
import types

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))


def read(*parts):
    with open(os.path.join(ROOT, *parts), encoding="utf-8", errors="replace") as f:
        return f.read()


def test_the_tile_writes_both_numbers_through_one_helper():
    jsp = read("web", "taxonChildImageSet.jsp")
    start = jsp.index('<div class="data_left">')
    tile = jsp[start:jsp.index('<div class="data_checkbox"', start)]
    assert "ImagesAnywhere.tileCounts(thisChild, overview, tilePlaceSpecimens)" in tile
    assert "getNextSubtaxon(1)" not in tile, "the tile still writes the unlabelled count of the place"
    assert "ImagesAnywhere.childImages(thisChild, overview)" not in tile, "the tile still writes the unlabelled image count"
    # a specimen's tile is as before: its own images, the labels apart
    assert "ImageCounts.text(thisChild.getImages())" in tile
    # one line that never wraps under the tile; the whole text as a tooltip
    assert 'class="tile_counts"' in tile and "ImagesAnywhere.tileCountsText(thisChild, overview, tilePlaceSpecimens)" in tile
    css = read("web", "common", "antweb.css")
    rule = re.search(r"\.tile_counts\s*\{([^}]*)\}", css)
    assert rule, "no style for the line of a tile"
    flat = rule.group(1).replace(" ", "")
    assert "white-space:nowrap" in flat and "text-overflow:ellipsis" in flat and "overflow:hidden" in flat, rule.group(1)


def test_no_query_for_it():
    java = read("src", "org", "calacademy", "antweb", "ImagesAnywhere.java")
    body = java[java.index("public static String tileScope("):]
    body = body[:body.index("/** \"from Indonesia\"")] if '/** "from Indonesia"' in body else body[:3000]
    assert "Connection" not in body and "Db(" not in body and "executeQuery" not in body


def _numbers_images():
    """tests/e2e/test_numbers_images.py's reader, loaded without the site (its helpers stubbed)."""
    path = os.path.join(ROOT, "tests", "e2e", "test_numbers_images.py")
    src = read("tests", "e2e", "test_numbers_images.py")
    start, end = src.index("def _num(text):"), src.index("def no_image_list(html):")
    ns = types.SimpleNamespace(
        n=lambda s: int(str(s).replace(",", "")),
        text_of=lambda h: re.sub(r"\s+", " ", re.sub(r"<[^>]+>", "", h)).strip())
    scope = {"re": re, "ns": ns, "unescape": __import__("html").unescape, "parse_qs": __import__("urllib.parse").parse.parse_qs}
    exec(compile(src[start:end], path, "exec"), scope)
    return scope


def test_the_end_to_end_reader_reads_the_new_tile():
    m = _numbers_images()
    tile = ('<div class="slide medium"><div class="name"><a href="images.do?genus=camponotus&species=cervicalis">Camponotus cervicalis</a></div>'
            '<span class="tile_counts" title="x"><span id="next_in_taxon"><span class=\'numbers\'>1</span> specimen here</span> &middot; '
            '<span class="tile_images"><span class=\'numbers\'>1,070</span> images in AntWeb</span></span>')
    none = tile.replace("<span class='numbers'>1,070</span> images in AntWeb", "no images in AntWeb").replace("cervicalis", "aro")
    one = tile.replace("<span class='numbers'>1,070</span> images in AntWeb", "<span class='numbers'>1</span> image").replace("cervicalis", "mus")
    old = ('<div class="slide medium"><div class="name"><a href="images.do?genus=x&species=old">X old</a></div>'
           '<span style="float:right; text-align:right;"><span class=\'numbers\'>5</span> Images</span>')
    got = m["default_view_children"](tile + none + one + old)
    assert [c[2] for c in got] == [1070, 0, 1, 5], got


if __name__ == "__main__":
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
            print("ok", name)
