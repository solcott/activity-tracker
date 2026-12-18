# Design

## Context

See proposal.md for why. What this builds on:

- **The image routes** (`api/BlobRedirects.kt`). `GET /img/avatar/{did}/{cid}` redirects to the PDS's `com.atproto.sync.getBlob` while the CID is the athlete's current, served avatar. `GET /img/media/{did}/{cid}` does the same for a photo on a public, served activity, gear item, trail or site report or path (`isPublicActivityMedia`). For anything else it needs a URL signed for one viewer (`PrivateMediaTokens`: `viewer`, `exp`, `sig` over DID, CID, viewer and expiry), re-checks that viewer's access as of the request (`visibleMediaOrigin`: activity tiers through `visibleTo`, gear through `gearVisibleTo`, club threads, a moderator's grant), fetches the blob from the tier space as a member (`MemberSpaceBlobs`, with a 64 MB in-memory cache by CID), checks it against the CID and serves it `private` until the URL expires, `nosniff` and sandboxed.
- **What clients upload** (`app/edit/PhotoCompression.kt`): WebP where the platform can write it, JPEG otherwise, at most 2048 px on the long edge and 2 MB (`feed.activity#image`'s `maxSize`), metadata dropped. Club thread images may also be PNG.
- **Where photos draw.** An activity card's mosaic is 200dp tall (280dp once the card is 480dp wide) with photos stacked beside the route (`feed/feed-cards`); avatars are 24 to 96dp; the gallery (`PhotoViewer`, iOS `MediaGalleryView`) zooms. Compose draws with Coil 3 (`AsyncImage`, one `ImageLoader` set in `App.kt` with `HeldPhotoFetcher`); iOS with Nuke (`RemoteImage`, whose `maxSize` tiles and avatars already pass so Nuke decodes small).

## Goals / Non-Goals

**Goals:**
- A card downloads roughly the pixels it draws, on every client.
- A thumbnail reaches exactly the viewers its photo reaches, and is cached no more widely.
- No new stored data: nothing derived from a photo outlives the process.

**Non-Goals:**
- A CDN or object storage for thumbnails.
- A lexicon field for thumbnails.
- Changing what a card shows, or the gallery's full-size photo.

## Decisions

### 1. One route, an optional `size`, five buckets
`size` goes on the existing routes rather than a new path, so a thumbnail runs through the very checks its photo does and there is one code path to review. `size` is in pixels and names the shorter edge the client needs: a client covering a box of W×H pixels asks for `max(W, H)`, which fills any box with any photo shape when cropped. The AppView snaps it up to the next of 160, 320, 480, 720 and 1080, and anything above 1080 to 1080, so each photo has at most five variants and the cache key space is bounded. A `size` that isn't a positive integer is ignored, as if absent.

A photo whose shorter edge is already at or below the bucket is not resized: the route answers as it does without a size (the redirect, or the original bytes).

*Alternatives:* a `/img/thumb` path (two copies of the admission logic to keep in step); a free `w` (unbounded variants, an easy way to make the AppView resize the same photo many times); a thumbnail URL in views (a lexicon change, and the server doesn't know the size each client draws).

### 2. The library: JPEG out, pure Java (chosen by the user)
The AppView must decode WebP and JPEG (and PNG for club thread images), scale with good filtering, and encode the result. The JDK's ImageIO reads JPEG and PNG but not WebP, and writes JPEG and PNG but not WebP. Thumbnailator (`net.coobird:thumbnailator`, MIT) is already in `libs.versions.toml` for the segment importer and does the scaling over ImageIO. The choice is the output format and what brings WebP decoding:

| Option | Decodes WebP with | Encodes | Native code | Notes |
|---|---|---|---|---|
| **A. JPEG out** (recommended) | TwelveMonkeys `imageio-webp` (BSD-3, pure Java, a plug-in ImageIO finds) | JPEG through ImageIO; PNG where the image has transparency | None | Smallest change. A 480 px JPEG at quality 80 is about 30–60 KB, against a 0.5–2 MB original. |
| B. WebP out | `com.github.usefulness:webp-imageio` (Apache-2.0, libwebp over JNI, native libraries for Linux, macOS and Windows in the jar) | WebP | libwebp in the jar | About 25–35% smaller than A's JPEG at the same quality. JNI in the AppView; a crash in libwebp takes the process down. |
| C. libvips | `app.photofox.vips-ffm:vips-ffm-core` (FFM, JDK 22+; the AppView runs 25) | WebP, JPEG, AVIF | libvips installed in `docker/appview.Dockerfile` | Fastest and lightest on memory (streams, shrinks on load). Adds an OS package to the image and to every developer machine running the AppView. |

Scrimage was looked at and set aside: its WebP support shells out to bundled `cwebp` binaries per image.

**Chosen: A** (the user's choice, 2026-12-17). The savings that matter come from the resize (a 2048 px photo to 480 px is about 18 times fewer pixels); WebP over JPEG adds a quarter on top of that and costs native code in a server that parses untrusted images. Every client decodes JPEG. If the AppView's CPU or memory later shows the resizes hurting, C is the step up, behind the same `PhotoThumbnails` interface. Versions are checked on Maven Central when the dependency is added.

### 3. The same admission first, then the size
The `size` branch sits after each route's existing check:
- **Avatar** and **public media**: after `isCurrentAvatar` / `isPublicActivityMedia` pass, the AppView fetches the blob from the PDS (`sync.getBlob` through `GuardedHttp`'s client, the PDS from `PdsLookup`), refuses one over 16 MB, checks it against the CID (`blobMatchesCid`, as for space blobs: the PDS is untrusted) and resizes it. Sent `Cache-Control: public, max-age=86400`, as the redirect is.
- **Non-public media**: after the signature and `visibleMediaOrigin` pass and `SpaceBlobs` returns bytes matching the CID, the AppView resizes those bytes. Sent `Cache-Control: private, max-age=<seconds until the URL expires>`, as the full photo is.
- Both answer with `X-Content-Type-Options: nosniff` and the sandboxing CSP, and the type of what was encoded.

A request whose check fails gets the same 404 it gets today, size or not, so a size never tells anyone more than the full URL would.

### 4. In memory only, keyed by content
Results are cached in a Caffeine cache weighed by bytes (64 MB by default, `APPVIEW_THUMBNAIL_CACHE_MB`), keyed by DID, CID and bucket. Its values are bytes derived from immutable content, and every request checks access before reading it, so the cache never needs invalidating for correctness: when an activity is narrowed, deleted or taken down, the check refuses before the cache is read, and the entry ages out. Nothing is written to Postgres or disk, so a private photo's thumbnail is gone at the latest when the process restarts, as `MemberSpaceBlobs`' cache already is.

One resize per key runs at a time (a map of in-flight deferreds, as `ActivityStreamsViews` shares stream fetches, so a fetch failure or timeout is shared but never cached; an image that is already small, too large or undecodable is cached as such, since its content never changes), and a semaphore of `availableProcessors` bounds resizes across keys; requests waiting on it past 5 seconds fall back (decision 6).

### 5. Decoding untrusted images safely
Before decoding, the AppView reads the image's dimensions from its header (`ImageReader.getWidth/getHeight`) and refuses one over 40 megapixels or with either edge over 8192 px. It decodes with subsampling when the source is at least twice the target (ImageIO's `ImageReadParam.setSourceSubsampling`, Thumbnailator's fast path), so a 2048 px photo is never held at full size when a 320 px one is wanted. Animated WebP is decoded as its first frame. Output carries no metadata (ImageIO's JPEG writer writes none unless given it).

### 6. Failure falls back to the full photo
If the fetch, the decode or the encode fails, or the resize waits too long, the route answers as without a size: a public photo or avatar redirects, a non-public photo's original bytes are served (already fetched). A card then shows the photo it shows today. Failures are counted (`appview_thumbnail_failures_total` by reason) so a decoder gap shows up on `/metrics`.

### 7. Clients ask for what they draw
- **Compose (Android, desktop, web).** A Coil `Interceptor` (`ThumbnailInterceptor`, added in `UseHeldPhotoImageLoader`'s `components`) reads `chain.size`; when both dimensions are known pixel sizes and the request's data is a URL on the AppView's `/img/media/` or `/img/avatar/` path, it adds `size=<bucket>` to the URL (keeping any signature) and proceeds with the rewritten request. Coil's memory cache keys by the rewritten URL, so a 320 px avatar and a 1080 px card photo are separate entries. `Size.ORIGINAL` (the gallery's `ZoomImage`) and `heldphoto:` URLs pass through untouched. Bucket snapping is in shared code (`app.media.PhotoSizes` in `:app-common-api`) so the iOS shell uses the same buckets.
- **iOS.** `RemoteImages.request(for:maxSize:scale:)` adds the same `size` when `maxSize` is given, from `max(width, height) × scale`. `MediaPhotoTile`, avatars and `PickedPhotoThumbnail` already pass `maxSize`; the gallery doesn't and keeps the full photo.
- **Older AppViews** ignore `size`, so a client never depends on it.

## Risks / Trade-offs

- **CPU on the AppView** for the first view of each photo at each bucket → bounded by buckets, the per-key single flight and the semaphore; the cache serves repeats; per-address rate limits cover `/img`. A burst of new photos in a popular feed costs one resize per bucket each.
- **Memory**: a decode of a 2048 px photo is about 16 MB of pixels → subsampled decoding, the pixel cap and the semaphore bound it to a few such at once.
- **A decoder bug on hostile input** → pure-Java decoding (option A) fails with an exception, which falls back; the size and pixel caps stop decompression bombs before decoding.
- **Public thumbnails stay in HTTP caches for a day** after an activity is narrowed or deleted, as the redirect's target does today. Not widened by this change.
- **More bytes through the AppView**: today a public photo is a redirect and the PDS sends the bytes; with a size, the AppView sends them. A thumbnail is a few percent of the original, so total transfer still falls.

## Migration Plan

Ship the AppView first: older clients send no `size` and see no change. Then the clients. Rollback is removing the client interceptor or the route branch; there is no stored state.

## Open Questions

None. Decision 2's library was settled as A.
