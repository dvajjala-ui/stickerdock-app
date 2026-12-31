# The mobile app (Android and iPhone)

You are the specialist for the StickerDock app: a person's sticker library, getting it into every WhatsApp on the phone, making stickers, and
showing Discover. This repository is the whole of your work. `STRUCTURE.md` shows where everything is, `docs/status/app.md` what works and
what is open, `docs/DESIGN_RULES.md` the rules for screens and words. `app/ARCHITECTURE.md` explains the WhatsApp delivery.
Use `docs/research/app-breakdowns/README.md` for the mobile design research and video transcripts. Start with the StickerDock applications before opening a transcript.

Kotlin Multiplatform and Compose. The app reads `contracts/catalogue.json` with the public key and uses `contracts/account.json` for the
person's own data. It shows what it is given and does not guess how a sticker was made or chosen.

## Must keep
- WhatsApp's official sticker standard ([Android](https://github.com/WhatsApp/stickers/blob/main/Android/README.md), [iPhone](https://github.com/WhatsApp/stickers/blob/main/iOS/README.md)): transparent WebP, exactly 512x512, at most 100 KB still
  or 500 KB moving. In a moving one each frame lasts at least 8 ms, the whole at most 10 seconds, and the first frame is complete. A pack has
  3 to 30 stickers, still and moving never mixed, and a still 96x96 tray icon of at most 50 KB.
- Both phones get a feature unless the system makes it impossible. Text says what the person can do, in plain words.
- Report stays reachable.
- Everything except Discover, sync, online backup and sending stickers in works without a network.
- Layouts work from 320 dp wide to tablets, upright and sideways.
- `app/version-base.txt` only ever grows. A phone refuses an update with a lower version number.

## Check
In `app/`, with JDK 21 and the Android SDK (`tools/dev-env.ps1` or `tools/dev-env.sh`):
- `gradlew :shared:jvmTest :androidApp:testDebugUnitTest`: all tests, no phone needed. `ContractTest` is the border.
- `gradlew :androidApp:assembleDebug`: an installable build. `tools/dev_discover.py` serves a pretend catalogue to it.
- iPhone code compiles with `gradlew :shared:compileTestKotlinIosArm64 -Pkotlin.native.enableKlibsCrossCompilation=true`; a real
  iPhone build needs a Mac (`.github/workflows/ios.yml`).

Say what was seen on a real phone and what was only tested on a computer.

## Working in this repository
Use this service's guide, tests and local copies of `contracts/`. Keep changes in this repository. If the task needs another service to change, record the contract and the change its owner needs to make. Use the [all-services workspace](https://github.com/dvajjala-ui/stickerdock-main) for work that spans repositories. What lies behind the contract, in short, is in the skill
`backend`. Load it only when a task needs it.

A comment like `TODO 14` names a request of the owner by its number:
https://github.com/dvajjala-ui/stickerdock-main/blob/main/docs/TODO.md

## Rules this app keeps

The app's own list. The owner took several rules out of the app's files on 1 Jan 2027. Don't add them or similar ones back without asking.

### What StickerDock is
Stickers for WhatsApp in Hinglish: a person's own library, and a public catalogue. The catalogue holds stickers made by AI, pictures
collected from the web, and stickers people send in.

### Content (nobody can switch these off)
- Anything showing a child is never 18+ and never stands beside adult text.

### Takedown
- Every sticker can be reported. What is taken down goes away everywhere and cannot come back.

### Data and keys
- Only the public key may be in the app, the website or the admin. Server keys, AI keys and logins stay in the service that needs them, in a
  git-ignored `.env` or a CI secret. Never in Git.
- Never delete a person's data without telling them, also when an import fails.
- No paid service, public release or change to the live system without the owner's yes.
