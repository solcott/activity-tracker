# Bolder profiles

## Why

On a phone, an athlete's own profile opens on the violet sky with their photo standing on its edge. Everyone else's opens on a plain page with a small photo and a line of text, so the people an athlete follows look less finished than they do. A club's page and an activity's page already open on a band of colour, and a person's should too.

## What Changes

- Every profile but the You tab opens on the athlete's photo, edge to edge on a phone, with their name, handle and badges over its foot. Organizations get the same header.
- With no photo, a very large initial stands on the app's dusk instead.
- The bio, sports, counts, Follow and About keep their order under it.
- In a wide window the portrait heads the side pane. In between, and on a phone on its side, it is a band with the photo beside the words.
- Signed out on the web, a profile opens the same way.
- New profile photos are saved at up to 1,080 pixels, where 512 was the limit, so they stay sharp at this size. Photos saved before stay as they are.

Out of scope: a cover photo or colour that an athlete picks, any new figure about another athlete, the You tab, cropping a photo, and what a viewer may see.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `profile/profile-page`: the header's look on another athlete's profile, narrow and wide
- `profile/signed-out-profile`: the same header on the web signed out
- `profile/private-details`: the size a profile photo is saved at
- `dev/ios-swift-interop`: the same size in iOS's compressed photo
- `ui/web-shell`: a profile's header under the site's bar

## Impact

- **Compose:** a new `ProfilePortrait` used by `ProfileHeaderUi` and `OrganizationHeaderUi`, and the page's bar, on `HeaderPage` and `HeaderColors`.
- **Photos:** `EditProfileLimits`' pixel limit, for both UIs. The AppView already resizes avatars for lists (`feed/photo-thumbnails`).
- **iOS:** `ProfilePage`, `OrganizationHeader`, on `HeaderColors`.
- **Design:** DESIGN.md says only an activity's and a club's page open on a band of colour. A profile becomes the third.
- No lexicon, AppView, database or permission change.
