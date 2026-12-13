# Foundations

Tokens live in `static/site.css`; this page says how to use them.

## Color roles

Components use the semantic tokens (tier 2), never a palette color.

| Role | Token | Use |
|---|---|---|
| Text | `--fg` | Everything by default. |
| Secondary text | `--fg-muted` | Hints, counts, captions. White background only. |
| Brand | `--brand` (navy) | Announcement bar, success text, key links. |
| Accent | `--accent` (sage) | Hero background, decorative rules. Never text, never a control boundary. |
| Surface | `--surface`, `--surface-alt` | Section backgrounds, the drawer. |
| Inverse | `--surface-inverse` | Footer, tags. |
| Danger | `--danger` | Errors, destructive actions. |

### Contrast (WCAG 2.2 AA: 4.5:1 text, 3:1 UI)

| Pair | Ratio | Verdict |
|---|---|---|
| ink on white | 14.7 | body text |
| `--fg-muted` `#6b6b6b` on white | 5.3 | secondary text on white only |
| old muted `#777` on white | 4.48 | failed, replaced |
| `#6b6b6b` on sand or blush | 3.6 to 3.8 | forbidden: use ink on a colored surface |
| navy on white | 9.2 | |
| red on white | 6.7 | |
| ink on sage | 7.2 | hero text |
| white on navy | 9.2 | announcement bar |
| sand on ink | 10.5 | footer |
| sage on white | 2.1 | decorative only |

A new color pair is checked before it ships.

## Type

| Step | Size | Use |
|---|---|---|
| `--fs-display` | 36 to 80px, light | hero title |
| `--fs-8` | 40px, light | page title (h1) |
| `--fs-7` | 34px | product title |
| `--fs-6` | 22px | price |
| `--fs-5` | 14px | body, 1.5 line height |
| `--fs-3` | 12px, uppercase, `--track-2` | navigation, labels, section titles |

- Nothing below 12px: the 10 and 11px steps are for decoration only, never for text a visitor must read.
- Form controls are 16px, or iOS Safari zooms the page on focus.
- Headings: one `h1` per page, then `h2` for sections, no level skipped. Visual size and heading level are independent.
- Long text uses the article measure of [blog.md](blog.md), not the page width.

## Spacing and layout

- Spacing from `--space-1` to `--space-10`; page gutter is `--gutter` (32px).
- Inside `.page` the gutter is already applied once: a `h2` or `.grid` in `.page` adds no extra indent.
- Page widths: `.page` 1200, `.wide` 640, `.narrow` 460, article 680.
- Breakpoint 700px: the grid stays `auto-fill`, the header wraps (see [components.md](components.md)), two-column layouts become one.
- Works from 320px with no horizontal scroll.

## Targets and focus

- Interactive targets are 44px high, 24px at the very least with 8px around it.
- Every interactive element shows `:focus-visible`: a 2px ink outline, 2px offset, on a white or inverse background. Never `outline:none` without a replacement.
- Hover is never the only way to reveal something.

## Motion

- Transitions are 0.25s or shorter and only for state changes (drawer, hover).
- `prefers-reduced-motion: reduce` turns them off.

## Images

- Every `img` has an `alt`: the product name, or `""` when a link next to it already names it.
- Product cards keep the 4/5 ratio and `loading="lazy"`; the first image of a page loads eagerly.
- A product without a photo shows its color swatch with the letter `M`, hidden from assistive technology.
