# Codex Mobile UX Work — Full Verification & Review

Reviewed on **31 Dec 2026** across **`main`** (after Codex pushed `b8a1efe` and `bb57ffa` to `origin/main`, followed by this review doc commit `c0ce244`), Codex's worktree `F:\dwarkesh\stickerdock-app-mobile-ux`, and the separate unmerged branch `F:\dwarkesh\stickerdock-app-saved-sticker-fix` (`c2d910e`).

**Commits verified line-by-line on `main`:**
1. **`b8a1efe`** — *Simplify sticker detail and anchor menus* (6 files)
2. **`bb57ffa`** — *Focus Home and research mobile navigation* (21 files: UI code, tests, `DESIGN_RULES.md`, `status/app.md`, and 4 new research docs)

**Observed test & build scope in `F:\dwarkesh\stickerdock-app-mobile-ux\app` (before `bb57ffa` commit at `19:05:00`):**
- `shared` JVM tests at `19:02:52`: **filtered run of 2 suites only** (`DiscoverFlowTest`: 30/30 passed; `HomeAndDiscoverModelTest`: 17/17 passed). The remaining shared suites (`UiSnapshotTest`, `HomeScreenTest`, `SettingsDeepLinkWhatsNewTest`, `PlainAppTextTest`, `ContractTest`) were **not re-run locally** after `bb57ffa`.
- `androidApp:testDebugUnitTest` at `18:57:05`: 10 suites, 59/59 passed (ran before `bb57ffa`).
- `androidApp-debug.apk` built at `19:02:07`; `iosArm64` test compile timestamp `18:39:39` (before both `b8a1efe` and `bb57ffa`).
- Real-phone testing on `bb57ffa` has **not** been done yet (`docs/status/app.md` line 6 still says *"Local mobile UX branch, pending phone review"*, though it is now on `main`).
- `c2d910e` (`fix/saved-discover-credit-takedown`): 0 local test XML results found in that worktree.

---

## 1. Findings from Commit `b8a1efe` (Sticker Detail & Overflow Menus)

### What works well
- **Anchored overflow menus (`Box` wrapper):** `DiscoverStickerPage.kt:180`, `DiscoverPackPage.kt:209`, and `PackScreen.kt:148` now wrap `IconButton` + `DropdownMenu` in a `Box`, fixing menus opening in the top-left corner inside `PaperAppBar`'s `RowScope`.
- **App-wide `DropdownMenu` check:** Checked all 7 `DropdownMenu` calls in `commonMain`:
  - Already in `Box`: `DiscoverParts.kt:525`, `LibraryScreen.kt:344`, `LibraryScreen.kt:951`.
  - Fixed in `b8a1efe`: `DiscoverStickerPage.kt:182`, `DiscoverPackPage.kt:211`, `PackScreen.kt:150`.
  - Fixed in `bb57ffa`: `DiscoverWall.kt:233` (`PeekCard`).
  - Remaining un-boxed: `DiscoverParts.kt:754` (`DiscoverPackRow` long-press Hide menu, intentionally inside the left `Column(Modifier.weight(1f))`, not a right-corner button).
- **Moved Report & removed `"Back to Discover"`:** `"Report this sticker"` is inside the `⋮` menu; `"Back to Discover"` button is removed; `"Still · Office · With sound"` metadata line is gone while `"AI-generated"` and `"18+"` remain visible; `caption` uses quieter `bodySmall` text.

### Bugs, UX issues & leftover dead code in `b8a1efe`
1. **Duplicate Like button & 320 dp overlap (`DiscoverStickerPage.kt:203 & 227-235`):**
   - Codex added a second `IconToggleButton` at `Alignment.TopEnd` of the preview outer `Box` while keeping `RemoteLikeButton(app, current)` in the bottom bar.
   - **DB & accessibility bug:** Both collect `app.library.discoverLikedFlow(...)` separately (duplicate DB subscription) and create two identical `"Like sticker"` / `"Unlike sticker"` accessibility nodes on one screen.
   - **Missing tint:** The top-end heart lacks the `primary` / `onSurfaceVariant` tint used in `Likes.kt:26-27`.
   - **320 dp / tablet layout bug:** It is aligned to `Box(Modifier.fillMaxWidth())`, not the `232.dp` sticker card. At 320 dp width (`288 dp` inner width), the `48 dp` heart overlaps the top-right corner of the sticker card; on tablets it floats far to the edge of `ScreenWidth`.
   - **Doesn't match the TODO intent:** The TODO asked to tap or press-and-hold the sticker to Like (currently hold shares via `holdToShare`), not a second heart button.
