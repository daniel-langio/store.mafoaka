"""Submit loop: de-duplicate, create the product, add its photos, remember the URL."""
import json
import sys

from .store import payload



def read_state(path):
    """The source URLs already imported by this tool (a JSON list); empty when the file does not exist."""
    try:
        with open(path, encoding="utf-8") as handle:
            return set(json.load(handle))
    except FileNotFoundError:
        return set()


def write_state(path, sources):
    """Writes the imported source URLs, sorted."""
    with open(path, "w", encoding="utf-8") as handle:
        json.dump(sorted(sources), handle, indent=2)


def submit(drafts, store, downloader, state_path, image_links=False, dry_run=False, remote_dedupe=True, out=sys.stdout):
    """Sends the drafts to the store; returns (created, skipped).

    Already imported means: in the local state file or, with remote_dedupe and not dry_run, in the store's products.
    A dry run prints what would be sent and sends nothing (store and downloader may be None).
    Raises StoreError (exit 1) and Blocked (exit 2).
    """
    known = read_state(state_path)
    if remote_dedupe and not dry_run:
        known |= store.imported_sources()
    created = skipped = 0
    for draft in drafts:
        if draft.source_url in known:
            print("skip (already imported): " + draft.source_url, file=out)
            skipped += 1
            continue
        if dry_run:
            print(json.dumps({"sourceUrl": draft.source_url, "request": payload(draft, image_links),
                              "uploads": [] if image_links else list(draft.image_urls)}, ensure_ascii=False, indent=2), file=out)
            continue
        product_id = store.create_product(draft, image_links)
        known.add(draft.source_url)
        write_state(state_path, known)
        created += 1
        print("created %s from %s" % (product_id, draft.source_url), file=out)
        if image_links:
            continue
        for image_url in draft.image_urls:
            image = downloader.download(image_url)
            if image is None:
                print("  image not uploaded (expired, not JPEG/PNG, or over 5 MB): " + image_url[:80], file=out)
                continue
            store.add_image(product_id, *image)
    return created, skipped


__all__ = ["read_state", "submit", "write_state"]
