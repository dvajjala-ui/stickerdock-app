# Sound stickers in WhatsApp: research and plan (27 Dec 2026)

People call them voice stickers. WhatsApp's name is sound stickers: a normal sticker, still or moving, with up to 10 seconds of sound.

**In short:** this is out of beta, and since 10 Dec 2026 any sticker app may put sounds in its packs. The app side is built
([status/app.md](../status/app.md)). Sounds in Discover are planned below, not built.

## What is known
| Fact | Source |
|---|---|
| Sticker apps can add a sound to any sticker in a pack since 10 Dec 2026. People add the pack the same way as before | [WhatsApp's wiki](https://github.com/WhatsApp/stickers/wiki/Sticker-Sounds) |
| Needs WhatsApp 2.26.48.10 (Android) or 2.26.48.23 (iPhone). Older ones add the pack without sounds | Same |
| WhatsApp's own maker reached testers on 25 Nov. On 11 Dec it was still being switched on, account by account | [WABetaInfo](https://wabetainfo.com/whatsapp-is-rolling-out-new-sound-sticker-messages-on-android/), [Android Headlines](https://www.androidheadlines.com/2026/12/whatsapp-sound-stickers-are-here-and-your-group-chats-are-about-to-get-louder.html) |
| WhatsApp's own maker: sticker keyboard, "Create sticker", pick a video, then the sound button at the top: the video's own sound, a ready-made one, a file or a recording. It is switched on account by account, so the same version may not show it on every phone | WABetaInfo; [Hangout Bridges](https://hangout-bridges.com/whatsapp-sound-stickers-how-to-make/), which also reports WhatsApp saying on 9 Dec that everybody can make them now |
| In a chat the sticker is silent and shows a small sound icon. A tap plays it, three times at most | WABetaInfo |
| Reported as missing from WhatsApp Web and desktop on 4 Dec | [iGeeksBlog](https://www.igeeksblog.com/whatsapp-sound-stickers-iphone-android/) |

**Not known:** whether a sound survives forwarding or saving as a favourite; whether an account without WhatsApp's own maker can already play sounds from
packs; whether Sticker.ly has it. On 8 Dec Sticker.ly told its users that it had no sound
([stickerly-live-tour.md](stickerly-live-tour.md), 6.2), two days before WhatsApp opened it.

## WhatsApp's rules for a sound
From the READMEs for [Android](https://github.com/WhatsApp/stickers/blob/main/Android/README.md#sticker-sounds) and
[iPhone](https://github.com/WhatsApp/stickers/blob/main/iOS/README.md#sticker-sounds).

- Opus in an Ogg file (`.opus`), or AAC in an MP4 file (`.m4a`). Opus works the same on both phones; `.m4a` can stay silent on iPhones before 2.26.49.
- At most 10 seconds and 256 KB; 100 KB or less is advised. Ten seconds of ours are about 40 KB.
- No gaps in the time line of an `.opus`, no edit list in an `.m4a`.
- **One bad sound and WhatsApp refuses the whole pack.** So the app checks a sound before it is stored, and the pack again before it is offered.
- Android: a column `sticker_sound_file_name`, and the file at `stickers_asset/<pack>/<name>`. iPhone: `sound_data` beside `image_data`.
- The pack's version has to go up when only a sound changes.
- "Only use sounds you created or have the rights to use."

## What this means for us
- **The chance:** a sticker that talks is new to nearly everybody, and Hinglish voice lines are what we already write as captions. Being early matters
  more than having many.
- **A sound travels only with a pack.** Sending one sticker from our app or keyboard sends a picture without its sound. So sounds push people towards
  "Add to WhatsApp", and the screens have to say it.
- **The picture must work alone.** Sounds start silent and older phones never play them.

## What may not be done
- **No film lines, songs or actors' voices.** Indian courts protect a person's voice and catchphrases
  ([film and song research](https://github.com/dvajjala-ui/stickerdock-factory/blob/main/docs/research/image-metadata-movies-and-songs.md)). This holds for copied voices made by AI too.
- **The content rules count for sound as for pictures.** No sex sounds. Strong gaali only in 18+. No child's voice beside adult text.
- A voice made by AI that could pass for a real person needs a label under India's rules of Feb 2026
  ([audience research](https://github.com/dvajjala-ui/stickerdock-main/blob/main/docs/research/audience-genz-genalpha-india.md)).
- What a person makes on their own phone is theirs. The app says to use only sounds they made or may use.

## Plan, by service
In this order. Each step is useful without the next one.

| | Service | What | State |
|---|---|---|---|
| 1 | App | Keep a video's sound, record, pick a file, play, remove; hand it to WhatsApp; keep it in backup files | Android built. iPhone hands sounds over but can't make them yet |
| 2 | App | Look at it on a phone with a new WhatsApp, in a real chat, with the owner there | Done 27 Dec: the owner tapped one in a chat and the sound played |
| 2a | App | **Small test pack, "Chai Bolta Hai"**: 10 stickers of a talking chai glass, drawn by us, its mouth moves with the sound | Made 27 Dec, see below |
| 3 | Owner | **Pilot: 10 stickers with the owner's or a friend's own voice**, made in the app, shared as a pack file. See whether people play them | Next: record the ten lines of the test pack |
| 4 | Database | `sound_path`, `sound_sha256`, `sound_ms` on a published sticker, `sound_count` on a pack; first in `contracts/catalogue.json`. A sound has its own yes or no, and a takedown removes it with the sticker | After the pilot |
| 5 | Admin | Hear a sound and approve or refuse it. No sound goes public unheard at first | With 4 |
| 6 | App, website | A small speaker on stickers with sound, tap to hear, a "With sound" row in Discover; saving a pack brings its sounds | After 4 |
| 7 | Factory | Voice lines for its own captions, in one or two house voices. Before that: which voice service, its price, its licence for publishing, its Hinglish, and an automatic check that writes down what is said | After 6 |
| 8 | App | Make sounds on iPhone; sounds in the cloud backup, in the second WhatsApp and in packs taken over from other sticker apps | Any time after 2 |

**Go on after the pilot if** people tap the sounds and ask for more. WhatsApp tells no app how often a sound was played, so ask the testers.

## The test pack
"Arre yaar!", "Chai?", "Bas kar bhai", "Kal pakka", "Salary aa gayi!", "Haan haan, samajh gaya", "Good morning ji", "Meeting mein hoon",
"Kahan ho?", "Sorry na". One to four seconds each, 4 to 12 KB of sound, 170 to 380 KB of picture. The first six also exist as a pack of their own. Everything is ours except the voice: that is this PC's Windows voice (Ravi), made higher. **It is a stand-in and may not be published**:
whether Microsoft allows that has not been checked. The effects (till, sparkle, puff) are made from plain tones.

It sits on the owner's PC in `work/sound-pilot` of the old repository, not in Git: `make.py` draws and mixes everything. Put a real recording in place of
`voice/<name>.wav` and run it again: the mouth and the length follow the new voice.

Two questions for the owner. Is this better than a still sticker with a sound? And does a drawn, moving character fit our rule that moving stickers
come from real clips? The rule was written about still pictures that were made to move.

**Second test pack, "Chai Reactions"** (27 Dec): the same glass with six real recordings, "Joke tha yaar" (joke drums), "Koi hai?" (crickets), "Horn OK please"
(truck horn), "Ha ha ha!", "Uth ja bhai" (rooster), "Pet full" (burp). It passed the app's check on the S24.

## Where free sounds come from
- **[BigSoundBank](https://bigsoundbank.com/licenses.html)**, recorded by Joseph Sardin. CC0: may be changed and published, no credit needed. Used here: numbers 0433,
  1470, 2721, 0490, 0283, 0242. **Look at the page of each sound**: the Wilhelm scream (0477) lacks the CC0 note the others carry, and it is a film actor's
  voice, so it was left out. So were all recordings of children.
- Wikimedia Commons has some too, each file with a licence of its own. CC BY needs a credit, which WhatsApp has no place for.
- Sound from meme videos belongs to whoever made it, also when everybody uses it. Not for us.

## First ideas for the pilot
Own words, own voice, two to three seconds: "Arre yaar!", "Chai?", "Bas kar bhai", "Good morning ji" (sung badly), "Kal pakka", "Haan haan, samajh gaya",
"Salary aa gayi!", "Meeting mein hoon" (whispered), "Kahan ho?" (long), a fake sad violin made with the mouth.
