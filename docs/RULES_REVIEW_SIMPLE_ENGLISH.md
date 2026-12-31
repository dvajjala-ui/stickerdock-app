# StickerDock Rules Review (Simple English)

Prepared on 31 Dec 2026 for tonight's review.  
**No rule files have been edited yet.** Once you confirm what to keep or drop from Section 4, we can update `AGENTS.md`, `docs/DESIGN_RULES.md`, and (if synced across services) `contracts/RULES.md`.

Legend:
- **KEEP** — active rule
- **REMOVE (owner decided)** — marked for removal per your 31 Dec instructions
- **SUGGEST REMOVE / SIMPLIFY** — proposed to remove/relax because it is unnecessary or blocks your `TODO.md` redesign

---

## 1. All Rules in `AGENTS.md` (Simple English)

### A. Scope & Workflow
1. **[KEEP]** **Work inside this repo only:** Your job is only the mobile app (`stickerdock-app` for Android and iPhone). If the backend, database, website, or admin needs a change, write down what contract change is required instead of changing other services here.
2. **[KEEP — simplify wording]** **Follow the API contracts:** Read `contracts/catalogue.json` (using the public key) and `contracts/account.json` for user data. *(See Suggestion #9 below to simplify the "does not guess how a sticker was made or chosen" sentence.)*
3. **[KEEP]** **Load `backend` skill only when needed:** Load it only for network tasks (Discover, likes, sync, cloud backup, reports, sending stickers in).
4. **[KEEP]** **Read the design index first:** Read `docs/research/app-breakdowns/README.md` and `stickerdock-applications.md` before opening video transcripts.

### B. App Must-Keep Rules
5. **[KEEP]** **WhatsApp technical limits:** Every sticker sent to WhatsApp must be `512×512` WebP, max `100 KB` (still) or `500 KB` (moving), `3–30` stickers per pack, and still + moving stickers can never be in the same pack.
6. **[KEEP]** **Android & iPhone parity:** Give both phones every feature unless the OS makes it impossible. Words in the app tell the user plainly what they can do.
7. **[KEEP]** **18+ safety:** 18+ stays off and hidden until the user turns it on. If an 18+ item ever appears (for example via a link), blur it / ask age first.
8. **[REMOVE — owner decided]** ~~**Show source / credit:** Always show where a sticker came from (`credit`).~~ *(Will be removed from `AGENTS.md`.)*
9. **[KEEP]** **Report stays reachable:** Every public sticker and pack must have a working Report option.
10. **[KEEP]** **Offline-first:** Everything works without internet except Discover, sync, cloud backup, and sending stickers in.
11. **[KEEP]** **Works on every screen size:** Layouts work from `320 dp` wide phones up to tablets, portrait and landscape.
12. **[KEEP]** **Version number only goes up:** `app/version-base.txt` must always increase (phones block downgrades).
13. **[KEEP]** **Owner's phone safety:** Only install our own builds and read state. Never open chats, send messages, or change WhatsApp or account settings on the owner's phone.

### C. Build & Testing Honesty Rules
14. **[KEEP]** **Run required checks:**
    - Unit tests: `gradlew :shared:jvmTest :androidApp:testDebugUnitTest` (`ContractTest` checks the API border).
    - Installable build: `gradlew :androidApp:assembleDebug` (`tools/dev_discover.py` serves a test catalogue).
    - iOS cross-compile check: `gradlew :shared:compileTestKotlinIosArm64 -Pkotlin.native.enableKlibsCrossCompilation=true` (full iOS build runs on Mac).
15. **[KEEP]** **Be honest about testing:** Always clearly say what was checked on a **real phone** vs only on a **computer**.

### D. Company & Safety Rules (shared with `contracts/RULES.md`)
16. **[UPDATE — remove credit wording]** **What StickerDock is:** Stickers for WhatsApp in Hinglish — a person's own library plus a public catalogue (AI-made stickers, pictures collected from the web, and stickers users send in). *(Removing "and published with their source named".)*
17. **[KEEP]** **Content rules (nobody can switch these off):**
    - Nothing sexually explicit: no nudity, no sex acts. Never sexualise a real, identifiable person.
    - Anything showing a child is never marked 18+ and never placed next to adult text.
    - No hate speech, slurs, or harassment of private people or anyone on the protected list.
    - 18+ is clothed adult humour only. It stays blurred until the user says they are 18+, never appears in the general feed, and never mixes into a general pack.
18. **[REMOVE — owner decided]** ~~**Credit rule:** A sticker with a source shows it; no service drops or hides `credit`.~~ *(Will be removed from `AGENTS.md` and flagged for `contracts/RULES.md`.)*
19. **[KEEP]** **Takedown rule:** Every sticker can be reported. Anything taken down disappears everywhere and cannot come back.
20. **[KEEP]** **Data & keys:** Only the public key may go in the app, website, or admin. Server keys, AI keys, and logins stay in `.env` or CI secrets — never in Git.
21. **[KEEP]** **Protect user data:** Never delete a user's data without telling them (including when an import fails).
22. **[KEEP]** **Owner approval:** No paid service, public release, or change to the live system without the owner's "yes".

---

## 2. All Rules in `docs/DESIGN_RULES.md` (Simple English)

*(Note: In commit `bb57ffa`, Codex already updated two lines in `docs/DESIGN_RULES.md` on the `fix/mobile-sticker-ux` branch — noted below.)*

### A. Core UX Principles
1. **[SUGGEST SIMPLIFY]** **"6th-standard kid test":** Anyone should be able to navigate and send a sticker in the fewest possible taps.
2. **[KEEP]** **Send first, packs second:** Sending one sticker never needs a pack. Saving one sticker never asks for a name or a pack.
3. **[KEEP]** **No friction & no watermarks:** No login, ad, payment, or check blocks sending or adding to WhatsApp. No watermark on anyone's sticker.
4. **[KEEP]** **No technical jargon in UI:** Never show file names (`STK-...`), IDs, internal statuses, or words like "recipe / pipeline / provider". Show the picture, short text, and actions.
5. **[KEEP]** **Only claim what is real:** Numbers must be real or absent. "Trending" needs real data. Never say `"Sent to WhatsApp"` (we only hand it off to WhatsApp).

### B. Screen Structure & Interactions
6. **[REVIEW — Suggestion #5]** **Tab bar structure:** Four tabs (`Home`, `Discover`, `Mine`, `Profile`) with `Create (+)` in the middle.
7. **[SUGGEST REMOVE — Suggestion #1]** **Home screen:**
   - On `main`: *"the person's own stickers, moving, ready to send. It must not look like Discover."*
   - Updated by Codex in `bb57ffa`: *"search, moods, and the person's own stickers ready to send. Moving stickers lead when available."*
8. **[SUGGEST SIMPLIFY — Suggestion #4]** **Discover layout:** Stickers on the first screen; packs only as 1-row strips between them.
9. **[SUGGEST SIMPLIFY — Suggestion #4]** **Pack strip look:** Shows its first 5 real stickers and 1 action. If fewer than 5, leave empty (no grey boxes).
10. **[KEEP]** **Tap vs Hold:** Tap opens a sticker; hold is a shortcut (Discover: peek with named actions; Mine: multi-select; elsewhere: share). Everything reachable by tapping too.
11. **[KEEP]** **Pack action is Remove:** Removing from a pack never deletes the sticker from the library. Deleting can be undone.
12. **[KEEP]** **3-sticker minimum honesty:** WhatsApp needs 3+ stickers. If a smaller pack is topped up with the user's own stickers, say so plainly — never add invisible stickers.
13. **[SUGGEST REMOVE — Suggestion #2]** **Find a reply & banners:**
    - On `main`: *"The way to 'Find a reply' (on Home 'Reply to a chat') can't be closed. A banner that somebody closed does not come back."*
    - Updated by Codex in `bb57ffa`: *"The way to 'Find a reply' stays available from Create and Profile. A banner that somebody closed does not come back."*
14. **[KEEP]** **First-run onboarding:** At most 2 short pages, every step can be skipped, nothing blocks Discover.

### C. Words & Copy
15. **[SUGGEST RELAX — Suggestion #6]** **Button & punctuation formatting:** Sentence case. Buttons have 1 to 3 words and start with a verb. No long dashes (`—`, checked by `PlainAppTextTest`).
16. **[KEEP]** **Clear feedback & helpful errors:** Say what happened (`"Added to WhatsApp"`, not `"Success!"`). Errors say what to do (`"No internet. Try again."`).
17. **[KEEP]** **No dead ends:** An empty screen always has 1 friendly line and a next-step button.
18. **[KEEP]** **Just-in-time permissions:** Ask for a permission only when a feature needs it, with 1 short line saying why.
19. **[SUGGEST SIMPLIFY — Suggestion #8]** **Simple Hinglish-friendly English:** Avoid robotic words (`pivotal, vibrant, robust, showcase, enhance, leverage, seamless, unlock, elevate, effortless, magical`).
20. **[KEEP]** **AI disclosure:** A sticker made by AI says so plainly.

### D. Size, Reach, Accessibility & Colour
21. **[KEEP]** **Touch targets & reach:** At least `48 dp` (`44 pt` on iPhone), with `8 dp` gap between targets. Main actions sit in the lower half for one-hand use.
22. **[KEEP]** **Accessibility & contrast:** Text in `sp`. Contrast at least `4.5:1` for text and `3:1` for large text and icons. TalkBack/VoiceOver can name everything.
23. **[KEEP]** **Reflow across screens:** On wider screens, tiles move to new rows; never just zoom/scale the page.
24. **[KEEP]** **Motion:** Animations are short, meaningful, interruptible, and stop when Reduce Motion is on.
25. **[SUGGEST REMOVE — Suggestion #3]** **Violet colour rule:** Violet means AI and "picked for you", nothing else.

### E. Things Never to Do
26. **[REMOVE — owner decided]** ~~**Dark-pattern & engagement limits:** Streaks, reminders, false urgency, guilt, nagging, hidden adverts, invented unread counts (and reference to India's 30 Nov 2023 dark-patterns rules).~~ *(Note: confirm if you still want to keep "no hidden adverts" separately.)*
27. **[KEEP]** **Notification privacy:** No unasked notifications. When enabled, the lock screen shows no chat text and nothing 18+.
28. **[KEEP]** **No copying competitors:** Never use another app's name, logo, icons, colours, or words (learn structure/UX patterns only; never install a cracked build on the owner's phone).

### F. 18+ & Privacy Rules
29. **[KEEP]** **18+ rules:** Off until the user turns it on and says they are 18+. Hidden everywhere while off (a deep link asks age first). Turning it off is 1 tap; signing out turns it off too.
30. **[KEEP]** **No strong swear words:** No strong profanity (masked or not) in pack names, tray icons, notifications, share previews, or the Play Store listing.
31. **[KEEP]** **Private Vault:** Never leaves the phone (never goes to Discover, sync, cloud backup, history, suggestions, notifications, or sharing — only a manual backup file the user creates).
32. **[KEEP]** **Find a reply privacy:** The screenshot and extracted text live in RAM on that screen only — never saved in backups, logs, or crash reports. A sticker sends only on the user's tap.
33. **[KEEP]** **Local "For you":** Calculated on the phone. Similar stickers lead to stickers, never to other people.
34. **[SUGGEST SIMPLIFY — Suggestion #7]** **Weekly/monthly summary:** Leaves out the vault, hides 18+ when off, and shows a rank/count only when enough people are behind it.
35. **[KEEP]** **Never touch WhatsApp's own data:** Never delete anything belonging to WhatsApp.
36. **[KEEP]** **Second-WhatsApp key:** Stays in memory only — never stored or logged.

---

## 3. All Types of Rules Present in the Repository

| Rule type | Where it lives | What it controls |
|---|---|---|
| **Agent & service rules** | `AGENTS.md` and `CLAUDE.md` (`@AGENTS.md`) | Repo boundaries, offline-first, build/test commands, keys/secrets, content & safety rules |
| **Shared cross-service rules** | `contracts/RULES.md` | Copy of content, credit/takedown, and data rules shared across mobile, backend, admin, and web |
| **UI & UX design rules** | `docs/DESIGN_RULES.md` | Layout, wording, accessibility, motion, colour rules, privacy, and forbidden UI patterns |
| **Owner workflow & Figma rules** | `docs/OWNER_TASKS.md` (*Before you start*) | Never use emulator, screenshot before tapping, Figma pick before building, merging `app/**` releases the app |
| **Play Store & legal rules** | `docs/PLAY_STORE_LAUNCH.md` | Store title limit (no "WhatsApp" in app name), India IT grievance officer & DPDP rules, IARC 17+ / profanity, Data Safety honesty |
| **Architecture & phone/AI limits** | `app/ARCHITECTURE.md` | On-device AI only (ML Kit / Apple Vision), backward-compatible backup format, never run `wipe` on owner's phone |
| **Hard-coded WhatsApp rules** | `app/shared/.../core/StickerRules.kt` | `512×512`, `100 KB`/`500 KB`, `3–30` stickers, `96×96` tray icon (`≤50 KB`), `≥8 ms` frame, `≤10 s` duration, pack ID regex |
| **Hard-coded Discover & Leave rules** | `app/shared/.../discover/DiscoverSearch.kt` (`DiscoverRules`), `create/LeaveRule.kt` | 18+ filtering, UUID check, `SourceCredit` URL sanitisation, creator back/save exit state |
| **Automated test enforcement** | `ContractTest`, `PlainAppTextTest` | Fails tests if API shapes break contract or if UI copy contains long dashes (`—`) |

---

## 4. Suggested Rules to Remove or Simplify (for Tonight's Decision)

In addition to the two rules you already asked to remove (**Credit/Source** and **Streaks/Guilt/Nagging/False Urgency/Invented Counts**):

| # | Current rule & file | Why remove or simplify |
|---|---|---|
| 1 | `DESIGN_RULES.md`: *"Home: the person's own stickers, moving, ready to send. It must not look like Discover."* | Outdated / blocks your Home redesign (Ready to Send + mood circles + search, or landing on Discover). |
| 2 | `DESIGN_RULES.md`: *"The way to 'Find a reply' can't be closed."* | Conflicts with moving/removing Reply to Chat from Home. *(Codex softened this in `bb57ffa`, or we can drop it completely.)* |
| 3 | `DESIGN_RULES.md`: *"Violet means AI and 'picked for you', nothing else."* | Blocks free colour exploration in your new Gen-Z light/dark palette redesign. |
| 4 | `DESIGN_RULES.md`: *"Discover: stickers on first screen; packs only as 1-row strips"* & *"Pack shows first five real stickers"* | Over-specifies layout while you are experimenting with Instagram-style grid & mixed packs. Replace with *"Packs and stickers must look distinct."* |
| 5 | `DESIGN_RULES.md`: *"Four tabs (Home, Discover, Mine, Profile) with Create in the middle"* | Optional — keep only if you want that exact tab bar locked, drop if experimenting with navigation. |
| 6 | `DESIGN_RULES.md`: *"Buttons have 1 to 3 words and start with a verb"* & *"No long dashes (`PlainAppTextTest`)"* | Micro-management that forces awkward labels (`"In My stickers ✓ · Open"`). Change to *"Keep buttons short and clear"* and drop the strict `—` rule if not needed. |
| 7 | `DESIGN_RULES.md`: *"...shows a rank or count only when enough people are behind it"* | Ties to the count/engagement rule you asked to remove. Simplify to *"Leave Vault out and hide 18+ when off."* |
| 8 | `DESIGN_RULES.md`: *"6th-standard kid test"* + banned 11-word list (`pivotal, vibrant...`) | Condense into 1 line: *"Use short, plain Hinglish-friendly English with no technical jargon."* |
| 9 | `AGENTS.md`: *"It shows what it is given and does not guess how a sticker was made or chosen."* | Unnecessary phrasing — already covered by *"use `contracts/catalogue.json` and `contracts/account.json`."* |

### Important Note Before Removing `credit` / Source
1. **Cross-repo sync:** `contracts/RULES.md` is a shared copy across repositories (`stickerdock-main`, database/backend, website, admin). Removing `credit` in the app means we should also tell the backend owner to stop requiring/sending `credit` in `catalogue.json`.
2. **Code touch points in the app** (once you confirm): `DiscoverStickerPage.kt`, `DiscoverPackPage.kt`, `DiscoverWall.kt` (`PeekCard`), `MonthRecap.kt`, `DiscoverParts.kt` (`SourceCreditLine`), `DiscoverModel.kt` (`creditLine`), `DiscoverSearch.kt` (`SourceCredit`), plus snapshot/flow tests that assert `"Source: Imgflip"` / `"From Imgflip"`.
3. **Play Store note:** `docs/PLAY_STORE_LAUNCH.md` currently assumes `credit` + takedowns help protect web-collected memes/celebrity stickers on Google Play. Worth keeping in mind before public Play Store submission.
