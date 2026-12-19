import os
import pathlib
import tempfile
import unittest

from fbimport.format import CategoryRules, format_file, read_drafts

FIXTURES = pathlib.Path(__file__).parent.parent / "fixtures"


class FormatFileTest(unittest.TestCase):
    def test_writes_products_and_skipped_jsonl_that_read_back(self):
        with tempfile.TemporaryDirectory() as folder:
            products, skipped = os.path.join(folder, "products.jsonl"), os.path.join(folder, "skipped.jsonl")
            drafts, _ = format_file(str(FIXTURES / "raw_posts.jsonl"), products, skipped, CategoryRules("Imported"))
            self.assertEqual(drafts, read_drafts(products))
            with open(skipped, encoding="utf-8") as handle:
                self.assertEqual(3, len(handle.readlines()))


if __name__ == "__main__":
    unittest.main()
