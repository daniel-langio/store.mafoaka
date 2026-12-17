import io
import unittest
import urllib.error
from unittest import mock

from fbimport.fetch import Blocked, Fetcher


class FakeResponse(io.BytesIO):
    def __init__(self, body, url="https://www.facebook.com/x", content_type="text/html"):
        super().__init__(body)
        self._url = url
        self.headers = mock.Mock()
        self.headers.get_content_type.return_value = content_type

    def geturl(self):
        return self._url

    def __enter__(self):
        return self

    def __exit__(self, *args):
        return False


class FetchTest(unittest.TestCase):
    def fetcher(self, sleeps=None, clock=None):
        return Fetcher("test-agent", 5, sleep=(sleeps.append if sleeps is not None else lambda s: None), clock=clock or (lambda: 0.0))

    def test_waits_between_two_requests_and_sends_its_user_agent(self):
        sleeps, times = [], iter([0.0, 0.0, 1.0, 1.0])
        fetcher = self.fetcher(sleeps, lambda: next(times))
        with mock.patch("urllib.request.urlopen", side_effect=lambda request, timeout: FakeResponse(b"<html></html>")) as opened:
            fetcher.page("https://www.facebook.com/a")
            fetcher.page("https://www.facebook.com/b")
        self.assertEqual([4.0], sleeps)
        self.assertEqual("test-agent", opened.call_args.args[0].get_header("User-agent"))

    def test_stops_on_a_429_a_403_and_a_login_wall(self):
        for code in (429, 403, 401):
            error = urllib.error.HTTPError("https://www.facebook.com/x", code, "no", None, io.BytesIO(b""))
            with mock.patch("urllib.request.urlopen", side_effect=error):
                with self.assertRaises(Blocked):
                    self.fetcher().page("https://www.facebook.com/x")
        wall = FakeResponse(b"<html></html>", url="https://www.facebook.com/login/?next=x")
        with mock.patch("urllib.request.urlopen", return_value=wall):
            with self.assertRaises(Blocked):
                self.fetcher().page("https://www.facebook.com/x")

    def test_refuses_a_URL_that_is_not_https(self):
        with self.assertRaises(Blocked):
            self.fetcher().page("http://www.facebook.com/x")

    def test_keeps_only_a_jpeg_or_png_of_at_most_5_MB(self):
        with mock.patch("urllib.request.urlopen", return_value=FakeResponse(b"abc", content_type="image/png")):
            self.assertEqual((b"abc", "image/png"), self.fetcher().image("https://img/1.png"))
        with mock.patch("urllib.request.urlopen", return_value=FakeResponse(b"abc", content_type="text/html")):
            self.assertIsNone(self.fetcher().image("https://img/1"))
        with mock.patch("urllib.request.urlopen", return_value=FakeResponse(b"x" * (5 * 1024 * 1024 + 1), content_type="image/jpeg")):
            self.assertIsNone(self.fetcher().image("https://img/big.jpg"))


if __name__ == "__main__":
    unittest.main()
