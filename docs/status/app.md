# The app: what works, what is open

The newest fact wins: correct a line instead of adding one below it. Rules for screens: [DESIGN_RULES.md](../DESIGN_RULES.md).

## Works
**Version 2 of the design, 2 Jan 2027, on the branch `feature/design-v2`, not released.** The plan is [DESIGN_V2.md](../DESIGN_V2.md).
- Black or white pages, mango for the one main action, and a bar that floats. Wider screens add sticker columns.
- Discover starts with circles (Yours, Packs, topics). Browse mixes large stickers and fanned packs with plain rows. Search uses equal tiles. Like, Send and Save stand in the same order on an opened sticker and in the quick look.
- Reply is a tab in the place of Home: their message or a picture of the chat, moods, and the person's own stickers ready to send.
- Mine shows what was used lately and the packs over the collection. Profile has four numbers and one list; Settings is behind the gear.
- Seen on the owner's S24 Ultra: the mixed Browse grid in light and dark, equal tiles in search, a pack opening from the grid, the Packs list, Report in the quick look, and Reply giving suggestions for its built-in example. The update kept 24 saved stickers and 5 packs.
- Checked Discover at 320, 360, 411, 600 and about 840 dp using display settings on the S24 Ultra, plus landscape. The grid now accounts for the screen cutout and system buttons, and a pack's sticker count wraps below its note at 320 dp and 150% text.
- The dark Create sheet keeps a dark navigation bar. Android keeps the app's chosen status and navigation icon colours after rotation and display size changes. Phone checks used the Android debug build. Passed on 2 Jan: the screen tests on the computer, the Android tests, and the check that the iPhone code compiles. No real iPhone build yet.
- Android debug build 523 uses tighter Discover grids, smaller topic circles and lighter pack frames. The S24 Ultra showed Browse in Light and Dark, the pack grid, the related-sticker grid and equal tiles in search. The new layout was seen at 320 dp with 150% text, 360 dp, 600 dp and in landscape. A moving sticker played in the quick look with Reduce motion off, and stood still in the quick look and on its page with Reduce motion on. Report was reachable from the quick look.
- Build 525 brought the compact tiles to Mine and the local pack page. On the S24 Ultra, the collection, search, selection, pack list and opened pack worked in the new layout. Build 526 brought the compact tiles to Reply with a smaller message box and Send below each ready sticker. Phone checks covered the screenshot picker, mood and tone choices, and the example reply. Both tabs were checked in Light and Dark and at 320 dp with 150% text, 600 dp and in landscape.
- Build 527 keeps Mine's Select label on one line at 320 dp with 150% text. The control moves to the next row when it needs room and still opens selection mode on the S24 Ultra.

**The suggested designs, 2 Jan 2027.** From [the drawn options](../design/options-2027-01-01/README.md); the owner said yes to all six. Seen on their S24 Ultra, light and dark:
- Calmer lime and one quiet tile behind every sticker; at night the open tab glows instead of shining. The open tab is a rounded square.
- Every grid is edge to edge with 2 dp between stickers.
- The tabs stay under an opened sticker. Like, Save and Send hang under the picture, or beside it sideways.
- The app opens on Discover, whose first row is "Ready to send". Home is unchanged as a tab.
- Profile shows the number of saved stickers, large, and how many the person made. Both leave out 18+ stickers while 18+ is off, as Mine does.
- Found on the phone and changed: a filter picked from Profile is scrolled into view in Mine, and cards on Settings are lighter than the page at night, not darker.
- Discover while scrolling: 8.7% of 555 frames came late. Not tried on the phone: sideways, TalkBack, a hold to like, playing a sound.
- This phone draws dark text softer than the app asks for (`51524B` instead of `15160F`), icons not. Its system contrast is at the lowest level, which is the likely reason (not confirmed). On lime that leaves 6:1.

**Released from `main`, 1 Jan 2027 (`1e20622`), seen on the owner's phone on 1 and 2 Jan.** From looking at every main screen on the owner's S24 Ultra, light and dark:
- Home: a photo fills its mood circle and a cut-out sits whole inside it; all circles with a moving sticker play. "Ready to send" is two cards side by
  side (four where there is room) with Send under the sticker. Before, Send covered the sticker's words.
