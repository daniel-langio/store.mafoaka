# Facebook importer

Reads the **public** Facebook posts you give it and creates them as MAFOAKA products through the `/v1` API. It is a standalone tool, not part of the Spring app. Python 3.9+, standard library only.

It does not log in, does not use cookies, and does not work around a login wall, a block or a rate limit: it stops and says so. Use it on pages you run.

## Setup

1. Create an API key for the account that will own the products (the house account for MAFOAKA): `POST /v1/api-keys` with `{"name": "facebook importer"}` while signed in, or set `HOUSE_API_KEY` on the server. The value is shown once.
2. Configure with the environment:

| Variable | Meaning |
|---|---|
| `STORE_URL` | `https://store.mafoaka.site` |
| `STORE_API_KEY` | the key, sent as `Authorization: Bearer` |
| `SOURCE_URLS` | post URLs, comma or newline separated (or give them as arguments) |
| `IMPORT_DELAY_SECONDS` | pause between two requests to Facebook, 5 by default |
| `DEFAULT_CATEGORY` | category of the products, `Imported` by default |
| `USER_AGENT` | defaults to `mafoaka-importer/0.1 (+https://store.mafoaka.site)` |

## Use

```
cd tools/facebook-importer
python3 -m fbimport --dry-run https://www.facebook.com/<page>/posts/<id>
python3 -m fbimport https://www.facebook.com/<page>/posts/<id>
```

`--dry-run` prints the JSON it would send and creates nothing. Exit codes: 0 done, 1 store or usage error, 2 Facebook blocked (login wall, 401, 403, 429).

For each post: the text is read from the page (Open Graph tags and JSON-LD), the first price in Ariary is found (`Ar 25 000`, `25000 Ar`, `25k Ar`, `MGA 25.000`), the first line becomes the name, the text becomes the description, the post URL is sent as `sourceUrl` (and used to skip posts already imported), and the images (JPEG or PNG, 5 MB, 6 at most) are downloaded and uploaded to the product. A post without a price of at least 300 Ar is skipped and reported.

De-duplication: the post URL is kept in the description. The tool reads the store's products to find the URLs already imported (`--no-remote-dedupe` to skip) and remembers its own in `imported.json` (`--state`).

## Layout

`fbimport/fetch.py` fetches (delay, login wall detection, 429), `parse.py` and `price.py` parse text with no network, `product.py` builds the product, `store.py` talks to `/v1`, `cli.py` ties them together. Tests read saved HTML from `tests/fixtures`: `python3 -m unittest discover -s tests`.

## What works and what does not

See the last section of this file, kept up to date after each try on a real page.

### Tried on a real public page (2026-12-17)

One request to a public Facebook page (the Facebook page itself) with this tool's user agent answered `200` and about 500 KB of HTML, with Open Graph tags (title, a description made of the follower count, an image). It contained **no post text**: the posts of a page are loaded by JavaScript after the page and are not in the HTML. So:

- a **page URL** gives only its description, not its posts: the tool reports it as skipped (the description has no price, here "no price in Ariary found in the text");
- a **post URL** can only work when Facebook puts the post text in `og:description` and its photo in `og:image`, which is the case for many public posts but not guaranteed. This was not verified on a real post, there was no post URL to try;
- only one image per post comes from the tags, the other photos of a post are in the JavaScript data and are not read;
- Facebook can answer a login wall or a 429 at any time, the tool then stops.

If posts matter more than a best effort, the dependable route is the Graph API with the page's own access token, which needs a Facebook app and is not what this tool does.
