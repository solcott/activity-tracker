---
paths:
  - "lexicons/**"
  - "core/lexicon/**"
  - "core/lexicon-atproto/**"
  - "core/atproto/**"
  - "core/data-auth/**"
  - "core/data-profile/**"
  - "core/data-activity/**"
  - "app/common/**"
  - "feature/**"
  - "iosApp/iosApp/Screens/**"
  - "server/appview/src/main/kotlin/**/index/**"
---

# atproto guidelines

How the app follows the [product guidelines](https://atproto.com/guides/product-guidelines) (dev/atproto-guidelines). One row per guideline: what we do and where, and what fails when it stops being true. "review" means nothing does: the `atproto-guidelines-review` skill reads for those. `AtprotoGuidelinesRuleTest` holds every check named here to exist and every guide linked here to be one the upstream watch tracks, so a renamed check is renamed here too. The area rules have the details.

| Guideline | Here | Enforced by | Guide |
|---|---|---|---|
| Sign-in | OAuth with the athlete's own handle and PDS, never a password in the app; suggestions as they type (`core/atproto`, `feature/login`) | `OAuthFlowTest`, `ActorTypeaheadTest` | [product guidelines](https://atproto.com/guides/product-guidelines) |
| Names and DIDs | Show the display name or handle, store and key by the DID. An account with neither reads "Unknown account" with no handle line (`LabelText.name`, `LabelText.handleLine`), never its DID or `handle.invalid`. A handle shows only once it resolves both ways | `ShowHandlesNotDids`, `no_did_as_text`, `LabelTextTest`, `HandleVerificationTest`; a DID or a raw `shownName` that reaches text through a presenter: review | [account lifecycle](https://atproto.com/guides/account-lifecycle) |
| Permissions | Ask for the narrowest scope: name the collection and the kinds of write. A put needs create and update, so create with `createRecord` where only create is granted. Never widen a scope without asking the user: everyone has to sign in again | repository tests write through a fake PDS that refuses what the narrowest sign-in does (`GrantedWritesTest`), `ScopeBreadthTest`, `PermissionSetCoverageTest`; whether each kind asked for is used: review | [permission sets](https://atproto.com/guides/permission-sets), [permission requests](https://atproto.com/guides/permission-requests) |
| Lexicon reuse | Reuse an existing lexicon, else extend one, else define ours, and say which in the record's "Reuse:" note | `LexiconReuseTest`; that the note is true: review | [lexicon style guide](https://atproto.com/guides/lexicon-style-guide) |
| Open data | Our unions stay open, enums are `knownValues`, published fields are never renamed or retyped, and a rewrite keeps the fields it doesn't know | `LexiconGuidelinesTest`, `LexiconMirrorTest`, `KeepingUnknownTest`; that a published field kept its name and type: review | [lexicon style guide](https://atproto.com/guides/lexicon-style-guide) |
| Edits, deletes and accounts | The AppView follows every edit and delete; a deactivated, suspended or taken-down account isn't served, and a deleted one's data goes (`index/Indexer.kt`) | `AccountStatusTest`, `AccountDeletionTest`; a new table's rows in `deleteActor`: review | [account lifecycle](https://atproto.com/guides/account-lifecycle) |
| Alt text | A photo carries its author's description, and what draws it reads it out | `LexiconGuidelinesTest`, `PhotoDescriptionUiTest`, `MediaGalleryAltUiTest`; a new image's `contentDescription`: review | [product guidelines](https://atproto.com/guides/product-guidelines) |
| Contrast and keyboard | Text and controls meet WCAG AA in both themes, and every control works from the keyboard with its focus shown (`ui/adaptive`) | `BrandSchemeContrastTest`, `KeyboardWrappersTest`, `FocusVisibilityTest`; colors outside the theme: review | [product guidelines](https://atproto.com/guides/product-guidelines) |
| Moderation | Blocks, mutes and labels apply everywhere; reports go through the athlete's PDS to the labeler, or to the club for what is in its spaces, and the app says who answers them | `BlocksTest`, `LabelsTest`, `TakedownTest`, `ReportRepositoryTest`; a new list or count that forgets blocks: review | [product guidelines](https://atproto.com/guides/product-guidelines) |
| AI preference | The athlete's `community.lexicon.preference.ai` record is theirs to set, and anything that would use their records for AI asks it first (`AiPreferenceRepository`) | `AiPreferencesTest`; a new use of athletes' records: review | [product guidelines](https://atproto.com/guides/product-guidelines) |
| Private data | Repo records are public, so anything else lives in the athlete's spaces (`privacy-model.md`) | `SpaceAccessTest`; what a new record holds: review | [spaces](https://atproto.com/guides/spaces) |
