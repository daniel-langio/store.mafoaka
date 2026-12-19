"""Price extraction in Ariary from free text.

Tiny numbers are noise ("3 Ar", mitady-trano's rule): only a price from MIN_PRICE (the store minimum) to MAX_PRICE counts.
"""
import re

MIN_PRICE = 300
MAX_PRICE = 100_000_000

_NUMBER = r"(\d{1,3}(?:[   .,]\d{3})+|\d+)"
_UNIT = r"(?<![A-Za-z])(?:Ar|Ariary|MGA)(?![A-Za-z])"
_BEFORE = re.compile(_UNIT + r"\s*" + _NUMBER + r"(?!\d)", re.IGNORECASE)
_AFTER = re.compile(_NUMBER + r"\s*(k|mille)?\s*" + _UNIT, re.IGNORECASE)


def _to_int(digits, thousands):
    value = int(re.sub(r"[   .,]", "", digits))
    return value * 1000 if thousands else value


def find_price(text):
    """The first price in Ariary found in the text ("Ar 25 000", "25000 Ar", "25k Ar", "25 mille Ar", "MGA 25.000"), or None."""
    found = []
    for match in _BEFORE.finditer(text or ""):
        found.append((match.start(), _to_int(match.group(1), False)))
    for match in _AFTER.finditer(text or ""):
        found.append((match.start(), _to_int(match.group(1), bool(match.group(2)))))
    for _, price in sorted(found):
        if MIN_PRICE <= price <= MAX_PRICE:
            return price
    return None
