"""The "Show results as" bar of the classic search form (search/advancedSearch-body.jsp): its five views and the Search
button fit on one line at desktop width (Brian Fisher 2026-12-19: Compare images wrapped onto a second line). The pills
use a compact font and never break inside; only phones (max-width 700px) may wrap the bar.
"""
import os
import re

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def rule(css, selector):
    m = re.search(re.escape(selector) + r"\s*\{([^}]*)\}", css)
    assert m, "no rule for " + selector
    return m.group(1).replace(" ", "")


def test_pills_are_compact_and_do_not_break():
    jsp = open(os.path.join(ROOT, "web/search/advancedSearch-body.jsp"), encoding="utf-8").read()
    pill = rule(jsp, "label.adv_out span")
    assert "font-size:13px" in pill and "white-space:nowrap" in pill, pill
    bar = rule(jsp, "#adv_submit_bar")
    assert "flex-wrap:nowrap" in bar, bar
    assert "#adv_submit_bar{flex-wrap:wrap;}" in jsp.replace(" ", ""), "phones may not wrap the bar"


if __name__ == "__main__":
    test_pills_are_compact_and_do_not_break()
    print("Show results as: compact pills, one line at desktop width.")
