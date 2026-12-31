# Design

## Context

Another athlete's profile shows an 80dp photo beside the name on a plain page. The You tab has the sky, a club its coloured header and an activity its dusk one. `HeaderPage` and `PageHeader.UnderPhoto` already draw a bar over a club's cover photo, with `OverPhoto` backings behind its buttons.

On Dec 30, 2026 the user chose A, the portrait, over a very large name on dusk (B) and a colour taken from the photo (C). Sketches: `.impeccable/mocks/decision/profiles-options.html`, column A.

## Goals / Non-Goals

**Goals:**
- A profile is a person first: their photo is the page's opening.
- Every athlete gets a finished header, photo or not.

**Non-Goals:**
- A second photo for the profile, cropping or a focal point.
- New data, or any change to what a viewer may see.

## Decisions

### D1. The header's size
On a phone it is as tall as the window is wide, at most 400dp and at most 55% of the window's height. The photo fills it, cropped from its centre. It grows when the words need more room.

| Window | Header |
|---|---|
| Phone upright, under 600dp | edge to edge, square, under the status bar and page bar |
| 600 to 839dp | a dusk band, a 160dp square photo with 12dp corners beside the words |
| Short (under 500dp tall) | the same band with a 96dp photo |
| 840dp and wider | heads the 400dp pane, square, 12dp corners, under the page's own bar |

### D2. The words and the shade
Name at 40sp bold, 32sp when it takes more than one line, the handle and badges under it, 16dp in from the sides and foot. The shade is the header's black-violet at 80% from the words' top down, easing to nothing over the 96dp above. Over a white photo that keeps the name above 9:1 and the muted handle above 5:1. It is measured from the words, so it grows with them. The bar's buttons take `OverPhoto`. Where the photo runs under the status bar, a second black shade, 55% at the top and gone 110dp down, keeps the status bar and those buttons clear of a very white photo.

### D3. No photo
Dusk, with the first letter of the name at about 420dp, cropped by the trailing edge, in a lifted dusk `#4A3A78`. The letter is the one the avatar's placeholder uses. A blurred, blocked or withheld photo follows what `Avatar` does today, drawn at the header's size.

### D4. Follow stays on the page
Follow keeps its place under the counts, in the page's violet. On the photo it would need a second button style and would sit over faces.

### D5. The portrait everywhere but the You tab
A profile pushed over a tab, opened by a link or shown signed out gets the portrait, the athlete's own included. The You tab keeps the sky, since it is a tab's first page. On a wide window the You tab doesn't change.

### D6. Larger photos
`EditProfileLimits.avatarPixels` goes from 512 to 1,080, with a quality step down when a file is over the lexicon's 1,000,000 bytes. The header asks the image route for the size it draws. Lists already ask for theirs, which a task checks before the limit changes. A Bluesky photo taken over at onboarding is used as it is. *Alternative:* keep 512. Rejected: a phone 392dp wide at 3x draws 1,176 pixels.

## Risks / Trade-offs

- [Photos saved before are soft] → they stay soft until replaced. The app has two people on it, so nothing is migrated.
- [The name can cover part of a face] → the words keep to the foot, and most portraits have the face above it. Checked with real photos in the first look.
- [Follow starts lower on a small phone] → the 55% cap keeps the counts in the first view on a phone 640dp tall.
- [A logo cropped in an organization's header] → a square logo fills a square header whole on a phone and in the pane. The shade covers its foot.

## Open Questions

None.
