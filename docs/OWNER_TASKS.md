# The owner's tasks for the app

From the owner's list of 28 Dec 2026. The numbers are the ones in
[TODO.md](https://github.com/dvajjala-ui/stickerdock-main/blob/main/docs/TODO.md) and never change meaning. "The owner's words" are copied letter by letter.
If my reading and the words differ, the words win: ask. When a task is finished, delete it here and correct [status/app.md](status/app.md).

## Before you start
- **Test on the owner's phone, never on an emulator.** The laptop hangs (owner, 28 Dec). Prefer the build GitHub makes over a build on the laptop.
  Never start a second Gradle while another chat's is running.
- One chat drives the phone at a time. Take a screenshot before every tap: the owner may be using it. Don't clear the app's data, it holds a library.
- Merging `app/**` to main releases the app. Show the owner first, then merge on their yes.
- "Talk first" means: bring two or three pictures of the choice, let the owner pick, then build. Rules that change go into [DESIGN_RULES.md](DESIGN_RULES.md).
- The owner offers Figma access for the design tasks. Ask for it when you start 31, 34 or 35.
- Learn from Sticker.ly and Instagram by structure only. Never copy their art, icons, colours or words. On the owner's phone never open messages, like,
  follow or post, and delete screenshots that show people.

## Order
| Step | Tasks | Needs the owner |
|---|---|---|
| 1 | 38 voice stickers seen in Discover, 36 hide what is not ready, 37 profile picture | Only a look at the end |
| 2 | 43 opening screen: shorten the tour that is built, then the new idea | A pick, reference pictures |
| 3 | 29, 31, 32, 33, 34, 35 as one redesign, not six separate ones | Picks in Figma |
| 4 | 40, 41, 42 Mine, liked, clearing and WhatsApp packs | A pick |
| 5 | 39 templates and free editing, 47 reference pictures | A look |
| With the database | 48 report number and answer, 51 test with several people | Phone |

---

## 29. Which screen opens first (talk first)
**The owner's words**
> after we are in the app i think we can show like the discovery page rather than the home like the descovery pages is more like the u know direct action than the home page maybe
>
> we can have somthing alternative home and discovery page also the only resone i want people to land on the is because u have the ready to send refeature there if we make them
>
> come to discovery page that would be kind of gone

**In short:** people should land where the action is. Discover does that. But Home has "ready to send", and that would be lost.

**Today:** the app opens on Home (`HomeTab.HOME` in `ui/Root.kt`). The rule says Home shows a person's own stickers and must not look like Discover.

**Do:** draw three choices. A: Discover opens first and starts with one row "Ready to send". B: a new person lands on Discover, a person with stickers on
Home. C: Home and Discover become one screen. My advice is A, because it keeps both things the owner likes.

**Research prompt:** "For a sticker app in India: what do people do in the first 10 seconds? Compare which screen Sticker.ly, Instagram, Pinterest and GIPHY
open on for a new and for a returning person, and how each keeps recent or own items one tap away. Give three layouts for a 360 dp screen with the taps each
needs to send a sticker."

**Done when:** the owner has picked, a sticker is sent in no more taps than today, and the owner has seen it on the phone.

## 31. Home is the weakest screen (talk first)
**The owner's words**
> redesign the mobile app =
>
> 1) currently the worst main screen user will see is the home screen like the ux is worst of these screen and also the stuff there is too much like packs, reply to chat, your stickers to much and
>
> evrthing structure is even bad. we need to redeign and also i am thinking the reply to chat can be moved to top right but if we move there it will look like a socail chat communication
>
> icon maybe it would misslead or we can like increase the functinality of the reply to chat user based that a think kind of wierd functonality to be true.

**In short:** too much on one screen: packs, reply to a chat, your stickers. The structure is unclear. "Reply to a chat" could move to the top right, but an
icon there may look like a chat feature. The owner also doubts whether that feature is worth its place.

**Today:** `ui/ReactionHome.kt`, `ui/HomeParts.kt`, `ui/FindReplyScreen.kt`. The rule says the way to "Find a reply" can't be closed.

