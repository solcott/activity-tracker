# Spec Delta

## MODIFIED Requirements

### Requirement: A page's heading sits in the sky
On the web, a page's top bar SHALL be drawn as its heading in the header's colour, under the header. The heading holds its back button when it has one, its title (a picker when it has a title menu) and subtitle, and its actions at the end. It sits over two layered mountain ranges whose peaks are rounded, ending on a strip of the page's background. The default ranges SHALL keep their slopes at any width, showing fewer peaks in a narrower window. Ranges drawn from the athlete's weeks follow "The feed's and own profile's ranges are the athlete's weeks" instead, and an activity's page has none (An activity's sky holds its header).

#### Scenario: Feed heading
- **WHEN** alice opens the feed on the web
- **THEN** "Following" with its scope menu and the refresh action sit in the violet under the header, over the two ranges

#### Scenario: Narrow ranges
- **WHEN** the window is 390dp wide on a page with the default ranges
- **THEN** the ranges show fewer peaks at the same slopes as in a wide window, not the wide window's peaks squeezed together

### Requirement: The feed's and own profile's ranges are the athlete's weeks
On the web feed and on the signed-in athlete's own profile, the near range SHALL have one peak per day of this week (Monday first) and the far range one per day of last week, from the athlete's week (`goals/athlete-week`). The ranges SHALL follow these rules:
- **Height:** each peak's height is the day's moving time, measured against the busiest day of either week, and never against less than one hour.
- **Valleys:** a day with nothing, or a day still to come, is flat ground.
- **Width:** from 600dp, the seven peaks span the content's width, lined up with the cards, and low default foothills carry the ranges to the window's edges. Under 600dp, the peaks span the window's width.
- **Default ranges:** every other page but an activity's, another athlete's profile, a signed-out page, and an athlete with no activities in either week keep the default ranges.

#### Scenario: Friday's ride
- **WHEN** alice's week so far is 45 min Monday, 72 min Tuesday, nothing Wednesday, 50 min Thursday and a 95-minute ride today, Friday
- **THEN** the near range's Friday peak is its tallest, Wednesday, Saturday and Sunday are flat, and last week's peaks rise behind

#### Scenario: Another athlete's profile
- **WHEN** alice opens bob's profile on the web
- **THEN** its sky shows the default ranges

#### Scenario: No activities yet
- **WHEN** a new athlete with no activities opens the feed
- **THEN** the sky shows the default ranges

#### Scenario: A short week
- **WHEN** an athlete's busiest day across both weeks is 20 minutes
- **THEN** that day's peak rises to a third of the tallest a peak can be

### Requirement: A shared page signed out sits in the signed-out frame
On the web, a signed-out page (`feed/signed-out-pages`) SHALL sit in the signed-out frame: the signed-out header (Sign in and Create an account), the page's heading in the sky, over the default ranges on a post's page, and the site footer. An activity's sky SHALL hold its header, its author line giving the avatar, name, handle and date; a post's SHALL read the author's name. The header's Sign in and Create an account SHALL go to the front page.

#### Scenario: Shared ride, wide
- **WHEN** a visitor who isn't signed in opens alice's Public ride in a 1440dp window
- **THEN** the header shows the mark, Sign in and Create an account, the sky reads the ride's title over "Alice Reyes · @alice.test" and its date, and the footer ends the page

#### Scenario: Shared ride, narrow
- **WHEN** the visitor opens it in a 390dp window
- **THEN** the header shows the mark and a Sign in pill, and the footer folds to one line

## ADDED Requirements

### Requirement: An activity's sky holds its header
On the web, an activity's page SHALL draw its header (`feed/activity-page-layout`) in the sky, in the sky's colours, and SHALL draw no mountain ranges. The header's words SHALL start and its picture SHALL end on the page's content width, and the sky SHALL end flat on the page's background at the header's foot.

#### Scenario: Ride on the web
- **WHEN** alice opens a ride with a route in a 1440dp-wide browser window
- **THEN** the violet under the site's header holds the ride's title, author, figures and story beside its mosaic, the charts start under it, and no ranges show

#### Scenario: Ride on a narrow page
- **WHEN** she opens it 390dp wide
- **THEN** the mosaic runs edge to edge under the site's header, with the title and figures under it, still on the sky