- An opened sticker: a tap or a hold likes it, with a heart over it; only the heart button takes a like away. One with a sound plays it on a tap.
  "Add to WhatsApp" stands under the sticker, Report is alone in the ⋮ menu, and "Tags" is a word on the "More like this" line.
- The quick look's menu floats on the picture. Mine has "Made by you" and "From Discover" as filters instead of a line under every sticker.
- Profile shows packs and likes once. Back from a search puts the keyboard and the cursor away together.
Passed GitHub's full Android and iPhone runs (`1e20622`) and was looked at in pictures drawn on the computer, from 320 dp wide to sideways. On the phone Home scrolled smoothly (2.9% of 454 frames late).

**Local mobile UX branch, pending phone review:** Home keeps search, mood circles and Ready to Send. The row now includes small libraries and prioritizes moving stickers. Mine holds the library and packs, while Reply to a chat stays in Create and Profile. Tapping the Profile picture opens the editor. On 1 Jan, after the owner's rule change, the sticker source was taken off every screen (the open-sticker page, the pack page, the Discover wall quick-look and the month picture); the "Profile" and "Mine" screen headings were dropped; Home's search Back no longer leaves the app; and the dead "Back to Discover" control was removed. Tested on the computer only (shared JVM + Android tests green, debug APK built); not yet seen on a phone.

**On the review branch, not released, 30 Dec.** What of it was seen on the owner's phone stands under "Seen on the owner's S24".
- One small mark on a tile stands for motion, sound or both. Tapping the Discover tab again goes to the top and fetches new stickers.
- A sticker made in the maker, still or moving, shows "Edit sticker" in Mine. Saving makes a new sticker; the first one stays. It doesn't work
  for stickers made before this build, and what is kept for editing (the photo too) goes into a full backup file, never into a pack file or the online backup.
  Of a video only the chosen part is kept, without words and without its sound (at most 1.5 MB); a small GIF is kept whole, so another part of it can be chosen later.
  A moving sticker's sound goes along to the new one, cut to the new part.
- A sticker's words can be written in four fonts (Bold, Book, Handwriting, Typewriter). On Android a moving sticker's words can now
  also go to the top or bottom and have a size and a style, as on iPhone, and they show on the picture before the sticker is made.
- A sticker's words can be dragged to any spot and pinched to a size in the photo, text and moving makers, on both phones. A drag moves what it
  starts on, the words or the photo; Top and Bottom put the words back. The words stop at WhatsApp's margin.
- Draw in the photo and text makers, on both phones: eight colours, a thickness, one line per Undo, kept for "Edit sticker".
- "Cut out by hand" in the photo maker, on both phones: a line drawn around part of the photo, for when the automatic cut-out misses.
- Emoji in the photo and text makers, on both phones: up to 12, each dragged and pinched by itself, kept for "Edit sticker".
- "Video / GIF" on Android takes a GIF or a moving WebP too, as on iPhone, and keeps its own frame times. Before, it offered only videos.
- Leaving a half-made sticker for another app and tapping StickerDock's icon goes back to it (Android). Before, the sticker was lost.
- A second line of words in the photo and text makers, on both phones: across from the first, in the same style and font, dragged and sized by itself.
- Draw, emoji, a second line, Undo and Redo in the moving sticker maker too, on both phones. What is put on the clip is on every frame.
- A sticker left half-made can be kept as a draft (photo and text makers, both phones). Make a sticker then offers "Carry on with your draft". There is
  room for one, it stays on the phone, and it goes once the sticker is saved or the draft is discarded.
- Discover has a "New today" row: what was published in the last 24 hours, newest first. It is left out while there are fewer than three.
- The picture stays in sight above the controls in both makers, and gets smaller on a low screen or with the keyboard open.
- A second photo on a photo sticker, on both phones: over the first and under the words, dragged and sized by itself, whole with a white edge or
  without its background. It is kept with the sticker, so "Edit sticker" and a backup file have it too.
- The packs a search found can be sorted: best match, newest, most stickers.
- "Your month in stickers", on both phones: how many stickers were used and saved in a month, how often, the busiest day and the five used most,
  with a picture to share the size of a status. It opens from Profile, and Home shows last month's card on the first seven days. All of it is counted on
  the phone. The picture never has an 18+ sticker; a Discover sticker that has been taken down or can't be fetched is left off it (the source is no longer shown, after the 1 Jan rule change). Uses are counted by day from this build on: before
  it only a sticker's last use was kept, so an older month says how many stickers, not how often.
