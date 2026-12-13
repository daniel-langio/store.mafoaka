# Checklist before a page ships

Layout
- [ ] One `h1`, no skipped heading level; one `<main id="main">`; skip link first.
- [ ] 320px wide: no horizontal scroll, header wraps, targets are 44px.
- [ ] Nothing double indented (no `h2` or `.grid` margin inside `.page`).

Semantics and keyboard
- [ ] Tab reaches every control in a logical order and never an invisible one.
- [ ] `:focus-visible` is clearly visible on every control.
- [ ] Overlays open with focus in, close with Escape, return focus.

Color and text
- [ ] Every text pair is 4.5:1, every control boundary 3:1 (see [foundations.md](foundations.md)).
- [ ] No text below 12px; form controls are 16px.
- [ ] Nothing is communicated by color alone.

Forms
- [ ] Visible label, hint below, correct `autocomplete`, error with fix and `role="alert"`, values kept.

Images and media
- [ ] Every `img` has the right `alt` (`""` when a neighbor link names it).

States
- [ ] Loading, disabled, empty, error and success states exist.
- [ ] A destructive action is confirmed.

Performance and motion
- [ ] Images lazy except the first; reduced motion respected.
