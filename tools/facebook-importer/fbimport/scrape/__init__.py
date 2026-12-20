"""Scrape layer: gets raw posts from Facebook and writes them to posts.jsonl.

Contract: every scraper has `scrape(sources)` yielding `RawPost` (see `model.py`). The text stays raw; cleaning is the format layer's job.
Scrapers: `BrowserScraper` (the user's own logged-in Chrome over CDP) and `PublicScraper` (logged-out HTTP).
"""
from .model import Page, RawPost, load_pages, read_posts, write_posts

__all__ = ["Page", "RawPost", "load_pages", "read_posts", "write_posts"]
