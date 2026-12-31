# Catalogue payload review

This review covers the app’s local catalogue contract and shared Kotlin client. Measure and coordinate smaller responses before changing the contract. The website and other services have their own consumers.

| Field | Current mobile use | Candidate |
|---|---|---|
| dialogue, song, situation, uses_7d | Not properties of RemoteSticker in this app | Candidate to omit from mobile responses after checking each endpoint |
| feed_score | Used in the feed order sent to the server. The app does not decode it | Candidate to omit from returned rows if ordering stays available |
| sound_format | Decoded but the app inspects downloaded bytes for format | Candidate for separate verification before omission |
| caption, tags, category, emojis, film, reaction, occasion | Search, local saving, accessibility, related fallbacks or personal suggestions use these, even when hidden from detail | Keep until each consumer has an alternative |
| credit, ai_generated, rating | Source credit, AI label and adult filtering | Keep |
| id, kind, file_path, sha256 | Identity, display, checksums, save/share, duplicate handling | Keep |
| published_at | New today and ordering | Keep for current behavior |
| sound_path, sound_sha256, sound_ms | Sound marker, downloading, checksum and duration | Keep |

A read-only sample of 50 general feed rows returned 44,932 bytes of JSON. Removing the six candidate keys locally produced 38,030 bytes. Locally gzipping the two JSON strings gave 11,882 and 10,785 bytes respectively. This is one sample and a local gzip estimate, rather than a measurement of production network transfer.

Several catalogue reads request all columns, while RPCs have their own response shapes. Measure actual compressed response bytes and latency per endpoint, then introduce a documented mobile projection and test older clients, pagination, filtering and ordering before changing a response. A UI field being hidden does not by itself establish that it is safe to remove from every client.

Relevant app paths are DiscoverClient.kt, DiscoverSearch.kt, ForYou.kt, and contracts/catalogue.json.
