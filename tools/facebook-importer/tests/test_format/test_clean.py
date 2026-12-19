import unittest

from fbimport.format.clean import clean, clean_text, strip_header, tidy


class CleanTest(unittest.TestCase):
    def test_clean_drops_watermarks_and_single_character_lines(self):
        self.assertEqual("Chaise\nPrix 5 000 Ar", clean("Facebook\nChaise\n͏\nF\n  Prix 5 000 Ar \nFacebook"))

    def test_tidy_drops_the_ui_but_keeps_phone_numbers_and_hashtags(self):
        text = "Rakoto et Rasoa en sont membres.\nRejoindre\n·\n12\nChaise 5 000 Ar Voir moins\n#meuble\n0341234567\nCommenter en tant que Test User"
        self.assertEqual("Chaise 5 000 Ar\n#meuble\n0341234567", tidy(text))

    def test_tidy_removes_the_see_more_cut(self):
        self.assertEqual("Belle maison", tidy("Belle maison … Voir plus"))

    def test_strip_header_drops_group_author_and_timestamps(self):
        text = "Vente Tana\nRakoto Jean\nil y a 3 heures\nLundi 23 novembre 2026 à 09:14\nChaise 5 000 Ar"
        self.assertEqual("Chaise 5 000 Ar", strip_header(text))
        self.assertEqual("Chaise 5 000 Ar\nTable", strip_header("Chaise 5 000 Ar\nTable"))

    def test_clean_text_chains_the_steps(self):
        self.assertEqual("Sac\n0321234567", clean_text("Groupe\nAuteur\nHier\nFacebook\nSac\n0321234567\nJ'aime"))


if __name__ == "__main__":
    unittest.main()
