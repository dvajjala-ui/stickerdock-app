# Phone review — voice stickers, readiness gating, profile avatars

**Date:** 29 Dec 2026
**Device:** Galaxy S24 Ultra (SM-S928B), Android. Installed review build
`app.stickerdock.dev`, versionName `2.0.0-dev1-debug`.
**Code under test:** the integration of owner tasks 36, 37 and 38 (branch
`integration/task-38`). This is the build on the phone; it is **not** on `main`.
**Live Discover:** the real catalogue (Supabase), not a pretend one.

This records what was checked on a real phone. See
[`not-ready.md`](not-ready.md) for the feature-by-feature hide list and
[`app.md`](app.md) for the overall state.

## Summary

| Task | What it is | Result on the phone |
|---|---|---|
| 38 | Voice stickers in Discover + quick voice editing | ✅ Works — row, badges, Listen, Add voice, credit, and Save (plain **and** sound) |
| 36 | Hide features that are not ready | ✅ Gated — confirmed hidden on Profile, Settings, WhatsApp and Home |
| 37 | Illustrated profile avatars | ✅ Correct — drawn avatar only when there is no photo (owner has one, so none shown) |

## Task 38 — voice stickers

On a sound sticker's page (example: **PURANE DIN**, a moving sticker with
sound):

- A **"With sound" row** appears in Discover, and tiles carry a **speaker
  badge** alongside the motion badge.
- The page offers **"Listen · 3.6 s"** (tap to hear) and **"Add voice"**
  (Record / Pick a video / Pick a sound, with the rights-aware note
  *"Up to 10 seconds. Use only sounds you made or may use."*).
- Plain-words explanation: *"WhatsApp plays the sound from a pack. Send alone
  leaves it out."*
- Source credit (**Source: Pinterest · Open**) and **Report this sticker** are
  both present.

![Sound sticker page with Listen, Add voice and the Saved confirmation](phone-review/sound-sticker-saved.png)

**Save from Discover works** for both a plain sticker and a sound sticker. The
button shows a **"Saved" snackbar with Undo** and flips to **"Saved"**:

![Plain sticker saved from Discover](phone-review/plain-sticker-saved.png)

Both saved stickers land in **Mine**, and the sound sticker keeps its **sound
badge** — i.e. the sound is attached on save:

![Saved stickers in Mine, PURANE DIN keeping its sound badge](phone-review/saves-landed-in-mine.png)

> **Note on a false alarm.** An earlier pass reported Save as a no-op. That was
> a test error: the automated taps were landing ~190 px below the Save button,
> in the gap above the system navigation bar, so the button was never pressed.
> With the correct position, Save works as shown above. No code change was
> needed. `DiscoverFlowTest` (quick-look Save) also passes on CI.

## Task 36 — hide what is not ready

Confirmed **hidden** on the device:

- **Profile:** no "Your sticker twins", no "Pack history by month".
- **Settings:** no Sync / online backup (only ZIP back up & restore), no weekly
  digest switch.
- **WhatsApp screen:** no second-WhatsApp **setup** flow (second WhatsApp is
  informational only; its setup is frozen — see the team decision of 28 Dec).
- **Home:** no "Your sticker week" card.

Still available, as intended: Reply to a chat, For you / Top this week, Words on
stickers, Add to WhatsApp Business, ZIP backup & restore, Voice on a sticker.

Minor copy nit (not a broken flow): in Settings the "WhatsApp and Business" row
subtitle still reads "including a second WhatsApp", although the second-WhatsApp
setup is hidden.

## Task 37 — illustrated profile avatars

The drawn default avatar shows only when there is no profile photo. The owner
has a photo set, so the drawn avatar correctly does not appear. The owner's
photo was not changed.

## Still needs the owner

- **Hear it in WhatsApp:** add a saved sound pack to WhatsApp and tap the
  sticker in a chat to confirm the sound plays. (Not done here — this session
  does not open chats.)
- **Record a voice:** the Add-voice "Record" flow captures room audio, so the
  real recording test is the owner's.
- **Release decision:** tasks 36/37/38 are coded on `integration/task-38` and
  verified on the phone, but **nothing is merged to `main`**. Merging the
  feature code is a release and waits on the owner's yes.

## Tested on phone vs computer

Everything above was seen on the real Galaxy S24 Ultra, except the actual sound
playback inside WhatsApp and the microphone recording, which are left to the
owner (they involve WhatsApp chats and live audio).
