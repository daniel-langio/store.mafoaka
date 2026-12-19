import unittest

from fbimport.scrape.browser import block_reason, is_single_post, is_truncated, permalink, source_url


class BrowserHelpersTest(unittest.TestCase):
    def test_extracts_the_permalink_of_a_group_post(self):
        self.assertEqual("https://www.facebook.com/groups/111/posts/222/", permalink("/groups/111/?multi_permalinks=222&__cft__[0]=x"))
        self.assertEqual("https://www.facebook.com/groups/111/posts/222/", permalink("https://www.facebook.com/groups/111/posts/222/?comment_id=1"))

    def test_extracts_the_permalink_of_a_page_post_and_a_share_link(self):
        self.assertEqual("https://www.facebook.com/ateliervola/posts/1001", permalink("https://www.facebook.com/ateliervola/posts/1001?__cft__=x"))
        self.assertEqual("https://www.facebook.com/share/p/1ABC", permalink("/share/p/1ABC/?mibextid=x"))

    def test_no_permalink_for_other_links(self):
        for href in (None, "", "?__cft__[0]=abc", "/ateliervola/"):
            self.assertIsNone(permalink(href), href)

    def test_detects_a_truncated_text(self):
        self.assertTrue(is_truncated("Belle maison … Voir plus"))
        self.assertTrue(is_truncated("Nice house... See more"))
        self.assertFalse(is_truncated("Belle maison à vendre"))

    def test_detects_the_block_pages(self):
        self.assertIn("login", block_reason("https://www.facebook.com/login/?next=x", ""))
        self.assertIn("checkpoint", block_reason("https://www.facebook.com/checkpoint/123", ""))
        self.assertIsNotNone(block_reason("https://www.facebook.com/", "You're temporarily blocked\nIt looks like you were misusing this feature"))
        self.assertIsNotNone(block_reason("https://www.facebook.com/", "Vous êtes temporairement bloqué"))
        self.assertIsNotNone(block_reason("https://www.facebook.com/", "Please try again later"))
        self.assertIsNone(block_reason("https://www.facebook.com/groups/1", "Chaise en chêne 45 000 Ar"))

    def test_a_plain_query_becomes_a_search_url_and_an_url_stays(self):
        self.assertEqual("https://www.facebook.com/search/posts/?q=chaise%20bois", source_url("chaise bois"))
        self.assertEqual("https://www.facebook.com/groups/1", source_url("https://www.facebook.com/groups/1"))

    def test_tells_a_post_url_from_a_feed_url(self):
        self.assertTrue(is_single_post("https://www.facebook.com/ateliervola/posts/1001"))
        self.assertTrue(is_single_post("https://www.facebook.com/share/p/1ABC/"))
        self.assertFalse(is_single_post("https://www.facebook.com/groups/111"))
        self.assertFalse(is_single_post("https://www.facebook.com/search/posts/?q=x"))


if __name__ == "__main__":
    unittest.main()
