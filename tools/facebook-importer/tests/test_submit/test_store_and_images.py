import io
import json
import threading
import unittest
import urllib.error
from http.server import BaseHTTPRequestHandler, HTTPServer
from unittest import mock

from fbimport.errors import Blocked, StoreError
from fbimport.format import ProductDraft
from fbimport.submit import ImageDownloader, Store, payload

DRAFT = ProductDraft("https://www.facebook.com/g/posts/1", "Chaise", "Home", 5000, "desc", ("https://i/1.jpg",))


class FakeStoreServer(BaseHTTPRequestHandler):
    requests = []

    def _answer(self, status, body):
        data = json.dumps(body).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        self.requests.append(("GET", self.path, self.headers.get("Authorization"), None))
        page = int(self.path.split("page=")[1].split("&")[0])
        self._answer(200, [{"sourceUrl": "https://s/%d" % page}, {"sourceUrl": None}] if page == 1 else [])

    def do_POST(self):
        body = self.rfile.read(int(self.headers["Content-Length"]))
        self.requests.append(("POST", self.path, self.headers.get("Content-Type"), body))
        if self.headers.get("Authorization") != "Bearer key":
            return self._answer(401, {"message": "bad key"})
        self._answer(201, {"id": "p1"})

    def log_message(self, *args):
        pass


class StoreTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.server = HTTPServer(("127.0.0.1", 0), FakeStoreServer)
        threading.Thread(target=cls.server.serve_forever, daemon=True).start()
        cls.url = "http://127.0.0.1:%d" % cls.server.server_port

    @classmethod
    def tearDownClass(cls):
        cls.server.shutdown()
        cls.server.server_close()

    def setUp(self):
        FakeStoreServer.requests.clear()

    def test_creates_a_product_with_a_bearer_key_and_sourceUrl(self):
        self.assertEqual("p1", Store(self.url, "key").create_product(DRAFT))
        method, path, content_type, body = FakeStoreServer.requests[0]
        self.assertEqual(("POST", "/v1/products", "application/json"), (method, path, content_type))
        self.assertEqual({"name": "Chaise", "category": "Home", "price": 5000, "description": "desc", "sourceUrl": DRAFT.source_url}, json.loads(body))

    def test_photo_links_are_in_the_body_only_in_image_links_mode(self):
        self.assertNotIn("photoLinks", payload(DRAFT))
        self.assertEqual(["https://i/1.jpg"], payload(DRAFT, True)["photoLinks"])

    def test_uploads_an_image_as_multipart(self):
        Store(self.url, "key").add_image("p1", b"PNGDATA", "image/png")
        _, path, content_type, body = FakeStoreServer.requests[0]
        self.assertEqual("/v1/products/p1/images", path)
        self.assertTrue(content_type.startswith("multipart/form-data; boundary="))
        self.assertIn(b'name="image"; filename="photo.png"', body)
        self.assertIn(b"PNGDATA", body)

    def test_reads_the_source_urls_already_in_the_store(self):
        self.assertEqual({"https://s/1"}, Store(self.url, "key").imported_sources())

    def test_a_store_error_carries_its_status_and_message(self):
        with self.assertRaises(StoreError) as caught:
            Store(self.url, "wrong").create_product(DRAFT)
        self.assertEqual(401, caught.exception.status)
        self.assertIn("bad key", str(caught.exception))


class FakeResponse(io.BytesIO):
    def __init__(self, body, content_type):
        super().__init__(body)
        self.headers = mock.Mock()
        self.headers.get_content_type.return_value = content_type

    def __enter__(self):
        return self

    def __exit__(self, *args):
        return False


class ImageDownloaderTest(unittest.TestCase):
    def downloader(self, sleeps=None, clock=None):
        return ImageDownloader("agent", 5, sleep=(sleeps.append if sleeps is not None else lambda s: None), clock=clock or (lambda: 0.0))

    def test_keeps_only_a_jpeg_or_png_of_at_most_5_MB(self):
        with mock.patch("urllib.request.urlopen", return_value=FakeResponse(b"abc", "image/png")):
            self.assertEqual((b"abc", "image/png"), self.downloader().download("https://i/1.png"))
        with mock.patch("urllib.request.urlopen", return_value=FakeResponse(b"abc", "text/html")):
            self.assertIsNone(self.downloader().download("https://i/1"))
        with mock.patch("urllib.request.urlopen", return_value=FakeResponse(b"x" * (5 * 1024 * 1024 + 1), "image/jpeg")):
            self.assertIsNone(self.downloader().download("https://i/big.jpg"))

    def test_refuses_http_and_gives_none_for_an_expired_link(self):
        self.assertIsNone(self.downloader().download("http://i/1.jpg"))
        error = urllib.error.HTTPError("https://i/1.jpg", 403, "expired", None, io.BytesIO(b""))
        with mock.patch("urllib.request.urlopen", side_effect=error):
            self.assertIsNone(self.downloader().download("https://i/1.jpg"))

    def test_a_429_is_a_block(self):
        error = urllib.error.HTTPError("https://i/1.jpg", 429, "slow", None, io.BytesIO(b""))
        with mock.patch("urllib.request.urlopen", side_effect=error):
            with self.assertRaises(Blocked):
                self.downloader().download("https://i/1.jpg")

    def test_waits_between_two_downloads(self):
        sleeps, times = [], iter([0.0, 1.0, 1.0])
        downloader = self.downloader(sleeps, lambda: next(times))
        with mock.patch("urllib.request.urlopen", side_effect=lambda r, timeout: FakeResponse(b"a", "image/png")):
            downloader.download("https://i/1.png")
            downloader.download("https://i/2.png")
        self.assertEqual([4.0], sleeps)


if __name__ == "__main__":
    unittest.main()
