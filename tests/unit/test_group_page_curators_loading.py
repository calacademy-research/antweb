"""The upload group page (newGroup.do, saveGroup.do edit form: web/curate/viewGroup-body.jsp) opens while AntWeb is
still loading its caches after a restart.

2026-12-07: the full e2e run of #438 failed on newGroup.do with a NullPointerException ("Cannot invoke
Collection.toArray() because c is null"): the page copied LoginMgr.getCurators(), which is null until the login
cache has loaded (a few minutes after a restart). Every other caller (CountCheckAction.curatorNumbers,
CuratorAction) already checks for null. Until it has loaded the page shows "None" and, for a group that has one, its
current admin curator (selected), so saving the form then does not clear the admin curator.
"""
import os
import re
import unittest

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


class GroupPageCuratorsLoadingTest(unittest.TestCase):

    def test_the_curators_list_is_not_copied_unguarded(self):
        with open(os.path.join(ROOT, "web/curate/viewGroup-body.jsp"), encoding="utf-8", errors="replace") as f:
            jsp = f.read()
        self.assertNotRegex(jsp, r"new\s+ArrayList<[^>]*>\(\s*LoginMgr\.getCurators\(\)\s*\)",
                            "copying LoginMgr.getCurators() fails while it is null (after a restart)")
        self.assertIn("LoginMgr.getCurators()", jsp, "the page still lists the curators")

    def test_saving_while_the_list_loads_keeps_the_admin_curator(self):
        # review of #445: with only "None" in the list, a browser submits 0 and the group would lose its admin curator
        with open(os.path.join(ROOT, "web/curate/viewGroup-body.jsp"), encoding="utf-8", errors="replace") as f:
            jsp = f.read()
        m = re.search(r"if \(loadedCurators == null && thisGroup\.getAdminLoginId\(\) != 0\)(.{0,400})", jsp, re.S)
        self.assertIsNotNone(m, "while the list loads, the current admin curator is offered")
        self.assertRegex(m.group(1), r'<option value="<%= thisGroup\.getAdminLoginId\(\) %>" selected>')


if __name__ == "__main__":
    unittest.main()
