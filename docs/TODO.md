# Mobile app TODO list

Mobile-app-side tasks and suggestions from the owner. Wording is kept as sent, with only spelling and grammar fixed.
Backend, infrastructure, sticker generation, and growth/marketing items are not included here.

For tracking status, repo pointers, and earlier task numbers, see [OWNER_TASKS.md](OWNER_TASKS.md).

## Landing screen (Discover vs Home)
- After we are in the app, I think we can show the Discovery page rather than the Home page, because the Discovery page is more about direct action than the Home page. Maybe we can have something like an alternative Home and Discovery page. Also, the only reason I want people to land on Home is because you have the "ready to send" feature there; if we make them come to the Discovery page, that would be kind of gone.
  - *Built on the branch `feature/suggested-designs`, waiting for the owner’s choice: the app opens on Discover, and Ready to send is its first row, so it isn’t gone. Home stays as a tab.*

## App name and logo
- Need to change the app logo and name. I am thinking of a name that is not really related to stickers, maybe something personal to me or for the users, or the kind of stuff that can trend, not in a chapri way, more like a Gen Z way, more like an Indian app style than global. I am thinking "MY DON", full in caps only. First, the "MY" makes the user relate to something of their own, and "DON" is the Indian twist. I think this would be great, not just another normal name. This is my suggestion, but we can explore other names. And the logo currently looks generic; I want more of a brand and real-app-like logo. We will plan something like that one by one and do deep research on both aspects.
- Maybe relate the name to:
  - Hitrava Studio (YouTube & video production)
  - Hitrava Labs (Software & AI services)
  - Hitrava Journal (Blogs & articles)
  - Hitrava Works (Other business services)
  - Vishmi
  - Hitark
  - Karelu
  - Karelu Studio (YouTube & video production)
  - Karelu Labs (Software & AI services)
  - Karelu Journal (Blogs & articles)
  - Karelu Works (Other business services)

## Redesign the mobile app
- [ ] **1)** Currently, the worst main screen a user will see is the Home screen. The UX is the worst on this screen, and there is too much stuff there like packs, reply to chat, and your stickers. It is too much, and the overall structure is bad. We need to redesign it. Also, I am thinking "reply to chat" can be moved to the top right, but if we move it there, it will look like a social chat/communication icon and maybe mislead users. Or we can increase the functionality of "reply to chat" for users; right now, to be honest, it feels like a kind of weird functionality.
- [ ] **2)** I like the Discovery tab. It is a bit of a replica of Instagram, but there is one problem: if people land and see the page, they will expect it to behave the exact way Instagram does and want to replicate that. So we need to work on replicating all those features, like click-and-hold opening the stickers, and we need to do a bit of research on it and work on all the functionality. You can access the mobile again and gain the required insights and overall functionality that should be present there.

  Also, for this discussion: we can have packs in some places on this screen that do not look different or explicitly say "packs", but work like Instagram with stickers and packs in the same way in the UI. We have to plan something about this. It is already present, but we can refine it.

  Also, in this grid there is a border and padding given to all the stickers. It looks okay, but maybe we can think of less padding like Instagram. We need to experiment and think of different ways to make it look good. Maybe you can first try it in Figma. Tell me and I will give you access to my Figma files for this project, and from there you can design multiple trial-and-error versions, see which one looks good, and then implement it.
- [ ] **3)** The color scheme is not really a production color palette. It is good, but I don't remember any app that uses that palette. I was thinking of changing it to a different color palette. We need to choose palettes for dark, light, and other modes if they exist, with user-friendly colors, something professional yet funky and Gen Z with a premium feel. Tell me and I will give you Figma access where you can experiment rather than just guessing different palettes.
- [ ] **4)** Hide functionality that is not yet fully developed and working, like "Your sticker twins" and other stuff that exists on the mobile user side. This was just an example; you can search for other functionality that has been tested or is still pending.
- [ ] **5)** I currently like the profile section, with a few suggestions: we can give users a default profile picture randomly, maybe a sticker or some cute baby or animal type, and maybe redesign this profile screen if required. We can make it a bit compact.
- [ ] **6)** The voice stickers are still not visible in my Discovery tab, and like motion stickers, they should also have an icon. Also, I have a question about these voice stickers: can we take any voice, or maybe if I have a movie recording with voice, can I turn it into a sticker, meaning open-source/movie voice? Also, does our editor have voice-embedding functionality? This stuff is popular; we need to let users easily see and do what they want fast. Not everyone wants full image editing; some just want to add a voice or do basic stuff.
- [ ] **7)** Also, Sticker.ly has bigger editing functionality like templates and other editing features that are currently paid, but we can make them free. Copy the same kind of stuff with templates.
- [ ] **8)** The Mine section is a bit dead. Maybe it is good, or maybe we can have 2 sections, or think about how users would know which stickers are from the app and which are their personal ones. We need to study the UX behind this, and you can do research for better usability and understanding for the users using it.
- [ ] **9)** The stickers that are liked and made into a pack in our app should also be easy to navigate. Also, the stickers that are already present on the user's phone that they might have imported into our app: navigating, deleting, and editing the currently installed WhatsApp packs if they exist. We can load all the packs they are using in WhatsApp, delete them from our app, and have it directly reflected in WhatsApp. You need to do deep research about it.
- [ ] **10)** Also, can we add a functionality where we can remove all the stickers (the user's existing ones) with a small backup in case they accidentally deleted them, and when they click sync, all stickers from our app go in with a better format?
- [ ] **11)** Also, for the opening screen when someone opens the app for the first time, I have a few ideas focusing on children- and women-related stickers, like historic women who fought in wars, or maybe a baby with a man's head, or something a little controversial that keeps changing themes. I think it would look classic and everyone would want to explore the app rather than the normal stickers used in Sticker.ly's normal opening screen. We have that reference too; you can go and check it. About these topics, ask me for reference images and ideas; we can discuss this later in depth, and also check whether this idea will work.

