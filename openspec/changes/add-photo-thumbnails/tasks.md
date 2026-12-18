# Tasks

## 1. Before starting

- [x] 1.1 Add TwelveMonkeys `imageio-webp` (newest release on Maven Central) to `gradle/libs.versions.toml` with a comment naming its license and use, and Thumbnailator to `server/appview`'s dependencies. Verify `./gradlew :server-appview:dependencies` resolves them and `sortDependencies` passes.

## 2. AppView

- [x] 2.1 `api/PhotoThumbnails.kt`: bucket snapping (`PhotoSizes` shared with clients in task 3.1, or a server copy checked against it by a test), header-only dimension read with the 40-megapixel and 8192 px caps, subsampled first-frame decode, scaling to the bucket's shorter edge without upscaling, JPEG (PNG with transparency) encode without metadata. Verify unit tests cover each bucket, no upscale, the caps, an animated WebP, a PNG with alpha, and that output carries no EXIF.
- [x] 2.2 The cache and limits: a Caffeine cache weighed by bytes, with in-flight loads shared through a map of deferreds (`APPVIEW_THUMBNAIL_CACHE_MB`, default 64), keyed by DID, CID and bucket; one load per key; a semaphore of `availableProcessors` with a 5-second wait; failure counters by reason. Verify tests show fifty concurrent requests make one resize, and a resize that can't start in time falls back.
- [x] 2.3 Public blobs: fetch `sync.getBlob` from `PdsLookup`'s PDS through `GuardedHttp`'s client, refuse over 16 MB, check `blobMatchesCid`. Verify tests cover a mismatched body and an unreachable PDS falling back to the redirect.
- [x] 2.4 Wire `size` into `avatarRoutes` and `mediaRoutes` after each existing check, with the headers in spec "A thumbnail is cached no wider than its photo". Verify `:server-appview:test` (H2) covers every scenario of `feed/photo-thumbnails` on the AppView side: each admitted path (public activity, gear, trail report, path, avatar, a follower's signed Followers photo, a moderator's grant, a club thread image), each refusal matching its no-size answer (unsigned, expired, narrowed after caching, taken down, former avatar, blocked viewer), the headers, and the fallbacks.
- [x] 2.5 Update `.agents/rules/privacy-model.md` and `appview-visibility.md` (the photos bullet): what `size` serves, admission before the cache, memory-only derived bytes. Verify `scripts/check-agent-sync.sh` passes.

## 3. Clients

- [x] 3.1 `app.media.PhotoSizes` in `:app-common-api`: the buckets, snapping (both from `ImageSizes` in `:core-lexicon`, which the AppView reads too), and `sized(url, pixels)` that adds `size` only to URLs on the AppView's `/img/media/` and `/img/avatar/` paths, keeping existing parameters. Verify common tests cover a signed URL, a PDS URL and a `heldphoto:` URL left alone.
- [x] 3.2 Compose: `ThumbnailInterceptor` in the image loader `App.kt` builds, using `chain.size`; `Size.ORIGINAL` and undefined dimensions pass through. Verify JVM tests with a fake chain cover a card tile, an avatar, the gallery's original size and a held photo, and that `ContentLoadingConformanceTest` and the screenshot suite still pass.
- [x] 3.3 iOS: `RemoteImages.request` adds `size` from `maxSize × scale` through the exported `PhotoSizes`; check that the gallery passes no `maxSize`. Verify Swift tests cover a tile, an avatar and the gallery, and `scripts/ios-test.sh` passes.

## 4. Finish

- [x] 4.1 Run the local stack (`scripts/dev.sh`), open the feed on Android and iOS, and confirm in the AppView's logs or the client's network log that card photos and avatars ask for a size and the gallery doesn't. Verify `./gradlew check` passes.
