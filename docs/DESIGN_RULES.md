# Design rules of the app

What the owner decided and what research settled. Screens may change; these stay. Colours, sizes and fonts are in the app's `Theme.kt`.

## What every screen serves
- **The owner's test:** "a 6th-standard kid who can navigate and use it fast". Find a sticker and send it in the fewest taps.
- **Send first, packs second.** Sending one sticker never needs a pack. Saving one never asks for a name or a pack.
- **Nothing stands before sending or adding to WhatsApp:** no login, advert, payment or check. No watermark on anybody's sticker.
- **People never see how it works inside:** no file names, codes, statuses, recipes or internal names. They see the picture, a short caption and
  the actions.
- **Nothing is claimed that we can't know.** Numbers are real or absent. "Trending" needs real data. We never say "Sent to WhatsApp".

## The screens
- Four tabs (Discover, Reply, Mine, Profile) with Create in the middle. They stay under an opened sticker. The app opens on Discover.
- **Discover:** starts with round pictures: the person's own stickers, packs, then topics. A tap chooses, a second tap goes back. The wall mixes
  sizes (owner, 2 Jan 2027): a big sticker, then a pack held like a hand of cards, each time on the other side, with a plain row between.
  A search keeps equal tiles, which are quicker to compare.
- **Reply:** one box for their message or a picture of the chat, then moods, then the person's own stickers ready to send. Moving stickers lead.
- **Mine:** used lately, packs, then everything. Stickers or packs and what narrows them stand in one row, as on Discover.
- **A pack** shows its first five real stickers and its one action. With fewer, the rest stays empty: no grey boxes.
- **A tap opens a sticker, a hold is a shortcut** (Discover: preview with named actions; Mine: pick several; elsewhere: share). Tapping reaches it all.
- **On an opened sticker, a tap or a hold likes it** and only the heart takes a like away. One with a sound plays it on a tap. Send is right below.
- **Sticker tiles** are at least 92 dp in the supported widths. Discover keeps 3 dp between tiles and 6 dp at the sides. The library keeps its 6 dp gap.
  Tiles are equal except for the big places on Discover. Wider screens make room for more columns.
- **Mango marks the one main action** on a screen and what is chosen, nothing else. The pages are black or white; the stickers bring the colour.
- **Like, Send, Save** stand in that order wherever a sticker is opened.
- **A sticker carries no words about itself:** no source, no name under it, no label. Where it came from is a filter in Mine.
- **Nothing covers a sticker's words.** Buttons stand under the picture, not on it.
- On a pack's page the action is Remove, so a sticker is never deleted from the library by mistake. Deleting can be undone.
- A pack needs three stickers for WhatsApp. A smaller one is filled with the person's own stickers, and we say so. Never invisible ones.
- A banner that somebody closed does not come back.
- First run: at most two short pages, every step can be skipped, and nothing blocks the way to Discover.

## Words
- Sentence case. Buttons have 1 to 3 words and start with a verb. No long dashes (`PlainAppTextTest` checks this).
- Say what happened ("Added to WhatsApp", not "Success!"). An error says what to do ("No internet. Try again.").
- No dead ends: an empty screen has one friendly line and the next step.
- Ask for a permission only when a feature needs it, with one line that says why.
- Easy words that also suit people who mostly speak Hinglish. Not these: pivotal, vibrant, robust, showcase, enhance, leverage, seamless, unlock, elevate,
  effortless, magical.

## Size, reach and movement
- Touch targets at least 48 dp (44 pt on iPhone), with 8 dp between them. Main actions sit in the lower half: about half of all people use one hand.
- Text sizes in `sp`. Contrast at least 4.5:1 for text and 3:1 for large text and icons. TalkBack and VoiceOver can name everything.
- On another screen size the tiles move to new rows; the whole page is never just scaled.
- Movement is short, can be interrupted, and means something. With Reduce motion on, pictures stand still.
- Violet means AI and "picked for you", nothing else.

## Never
- A notification nobody asked for. When somebody turns them on, the lock screen shows no chat and nothing 18+.
- Another app's name, logo, icons, drawings, colours or words. We learn from structure and patterns only. Compare with the Play Store version;
  never install a cracked build on the owner's phone.

## 18+
- Turning 18+ off is one tap. Signing out, once the app has it, turns it off too.

## Private things
- **The vault stays on the phone.** Nothing in it reaches Discover, sync, cloud backup, history, suggestions, notifications or sharing. It leaves
  the phone only in a backup file the person makes with it.
- **Reply:** the screenshot and its text live in that screen's memory only; not in backups, logs or crash reports. The person picks the line to
  answer; the app may guess it only when the layout is clear. A sticker is sent only by the person's own tap.
- "For you" is worked out on the phone. Similar stickers lead to stickers, never to people.
- A yearly or weekly summary leaves out the vault, hides 18+ when it is off, and shows a rank or count only when enough people are behind it.
- The key for setting up a second WhatsApp stays in memory. It is never stored or logged.

Longer reasons and sources: [research/ux-review-2026-12-09.md](research/ux-review-2026-12-09.md),
[research/ux-study-2026-12-24.md](research/ux-study-2026-12-24.md) and [research/stickerly-live-tour.md](research/stickerly-live-tour.md).
