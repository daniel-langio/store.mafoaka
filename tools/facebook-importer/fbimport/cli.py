"""Command line: scrape, format, submit, or run all three. Exit codes: 0 ok, 1 store or usage error, 2 blocked by Facebook."""
import argparse
import os
import re
import sys

from .errors import Blocked, StoreError
from .format import CategoryRules, format_file, read_drafts
from .scrape.marked import read_marked, serve
from .scrape.model import Page, load_pages, write_posts
from .submit import ImageDownloader, Store, submit

DEFAULT_USER_AGENT = "mafoaka-importer/0.1 (+https://store.mafoaka.site)"
DEFAULT_CATEGORY = "Imported"
COMMANDS = ("scrape", "format", "submit", "run", "serve")


def _list(text):
    return [item.strip() for item in (text or "").replace("\n", ",").split(",") if item.strip()]


def _paths(args):
    data = args.data_dir
    return {"posts": os.path.join(data, "posts.jsonl"), "products": os.path.join(data, "products.jsonl"),
            "skipped": os.path.join(data, "skipped.jsonl"), "state": getattr(args, "state", None) or os.path.join(data, "imported.json"),
            "marked": os.path.join(data, "marked.jsonl")}


def _scraper(args, environ):
    if args.source == "public":
        from .scrape.public import PublicScraper
        return PublicScraper.create(environ.get("USER_AGENT", DEFAULT_USER_AGENT), float(environ.get("IMPORT_DELAY_SECONDS", args.delay)))
    from .scrape.browser import BrowserScraper
    return BrowserScraper(args.cdp_url or environ.get("CDP_URL", "http://localhost:9222"), args.scrolls, args.max_items, args.max_depth)


def do_scrape(args, environ, paths, out, scraper=None):
    """scrape step: sources to posts.jsonl; returns the exit code."""
    sources = [Page(source, args.owner) for source in (args.sources or _list(environ.get("SOURCE_URLS")))]
    try:
        sources += load_pages(args.pages) if args.pages else []
    except (OSError, ValueError, KeyError) as error:
        print("Bad pages file: %s" % error, file=out)
        return 1
    marked = read_marked(paths["marked"])
    if not sources and not marked:
        print("No source: give search queries or URLs as arguments, --pages, SOURCE_URLS, or mark posts with the extension (serve).", file=out)
        return 1
    try:
        scraped = (scraper or _scraper(args, environ)).scrape(sources) if sources else ()
        count = write_posts(paths["posts"], _merged(scraped, marked))
    except Blocked as blocked:
        print("STOPPED: " + str(blocked), file=out)
        return 2
    print("scraped %d posts into %s" % (count, paths["posts"]), file=out)
    return 0


def _merged(scraped, marked):
    """The scraped posts, then the marked ones whose URL was not scraped."""
    seen = set()
    for post in scraped:
        seen.add(post.url)
        yield post
    yield from (post for post in marked if post.url not in seen)


def do_format(args, environ, paths, out):
    """format step: posts.jsonl to products.jsonl and skipped.jsonl; returns the exit code."""
    if not os.path.exists(paths["posts"]):
        print("No %s: run the scrape step first." % paths["posts"], file=out)
        return 1
    default = args.category or environ.get("DEFAULT_CATEGORY", DEFAULT_CATEGORY)
    rules_path = args.categories or ("categories.json" if os.path.exists("categories.json") else None)
    try:
        rules = CategoryRules.load(rules_path, default) if rules_path else CategoryRules(default)
    except (OSError, ValueError) as error:
        print("Bad category rules: %s" % error, file=out)
        return 1
    drafts, skipped = format_file(paths["posts"], paths["products"], paths["skipped"], rules)
    print("formatted %d products into %s, %d skipped (reasons in %s)" % (len(drafts), paths["products"], len(skipped), paths["skipped"]), file=out)
    return 0


def key_name(owner):
    """The environment variable of an owner's API key: STORE_API_KEY_LANGIO for langio, STORE_API_KEY for no owner."""
    return "STORE_API_KEY" + ("_" + re.sub(r"[^A-Za-z0-9]", "_", owner).upper() if owner else "")


def api_key(environ, owner):
    """The API key of an owner, or None."""
    return environ.get(key_name(owner))


def do_submit(args, environ, paths, out, store=None, downloader=None):
    """submit step: products.jsonl to the store; returns the exit code."""
    if not os.path.exists(paths["products"]):
        print("No %s: run the format step first." % paths["products"], file=out)
        return 1
    drafts = read_drafts(paths["products"])
    owners = list(dict.fromkeys(draft.owner for draft in drafts))
    if not args.dry_run:
        if not environ.get("STORE_URL"):
            print("STORE_URL is required without --dry-run.", file=out)
            return 1
        missing = [owner for owner in owners if not store and not api_key(environ, owner)]
        if missing:
            print("No API key for %s: set %s." % (", ".join(o or "(no owner)" for o in missing), ", ".join(key_name(o) for o in missing)), file=out)
            return 1
        downloader = downloader or ImageDownloader(environ.get("USER_AGENT", DEFAULT_USER_AGENT), float(environ.get("IMPORT_DELAY_SECONDS", args.delay)))
    try:
        created = skipped = 0
        for owner in owners:  # each owner's products are created with that user's own API key
            owned = store or (None if args.dry_run else Store(environ["STORE_URL"], api_key(environ, owner)))
            made, passed = submit([d for d in drafts if d.owner == owner], owned, downloader, paths["state"], args.image_links, args.dry_run,
                                  not args.no_remote_dedupe, out)
            created, skipped = created + made, skipped + passed
    except Blocked as blocked:
        print("STOPPED: " + str(blocked), file=out)
        return 2
    except StoreError as error:
        print("STORE ERROR: " + str(error), file=out)
        return 1
    print("done: %d created, %d skipped" % (created, skipped), file=out)
    return 0


