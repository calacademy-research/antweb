"""/v3.1/site-check: the outside uptime check of the website itself (2026-12-18).

On 2026-12-18 AntWeb (Tomcat) hung from 05:15 to 05:42 and the DigitalOcean uptime check stayed green: it watches
https://www.antweb.org/v3.1/, which the API container answers, not Tomcat. Cloudflare's challenge lets /v3.1/
through, so Caddy sends this one path to Tomcat's util.do?action=isBusy (anonymous, read-only, plain text:
"idle" or "busy: ..."), never cached. The uptime check on it fails when Tomcat does not answer.
Anonymous, read-only, any host.
"""
import os
import re

from antweb import BASE_URL, TIMEOUT, new_session

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def test_site_check_is_answered_by_tomcat():
    r = new_session().get(BASE_URL + "/v3.1/site-check", timeout=TIMEOUT)
    assert r.status_code == 200, r.status_code
    assert re.match(r"^(idle|busy:)", r.text.strip()), r.text[:200]
    assert "no-store" in r.headers.get("Cache-Control", ""), r.headers.get("Cache-Control")


def test_site_check_comes_before_the_api_in_both_caddyfiles():
    for name in ("Caddyfile", "Caddyfile.common"):
        with open(os.path.join(ROOT, "docker", "caddy", name)) as f:
            text = f.read()
        assert "handle /v3.1/site-check" in text, name
        assert text.index("handle /v3.1/site-check") < text.index("handle_path /v3.1/*"), name
