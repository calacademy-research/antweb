"""The Feedback form (web/common/feedbackButton.jsp): what a visitor must be able to see."""


def test_the_email_field_has_a_visible_box():
    """22 Dec 2026, seen on staging: the site's styles take the border off inputs, so the email field of the
    Feedback form was a label with nothing under it. The form gives its two fields their own box."""
    import os, re
    root = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    with open(os.path.join(root, "web", "common", "feedbackButton.jsp"), encoding="utf-8") as f:
        page = f.read()
    rule = re.search(r"#fb_dialog textarea, #fb_dialog input\[type=email\] \{([^}]*)\}", page).group(1)
    assert "border: 1px solid #" in rule and "background: #fff" in rule and "min-height: 34px" in rule, rule



def test_the_dialog_fits_a_phone():
    """Staging run, 23 Dec 2026: at 390 px the dialog was 400 px wide. Its width, calc(100% - 32px), did not count
    its own padding and border (content-box), so it overflowed every screen narrower than 474 px."""
    import os, re
    root = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    with open(os.path.join(root, "web", "common", "feedbackButton.jsp"), encoding="utf-8") as f:
        page = f.read()
    rule = re.search(r"#fb_dialog \{([^}]*)\}", page).group(1)
    assert "box-sizing: border-box" in rule and "width: calc(100% - 32px)" in rule and "max-width: 440px" in rule, rule


if __name__ == "__main__":
    for name, fn in sorted(globals().items()):
        if name.startswith("test_") and callable(fn):
            fn()
            print("ok", name)
