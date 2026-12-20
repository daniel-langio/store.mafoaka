"""Browser scraper: Playwright attached over CDP to the user's own, already logged-in Chrome.

Start Chrome first (see the README):
    google-chrome-stable --remote-debugging-port=9222 --user-data-dir=$HOME/.chrome-fb
The script holds no credentials, uses only that session, opens one new tab and closes only that tab.
Playwright is imported lazily, so the other layers and the tests do not need it.
"""
import re
import sys
import urllib.parse

from ..errors import Blocked
from .model import RawPost, as_page

# Politeness: the pauses of mitady-trano, in milliseconds. Do not lower them.
FIRST_LOAD_MS = 5000
EXPAND_MS = 400
HOVER_MS = 600
SCROLL_MS = 2500

# FB cuts long posts behind "... See more"; click it in-page so Playwright never waits on a navigation.
TRUNC = re.compile(r"(…|\.\.\.)\s*(en )?(voir|afficher) plus\s*$|see more\s*$", re.I)
EXPAND = r"""el => el.querySelectorAll("div[role=button], span").forEach(e => {
  if (/^(…|\.\.\.)?\s*(en )?(voir|afficher) plus$|^see more$/i.test(e.innerText.trim())) e.click(); })"""

_PERMALINKS = (
    re.compile(r"groups/(\d+)/\?multi_permalinks=(\d+)"),
    re.compile(r"groups/(\d+)/(?:posts|permalink)/(\d+)"),
)
_PATH_PERMALINK = re.compile(r"^(/[^/?#]+/posts/[\w-]+|/permalink\.php\?[^#]*story_fbid=[\w-]+[^#]*|/share/p/[\w-]+|/[^/?#]+/(?:videos|reel)/\d+)")
_BLOCK_PATHS = ("/login", "/checkpoint", "/recover")
_BLOCK_PHRASES = re.compile(
    r"temporarily blocked|temporarily restricted|you.re temporarily|rate limit|going too fast|try again later"
    r"|temporairement bloqu|temporairement restreint|trop vite|r[ée]essayez plus tard"
    r"|log in to continue|log into facebook|connectez-vous pour continuer|vous devez vous connecter", re.I)


def is_truncated(text):
    """True when the text still ends with a "See more" cut."""
    return bool(TRUNC.search(text))


def permalink(href):
    """The canonical post URL of a timestamp-link href (revealed on hover), or None."""
    if not href:
        return None
    for pattern in _PERMALINKS:
        match = pattern.search(href)
        if match:
            return "https://www.facebook.com/groups/%s/posts/%s/" % (match[1], match[2])
    path = urllib.parse.urlsplit(href).path + ("?" + urllib.parse.urlsplit(href).query if "permalink.php" in href else "")
    match = _PATH_PERMALINK.match(path)
    return "https://www.facebook.com" + match[1] if match else None


def block_reason(url, text):
    """Why the page is a wall (login, checkpoint, temporary block, rate limit), or None when it looks normal."""
    path = urllib.parse.urlsplit(url).path
    if path.startswith(_BLOCK_PATHS):
        return "Facebook redirected to " + path + " (login wall or checkpoint)"
    found = _BLOCK_PHRASES.search(text or "")
    return "Facebook shows a block page: " + found.group(0) if found else None


def source_url(source):
    """A search URL for a plain query, the URL itself for a source that starts with http."""
    if source.startswith(("http://", "https://")):
        return source
    return "https://www.facebook.com/search/posts/?q=" + urllib.parse.quote(source)


def is_single_post(url):
    """True for a URL of one post, whose page has no feed."""
    return permalink(urllib.parse.urlsplit(url).path + ("?" + urllib.parse.urlsplit(url).query)) is not None


