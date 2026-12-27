# Live app reference — independent capture

Captured on a real Galaxy S24 Ultra (Dec 2026) by driving the installed apps directly, as a
second, independent pass alongside `mobile-ux-case-study.md`. The aim was to check our own
screens against what the best sticker/visual apps actually do **right now**, not from memory.

**Privacy note.** The screenshots show the phone owner's own feeds and search history, so they
are kept locally (session scratchpad) and are **not** committed. This file records only the
design observations drawn from them.

Apps looked at this pass: **Instagram** (Explore + search), **Sticker.ly** (home, search, nav).
Instagram = the grid/search bar; Sticker.ly = the closest direct competitor (stickers → WhatsApp).

---

## Instagram — Explore & search

- **Search field**: one full-width rounded **pill** at the top ("Search with Meta AI"), leading
  search glyph, a single trailing action outside the pill. Quiet, grey fill, lots of breathing room.
- **Grid**: a **gapless 3-column mosaic** — most tiles 1×1, some promoted to 2×2 (taller). Zero
  gutters; the images themselves carry the rhythm. Small overlay chips (view counts, reel glyph).
- **Focused search**: tapping the field is a **full-screen takeover** — a back-arrow (←) appears
  *beside* the field as the explicit way back to the wall, the grid clears, and recents/suggestions
  fill the space. The field never floats ambiguously; you are clearly "in search" or "in browse".
- **Bottom nav**: a **floating rounded pill**, slightly inset from the edges and elevated, not an
  edge-to-edge bar.

## Sticker.ly — the direct competitor

- **Home top**: wordmark + a plan badge, then a prominent **search pill** (leading brand glyph,
  trailing accent magnifier), then **text tabs** `For you / Creator / Trending / Following` with an
  underline on the active one.
- **Category entries**: a horizontal row of **circular** category thumbnails (Meme, Characters,
  Baby, …) with labels beneath — a picture, not a word-chip, is the entry point.
- **Pack shelf (the key pattern)**: each pack is one block —
  - header row: **bold pack title + age** on the left, an inline **"Add" pill with the green
    WhatsApp glyph** on the right;
  - a secondary line: **author • download count** (e.g. "5.2K downloads") as social proof;
  - a horizontal strip of ~5 square sticker previews.
  Add-to-WhatsApp is reachable **without opening the pack**, and the stats make a pack feel trusted.
- **Search landing**: **"Recent Searches"** header + **"Delete All"**, recent terms as **pills each
  with an ×**, then a separate **"Suggested For You"** section. Recents and suggestions show
  *together*, not one-or-the-other.
- **Bottom nav**: Home · Search · **raised circular Create** · Fonts · Profile — the same raised
  centre-Create shape we already use.

---

## How StickerDock measures up

Codex's current pass already matches the proven patterns closely — the live comparison mostly
**validates** it:

| Pattern (reference)                     | StickerDock today                                   | Verdict |
|-----------------------------------------|-----------------------------------------------------|---------|
| Raised centre Create in bottom nav      | `DockBar` raised Create                              | ✅ matches Sticker.ly |
| Pill search field                       | `SearchPill`                                         | ✅ |
| Text tabs with underline                | Discover `PillTabs` / For-you·Top                    | ✅ |
| Recent searches, pills with ×, Clear all| `RecentSearches` (Recent / Clear all / ×)           | ✅ near-1:1 with Sticker.ly |
| Empty states with a next action         | `EmptyState(primary/secondary)` used on pack/sticker | ✅ (one gap, see below) |
| Save pinned in the maker                | `CreatorLayout` pinned `actions` slot               | ✅ |

### Deltas worth acting on

- **P1 — Recent *and* Suggested together.** Sticker.ly shows recents **and** a suggested section;
  we showed recents **or** mood chips. **Done this pass** — focused blank search now shows recents,
  a "Suggested" heading, then the mood chips. (`DiscoverScreen.kt`)
- **P2 — Social proof on packs.** Sticker.ly's "author • N downloads" makes a pack trustworthy.
  Needs a save/add count in the catalogue contract; record as a backend ask before building.
- **P2 — Inline "Add to WhatsApp" on a browse pack row.** We take the user into the pack page to
  add; an inline add on the shelf (with the WhatsApp glyph) is faster. Bigger change to the Discover
  pack row; evaluate against our "one clear primary action" rule first.
- **P3 — Explicit "back to the wall" in focused search.** Instagram shows a ← beside the field.
  Ours keeps the wall underneath and shows recents inline, which is arguably simpler; leave unless
  testing shows people get lost.
- **Not for us — mosaic/masonry grid.** Instagram's mixed-size mosaic suits mixed media. Our
  stickers are uniform 512×512 squares, so a clean uniform square grid is the right call; don't copy
  the mosaic.

### Note
The "Discover is warming up" empty state has no next-action button, but it only appears in builds
with **no** `DISCOVER_URL` compiled in (dev builds) — real users never see it — so it is **not**
worth a CTA. Left as-is on purpose.