- A report gets a number (both phones): it is shown with a copy button and the time an answer comes by. "My reports" in Settings lists them with what
  became of each. Only tested on the computer, 31 Dec (513 shared and 59 Android tests, 0 failed; the debug APK was built and the iPhone code compiles): no report was sent to the live system. The live database answers the status call. The answer by
  email is built but hidden until the database sends mails.
- "Not for me" on a Discover pack (its page's menu, or a long press on its row) takes it out of Discover's lists on this phone, with Undo.
  A search still finds it, and its page offers "Show this pack again".

**Review branch, tasks 38, 36 and 37, 29 Dec.** The Android debug build was installed over the existing app on the owner's S24.
In landscape, live Discover showed a With sound strip near the top. Its stickers showed separate motion and speaker badges.
Quick look showed Listen, Add voice and Report. Android reported playback starting for a 1.5-second sound effect.
The compact Profile showed its existing photo, library counts and shortcuts. Settings showed ZIP backup and restore.
The default illustration and the four-tap recording flow still need a phone check with test data. The owner needs to try
saving a Discover sound sticker and playing it in WhatsApp. See [feature visibility](not-ready.md) for the entries held back in this build.
[App CI](https://github.com/dvajjala-ui/stickerdock-app/actions/runs/52364437108) passed the shared JVM and Android tests,
SQLDelight migration check and debug APK build for `78c01c4`. A read-only live catalogue query on 29 Dec returned 16
general stickers with sound and 3 general packs containing sound, using the same filters as the app.

**Discover sound downloads, 28 Dec.** The [release build](https://github.com/dvajjala-ui/stickerdock-app/actions/runs/52162719734)
for commit `727109c` passed. On the owner's S24, live Discover opened and a sticker in the owner's library showed Play,
Record again, Pick a file and Remove. The Discover-to-WhatsApp path still needs a phone check: save a sticker with sound,
add its pack, then have the owner tap the sticker in a chat.

**Sound stickers, 27 Dec** ([research and plan](../research/whatsapp-sound-stickers.md)). A sticker can have one sound of up to 10 seconds:
the sound of the video it is made from, a recording, or a file. It goes to WhatsApp with its pack and into backup and pack files.
- On the owner's S24, in a test app: sounds were made from a stereo video, an `.m4a` and an `.opus`; a silent file was refused; a pack with
  sounds passed the checks WhatsApp's sample app makes; a changed sound replaced the old file.
- Same phone, same day: the first test pack (6 moving stickers with sound) was opened from its pack file and passed the same checks. A pack file
  made from it held the same pictures and sounds. Two more packs with sounds, of 10 and 6, passed too.
- Only tested on the computer: storing, merging copies, the upgrade of an older library, the sound card, what the iPhone hands to WhatsApp.
- **It works in WhatsApp:** on 27 Dec the owner added the test pack on the S24 (WhatsApp 2.26.49.97), tapped a sticker in a chat, and its sound played.
- Not tried on a phone: recording, the video switch, and whether a changed sound reaches a pack that was already added.
- Open: making sounds on iPhone; sounds in the cloud backup, in the second WhatsApp and from other sticker apps.
  The speaker mark is in the task 38 review build.
  Android 9 can't make sounds. A single sticker sent without a pack has no sound: WhatsApp takes none that way.

- The mobile UX pass separates browse and search positions in Discover, keeps tab state across detail pages, and
  shows whether a Discover sticker is in Saved. Home has named Send actions, and Mine has a visible Select action.
- Active imports can be reopened from other tabs. Create also opens sticker files and ZIPs. The maker keeps Save
  in view and groups extra styles. Settings groups Library and Help separately. These changes still need a device pass.
- Settings opens “How it works” and shows the space used by stickers in Mine. “Delete for good” removes a sticker
  from the library and its packs after confirmation. Future imports on this device skip exact copies of its stored WebP.
- Discover checks the catalogue checksum before saving, sharing or restoring a download. Search keeps the selected
  category and motion filters. The 18+ lane uses the sticker rating, and general Discover lists stay general after opt-in.
- 26 Dec, the [split Android workflow](https://github.com/dvajjala-ui/stickerdock-app/actions/runs/51974801726) passed the JVM and Android tests, schema migration check and debug APK build.
**Seen on the owner's S24:**
- 24 Dec: the new Home and Discover with the live catalogue. Big stickers play; of 880 frames drawn while scrolling, 9.6% came late. A hold opens the
  preview with Send, Save, Like, More like this and Report.
- 30 Dec (S24 Ultra, unreleased build): a text sticker with emoji was made, saved, and opened again with "Edit sticker"; the changed copy was saved and
  the first one stayed. Dragging words and emoji, one Undo for one drag, the red brush and the handwriting font. Discover loads with the small marks.
- 30 Dec, same phone, with drawn test pictures: a face cut out by hand, saved with its white outline and opened again with "Edit sticker"; a caption
  dragged on a video and in the same place in the finished preview; "Not for me" and its Undo; a search's packs in all three orders; the app's icon going
  back to an open maker with the sticker still there; a pack link from outside opening the app once.
- 30 Dec, evening, same phone: a drawn GIF picked, previewed and saved as a moving sticker; a second line added to a text sticker, dragged, saved and
  opened again; the keyboard staying away after a sort order was picked. GitHub's Android and iPhone runs passed for `36e01de`.
- 30 Dec, night, same phone: a line drawn on a drawn GIF, an emoji, a caption and a second line, the emoji dragged, and all of it in the same place in
  the finished preview.
- 31 Dec, same phone: the "New today" row with live stickers; the picture staying in sight while the maker scrolls and getting smaller above the
  keyboard; a second photo added, dragged and cut out; the cursor going into the new second line by itself; a draft kept with both photos and both
  lines and carried on with; the still picture of a GIF exactly as large as the finished sticker. Background removal said "Try again" while Google's part
  was still loading; it now waits, which is not yet seen on the phone.
- 31 Dec, later, same phone, build `36ec423`: a moving sticker from a drawn GIF opened again with "Edit sticker", its words and chosen part as they
  were, and saved with another style beside the first; a drawn video saved with its sound and opened again with "Keep its sound"; the maker
  scrolling at the very edge. Trimmed from 2.0 to 1.5 s in a second edit, its sound became 1.5 s too.
- 31 Dec, 10:00, same phone, build `3f4485b`: the library went over to the new database with all its stickers and packs; "Your month in stickers" with
  nothing used, then with one test sticker; the shared picture, 1080 x 1920 and painted to its edges. "Share" to another app was never counted as a use on
  Android, unlike "Send" and the iPhone; it is now. Not yet seen on a phone: Home's card (from 1 January), and a picture with moving or Discover stickers.
  GitHub's Android and iPhone runs passed for `3f4485b`.
- 24 Dec: a ZIP saved from Telegram with 34 files (22 WebM, 8 `.tgs`, 4 WebP) came in whole, see-through edges clean. Stopped and killed half-way,
  it went on by itself and brought nothing in twice.
- 23 Dec: people without a name send stickers in; two of theirs reached the public catalogue with the right credit. The same person continues
  after a restart.
- 23 Dec: a pack download goes on after leaving the page. The tabs stand at the left when the phone is held sideways.
- 12 Dec: Profile with photo, counts, likes and vault; a long press in Mine picks several.
- 9 Dec: a tap opens, a hold shares; the steps for removing a pack from WhatsApp.
- 7 Dec: packs are offered to WhatsApp, and its own "Add" page opens with all stickers.
- 5 Nov: 1,571 real sticker files became one library of 791. The sticker keyboard puts a sticker into a text field as a sticker, also in the second
  WhatsApp's profile. Background removal from a photo.

**Tests, 25 Dec:** 397 shared and 57 Android tests, 0 failed. They cover what no phone has shown yet: six maker screen sizes, likes on several phones,
rankings, "For you", pack history, film packs, smoother long animations, moving stickers and `.tgs` files on iPhone.

**iPhone:** the app builds on a Mac and its simulator tests pass (GitHub run 51533732577, 24 Dec). The code of 25 Dec compiles on the PC. Nothing has
been seen on a real iPhone.

## See it on a phone
- **New UX pass:** return from a Discover result with the same search and filters, open import progress from another
  tab, and verify the Home actions and maker footer with a narrow screen, landscape, and screen readers.
- **iPhone, all of it.** First: does WhatsApp take a sticker pasted from our keyboard as a sticker or as a photo, still and moving? Then Apple's
  cut-out, the file picker and sending a sticker in. The full list is in [IOS.md](../IOS.md). Needs an Apple Developer account (owner).
- **A report from start to end:** send one from the phone, see its number, find the same number in the admin, answer it, and read the answer in "My reports".
- **New on 30 Dec, tested only on computers so far:** a backup that keeps edits, a sticker saved with only emoji on it, and a second photo
  in a saved sticker.
- **New since 23 Dec:** rankings and "Top this week", "For you", likes on two phones, pack history by month, film packs, smoother long animations.
- **Android:** adding a pack from the new screens, Send from Home's big row and from the preview, the 18+ blur in the wall, no network, TalkBack,
  "Your stickers" with uploads in it, the maker held sideways, saving to the gallery on Android 9, dark mode, tablets.
- **In a real chat, with the owner there:** a keyboard sticker and moving stickers, in WhatsApp and in Business.
- Reply finder from a shared screenshot; "Tidy packs"; merging packs; the weekly summary; a ZIP near the 300 MB limit.
- **No real phone on Android 9 to 12** has run the app; only saving to the gallery on Android 9 was tried. **Adding a pack to WhatsApp Business**
  has never been done on a phone (Business is named only for the keyboard and for moving stickers in a chat).
- The checklist for a whole pass is [TEST_MATRIX.md](../TEST_MATRIX.md).

## Known faults
- Android restores touch-up edits if the system restores the open maker screen. The brush's Undo and Redo history starts
  over after restoration. A moving sticker can't be kept as a draft.
- iPhone: WebM video stickers are left out (and counted), and links shared from other apps don't arrive.
- `DiscoverFlowTest.aRelatedPackOpens...` can pass its 60 s limit on a busy computer. Run it alone before believing it.
- Seen on 8 Dec and not looked at again: an empty fifth thumbnail, a faint outline, a 4 px gap above photo
  stickers, stickers without words read out as "Sticker".

## Needed before a public store release
- Google and Apple ask this of an app where people upload: rules to accept before the first upload, deleting your account and data in the
  app and on the web, blocking a person. None is built.
- The `.aab` build, pictures and forms ([PLAY_STORE_LAUNCH.md](../PLAY_STORE_LAUNCH.md)). The signing key, once, and a copy of it in a safe place (owner).
- **Legal and store, owner:** no complaints officer is named and the Indian data-protection duties (from 13 May 2027) are not met; Google wants a
  neutral age question (ours is a button "I'm 18 or older"); a personal Play account made after 13 Nov 2023 needs a 14-day closed test with 12
  testers; a lawyer and Google's rules before release, and which swear words the store build may show.
- Once the signing key is set, the download changes from the preview app (`app.stickerdock.dev`) to the real one, which installs beside it; people
  with the preview carry their library over with a backup file.

## Wanted, not built
- New-pack notifications: the switch exists, nothing is sent. Hindi as the app's language.
- A summary by year with a picture to share (the one by month is on the review branch) ([research/usage-insights-and-wrapped.md](../research/usage-insights-and-wrapped.md)).
- Short pack codes, sorting the stickers a search found (they come page by page, so the backend must do it), a page per source (looked at on 30 Dec: about nine in ten stickers come from two sites, so it would only repeat Discover), round category pictures,
  `https` links that open the app ([research/stickerly-live-tour.md](../research/stickerly-live-tour.md), P1 and P2).
- In the maker: editing a sticker again after restoring the online backup. The automatic cut-out is a
  switch that starts off. Only pack codes can be copied,
  not a pack's web link.
- The private Sticker.ly reference (`tools/stickerly_ref.py`) is not written, and could settle why Sticker.ly gives our app no packs (owner).
- The owner asked whether the app could support a cause (TODO 18); which cause and partner is open.
- Reply finder: say if the chat is with friends, family or work.

## Waits for the owner
- Import a pack by its Sticker.ly share link: is that fine with their terms? WhatsApp's own folder holds only stickers that went through a chat.
- The second WhatsApp (Dual Messenger) is **frozen** (owner, 28 Dec 2026): the phone already runs two WhatsApp accounts in one app (Samsung Dual
  Messenger / WhatsApp's own linked accounts), so our own second-WhatsApp work is on hold and not developed further. What was built (setting it up
  without a computer) never ran on a phone and stays as-is.
