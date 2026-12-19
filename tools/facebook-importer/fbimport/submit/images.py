"""Plain image download for the upload mode: no cookies, https only, JPEG or PNG up to 5 MB."""
import time
import urllib.error
import urllib.request
from urllib.parse import urlparse

from ..errors import Blocked

MAX_IMAGE_BYTES = 5 * 1024 * 1024
IMAGE_TYPES = ("image/jpeg", "image/png")


class ImageDownloader:
    """Polite GETs of image URLs with a delay between two requests. A 429 raises Blocked; any other failure gives None."""

    def __init__(self, user_agent, delay_seconds, sleep=time.sleep, clock=time.monotonic):
        self.user_agent, self.delay_seconds = user_agent, delay_seconds
        self._sleep, self._clock, self._last = sleep, clock, None

    def _wait(self):
        if self._last is not None:
            remaining = self.delay_seconds - (self._clock() - self._last)
            if remaining > 0:
                self._sleep(remaining)
        self._last = self._clock()

    def download(self, url):
        """(bytes, content type) of a JPEG or PNG of at most 5 MB, or None (expired link, wrong type, too big, not https)."""
        if urlparse(url).scheme != "https":
            return None
        self._wait()
        request = urllib.request.Request(url, headers={"User-Agent": self.user_agent})
        try:
            with urllib.request.urlopen(request, timeout=30) as response:
                content_type = response.headers.get_content_type()
                if content_type not in IMAGE_TYPES:
                    return None
                data = response.read(MAX_IMAGE_BYTES + 1)
        except urllib.error.HTTPError as error:
            if error.code == 429:
                raise Blocked("429 Too Many Requests from " + url + ": stopping, try again later and with a longer delay") from error
            return None
        except (urllib.error.URLError, TimeoutError):
            return None
        return None if len(data) > MAX_IMAGE_BYTES else (data, content_type)
