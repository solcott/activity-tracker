---
name: upstream-lexicon-bump
description: Take what the weekly upstream watch reported (the `upstream-watch` issue or `./gradlew checkUpstream`) - a changed or new upstream lexicon from atproto, Bluesky, Lexicon Community, for-my.space or Atmosphere Groups, a new PDS, Ozone or group-host release, or a changed atproto guide - by bumping its pin in lexicons/upstream.json with `updateUpstream` and carrying the change through the Kotlin mirror, the AppView and the tests, or record it as reviewed. Use whenever a task touches a vendored lexicon, the upstream manifest or the upstream-watch issue.
argument-hint: <source id, issue number or what to take>
---

# Upstream lexicon bump

Task: `$ARGUMENTS`

Vendored lexicons are other projects' files, copied verbatim at the pin `lexicons/upstream.json` names (dev/upstream-tracking). They change only through `./gradlew updateUpstream`, never by hand: the edit hook refuses it and `checkUpstreamPins` (in `check`) fails on a copy that differs from its hash. Our data never goes in them; an app field on an upstream record is kept as an unknown field and read on our side. The `lexicons.md` rule has the conventions.

## 1. Read what moved

Read the open `upstream-watch` issue (`gh issue list --label upstream-watch`), or run `./gradlew :tools-lexicon:checkUpstream` (needs the network, changes no file). Each item names its source id (`lexicon-community`, `for-my-space`, `atmosphere-groups`, `group-host`, `atproto`, `bsky`, `pds`, `ozone`, `guide-*`) and links the change. Read the upstream diff behind every item you take; the report's breaking/additive/wording class is a first cut from the JSON alone.

Items under "Vendored copies that don't match their pin" come first: a pin moved without its files, or a copy edited by hand. Fix those before anything else (`updateUpstream` at the pinned commit restores the copies).

## 2. Decide per item: take, or record as reviewed

- **Take** a change the app should follow. Breaking upstream changes still have to be taken eventually: plan the app's side (old records in repos keep the old shape; decode both).
- **Not now:** set the entry's `reviewed` to the commit (a release tag for an image, the commit for a guide) and say why in the commit message. The watch then reports only what is newer.
- **New upstream lexicons** under "not used here" are candidates for reuse: raise them with the user instead of inventing a lexicon of ours for the same thing (the product guidelines' reuse rule). Vendoring a new file means adding it to the entry's `vendor` list (`from`, `to`, any `sha256`) before `updateUpstream` copies it.
- **Pull requests** are proposals: nothing to bump. Note one that touches a file we vendor in the work it affects.

## 3. Bump a lexicon source

```bash
./gradlew :tools-lexicon:updateUpstream -Psource=<id>            # to upstream's head
./gradlew :tools-lexicon:updateUpstream -Psource=<id> -Pto=<sha> # to a given commit
```

It copies every vendored file verbatim, rewrites the entry's `pin` and hashes and clears `reviewed`. Then carry the change through, as the `lexicon-change` skill's layers do, in the module that owns the namespace (`core/lexicon-atproto` for every upstream namespace):

1. `./gradlew :core-lexicon-atproto:jvmTest :core-lexicon:jvmTest`. `LexiconMirrorTest` names every difference between the new JSON and the Kotlin. In a generated namespace (`community.lexicon`, `org.atgrp`, `space.for-my`) regeneration takes most of it; in a hand-written one (`com.atproto`, `app.bsky`) change the Kotlin. A deliberate difference goes in `core/lexicon-atproto/lexicon-overrides.json` with a true `reason`; never hide a mismatch there.
2. New or renamed generated types: `./gradlew :core-lexicon:generateLexiconDetektTypes`.
3. New NSIDs the app reads go in `AtprotoNsid` (and `Nsid` aliases them); an indexed collection goes in `Nsid.indexedCollections`.
4. The AppView: indexer, tables, a Flyway migration, views and routes for what we index from it (the `appview.md` rule), with tests that decode another app's record in the new shape.
5. `lintLexicons` may reject an upstream file we can't fix: list it in the manifest's `lintExclusions` with the reason.

## 4. Bump an image

`updateUpstream` doesn't move images. Pull the release, pin its digest in the stack's file (`docker/compose.yaml` or `docker/pds.Dockerfile`) and in the manifest's `image` entry together (`release`, `digest`, and `commit` for the PDS), then follow its **Bumping** steps in the `docker.md` rule and the `local-stack` skill's checks. An image that ships new lexicons (the group host's `org.atgrp.mod.*`, the PDS's `com.atproto.space.*`) bumps the matching lexicon source in the same change.

## 5. A changed guide

Read the change the issue links and compare it with how the app follows that guide (the atproto guidelines changes in `openspec/` say where). Changes for the app become an OpenSpec change of their own. Then move the guide's pin (`updateUpstream -Psource=guide-<name>`) or record the commit as `reviewed`. Never copy a guide's text into the repository.

## 6. Verify

`./gradlew :tools-lexicon:checkUpstreamPins` and `fastCheck` while working, `check` before the merge, then `checkUpstream` again: what you took or reviewed is gone from the report. Ask the `lexicon-auditor` agent to audit the NSIDs that changed.
