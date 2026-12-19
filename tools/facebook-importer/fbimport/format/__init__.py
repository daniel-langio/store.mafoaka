"""Format layer: turns raw posts into the shape the store needs. Pure functions, standard library only, no network.

Contract: reads `RawPost` lines (posts.jsonl), writes `ProductDraft` lines (products.jsonl) and `Skipped` lines (skipped.jsonl).
"""
from ..scrape.model import read_posts
from .draft import format_post
from .model import ProductDraft, Skipped, read_drafts
from .rules import CategoryRules


def format_posts(posts, rules):
    """Formats every post; returns (drafts, skipped). A URL already formatted in this run is skipped as a duplicate."""
    drafts, skipped, seen = [], [], set()
    for post in posts:
        result = format_post(post, rules)
        if isinstance(result, ProductDraft):
            if result.source_url in seen:
                skipped.append(Skipped(post.url, "duplicate sourceUrl in this run"))
                continue
            seen.add(result.source_url)
            drafts.append(result)
        else:
            skipped.append(result)
    return drafts, skipped


def format_file(posts_path, products_path, skipped_path, rules):
    """posts.jsonl to products.jsonl and skipped.jsonl; returns (drafts, skipped)."""
    drafts, skipped = format_posts(read_posts(posts_path), rules)
    for path, items in ((products_path, drafts), (skipped_path, skipped)):
        with open(path, "w", encoding="utf-8") as handle:
            handle.writelines(item.to_json() + "\n" for item in items)
    return drafts, skipped


__all__ = ["CategoryRules", "ProductDraft", "Skipped", "format_file", "format_post", "format_posts", "read_drafts"]
