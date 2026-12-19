import pathlib
import unittest

from fbimport.scrape.parse import looks_like_login_wall, parse_post

FIXTURES = pathlib.Path(__file__).parent.parent / "fixtures"


def fixture(name):
    return (FIXTURES / name).read_text(encoding="utf-8")


class ParseTest(unittest.TestCase):
    def test_reads_the_text_and_the_images_of_the_open_graph_tags(self):
        post = parse_post(fixture("post_og.html"), "https://www.facebook.com/ateliervola/posts/1001")
        self.assertEqual("Atelier Vola - Chaise en chêne massif", post.title)
        self.assertEqual("Chaise en chêne massif, finition huilée.\nHauteur 82 cm, livrée à Antananarivo.\nPrix : Ar 145 000", post.text)
        self.assertEqual(("https://scontent.example.net/v/t39/chaise-1.jpg", "https://scontent.example.net/v/t39/chaise-2.jpg"), post.image_urls)
        self.assertEqual("https://www.facebook.com/ateliervola/posts/1001", post.url)

    def test_prefers_the_json_ld_of_the_page(self):
        post = parse_post(fixture("post_ldjson.html"), "https://www.facebook.com/x/posts/2")
        self.assertEqual("Panier en raphia tressé à la main\nPrix 25 000 Ar, 3 couleurs", post.text)
        self.assertEqual("Panier en raphia", post.title)
        self.assertEqual(2, len(post.image_urls))

    def test_reads_the_whole_caption_of_a_reel_from_its_oembed_link(self):
        post = parse_post(fixture("reel_oembed.html"), "https://www.facebook.com/share/r/1")
        self.assertEqual("VOITURE ACROBATIQUE – RC STUNT CAR\n\nPrix : 48 000 Ar / unité", post.text)

    def test_a_page_without_text_gives_nothing(self):
        self.assertIsNone(parse_post(fixture("empty_shell.html"), "https://www.facebook.com/x"))

    def test_recognises_the_login_wall(self):
        self.assertTrue(looks_like_login_wall(fixture("login_wall.html"), "https://www.facebook.com/x/posts/3"))
        self.assertTrue(looks_like_login_wall("<html></html>", "https://www.facebook.com/login/?next=x"))
        self.assertTrue(looks_like_login_wall("<html></html>", "https://web.facebook.com/checkpoint/1"))
        self.assertFalse(looks_like_login_wall(fixture("post_og.html"), "https://www.facebook.com/ateliervola/posts/1001"))
        self.assertFalse(looks_like_login_wall(fixture("empty_shell.html"), "https://www.facebook.com/x"))


if __name__ == "__main__":
    unittest.main()
