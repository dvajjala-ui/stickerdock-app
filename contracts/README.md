# Contracts

What passes between this service and the platform. Nothing else is known here about the other services.

| File | Between | Says |
|---|---|---|
| `catalogue.json` | platform → app, website | Every field and call for published stickers and packs |
| `catalogue.sample.json` | the same | Invented rows in that shape, to run and test without the live system |
| `account.json` | app ↔ platform | A person's own likes, sync, backup and submitted stickers |
| `RULES.md` | everyone | The content and safety rules every service keeps |

**These are copies: the platform owns them.** To change something, ask for it there first. Adding a field is safe; removing or renaming one is not. `ContractTest.kt` fails when this service and its contract disagree.