**Do:** list everything on Home with its purpose. Keep one main thing. Test "Find a reply" in three places: a labelled chip in search, an entry under Create,
and the top right with a picture icon in place of a speech bubble. Decide together with 29.

**Research prompt:** "Audit this Home screen from screenshots: name each block, what it is for, and what happens if it goes. Then propose a Home with one main
job and at most three blocks. For a feature that suggests a sticker from a chat screenshot, compare names and icons people understand without help, and say which
ones they would mistake for messaging."

**Done when:** at most three blocks, the owner agrees, and a new person can say what each one does.

## 32. Discover should behave like Instagram (talk first on the order, then build)
**The owner's words**
> 2) i like the discovery tab its like a bit replcia of isnta but there is 1 problem if people land and see the page they would like the exacy way insta behaves they ould want to
>
> replicate. so we need to work on the replciation of al feature like click fold opens the stickers ad we need to do reserch of it  a bit and work all the fucnility U CAN ACCCESS the
>
> mobile again and gain required insitest adn overall fucntility that should be presnt there .

**In short:** the owner likes Discover. Because it looks like Instagram, people will expect Instagram's behaviour. I read "click fold" as "click and hold".

**Built on 30 Dec, not released:** tapping Discover again goes to the top and loads what is new. The table of gestures is in
[research/reference-look-2026-12-29.md](research/reference-look-2026-12-29.md). **Open, the owner picks:** sliding up for the next sticker, and double tap to like.

**Today:** a tap opens a sticker, a hold opens a preview with Send, Save, Like, More like this and Report (`ui/DiscoverWall.kt`, `ui/DiscoverStickerPage.kt`).

**Do:** write a table: gesture, what Instagram does, what we do, what to change. Look at least at tap, hold and slide, double tap to like, scrolling on from an
open item to similar ones, pull to refresh, tapping the tab again to go to the top, coming back to the same place, and save. Build the gaps in that order.

**Research prompt:** "On a real phone, go through Instagram's Explore grid only. Write down every gesture, what it opens, how it moves, and what happens on the way
back. No account pages, no messages, no likes. Then map each to a sticker app where the goal is sending to WhatsApp, and mark the ones that would get in the way."

**Done when:** the table is agreed, every "change" row works on the phone, and scrolling stays as smooth as before.

## 33. Packs and stickers must look different (with 32)
**The owner's words**
> also ask for these discssion like we cna hve have packs some palces in these screen that does not look differnt or tlel packs but like goes to insta and stickers and packs same way in UI
>
> we ahve to plan somthing about these = its alrey presnt but we can refine it

**In short:** a pack and a single sticker look alike in some places, so a tap surprises people. Part of this exists. Refine it.

**Today:** the rule says packs stand in Discover only as one-row strips and show their first five stickers.

**Do:** give a pack one look everywhere (for example stacked edges and a count) and a sticker another (no frame). Check Home, Discover, search, Mine and Profile.

**Research prompt:** "How do Instagram (post with several pictures), Pinterest (board or pin), Spotify (song or playlist) and Sticker.ly mark one thing against a
group in the same grid? Give five marks that work at 100 dp and without colour."

**Done when:** in a screenshot of each screen, a person who has never seen the app points out the packs correctly.

## 34. Space and borders in the grid (try in Figma first)
**The owner's words**
> also in these grid there is like border and like padding given to all the stickers looks okies maybe we can think f maybe less padding like isnta we need to expirement and thing in
>
> diffeernt ways how it lools good maybe u cna firt try in the figma tell me i will give u access to my figma fiels for these proejct and from ther u can like design multpe try and erro see wch one looks
>
> good and than impliment

**In short:** maybe less space around stickers, closer to Instagram. Try several versions in Figma, compare, then build the best.

**Do:** make four grids with the same live stickers: today's, 2 dp gaps without a border, 2 dp with a soft tile, and mixed sizes. Light and dark, at 360 dp.
Stickers are see-through, so without any tile a dark sticker can vanish on a dark page. Show that case too.

