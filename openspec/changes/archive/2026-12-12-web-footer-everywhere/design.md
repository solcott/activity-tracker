# Design

## Context

- **Where the footer is drawn:** `WebChromeFooter` (`WebChrome.kt`) draws the footer's ranges and dusk band around `WebChrome.footer`. Today only `ListScreen` and `ReadableScrollColumn` end with it.
- **What the footer holds:** `WebFooter` (`WebHeader.kt`, composeApp) holds the brand, Explore and You, stacked under 600dp.
- **Loading states:** `ContentStateLayout` (`:app-common-ui`) draws the loading, failure and empty states.
- **The activity page:** it lays its cards beside a side pane with its own scroll.
- **Admin site:** the AppView already serves it (Ktor, server-rendered HTML).
- **Debug flag:** the client has none.

## Goals / Non-Goals

**Goals:**
- The footer at the foot of every framed page.
- The About column.
- A public, approved privacy page.

**Non-Goals:**
- The signed-out site (`web-signed-out-site`).
- Terms of service.
- A privacy page inside the apps.
- Changing what the app keeps.

## Decisions

### Footer at the window's foot
- **Scrolling columns:** `FooterAtFoot`, a `Column` with `heightIn(min = viewport)`, holds the content, a `Spacer(Modifier.weight(1f))`, then the footer. It's used by `ReadableScrollColumn` and the custom layouts.
- **Lazy lists (`ListScreen`):** the footer item's top spacer is `max(0, viewport − items before it − footer height)`, read from `LazyListLayoutInfo` once it has measured. This avoids a jump: until then the spacer is 0, and the first frame of a short list is already measured.
- **States:** `ContentStateLayout` puts its loading, error and empty bodies in `FooterAtFoot` under the web chrome.
- **Opting out:** a `LocalShowsFooter` lets full-window maps opt out. Map browse, the enlarged maps and any `MapSheetLayout` page provide false.

### The activity page and other paned pages
Its side pane and its cards scroll on their own, so a page scroll can't hold them. `PanesThenFooter` (`:app-common-ui`) puts the row holding both columns in a page scroll with the footer after it, full width:
- **Short panes:** when every column's content fits above the footer, the row takes the window less the footer's height, so the footer sits at the foot.
- **Long panes:** the row takes the window's height, and the page moves on to the footer only once no column can scroll further; a scroll back up takes the footer away first.
The wide profile and club pages, laid out the same way, use it too.
- *Alternative considered:* the row inside `FooterAtFoot`. Rejected, because lazy columns can't measure in an unbounded scroll.

### About
`WebFooter` gains an `about` column: Privacy (an external link, `LocalUriHandler`, new tab), Source code when `BuildInfo.isDebug`, and "Signed in as" with the handle as a link to You. Under 600dp the three render as one `onDuskMuted` line joined by " · ", each a link with a full touch target. The signed-in handle comes from the shell's session.

### Debug flag
`BuildInfo.isDebug` is a generated constant per build: true for Android debug, desktop `run`/`hotRun` and the web development tasks, and false for release, packaged and `wasmJsBrowserDistribution` builds. The build sets it from a Gradle property that the release tasks set to false.
- *Alternative considered:* deciding by the AppView's host. Rejected, because it would mix configuration with build type.

### The privacy page
- **The route:** a static Ktor route `/privacy` on the AppView's public port, serving one HTML file from resources. It uses the admin site's stylesheet tokens but no admin chrome, no scripts and no cookies.
- **The text:** drafted from `privacy-model.md` in plain language, with sections for what we keep, public records and spaces, audiences, what the AppView derives, and export and delete.
- **The link:** the client builds the URL from its configured AppView base URL plus `/privacy`.
- **Approval:** a flag `privacyPageApproved` in the client config (false until the maintainer approves the text) gates the release builds' link. Debug builds always show it, so the draft can be reviewed.

## Risks / Trade-offs

- **[Unapproved text]** A draft privacy page could ship. *Mitigation:* the release footer hides the link until the flag is set, and the approval is a task the implementer can't check off alone.
- **[Lazy footer spacer]** A list's last items changing height can leave a stale spacer for a frame. *Mitigation:* the spacer is recomputed from layout info each measure.
- **[Screenshot churn]** Web references for short pages and states change.

## Migration Plan

- Deploy the AppView with `/privacy` first.
- Then the clients, with the approval flag set once the text is approved.
