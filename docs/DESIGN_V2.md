# Version 2 of the app's design

Started 2 Jan 2027 on the branch `feature/design-v2`. The owner asked for it: today's colours are wrong and the app looks zoomed in. Nothing here is on
`main`. It goes there after the owner has seen it on their phone and said yes.

The 2 Jan follow-up brings back a mixed Browse grid. Large stickers and packs alternate sides, with a row of equal tiles in between. Search stays equal.

The next Discover pass puts the art closer together: 3 dp between tiles, 6 dp at the sides, and smaller topic circles. The pack and related-sticker grids use the same spacing. Those grids show still previews, and both the quick look and opened sticker follow Reduce motion. Mine and Reply share the same compact tile styling. Reply's Send buttons sit directly under the artwork with a 48 dp touch target. See the [editable grid spacing diagram](design/discover-grid-spacing.svg).

## What was wrong, measured
The owner's phone (S24 Ultra) is set to a larger display size: 360 x 780 dp instead of 384 wide.

| On that screen | Ours | Others |
|---|---|---|
| From the status bar to the first content | 214 dp | Pinterest 96, LinkedIn about 85 |
| Widest picture | 242 dp, two thirds | Pinterest 174, Zepto 95 |
| Bottom bar | 65 dp | Instagram 46, LinkedIn 49 |

## What we learn from others
Structure only, never their names, icons, colours or words.

| Seen in | Idea | Where it goes |
|---|---|---|
| Pinterest, an opened picture | Small icons and one bright button under the picture; the page runs on into more; Back stays while scrolling | Opened sticker |
| Pinterest, search | A collection is one large and two small pictures | Packs in Mine and in search |
| Instagram, search | Search on top of a tight grid of three | Discover |
| Instagram and Samsung Gallery | The bar floats, the pictures go on under it | Bottom bar |
| Instagram, profile | A few numbers and calm buttons | Profile |
| LinkedIn | Search in the same place on every tab | Discover, Mine |
| Myntra and Nykaa | A picture with one word is the filter | Mood circles |
| Bumble | An empty screen: one drawing, one line, one button | Every empty screen |
| Rizz | Help with an answer to a chat is a reason of its own to open an app. It asks for money first: we never do | Reply gets a tab |

## Building blocks
| Block | Value |
|---|---|
| Night | page `0B0B0C`, tile `18181A`, raised `1E1E21` and `26262A`, text `F5F5F6`, quiet text `9B9BA1` |
| Day | page `FFFFFF`, tile `F3F3F5`, raised `E8E8EC`, text `111113`, quiet text `66666D` |
| Mango | `FFAB2E` with `1F1200` on it. Only the one main action of a screen, and what is chosen at night. By day a chosen thing is ink: mango on white is under 3:1 |
| Side margin, grid gap | Discover, Mine and Reply 6 dp, 3 dp |
| Corners | Compact tile 8 dp, card 18 dp, sheet 26 dp |
| Discover sticker tile | At least 92 dp wide. 320 and 360 dp: 3 columns, 411: 4, 600: 6, 840: 8 |
| Search | 40 dp high, 48 to touch |
| Main button, round button | 48 dp |
| Bottom bar | floats, 56 dp high, 12 dp from the sides, icon and word |
| Discover topic circle | 48 dp picture inside a 56 dp ring, one word under it |

## Screens
1. **Discover:** search, mood circles ("Yours" first, which replaces the Ready to send row), then the grid. Nothing chosen means everything.
2. **Search:** filters in one row: Stickers, Packs, Moving, With sound.
3. **Opened sticker:** picture on a soft glow, then Like, Send, Save. Then "More like this" without an end. Back stays.
4. **Hold:** a large look with Send, Like, Save, Report.
5. **Make (+):** photo, words, voice, from WhatsApp.
6. **Reply, a tab of its own:** show a chat picture or type a line; the tone changes the stickers at once.
7. **Mine:** used lately, packs, then all with filters.
8. **Pack:** one action, Add to WhatsApp.
9. **Profile:** four numbers, four rows, Settings behind the gear.
10. **Empty screens** as above.

**Home goes away as a tab:** its rows are in Discover ("Yours", moods) and Mine ("Used lately"). This changes what the owner said yes to on 2 Jan, so show it first.

## Order of work
Each step is a commit of its own with its tests, so one can be left out.
1. Colours and sizes (`Theme.kt`), the floating bar (`DockBar` in `Brand.kt`, `DockFrame` in `Root.kt`).
2. Discover: equal tiles (`DiscoverWall.kt`), mood circles, the small search (`DiscoverScreen.kt`).
3. Opened sticker and pack page (`DiscoverStickerPage.kt`, `DiscoverPackPage.kt`, `PackScreen.kt`).
4. Reply as a tab, Home folded in (`Root.kt`, `FindReplyScreen.kt`, `ReactionHome.kt`).
5. Mine and Profile (`LibraryScreen.kt`, `ProfileScreen.kt`), empty screens.

## Done when
- All tests pass, and the pictures at 320, 360, 411, 600 and 840 dp, upright and sideways, and with large text, show nothing cut off.
- Contrast holds: 4.5:1 for text, 3:1 for icons (`ThemeTest`).
- On the owner's phone: Browse starts with a large sticker and a plain row, with the first pack set into the grid below. Search results use equal tiles. The path from opening the app to WhatsApp's chat list is two taps.
- [DESIGN_RULES.md](DESIGN_RULES.md) says what is new.