**Research prompt:** "Compare grid gaps, tile colour and corner size in Instagram, Pinterest, Sticker.ly and GIPHY, in dp. For see-through pictures, which tile
treatment keeps the edges visible in light and dark? Give numbers, not adjectives."

**Done when:** the owner has picked one in Figma and it is on the phone.

## 35. New colours (try in Figma first)
**The owner's words**
> 3) like the color sceem is not so like production coor apllet like its good but i dont rmeeber any app that sue that pallet like i was thinkgin of chnaginf that like differnt cooor pallet we need to chosese for dark , brigh and other if eixsit and like uk from friendly color as per the user like somthing prifesosionla yet funky and genz like rpemium feell tell me i will give u figma access where u can expirment rathan than jsut gesisng differnt pallerts

**In short:** the lime palette does not feel like a finished app. Wanted: professional, yet funky and young, premium, for dark and light. Maybe colours that
follow the person's own choice.

**Today:** all colours are in `ui/Theme.kt`: lime `D9FF6A` on paper `F7F6F1`, violet for AI only.

**Do:** three palettes, each shown on Home, Discover, a sticker page and a button, in light and dark. Text contrast at least 4.5:1. Settle this together
with the name and logo (task 30, which is kept in the database repository), so the brand is one thing. "As per the user" could be Android's own colours as an
option in Settings.

**Research prompt:** "Collect the main, background and accent colours of 12 apps young people in India use daily. Group them. Then propose three palettes for a sticker
app that are not close to WhatsApp, Instagram, Snapchat or Sticker.ly, with hex values for light and dark, and the contrast of every text pair."

**Done when:** the owner has picked one in Figma, only `Theme.kt` and the icon had to change, and the contrast tests pass.

## 36. Hide what is not ready (go)
**The owner's words**
> 4) fucnitlity that are yet not fullly devlo0ped ad workung hide them like the your sticker twin and otehr stuf thata re presn timobile suer side that exisit these was jsut an exmaple u cna search differnt fucnultity that have been tested still pending

**In short:** features that are unfinished or never tested should not be visible. "Your sticker twins" was one example. Look for the rest.

**Today, likely ones:** duplicates or twins (`ui/DuplicatesScreen.kt`), setting up a second WhatsApp (frozen on 28 Dec, `ui/DualPhoneSetup.kt`), the switch for new-pack
notifications (nothing is ever sent), and everything in [status/app.md](status/app.md) under "See it on a phone" that nobody has seen.

**Do:** make a table: feature, where a person meets it, seen on a phone or not, show or hide. Hide behind one list of switches in the code. Delete no code and no data.
Anything a person already made stays reachable.

**Research prompt:** "Go through every screen and menu of this app in the code. List each action a person can reach. For each, find the line in `docs/status/app.md` or the test
that shows it works. Mark the ones with no phone check."

**Done when:** the owner has seen the table, and nothing in it marked "hide" can be reached in the build.

## 37. A profile picture from the start, and a tighter profile (go)
**The owner's words**
> 5) like i curreny like the profile settion but few sugegstion we can give users a default profile pic randonly maybe a stcker or like some cute baby or aniamle type and maybe redesign these profle serceen if reuqired we cna make it a bit comapct liek

**In short:** the owner likes the profile. Give everybody a random picture at first: a sticker, a cute baby or an animal. Make the page more compact if needed.

**Do:** ship 12 to 20 of our own drawn faces and animals. Pick one from the person's id, so it stays the same. One tap changes it. Drawn babies only, no photos of
children. Then look at the page at 360 dp and take out empty space.

**Research prompt:** "How do Reddit, Discord, Google and Notion give a new person a picture? What makes one feel personal and not like a blank? Suggest a set of 16 drawn
characters with an Indian touch that fit our style."

**Done when:** a new person never sees an empty circle, and the page shows name, numbers and tabs without scrolling at 360 dp.

