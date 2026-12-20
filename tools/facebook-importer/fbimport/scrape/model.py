"""The data contract of the scrape layer: one RawPost per line of posts.jsonl."""
import json
from dataclasses import dataclass, field
from datetime import datetime, timezone

SOURCES = ("browser", "public")


def now_utc():
    """The current time as an ISO 8601 UTC string, seconds precision."""
    return datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


@dataclass(frozen=True)
class RawPost:
    """A post as read from Facebook. `text` is raw: nothing is cleaned or interpreted by the scrape layer."""

    url: str
    text: str
    image_urls: tuple = ()
    source: str = "browser"
    scraped_at: str = field(default_factory=now_utc)
    owner: str = ""

    def to_json(self):
        """One JSON line (no trailing newline)."""
        return json.dumps({"url": self.url, "text": self.text, "image_urls": list(self.image_urls),
                           "source": self.source, "scraped_at": self.scraped_at, "owner": self.owner}, ensure_ascii=False)

    @staticmethod
    def from_json(line):
        """The RawPost of a JSON line; extra fields are ignored."""
        data = json.loads(line)
        return RawPost(data.get("url") or "", data["text"], tuple(data.get("image_urls") or ()),
                       data.get("source", "browser"), data.get("scraped_at", ""), data.get("owner") or "")


@dataclass(frozen=True)
class Page:
    """A source to scrape for one store user: `owner` is the handle whose API key creates the products, `depth` how many screens to scroll (0 = the default)."""

    url: str
    owner: str = ""
    depth: int = 0


def load_pages(path):
    """The Page list of a JSON file: [{"url": ..., "owner": "langio", "depth": 5}, ...]."""
    with open(path, encoding="utf-8") as handle:
        return [Page(item["url"], item.get("owner") or "", int(item.get("depth") or 0)) for item in json.load(handle)]


def as_page(source, owner=""):
    """A Page from a Page or from a plain string source."""
    return source if isinstance(source, Page) else Page(source, owner)


def write_posts(path, posts):
    """Writes the posts as JSON lines (the file is rewritten); returns how many."""
    count = 0
    with open(path, "w", encoding="utf-8") as handle:
        for post in posts:
            handle.write(post.to_json() + "\n")
            handle.flush()
            count += 1
    return count


def read_posts(path):
    """The RawPost list of a posts.jsonl file; blank lines are ignored."""
    with open(path, encoding="utf-8") as handle:
        return [RawPost.from_json(line) for line in handle if line.strip()]
