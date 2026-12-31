# Mobile feedback implementation plan

This plan follows the latest feedback in TODO.md. Work on the app branch stays separate from the docs-only main push.

## 1. Sticker details and menus
- Reduce the detail page’s metadata and make sticker captions secondary. Keep Report in the sticker menu.
- Anchor overflow menus to their own buttons. Collapse tags while keeping tag searches, sound controls, Save, Send, and Likes reachable.
- Verify narrow, wide, light, dark, accessibility, and related-sticker navigation before considering this complete.

## 2. Home and navigation
- Compare the options in [sticker-detail-navigation.md](research/sticker-detail-navigation.md). Prototype the two leading options and check short screens, large type, and landscape.
- Home now centers search, moods, and Ready to Send. Reply remains available from Create and Profile. Review this layout on the owner’s phone.
- Review profile editing, the circular artwork, animated sticker availability, headings, Back, search focus, and preservation of each tab’s state.

## 3. Visual system
- Audit light and dark contrast, card folds, borders, padding, active navigation indicators, and accessibility at 320 dp through tablet sizes.
- Compare [three light and dark palettes](research/palette-exploration.md). Explore Home concepts, including the profile-card and companion ideas, before adopting one.

## 4. Catalogue, reports, and payloads
- Review [catalogue payload candidates](research/catalogue-payload-review.md). Measure real response sizes and verify every endpoint and other consumer before changing the contract.
- More like this calls related_stickers or related_packs, falling back to recent items in the same category when the call is unavailable, fails, or returns no matches. Read-only checks of the configured catalogue returned five general related stickers for one general sticker and five general related packs for one general pack. Check the relevance separately.
- Agree [customer request IDs and internal report IDs](research/report-identifiers-handoff.md) with the backend owner, including status lookup, email wording and migration.

## 5. Verification
- Run shared JVM and Android tests, the Android debug build, and iPhone cross-compilation. Review on the owner’s phone later, including Back, menu position, sound, report status, and WhatsApp Business.
- Keep the saved-credit and confirmed-takedown branch separate until its backend contract and verification are ready.

Research for navigation: https://developer.apple.com/design/human-interface-guidelines/tab-bars and https://m3.material.io/components/navigation-bar/guidelines .

## Implemented on branch `feature/mobile-ux-cleanup` (1 Jan 2027)

Not on `main` yet — the app only ships to a release with the owner's go.

- **Source removed from every app screen.** After the owner's 1 Jan rule change (the "a sticker shows its source" rule was taken out), the "Source: …" / "From …" line is gone from the open-sticker page, the pack page, the Discover wall quick-look, and the month-recap picture. The now-unused `SourceCreditLine` and `creditLine` helpers were pruned; the `SourceCredit` parser (URL-safety, still tested) stays. The attribution data still lives in the catalogue contract (database repo), so nothing is deleted — it is just no longer shown.
- **No screen-name headings.** The "Profile" and "Mine" titles are gone (Home and Discover already had none); Profile keeps its 18+ switch and Settings, and the private vault keeps its "Private vault" label.
- **Home search no longer exits the app.** With the search field focused (or a term typed), Back drops the keyboard and the blinking cursor and stays on Home, instead of the second Back leaving the app. Mirrors Discover's existing handling.
- **Palette / grid / profile-card options:** see [palette-options.html](research/palette-options.html) — three light+dark palettes, a 2dp-vs-8dp grid comparison, and profile-card ideas, for the owner to pick before any theme change. Current colours live in `ui/Theme.kt`; the active-tab shape is `DockTab` in `ui/Brand.kt`.

Still owner decisions (not touched): palette choice, app name/logo, Home big redesign, landing screen, the empty profile-card right side.
