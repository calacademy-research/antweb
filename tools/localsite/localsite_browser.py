"""Browser helpers for the local test site: scripts that AntWeb pages load from other sites, served from disk.

The workspace has no route to cdnjs.cloudflare.com or unpkg.com, and without jQuery most page scripts do nothing.
run.sh fetches the same versions from the npm registry into /var/tmp/antweb-localsite/vendor (once, shared by all instances); route_vendor() makes a Playwright
browser context answer those addresses from there, and stops every other request that leaves the local site, so a
page never waits on an unreachable host. Image FILES do not exist locally: pictures are answered with a small grey
placeholder so layouts keep their shape.

Also a pytest plugin (run.sh e2e loads it with -p localsite_browser): every browser context the end-to-end tests
open gets the same routes, with no change to the tests.
"""
import os
import re

STATE = os.environ.get("ANTWEB_LOCAL_HOME", "/var/tmp/antweb-localsite/default")  # the instance's state folder
VENDOR = os.environ.get("ANTWEB_LOCAL_VENDOR") or os.path.join(os.path.dirname(STATE.rstrip("/")), "vendor")
# npm packages to fetch: name@version (run.sh reads this list with --packages)
PACKAGES = ["jquery@3.7.1", "jquery-migrate@3.5.2", "jquery-ui@1.13.3", "leaflet@1.9.4", "leaflet.markercluster@1.5.3",
            "leaflet.fullscreen@1.6.0"]
CDNJS = {  # cdnjs library name -> (npm package, folder of the files)
    "jquery": ("jquery", "dist"), "jquery-migrate": ("jquery-migrate", "dist"), "jqueryui": ("jquery-ui", "dist"),
}
TYPES = {".js": "application/javascript", ".css": "text/css", ".png": "image/png", ".svg": "image/svg+xml"}
GREY_GIF = bytes.fromhex("47494638396101000100800000cccccc00000021f90400000000002c00000000010001000002024401003b")


def vendor_file(url):
    """The local file for a cdnjs or unpkg address, or None."""
    m = re.match(r"https://cdnjs\.cloudflare\.com/ajax/libs/([^/]+)/([^/]+)/(.+?)(?:\?.*)?$", url)
    if m and m.group(1) in CDNJS:
        pkg, folder = CDNJS[m.group(1)]
        return os.path.join(VENDOR, f"{pkg}@{m.group(2)}", "package", folder, m.group(3))
    m = re.match(r"https://unpkg\.com/((?:@[^/]+/)?[^/@]+@[^/]+)/(.+?)(?:\?.*)?$", url)
    if m:
        return os.path.join(VENDOR, m.group(1), "package", m.group(2))
    return None


def route_vendor(context, local_prefixes=("http://127.0.0.1", "http://localhost")):
    def handle(route):
        url = route.request.url
        if url.startswith(local_prefixes):
            if route.request.resource_type == "image" and re.search(r"/images/[^/]+/[^/]+\.(jpg|jpeg|png|tif)", url, re.I):
                return route.fulfill(status=200, content_type="image/gif", body=GREY_GIF)
            return route.continue_()
        if url.startswith(("data:", "blob:", "about:")):
            return route.continue_()
        path = vendor_file(url)
        if path and os.path.isfile(path):
            ext = os.path.splitext(path)[1]
            with open(path, "rb") as f:
                return route.fulfill(status=200, content_type=TYPES.get(ext, "application/octet-stream"), body=f.read(),
                                     headers={"Access-Control-Allow-Origin": "*"})
        return route.abort()
    context.route("**/*", handle)
    return context


def pytest_configure(config):
    """Plugin: route every context that Playwright's sync API opens during the test run."""
    try:
        from playwright.sync_api import Browser
    except Exception:
        return
    if getattr(Browser, "_antweb_localsite", False):
        return
    new_context, new_page = Browser.new_context, Browser.new_page

    def patched_context(self, *a, **kw):
        return route_vendor(new_context(self, *a, **kw))

    def patched_page(self, *a, **kw):
        page = new_page(self, *a, **kw)
        route_vendor(page.context)
        return page

    Browser.new_context, Browser.new_page, Browser._antweb_localsite = patched_context, patched_page, True


if __name__ == "__main__":
    import sys
    if "--packages" in sys.argv:
        print("\n".join(PACKAGES))
