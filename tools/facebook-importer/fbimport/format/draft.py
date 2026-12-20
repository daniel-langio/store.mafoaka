"""RawPost to ProductDraft or Skipped. Pure functions, standard library only, no network."""
import re
from urllib.parse import urlsplit

from ..scrape.model import RawPost
from .clean import clean_text
from .model import MAX_DESCRIPTION, MAX_IMAGES, MAX_NAME, MAX_URL, ProductDraft, Skipped
from .price import find_price

# A post that looks for something instead of offering it. Tested on the body, never on the header (group names say "mitady").
SEEKING = re.compile(r"\bmitady\b|\bje cherche\b|\bnous cherchons\b|\blooking for\b|\bwanted\b", re.I)
_UNIT_WORDS = re.compile(r"\b(ar|mga|ariary|k|mille)\b", re.I)
_LETTER = re.compile(r"[^\W\d_]")


def is_seeking(body):
    """True for a "wanted" post."""
    return bool(SEEKING.search(body))


def _meaningful(line):
    """A line that can name a product: not emoji-only, hashtag-only, phone-only, price-only or a "Prix" line."""
    if not _LETTER.search(_UNIT_WORDS.sub("", line)):
        return False
    if all(word.startswith("#") for word in line.split()):
        return False
    return not re.match(r"^\W*prix\b", line, re.I)


def make_name(body):
    """The first meaningful line, at most 120 characters with an ellipsis; None when no line qualifies."""
    for line in body.splitlines():
        line = re.sub(r"\s+", " ", line).strip()
        if _meaningful(line):
            line = line.lstrip("*-•·:| ").strip() or line
            return line if len(line) <= MAX_NAME else line[: MAX_NAME - 1].rstrip() + "…"
    return None


def _valid_url(url):
    parts = urlsplit(url or "")
    return parts.scheme in ("http", "https") and bool(parts.netloc) and len(url) <= MAX_URL


def format_post(post, rules):
    """A ProductDraft from a RawPost, or Skipped with the reason.

    The store needs a source URL, a name (1-120), a price (300 to 100 000 000 Ar), a description (at most 2000) and at most 6 images.
    With several prices in the post, the first is kept and the full text stays in the description.
    """
    if not _valid_url(post.url):
        return Skipped(post.url, "no permalink: the post has no absolute http(s) URL to use as sourceUrl")
    body = clean_text(post.text)
    if not body:
        return Skipped(post.url, "no text left after cleaning")
    if is_seeking(body):
        return Skipped(post.url, "seeking post (someone looks for something)")
    price = find_price(body)
    if price is None:
        return Skipped(post.url, "no price in Ariary found in the text")
    name = make_name(body)
    if name is None:
        return Skipped(post.url, "no meaningful line to use as the name")
    images = tuple(url for url in dict.fromkeys(post.image_urls) if url.startswith("https://") and len(url) <= MAX_URL)[:MAX_IMAGES]
    return ProductDraft(post.url, name, rules.category(body), price, body[:MAX_DESCRIPTION].rstrip(), images, post.owner)