def run(args, environ, out=sys.stdout, scraper=None, store=None, downloader=None):
    """Dispatches the subcommand; `run` chains the steps and stops at the first non-zero code."""
    paths = _paths(args)
    os.makedirs(args.data_dir, exist_ok=True)
    if args.command == "serve":
        serve(paths["marked"], args.port, args.owner, lambda text: print(text, file=out))
        return 0
    steps = {"scrape": lambda: do_scrape(args, environ, paths, out, scraper), "format": lambda: do_format(args, environ, paths, out),
             "submit": lambda: do_submit(args, environ, paths, out, store, downloader)}
    for name in (steps if args.command == "run" else [args.command]):
        code = steps[name]()
        if code:
            return code
    return 0


def _parsers():
    scrape = argparse.ArgumentParser(add_help=False)
    scrape.add_argument("sources", nargs="*", help="search queries or URLs (feed or post); or SOURCE_URLS, comma separated")
    scrape.add_argument("--source", choices=("browser", "public"), default="browser", help="browser: your own logged-in Chrome over CDP; public: logged-out HTTP")
    scrape.add_argument("--pages", help="JSON file of pages: [{\"url\": ..., \"owner\": \"langio\", \"depth\": 5}], one store user per page")
    scrape.add_argument("--owner", default="", help="store user (handle) of the sources given as arguments; their key is STORE_API_KEY_<OWNER>")
    scrape.add_argument("--depth", "--scrolls", dest="scrolls", type=int, default=10, help="browser: screens to scroll per page when the page sets no depth")
    scrape.add_argument("--max-depth", type=int, default=20, help="browser: hard limit of screens per page, whatever the pages file says")
    scrape.add_argument("--max-items", type=int, default=200, help="browser: stop after this many posts")
    scrape.add_argument("--cdp-url", help="browser: Chrome debug address (CDP_URL), http://localhost:9222 by default")
    form = argparse.ArgumentParser(add_help=False)
    form.add_argument("--category", help="default category (DEFAULT_CATEGORY), %s by default" % DEFAULT_CATEGORY)
    form.add_argument("--categories", help="JSON file of category keyword rules, categories.json when it exists")
    sub = argparse.ArgumentParser(add_help=False)
    sub.add_argument("--dry-run", action="store_true", help="print what would be sent, send nothing")
    sub.add_argument("--image-links", action="store_true", help="send the image URLs as photoLinks instead of uploading the images")
    sub.add_argument("--state", help="file of the imported source URLs, <data-dir>/imported.json by default")
    sub.add_argument("--no-remote-dedupe", action="store_true", help="do not read the store to find the posts already imported")
    serving = argparse.ArgumentParser(add_help=False)
    serving.add_argument("--port", type=int, default=8765, help="serve: local port of the extension")
    serving.add_argument("--owner", default="", help="serve: owner of the posts marked without one")
    delay = argparse.ArgumentParser(add_help=False)
    delay.add_argument("--delay", type=float, default=5.0, help="seconds between two requests to Facebook (IMPORT_DELAY_SECONDS)")
    return scrape, form, sub, delay, serving


def main(argv=None, environ=None):
    """Entry point; an argument list without subcommand is the old usage and means `run --source public`."""
    argv = list(sys.argv[1:] if argv is None else argv)
    environ = os.environ if environ is None else environ
    if not argv or not (set(argv) & set(COMMANDS) or argv[0] in ("-h", "--help")):
        argv = ["run", "--source", "public"] + argv
    scrape, form, sub, delay, serving = _parsers()
    parser = argparse.ArgumentParser(prog="fbimport", description="Facebook posts to MAFOAKA products: scrape, format, submit.")
    parser.add_argument("--data-dir", default="data", help="folder of posts.jsonl, products.jsonl, skipped.jsonl, imported.json")
    commands = parser.add_subparsers(dest="command", required=True)
    for name, parents, text in (("scrape", [scrape, delay], "get raw posts into posts.jsonl"), ("format", [form], "posts.jsonl to products.jsonl and skipped.jsonl"),
                                ("submit", [sub, delay], "send products.jsonl to the store"), ("run", [scrape, form, sub, delay], "scrape, format and submit"),
                                ("serve", [serving], "receive the posts marked by the Chrome extension into marked.jsonl")):
        commands.add_parser(name, parents=parents, help=text).add_argument("--data-dir", default=argparse.SUPPRESS, help="folder of the .jsonl files")
    return run(parser.parse_args(argv), environ)
