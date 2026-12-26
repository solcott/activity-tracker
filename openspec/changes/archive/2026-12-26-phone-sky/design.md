# Design

## D1. One palette and one set of ranges, in Kotlin
`SkyPalette` and `SkyRanges` hold the colours, the default ranges' points and how a day's time becomes a height. Compose and SwiftUI both draw from them, so the web, Android and iOS can't drift. iOS's catalog colours are held to the palette by a Swift test.

## D2. The sky is asked for, never inferred
A page passes its sky to its bar. Pages shown alone, such as Leave, are a stack's first page too, and must keep a plain bar.

## D3. The violet bar stays when the page scrolls
The scene scrolls away and the title's bar stays violet. A bar turning plain would change the status bar's icons mid-scroll.

## D4. On iOS the sky is the list's first section header
The system's bar can't hold a scene, and a list cuts each row to its card's rounded corners. So the scene is a section's header drawn out to the screen's edges, with violet behind the list from there up. The title is a heading in the scene, and the bar shows it once that has scrolled away, since a coloured bar hides the system's large title. The bar's buttons sit on the violet with no glass, which turned lilac under white icons. What must outlive the header (the heights last seen) belongs to the page, since a list drops what scrolls away. On a wide iPad one low sky stays above both columns, since a sky that left with one column would leave the other hanging, and the title is in the bar over it.

## D5. Only a sideways slide reads days
A slide that starts up or down is the page's scroll. A tap reads one day.
