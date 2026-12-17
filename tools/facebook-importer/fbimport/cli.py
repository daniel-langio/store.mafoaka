import argparse
import json
import os
import sys

from .fetch import Blocked, Fetcher
from .parse import parse_post
from .product import Draft, build_product
from .store import Store, StoreError

DEFAULT_USER_AGENT = "mafoaka-importer/0.1 (+https://store.mafoaka.site)"


def _urls(text):
    return [url.strip() for url in (text or "").replace("\n", ",").split(",") if url.strip()]


def _read_state(path):
    try:
        with open(path, encoding="utf-8") as handle:
            return set(json.load(handle))
    except FileNotFoundError:
        return set()


def _write_state(path, sources):
    with open(path, "w", encoding="utf-8") as handle:
        json.dump(sorted(sources), handle, indent=2)


def run(args, environ, fetcher=None, store=None, out=sys.stdout):
    """Imports the posts of the URLs; returns 0 when done, 2 when Facebook blocked the import, 1 on a store error."""
    urls = args.urls or _urls(environ.get("SOURCE_URLS"))
    if not urls:
        print("No URL: give post URLs as arguments or in SOURCE_URLS.", file=out)
        return 1
    fetcher = fetcher or Fetcher(environ.get("USER_AGENT", DEFAULT_USER_AGENT), float(environ.get("IMPORT_DELAY_SECONDS", args.delay)))
    category = environ.get("DEFAULT_CATEGORY", args.category)
    known = _read_state(args.state)
    if not args.dry_run:
        if not environ.get("STORE_URL") or not environ.get("STORE_API_KEY"):
            print("STORE_URL and STORE_API_KEY are required without --dry-run.", file=out)
            return 1
        store = store or Store(environ["STORE_URL"], environ["STORE_API_KEY"])
        if not args.no_remote_dedupe:
            known |= store.imported_sources()
    created = skipped = 0
    try:
        for url in urls:
            if url in known:
                print("skip (already imported): " + url, file=out)
                skipped += 1
                continue
            post = parse_post(fetcher.page(url), url)
            if post is None:
                print("skip (no text found, the page may need JavaScript): " + url, file=out)
                skipped += 1
                continue
            draft = build_product(post, category)
            if not isinstance(draft, Draft):
                print("skip (%s): %s" % (draft.reason, url), file=out)
                skipped += 1
                continue
            if args.dry_run:
                print(json.dumps({"source": url, "product": draft.payload(), "images": list(draft.image_urls)}, ensure_ascii=False, indent=2), file=out)
                continue
            product_id = store.create_product(draft)
            for image_url in draft.image_urls:
                image = fetcher.image(image_url)
                if image is not None:
                    store.add_image(product_id, *image)
            known.add(url)
            _write_state(args.state, known)
            created += 1
            print("created %s from %s" % (product_id, url), file=out)
    except Blocked as blocked:
        print("STOPPED: " + str(blocked), file=out)
        return 2
    except StoreError as error:
        print("STORE ERROR: " + str(error), file=out)
        return 1
    print("done: %d created, %d skipped" % (created, skipped), file=out)
    return 0


def main(argv=None):
    parser = argparse.ArgumentParser(prog="fbimport", description="Import public Facebook posts as MAFOAKA products.")
    parser.add_argument("urls", nargs="*", help="post URLs (or SOURCE_URLS, comma separated)")
    parser.add_argument("--dry-run", action="store_true", help="print what would be sent, create nothing")
    parser.add_argument("--delay", type=float, default=5.0, help="seconds between two requests to Facebook (IMPORT_DELAY_SECONDS)")
    parser.add_argument("--category", default="Imported", help="category of the products (DEFAULT_CATEGORY)")
    parser.add_argument("--state", default="imported.json", help="file that remembers the post URLs already imported")
    parser.add_argument("--no-remote-dedupe", action="store_true", help="do not read the store to find the posts already imported")
    return run(parser.parse_args(argv), os.environ)
