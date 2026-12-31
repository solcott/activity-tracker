# Tasks

## 1. Shared rules

- [x] 1.1 Choose the header's form and height from the window's size and text scale in shared code; verify a phone upright and on its side, 610, 840 and 1200dp, a small phone and the largest text
- [x] 1.2 Name the letter's colour and the shade beside the header colours in Compose and iOS; verify contrast tests over white, black and mid-grey photos
- [x] 1.3 Check that every list asks the image route for its avatar's size, then raise the photo limit to 1,080 pixels with the quality step; verify a photo over the byte limit, a small one and one with a location
- [x] 1.4 Add samples: a photo, none, one that fails, blurred, a long name, a withheld name, all badges, an organization, blocked

## 2. iPhone, then a look together

- [x] 2.1 Build the portrait in `ProfilePage` and `OrganizationHeader`, with the bar taking the name once it has scrolled away; verify snapshots light, dark and at an accessibility size
- [x] 2.2 Build the letter, loading, failed and blurred states; verify Show reveals the photo and VoiceOver skips the letter
- [x] 2.3 Run it on the iPhone simulator with real photos, scrolled, pulled down and turned on its side, and show the user before group 3

## 3. Android, desktop and web

- [x] 3.1 Add `ProfilePortrait` and use it in both headers on `HeaderPage`; verify UI tests for each sample, the bar taking the name, and that the You tab doesn't change
- [x] 3.2 Build the band and the pane's portrait; verify at 610, 840 and 1200dp and in a short window
- [x] 3.3 Draw it under the web's bar with no strip, signed in and out; verify `WebShellTest` and the page's one heading
- [x] 3.4 Check keyboard focus on the bar's buttons, Show and the badges over a light photo

## 4. iPad

- [x] 4.1 Head the 400pt pane with the portrait; verify iPad snapshots both ways up and beside the sidebar

## 5. Finish

- [x] 5.1 Update DESIGN.md: a "Profile portrait" section, the third page that opens on a header of its own, and Organization page; verify `impeccable context` reports no stale map
- [ ] 5.2 Re-record the changed Android references and iOS snapshots and look at every one
- [ ] 5.3 Run the finish review, then the full `check` and `scripts/ios-test.sh`
