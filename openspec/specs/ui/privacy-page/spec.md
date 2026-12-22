# ui/privacy-page Specification

## Purpose
The public page that says, in plain language, what Activity Tracker keeps, where it lives and who sees it: served by the AppView, readable signed out, and linked from the web footer, the app stores and the signed-out site.

## Requirements

### Requirement: The AppView serves a public privacy page
The AppView SHALL serve `/privacy` as a static HTML page, readable without signing in. In plain language it SHALL say:
- what the app keeps;
- that every repo record is public, and that non-public details live in the athlete's spaces;
- who sees each audience tier;
- what the AppView derives and stores;
- how to export and delete one's data.

It SHALL match the AppView's other public pages in look, with no scripts or trackers.

#### Scenario: Signed-out visitor
- **WHEN** a visitor with no session opens `/privacy` on the AppView
- **THEN** the page loads with the privacy text and sets no cookies

### Requirement: The privacy text is approved before release
The page's text SHALL be drafted from `privacy-model.md` and approved by the maintainer before a release build links to it. Until then, release builds SHALL leave Privacy out of the footer.

#### Scenario: Draft text
- **WHEN** the page's text hasn't been approved
- **THEN** a release web build's footer shows no Privacy link

### Requirement: The privacy page explains the AI preference
The privacy page SHALL say that an athlete's AI preference is a public record in their repo, scoped to the app's collections, that it is a declaration other AI services may choose to honour, and that the app's own AI features, if any, skip athletes who deny the use.

#### Scenario: Reading the page
- **WHEN** a visitor opens /privacy
- **THEN** it has a section on the AI preference saying the above
