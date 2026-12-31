# Mobile feedback implementation plan

This plan follows the latest feedback in TODO.md. Work on the app branch stays separate from the docs-only main push.

## 1. Sticker details and menus
- Reduce the detail page’s metadata and make sticker captions secondary. Keep source credit visible, with Report in the sticker menu.
- Anchor overflow menus to their own buttons. Collapse tags while keeping tag searches, sound controls, Save, Send, and Likes reachable.
- Verify narrow, wide, light, dark, accessibility, and related-sticker navigation before considering this complete.

## 2. Home and navigation
- Compare a persistent destination bar with a separate sticker action bar and a compact navigation alternative. Check how each works on short screens and in landscape.
- Design Home around Ready to Send, the requested circles and search. Resolve the existing Find a reply requirement and provide clear paths into Mine.
- Review profile editing, the circular artwork, animated sticker availability, headings, Back, search focus, and preservation of each tab’s state.

## 3. Visual system
- Audit light and dark contrast, card folds, borders, padding, active navigation indicators, and accessibility at 320 dp through tablet sizes.
- Compare a few palettes and Home concepts, including the profile-card and companion ideas, before adopting one.

## 4. Catalogue, reports, and payloads
- Trace every catalogue field through browsing, search, saving, accessibility, source credit, moderation, sound, and recommendations. Give the backend owner a field-by-field list supported by measurements and usage checks.
- More like this calls related_stickers or related_packs, falling back to recent items in the same category when the call is unavailable, fails, or returns no matches. Verify the deployed service separately.
- Specify separate customer request IDs and internal report IDs with the backend owner, including status lookup, email wording, migration, and abuse handling.

## 5. Verification
- Run shared JVM and Android tests, the Android debug build, and iPhone cross-compilation. Review on the owner’s phone later, including Back, menu position, sound, report status, and WhatsApp Business.
- Keep the saved-credit and confirmed-takedown branch separate until its backend contract and verification are ready.

Research for navigation: https://developer.apple.com/design/human-interface-guidelines/tab-bars and https://m3.material.io/components/navigation-bar/guidelines .
