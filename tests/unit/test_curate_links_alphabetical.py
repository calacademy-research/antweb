"""The Curate page's lists of links are in alphabetical order within each section.

Brian Fisher (administrator), 22 Dec 2026: he could not find "Feedback" among the Reports of the Curate page,
because the lists were in no order: "should we alphabetize each section? then I would have found it".

Each section is a card (a heading with its own <ul class="aw-links">) in web/curate/curate-body.jsp or
web/curate/curatorLinks.jsp. Within a section the top-level items are ordered by the visible text of their link
(for an item without a link, such as the Site Warning form, by its bold label), ignoring case and a leading "The ".
The order is checked in the source, over all items whatever condition is around them, so what any one kind of
user sees is in order too. No link may be lost: the addresses are those of the files at commit 54d8e538.

One deliberate exception (Brian Fisher, 23 Dec 2026): "Restart server now" is the LAST item of "Administrator
functions", set apart from the alphabetical list: a restart control between two ordinary links invites a slip.
The rest of that section stays alphabetical.
"""
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
FILES = ("web/curate/curate-body.jsp", "web/curate/curatorLinks.jsp")

# Sections whose order carries meaning (numbered steps, a workflow) are named here by the card's id and are not
# checked. There is none: the numbered notes of the upload form are an <ol> without links of their own, not a
# list of links.
DELIBERATE_SEQUENCES = ()

# The one item that is not in its alphabetical place: by the card's id, the label that goes last in that card
# (Brian Fisher, 23 Dec 2026). Every other item of the card, and every other card, is alphabetical.
LAST_BY_DESIGN = {"curate-admin-functions": "Restart server now"}

# The cards with a list of links, in the order of the page.
SECTIONS = {
    "web/curate/curate-body.jsp": ["curate-image-upload", "curate-uploads", "curate-names", "curate-readonly",
                                   "curate-account"],
    "web/curate/curatorLinks.jsp": ["curate-manager-tools", "curate-admin-functions", "curate-reports"],
}

# Every href of the two files as they were at commit 54d8e538 (git show 54d8e538:<file>), sorted.
# Since then: possibleOutliers.do (the curators' page of possible distribution outliers, pull request 516); and
# distributionOutliers.do taken off the Curate page on purpose (Brian Fisher, 23 Dec 2026: "why two links: makes it
# confusing"): administrators reach the counts from the page Possible distribution outliers
# (test_the_outliers_have_one_link below).
HREFS_BEFORE = {
    "web/curate/curate-body.jsp": [  # 17
        '<%= AntwebProps.getDomainApp() %>/imageUploader.do',
        '<%= AntwebProps.getDomainApp() %>/specimenListLookup.do',
        '<%= AntwebProps.getDomainApp() %>/validateSpeciesList.do',
        '<%= domainApp %>/countCheck.do',
        '<%= domainApp %>/curatorFiles.do',
        '<%= domainApp %>/datesToCheck.do',   # dates of 1905 to check (29 Dec 2026, D-742)
        '<%= domainApp %>/documentation.do',
        '<%= domainApp %>/feedback.do',   # a curator's reports of something amiss (29 Dec 2026, D-743)
        '<%= domainApp %>/genusConceptRules.do',
        '<%= domainApp %>/jobStatus.do',
        '<%= domainApp %>/jobStatus.do',
        '<%= domainApp %>/listImageUploads.do?groupId=<%= accessGroup.getId() %>',
        '<%= domainApp %>/listSpecimenUploads.do?groupId=<%= accessGroup.getId() %>',
        '<%= domainApp %>/nameUpdates.do',
        '<%= domainApp %>/possibleOutliers.do',
        '<%= domainApp %>/query.do?name=worldantsUploads',
        '<%= domainApp %>/redFlags.do',
        '<%= secureDomainApp %>/curator.do?id=<%= (accessLogin.getId()) %>',
        '<%= secureDomainApp %>/viewLogin.do?id=<%= (accessLogin.getId()) %>',
    ],
    "web/curate/curatorLinks.jsp": [  # 30
        '<%= domainApp %>/addUploader.do',
        '<%= domainApp %>/adminAlert.do',
        '<%= domainApp %>/apiKeys.do',
        '<%= domainApp %>/artists.do',
        '<%= domainApp %>/bioregionMapMgr.do',
        '<%= domainApp %>/dailyUpdate.do',
        '<%= domainApp %>/dataExtract.do',
        '<%= domainApp %>/feedback.do',
        '<%= domainApp %>/geolocaleMgr.do',
        '<%= domainApp %>/introducedMapMgr.do',
        '<%= domainApp %>/list.do?action=casentDAnomalies',
        '<%= domainApp %>/list.do?action=codesHeldElsewhere',
        '<%= domainApp %>/logMgr.do?action=list',
        '<%= domainApp %>/manageMuseum.do',
        '<%= domainApp %>/orphanedImages.do',
        '<%= domainApp %>/projectMgr.do',
        '<%= domainApp %>/query.do',
        '<%= domainApp %>/query.do?action=checkIntegrity',
        '<%= domainApp %>/query.do?action=events',
        '<%= domainApp %>/query.do?action=homonyms',
        '<%= domainApp %>/query.do?action=taxaOutsideOfNativeBioregion',
        '<%= domainApp %>/recentDescEdits.do?action=recentDescEdits',
        '<%= domainApp %>/serverStatus.do',
        '<%= domainApp %>/statistics.do',
        '<%= domainApp %>/taxonomicPage.do?rank=species&project=worldants&isImaged=false',
        '<%= domainApp %>/technical.do',
        '<%= domainApp %>/toolUse.do',
        '<%= domainApp %>/utilData.do?action=setIsRestart&param=true',
        '<%= domainApp %>/viewGroups.do',
        '<%= domainApp %>/viewLogins.do',
    ],
}
LINKS_BEFORE = 49


