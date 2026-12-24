# BigBank Design System — Private Banking Ledger

> **Editorial Precision**: calm, high-contrast banking workspace inspired by printed private-banking ledgers. No purple/neon gradients, no decorative glassmorphism, and no nested cards-inside-cards.

## 1. Visual Principles

- **Restraint over decoration**: Flat hairline surfaces (`1px` subtle borders) carry hierarchy instead of heavy drop shadows.
- **No nested cards**: Keep one primary surface level per region. Separate groups inside a surface with hairlines, spacing, or `--bb-elevated` tinting.
- **Numeric clarity**: Every currency value, percentage, account number, and timestamp aligns vertically with `font-variant-numeric: tabular-nums lining-nums`.
- **Single focal accent**: Emerald bank green (`--bb-accent`) drives primary actions, active states, and focus rings. Brass (`--bb-accent-brass`) is reserved strictly for premium/status cues.

## 2. Semantic Color Tokens

Defined in `src/styles/tokens.css` under `:root, [data-theme="light"]` and `[data-theme="dark"]`:

| Role | Light | Dark | Usage |
| --- | --- | --- | --- |
| `--bb-bg` | `#F6F7F5` | `#0F1412` | App canvas |
| `--bb-surface` | `#FFFFFF` | `#161D1A` | Primary ledger cards, tables, modals |
| `--bb-elevated` | `#EEF1EE` | `#1E2723` | Subtle fills, table headers, skeletons |
| `--bb-border` | `rgba(17,24,22,0.10)` | `rgba(235,242,238,0.12)` | Hairline dividers |
| `--bb-border-strong` | `rgba(17,24,22,0.28)` | `rgba(235,242,238,0.30)` | Input & interactive borders |
| `--bb-fg-primary` | `#111816` | `#EDF2EF` | Headings, balances, primary copy |
| `--bb-fg-secondary` | `#43504B` | `#A6B5AE` | Labels, supporting copy |
| `--bb-fg-muted` | `#5F6E68` | `#83938C` | Hints, metadata, empty states |
| `--bb-accent` | `#0B5D47` | `#27AB83` | Primary CTA, active nav, focus ring |
| `--bb-accent-brass` | `#8F6314` | `#E0B04F` | Tier/product accents |
| `--bb-success` | `#0E6B4D` | `#34C78E` | Credits, active statuses |
| `--bb-danger` | `#B42318` | `#F97066` | Debits, errors, destructive actions |
| `--bb-warning` | `#9A5B00` | `#F5B749` | Pending, caution alerts |
| `--bb-info` | `#175CD3` | `#60A5FA` | Informational banners |

Never hardcode hex colors inside components—always consume `var(--bb-*)`.

## 3. Typography Pairing

- **Display (`--bb-font-display`)**: `Plus Jakarta Sans` (600, 700) — page titles, section headings, hero balances (`letter-spacing: -0.025em`, `text-wrap: balance`).
- **Body (`--bb-font-sans`)**: `Inter` (400, 500, 600) — UI chrome, labels, forms, table cells.
- **Mono (`--bb-font-mono`)**: `JetBrains Mono` (400, 500) — account numbers, transaction IDs, reference codes.
- **Tabular numerals**: Apply `.tabular-nums` to all monetary figures, rates, counts, and dates inside tables/KPIs.

## 4. Spacing, Radii & Motion

- **Radii**: `--bb-radius-sm: 6px` (badges, compact controls), `--bb-radius-md: 12px` (cards, inputs, buttons), `--bb-radius-full: 9999px` (pills).
- **Elevation**: `--bb-shadow-card` for top-level surfaces; `--bb-shadow-overlay` for popovers/dialogs.
- **Motion**: `--bb-duration-fast: 150ms`, `--bb-duration-normal: 220ms`, `--bb-ease: cubic-bezier(0.2, 0, 0, 1)`. All transitions and shimmer keyframes respect `@media (prefers-reduced-motion: reduce)`.

## 5. Accessibility (WCAG 2.2 AA)

- Maintain at least `4.5:1` contrast for normal text and `3:1` for large text and UI borders/icons across both light and dark themes.
- Minimum interactive touch target: `44px` height for primary buttons, inputs, and icon toggles (`38px` allowed only for dense table-row actions).
- Always render a visible `:focus-visible` ring (`2px solid var(--bb-accent)`, `outline-offset: 2px`).
- Form inputs link labels via `useId`, describe hints/errors via `aria-describedby`, and set `aria-invalid` on error.
- Live status banners use `role="alert"` for `error`/`warning` and `role="status"` for `info`/`success`.
- Theme preference persists in `localStorage` under `bb-theme` and is applied before first paint via an inline anti-FOUC script in `index.html`.