## 38. Voice stickers: see them, mark them, make them fast (go, first)
**The owner's words**
> 6) the voice ticker still are not visible in my discovery tab ans also like motion they shoulld also have a iocn and also i have quesiton abou these vocie sticker we can take nay coivce or maybe i have a movie rcordisng wth vocie i cna turn nto stickerly right mena  opens orice movie ? also does our editor have vocie emdbed duncuoity these stuff are pouler we need to give user easy to lieks ee and d wnat they want fast like not veryone want full like testingediting og the image some want jsut ad voice of basic stuff

**In short:** four things. Voice stickers don't show in Discover. Voice and moving stickers need an icon. Can a film recording with voice become a voice sticker? And adding a
voice must be quick for people who don't want a full editor.

**Found on 28 Dec:**
- The live feed has 581 stickers. All 16 with sound stand at places 437 to 472. Nobody scrolls that far. They are in two packs: Chai Reactions (9) and Filmi Chai (7).
- The app on the owner's phone was installed on 27 Dec at 17:03. The change that reads sounds from Discover (`727109c`) is from 28 Dec.
- Moving stickers have a round badge on every tile (`IconBadge(DockIcons.Moving)` in `StickerTile`, `ui/Components.kt`; seen on the phone). **Sound has none**, on
  stickers or on packs (`soundCount` is read but never shown). Only the sticker's own page says "With sound".
- Seen on the phone on 28 Dec, build `727109c`: the sound card on a person's own sticker (Play, Record again, Pick a file, Remove). **Not tried yet:** saving a sound
  sticker from Discover, adding its pack to WhatsApp and hearing it.
- **The answer to the film question is yes, for the person's own use.** A video's sound, up to 10 seconds, can already be used. What we publish ourselves uses only sounds
  that are free to use, never sound from a film.
- WhatsApp plays a sound only when the sticker is in a pack. A single sticker sent on its own is silent. Say this in plain words where it matters.

**Do:** 1. A row "With sound" near the top of Discover: `discover_stickers` where `sound_path` is set, no database change needed. 2. A small speaker badge next to
the moving one, on every tile, and one on packs with sound. Check that the owner reads the moving badge as motion: it did not stand out to them. 3. Tap to listen in the preview. 4. A short way: open any sticker, "Add voice", record or pick a video, save. No editor in between. 5. Check
on the phone what was not tried yet: recording, and a sound sticker from Discover.

**Research prompt:** "How do Sticker.ly 3.44, Instagram and WhatsApp mark sound and motion on small tiles, and when does sound play? Find the shortest way in any app from 'I have a
picture' to 'it has my voice'. Count the taps. Propose ours with at most four."

**Done when:** on the phone, a sound sticker is visible without scrolling far, its mark is clear, a voice is added in at most four taps, and the owner hears it in a chat.

## 39. Templates and more editing, free (after 38)
**The owner's words**
> 7) also stickyl have biggger editing unciltuy like tmepate and sother sediting feature that are currnetly paid but we cna mke thm free sam estuff copy that wt tmepalte

**In short:** Sticker.ly has more editing, such as templates, and charges for some of it. Offer the same kinds of tools for free.

**Found on 30 Dec:** the maker has 11 looks of our own (photo frame, one line of text, stamp) and undo and redo for the settings.
**Built on 30 Dec, not released:** a sticker made in the maker can be opened and changed again; saving makes a new one. Stickers made before this can't be opened. Words can be written in four fonts, and dragged to any spot and pinched to a size. A free brush draws on photo and text stickers in eight colours, and emoji can be put anywhere on them. A photo can be cut out by drawing around it. A second line of words can be added. Moving stickers can be drawn on and get emoji and a second line too. A second photo can be put on a photo sticker, with or without its background. A half-made sticker can be kept as a draft. A moving sticker can be opened and changed again too.

**Still missing:** nothing from this list. Sticker.ly's other tools can be weighed with the research prompt below.

**Do:** start with templates: a picture frame with one slot for a face and one line of text. Make our own templates. [research/stickerly-3.44-tour.md](research/stickerly-3.44-tour.md)
describes how theirs are built (layers and a recipe). Learn from the way it works, don't use their files. Then undo and redo, then opening a finished sticker again.

