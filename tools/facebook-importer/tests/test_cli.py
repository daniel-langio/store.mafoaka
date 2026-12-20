import io
import json
import os
import pathlib
import shutil
import tempfile
import unittest

from fbimport import cli
from fbimport.errors import Blocked
from fbimport.scrape.model import RawPost

FIXTURES = pathlib.Path(__file__).parent / "fixtures"


class FakeScraper:
    def __init__(self, error=None):
        self.error = error

    def scrape(self, sources):
        if self.error:
            raise self.error
        yield RawPost("https://www.facebook.com/g/posts/1", "Chaise en chêne\nPrix 45 000 Ar", ("https://i/1.jpg",), "public", "2026-11-23T10:00:00Z")


class FakeStore:
    def __init__(self):
        self.created = []

    def imported_sources(self):
        return set()

    def create_product(self, draft, image_links=False):
        self.created.append(draft)
        return "id-1"

    def add_image(self, *args):
        pass


class FakeDownloader:
    def download(self, url):
        return (b"img", "image/jpeg")


class CliTest(unittest.TestCase):
    def setUp(self):
        self.folder = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.folder)
        self.out = io.StringIO()
        self.run_original = cli.run

    def tearDown(self):
        cli.run = self.run_original

    def args(self, argv):
        captured = {}
        cli.run = lambda args, environ, **kw: captured.update(args=args) or 0
        cli.main(argv, {})
        return captured["args"]

    def _run(self, argv, environ, fakes):
        args = self.args(["--data-dir", self.folder] + argv)
        cli.run = self.run_original
        return cli.run(args, environ if environ is not None else {"STORE_URL": "http://s", "STORE_API_KEY": "k"}, out=self.out, **fakes)

    def test_the_old_usage_is_an_alias_of_run_with_the_public_source(self):
        args = self.args(["--dry-run", "https://www.facebook.com/a/posts/1"])
        self.assertEqual(("run", "public", True, ["https://www.facebook.com/a/posts/1"]), (args.command, args.source, args.dry_run, args.sources))

    def test_the_new_usage_has_its_defaults(self):
        args = self.args(["scrape", "chaise bois"])
        self.assertEqual(("browser", 10, 200, "data"), (args.source, args.scrolls, args.max_items, args.data_dir))

    def test_each_step_runs_alone_through_its_jsonl_file(self):
        self.assertEqual(0, self._run(["scrape", "--source", "public", "u"], None, {"scraper": FakeScraper()}))
        self.assertTrue(os.path.exists(os.path.join(self.folder, "posts.jsonl")))
        self.assertEqual(0, self._run(["format"], None, {}))
        self.assertEqual(0, self._run(["submit"], None, {"store": FakeStore(), "downloader": FakeDownloader()}))
        self.assertIn("done: 1 created", self.out.getvalue())

    def test_run_chains_the_steps_and_a_dry_run_needs_no_store_settings(self):
        self.assertEqual(0, self._run(["run", "--source", "public", "--dry-run", "u"], {}, {"scraper": FakeScraper()}))
        printed = self.out.getvalue()
        self.assertIn('"price": 45000', printed)
        self.assertIn("done: 0 created", printed)

    def test_exit_code_2_when_the_scrape_is_blocked_and_nothing_follows(self):
        self.assertEqual(2, self._run(["run", "--source", "public", "u"], None, {"scraper": FakeScraper(Blocked("login wall"))}))
        self.assertIn("STOPPED: login wall", self.out.getvalue())
        self.assertFalse(os.path.exists(os.path.join(self.folder, "products.jsonl")))

    def test_exit_code_1_without_source_without_files_and_without_store_settings(self):
        self.assertEqual(1, self._run(["scrape"], {}, {}))
        self.assertEqual(1, self._run(["format"], {}, {}))
        self.assertEqual(1, self._run(["submit"], {}, {}))
        shutil.copy(FIXTURES / "raw_posts.jsonl", os.path.join(self.folder, "posts.jsonl"))
        self._run(["format"], {}, {})
        self.assertEqual(1, self._run(["submit"], {}, {}))
        self.assertIn("STORE_URL", self.out.getvalue())

    def test_the_category_flag_and_the_rules_file_apply(self):
        shutil.copy(FIXTURES / "raw_posts.jsonl", os.path.join(self.folder, "posts.jsonl"))
        self._run(["format", "--category", "Misc", "--categories", str(FIXTURES / "categories.json")], {}, {})
        with open(os.path.join(self.folder, "products.jsonl"), encoding="utf-8") as handle:
            self.assertEqual(["Furniture", "Fashion"], [json.loads(line)["category"] for line in handle])
        self.assertEqual(1, self._run(["format", "--categories", "missing.json"], {}, {}))

    def test_marked_posts_join_the_scrape_and_each_owner_uses_their_own_key(self):
        with open(os.path.join(self.folder, "marked.jsonl"), "w", encoding="utf-8") as handle:
            handle.write(RawPost("https://www.facebook.com/z/posts/9", "Table\nPrix 30 000 Ar", (), "extension", "t", "zed").to_json() + "\n")
        self.assertEqual(0, self._run(["run", "--source", "public", "--dry-run", "u"], {}, {"scraper": FakeScraper()}))
        self.assertIn("posts/9", self.out.getvalue())
        self.assertEqual("STORE_API_KEY_ZED", cli.key_name("zed"))
        self.assertEqual(1, self._run(["submit"], {"STORE_URL": "http://s", "STORE_API_KEY": "k"}, {}))
        self.assertIn("STORE_API_KEY_ZED", self.out.getvalue())

    def test_a_pages_file_sets_owner_and_depth_of_each_source(self):
        pages = os.path.join(self.folder, "pages.json")
        with open(pages, "w", encoding="utf-8") as handle:
            json.dump([{"url": "u", "owner": "langio", "depth": 2}], handle)
        seen = []
        scraper = FakeScraper()
        scraper.scrape = lambda sources: seen.extend(sources) or iter(())
        self._run(["scrape", "--pages", pages], {}, {"scraper": scraper})
        self.assertEqual(("u", "langio", 2), (seen[0].url, seen[0].owner, seen[0].depth))
        self.assertEqual(1, self._run(["scrape", "--pages", "missing.json"], {}, {}))


if __name__ == "__main__":
    unittest.main()
