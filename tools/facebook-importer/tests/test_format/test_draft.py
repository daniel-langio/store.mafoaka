import pathlib
import unittest

from fbimport.format import CategoryRules, ProductDraft, Skipped, format_posts
from fbimport.format.draft import format_post, is_seeking, make_name
from fbimport.format.rules import CategoryRules as Rules
from fbimport.scrape.model import RawPost, read_posts

FIXTURES = pathlib.Path(__file__).parent.parent / "fixtures"
URL = "https://www.facebook.com/groups/1/posts/2/"


def post(text, url=URL, images=()):
    return RawPost(url, text, tuple(images), "browser", "2026-11-23T10:00:00Z")


class NameTest(unittest.TestCase):
    def test_skips_emoji_hashtag_phone_price_and_prix_lines(self):
        self.assertEqual("Sac en raphia", make_name("🔥🔥\n#vente #promo\n0341234567\n+261 34 12 345 67\nPrix : 5 000 Ar\n25 000 Ar\nSac en raphia"))

    def test_strips_bullets_and_cuts_at_120_with_an_ellipsis(self):
        self.assertEqual("Chaise", make_name("* Chaise"))
        name = make_name("N" * 300)
        self.assertEqual(120, len(name))
        self.assertTrue(name.endswith("…"))

    def test_none_when_nothing_qualifies(self):
        self.assertIsNone(make_name("🔥\n0341234567"))


class FormatPostTest(unittest.TestCase):
    rules = Rules("Imported")

    def test_builds_a_draft_in_the_store_shape(self):
        draft = format_post(post("Chaise en chêne\nPrix : Ar 145 000", images=["https://i/1.jpg"] * 2 + ["http://i/2.jpg"] + ["https://i/a%d.jpg" % n for n in range(9)]), self.rules)
        self.assertEqual(ProductDraft(URL, "Chaise en chêne", "Imported", 145000, "Chaise en chêne\nPrix : Ar 145 000",
                                      ("https://i/1.jpg",) + tuple("https://i/a%d.jpg" % n for n in range(5))), draft)

    def test_keeps_the_first_price_and_the_whole_text(self):
        draft = format_post(post("Sac\n25k Ar ou 40 000 Ar"), self.rules)
        self.assertEqual(25000, draft.price)
        self.assertIn("40 000 Ar", draft.description)

    def test_skips_with_a_reason(self):
        cases = {"Belle robe": "no price", "Mitady chaise\nBudget 30 000 Ar": "seeking", "": "no text", "🔥\n5 000 Ar": "no meaningful line"}
        for text, reason in cases.items():
            result = format_post(post(text), self.rules)
            self.assertIsInstance(result, Skipped, text)
            self.assertIn(reason, result.reason)
        self.assertIn("permalink", format_post(post("Table 5 000 Ar", url=""), self.rules).reason)
        self.assertIn("permalink", format_post(post("Table 5 000 Ar", url="/relative"), self.rules).reason)

    def test_a_group_name_with_mitady_in_the_header_is_not_a_seeking_post(self):
        text = "Mitady Trano Tana\nRakoto\nil y a 2 heures\nLundi 23 novembre 2026 à 09:14\nChaise 5 000 Ar"
        self.assertIsInstance(format_post(post(text), self.rules), ProductDraft)
        self.assertTrue(is_seeking("Je cherche une chaise"))

    def test_the_description_is_at_most_2000_characters(self):
        draft = format_post(post("Chaise\nAr 5 000\n" + "d" * 3000), self.rules)
        self.assertLessEqual(len(draft.description), 2000)

    def test_category_comes_from_the_rules_then_the_default(self):
        rules = CategoryRules.load(str(FIXTURES / "categories.json"), "Imported")
        self.assertEqual("Furniture", format_post(post("Une Chaise 5 000 Ar"), rules).category)
        self.assertEqual("Imported", format_post(post("Vélo 5 000 Ar"), rules).category)

    def test_refuses_a_category_over_40_characters(self):
        import json, os, tempfile
        with tempfile.TemporaryDirectory() as folder:
            path = os.path.join(folder, "c.json")
            with open(path, "w") as handle:
                json.dump({"C" * 41: ["x"]}, handle)
            with self.assertRaises(ValueError):
                CategoryRules.load(path, "Imported")


class FixtureFileTest(unittest.TestCase):
    def test_formats_posts_shaped_like_mitady_trano_output(self):
        drafts, skipped = format_posts(read_posts(str(FIXTURES / "raw_posts.jsonl")), CategoryRules.load(str(FIXTURES / "categories.json"), "Imported"))
        self.assertEqual(["Chaise en chêne massif 🪑", "Sac en raphia fait main"], [d.name for d in drafts])
        self.assertEqual([45000, 25000], [d.price for d in drafts])
        self.assertEqual(["Furniture", "Fashion"], [d.category for d in drafts])
        self.assertIn("0341234567", drafts[0].description)
        self.assertIn("#meuble #chaise", drafts[0].description)
        self.assertNotIn("Commenter", drafts[0].description)
        self.assertEqual(3, len(skipped))

    def test_a_duplicate_source_url_is_skipped(self):
        drafts, skipped = format_posts([post("Chaise 5 000 Ar"), post("Chaise 5 000 Ar")], CategoryRules("Imported"))
        self.assertEqual((1, 1), (len(drafts), len(skipped)))


if __name__ == "__main__":
    unittest.main()
