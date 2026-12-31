# What is not ready: show it or hide it (task 36)

Visibility in the task 36 review build. "Seen" means the feature was checked on a real phone in [app.md](app.md).
Hiding takes away the way in. It deletes no code and nothing a person made or saved.

## Hidden in the review build

| Feature | Where a person meets it | Seen on a phone? | Why hide |
|---|---|---|---|
| Find duplicates | Settings, Library | Automatic import deduplication: yes. Manual merge page: no | Manual merging changes pack contents. Import deduplication stays on |
| Your sticker twins | Profile, near the bottom | No | The owner named it. Often it can only say that there is no match |
| Second WhatsApp setup, including computer instructions | Settings, WhatsApp and Business | No phone check of pairing | Frozen by the owner on 28 Dec. Keyboard and existing WhatsApp targets stay available |
| Sync and online backup | Settings, Account | No | It handles a person's whole library, and two phones were never tried together |
| Tidy your imported packs | Card in Mine, after an import | No | It changes many packs at once |
| Your sticker week | Card on Home | No | Not needed to find or send a sticker |
| Pack history by month | Profile | No | Same |
| Packs from other sticker apps | Import in Mine, when the phone finds packs | No | The Sticker.ly test found no packs. Check a supported app before showing this route |
| The answer to a report by email | After a report is sent | No | The database sends no report mails yet. The number and "My reports" are shown |

If somebody already turned sync on, its page stays for them, so they can still turn it off or get their stickers back.

## Still available

| Feature | Where a person meets it | Seen on a phone? | Why keep |
|---|---|---|---|
| Reply to a chat | Home and Profile | Not with a screenshot | A main idea of the app. The redesign decides its place |
| For you, Top this week | Discover | For you was visible on the S24. Top this week is unverified | A row shows only when it has stickers |
| Your month in stickers | Profile, and Home on the first seven days of a month | Yes, on 31 Dec, from Profile | The owner asked for it. It counts on the phone, and only the picture a person shares leaves it |
| Words on stickers | Settings, Library | No | Makes search in Mine better, and works on the phone itself |
| Add to WhatsApp Business | Add to WhatsApp | No | Many people use Business. It needs one real try |
| Back up my stickers (ZIP) and restore | Settings, Account | No | The only copy a person can make without sync |
| Voice on a sticker | Discover, Mine, the maker | An imported test pack played in WhatsApp. The sound card opened in StickerDock | Task 38 adds the Discover row and preview. Recording and playing a saved Discover pack in WhatsApp need a device check |

## Already hidden

| Feature | Why |
|---|---|
| Weekly digest switch | Nothing is sent yet. The group "Notifications" now holds only "What's new" |

The switches are in `FeatureReady.kt`. The frozen setup flow does not affect existing packs or WhatsApp Business.
