# Blog / articles

Each user can publish articles. This is the UI contract; no code before it is reviewed. It reuses the components and tokens of the store; the only new element is the reading page.

## Pages

| Page | Route | Role |
|---|---|---|
| Articles index | `/articles` | List of every published article, newest first, paginated. |
| Article | `/articles/{id}` | The reading page. |
| Write | `/articles/new` and `/articles/{id}/edit` | The editor of the author or of an admin. |
| Author's articles | the **user page**, tab "Articles" (`?tab=articles`) | Beside "Products"; the author, and an admin, also see the drafts and unpublished articles there. |

REST resources are `/v1/articles` and are added to `doc/api.yml` with the feature.

## Article page

- Layout: a single column, `.article` 680px wide, centered.
- Order: category tag, `h1` (light, `--fs-8`), byline (author tile, name linking to the user page, date, reading time), cover image (optional, 16/9, with `alt`), body, author box, "More from the author".
- **Measure:** 45 to 75 characters per line (about 680px at 18px).
- **Body text:** 18px, line height 1.65, `--fg`; paragraph spacing 1em, no indent.
- **Headings in the body:** `h2` at 28px, `h3` at 22px, 2em above and 0.5em below.
- **Quote:** a left rule in `--accent`, italic. **Code:** monospace, 15px, `--surface` background.
- **Images:** full measure width, with a caption in `.muted` 14px and always an `alt`.
- **Links:** underlined, `--brand`, visited state kept.
- Reading time uses 200 words a minute, shown as "5 min read".

## Card (article)

The product card pattern: 4/5 becomes 16/9 cover, then category, title (`h3` link), author and date, 2-line excerpt. A cover-less article shows the swatch with the first letter of the title.

## Editor

- A form like the others: title, category (with the same datalist), cover image (optional), body, then "SAVE DRAFT" (secondary) and "PUBLISH" (primary).
- The body is plain text with Markdown and a live preview. No rich-text widget: it keeps the editor accessible and the output controlled.
- **Editor modes**, a segmented control of three `.btn` with `aria-pressed` (EDIT, LIVE, READING), Ctrl/Cmd+E cycles them, the last one is kept in `localStorage` (default LIVE). EDIT shows the source only; LIVE shows the source and the rendered preview side by side above 700px and stacked below; READING shows the preview only.
- The preview is the `.prose` of the reading page, fetched from `/articles/preview` by htmx as you type (`input changed delay:300ms`, `hx-sync` replace); it follows the source scroll proportionally. The area has a fixed height (32rem) in every mode, so the footer never moves; the preview is a labelled region, not a live region, so a screen reader is not interrupted by each keystroke. A failed request shows the error toast.
- A toolbar (bold, italic, heading, link, list, quote) wraps the selection or prefixes the line. Without JavaScript only the textarea shows and the form submits as before.
- The preview shows the body only: the title, byline and cover are not part of it.
- States: **draft** (visible to the author and to admins), **published**, **unpublished** (soft delete: never hard delete). Status is a text label on the card (DRAFT, UNPUBLISHED) and a banner above the title on the page, never a color alone: "Draft: only you and admins can see this article." ("only its author and admins" for an admin who is not the author). Anyone else gets a 404.
- Limits are shown as hints: title 120 characters, body 50 000, cover 5 MB.
- Autosave of the draft is out of scope for the first version; leaving the page with unsaved changes asks for confirmation.

## Rules

- The author or an admin edits or unpublishes an article.
- Published article pages are public and indexable: `<title>`, `meta description` (the excerpt) and Open Graph image come from the article.
- Comments, likes and tags are out of scope.
