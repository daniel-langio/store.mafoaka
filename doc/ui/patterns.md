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
- **Back to the store:** `ALL` in the navigation.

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

## Destructive actions

Delete asks "Delete NAME? This cannot be undone." with a native `confirm` or a dialog, and names the object. After deleting, the visitor lands on a page that shows the result.

## Status feedback

- Server calls show the `.htmx-request` state.
- Adding to the cart updates the count at once (optimistic) and opens the drawer.
- Payment pending, paid and failed are three distinct, textual states on the order page.

## Navigation state

The header marks the current section with `aria-current="page"`; filtering by category updates the marker with the grid.