def _code(path):
    with open(os.path.join(ROOT, *path.split("/")), encoding="utf-8") as f:
        return re.sub(r"<%--.*?--%>|<!--.*?-->", "", f.read(), flags=re.S)


def _hrefs(text):
    return sorted(re.findall(r'href="((?:<%=.*?%>|[^"])*)"', text))


def _top_level_items(ul):
    """The <li> blocks directly in this list (the text after its <ul ...> tag); items of a nested list stay
    inside their parent item."""
    items, depth, start = [], 0, None
    for m in re.finditer(r"<(/?)(ul|ol|li)\b[^>]*>", ul):
        closing, tag = m.group(1), m.group(2)
        if tag == "li":
            if not closing and depth == 0:
                start = m.end()
            elif closing and depth == 0 and start is not None:
                items.append(ul[start:m.start()])
                start = None
        elif not closing:
            depth += 1
        else:
            if depth == 0:
                break
            depth -= 1
    return items


def _label(item):
    """The visible text an item is found by: its first link's text, else its bold label; None for a plain note."""
    own = re.sub(r"<%.*?%>", "", re.split(r"<(?:ul|ol)\b", item, maxsplit=1)[0], flags=re.S)
    m = re.search(r"<a\b[^>]*>(.*?)</a>", own, flags=re.S) or re.search(r"<b>(.*?)</b>", own, flags=re.S)
    return re.sub(r"\s+", " ", re.sub(r"<[^>]+>", "", m.group(1))).strip() if m else None


def sort_key(label):
    return re.sub(r"^the\s+", "", label.casefold())


def sections():
    """[(file, card id, heading, [labels])] for every card of the Curate page with a list of links."""
    out = []
    for path in FILES:
        text = _code(path)
        for part in re.split(r'(?=<div class="aw-card)', text)[1:]:
            ul = re.search(r'<ul class="aw-links">', part)
            if not ul:
                continue
            card = re.search(r'id="([^"]+)"', part).group(1)
            heading = re.sub(r"<span.*?</span>|<[^>]+>", "", re.search(r"<h2>(.*?)</h2>", part, flags=re.S).group(1))
            labels = [x for x in (_label(i) for i in _top_level_items(part[ul.end():])) if x]
            out.append((path, card, heading.strip(), labels))
    return out


