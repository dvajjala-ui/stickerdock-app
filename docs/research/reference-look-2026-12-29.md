# A look at Instagram, Pinterest and GIPHY, 29 Dec 2026

For the redesign (tasks 29 to 35). Seen on the owner's S24, dark, 360 dp wide. Only grids and one open item: no messages, profiles, likes or
follows. No pictures were kept. Measures are read from screenshots, so about 1 dp exact. Earlier study: [ux-study-2026-12-24.md](ux-study-2026-12-24.md).

## Grids
| | Columns | Tile | Gap | Corners | On the tile |
|---|---|---|---|---|---|
| Instagram Explore | 3, all the same size | 119 x 158 dp | 1.5 dp | square | One count, bottom left |
| Pinterest home | 2, each as high as its picture | 174 dp wide | 4 dp | about 16 dp | Nothing. A "more" button below it |
| GIPHY | 2, each as high as its picture | 177 dp wide | 5 dp | about 3 dp | Nothing |
| Ours today | 3, one big one in some bands | 118 dp, big one double | 3 dp | square | Round marks for sound and movement, top right |

**See-through pictures:** GIPHY puts a dark checked pattern behind its stickers. A dark cat almost vanished on it. So a plain dark tile is not
enough: our dark tile must be clearly lighter than black, and a sticker needs its white edge.

## Gestures (task 32)
| Gesture | Instagram | Ours, from the code | Suggestion |
|---|---|---|---|
| Tap | Opens the item over the full screen | Opens the sticker's page | Same |
| Go on from an open item | **Slide up**, one item at a time | Swipe left or right; up scrolls the page | **Change first.** Slide up for the next sticker, "More like this" behind a button |
| Hold | Blurred quick look with 4 actions. Stays open when the finger lifts | Quick look with Send, Save, Like, More like this, Report | Same |
| Back | Same place in the grid | The place is kept | Same |
| Tap the tab again | Goes to the top and loads new items | Goes to the top | Load new ones too |
| Pull down | Not tried | Loads again | Keep |
| Search field | Scrolls away with the grid | To check on the phone | Let it scroll away |
| Saved items | A button beside the search field | In Mine | Think about it with task 40 |
| Double tap to like | Not tried: it would have liked a post | Not there | Ask the owner |

## Not seen
Pinterest asked to send notifications. That is the owner's choice, so it was left without an answer, and only the grid behind it was measured.
GIPHY's open item, and Instagram's hold-and-slide, were not tried.

## What it means for the two versions
- Version 1 has big and small tiles. Instagram's are all the same size. If "exactly like Instagram" matters most, version 1 should take the
  even grid.
- Version 2's round corners and wider gaps are closer to Pinterest.
- Both versions keep a light tile behind every sticker. The look at GIPHY supports that.
