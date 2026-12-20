# Facebook importer

Turns Facebook posts into MAFOAKA products through the store's `/v1` API. Standalone Python tool (3.9+), not part of the Spring app. Three layers, each a subpackage, connected by JSONL files so each can run alone:

```
scrape  ->  data/posts.jsonl  ->  format  ->  data/products.jsonl  ->  submit  ->  store /v1
                                          \->  data/skipped.jsonl
```

![layers](docs/layers.svg) (source: `docs/layers.d2`, rebuild with `d2 docs/layers.d2 docs/layers.svg`)

## Install

```
cd tools/facebook-importer
python3 -m venv .venv && . .venv/bin/activate     # optional
pip install -r requirements-scrape.txt            # only for the browser scraper (Playwright)
```

`format`, `submit` and the `public` scraper use the standard library only. The browser scraper attaches to your own Chrome, so no Playwright browser download is needed.

## Browser scraper: start your Chrome first

The scraper holds no credentials. It attaches (Chrome DevTools Protocol) to a Chrome you started and logged in yourself:

```
google-chrome-stable --remote-debugging-port=9222 --user-data-dir=$HOME/.chrome-fb
```

Chrome refuses the debug port on its default profile: log in to Facebook once in this profile, it persists. The scraper opens one new tab and closes only that tab; your browser stays open.

## Quick start

```
# 1. scrape (browser): a search query, a group/page/marketplace feed URL, or post URLs
python3 -m fbimport scrape "chaise bois" --scrolls 10 --max-items 200
python3 -m fbimport scrape https://www.facebook.com/groups/123456789/ https://www.facebook.com/<page>/posts/<id>
# 1b. scrape (public, logged out, post URLs only)
python3 -m fbimport scrape --source public https://www.facebook.com/<page>/posts/<id>

# 2. format: posts.jsonl -> products.jsonl + skipped.jsonl
python3 -m fbimport format --category Home --categories categories.json

# 3. submit: products.jsonl -> the store
export STORE_URL=https://store.mafoaka.site STORE_API_KEY=...
python3 -m fbimport submit --dry-run
python3 -m fbimport submit
python3 -m fbimport submit --image-links       # send photo URLs instead of uploading the images

# all three in sequence, flags forwarded
python3 -m fbimport run "chaise bois" --dry-run
```

The old usage still works: `python3 -m fbimport --dry-run <post url>` is `run --source public --dry-run <post url>`.

`--data-dir` (default `data/`, gitignored) holds `posts.jsonl`, `products.jsonl`, `skipped.jsonl` and `imported.json`. `scrape` rewrites `posts.jsonl` and `format` rewrites the two other files on each run. Create the API key for the account that owns the products with `POST /v1/api-keys` while signed in, or set `HOUSE_API_KEY` on the server.

## Pages of several users

Products belong to a store user, so the scraper takes a list of pages, each with its owner and a depth (screens scrolled, `--max-depth`, 20 by default, caps it):

```json
[{"url": "https://www.facebook.com/somepage", "owner": "langio", "depth": 5},
 {"url": "https://www.facebook.com/groups/123", "owner": "zed"}]
```

```
python3 -m fbimport run --pages pages.json --dry-run
```

A page without `depth` uses `--depth` (10). Sources given as arguments take `--owner`. `submit` creates each owner's products with that user's key from `STORE_API_KEY_<OWNER>` (`langio` gives `STORE_API_KEY_LANGIO`); drafts without owner use `STORE_API_KEY`. A missing key stops the submit before anything is sent: a product is never created under another user.

## Chrome extension: mark a post

`extension/` adds a MARK button on every post of facebook.com. It reads the post from the page you are already looking at (no extra request to Facebook) and sends its permalink, text and images to a server on your machine.

