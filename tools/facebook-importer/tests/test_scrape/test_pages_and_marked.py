import json
import os
import tempfile
import threading
import unittest
import urllib.error
import urllib.request
from http.server import HTTPServer

from fbimport.scrape.browser import BrowserScraper
from fbimport.scrape.marked import handler, post_of, read_marked
from fbimport.scrape.model import Page, RawPost, load_pages

URL = "https://www.facebook.com/shop/posts/1"


class PagesTest(unittest.TestCase):
    def test_pages_file_gives_url_owner_and_depth(self):
        with tempfile.NamedTemporaryFile("w", suffix=".json", delete=False) as handle:
            json.dump([{"url": "https://www.facebook.com/a", "owner": "langio", "depth": 3}, {"url": "b"}], handle)
        self.addCleanup(os.remove, handle.name)
        self.assertEqual([Page("https://www.facebook.com/a", "langio", 3), Page("b", "", 0)], load_pages(handle.name))

    def test_depth_is_the_page_depth_or_the_default_and_never_above_the_limit(self):
        scraper = BrowserScraper(scrolls=10, max_depth=20)
        self.assertEqual((3, 10, 20), (scraper.depth(Page("u", "", 3)), scraper.depth(Page("u")), scraper.depth(Page("u", "", 500))))

    def test_owner_survives_the_json_line(self):
        self.assertEqual("langio", RawPost.from_json(RawPost(URL, "t", owner="langio").to_json()).owner)


class MarkedTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.path = tempfile.mktemp(suffix=".jsonl")
        cls.server = HTTPServer(("127.0.0.1", 0), handler(cls.path, "house"))
        threading.Thread(target=cls.server.serve_forever, daemon=True).start()
        cls.base = "http://127.0.0.1:%d" % cls.server.server_port

    @classmethod
    def tearDownClass(cls):
        cls.server.shutdown()
        cls.server.server_close()
        if os.path.exists(cls.path):
            os.remove(cls.path)

    def mark(self, body, header="1"):
        request = urllib.request.Request(self.base + "/mark", json.dumps(body).encode(), {"X-Fbimport": header, "Content-Type": "application/json"})
        try:
            return urllib.request.urlopen(request).status
        except urllib.error.HTTPError as error:
            return error.code

    def test_a_marked_post_is_appended_with_the_default_owner(self):
        self.assertEqual(200, self.mark({"url": URL, "text": "Chaise\nPrix 45 000 Ar", "imageUrls": ["https://i/1.jpg", "javascript:1"]}))
        post = read_marked(self.path)[-1]
        self.assertEqual((URL, "extension", "house", ("https://i/1.jpg",)), (post.url, post.source, post.owner, post.image_urls))

    def test_the_owner_of_the_request_wins(self):
        self.mark({"url": URL, "text": "x y", "owner": "@zed"})
        self.assertEqual("zed", read_marked(self.path)[-1].owner)

    def test_without_the_header_or_a_facebook_post_nothing_is_written(self):
        before = len(read_marked(self.path))
        self.assertEqual(403, self.mark({"url": URL, "text": "x"}, header="0"))
        self.assertEqual(400, self.mark({"url": "https://evil.example/a", "text": "x"}))
        self.assertEqual(400, self.mark({"url": URL, "text": "  "}))
        self.assertEqual(before, len(read_marked(self.path)))
        self.assertIsNone(post_of({"url": URL}))


if __name__ == "__main__":
    unittest.main()
