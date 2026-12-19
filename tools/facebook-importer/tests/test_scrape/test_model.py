import os
import tempfile
import unittest

from fbimport.scrape.model import RawPost, read_posts, write_posts


class RawPostTest(unittest.TestCase):
    def test_round_trips_through_a_jsonl_file_and_keeps_the_text_raw(self):
        post = RawPost("https://www.facebook.com/x/posts/1", "  Chaise… Voir plus\n\u200b", ("https://scontent.example.net/a.jpg",), "browser", "2026-11-23T10:00:00Z")
        with tempfile.TemporaryDirectory() as folder:
            path = os.path.join(folder, "posts.jsonl")
            self.assertEqual(1, write_posts(path, iter([post])))
            self.assertEqual([post], read_posts(path))

    def test_the_scrape_time_is_an_iso_utc_string(self):
        self.assertRegex(RawPost("u", "t").scraped_at, r"^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\dZ$")


if __name__ == "__main__":
    unittest.main()
