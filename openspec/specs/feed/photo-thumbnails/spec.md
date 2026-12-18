# feed/photo-thumbnails Specification

## Purpose

Lets clients load photos and avatars from the AppView at about the size they draw them: an optional `size` on the image routes, snapped to a few buckets, admitted exactly as the full photo, held only in memory, falling back to the full photo, and asked for by every card at the size it draws.

## Requirements

### Requirement: The image routes serve a photo resized
`GET /img/media/{did}/{cid}` and `GET /img/avatar/{did}/{cid}` SHALL accept an optional `size` in pixels, snapped up to the next of 160, 320, 480, 720 and 1080 (above 1080, 1080; not a positive integer, ignored). With a size, the AppView SHALL answer with the image scaled so its shorter edge is the bucket, keeping its shape and dropping metadata, and SHALL answer an image already that small as without a size. Without one, both routes SHALL answer as before this change.

#### Scenario: A card photo
- **WHEN** a client asks for alice's public ride photo, 2048 by 1536 px, with `size=420`
- **THEN** the AppView answers with that photo at 640 by 480 px

#### Scenario: An odd size
- **WHEN** a client asks for the same photo with `size=5000`
- **THEN** the AppView answers with it at 1440 by 1080 px

#### Scenario: Already small
- **WHEN** a client asks for a 300 by 300 px avatar with `size=480`
- **THEN** the AppView redirects to the avatar's blob on the PDS, as without a size

#### Scenario: Not a size
- **WHEN** a client asks for a photo with `size=large`
- **THEN** the AppView answers as without a size

### Requirement: A thumbnail is admitted exactly as its photo
The AppView SHALL serve a resized image only to a request the same route would serve the full image to, checked as of the request before anything cached is read, and SHALL answer a request it would refuse without a size with the same refusal. A non-public photo's resized image SHALL need the URL signed for the viewer, as the full photo does, with `size` outside what is signed, and SHALL be read from the tier space as the AppView's member credential reads the full photo.

#### Scenario: Followers photo, a follower
- **WHEN** bob, who follows alice, loads the signed URL of a photo on her Followers activity with `size=320`
- **THEN** he gets the photo resized

#### Scenario: Followers photo, unsigned
- **WHEN** someone asks for that photo with `size=320` and no signature
- **THEN** the AppView answers 404, as it does without a size

#### Scenario: Narrowed after caching
- **WHEN** alice narrows that activity to Only me after bob's thumbnail was cached, and bob loads his still-unexpired URL again
- **THEN** the AppView answers 404

#### Scenario: Taken down
- **WHEN** a public activity is taken down and a client asks for its photo with a size
- **THEN** the AppView answers 404, as it does without a size

#### Scenario: Not the current avatar
- **WHEN** a client asks for a DID's former avatar with a size
- **THEN** the AppView answers 404

### Requirement: A thumbnail is cached no wider than its photo
A resized public photo or avatar SHALL be sent `Cache-Control: public, max-age=86400`. A resized non-public photo SHALL be sent `Cache-Control: private` with a max-age no longer than its URL has left. Every resized image SHALL be sent with `X-Content-Type-Options: nosniff` and a sandboxing `Content-Security-Policy`, as non-public photos are now. The AppView SHALL keep resized images only in a bounded in-memory cache, never in its database or on disk.

#### Scenario: Private thumbnail headers
- **WHEN** bob loads his Followers-photo thumbnail 10 minutes before its URL expires
- **THEN** it comes with `Cache-Control: private, max-age=600` or less

#### Scenario: Restart
- **WHEN** the AppView restarts
- **THEN** no resized image survives it

### Requirement: The AppView reads the image it resizes as untrusted
The AppView SHALL resize only bytes that match the blob's CID, SHALL refuse to decode an image over 40 megapixels or with an edge over 8192 px, and SHALL decode only the first frame of an animated image.

#### Scenario: A PDS sends other bytes
- **WHEN** alice's PDS answers `getBlob` for her photo's CID with bytes that don't match it
- **THEN** no resized image is made from them, and the route answers as without a size

#### Scenario: A decompression bomb
- **WHEN** a photo's header says it is 30000 by 30000 px
- **THEN** the AppView doesn't decode it and answers as without a size

### Requirement: Resizing falls back to the full image
When the AppView can't fetch, decode or encode an image it would resize, or can't start the resize within 5 seconds, it SHALL answer as without a size, so a client shows every image it showed before this change.

#### Scenario: PDS down for a public photo
- **WHEN** alice's PDS doesn't answer and a client asks for her public photo with a size
- **THEN** the AppView redirects to the blob on her PDS, as without a size

#### Scenario: An image it can't decode
- **WHEN** a club thread image is in a format the decoder can't read
- **THEN** the AppView serves the original image to a viewer who may see it

### Requirement: One resize per image and size at a time
The AppView SHALL resize each image at each bucket at most once at a time, sharing the result with every request waiting on it, and SHALL bound how many resizes run at once.

#### Scenario: A photo in many feeds
- **WHEN** fifty clients ask for the same new photo at the same bucket at once
- **THEN** the AppView resizes it once and answers all fifty

### Requirement: Clients load images at the size they draw
Clients SHALL ask the AppView's image routes for the size they draw an image at, in pixels: the larger of the drawn width and height, so a cropped image fills its box. A card's photos, avatars and every other image drawn from those routes SHALL ask for a size. The photo gallery SHALL ask for the full photo. A photo the device holds (`heldphoto:`) and a URL to a PDS SHALL load as before.

#### Scenario: Feed card on a phone
- **WHEN** bob's phone, at 3 pixels a point, draws a card photo tile 140 by 200 points
- **THEN** it asks for the photo with a size the AppView snaps to 720

#### Scenario: Avatar
- **WHEN** a card draws alice's avatar at 40 points on a 2× screen
- **THEN** it asks for her avatar with `size` of 80 or its bucket, 160

#### Scenario: Gallery
- **WHEN** bob opens the photo from the card
- **THEN** the gallery loads it at full size

#### Scenario: Older AppView
- **WHEN** a client asks an AppView that doesn't know `size` for a photo with one
- **THEN** it gets the full photo and shows it
