# Components

One component per job. A page picks from this list and does not create a variant; a missing one is added here and to `/styleguide.html` first.

## Header

- Landmarks: `<header>` with a `<nav aria-label="Main">`, a skip link "Skip to content" before it, and one `<main id="main">` per page.
- Three zones: navigation (left), brand (center), account and cart (right).
- Current section: `aria-current="page"` and an underline on the active link.
- Below 700px the three zones stack: brand first, then navigation, then account and cart, each wrapping on its own line. Targets stay 44px.
- On a **user page** the brand zone shows the user instead of the store logo, with a search that filters that user's products only (see [patterns.md](patterns.md)). The navigation keeps `ALL` to return to the store.

## Buttons

| Variant | Class | Use |
|---|---|---|
| Primary | `.btn.solid` | The single main action of a view. |
| Secondary | `.btn` | Other actions. |
| Destructive | `.btn.danger` | Delete. Always confirmed. |
| Text | `.link` | Inline actions in dense areas (remove from cart, log out). |

States: hover, `:focus-visible`, `:active`, `:disabled`, and `.htmx-request` (dimmed, no pointer events) so a second click does not submit twice. A button states its action ("ADD TO CART", "PUBLISH"), never "SUBMIT" or "OK".

## Form

- Every control has a visible `<label>`. A placeholder is never the label.
- The label holds the name only. Limits and formats go in `<small class="hint">` under the control, linked with `aria-describedby`.
- `autocomplete`: `email`, `name`, `current-password` (log in), `new-password` (sign up).
- Required fields use `required`; a form states once that every field is required, or marks the optional ones with "(optional)".
- An error appears above the form in `.err` with `role="alert"` and names the field and the fix ("Price must be between 300 and 100 000 000 Ar."). The submitted values stay in the fields.
- File inputs show the accepted types and the maximum size in the hint.
- One column, labels above fields.

## Card (product)

- The image and the name link to the product; only the name is in the tab order, the image link has `tabindex="-1"` and `aria-hidden="true"`, and its `img` has `alt=""`.
- All cards of a row have the same size: the image keeps its 4:5 ratio whatever the photo, the name is cut at two lines (it always takes two lines of height), and the actions sit at the bottom of the card.
- The price is on its own line under the name, in Ariary with a space as thousands separator.
- "DIGITAL" tag top left; favorite button top right, `aria-pressed` reflects its state, 44px.
- One "ADD TO CART" per card (not on an unlisted product). The owner and the admin see UNLIST (RELIST on an unlisted product, which also carries the text label "UNLISTED"; RESTORE on an archived one, labelled "ARCHIVED, deleted on <date>") and a MORE menu with EDIT, ARCHIVE and DELETE; DELETE is one click further, inside it. An archived product is hidden like an unlisted one and deleted once its archive time (30 days by default) is over.

## Pager

- A `<nav class="pager" aria-label="Pagination">` below a paginated grid, shown only when there is more than one page: PREVIOUS, "Page N of M", NEXT.
- PREVIOUS and NEXT are links (`rel="prev"`, `rel="next"`, `.btn.inline`, 44px), absent on the first and the last page. The current page is the text "Page N of M" with `aria-current="page"`.
- Without JavaScript the links are plain `GET`s of `?page=N` (and `pageSize`), keeping the search `q`. With htmx the same links carry `hx-get`, `hx-target="#grid"` and `hx-push-url="true"` and swap the grid, its count and its pager in place.
- A new search goes back to page 1. A page below 1 or above the last, and a page size outside 1 to 500, are clamped, never an error. The result count is the total of the result, not of the page.

## Product photo

- A photo is an upload or an image link. A link is shown as is with a plain `<img>`: `loading="lazy"`, `referrerpolicy="no-referrer"`, and `onerror="this.hidden=true"` so that a dead link reveals the product's color swatch behind it (the frame always has the product color as its background) and never breaks the card or the page.
- `alt` follows the image rules: `""` on a card (the name link names it), the product name on the product page.
- Links expire: a Facebook CDN link carries an `oe=` expiry and dies after some weeks. An upload is the durable option; the forms say so in the hint.

## Menu

- A native `<details class="menu">` with a `<summary class="btn">` (44px) and the actions in `.menu-list`. No script is needed to open it; Escape closes it and returns the focus to the summary, and a menu on a toolbar closes after its action.
- The destructive action is a `.btn.danger` inside the menu and keeps its confirmation ("Delete NAME? This cannot be undone."). A summary that repeats on every card names its card for assistive technology (`sr-only`).

## Media tiles

The sell form's media section shows its images and its video as a grid of same-size boxes (4/5, the `.photos` grid) and an ADD tile of the same box at the end of the grid.

