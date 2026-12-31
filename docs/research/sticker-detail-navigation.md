# Sticker detail navigation research

## What the app does today

Home, Discover, Mine and Profile use a bottom navigation bar. Sticker details replace it with Send, Save and Like. Back returns to the previous detail or list, preserving its position. In landscape the main navigation becomes a left rail. The portrait destination bar is 60 dp tall and the sticker action row has 48 dp controls plus vertical padding. Stacking both would reserve about 124 dp before system insets.

## Options

| Option | Quick switching | Sticker actions | Space on a short screen |
|---|---|---|---|
| Current detail bar | Back is needed before switching tabs | One tap at the bottom | Most space for artwork |
| Persistent tabs plus action bar | One tap to Home or Mine | One tap above the tabs | Two stacked bars reduce the visible area |
| Tabs plus actions in the content | One tap to Home or Mine | Actions stay with the artwork, but may scroll away | One persistent bar |
| Tabs plus a compact floating action | One tap to Home or Mine | Send remains reachable, Save and Like need a clear place | Needs visual and accessibility testing |

Apple recommends a stable tab bar for destinations and a separate toolbar for actions. Material recommends preserving a destination’s scroll and search state when switching tabs. In a compact landscape window a side rail saves vertical space.

## Proposed comparison

Prototype persistent tabs with a separate action row in portrait and a left rail with a bottom action row in landscape. Compare it with persistent tabs and actions attached to the sticker itself. Preserve Discover’s scroll, filters and swipe position when switching, and keep the current Back path between related stickers.

Try both at 320 dp and at a large text size, with a short landscape viewport and screen readers. Measure whether a person can find Home and Mine, send, save, like, report, and return to the same sticker. Record the visible artwork area and accidental taps. The final choice needs the owner’s review and a phone pass.

## Sources

- Apple, [Tab bars](https://developer.apple.com/design/human-interface-guidelines/tab-bars) and [Toolbars](https://developer.apple.com/design/human-interface-guidelines/toolbars).
- Material Design, [Navigation bar guidelines](https://m3.material.io/components/navigation-bar/guidelines).
- Android Developers, [Responsive navigation](https://developer.android.com/develop/ui/views/layout/build-responsive-navigation).
