"""Public scraper: logged-out HTTP GET of post URLs, read from Open Graph tags, JSON-LD and oEmbed."""
import sys

from .fetch import Fetcher
from .model import RawPost, as_page
from .parse import parse_post


class PublicScraper:
    """Reads public post URLs without any login or cookie. Interface: `scrape(sources)` yields RawPost.

    Raises Blocked on a login wall, 401, 403 or 429. A page with no text (Facebook builds it with JavaScript) is reported and skipped.
    """

    name = "public"

    def __init__(self, fetcher, log=sys.stderr):
        self.fetcher = fetcher
        self.log = log

    @classmethod
    def create(cls, user_agent, delay_seconds):
        """A scraper with a polite Fetcher."""
        return cls(Fetcher(user_agent, delay_seconds))

    def scrape(self, sources):
        """Yields one RawPost per source URL that has text."""
        for page in map(as_page, sources):
            url = page.url
            post = parse_post(self.fetcher.page(url), url)
            if post is None:
                print("no text found (the page may need JavaScript): " + url, file=self.log)
                continue
            yield RawPost(url=post.url, text=post.text, image_urls=post.image_urls, source="public", owner=page.owner)