- ADD opens a native `<dialog class="picker">` that asks in steps: the kind (Image, Video; a new kind is one entry of `KINDS` in `site.js`), then Upload or Link, then the link itself in a labelled `type="url"` field. Each step has BACK, and CANCEL closes; Escape closes too and the focus returns to ADD.
- Upload opens the browser's file picker: several images at once (JPEG or PNG, 5 MB each, 6 in all) or one video (MP4 or WebM, 25 MB). A link is an https image link, a YouTube address or an https link to an MP4 or WebM file.
- Each added item is a preview in the same box, with a 44px round ✕ button named "Remove NAME". The first image carries COVER, the video carries VIDEO (a YouTube link shows its thumbnail, a file shows its first frame). A link that cannot load shows "Preview unavailable".
- One video per product: a new one replaces the current one. The heading counts "N of 6 images, 1 video". Messages for a refused file or link sit below the grid with `role="alert"`.
- The grid is built in JavaScript on top of the form's own file inputs and link fields, which stay in the form (hidden) and carry the values. Without JavaScript the plain fields show.

## Video player

A product page and the editor play the video in a 16/9 box (`fragments :: video`). An uploaded or linked file uses the browser's `<video controls>`; a YouTube video uses an iframe on `youtube-nocookie.com` with `rel=0` (only videos of the same channel), `modestbranding`, `iv_load_policy=3` and `enablejsapi=1`. When the video ends, `site.js` reloads the iframe so that YouTube's end screen with its suggestions never stays.

## Select mode

- On the Products tab, the owner and the admin get a SELECT toggle (`aria-pressed`, JavaScript only) next to PUBLISH A PRODUCT. In select mode each card shows a checkbox with a visible "Select" label (the product name is added for screen readers) and a toolbar appears: a polite "N selected" count, SELECT ALL (every product of the current filtered result, which is not paged) and an ACTIONS menu with UNLIST, RELIST, ARCHIVE, RESTORE and DELETE, disabled until something is checked.
- The actions apply to the checked products only. DELETE asks "Delete N products? This cannot be undone." first. The page answers with the refreshed grid and count; failures are listed in an `.err` alert.
- The mode survives the htmx swaps of the grid (search, actions): checkboxes stay and the checked products that are still shown stay checked. A tab switch leaves the mode. A product hidden by the instant filter is unchecked.

## Cart drawer

- `role="dialog"`, `aria-modal="true"`, `aria-label="Cart"`; closed it is `inert` and `visibility:hidden`, so Tab never reaches it.
- Opens from the cart button; focus moves into it, Escape and the close button close it and return focus to the button.
- The cart count is `aria-live="polite"`.
- Checkout fields have labels (visually hidden is allowed here) and `autocomplete`; the error is `role="alert"`.

## Dialog and lightbox

The lightbox follows the drawer rules: `role="dialog"`, focus in on open, trapped, Escape closes, focus returns. The enlarge control is a `<button>` around the image, not a click on the image.

## Messages

| Type | Class | Role |
|---|---|---|
| Error | `.err` | `role="alert"` |
| Success | `.ok` | `role="status"` |
| Hint, count | `.muted` | none |

A message is never conveyed by color alone: it has text.

### Request failure

When an htmx request fails (401, 403, 5xx, or no answer) the target is never left empty or unchanged without a word: a `.toast` at the bottom of the page holds a `<p class="err" role="alert">` and a DISMISS button (44px). 401 says "Your session expired. Reload the page."; 403 says "You cannot do that, or your session expired. Reload the page."; anything else says "Something went wrong. Try again." A redirect to the login (`HX-Redirect`) is not an error.

## Empty state

A sentence that says what is missing and the action that fixes it ("Nothing published yet. PUBLISH A PRODUCT"), in `.muted`, not a bare line.

## Error pages

404, 403 and 500 use the site layout, a title, one sentence and a link back to the store.

## Picker

A choice among a list that grows (products, users, shops) is never a `<select>`: the field shows the current choice and a CHOOSE… button that opens a native `<dialog class="picker">`.

- The dialog has a title, a search field (labelled, `type="search"`) and the results below it, fetched by htmx as you type (`delay:300ms`, `hx-sync` replace) and on the first focus; at most 20 results, with "Showing the first 20: refine the search to find others." when there may be more.
- Each result is a button; choosing fills the hidden input of the form and the visible name, and closes the dialog. "NO PRODUCT" clears the choice and CANCEL closes without change; Escape closes too, and the focus goes back to CHOOSE….
- The admin hero product uses it (`/admin/products?q=` answers the listed products matching the name or the category).
