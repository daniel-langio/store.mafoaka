import io
import pathlib
import unittest

from fbimport.scrape.public import PublicScraper

FIXTURES = pathlib.Path(__file__).parent.parent / "fixtures"


class FakeFetcher:
    def __init__(self, pages):
        self.pages = pages

    def page(self, url):
        return (FIXTURES / self.pages[url]).read_text(encoding="utf-8")


class PublicScraperTest(unittest.TestCase):
    def test_yields_a_raw_post_per_page_with_text_and_reports_the_others(self):
        log = io.StringIO()
        scraper = PublicScraper(FakeFetcher({"https://www.facebook.com/a/posts/1": "post_og.html", "https://www.facebook.com/b": "empty_shell.html"}), log)
        posts = list(scraper.scrape(["https://www.facebook.com/a/posts/1", "https://www.facebook.com/b"]))
        self.assertEqual(1, len(posts))
        self.assertEqual("public", posts[0].source)
        self.assertEqual("https://www.facebook.com/a/posts/1", posts[0].url)
        self.assertIn("Prix : Ar 145 000", posts[0].text)
        self.assertEqual(2, len(posts[0].image_urls))
        self.assertIn("https://www.facebook.com/b", log.getvalue())


if __name__ == "__main__":
    unittest.main()