**Research prompt:** "List every editing tool in Sticker.ly 3.44, free or paid, from our tour notes and the store page. Rank them by how often people ask for them in reviews. For
the top eight, say what it would take in our maker and what we have already."

**Done when:** ten templates of our own work on the phone, from picking a photo to a saved sticker in under 20 seconds.

## 40. "Mine" must show whose sticker it is (talk first)
**The owner's words**
> 8) the Mne seciton is a bit like dead maybe its good but maybe we can have 2 seciton or like how would user know these are stickers form the tickely app or there perosnla ones we need to stufy uix behind these and u an do resrch of better usablity and iudnerstnding for the users using it

**In short:** Mine feels lifeless. Maybe two sections, so people see which stickers came from the app and which are their own.

**Found on 30 Dec:** every sticker in Mine says where it is from ("Made by you", "From Discover", "Imported").

**Do:** try two parts, "Made by you" and "Saved from Discover", with imports as a filter. Compare it with one list and a small mark. Test with a library of 0, 5 and 800 stickers.

**Research prompt:** "How do Spotify, Pinterest, Google Photos and Sticker.ly separate 'I made this' from 'I saved this'? Which way do people understand without being told? Say what
breaks with 5 items and with 800."

**Done when:** the owner has picked, and an empty Mine shows a next step.

## 41. Liked stickers, and the packs that are in WhatsApp (research first)
**The owner's words**
> 9) the stickers that are liked and like are mande a pack in our apps shoul also be easy to navigate like. and also the stiker that alredy are prenst in useer phone tht mayeb he wauld have like improted to our apps thoese naigation delteng  and eiditng f the currrnelt whatapp packs if exisitor an be de like we can load all there pacs they ar eusng in what app ad ike delte form our app and will deirectly will be refleacted in the hwtapp u need to deep resrch about it

**In short:** the pack of liked stickers should be easy to reach. And people should see the packs they use in WhatsApp in our app, edit or delete them here, and see the change there.

**Found on 30 Dec:** Mine, Packs has "Liked pack", "Liked packs" and "WhatsApp packs". Open: the phone check, and the answers in `app/ARCHITECTURE.md`.

**Today:** liked stickers open from Profile and as a filter in Mine. Editing a pack of ours should follow into WhatsApp on Android (built, not yet checked on a phone). No app can remove a pack from WhatsApp by itself, and WhatsApp gives no app a list
of all packs. We can read packs of some other sticker apps (`ui/OtherAppPacks.kt`).

**Do:** 1. "Liked" as a fixed first pack in Mine. 2. One page "In WhatsApp" with our packs that are added there, with edit and the removal steps. 3. Write plainly what can't be done.

**Research prompt:** "Read the README and the Android sample in github.com/WhatsApp/stickers. Answer with the exact lines: can an app list, change or remove packs it did not add? What happens in WhatsApp when our
own pack loses a sticker, gets a new version number, or disappears from our provider? Test the last three on the owner's phone with a test pack, reading state only and opening no chat."

**Done when:** the answers stand in `app/ARCHITECTURE.md` with proof, and the page shows only what really works.

## 42. Clear everything, with a backup, then bring it all in again (after 41)
**The owner's words**
> 10) also can we add a fucnility where we can rmeoveall the sickers or suers existing with a small backup incase they didnt mistakly delted it and when they clck sync in all sticker from our app like goes with better frmate like

**In short:** one action that removes the stickers a person has, keeps a small backup in case it was a mistake, and one action that brings all stickers in again, tidy and in a better format.

**Found on 30 Dec:** "Clear my stickers" is in Settings, Account, with a checked copy and 30 days to undo. `LibraryTest` proves the same files come
back. Open: the phone check with test data.

**Do:** 1. "Clear my stickers": makes a backup first, checks that it opens, then clears our library. Undo for 30 days. 2. "Bring in all": imports what the phone allows, repairs and sorts it into packs. 3. For
WhatsApp's own packs show the steps. Our rule stays: we never delete anything of WhatsApp's.

**Research prompt:** "Which apps clear a whole library safely (Google Photos trash, Telegram, Files)? How long do they keep it, what do they ask, and what do they show afterwards? Propose wording that a 12 year old
understands."