class BrowserScraper:
    """Reads feeds and posts through the user's own Chrome. Interface: `scrape(sources)` yields RawPost.

    A source is a Page or a string: a search query, a feed URL (group, page, marketplace) or a post URL. Stops with Blocked on a wall,
    a checkpoint, a rate-limit page or an unexpected empty feed.
    """

    name = "browser"

    def __init__(self, cdp_url="http://localhost:9222", scrolls=10, max_items=200, max_depth=20, log=sys.stderr):
        self.cdp_url, self.scrolls, self.max_items, self.max_depth, self.log = cdp_url, scrolls, max_items, max_depth, log

    def scrape(self, sources):
        """Yields RawPost records, at most max_items in all, with the pauses of a human reader."""
        try:
            from playwright.sync_api import sync_playwright
        except ImportError as error:
            raise SystemExit("The browser scraper needs Playwright: pip install -r requirements-scrape.txt") from error
        seen, count = set(), 0
        with sync_playwright() as playwright:
            try:
                browser = playwright.chromium.connect_over_cdp(self.cdp_url)
            except Exception as error:  # Playwright raises its own Error type, imported lazily
                raise SystemExit("Cannot reach Chrome at %s: start it with --remote-debugging-port=9222 (%s)" % (self.cdp_url, error)) from error
            page = browser.contexts[0].new_page()
            try:
                for source in map(as_page, sources):
                    for post in self._source(page, source, seen, self.max_items - count):
                        count += 1
                        yield post
                    if count >= self.max_items:
                        print("max items reached (%d)" % self.max_items, file=self.log)
                        break
            finally:
                page.close()  # this tab only, the browser stays open

    def _check(self, page):
        body = page.evaluate("document.body ? document.body.innerText.slice(0, 3000) : ''")
        reason = block_reason(page.url, body)
        if reason:
            raise Blocked(reason + ": stopping, nothing is worked around. Open Facebook in your browser, resolve it, and try later with fewer scrolls.")

    def _items(self, page, url):
        if is_single_post(url):
            return page.query_selector_all("div[role=main]")
        return page.query_selector_all("div[role=feed] > div")

    def depth(self, source):
        """Screens to scroll for a Page: its own depth or the default, never above max_depth."""
        return min(source.depth or self.scrolls, self.max_depth)

    def _source(self, page, source, seen, room):
        url = source_url(source.url)
        page.goto(url, wait_until="domcontentloaded")
        page.wait_for_timeout(FIRST_LOAD_MS)
        self._check(page)
        found = 0
        for scroll in range(self.depth(source)):
            items = self._items(page, url)
            if not items and scroll == 0:
                self._check(page)
                raise Blocked("empty feed at " + url + ": nothing readable (wrong URL, no access, or Facebook changed its page). Stopping")
            for item in items:
                if found >= room:
                    return
                try:
                    item.evaluate(EXPAND)
                    page.wait_for_timeout(EXPAND_MS)
                    text = item.inner_text()
                    if len(text.strip()) < 40 or text in seen:
                        continue
                    if is_truncated(text):
                        print("still truncated: " + text[:50].replace("\n", " "), file=self.log)
                    seen.add(text)
                    link = None  # the timestamp link only reveals the real post URL on hover
                    stamp = item.query_selector("a[href^='?__cft__']") or item.query_selector("a[href*='/posts/'], a[href*='permalink']")
                    if stamp:
                        stamp.hover()
                        page.wait_for_timeout(HOVER_MS)
                        link = permalink(stamp.get_attribute("href"))
                    images = item.eval_on_selector_all("img[src*='scontent']", "els => els.map(e => e.src)")
                except Exception as error:  # one broken item must not stop the feed; Playwright errors are a private type
                    print("skip item: %s" % error, file=self.log)
                    continue
                found += 1
                yield RawPost(url=link or (url if is_single_post(url) else ""), text=text, image_urls=tuple(dict.fromkeys(images)), source="browser", owner=source.owner)
            page.mouse.wheel(0, 4000)
            page.wait_for_timeout(SCROLL_MS)
            self._check(page)
        print("%s: %d posts read" % (source.url, found), file=self.log)
