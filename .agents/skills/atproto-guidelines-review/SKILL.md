---
name: atproto-guidelines-review
description: Review a diff (or named modules) against the atproto product guidelines as this app follows them - names and DIDs, permissions, lexicon reuse, deletes and account status, alt text, contrast and keyboard, moderation, the AI preference and private data. Report-only; it never edits code. Use before merging a change that adds a record, field, scope, sign-in step, screen with people or images, or anything the AppView stores or serves, or when the user asks whether something follows the atproto guidelines.
argument-hint: "[base-ref | commit range | module-path…]"
---

# atproto guidelines review

Arguments: `$ARGUMENTS`. With none, review the working tree and branch against `main` (`git diff $(git merge-base main HEAD)`, plus untracked files from `git status --porcelain`). A range (`abc123^..def456`) or a list of directories narrows it; confirm what a range shows against the code as it is now. When the change introduces a rule, search the whole client for what it now forbids, not only the lines it touched. This skill reports; it changes no file.

## 1. Read the rule

`.agents/rules/atproto-guidelines.md` has one row per guideline. What its "Enforced by" column names, the build already checks: don't repeat it, and don't run the build for it. The checklist is what each row leaves to review. Skip a row nothing in the scope touches, and say so.

## 2. Read the change for what the build can't see

- **Names and DIDs.** `ShowHandlesNotDids` reads shapes, not types. Look for a DID under another name (`id`, `key`, `uri.authority`) reaching text, an error message, a file name, a share text or a content description, above all as a fallback in a presenter (`?: x.value`), and for `handle.invalid`: a `shownName` or `handle.value` put in `AppText.written`, `Text(verbatim:)` or `"@…"` instead of `LabelText.name` or `LabelText.handle`. A fix on one side needs its twin: Compose and Swift draw the same state.
- **Permissions.** For each scope, permission-set entry or collection added: which write uses each kind it asks for? Name the call site, or report the kind as unused. For each new write: is it the narrowest call (`createRecord` over `putRecord` when it never overwrites)? A club's writes need the club's scope, not the athlete's. What does a session signed in before the scope was asked for, or another device, see when it reaches the write?
- **Lexicon reuse.** For a new record or object, search the vendored lexicons (`lexicons/community`, `space/for-my`, `org/atgrp`, `app/bsky`) for one that already holds it, and check the "Reuse:" note names what it was weighed against. A new field that repeats a vendored def is a finding.
- **Open data.** A published field renamed, retyped or newly required; any rebuild of a record that doesn't carry every stored field over, the known ones added lately as well as the unknown.
- **Edits, deletes and accounts.** Each new table or cache: what removes its rows when the record, and when the account, is deleted? Is an inactive account's row still served? Each field naming a record elsewhere: what shows once that record is deleted in another app, and what does leaving the app do with it?
- **Alt text.** Each image added, in Compose and Swift: does it read its description out, or is it marked decorative because text beside it says the same?
- **Contrast and keyboard.** Colors written outside the theme, text over a photo or map, a tap or drag with no keyboard or accessibility action.
- **Moderation.** Each new list, count or notice of people or their content: blocks, mutes, labels and takedowns applied? Each new kind of content: can it be reported, and does the text say who answers?
- **AI preference.** Anything sending athletes' records to a model or an export for one: does it ask the athlete's preference first (`AiPreferenceRepository` on the client, `AiPreferences` in the AppView)?
- **Private data.** Each new record field: could it hold something the athlete didn't choose to publish?

Open the code around each lead before keeping it. A lead you can't confirm is left out, or reported as a question.

## 3. Report

In chat, findings first, those that affect athletes most at the top: file and line, the guideline, what happens because of it, and the smallest fix. A fix that widens a scope is a question for the user, since everyone has to sign in again. Then one line listing the guidelines checked with nothing found, and one listing those the change doesn't touch. With no findings, say so.