def expected_order(card, labels):
    """The order a card's labels should be in: alphabetical, with the card's one deliberate last item (if it has
    one, LAST_BY_DESIGN) taken out of the alphabet and put at the end."""
    last = LAST_BY_DESIGN.get(card)
    rest = sorted((x for x in labels if x != last), key=sort_key)
    return rest + [x for x in labels if x == last]


def test_the_sections_are_the_ones_listed_here():
    found = {}
    for path, card, _heading, labels in sections():
        found.setdefault(path, []).append(card)
        assert labels, card + " has no links"
    assert found == SECTIONS, found
    for card in DELIBERATE_SEQUENCES:
        assert any(card in cards for cards in SECTIONS.values()), card + " is not a section of the Curate page"
    print("ok   test_the_sections_are_the_ones_listed_here")


def test_each_section_is_in_alphabetical_order():
    wrong = []
    for _path, card, heading, labels in sections():
        if card in DELIBERATE_SEQUENCES:
            continue
        want = expected_order(card, labels)
        if labels != want:
            wrong.append("%s (%s):\n   is     %s\n   should %s" % (heading, card, " | ".join(labels), " | ".join(want)))
    assert not wrong, "not in alphabetical order:\n" + "\n".join(wrong)
    print("ok   test_each_section_is_in_alphabetical_order")


def test_the_reports_list_feedback_between_daily_update_and_homonym_report():
    reports = [labels for _p, card, _h, labels in sections() if card == "curate-reports"][0]
    i = reports.index("Feedback")
    assert reports[i - 1] == "Daily update" and reports[i + 1] == "Homonym Report", reports
    print("ok   test_the_reports_list_feedback_between_daily_update_and_homonym_report")


def test_restart_server_now_is_last_in_administrator_functions_and_the_only_exception():
    assert LAST_BY_DESIGN == {"curate-admin-functions": "Restart server now"}, LAST_BY_DESIGN
    admin = [labels for _p, card, _h, labels in sections() if card == "curate-admin-functions"][0]
    assert admin.count("Restart server now") == 1, admin
    assert admin[-1] == "Restart server now", "Restart server now is not last: " + " | ".join(admin)
    assert admin[:-1] == sorted(admin[:-1], key=sort_key), "the rest is not alphabetical: " + " | ".join(admin)
    assert admin[:-1] == ["AntWeb Statistics", "Server Status", "Site Warning", "Technical page"], admin
    # set apart: the item says why it is not in its alphabetical place
    text = _code("web/curate/curatorLinks.jsp")
    item = re.search(r'<li id="curate-restart"[^>]*>.*?</li>', text, flags=re.S)
    assert item and "Restart server now" in item.group(0), "the restart item has no id curate-restart"
    assert "border-top" in item.group(0), "the restart item is not set apart by a line"
    # a different kind of thing (review of #515, 23 Dec 2026): a small label "Restart" before it, and the link drawn
    # as a small outlined button in the colour the site uses for warnings (#b00020); what it does is not changed
    restart = item.group(0)
    label = re.search(r'<span id="curate-restart-label"[^>]*>Restart</span>', restart)
    link = re.search(r'<a id="curate-restart-link" href="([^"]*)" style="([^"]*)">Restart server now</a>(.*)', restart, flags=re.S)
    assert label, "no heading-style label Restart in the restart item"
    assert link, "the restart link has no id curate-restart-link or no style of its own"
    assert restart.index(label.group(0)) < restart.index(link.group(0)), "the label does not come before the link"
    assert link.group(1) == "<%= domainApp %>/utilData.do?action=setIsRestart&param=true", link.group(1)
    assert "border:1px solid #b00020" in link.group(2) and "color:#b00020" in link.group(2) and "background:#fff" in link.group(2), link.group(2)
    assert "restarts within 5 minutes" in link.group(3) and "You are asked to confirm first." in link.group(3), "its explanation no longer follows it"
    assert "#b00020" in _code("web/util/feedback-body.jsp") and "#b00020" in _code("web/common/feedbackButton.jsp"), "#b00020 is no longer the site's warning colour"
    assert text.count("#b00020") == 2 and "onclick" not in restart, "the confirmation is the server's page, as before"
    # the rule holds its own: any other item out of order fails, and so does Restart anywhere but last
    assert expected_order("curate-admin-functions", ["B", "Restart server now", "A"]) == ["A", "B", "Restart server now"]
    assert expected_order("curate-reports", ["B", "Restart server now", "A"]) == ["A", "B", "Restart server now"]
    assert expected_order("curate-reports", ["Tool use", "Restart server now"]) == ["Restart server now", "Tool use"]
    print("ok   test_restart_server_now_is_last_in_administrator_functions_and_the_only_exception")


