import unittest

from fbimport.parse import Post
from fbimport.product import Draft, Skipped, build_product, source_of


class ProductTest(unittest.TestCase):
    def post(self, text, title="Titre"):
        return Post("https://www.facebook.com/x/posts/1", title, text, ("https://img/1.jpg",) * 8)

    def test_builds_a_product_with_its_price_and_the_source_in_the_description(self):
        draft = build_product(self.post("Chaise en chêne\nPrix : Ar 145 000"), "Home")
        self.assertIsInstance(draft, Draft)
        self.assertEqual("Chaise en chêne", draft.name)
        self.assertEqual(145000, draft.price)
        self.assertEqual("Home", draft.category)
        self.assertEqual("Chaise en chêne\nPrix : Ar 145 000\n\nSource: https://www.facebook.com/x/posts/1", draft.description)
        self.assertEqual(6, len(draft.image_urls))
        self.assertEqual({"name": "Chaise en chêne", "category": "Home", "price": 145000, "description": draft.description}, draft.payload())

    def test_a_post_without_a_price_is_skipped_with_its_reason(self):
        skipped = build_product(self.post("Nouvelle collection"), "Home")
        self.assertEqual(Skipped("https://www.facebook.com/x/posts/1", "no price in Ariary found in the text"), skipped)

    def test_the_name_and_the_description_respect_the_limits_of_the_store(self):
        draft = build_product(self.post("N" * 300 + "\nAr 5 000\n" + "d" * 3000), "Home")
        self.assertEqual(120, len(draft.name))
        self.assertTrue(draft.name.endswith("…"))
        self.assertLessEqual(len(draft.description), 2000)
        self.assertTrue(draft.description.endswith("Source: https://www.facebook.com/x/posts/1"))

    def test_the_source_is_read_back_from_a_description(self):
        self.assertEqual("https://www.facebook.com/x/posts/1", source_of("Text\n\nSource: https://www.facebook.com/x/posts/1"))
        self.assertIsNone(source_of("No source here"))
        self.assertIsNone(source_of(None))


if __name__ == "__main__":
    unittest.main()
