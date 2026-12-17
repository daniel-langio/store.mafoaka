import io
import json
import pathlib
import tempfile
import unittest

from fbimport.cli import _urls, run
from fbimport.fetch import Blocked
from fbimport.store import StoreError

FIXTURES = pathlib.Path(__file__).parent / "fixtures"
POST = "https://www.facebook.com/ateliervola/posts/1001"


class Args:
    def __init__(self, urls, state, dry_run=False, no_remote_dedupe=False):
        self.urls, self.state, self.dry_run, self.no_remote_dedupe = urls, state, dry_run, no_remote_dedupe
        self.delay, self.category = 5.0, "Imported"


class FakeFetcher:
    def __init__(self, pages):
        self.pages, self.fetched = pages, []

    def page(self, url):
        self.fetched.append(url)
        page = self.pages[url]
        if isinstance(page, Exception):
            raise page
        return page

    def image(self, url):
        return (b"img", "image/jpeg")


class FakeStore:
    def __init__(self, sources=()):
        self.sources, self.created, self.images = set(sources), [], []

    def imported_sources(self):
        return self.sources

    def create_product(self, draft):
        self.created.append(draft)
        return "id-1"

    def add_image(self, product_id, data, content_type):
        self.images.append((product_id, content_type))


class CliTest(unittest.TestCase):
    def setUp(self):
        self.state = str(pathlib.Path(tempfile.mkdtemp()) / "imported.json")
        self.out = io.StringIO()
        self.page = (FIXTURES / "post_og.html").read_text(encoding="utf-8")
        self.env = {"STORE_URL": "https://store.example", "STORE_API_KEY": "key"}

    def test_a_dry_run_prints_the_product_and_creates_nothing(self):
        store = FakeStore()
        code = run(Args([POST], self.state, dry_run=True), {}, FakeFetcher({POST: self.page}), store, self.out)
        self.assertEqual(0, code)
        sent = json.loads(self.out.getvalue().split("\ndone")[0])
        self.assertEqual(145000, sent["product"]["price"])
        self.assertEqual(2, len(sent["images"]))
        self.assertEqual([], store.created)

    def test_creates_the_product_with_its_images_and_remembers_the_post(self):
        store = FakeStore()
        self.assertEqual(0, run(Args([POST], self.state), self.env, FakeFetcher({POST: self.page}), store, self.out))
        self.assertEqual(1, len(store.created))
        self.assertEqual([("id-1", "image/jpeg")] * 2, store.images)
        self.assertEqual([POST], json.loads(pathlib.Path(self.state).read_text()))
        again = FakeFetcher({POST: self.page})
        run(Args([POST], self.state), self.env, again, FakeStore(), self.out)
        self.assertEqual([], again.fetched)

    def test_skips_a_post_the_store_already_has(self):
        fetcher = FakeFetcher({POST: self.page})
        run(Args([POST], self.state), self.env, fetcher, FakeStore({POST}), self.out)
        self.assertEqual([], fetcher.fetched)
        self.assertIn("already imported", self.out.getvalue())

    def test_skips_a_post_without_text_or_without_a_price(self):
        urls = {"https://www.facebook.com/a": (FIXTURES / "empty_shell.html").read_text(encoding="utf-8"),
                "https://www.facebook.com/b": (FIXTURES / "post_no_price.html").read_text(encoding="utf-8")}
        store = FakeStore()
        self.assertEqual(0, run(Args(list(urls), self.state), self.env, FakeFetcher(urls), store, self.out))
        self.assertEqual([], store.created)
        self.assertIn("no text found", self.out.getvalue())
        self.assertIn("no price in Ariary", self.out.getvalue())

    def test_stops_and_says_so_on_a_login_wall(self):
        store = FakeStore()
        fetcher = FakeFetcher({POST: Blocked("login wall at https://www.facebook.com/login"), "https://www.facebook.com/next": self.page})
        self.assertEqual(2, run(Args([POST, "https://www.facebook.com/next"], self.state), self.env, fetcher, store, self.out))
        self.assertIn("STOPPED: login wall", self.out.getvalue())
        self.assertEqual([POST], fetcher.fetched)

    def test_reports_an_error_of_the_store(self):
        class Failing(FakeStore):
            def create_product(self, draft):
                raise StoreError(401, "The API key is wrong or revoked.")
        self.assertEqual(1, run(Args([POST], self.state), self.env, FakeFetcher({POST: self.page}), Failing(), self.out))
        self.assertIn("STORE ERROR: 401 The API key is wrong or revoked.", self.out.getvalue())

    def test_needs_urls_and_the_store_settings(self):
        self.assertEqual(1, run(Args([], self.state), {}, FakeFetcher({}), FakeStore(), self.out))
        self.assertEqual(1, run(Args([POST], self.state), {}, FakeFetcher({}), None, self.out))

    def test_reads_the_urls_of_the_environment(self):
        self.assertEqual(["https://a", "https://b", "https://c"], _urls("https://a, https://b\nhttps://c"))
        self.assertEqual([], _urls(None))


if __name__ == "__main__":
    unittest.main()