2. **Dead code (`DiscoverStickerPage.kt` & `Root.kt`):**
   - Unused parameter `onBackToDiscover: () -> Unit` in `DiscoverStickerPage` (L83), `StickerPage` (L96), and `Root.kt:500`.
   - Unused import `androidx.compose.ui.text.font.FontWeight` (`DiscoverStickerPage.kt:57`).
3. **Collapsed `Tags` still takes ~48 dp height (`DiscoverStickerPage.kt:263-268`):**
   - Replacing `ChipRow` with a standalone `TextButton(Modifier.heightIn(min = 48.dp))` keeps nearly the same vertical gap before `"More like this"` (plus `SectionRow` adds another `Modifier.padding(top = Spacing.sm)` on top of the `Column`'s `Spacing.sm`).
4. **Menu label inconsistency:** `DiscoverPackPage.kt:223` uses `"Report"`, whereas `DiscoverStickerPage.kt:187` and `DiscoverWall.kt:234` use `"Report this sticker"`.
5. **4 vacuous test assertions (`DiscoverFlowTest.kt:490, 508, 541, 873`):**
   - Because `"Report this sticker"` now lives inside a closed `DropdownMenu`, `!shows("Report this sticker")` is **always true** even if the sticker page opened by mistake. Those 4 assertions must check `!shows("More like this")` instead.

---

## 2. Findings from Commit `bb57ffa` (Home Focus, Peek, Profile, Create, Research)

### What changed & works well
- **Home trimmed down (`ReactionHome.kt`, `HomeModel.kt`, `HomeParts.kt`, `Root.kt`, `SettingsModel.kt`, `SettingsScreen.kt`):**
  - Removed the `Wordmark` top heading on Home (`Root.kt:570`), `ReplyButton`, `ShelfTabs` (`Recent`/`Liked`/`New`), `QuickStickerGrid` (`Just added`), `HomePackRow` (`Your packs`), `WeekCard`, `MonthCard`, and `WhatsAppStrip` (along with `SettingId.HOME_CARDS` in Settings).
  - Home now shows only: sticky `SearchPill`, `MoodRail` circles, and `HeroRow` (`Ready to send`) — or `StartCard` + `Browse Discover` when the library is empty.
  - `HERO_LIBRARY = 6` removed in `HomeModel.kt`: even a library with 1 sticker now shows `Ready to send` (up to 8 stickers, moving stickers sorted first).
  - `Reply to a chat` remains reachable in `ProfileScreen` and `CreateSheet`. `MonthRecap` remains reachable in `ProfileScreen`.
- **Peek (`DiscoverWall.kt:218-281`):** Moved `"Report this sticker"` out of the Peek action list into a `Box`-anchored `⋮` menu at the top-right of `PeekCard`, and made `caption` quieter (`bodySmall`).
- **Profile (`ProfileScreen.kt:98-105 & 211-228`):** Removed `"Edit profile"` button; tapping the avatar now opens `EditProfileDialog` (edit name + photo/illustration).
- **Create tile fold (`Root.kt:719`):** Changed `CreateTile` corner `flap` from `MaterialTheme.colorScheme.surface` (which looked white-on-white / merged into the sheet) to `onColor.copy(alpha = 0.28f)`.
- **Research & docs added:**
  - `docs/research/catalogue-payload-review.md` (measured 50-row JSON payload: 44,932 B → 38,030 B raw, 11,882 B → 10,785 B gzipped when dropping 6 unused/candidate fields).
  - `docs/research/palette-exploration.html` & `.md` (3 light/dark themes: *Ink and clay*, *Midnight and blue*, *Plum and peach*, with WCAG text contrast numbers).
  - `docs/research/sticker-detail-navigation.md` (4 navigation/action-bar layouts compared with HIG & Material 3).
  - `docs/research/report-identifiers-handoff.md` (backend contract proposal for Customer Request ID vs internal report ID).

### Bugs, gaps & UX issues in `bb57ffa`
1. **`MoodRail` circular sticker bug (`HomeParts.kt:226-229`):**
   - Codex wrote `LiveSticker(app, face, Modifier.fillMaxSize().clip(CircleShape).padding(2.dp), word in playing)` while the comment right above still says *"The disc does not cut the sticker: a caption in its corner would lose its ends."*
   - **Why it still looks wrong:** `padding(2.dp)` comes **after** `.clip(CircleShape)` (so the outer edge is clipped first, then inset) and the outer `64.dp` circle `Box` has `background(..., CircleShape)` without `.clip(CircleShape)`. Square stickers (`512×512`) scaled to `60 dp` still touch/crowd the circular border, and each item (`widthIn(min = 76.dp)` + padding) still leaves the gap around circles.
   - **Moving stickers in `MoodRail` (`HomeModel.kt:50-58` & `LiveSticker.kt:41`):** `moodFaces` already prefers animated stickers on exact-word ties (`fit * 2 + animated/still`), **but** an exact-match *still* sticker (`0*2+1 = 1`) still beats a partial/substring *animated* sticker (`1*2+0 = 2`), and `HomeMotion.MOODS = 3` limits animation to 3 circles at once (battery/frame-budget limit).
2. **`Mine` and `Profile` still show top screen headings (`Root.kt:561 & 573`):**
   - Codex removed the `"StickerDock"` heading from `Home` only; `Mine` (`DockTopBar("Mine")`) and `Profile` (`DockTopBar("Profile")`) still render top headings.
3. **`Video / GIF` black card contrast not changed (`Root.kt:703 & 719`):**
   - `CreateTile` only fixed the corner `flap` (`onColor.copy(alpha = 0.28f)`). The black background (`sd.ink` in light mode) and `subtitle` (`onColor.copy(alpha = 0.8f)`) were left unchanged.
4. **Profile avatar badge icon mismatch (`ProfileScreen.kt:225`):**
   - Tapping the avatar now opens the full **Edit profile** dialog (name + photo), but the small corner badge still uses `DockIcons.Picture` instead of an Edit/Pencil icon.
5. **`PeekCard` layout & credit (`DiscoverWall.kt:222-236`):**
   - Still renders `creditLine(sticker.credit)` (`From Imgflip`) — must be removed once credit/source removal is finalized.
   - When both `caption` and `source` are empty, `PeekCard` still keeps an empty 48 dp top row just to hold `⋮`. Floating `⋮` at `TopEnd` over the image (or tighter spacing) avoids wasting vertical space.
6. **Home dead-end / missing shortcuts & always-active DB flows (`ReactionHome.kt`):**
   - When `hasStickers == true`, `homeSections()` returns only `[SEARCH, MOODS, HERO]` — there is **no** `"Browse Discover"` link and **no** `"Open Mine"` / `"See all"` button on Home unless the user searches or taps the bottom nav bar.
   - Even while `searching == true` (`term.isNotBlank()`), the 5 `HERO`/`MOODS` database flows (`recent`, `liked`, `newest`, `moving`, `faces`) stay subscribed and re-query on library writes.
7. **Dead symbols & imports left behind:**
   - `HomeIcons.Check` (`HomeParts.kt:71`) — unused.
   - `HomeText.FIRST_PACK`, `KEYBOARD_ON`, `KEYBOARD_OFF`, `SEND_PACK`, `KEYBOARD_COPIES`, `SEND_HINT` (`ReactionHome.kt:261-275`) — unused.
   - `UiSnapshotTest.kt:84` (`import app.stickerdock.ui.HOME_STICKERS`) — unused import.
8. **Lost sticky-search test coverage (`HomeScreenTest.kt`):**
   - Replaced `theSearchFieldStaysWhileHomeScrolls` with `packsAreReachedFromMineAndHomeKeepsTheReadyRow`, so sticky search behavior on Home is no longer tested.
9. **Search Back-button / focus bug still open (`Brand.kt:220-245`):**
   - `SearchPill` still has no Back interception to clear focus (`focusManager.clearFocus()`) when the keyboard hides, so the blinking cursor and clear icon stay active and the next Back exits the screen/app.
10. **Palette exploration gaps (`palette-exploration.html` & `Brand.kt:401`):**
    - The 3 palette prototypes still use almost the same light-blue (`#DCEAF0`/`#D6E9F3`/`#DCE8F1`) and skin-tone (`#F1D8CA`/`#EEDDD0`/`#F3D9CB`) card colours behind stickers that you asked for alternatives to.
    - **Dark-mode preview bug in `palette-exploration.html`:** The dark screens reuse the exact same bright light-mode pastel `--card` and `--soft` hexes (`#DCEAF0` & `#F1D8CA`), and `.mood` hardcodes dark text `#20231f`.
    - Dark-mode active tab pill (`Brand.kt:401`: `48.dp × 28.dp` `Radius.pill` in `Volt.Base`) has not been redesigned or tested yet.
11. **`docs/status/app.md` wording (`L6`):**
    - Still starts with *"Local mobile UX branch, pending phone review:"* even though Codex pushed `bb57ffa` to `main` (which also triggers `.github/workflows/app.yml` and `.github/workflows/release.yml`).

---

## 3. Full Verification Against `docs/TODO.md` ("Latest mobile app feedback")

| # | TODO item | Status | Notes from code |
|---|---|---|---|
| 1 | Verify report ticket matching admin & My reports; separate customer/admin IDs; "Customer Request ID" email | Planned | Contract proposal written in `docs/research/report-identifiers-handoff.md`; requires backend/admin changes. |
| 2 | Clean pages, no metadata tags on stickers anywhere | Partial | Removed `"Still · Office · With sound"` on `DiscoverStickerPage`; kept `"AI-generated"` and `"18+"`. Need audit of tiles, Mine, and `DiscoverPackPage`. |
| 3 | Pack names important, sticker names smaller/removed; list removed fields for backend payload optimization | Partial | Sticker caption shrunk to `bodySmall` on `DiscoverStickerPage` & `PeekCard`; `catalogue-payload-review.md` lists 6 candidate fields (`dialogue, song, situation, uses_7d, feed_score, sound_format`). `caption` is still needed for accessibility `spokenName()`. |
| 4 | Remove upload origin and source; smaller font for name | Pending confirmation | Kept in `DiscoverStickerPage`, `DiscoverPackPage`, `PeekCard`, and `MonthRecap` because `AGENTS.md` required `credit`. Ready to remove once you approve the rules update. |
| 5 | Move Report into ⋮ menu; fix menu opening on left corner; check app-wide | Done (test fix needed) | Fixed on `DiscoverStickerPage`, `DiscoverPackPage`, `PackScreen`, and `PeekCard`. Fix 4 vacuous `!shows("Report this sticker")` tests in `DiscoverFlowTest.kt`. |
| 6 | Collapse/reduce Tags prominence | Done (can be tighter) | Hidden behind `"Tags"` / `"Hide tags"` `TextButton`. Can be made much more compact (see optimizations). |
| 7 | Reduce gap between sticker and related stickers below | Partial | Removing bottom Report button saved 48 dp, but 48 dp `"Tags"` button + extra `SectionRow` top padding still leave a noticeable gap. |
| 8 | Press-and-hold or tap sticker to Like | Buggy / Partial | Added duplicate top-end heart button instead of double-tap/tap-to-like; causes 2 DB flows, 2 semantics nodes, no tint, and 320 dp corner overlap. |
| 9 | Remove "Back to Discover" button | Done (cleanup left) | UI button removed; delete dead `onBackToDiscover` parameter in `DiscoverStickerPage.kt` and `Root.kt`. |
| 10 | Research bottom action bar vs persistent main nav bar | Research done | Documented in `docs/research/sticker-detail-navigation.md` with 4 options; needs prototype/phone test. |
| 11 | How does "More like this" work? Connected to backend? | Answered | **Yes:** `DiscoverSearch.kt:343-351` (`relatedStickers`) calls backend RPC `related_stickers(p_sticker, include_adult, max_rows)` (and `related_packs` for packs), excludes same `id`/`sha256`, and falls back to newest stickers in the same `category` if missing/empty/offline. |
| 12 | Remove Your packs & Saved stickers from Home | Done | Removed in `bb57ffa` (`ReactionHome.kt`). |
| 13 | Keep Ready to Send + circles + search on Home; remove rest; fix circle gap/square stickers | Partial | Extra sections removed, Ready to Send works from 1+ stickers, **but** `MoodRail` square stickers in circles (`HomeParts.kt:228`) still need inner padding/inset adjustment so corners don't clip awkwardly. |
| 14 | Active tab neon colour/shape in dark mode; explore palettes (alt to light blue & skin tone) | Research started | 3 palettes in `palette-exploration.html`, but card backgrounds behind stickers are still light-blue/peach and `DockBar` active tab (`Brand.kt:401`) is untouched. |
| 15 | All stickers at top of Home moving | Partial | `moodFaces` picks animated on exact-word match tie, and `HomeMotion.MOODS = 3` caps simultaneous animated circles at 3 (for battery/FPS). |
| 16 | Replace "Edit profile" text with small icon on avatar opening edit pop-up | Partial | Text removed and tapping avatar opens `EditProfileDialog`, but corner icon is still `DockIcons.Picture` instead of an edit/pencil icon. |
| 17 | Remove Home, Mine, Profile top headings | Partial | Removed on `Home` only; `Mine` and `Profile` still show `DockTopBar` headings (`Root.kt:561 & 573`). |
| 18 | Empty right side of Home profile card (Gen Z ideas) | Not started | — |
| 19 | Theme/contrast/card-fold fixes (+ menu Photo & Video/GIF cards) | Partial | Fixed `CreateTile` fold (`flap = onColor.copy(alpha = 0.28f)`), **not** `Video / GIF` black-card contrast or other theme contrast bugs yet. |
| 20 | Navigation & Back behavior (search cursor stays blinking, clear icon stays, Back exits) | Not started | Needs Back handler / focus clearing on `SearchPill` and full phone navigation audit. |

---

## 4. Recommended Fixes & Optimizations (in Priority Order)

### High-Priority Fixes (Before Merging `fix/mobile-sticker-ux`)
1. **Fix `DiscoverStickerPage` duplicate Like button:**
   - Remove the second top-end `IconToggleButton` (or hoist `liked` once and pass it in — **don't** run two `discoverLikedFlow` collectors).
   - Best UX: Keep one tinted `RemoteLikeButton` + count in the bottom bar, and support **double-tap** (or tap when no sound) on the large sticker card to toggle Like with brief heart feedback, keeping hold-to-share intact.
   - If you keep a visual heart on the card, align it inside the `232.dp` card `Box` (not the full-width outer `Box`) so it never overlaps on 320 dp or floats on tablets.
2. **Fix the 4 vacuous assertions in `DiscoverFlowTest.kt` (L490, 508, 541, 873):**
   - Replace `!shows("Report this sticker")` with `!shows("More like this")`.
3. **Fix `MoodRail` circular sticker framing (`HomeParts.kt:228`):**
   - Put `.clip(CircleShape)` on the `64.dp` circle `Box` itself, give the inner `LiveSticker` comfortable inset (`padding(8.dp)`) or circular scale-to-fill option for square stickers without cutting captions, and tighten `widthIn(min = 68.dp)` / horizontal spacing if circles feel too spaced apart.
   - In `HomeModel.kt:50-58` (`moodFaces`), if you want animated stickers prioritized across *all* matches for Home top circles, weight `ANIMATED` higher than substring match (or increase `HomeMotion.MOODS` cautiously after checking S24 scroll smoothness).
4. **Remove headings on `Mine` & `Profile` (`Root.kt:559-578`):**
   - Replace `DockTopBar(title = "Mine")` / `DockTopBar(title = "Profile")` with clean status-bar padding (for Profile, keep `AdultSwitch` + `Settings` aligned right without the large `"Profile"` title; for `Private vault`, keep `"Private vault"` only while vault is open).
5. **Fix `ProfileScreen` avatar badge (`ProfileScreen.kt:225`):**
   - Change `DockIcons.Picture` to an edit/pencil icon so users know tapping edits both name and photo.
6. **Fix `SearchPill` Back-button focus bug (`Brand.kt` / Android Back handler):**
   - Intercept system Back when a `SearchPill` has focus (or via `LocalFocusManager.current.clearFocus()` on IME keyboard dismiss / `WindowInsets.isImeVisible` transition to false) so pressing Back after dismissing the keyboard clears the blinking cursor instead of leaving it active or immediately exiting.

### Cleanups & Performance Optimizations
7. **Remove dead code left by `b8a1efe` and `bb57ffa`:**
   - `DiscoverStickerPage.kt`: `onBackToDiscover` param (and `Root.kt:500`), unused `FontWeight` import.
   - `HomeParts.kt:71`: unused `HomeIcons.Check`.
   - `ReactionHome.kt:261-275`: unused `HomeText.FIRST_PACK`, `KEYBOARD_ON`, `KEYBOARD_OFF`, `SEND_PACK`, `KEYBOARD_COPIES`, `SEND_HINT`.
   - `UiSnapshotTest.kt:84`: unused `HOME_STICKERS` import.
8. **Avoid background DB queries on Home while searching (`ReactionHome.kt:105-126`):**
   - When `term.isNotBlank()`, skip or keep dormant the `recent`/`liked`/`newest`/`moving`/`faces` flows so typing doesn't trigger unused `HERO`/`MOODS` recalculations.
9. **Tighten `DiscoverStickerPage` header spacing & `PeekCard` empty row:**
   - Combine `Tags (N) ▾` into a compact inline toggle (or `32 dp` visual chip inside a `48 dp` touch box alongside `FilmLine`/credit) and drop redundant `Modifier.padding(top = Spacing.sm)` on `SectionRow`.
   - On `PeekCard` (`DiscoverWall.kt:224-238`), skip the empty `48 dp` top row when `caption` and `source` are empty and float `⋮` neatly at `TopEnd`.
10. **Standardize Report menu label:** Use `"Report"` or `"Report sticker"` consistently across `DiscoverStickerPage`, `DiscoverPackPage`, and `DiscoverWall`.
11. **Once you confirm removing `credit` / Source:**
    - Remove `SourceCreditLine` from `DiscoverStickerPage` and `DiscoverPackPage`, `creditLine(sticker.credit)` from `PeekCard` (`DiscoverWall.kt:222`) and `MonthRecap.kt`, and remove `credit` from `catalogue-payload-review.md`'s "Keep" list (further cutting JSON payload size).
    - Also revisit `CreateTile("Video / GIF")` contrast (`Root.kt:703`) and `palette-exploration.html` sticker card backgrounds (replace `#DCEAF0` / `#F1D8CA` with neutral/slate/charcoal options for dark & light modes) + `DockBar` active tab pill shape (`Brand.kt:401`).

### Next Verification Commands (Run Before Merging)
```powershell
cd F:\dwarkesh\stickerdock-app-mobile-ux\app
.\gradlew :shared:jvmTest :androidApp:testDebugUnitTest
.\gradlew :androidApp:assembleDebug
.\gradlew :shared:compileTestKotlinIosArm64 -Pkotlin.native.enableKlibsCrossCompilation=true
```
Then verify on the owner's phone: `⋮` menu edge alignment, 320 dp layout, Back from Search, `MoodRail` animated circles, `CreateSheet` dark/light card readability, and `Edit profile` avatar pop-up.

---

## 5. Other Unmerged Branches (`c2d910e` Full Review) & Overall Backlog

### `fix/saved-discover-credit-takedown` (`c2d910e` — 14 files, full diff verified)
This branch has **two separate halves** bundled into one commit:
1. **Saved Discover Credit (CONFLICTS with your decision to drop credit/source):**
   - Adds `saved_discover_source(sticker_id, remote_id, credit)` table (`11.sqm`, `Library.sq`), `discoverCreditsFlow`, `legacyDiscoverIds` + `backfillDiscoverSource` (`/rest/v1/discover_stickers`), `SourceCredit.licence` (`"Licence: ..."`), `SyncManager` credit lookup, and `LibraryScreen.kt:882` (`StickerSheet`) credit lines.
   - **Recommendation:** **Do NOT merge** the credit half; dropping `saved_discover_source` keeps DB schema `11.sqm` clean and avoids extra startup network backfill calls.
2. **Confirmed Permanent Takedowns (NEEDED, with bugs to fix before merging):**
   - Adds `discover_takedown(remote_id, sha256)` (`11.sqm`), proposed `discover_sticker_takedowns` RPC (`contracts/catalogue.json`), `applyDiscoverTakedown`, and guards in `availableStickerById`, `AndroidHost.shareStickers` + `portableImage`, `KeyboardData.fileFor`, `SendFirst.sendRemote`, and `undoDelete` (`Library.kt:780`).
   - **Bugs found in `c2d910e`:**
     - **Re-upload hash bypass on likes (`Library.kt:522` & `559`):** `toggleDiscoverLike` and `applyAccountLikes` call `isDiscoverTakenDown(remoteId)` **without `sha256`**, so if the same taken-down image is re-published under a new `remoteId`, `isDiscoverTakenDown(newId)` returns `false`. Fix by passing `sha256` to `isDiscoverTakenDown(remoteId, sha256)` (and in `addSticker` at `Library.kt:276`).
     - **Sync trigger dependency (`DiscoverClient.kt:392`):** `refreshSavedStickers()` is only called inside `DiscoverSaver.refreshFollowed()`, so takedown checks need to run on app refresh even when no packs are followed.
     - **Redundant SQL `coalesce` (`Library.sq:213`):** `discoverCredits` filters `credit IS NOT NULL` yet wraps `coalesce(credit, '')`.
     - **Zero local test XMLs found** in `F:\dwarkesh\stickerdock-app-saved-sticker-fix` (`DiscoverSaverTest` hasn't been executed locally there yet), and the backend `discover_sticker_takedowns` RPC is still proposed.

### All Branches Checked on 31 Dec
| Branch / Worktree | Head | What is in it | Status & Action Needed |
|---|---|---|---|
| `main` (`stickerdock-app`) | `c0ce244` | Now includes `b8a1efe` + `bb57ffa` (pushed by Codex) + these two review `.md` files | **Needs follow-up fix commit** on `main` for bugs in Sections 1–4 + full test & phone check. |
| `fix/saved-discover-credit-takedown` (`stickerdock-app-saved-sticker-fix`) | `c2d910e` | Saved Discover `credit` + permanent confirmed takedowns (`11.sqm`, `contracts/catalogue.json`) | **Split before merging:** Keep takedown enforcement (after fixing `sha256` checks & backend RPC), **drop** the saved-credit half. |
| `origin/claude/app-redesign-26e4cb` | `b488c35` | Stale 29 Dec branch (missing 30–31 Dec work now on `main`) | Archive/ignore — do not merge onto `main`. |

### Remaining Pending Items Outside `fix/mobile-sticker-ux`
- **Rules update (waiting on your review):** Confirm items in [RULES_REVIEW_SIMPLE_ENGLISH.md](RULES_REVIEW_SIMPLE_ENGLISH.md) before editing `AGENTS.md`, `docs/DESIGN_RULES.md`, and `contracts/RULES.md`.
- **Earlier `TODO.md` / `OWNER_TASKS.md` items still open:**
  - Landing screen decision (#29: Discover vs Home), App name & logo (#30), Instagram-style gestures/grid/palettes in Figma (#32–35).
  - Voice stickers phone check (hearing a saved Discover sound sticker in WhatsApp + 4-tap recording, #38), Mine sections ("Made by you" vs "Saved from Discover", #40), WhatsApp packs & Clear/Re-import phone check (#41–42), Opening screen cut from 4 pages to 2 (#43), Reference picture upload (#47), Backend Customer Request ID + email switch for Reports (#48), Guest & cross-user tests (#51).
- **Play Store & device blockers (`docs/NEXT.md`, `docs/PLAY_STORE_LAUNCH.md`):**
  - Android `.aab` build & signing key, neutral age prompt wording, upload rules / user block / account & data deletion before first upload, grievance officer & DPDP compliance, WhatsApp Business & Android 9–12 phone passes, and real iPhone pass (needs Apple Developer account).
- **Why Gradle tests were not run during this review:** Active `codex` / `java` processes (`PID 9924, 13700`) were already running (`OWNER_TASKS.md`: never start a second Gradle while another chat's is running). And because pushing `app/**` or `contracts/**` to `main` triggers `.github/workflows/release.yml`, only the two review `.md` docs are pushed to `main` until the code fixes are done and approved.
