"""The switch "Pick images" (Brian Fisher, 2026-12-29 06:22: "pick is not the same as edit"; 06:25 yes; D-740): on a
species' Images tab a curator sees no Pick or Unpick button until "Pick images" is pressed; "Done picking" hides them
again; the page opens with the switch off. Only hides: the server checks of defaultSpecimen.do are unchanged
(tests/e2e/test_image_picker.py). The script itself is run in node when node is there.

Run: python3 tests/unit/test_pick_switch.py   (also in .github/workflows/tests.yaml)
"""
import os
import re
import shutil
import subprocess
import json

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8", errors="replace") as f:
        return f.read().replace("\r\n", "\n")


SWITCH = read("web/common/pickSwitch.jsp")


def test_pick_and_unpick_are_inside_the_switched_part():
    rows = read("web/taxonChildImageSet.jsp")
    for label in ("Pick", "Unpick"):
        button = 'Csrf.postButton(request, pickerUrl, "%s") %%>' % label
        assert rows.count(button) == 1, label
        i = rows.index(button)
        assert rows[:i].rstrip().endswith('<span class="aw_pick_only"><%= org.calacademy.antweb.util.'), label + " is shown without the switch"
        assert rows[i + len(button):].startswith("</span>"), label
    # who gets the buttons is unchanged: a curator, on a specimen row
    assert "if (LoginMgr.isCurator(request) && isSpecimen) {" in rows


def test_the_switch_is_on_the_images_tab_for_curators_only():
    page = read("web/taxonChildImages.jsp")
    assert page.count('<%@ include file="/common/pickSwitch.jsp" %>') == 1
    assert page.index("/common/fourthImageSwitch.jsp") < page.index("/common/pickSwitch.jsp"), "beside Fourth image"
    assert SWITCH.count("<% if (LoginMgr.isCurator(request)) { %>") == 1
    body = SWITCH[SWITCH.index("--%>"):]
    assert body.strip().startswith("--%>\n<% if (LoginMgr.isCurator(request)) { %>") and body.strip().endswith("<% } %>")
    assert re.search(r"body:not\(\.aw-picking\) \.aw_pick_only\s*\{\s*display:\s*none\s*!important", SWITCH)
    assert '<button type="button" id="aw_pick_toggle" aria-pressed="false">Pick images</button>' in SWITCH


def test_the_switch_is_not_remembered_between_pages():
    assert "localStorage" not in SWITCH[SWITCH.index("<script>"):], "the switch must be off whenever the page is opened"
    assert "sessionStorage.removeItem(KEY)" in SWITCH, "the one reload after a Pick uses the mark up"


def _run(script):
    node = shutil.which("node")
    if not node:
        return None
    return json.loads(subprocess.run([node, "-e", script], capture_output=True, text=True, timeout=30, check=True).stdout)


def test_the_script_switches_on_and_off_and_survives_one_reload():
    js = SWITCH[SWITCH.index("<script>") + len("<script>"):SWITCH.index("</script>")]
    harness = """
const store = {};
function page(hasPick) {
  const classes = new Set(); const handlers = {}; const docHandlers = {};
  const btn = { style: {}, textContent: '', attrs: {}, setAttribute(k, v) { this.attrs[k] = v; },
                addEventListener(n, f) { handlers[n] = f; } };
  global.sessionStorage = { getItem: k => (k in store ? store[k] : null), setItem: (k, v) => { store[k] = v; }, removeItem: k => { delete store[k]; } };
  global.document = { readyState: 'complete', body: { classList: { toggle(c, on) { on ? classes.add(c) : classes.delete(c); } } },
    getElementById: () => btn, querySelector: () => (hasPick ? {} : null), addEventListener(n, f) { docHandlers[n] = f; } };
  %s
  return { classes, btn, click: () => handlers.click(), submit: inside => docHandlers.submit({ target: { closest: () => (inside ? {} : null) } }) };
}
const out = [];
let p = page(true);
out.push([p.classes.has('aw-picking'), p.btn.textContent, p.btn.style.display]);          // opens off, button shown
p.click(); out.push([p.classes.has('aw-picking'), p.btn.textContent, p.btn.attrs['aria-pressed']]);
p.submit(true);                                                                             // a Pick is posted
p = page(true); out.push([p.classes.has('aw-picking'), p.btn.textContent]);               // the reload: still on
p = page(true); out.push([p.classes.has('aw-picking'), p.btn.textContent]);               // the next page: off
p.click(); p.submit(false); p = page(true); out.push([p.classes.has('aw-picking')]);      // another form: not kept
p.click(); p.submit(true); store['aw.pickKeep'] = String(Date.now() - 120000); p = page(true); out.push([p.classes.has('aw-picking')]);   // an old mark: off
p = page(false); out.push([p.btn.style.display === undefined]);                           // nothing to pick: no button
console.log(JSON.stringify(out));
""" % js
    out = _run(harness)
    if out is None:
        print("node is not installed: the script was not run")
        return
    assert out == [[False, "Pick images", "inline-block"], [True, "Done picking", "true"], [True, "Done picking"],
                   [False, "Pick images"], [False], [False], [True]], out


def main():
    test_pick_and_unpick_are_inside_the_switched_part()
    test_the_switch_is_on_the_images_tab_for_curators_only()
    test_the_switch_is_not_remembered_between_pages()
    test_the_script_switches_on_and_off_and_survives_one_reload()
    print("Pick images: the buttons are behind the switch; the switch opens off")


if __name__ == "__main__":
    main()
