# Patterns

## Page template

```
skip link
header
main#main
  h1            (one per page)
  content
footer
```

The cart drawer sits after `main`. Every page extends this; a login, a form or an order page is a `.page.narrow` with an `h1`, not an `h2`.

## The user page

Route: `/users/{id}` and `/profile` (the signed-in user's own page).

- **Header brand zone:** the store logo is replaced by the user: a square tile with the initial, then the display name as a light wordmark, linking to the user page. Next to it, a search field labelled "Search products by NAME" (type `search`, 44px high, magnifier icon as decoration).
- **Search scope:** this user's products only, by name and category, case-insensitive. `GET /users/{id}?q=...` filters on the server and works without JavaScript. With JavaScript, the page never reloads: each keystroke first hides the cards that do not match (see Search), then htmx (`hx-trigger="input changed delay:300ms"`, `hx-target="#grid"`) swaps in the server result and updates the URL.
- **Result feedback:** "N products" under the name, updated with the result; an empty result says "No product matches 'q'." and offers "Clear search".
- **Body:** `h1` is the name, then the count, the "PUBLISH A PRODUCT" button for the owner, then the grid. The owner also sees FAVORITES.
- **Tabs:** "Products" and "Articles" (`?tab=articles`) sit under the count in `nav.tabs`, the current one with `aria-current="page"`. The header search keeps the same pattern on both and filters the active tab only: its label, placeholder and request follow the tab. The owner sees PUBLISH A PRODUCT or WRITE AN ARTICLE for the active tab, and their drafts in the Articles tab.
- **Switching tabs never reloads the page.** The tabs stay plain links with `aria-current` (not an ARIA tablist, so Tab and Enter work as for any link). With htmx each link carries `hx-get`, `hx-target="#panel"`, `hx-push-url="true"` (URL, back and forward follow), `hx-indicator="#panel"` (dimmed while loading) and `hx-sync="#search:replace"` (a pending search is dropped). The response is the panel (action button, grid or articles grid with its pager, favorites), plus out-of-band the count and the search form, so the form's hidden `tab`, label, placeholder and `hx-get` follow the tab and the count says "N articles" or "N products" in the polite live region.
- **The query is cleared on a switch**: the new tab shows its whole list and an empty field, so the field never disagrees with the grid; a pending instant filter dies with the replaced form. Focus stays on the activated tab link, only its `aria-current` moves (`site.js`, after the panel swap). A failed request shows the request failure toast. A history restore request gets the full page, and without JavaScript the links are plain GETs of `?tab=`.
- **Back to the store:** `ALL` in the navigation.

## Product editor

`/products/{id}/edit`, for the seller and the admin (anyone else gets the 403 page), reached from EDIT in the card menu and on the product page. One narrow column: the photos first (a grid of frames labelled COVER, LINK or UPLOAD, each with MAKE COVER and REMOVE, the removal confirmed), then the form with the fields of the sell form, "Add photos" (uploads) and "Add image links" (one https link per line), 6 photos in all, and SAVE CHANGES. The links are checked before anything changes; an error keeps the values and answers 400.

## Product source

A product may keep the URL it comes from (`sourceUrl`). The product page then shows a plain "Source" link in its facts list, with `rel="nofollow noopener noreferrer"`, opening in a new tab (`target="_blank"`, announced to screen readers as "opens in a new tab") since it leaves the store; nothing is shown when there is none. The sell form has an optional "Source" field (`type="url"`, hint below).

## Unlisting

Unlisting is the default way to take a product down: it disappears from the home page, the searches, the favorites, the carts and the product page of everyone but its seller and the admins, who keep it with the label "UNLISTED" and a RELIST button. Nothing is lost. DELETE is final and sits in the card menu, one click further (see [components.md](components.md)). Several products can be unlisted, relisted or deleted at once in select mode.

## Search

- Label visible or `aria-label`; `type="search"`; `enterkeyhint="search"`.
- Submitting empty shows everything.
- The query is kept in the field and the URL after the result.
- **Instant feedback:** on every keystroke the cards already in `#grid` are filtered on the client. Each card carries a lowercase `data-search` (name and category); a non-match gets the `hidden` attribute, the "N products" count and the "No product matches" text update at once. The debounced htmx request then replaces the grid with the authoritative server result.
- **No page load:** the form carries `hx-get`, `hx-trigger="submit"`, `hx-target="#grid"`, `hx-push-url="true"`, `hx-sync="this:replace"` (a stale request is dropped) and `hx-indicator="#grid"` (dimmed while loading), so Enter never reloads. "Clear search" is an htmx link and empties the field. Back and forward restore the page through htmx history. Without JavaScript the form is a plain `GET`.
- The count is a polite live region (`role="status"`, `aria-live="polite"`).

## Login

- The LOG IN and SIGN UP links of the header add `?next=` with the current path and query. A route that needs a signed-in user sends the visitor to `/login?next=...` (for an htmx request, `HX-Redirect` built from the `HX-Current-URL` header).
- The login form posts `next` as a hidden field; the links between log in and sign up, a wrong password and the registration keep it.
- After the login the visitor lands on `next` only when it is a same-origin relative path: one leading `/`, no `//`, no backslash, no scheme, no control character, and not `/login`, `/register` or `/logout`. Otherwise they land on the request that was bounced, then on `/`.

## Forms and validation

- Validate on the server, show the error above the form, keep the values.
- Say the limit before the error: the hint under the field states it.
- One primary button, at the bottom, full width in a narrow form.
- A long form (publish and edit a product) carries `data-draft="KEY"`: its text fields, choices and image links are kept in `localStorage` while typing, restored after a reload into the fields still at their initial value, and dropped on submit. Files cannot be kept, so a reload asks for them again.

## Destructive actions

Delete asks "Delete NAME? This cannot be undone." with a native `confirm` or a dialog, and names the object. After deleting, the visitor lands on a page that shows the result.

## Status feedback

- Server calls show the `.htmx-request` state.
- Adding to the cart updates the count at once (optimistic) and opens the drawer.
- Payment pending, paid and failed are three distinct, textual states on the order page.

## Navigation state

The header marks the current section with `aria-current="page"`; filtering by category updates the marker with the grid.

## Readable URLs

A user page is `/u/{handle}` and a product page is `/u/{handle}/{slug}` (for example `/u/mafoaka/voiture-telecommandee-rechargeable`).

- The handle is made from the display name at signup: lowercase, accents turned into plain letters, anything else into dashes, 3 to 30 characters; a handle that is taken or is a path of the site (`admin`, `login`, `products`, `v1`...) gets `-2`, `-3`.
- The slug is made from the product name the same way (up to 80 characters, `product` when nothing is left), unique among the products of its seller.
- Both are set once: renaming a user or a product keeps its URL, so a shared link never breaks.
- The old `/users/{id}` and `/products/{id}` pages answer 301 to the readable URL, keeping the query. Download links, image URLs, the actions under `/products/...` and the `/v1` API keep their ids.
- The product and user pages declare their readable URL as `<link rel="canonical">`.

## Filters

A product list is filtered by a list of criteria, each `attribute:value` and excluded with a leading `-`, carried in the URL as repeated `f` parameters (`/?f=category:Toys&f=-seller:zed`) so a filtered list can be shared.

- The attributes are category, seller (handle), digital (true or false) and color. The included values of one attribute are alternatives (Toys or Home); all the rest must match.
- The filters sit in a bordered section with the legend FILTERS, like the groups of the site editor. Active criteria show as chips: the label ("category: Toys", "not seller: zed", dashed when excluded), INCLUDE or EXCLUDE to invert it, and ✕ (labelled "Remove the filter …") to drop it; CLEAR ALL drops them all. Adding a criterion is hidden behind the + button of the box, which opens a dialog (the picker pattern) with ATTRIBUTE, IS or IS NOT, VALUE; it needs JavaScript.
- The "Filter" form adds one criterion: attribute, "is" or "is not", value.
- The header categories set one category criterion and keep their `aria-current`.
- With htmx every change swaps the chips and the grid in `#grid` and the server pushes the shareable `/?f=…` URL; without JavaScript the same links and form are plain GETs of `/`.
- An unknown attribute or a malformed criterion is a 400 page with its cause.
