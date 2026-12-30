# ui/web-shell

## MODIFIED Requirements

### Requirement: A page's heading sits in the sky
On the web, a page's top bar SHALL be drawn as its heading in the header's colour, under the header. The heading holds its title (a picker when it has a title menu) and subtitle, and its actions at the end. No page on the web SHALL draw a back button, in its heading, in a pane or over a full-screen form: Back is the browser's (`ui/web-history`). It sits over two layered mountain ranges whose peaks are rounded, ending on a strip of the page's background. The default ranges SHALL keep their slopes at any width, showing fewer peaks in a narrower window. Ranges drawn from the athlete's weeks follow "The feed's and own profile's ranges are the athlete's weeks" instead, and an activity's page has none (An activity's sky holds its header). A page that names itself (a segment, trail, site or climbing route by its sign; a club event or goal by its own header) SHALL keep only its actions there, in a strip with no ranges, so the page keeps the room. A club's page SHALL have neither heading nor strip (A club's header sits under the site's bar).

#### Scenario: Feed heading
- **WHEN** alice opens the feed on the web
- **THEN** "Following" with its scope menu and the refresh action sit in the violet under the header, over the two ranges

#### Scenario: No back button
- **WHEN** alice opens an activity from her feed on the web, then its Edit
- **THEN** neither page shows a back button, and the browser's Back goes from Edit to the activity and then to the feed

#### Scenario: A trail's page
- **WHEN** alice opens a trail on the web
- **THEN** a thin violet strip holds Share, with no title and no ranges, and the trail's sign and map start right under it

#### Scenario: A club's page
- **WHEN** alice opens a club on the web
- **THEN** the club's header starts right under the site's bar, with no empty heading or strip over it, before or after it scrolls away

#### Scenario: Narrow ranges
- **WHEN** the window is 390dp wide on a page with the default ranges
- **THEN** the ranges show fewer peaks at the same slopes as in a wide window, not the wide window's peaks squeezed together

## ADDED Requirements

### Requirement: A club's header sits under the site's bar
On the web, a club's page SHALL draw its header (`clubs/club-page`) across the window directly under the site's bar, which SHALL stay violet. The club's name SHALL be the page's heading, on one line with the Member menu, and no violet heading SHALL sit between them. The words SHALL start and a cover photo SHALL end on the page's content width, while the club's colour and its ridge run to the window's edges.

#### Scenario: Club without a photo
- **WHEN** alice opens a club with no cover photo in a 1440dp-wide browser window
- **THEN** the club's colour starts at the site's violet bar, its name and figures stand on the content width, and its ridge runs from edge to edge

#### Scenario: Club with a photo on a narrow page
- **WHEN** they open a club with a cover photo 390dp wide
- **THEN** the photo runs edge to edge under the site's bar, with the name, the Member menu and the figures under it
