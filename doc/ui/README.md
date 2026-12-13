# MAFOAKA UI/UX

This is the reference for every page and component of the store, current and future (the blog included). It professionalizes the existing interface and does not restyle it.

## Frozen identity

Not up for change without a new decision record:

- Palette: ink, sand, blush, sage, sky, navy, red (`--c-*` in `static/site.css`).
- Helvetica Neue, light headings, uppercase labels with wide letter-spacing.
- Square shapes: no rounded corners except round icon buttons, no shadows, thin 1px borders.
- Generous white space, product images first.

Allowed: contrast, sizes, spacing, states, semantics, accessibility, responsive behavior, and the details that make a page usable.

## References

| Reference | What the store takes from it |
|---|---|
| Nielsen, *10 Usability Heuristics* (NN/g) | Visible system status, error prevention, recognition over recall, consistency. See [heuristics](#heuristics-applied). |
| Krug, *Don't Make Me Think* | One obvious action per screen, self-evident labels, no question marks in the visitor's head. |
| Wathan & Schoger, *Refactoring UI* | Hierarchy through size, weight and color before borders, a fixed spacing and type scale, de-emphasize secondary content. |
| Yablonski, *Laws of UX* | Fitts (large targets), Hick (few choices), Jakob (familiar patterns), Postel (accept messy input, answer clearly). |
| W3C, *WCAG 2.2 AA* | Contrast 4.5:1 text and 3:1 UI, 24px minimum target, visible focus, labels, keyboard operation. |
| Pickering, *Inclusive Components* | Accessible drawer, dialog, toggle and card patterns. |
| Baymard Institute, form and checkout research | Visible labels, `autocomplete`, inline errors that say how to fix, no field the buyer does not need. |
| Butterick, *Practical Typography* and Bringhurst, *The Elements of Typographic Style* | Line length of 45 to 75 characters, line height 1.4 to 1.7, for the articles in [blog.md](blog.md). |
| Apple HIG and Material 3 | 44px (Apple) and 48px (Material) touch targets, safe areas, reduced motion. |

## Files

- [foundations.md](foundations.md): tokens, type, color roles and contrast, layout, motion, focus.
- [components.md](components.md): header, buttons, forms, cards, drawer, dialog, messages, empty states.
- [patterns.md](patterns.md): page templates, the user page, forms, search, destructive actions, status feedback.
- [blog.md](blog.md): the article feature, UI first.
- [checklist.md](checklist.md): what to verify before a page ships.

`/styleguide.html` shows the components live. A new value goes in `site.css` as a token first, then in the guide.

## Heuristics applied

1. **Visible status:** a loading and a disabled state on every action that calls the server; the cart count announces its change.
2. **Real-world language:** "Ariary", "Add to cart", never internal names.
3. **User control:** every overlay closes with Escape, a close button and a click outside; every flow has a way back.
4. **Consistency:** one component per job (see [components.md](components.md)); a page never invents a variant.
5. **Error prevention:** a destructive action asks for confirmation; a form states its limits before submission.
6. **Recognition:** the current section is marked in the navigation; a field keeps its label after typing.
7. **Flexibility:** keyboard operable, works from 320px up, works without JavaScript for plain navigation and forms.
8. **Minimalism:** one primary button per view, the rest secondary.
9. **Error recovery:** a message says what happened and how to fix it, next to the field.
10. **Help:** hints below the field, not inside its label.
