import time
import urllib.error
import urllib.request
from urllib.parse import urlparse

from .parse import looks_like_login_wall

MAX_IMAGE_BYTES = 5 * 1024 * 1024
IMAGE_TYPES = ("image/jpeg", "image/png")


class Blocked(Exception):
    """Facebook asks for a login or refuses: the import stops, nothing is worked around."""


class Fetcher:
    """Plain, polite GETs: an identifiable User-Agent, a delay between two requests, no login, no cookies."""

    def __init__(self, user_agent, delay_seconds, sleep=time.sleep, clock=time.monotonic):
        self.user_agent = user_agent
        self.delay_seconds = delay_seconds
        self._sleep = sleep
        self._clock = clock
        self._last = None

    def _wait(self):
        if self._last is not None:
            remaining = self.delay_seconds - (self._clock() - self._last)
            if remaining > 0:
                self._sleep(remaining)
        self._last = self._clock()

    def _open(self, url):
        if urlparse(url).scheme != "https":
            raise Blocked("refusing a non-https URL: " + url)
        self._wait()
        request = urllib.request.Request(url, headers={"User-Agent": self.user_agent, "Accept-Language": "en"})
        try:
            return urllib.request.urlopen(request, timeout=30)
        except urllib.error.HTTPError as error:
            if error.code == 429:
                raise Blocked("429 Too Many Requests from " + url + ": stopping, try again later and with a longer delay") from error
            if error.code in (401, 403):
                raise Blocked(str(error.code) + " from " + url + ": the page is not public for a client without a login") from error
            raise

    def page(self, url):
        """The HTML of a public page; raises Blocked on a login wall, a 401, a 403 or a 429."""
        with self._open(url) as response:
            html = response.read().decode("utf-8", errors="replace")
            final_url = response.geturl()
        if looks_like_login_wall(html, final_url):
            raise Blocked("login wall at " + final_url + ": the page is not public for a client without a login")
        return html

    def image(self, url):
        """The bytes and the content type of a JPEG or PNG of at most 5 MB, or None."""
        with self._open(url) as response:
            content_type = response.headers.get_content_type()
            if content_type not in IMAGE_TYPES:
                return None
            data = response.read(MAX_IMAGE_BYTES + 1)
        return None if len(data) > MAX_IMAGE_BYTES else (data, content_type)
