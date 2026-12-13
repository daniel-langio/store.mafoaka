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
- **Search scope:** this user's products only, by name and category, case-insensitive. `GET /users/{id}?q=...` filters on the server and works without JavaScript. With JavaScript, the field filters the grid through htmx (`hx-trigger="input changed delay:300ms"`, `hx-target="#grid"`) and updates the URL.
- **Result feedback:** "N products" under the name, updated with the result; an empty result says "No product matches 'q'." and offers "Clear search".
- **Body:** `h1` is the name, then the count, the "PUBLISH A PRODUCT" button for the owner, then the grid. The owner also sees FAVORITES.
- **Back to the store:** `ALL` in the navigation.

## Search

- Label visible or `aria-label`; `type="search"`; `enterkeyhint="search"`.
- Submitting empty shows everything.
- The query is kept in the field and the URL after the result.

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
