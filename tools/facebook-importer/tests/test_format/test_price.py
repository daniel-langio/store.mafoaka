import unittest

from fbimport.format.price import find_price


class PriceTest(unittest.TestCase):
    def test_reads_the_ariary_patterns(self):
        for text, price in [("Prix : Ar 25 000", 25000), ("25000 Ar", 25000), ("25 000Ar", 25000), ("Ar25000", 25000), ("MGA 25.000", 25000),
                            ("pour 25,000 Ariary seulement", 25000), ("25k Ar", 25000), ("25 mille Ar", 25000), ("Ar 25 000", 25000), ("ar 1 250 000", 1250000)]:
            self.assertEqual(price, find_price(text), text)

    def test_takes_the_first_price_in_the_valid_range(self):
        self.assertEqual(45000, find_price("Ar 100 puis 45 000 Ar ou 50 000 Ar"))

    def test_finds_nothing_in_a_text_without_a_price(self):
        for text in ["", None, "Chaise 82 cm", "Arrivage de 25000 chaises", "Marché de 12 000"]:
            self.assertIsNone(find_price(text), text)

    def test_refuses_a_price_outside_the_store_limits(self):
        self.assertIsNone(find_price("Ar 299"))
        self.assertIsNone(find_price("Ar 100 000 001"))


if __name__ == "__main__":
    unittest.main()