1. `python3 -m fbimport serve --owner langio` listens on `127.0.0.1:8765` and appends to `data/marked.jsonl`.
2. In `chrome://extensions` turn on Developer mode, Load unpacked, pick `extension/`. The popup sets the store user (handle) of the marked posts and the port.
3. Browse Facebook, click MARK (it becomes MARKED, or shows why not: NO LINK, or the server's error).
4. `python3 -m fbimport run` adds the marked posts to `posts.jsonl` (after the pages it scrapes, if any) and formats and submits them; with no page at all, only the marked posts are processed.

The server accepts `POST /mark` only with the `X-Fbimport: 1` header, which a web page cannot send cross-origin, and only `facebook.com` post URLs. Facebook may change its markup: the button looks for `div[role=article]` and the real link by hover, like the browser scraper.

## Configuration

| Variable | Flag | Meaning |
|---|---|---|
| `STORE_URL` | | store base URL, required to submit without `--dry-run` |
| `STORE_API_KEY` | | key sent as `Authorization: Bearer`, for drafts without owner |
| `STORE_API_KEY_<OWNER>` | `--owner` | key of that store user (handle in capitals, other characters as `_`) |
| `SOURCE_URLS` | positional arguments | queries or URLs, comma or newline separated |
| `CDP_URL` | `--cdp-url` | Chrome debug address, `http://localhost:9222` |
| `IMPORT_DELAY_SECONDS` | `--delay` | pause between two HTTP requests to Facebook (public fetch, image download), 5 |
| `DEFAULT_CATEGORY` | `--category` | category when no rule matches, `Imported` |
| `USER_AGENT` | | `mafoaka-importer/0.1 (+https://store.mafoaka.site)` |
| | `--depth` (`--scrolls`) | browser: screens per page without own depth, 10 |
| | `--max-depth` | browser: limit of screens per page, 20 |
| | `--pages` | JSON file of pages with owner and depth |
| | `--port` | serve: local port, 8765 |
| | `--max-items` | browser: stop after this many posts, 200 |
| | `--categories` | JSON rules file, `categories.json` when it exists |
| | `--image-links` | photos as `photoLinks` instead of uploads |
| | `--state` | imported URLs file, `<data-dir>/imported.json` |
| | `--no-remote-dedupe` | do not read the store's products to find known `sourceUrl`s |

## Exit codes

| Code | Meaning |
|---|---|
| 0 | done |
| 1 | store error, missing input file, missing source or store settings, bad rules file |
| 2 | blocked by Facebook: login wall, checkpoint, "temporarily blocked" or rate-limit page, 401, 403, 429, or an unexpected empty feed |

`run` stops at the first step that fails and returns its code.

## The three layers

### 1. scrape (`fbimport/scrape/`)

Gets raw posts. Every scraper has `scrape(sources)` yielding `RawPost`:

```python
@dataclass(frozen=True)
class RawPost:
    url: str            # permalink, "" when it could not be read
    text: str           # raw, untouched: header lines, "See more", UI noise all kept
    image_urls: tuple
    source: str         # "browser" | "public"
    scraped_at: str     # ISO 8601 UTC
    owner: str          # store user handle, "" for the STORE_API_KEY user
```

One line of `posts.jsonl`:

```json
{"url": "https://www.facebook.com/groups/111/posts/1001/", "text": "Vente Antananarivo Boutique\nRakoto Jean\nil y a 3 heures\nLundi 23 novembre 2026 à 09:14\nChaise en chêne massif 🪑\n#meuble #chaise\nPrix : 45 000 Ar\n0341234567", "image_urls": ["https://scontent.example.net/v/a.jpg?oe=1"], "source": "browser", "scraped_at": "2026-11-23T10:00:00Z"}
```

- `browser.py` (pattern of mitady-trano): Playwright attached over CDP to your own logged-in Chrome. Sources: a search query (opens `facebook.com/search/posts/?q=...`), a feed URL, or post URLs. It scrolls N times with the 2.5 s pauses, clicks "See more / Voir plus" in the page, reads the item text and `img[src*='scontent']`, and reads the real permalink by hovering the timestamp link. Pure helpers (`permalink`, `is_truncated`, `block_reason`, `source_url`, `is_single_post`) are separate functions. Playwright is imported only when scraping.
- `public.py`: logged-out HTTP GET (`fetch.py`) and Open Graph, JSON-LD and oEmbed parsing (`parse.py`). Post URLs only.

Politeness is built in and not configurable below its floor: fixed pauses (5 s first load, 0.4 s after a click, 0.6 s hover, 2.5 s per scroll), a `--max-items` cap, and a stop with exit code 2 on a login wall, a checkpoint, a block or rate-limit page, or an empty feed. There is no stealth, no fingerprint change and no bypass. The auto-comment feature of mitady-trano is not ported.

### 2. format (`fbimport/format/`)

Pure functions, standard library only, no network. Reads `RawPost`, writes `ProductDraft` lines to `products.jsonl` (the shape of the store's `createProduct`) and `Skipped(url, reason)` lines to `skipped.jsonl`:

```json
{"sourceUrl": "https://www.facebook.com/groups/111/posts/1001/", "name": "Chaise en chêne massif 🪑", "category": "Furniture", "price": 45000, "description": "Chaise en chêne massif 🪑\n#meuble #chaise\nPrix : 45 000 Ar\n0341234567", "imageUrls": ["https://scontent.example.net/v/a.jpg?oe=1"]}
{"url": "https://www.facebook.com/groups/111/posts/1003/", "reason": "seeking post (someone looks for something)"}
```

| Step | Rule | Module |
|---|---|---|
| Cleaning | drops zero-width characters, one-character lines, "Facebook" watermark lines, UI lines (Rejoindre, reaction counts, "X et Y en sont membres", "Commenter en tant que", "Voir moins"), the "See more" cut, and the header (group, author, timestamps). Phone and hashtag lines are kept | `clean.py` |
| Skip seeking posts | body mentions `mitady`, `je cherche`, `nous cherchons`, `looking for`, `wanted` | `draft.py` |
| Price | first price in Ariary (`Ar 25 000`, `25000 Ar`, `25k Ar`, `25 mille Ar`, `MGA 25.000`) from 300 to 100 000 000; smaller numbers are ignored as noise. With several prices the first is kept and the full text stays in the description | `price.py` |
| Name | first line with letters that is not emoji-only, hashtag-only, phone-only, price-only or a "Prix" line; at most 120 characters, ellipsis when cut | `draft.py` |
| Description | the cleaned text, at most 2000 characters | `draft.py` |
| Images | https only, at most 6, de-duplicated | `draft.py` |
| Category | `categories.json` rules, else the default | `rules.py` |
| Source URL | must be an absolute http(s) URL of at most 2048 characters (the store limit), else skipped | `draft.py` |

Category rules file: a JSON object, category to keywords. Matching is case-insensitive on whole words; the first category in file order that matches wins; a category is 1 to 40 characters. See `categories.example.json`:

```json
{"Furniture": ["chaise", "table", "armoire"], "Fashion": ["robe", "sac", "chemise"]}
```

### 3. submit (`fbimport/submit/`)

Reads `products.jsonl`. For each draft: skip it when its `sourceUrl` is in `imported.json` or already in the store (`GET /v1/products` pages, field `sourceUrl`), then `POST /v1/products` (JSON, bearer key). Photos:

- default: each image is downloaded (plain GET, no cookies, https, JPEG or PNG up to 5 MB, delay between requests) and uploaded with `POST /v1/products/{id}/images`. An expired or invalid image is reported and skipped.
- `--image-links`: the URLs go in `photoLinks` of the create body; nothing is downloaded and the store shows them from Facebook's CDN. They expire.

`--dry-run` prints the request that would be sent and sends nothing (no store settings needed). A product is remembered in `imported.json` as soon as it is created.

## Extending

- New scraper: add `fbimport/scrape/<name>.py` with a class having `name` and `scrape(sources)` that yields `RawPost` (keep `text` raw), add the name to `SOURCES` in `scrape/model.py` and to `--source` and `_scraper` in `cli.py`.
- New category rule: add a category and its keywords to `categories.json`. For a new kind of rule (not keywords), change `CategoryRules.category` in `format/rules.py`.
- New skip rule or cleaning step: `format/draft.py` or `format/clean.py`, with a test in `tests/test_format`.

## Tests

```
python3 -m unittest discover -s tests
```

`tests/test_scrape` (pure helpers, public parser, no browser), `tests/test_format`, `tests/test_submit` (a fake store over local HTTP), `tests/test_cli.py`. Fixtures are in `tests/fixtures` (invented names and numbers).

## Limits and risks

- Scraping Facebook breaks its terms of service. Use it on content you have the right to reuse and at your own risk. The dependable route is the Graph API with the page's own token, which this tool does not use.
- The browser scraper acts through your own logged-in account. Keep its rate human-like (few scrolls, small caps, long breaks between runs): Facebook can restrict the account, and the tool stops but cannot prevent that.
- Facebook changes its page structure without notice: selectors (`div[role=feed] > div`, the timestamp link) can stop working. The tool then reports an empty feed and stops. It has not been run against live Facebook in this repository's tests.
- Post text from public pages (`public` source) can be truncated, and a public page often carries no post text at all (the posts load by JavaScript): such pages are reported and skipped. Only one image per post comes from the tags.
- Image links (`--image-links` or `imageUrls` kept in `products.jsonl`) carry an `oe=` expiry and die after some weeks. Uploading is the durable option.
- A post without a permalink (the timestamp hover failed) is skipped: the store needs a `sourceUrl` for de-duplication.
- The seeking filter is keyword based; a seller post that says "mitady" is skipped and appears in `skipped.jsonl` with its reason.