def test_no_link_was_lost():
    total = 0
    for path in FILES:
        now = _hrefs(_code(path))
        before = HREFS_BEFORE[path]
        assert now == before, "%s: lost %s, new %s" % (path, sorted(set(before) - set(now)), sorted(set(now) - set(before)))
        total += len(now)
    assert total == LINKS_BEFORE, total
    print("ok   test_no_link_was_lost")


def test_the_outliers_have_one_link():
    """One link for the distribution outliers on the Curate page (Brian Fisher, 23 Dec 2026): Possible distribution
    outliers, for curators and administrators. The administrators' counts page and "Count again" are reached from
    that page (OutlierReviewAction.adminHtml), which the item says to administrators only."""
    text = _code("web/curate/curate-body.jsp") + _code("web/curate/curatorLinks.jsp")
    assert "distributionOutliers.do" not in text, "the counts page has a link of its own on the Curate page again"
    assert "Distribution outliers: the counts" not in text
    assert text.count("/possibleOutliers.do") == 1
    names = [labels for _p, card, _h, labels in sections() if card == "curate-names"][0]
    assert [x for x in names if "outlier" in x.lower()] == ["Possible distribution outliers"], names
    item = re.search(r"<li>(?:(?!</li>).)*possibleOutliers\.do.*?</li>", text, flags=re.S).group(0)
    hint = re.search(r'<% if \(LoginMgr\.isAdmin\(accessLogin\)\) \{ %> <span id="curate-outliers-admin">(.*?)</span><% } %>', item)
    assert hint, "the words for administrators are not inside an administrators-only condition"
    assert "Count again" in hint.group(1) and "counts by reason, subfamily and upload group" in hint.group(1), hint.group(1)
    assert "Count again" not in item.replace(hint.group(0), ""), "a curator would read about Count again"
    action = _code("src/org/calacademy/antweb/curate/OutlierReviewAction.java")
    assert 'COUNTS_PATH = "/distributionOutliers.do"' in action and "Counts by reason, subfamily and upload group" in action
    print("ok   test_the_outliers_have_one_link")


def test_the_sort_key_ignores_case_and_a_leading_the():
    assert sorted(["Upload groups", "API keys", "The Daily update", "Add an uploader", "Admin Alert Manager"],
                  key=sort_key) == ["Add an uploader", "Admin Alert Manager", "API keys", "The Daily update",
                                    "Upload groups"]
    assert _top_level_items("<li>a<ul><li>x</li></ul></li><li>b</li></ul><li>not in the list</li>") == \
        ["a<ul><li>x</li></ul>", "b"]
    print("ok   test_the_sort_key_ignores_case_and_a_leading_the")


if __name__ == "__main__":
    test_the_sections_are_the_ones_listed_here()
    test_no_link_was_lost()
    test_the_sort_key_ignores_case_and_a_leading_the()
    test_each_section_is_in_alphabetical_order()
    test_restart_server_now_is_last_in_administrator_functions_and_the_only_exception()
    test_the_reports_list_feedback_between_daily_update_and_homonym_report()
    test_the_outliers_have_one_link()
