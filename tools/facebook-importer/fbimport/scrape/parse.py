"""Open Graph and JSON-LD parser of a public Facebook page (used by the public scraper)."""
import json
from dataclasses import dataclass
from html.parser import HTMLParser


@dataclass(frozen=True)
class Post:
    url: str
    title: str
    text: str
    image_urls: tuple


class _Collector(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.meta = {}
        self.images = []
        self.json_ld = []
        self.title = ""
        self.oembed_title = ""
        self._in_title = False
        self._in_ld = False
        self._ld = []

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if tag == "meta":
            key = attrs.get("property") or attrs.get("name")
            content = attrs.get("content")
            if key and content:
                if key == "og:image":
                    self.images.append(content)
                self.meta.setdefault(key, content)
        elif tag == "link" and attrs.get("rel") == "alternate" and "oembed" in (attrs.get("href") or ""):
            self.oembed_title = self.oembed_title or attrs.get("title") or ""
        elif tag == "title":
            self._in_title = True
        elif tag == "script" and attrs.get("type") == "application/ld+json":
            self._in_ld = True
            self._ld = []

    def handle_endtag(self, tag):
        if tag == "title":
            self._in_title = False
        elif tag == "script" and self._in_ld:
            self._in_ld = False
            self.json_ld.append("".join(self._ld))

    def handle_data(self, data):
        if self._in_title:
            self.title += data
        elif self._in_ld:
            self._ld.append(data)


def _ld_objects(blocks):
    for block in blocks:
        try:
            data = json.loads(block)
        except ValueError:
            continue
        yield from data if isinstance(data, list) else [data]


def _ld_images(value):
    if isinstance(value, str):
        return [value]
    if isinstance(value, dict):
        return _ld_images(value.get("url") or value.get("contentUrl"))
    if isinstance(value, list):
        return [url for item in value for url in _ld_images(item)]
    return []


def parse_post(html, source_url):
    """The post of a public page, read from its Open Graph tags and its JSON-LD; None when it has no text.

    A page that Facebook builds with JavaScript only carries the tags, so a page of the account (not a post) gives its description at best.
    """
    collector = _Collector()
    collector.feed(html)
    text = ""
    images = list(collector.images)
    for item in _ld_objects(collector.json_ld):
        text = text or item.get("articleBody") or item.get("description") or item.get("text") or ""
        images += _ld_images(item.get("image"))
    # a reel cuts og:description to its first line; its oEmbed link carries the whole caption
    text = (text or max(collector.meta.get("og:description") or "", collector.meta.get("description") or "", collector.oembed_title, key=len)).strip()
    if not text:
        return None
    url = collector.meta.get("og:url") or source_url
    title = (collector.meta.get("og:title") or collector.title).strip()
    return Post(url=source_url, title=title, text=text, image_urls=tuple(dict.fromkeys(images)))


def looks_like_login_wall(html, final_url):
    """True when Facebook answered with its login page instead of the public content."""
    path = final_url.split("facebook.com", 1)[-1].split("?", 1)[0]
    if path.startswith(("/login", "/checkpoint")):
        return True
    collector = _Collector()
    collector.feed(html)
    title = (collector.meta.get("og:title") or collector.title).strip().lower()
    return title.startswith(("log in", "log into", "connexion", "se connecter")) and not collector.meta.get("og:description")
