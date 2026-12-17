import re
from dataclasses import dataclass

from .price import find_price

MAX_NAME = 120
MAX_DESCRIPTION = 2000
MAX_IMAGES = 6
SOURCE_PREFIX = "Source: "
SOURCE_PATTERN = re.compile(r"^Source: (\S+)\s*$", re.MULTILINE)


@dataclass(frozen=True)
class Draft:
    source_url: str
    name: str
    category: str
    price: int
    description: str
    image_urls: tuple

    def payload(self):
        return {"name": self.name, "category": self.category, "price": self.price, "description": self.description}


@dataclass(frozen=True)
class Skipped:
    source_url: str
    reason: str


def _name(text, fallback):
    for line in text.splitlines():
        line = re.sub(r"\s+", " ", line).strip()
        if line:
            return line if len(line) <= MAX_NAME else line[: MAX_NAME - 1].rstrip() + "…"
    return fallback[:MAX_NAME]


def build_product(post, category):
    """A product from a post, or why it is skipped: the store needs a price of at least 300 Ar and a name."""
    price = find_price(post.text)
    if price is None:
        return Skipped(post.url, "no price in Ariary found in the text")
    name = _name(post.text, post.title)
    if not name:
        return Skipped(post.url, "no title or text")
    source = SOURCE_PREFIX + post.url
    body = post.text[: MAX_DESCRIPTION - len(source) - 2].rstrip()
    return Draft(post.url, name, category, price, body + "\n\n" + source, post.image_urls[:MAX_IMAGES])


def source_of(description):
    """The post URL kept at the end of the description of an imported product."""
    match = SOURCE_PATTERN.search(description or "")
    return match.group(1) if match else None
