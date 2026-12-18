# Proposal

## Why

The December 2026 UI audit found that feed and activity cards download every photo at full size. Clients upload photos at up to 2048 px and 2 MB, and a card draws them in a tile about 140 to 280 points across, so a phone scrolling the feed downloads and decodes ten to thirty times more pixels than it shows. Avatars are worse: a 40-point circle may load a 1 MB blob. `/img/media` and `/img/avatar` (`api/BlobRedirects.kt`) only redirect to the PDS's `sync.getBlob` or, for a non-public photo, serve the blob's bytes from the tier space, so there is nothing smaller to ask for.

## What Changes

- **The AppView serves photos and avatars resized.** `/img/media/{did}/{cid}` and `/img/avatar/{did}/{cid}` take an optional `size`, which the AppView snaps up to one of a few buckets (160, 320, 480, 720 and 1080 px). With a size, it fetches the blob, scales it so its shorter edge is the bucket (never up), re-encodes it without metadata and serves those bytes, keeping recent results in memory. Without a size, both routes behave as they do now.
- **A thumbnail is admitted exactly as its photo.** The size changes only how many pixels come back, never who gets them: the route runs the same checks first (a public photo's `isPublicActivityMedia`, a non-public one's signature and `visibleMediaOrigin` re-check, the avatar's `isCurrentAvatar`), and a non-public photo's thumbnail is fetched from the tier space and sent `Cache-Control: private` until its URL expires, as the full photo is. Signed URLs stay signed over the DID, CID, viewer and expiry, so a client adds `size` to the URL it already has.
- **Cards ask for the size they draw.** On Android, desktop and web, a Coil interceptor adds the bucket for the size Coil resolves for each image to AppView image URLs, so every card, row and avatar loads a thumbnail with no change at its call site. On iOS, `RemoteImages.request` adds it from the `maxSize` the tiles and avatars already pass. The photo gallery, which zooms, still loads the full photo.
- **Thumbnails fail soft.** When the AppView can't resize a photo (an image it can't decode, one too large, a PDS that is down), it answers as it would without a size, so a card never loses a photo it shows today.

Out of scope: a CDN in front of the AppView, a thumbnail URL in the lexicon views (clients build it from the URL they already get), video, and resizing the route map tiles, which are drawn on the device.

## Design round

None. Cards look the same; only the bytes behind each image change.

## Capabilities

### New Capabilities
- `feed/photo-thumbnails`: the `size` parameter on the AppView's image routes, its buckets, admission identical to the full photo, caching, the fallback, and clients asking for the size they draw.

### Modified Capabilities
None. `feed/activity-visibility`'s photo requirements keep holding: a thumbnail is never served where its photo isn't.

## Impact

- **AppView:** `api/BlobRedirects.kt` (the `size` branch on both routes), a new `api/PhotoThumbnails.kt` (fetch, decode limits, resize, encode, in-memory cache with one resize per key at a time), the public blob fetched from the PDS through `GuardedHttp`'s client and checked against its CID as `SpaceBlobs` blobs are. No migration, no lexicon change, nothing written to Postgres or disk.
- **Libraries:** a WebP decoder for the JVM (clients upload WebP), and an encoder for the output format. The user chose pure Java (design.md, decision 2): TwelveMonkeys `imageio-webp` to read WebP and Thumbnailator, already in the repo, to scale and write JPEG.
- **Clients:** a Coil `Interceptor` registered in `App.kt`'s image loader (`:app-common-ui` or `composeApp`), a shared URL helper beside `MediaUrls`' client counterpart, and `RemoteImages.request` on iOS. No screen changes.
- **Rules:** `.agents/rules/privacy-model.md` and `appview-visibility.md` say what the routes serve with a size and that derived bytes are held only in memory.
- **Load:** resizing costs AppView CPU. The bucket set bounds how many variants one photo has, the cache keeps each once, and a semaphore bounds resizes at a time; the existing per-address rate limit covers `/img`.
