import io
import json
import os
import tempfile
import unittest

from fbimport.errors import Blocked, StoreError
from fbimport.format import ProductDraft
from fbimport.submit import submit
from fbimport.submit.importer import read_state


class FakeStore:
    def __init__(self, sources=(), fail=None):
        self.sources, self.created, self.images, self.fail = set(sources), [], [], fail

    def imported_sources(self):
        return self.sources

    def create_product(self, draft, image_links=False):
        if self.fail:
            raise self.fail
        self.created.append((draft, image_links))
        return "id-%d" % len(self.created)

    def add_image(self, product_id, data, content_type):
        self.images.append((product_id, data, content_type))


class FakeDownloader:
    def __init__(self, results):
        self.results, self.asked = results, []

    def download(self, url):
        self.asked.append(url)
        result = self.results[url]
        if isinstance(result, Exception):
            raise result
        return result


def draft(n, images=()):
    return ProductDraft("https://www.facebook.com/g/posts/%d" % n, "Chaise %d" % n, "Home", 5000, "d", tuple(images))


class SubmitTest(unittest.TestCase):
    def setUp(self):
        self.folder = tempfile.TemporaryDirectory()
        self.state = os.path.join(self.folder.name, "imported.json")
        self.out = io.StringIO()

    def tearDown(self):
        self.folder.cleanup()

    def test_creates_the_product_then_uploads_its_downloaded_images(self):
        store, downloader = FakeStore(), FakeDownloader({"https://i/1.jpg": (b"a", "image/jpeg"), "https://i/2.jpg": None})
        self.assertEqual((1, 0), submit([draft(1, ["https://i/1.jpg", "https://i/2.jpg"])], store, downloader, self.state, out=self.out))
        self.assertEqual([("id-1", b"a", "image/jpeg")], store.images)
        self.assertIn("image not uploaded", self.out.getvalue())
        self.assertEqual({"https://www.facebook.com/g/posts/1"}, read_state(self.state))

    def test_image_links_mode_downloads_and_uploads_nothing(self):
        store, downloader = FakeStore(), FakeDownloader({})
        submit([draft(1, ["https://i/1.jpg"])], store, downloader, self.state, image_links=True, out=self.out)
        self.assertEqual([(draft(1, ["https://i/1.jpg"]), True)], store.created)
        self.assertEqual([], downloader.asked)
        self.assertEqual([], store.images)

    def test_skips_what_the_state_file_or_the_store_already_has(self):
        with open(self.state, "w") as handle:
            json.dump(["https://www.facebook.com/g/posts/1"], handle)
        store = FakeStore(["https://www.facebook.com/g/posts/2"])
        self.assertEqual((1, 2), submit([draft(1), draft(2), draft(3)], store, FakeDownloader({}), self.state, out=self.out))
        self.assertEqual(["Chaise 3"], [d.name for d, _ in store.created])

    def test_dry_run_prints_the_requests_and_sends_nothing(self):
        store = FakeStore()
        self.assertEqual((0, 0), submit([draft(1, ["https://i/1.jpg"])], store, None, self.state, image_links=True, dry_run=True, out=self.out))
        printed = json.loads(self.out.getvalue())
        self.assertEqual(["https://i/1.jpg"], printed["request"]["photoLinks"])
        self.assertEqual([], store.created)
        self.assertFalse(os.path.exists(self.state))

    def test_a_store_error_and_a_block_propagate(self):
        with self.assertRaises(StoreError):
            submit([draft(1)], FakeStore(fail=StoreError(400, "bad")), None, self.state, out=self.out)
        with self.assertRaises(Blocked):
            submit([draft(1, ["https://i/1.jpg"])], FakeStore(), FakeDownloader({"https://i/1.jpg": Blocked("429")}), self.state, out=self.out)


if __name__ == "__main__":
    unittest.main()
