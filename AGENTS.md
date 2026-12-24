# The app (Android and iPhone)

**Job:** the person's sticker library, getting it into every WhatsApp on the phone, making stickers, and showing Discover.
**Knows the rest only through** `contracts/catalogue.json` and `contracts/account.json`. It reads published stickers with the public
key. How they were collected, made or chosen is not the app's business, and it must not guess from it.

## Where things are
Kotlin Multiplatform and Compose. `app/ARCHITECTURE.md` explains the parts and the WhatsApp delivery.
- `app/shared/src/commonMain`: both phones. `ui/` screens, `library/` the local database, `discover/` the catalogue, `sync/` likes and
  backup, `creator/` sending stickers in, `create/` making them, `core/` WebP and WhatsApp's rules.
- `app/androidApp`: WhatsApp provider, keyboard, second WhatsApp, Android's own create screens. `app/iosApp`: the iPhone shell.

## What is behind the contract
A hosted Supabase project: Postgres read over HTTPS, anonymous sign-in for a phone that syncs or sends stickers in, and public file storage
for the pictures. The skill `backend` (`.claude/skills/backend/SKILL.md`) has the little more there is to know. Load it only for a
task that touches the network.

## Must keep
- WhatsApp's limits: 512x512 WebP, 100 KB still, 500 KB moving, 3 to 30 stickers, still and moving never in one pack.
- Both phones get a feature unless the system makes it impossible. Text says what the person can do, in plain words.
- 18+ stays blurred until opted in; the source is shown; Report stays reachable.
- Everything except Discover, sync and backup works without a network.
- Layouts work from 320 dp wide to tablets, upright and sideways.
- `app/version-base.txt` only ever grows. A phone refuses an update with a lower version number.

## Check
In `app/`, with JDK 21 and the Android SDK (`tools/dev-env.ps1` or `tools/dev-env.sh`):
- `gradlew :shared:jvmTest :androidApp:testDebugUnitTest`: all tests, no phone needed. `ContractTest` is the border.
- `gradlew :androidApp:assembleDebug`: an installable build. `tools/dev_discover.py` serves a pretend catalogue to it.
- iPhone code compiles with `gradlew :shared:compileTestKotlinIosArm64 -Pkotlin.native.enableKlibsCrossCompilation=true`; a real
  iPhone build needs a Mac (`.github/workflows/ios.yml`).

On the owner's phone: install our own builds and read state only. Never open chats, send messages or change WhatsApp or account settings.
Say what was seen on a real phone and what was only tested on a computer.

## Borrowed files
The platform or the factory owns these. They are copies: change them there first, then copy them here.
- `contracts/`

## Rules every service keeps

Set by the owner and the law, not by a service. They hold in every repository, whatever part of the work it does.

### What StickerDock is
Stickers for WhatsApp in Hinglish: a person's own library, and a public catalogue. The catalogue holds stickers made by AI, pictures
collected from the web and published with their source named, and stickers people send in.

### Content (nobody can switch these off)
- Nothing sexually explicit: no nudity, no sex acts. Never sexualise a real, identifiable person.
- Anything showing a child is never 18+ and never stands beside adult text.
- No hate, slurs, or harassment of private people, and nobody on the protected list.
- 18+ is adult humour with clothed art. It is blurred until the person says they are 18 or older, never in the general feed, and never
  mixed into a general pack.

### Credit and takedown
- A sticker with a source shows it. No service drops or hides `credit`.
- Every sticker can be reported. What is taken down goes away everywhere and cannot come back.

### Data and keys
- Only the public key may be in the app, the website or the admin. Server keys, AI keys and logins stay in the service that needs them, in a
  git-ignored `.env` or a CI secret. Never in Git.
- Never delete a person's data without telling them, also when an import fails.
- No paid service, public release or change to the live system without the owner's yes.

## The other services
They live in their own repositories. This one knows them only by their contract. If a task needs a change there, say what has to change and in which contract. Don't rebuild it here, and don't guess how it works inside.
