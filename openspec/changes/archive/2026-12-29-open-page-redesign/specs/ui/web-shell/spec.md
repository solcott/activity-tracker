# Spec Delta

## MODIFIED Requirements

### Requirement: A page's heading sits in the sky
On the web, a page's top bar SHALL be drawn as its heading in the header's colour, under the header. The heading holds its title (a picker when it has a title menu) and subtitle, and its actions at the end. No page on the web SHALL draw a back button, in its heading, in a pane or over a full-screen form: Back is the browser's (`ui/web-history`). It sits over two layered mountain ranges whose peaks are rounded, ending on a strip of the page's background. The default ranges SHALL keep their slopes at any width, showing fewer peaks in a narrower window. Ranges drawn from the athlete's weeks follow "The feed's and own profile's ranges are the athlete's weeks" instead, and an activity's page has none (An activity's sky holds its header). A page that names itself (a segment, trail, site or climbing route by its sign; a club, club event or goal by its own header) SHALL keep only its actions there, in a strip with no ranges, so the page keeps the room.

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
- **THEN** no empty heading sits over the club's photo and name, before or after they scroll away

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

### Requirement: Settings' split sits under one sky
On the web, while Settings shows its list beside a page, one heading SHALL sit in the sky across the page width: "Settings", with no back button. Both panes SHALL sit under it, inside the header's width (1104dp with its margins), lined up with the header.

#### Scenario: Wide Settings
- **WHEN** alice opens Settings on the web in a 1440dp-wide window
- **THEN** "Settings" sits in the sky over both panes, and the list and Activity defaults sit under it within the header's width

## ADDED Requirements

### Requirement: An activity's sky holds its header
On the web, an activity's page SHALL draw its header (`feed/activity-page-layout`) in the sky, in the sky's colours, and SHALL draw no mountain ranges. The sport's icon and the title SHALL be the page's heading, on one line with its actions, and the header SHALL follow it without naming the activity again. From 600dp, the header's words and the page under it SHALL start at the heading's edge at every width. The header's words SHALL start and its picture SHALL end on the page's content width, and the sky SHALL end flat on the page's background at the header's foot.

#### Scenario: Ride on the web
- **WHEN** alice opens a ride with a route in a 1440dp-wide browser window
- **THEN** the violet under the site's header holds the ride's icon and title on one line with Share and the page's menu, then the author, figures and story beside its framed mosaic, the charts start under it, and no ranges show

#### Scenario: Ride on a narrow page
- **WHEN** she opens it 390dp wide
- **THEN** the title and the page's actions come first, then the mosaic edge to edge, then the author and figures, still on the sky

### Requirement: A page keeps its frame while a form covers it
On the web, when a full-screen flow opens over a page or closes onto one, the page SHALL keep its place, margins, heading and colours for as long as any of it shows, and the flow's page SHALL take the whole window from the start. The site's header SHALL fade out as the flow opens and back in as it closes.

#### Scenario: Opening Edit
- **WHEN** alice chooses Edit on an activity on the web
- **THEN** the activity fades away as it was, under the site's header in the page's violet, and Edit fades in over the whole window

#### Scenario: Closing Edit
- **WHEN** alice closes Edit
- **THEN** the activity fades in already in its place under the header, with the margins and violet it had before
