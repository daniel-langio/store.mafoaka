"""Submit layer: sends products.jsonl to the MAFOAKA store through its /v1 API.

Contract: reads `ProductDraft` lines (products.jsonl). Photos: downloaded and uploaded by default,
or sent as `photoLinks` with image_links (the store then displays them without downloading; they may expire).
"""
from .images import ImageDownloader
from .importer import submit
from .store import Store, payload

__all__ = ["ImageDownloader", "Store", "payload", "submit"]
