"""The data contract of the format layer: ProductDraft lines in products.jsonl, Skipped lines in skipped.jsonl."""
import json
from dataclasses import dataclass

MAX_NAME = 120
MAX_CATEGORY = 40
MAX_DESCRIPTION = 2000
MAX_IMAGES = 6
MAX_URL = 2048


@dataclass(frozen=True)
class ProductDraft:
    """A product in the shape the store's createProduct needs; imageUrls are sent as photos or as photoLinks."""

    source_url: str
    name: str
    category: str
    price: int
    description: str
    image_urls: tuple = ()
    owner: str = ""

    def to_json(self):
        """One JSON line, with the camelCase field names of the store API."""
        return json.dumps({"sourceUrl": self.source_url, "name": self.name, "category": self.category, "price": self.price,
                           "description": self.description, "imageUrls": list(self.image_urls), "owner": self.owner}, ensure_ascii=False)

    @staticmethod
    def from_json(line):
        """The ProductDraft of a JSON line."""
        data = json.loads(line)
        return ProductDraft(data["sourceUrl"], data["name"], data["category"], int(data["price"]),
                            data.get("description") or "", tuple(data.get("imageUrls") or ()), data.get("owner") or "")


@dataclass(frozen=True)
class Skipped:
    """A post that is not turned into a product, with the reason."""

    url: str
    reason: str

    def to_json(self):
        """One JSON line."""
        return json.dumps({"url": self.url, "reason": self.reason}, ensure_ascii=False)


def read_drafts(path):
    """The ProductDraft list of a products.jsonl file; blank lines are ignored."""
    with open(path, encoding="utf-8") as handle:
        return [ProductDraft.from_json(line) for line in handle if line.strip()]
