"""ToolUse.record reads a request parameter, which makes Tomcat parse a POST body with the encoding in force at that
moment; it must run after HttpUtil.setUtf8 in SessionRequestFilter, or curators' accented text in forms is decoded
wrongly (review of #489, 2026-12-18). It also checks the path before reading any parameter.
Run: python3 tests/unit/test_tool_use_order.py
"""
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def main():
    f = open(os.path.join(ROOT, "src/org/calacademy/antweb/util/SessionRequestFilter.java"), encoding="utf-8").read()
    assert f.index("HttpUtil.setUtf8(request, response);") < f.index("ToolUse.record(request);"), "ToolUse.record runs before setUtf8"
    t = open(os.path.join(ROOT, "src/org/calacademy/antweb/util/ToolUse.java"), encoding="utf-8").read()
    body = t[t.index("public static void record("):]
    assert body.index("tool(path, null) == null") < body.index('request.getParameter("output")'), "a parameter is read before the path is checked"
    print("ToolUse.record: after setUtf8, path checked first")


if __name__ == "__main__":
    try:
        main()
    except AssertionError as e:
        print("FAIL:", e)
        sys.exit(1)
