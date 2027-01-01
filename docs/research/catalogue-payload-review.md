# Catalogue payload review

## For the backend team: what the app no longer shows (1 Jan 2027)

Checked in the app's code. "Can stop" means no screen and no feature of the app reads the field. The website and the admin read the same
views, so leave it out of what the app asks for, not out of the database.

| Field | On screens before | Now | Sending it to the app |
|---|---|---|---|
| `credit` (site, author, url) | "From …" on the wall, quick look, sticker page, pack page | Nowhere | Can stop |
| `sound_format` | Never shown | The app looks at the file itself | Can stop |
| `dialogue`, `song`, `situation`, `uses_7d` | Never shown | The app doesn't know them | Can stop |
| `feed_score` | Never shown | The server sorts by it | Can stop, if the order stays |
| `caption` | A line under the opened sticker and in the quick look | Only what a screen reader says, the name of a saved sticker, and search in Mine | Keep |
| `tags` | A row of chips | Behind "Tags" on an opened sticker; also search in Mine and For you | Keep |
| `category`, `kind` | "Still · Office" on the sticker page | Filters, similar stickers, the small moving mark | Keep |
| `reaction`, `occasion`, `emojis`, `film` | `film` has a line on the sticker and pack pages | For you, screen readers, the film line | Keep |

**Done in the app, 1 Jan (not released):** it asks the sticker view for the 17 columns it uses (`STICKER_COLUMNS` in `DiscoverClient.kt`) instead of `*`. Measured
on the live feed, 60 general stickers: 53,067 bytes became 39,673 (25% less), and 15,426 became 13,320 compressed (14% less). If the server
ever drops one of those columns, the app asks for everything instead, so Discover still fills. Packs have no column to spare.

**Left for the backend team:** the functions `search_stickers_v2`, `related_stickers`, `top_stickers` and `discover_pack_stickers` still answer with every
column. They can leave out the ones marked "Can stop". Installed apps read a shorter answer without an error.

**"More like this"** asks the server's `related_stickers` for up to 30. If that fails or finds nothing, the app shows the newest of the same category.

## The review

This review covers the app’s local catalogue contract and shared Kotlin client. Measure and coordinate smaller responses before changing the contract. The website and other services have their own consumers.

| Field | Current mobile use | Candidate |
|---|---|---|
| dialogue, song, situation, uses_7d | Not properties of RemoteSticker in this app | Candidate to omit from mobile responses after checking each endpoint |
| feed_score | Used in the feed order sent to the server. The app does not decode it | Candidate to omit from returned rows if ordering stays available |
| sound_format | Decoded but the app inspects downloaded bytes for format | Candidate for separate verification before omission |
| caption, tags, category, emojis, film, reaction, occasion | Search, local saving, accessibility, related fallbacks or personal suggestions use these, even when hidden from detail | Keep until each consumer has an alternative |
| credit | No screen reads it since 1 Jan 2027. Still decoded, and `ContractTest` checks it | Candidate to omit from mobile responses |
| ai_generated, rating | AI label and adult filtering | Keep |
| id, kind, file_path, sha256 | Identity, display, checksums, save/share, duplicate handling | Keep |
| published_at | New today and ordering | Keep for current behavior |
| sound_path, sound_sha256, sound_ms | Sound marker, downloading, checksum and duration | Keep |

A read-only sample of 50 general feed rows returned 44,932 bytes of JSON. Removing the six candidate keys locally produced 38,030 bytes. Locally gzipping the two JSON strings gave 11,882 and 10,785 bytes respectively. This is one sample and a local gzip estimate, rather than a measurement of production network transfer.

Several catalogue reads request all columns, while RPCs have their own response shapes. Measure actual compressed response bytes and latency per endpoint, then introduce a documented mobile projection and test older clients, pagination, filtering and ordering before changing a response. A UI field being hidden does not by itself establish that it is safe to remove from every client.

Relevant app paths are DiscoverClient.kt, DiscoverSearch.kt, ForYou.kt, and contracts/catalogue.json.