## User features needing backend support
- [ ] **1)** Allow and make it easy for users to upload references for pictures and stickers. *(Also requires backend support.)*
- [ ] **2)** When a user reports, add functionality with a ticket number, like "Your report has been submitted and will get a response within 24 hours." *(Ticket generation, email sending, 24-hour auto-takedown, and admin options belong to backend/admin.)*
  - *Built 31 Dec, not released: the number after a report, and "My reports" in Settings. The answer by email waits for the mail switch.*

## Guest upload and cross-user testing
- [ ] Test the functionality for cross-users, with login and without login, to see if it works. Also, have functionality where a guest user can upload without worrying about logging in (quick and fast). Also, test reports and the 24-hour limit so we can test the flow.

## Mobile (new items)
- [ ] **1)** Remove the small icon that shows where the image source is from the UI. I will stop sending that from the backend too.
  - *Checked 30 Dec: the app shows no source icon. The sticker's page says "Source: name" in words, which our own rules ask for, so the words stay.*
- [ ] **2)** How will we differentiate stickers like with motion, with motion and audio, plain stickers, and other types if they exist? We need to implement indicators that are minimalist, so when a user sees one, they automatically know what it is. We can mount them on top of stickers, or top/bottom would be better, because currently 2 small circles hide the sticker in small view.
  - *Built 30 Dec, not released: one small mark. A speaker for sound, a moving dot for motion, both in the same pill. A plain sticker has none.*

## Latest mobile app feedback

- [ ] Verify that a report filed on the phone can be matched to the ticket in admin and that the answer appears in My reports. Email replies still need backend mail support. I think the customer and admin should have different ticket numbers in case a user tries to game it. The email should explicitly say “Customer Request ID” or something like that.
- [ ] I want all pages to look clean. I don’t want metadata tags appearing on my stickers anywhere. It’s a sticker app, not a sponsored app. Check everywhere and remove those.
  - *On main 1 Jan, not seen on a phone yet: no source on any screen, no words under a sticker in Mine or on its own page. Kept: the small moving and sound mark, “AI-generated” and 18+.*
- [ ] Pack names are important. Sticker names matter less, so make them smaller or maybe remove them. The sticker, the Add to WhatsApp button, and the other important actions should stand out. People want to see and add the sticker. They don’t want to see where it came from or what it’s called. Remove those fields from the screens and make a list of the fields we are removing so I can send it to the backend team and they can stop sending them to the frontend to reduce the payload. Also look through the app for other ways to reduce backend payloads or optimize the current app.
  - *On main 1 Jan, not seen on a phone yet. The list of fields for the backend team: [catalogue-payload-review.md](research/catalogue-payload-review.md). The app itself now asks for a quarter less per page.*
- [ ] Remove where the sticker was uploaded from and the source. Give the name less prominence. It can use a smaller font.
  - *Released 1 Jan (`f72bcb2`): no source on any screen. A sticker’s name is no longer written anywhere but on the sticker.*
- [ ] Move Report for stickers into the three-dot menu. When I tap the three dots in the right corner, the menu opens in the left corner. It looks bad and feels like a UI bug. Check for similar issues throughout the app and fix them.
  - *Released 1 Jan (`f72bcb2`). The menu opens at the right. Report is the only thing in it now.*
- [ ] Tags get too much prominence when I open a sticker. Users don’t need to see them by default. Remove them from view, or maybe show a small Tags dropdown that expands to show them in a comma-separated list.
  - *On main 1 Jan, not seen on a phone yet: a small “Tags” on the “More like this” line opens them as one line with commas.*
- [ ] When I open a sticker, there is too much space between the current sticker and the stickers below. That might make users go back instead of exploring. Reduce the gap. Removing some of the other things on the page might already help.
  - *On main 1 Jan, not seen on a phone yet: “Tags” moved into the line below, the words under the sticker went.*
- [ ] When I open a sticker, I can’t press and hold or tap it to add it directly to my Likes.
  - *On main 1 Jan, not seen on a phone yet: a tap or a hold likes it, with a heart over the sticker. One with a sound plays it on a tap. The second heart button went.*