**Done when:** a test proves that clearing and bringing back gives the same stickers, byte for byte.

## 43. The opening screen for a new person (talk first)
**The owner's words**
> 11) also for the opening sreen when some one open the apps for he first time i have few idea of focusing f shcilderend and women related sticker and like historic women that had focught in war tikcers or whtme na dmaybe a baby wth men head or like a little contravtlia theat keep chaging differnt hema maybe i think so uk it would look classic and as evrthine would want to exlore thhe app rather than the norml stikers user in sticktl normal opening of the ap fr the frst time we have that refernc tooo u can go and chekc and about thee topic ask we for refernce iage sand idea we can dicsuson about hese later in depth and also these idea will it work like

**In short:** an opening that makes people curious, not the usual stickers. Ideas: children, women, historic women who fought in wars, or a baby with a grown man's head where the heads keep changing. The owner has
references and wants to talk about it in depth.

**Already built, not in this repository yet:** a tour of four pages between the welcome and the mood picker. It was pushed to the old repository on 28 Dec by mistake, so no released app has it.
- Get it: in `../../stickerlyv2`, `git format-patch -1 846ef15 --stdout -- app`. It applied cleanly to `727109c` on 28 Dec. Its tests come with it.
- **It breaks our own rule:** "at most two short pages". Cut it to two before it goes in.
- It has been tested on the computer only.

**Do:** 1. Ask the owner for the references. 2. Bring three opening ideas as drawings, one of them the changing heads. 3. Build the pick as the first page, in place of the plain welcome.

**Keep in mind:** all art is ours and drawn. No head of a real, living person. A child is shown only in a wholesome way. Historic women such as Rani Lakshmibai are shown with respect, never as a joke.

**Research prompt:** "Find opening screens that made people talk: five apps, what moves, how long until the first tap. For India, list eight historic women fighters with one sure fact and one visual sign each, with
sources. Then sketch three openings of at most five seconds that show what a sticker can do without a word of explanation."

**Done when:** the owner has picked one, it is at most two pages, it can be skipped, and the owner has seen it on the phone.

## 47. People can send a reference picture (with the backend)
**The owner's words**
> 2) alow and make easy  for users to uplaoded referance for picters and stickers.

**In short:** make it easy for people to hand in a picture that stickers are made from, and to send in stickers.

**Today:** people without a name can already send stickers in, and two reached the catalogue. A plain picture as an idea can't be sent.

**Do:** one entry under Create: "Send a picture idea". Pick a picture, one line of text if wanted, send. Show it under "Sent in" with its state. The person confirms that they may share it.

**Done when:** a picture sent from the phone without an account arrives in the review list, and the person sees what became of it.

## 48. Reports get a number and an answer (after the database part)
**The owner's words**
> 3) when a user reports add funciity with ticket number like ur report has been subbmiited and will get repsonse isnide 24 hrs.
>
> here are 3 features u need to impliment
>
> a)genriting ticket number
>
> b)sending mails

**In short:** after a report the person sees a number and "you will get an answer within 24 hours".

**Built on 31 Dec, not released:** after sending, the app shows the number, until when an answer comes, and a copy button. Settings, Help, "My reports" lists the
last 50 with what became of each. The phone keeps the number, the kind, the reason and the day, not what was reported.

**Open:** the answer by email is built and hidden (`FeatureReady.REPORT_MAIL`). The database holds report mails back until `report_clock.mail` is on, and that
waits for the new Gmail script. Switch both on together. Then one real report from the phone to the admin.

**Done when:** a report from the phone shows a number, and the same number stands in the admin.

## 51. Test it with several people (last)
**The owner's words:** they are with the database task of the same number, because most of it is about accounts.

**Do here:** on the phone, go through guest, signed-in person, second signed-in person. For each: open, browse, save, make, send in, report. A guest must be able to send in without a login. Write the results into
[TEST_MATRIX.md](TEST_MATRIX.md). Signing in with a code from an email has never been done to the end, so start there.

**Done when:** every row says what was seen on the phone.
