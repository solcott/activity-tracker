# ui/phone-sky

## MODIFIED Requirements

### Requirement: Where the sky shows
On Android and iOS the first page of Feed, Clubs and You SHALL open in a violet sky that runs under the status bar and ends in two mountain ranges, holding the page's title and actions in white. Explore, pages opened over a tab's first page and full-screen flows SHALL NOT open in the sky. Desktop and web SHALL look as they did.

#### Scenario: A tab and a page over it
- **WHEN** the athlete opens Clubs and then a club
- **THEN** Clubs shows under the violet sky, and the club's page opens on the club's own header (`clubs/club-page`)