- [ ] Remove the “Back to Discover” button from the top-right corner when I open a sticker. I don’t think it’s needed.
  - *Released 1 Jan (`f72bcb2`).*
- [ ] I like that opening a sticker replaces the bottom navigation with Like, Save, and Send. Those actions are easy to reach, and the custom bar looks great. I also like the idea of keeping the main bottom bar with Home, Discover, +, Mine, and Profile visible. Someone viewing a sticker should be able to go straight to Home or Mine without pressing Back first. I like both approaches and feel like we’re compromising something either way. Research what would work better and whether there are alternatives, without relying on a “Back to Discover” button at the top.
  - *Three drawings to choose from: [row 4](design/options-2027-01-01/row%204%20Sticker%20bottom.svg). Built on the branch `feature/suggested-designs`, waiting for the owner’s choice: the tabs stay, and Like, Save and Send hang under the sticker.*
- [ ] How does “More like this” work? Is it connected to anything on the backend?
  - *Yes: the server picks up to 30 stickers that are like it (`related_stickers`). If that fails or finds nothing, the newest of the same category show.*
- [ ] Remove the Your packs and Saved stickers sections from Home. There’s a dedicated Mine tab, so those sections repeat what’s already there.
  - *Released 1 Jan (`f72bcb2`).*
- [ ] Keep Ready to Send, the circles at the top, such as LOL, Gussa, and Sad, and the search bar on Home. Remove the rest. Improve the Ready to Send UI. There’s a gap around the circles at the top, and the square stickers look bad against their circular backgrounds. Fix how the stickers sit in the circles.
  - *On main 1 Jan, seen on the owner’s phone that evening: photos fill the circle, cut-outs sit whole inside it. Ready to Send is two cards side by side, with Send under the sticker instead of on its words.*
- [ ] The light green or neon colour on the active tab looks okay on a light background, but it looks worse in dark mode. The active background sometimes doesn’t look perfectly round. It may need more padding or a better shape, maybe a square or a colour that fills the whole tab. Research colour palettes and combinations that suit the app. Try multiple options in Figma or another tool, including alternatives to the light blue and skin-tone colours behind stickers.
  - *On main 1 Jan, not seen on a phone yet: more padding. Colours and shapes to choose from: [row 1](design/options-2027-01-01/row%201%20Palettes.svg) and [row 3](design/options-2027-01-01/row%203%20Active%20tab.svg). Built on the branch `feature/suggested-designs`, waiting for the owner’s choice: calmer lime, a soft glow at night, a rounded square, and one quiet tile behind every sticker.*
- [ ] If possible, make all the stickers at the top of Home moving stickers.
  - *On main 1 Jan, not seen on a phone yet: every circle that has a moving sticker for its word plays. A still one stays where only it says the word.*
- [ ] Replace the “Edit profile” text on Home with a small icon on the profile picture. Tapping the picture should open a small pop-up where users can edit their picture and name.
  - *On main 1 Jan, not seen on a phone yet: a pencil on the picture. The pop-up was there already.*
- [ ] Screen names such as Home, Mine, and Profile are written at the top of their screens. I don’t think those headings are necessary.
  - *Released 1 Jan (`f72bcb2`).*
- [ ] The right side of the profile card on Home is empty. Do a deep dive into what might help Gen Z users feel invested in the app and want to keep it installed. Ideas include a score, a saved-sticker count, a background picture, something 3D, or a simple 18+ profile. Maybe people could help a dog or cat by using the app, or a little dog or cat could walk around the top, bottom, or sides of the screen. It could also be something simple like a gullak.
  - *Four drawings to choose from: [row 6](design/options-2027-01-01/row%206%20Profile%20card.svg). Built on the branch `feature/suggested-designs`, waiting for the owner’s choice: the number of saved stickers, large; “Made by you” is a count of its own.*
- [ ] There are small UI issues throughout the app with background and content colours, borders, markings, padding, and colour combinations across themes. For example, when I open the + menu, the folded bottom-right corner of the Photo / Cutout + Caption card is hard to see because it’s white. The content on the neighbouring Video / GIF card is barely visible against its black background. Find these issues across the app and plan the fixes. Take screenshots if helpful, compare them in Figma, and try different colour combinations.
  - *Built on the branch `feature/suggested-designs`, waiting for the owner’s choice: on the + menu the folded corners and the small words are at full strength, and its button is lime at night.*
- [ ] Review basic navigation, Back behaviour, and UX across the app. For example, if I tap Search and the keyboard opens, pressing Back hides the keyboard but leaves a blinking cursor in the search bar. Pressing Back again currently exits the app. The search field should at least lose focus so the cursor stops blinking, and the small icon that appears in the search bar should also go away. Look for other navigation issues like this. Do a deeper phone review when you have access.
  - *On main 1 Jan, not seen on a phone yet: Back from a search puts the keyboard and the cursor away together, and never leaves the app from there.*
