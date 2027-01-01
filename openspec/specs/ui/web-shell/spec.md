# ui/web-shell Specification

## Purpose
How the web app frames its signed-in pages as a website rather than an app: a pinned header with links and actions, each page's heading in a sky that scrolls away under it, and a site footer. Web only; Android, desktop and iOS keep their own shells.

## Requirements

### Requirement: The web frames signed-in pages as a website
Signed in on the web, the screens that show navigation SHALL be framed by a website header pinned to the top of the window, at every width, in place of the sidebar, rail or bottom bar. Android and desktop SHALL keep their own shells. Full-screen flows SHALL show no header.

#### Scenario: Wide web window
- **WHEN** alice opens the feed on the web in a 1440dp-wide window
- **THEN** a violet header across the top shows the mark and "Activity Tracker", Feed, Explore and Clubs with Feed underlined, an Add activity button and the You button, and there is no sidebar

#### Scenario: Desktop keeps its sidebar
- **WHEN** alice opens the feed in a 1440dp-wide desktop window
- **THEN** the sidebar shows and there is no website header

#### Scenario: Narrow web window
- **WHEN** alice opens Explore on the web in a 390dp-wide window
- **THEN** the header shows the mark, a round Add button and a Menu button, and Menu lists Feed, Explore, Clubs and You with Explore checked

### Requirement: The header's actions
The header's mark SHALL open the feed. Each destination link SHALL open its tab at its root. Add activity SHALL offer a manual activity and a file import. You SHALL open the athlete's profile and show as selected while it is shown. The feed SHALL not show an Add button of its own while the header has one.

#### Scenario: Add from any page
- **WHEN** alice, on Explore, chooses Add activity then Add manual activity
- **THEN** the manual activity form opens

#### Scenario: Link opens a tab
- **WHEN** alice, three pages deep in Clubs, chooses Feed in the header
- **THEN** the feed shows at its root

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

### Requirement: A peak says its day
Pointing at a day's peak, or focusing it, SHALL show a label over the peak with the day and its moving time ("Fri · 1 h 35 m") and a dot on its summit, for this week's days up to today. The ranges SHALL take keyboard focus as one stop, with the arrow keys moving between days. Leaving or blurring SHALL hide the label. A day still to come SHALL show no label.

#### Scenario: Keyboard
- **WHEN** alice tabs to the ranges and presses the left arrow twice from Friday
- **THEN** the label moves to Wednesday and reads "Wed · 0 m"

### Requirement: The ranges describe the week to screen readers
Ranges drawn from the athlete's weeks SHALL be described to screen readers as this week's and last week's activity counts and moving time ("This week: 4 activities, 4 h 22 m. Last week: 6 activities, 7 h"). On screen only "Last week" SHALL show, over the tallest of its peaks that stands clear of this week's, and not while a day's label shows. Default ranges SHALL stay decorative.

#### Scenario: Screen reader
- **WHEN** a screen reader reaches the feed's sky
- **THEN** it reads the heading, then the week's description

### Requirement: The ranges grow in once
Ranges drawn from the athlete's weeks SHALL rise from the ground over 600 ms, easing out, the first time a page shows them in a visit, and SHALL then stay still. A later change to the week SHALL ease to the new heights without rising from the ground. With reduced motion on, they SHALL appear at their heights.

#### Scenario: Reduced motion
- **WHEN** alice has reduced motion on and opens the feed
- **THEN** the ranges show at their heights with no movement

### Requirement: The sky scrolls away under the header
As a page scrolls, its heading and ranges SHALL move up with the content, unsquashed, under the header, and come back when it is scrolled to the top. Once most of the sky has gone the header SHALL show the page's title (with its title menu) after a divider, fading in, and once all of it has gone the header SHALL cast a shadow on the content under it.

#### Scenario: Scrolled Settings
- **WHEN** alice scrolls Settings on the web in a 760dp-wide window until its heading has gone
- **THEN** the header shows "Settings" after a divider beside Clubs, with a shadow under the header

#### Scenario: Back to the top
- **WHEN** alice scrolls Settings back to the top
- **THEN** the heading and ranges show again and the header's title and shadow go

### Requirement: Pages end with the site footer
On the web, every framed page SHALL end with the site footer across the window: the ranges rising into a dusk band holding the app's name and what it is, then Explore (Feed, Explore, Clubs), You (Profile, Settings, Export your data) and About. This SHALL hold for lists, scrolling columns, the activity page and other custom layouts, and loading, failure and empty states. A full-window map SHALL show no footer. The footer's links SHALL open those places, and Export your data SHALL open the Account page.

#### Scenario: End of Settings
- **WHEN** alice scrolls to the end of Settings on the web
- **THEN** the footer follows Muted accounts across the whole window, with the Explore, You and About links

#### Scenario: Footer link
- **WHEN** alice chooses Export your data in the footer
- **THEN** the Account page opens over Settings in the You tab

#### Scenario: Activity page
- **WHEN** alice scrolls to the end of an activity's page on a wide window
- **THEN** the footer runs full width under both the cards and the side pane

#### Scenario: Map browse
- **WHEN** alice opens Explore on the web
- **THEN** no footer shows under the map

### Requirement: The footer reaches the window's foot
When a page's content is shorter than the window, the footer SHALL sit at the window's bottom edge, with the page's background filling the space between the content and the footer.

#### Scenario: One blocked account
- **WHEN** alice opens Blocked accounts with one row in a tall window
- **THEN** the footer sits at the bottom of the window, not straight under the row

### Requirement: Loading, failed and empty pages keep the footer
While a framed page is loading, has failed to load, or is empty, its state SHALL show under the sky with the footer at the window's foot.

#### Scenario: Feed with the server down
- **WHEN** the feed fails to load on the web
- **THEN** "Couldn't load your feed" with Try again shows, and the footer sits at the window's foot

### Requirement: The footer's About column
The footer SHALL have an About column after You. It holds Privacy, which opens the AppView's privacy page in a new tab, and "Signed in as @handle", whose handle opens the athlete's profile. Debug builds SHALL also show Source code, which opens the repository in a new tab, and release builds SHALL leave it out. Under 600dp, About SHALL be one muted line under Explore and You ("Privacy · @alice.test"), its parts still links.

#### Scenario: Release build
- **WHEN** alice uses a release web build
- **THEN** About shows Privacy and "Signed in as @alice.test", with no Source code

#### Scenario: Narrow window
- **WHEN** the window is 390dp wide
- **THEN** Explore and You stack, and About is one muted line under them

### Requirement: Settings' split sits under one sky
On the web, while Settings shows its list beside a page, one heading SHALL sit in the sky across the page width: "Settings", with no back button. Both panes SHALL sit under it, inside the header's width (1104dp with its margins), lined up with the header.

#### Scenario: Wide Settings
- **WHEN** alice opens Settings on the web in a 1440dp-wide window
- **THEN** "Settings" sits in the sky over both panes, and the list and Activity defaults sit under it within the header's width

### Requirement: The split's sky scrolls away with either pane
Scrolling either pane down SHALL first lift the sky away under the header, as any page's does, before the pane's own content moves. Once most of it has gone, the header SHALL show "Settings". Scrolling up SHALL bring the sky back only once both panes are at their tops.

#### Scenario: Scrolling the page
- **WHEN** alice scrolls Activity defaults down with Settings wide on the web
- **THEN** the sky goes first and the header shows "Settings", and then the page scrolls

#### Scenario: Back up with the list scrolled
- **WHEN** the list is scrolled down and alice scrolls the page back to its top
- **THEN** the sky stays away until the list is at its top too

### Requirement: The split ends with one footer
The site footer SHALL sit under both panes, full width. Scrolling past a pane's end SHALL reveal the footer only once both panes have reached their ends. A pane whose content fits its space counts as at its end.

#### Scenario: Short list, long page
- **WHEN** the list fits its pane and alice scrolls Training zones down to its end and keeps scrolling
- **THEN** the footer rises into view under both panes

#### Scenario: Page not at its end
- **WHEN** alice scrolls over the list while the page isn't at its end
- **THEN** the footer stays out of view

### Requirement: Wide pages line up with their heading
From 840dp wide, every web page's content SHALL start at its heading's left edge inside the shell's page width, not centred in it; a page with no side column SHALL leave the right of the page empty. Under 840dp content SHALL stay centred as before.

#### Scenario: Leaderboards
- **WHEN** alice opens a segment's leaderboard in a 1,280dp-wide window
- **THEN** the board's rows start under the heading's first letter, and the right of the page is empty

#### Scenario: A narrow window
- **WHEN** the window is 760dp wide
- **THEN** the content is centred, as before

### Requirement: Side panes stay inside the page width
From 840dp wide, a web page with a side pane SHALL lay its list or cards and the pane inside the shell's page width: the first starting at the heading's left edge, the last ending no further right than the page's.

#### Scenario: An import's activities
- **WHEN** alice opens her imported activities in a 1,900dp-wide window
- **THEN** the cards start under the heading and the month grid stands 24dp right of them, ending where the header's row does

#### Scenario: An activity
- **WHEN** alice opens a ride in a 1,900dp-wide window
- **THEN** the side pane starts under the heading and the charts end where the header's row does

#### Scenario: Editing an activity
- **WHEN** alice edits a ride in a 1,900dp-wide window and scrolls down the form
- **THEN** the form starts under the heading, the Save panel ends where the header's row does and stays in view, and the footer comes after both

### Requirement: The web feed's side column
From 840dp wide, the web's own feed SHALL show a side column beside its cards, as wide as the page leaves beside them: Your week (a compact dusk card with the week's time, distance and activities and no bars, since the sky draws its days, opening Goals), Your clubs (each club's logo and name, opening its page), Coming up and Find athletes (`feed/feed-cards`). It SHALL rise with the sky as the page scrolls, then stay in view under the header.

#### Scenario: The web feed
- **WHEN** alice opens the feed in a 1,280dp-wide window
- **THEN** Your week, Your clubs, Coming up and Find athletes stand right of the cards, clear of the sky's ranges

#### Scenario: Scrolled
- **WHEN** alice scrolls the feed until the sky has gone
- **THEN** the column stays under the header while the cards scroll past

### Requirement: The scrolled header shows the feed's filters
Once the feed's sky has scrolled away, the header SHALL show the feed's filters as one button after the title, naming both ("All types · Any time"), opening the same choices the sky's filters do. Choosing one SHALL change the feed as the sky's filters do. With the sky back in view the button SHALL go.

#### Scenario: Changing the type while scrolled
- **WHEN** alice, scrolled past the sky, opens "All types · Any time" and chooses Ride
- **THEN** the feed shows rides and the button reads "Ride · Any time"

### Requirement: The web frames signing in as a website
Signed out on the web, sign-in SHALL be the site's front page, framed like a signed-in page: the website header pinned to the top, a heading in the sky over the ranges, and the site footer. Android, desktop and iOS SHALL keep their own sign-in screens. The header SHALL show the mark and "Activity Tracker", Sign in, and Create an account as its one filled action, and SHALL show no Feed, Explore or Clubs. The mark SHALL open the front page.

#### Scenario: Wide window signed out
- **WHEN** someone opens the web app signed out in a 1440dp-wide window
- **THEN** a violet header shows the mark and "Activity Tracker", Sign in and a white Create an account button, with no Feed, Explore or Clubs, and the site footer ends the page

#### Scenario: Narrow window signed out
- **WHEN** someone opens the web app signed out in a 390dp-wide window
- **THEN** the header shows the mark and a Sign in button, and Create an account shows on the page under Sign in

#### Scenario: Desktop keeps its sign-in
- **WHEN** someone opens the desktop app signed out
- **THEN** the sign-in screen shows with no website header or footer

### Requirement: The front page says what the app is
The web's front page SHALL head its sky with sign-in's headline and one line saying that the athlete's activities live in an account they own and that they choose who sees each part. Under the sky it SHALL show sign-in's three promises and the sign-in form: the handle field, Sign in, and Create an account. From 840dp wide the promises SHALL sit beside the form; narrower, the promises SHALL sit above it. The sky's ranges SHALL be the still default ranges, drawing no one's data.

#### Scenario: Front page
- **WHEN** someone opens the web app signed out with no notice to show
- **THEN** the sky reads "Track every sport. Keep your data." with its line, and the three promises sit beside the handle field, Sign in and Create an account

#### Scenario: Ranges signed out
- **WHEN** someone points at the ranges on the front page
- **THEN** no label shows and the ranges stay still

#### Scenario: Front page on a phone
- **WHEN** someone opens the web app signed out in a 390dp-wide window with no notice to show
- **THEN** the sky's headline reads "Track every sport." on one line and "Keep your data." on the next

### Requirement: Sign-in finishes on a page of its own
Back on the web app from the account's server, while sign-in finishes, the page SHALL show "Signing you in…" in the sky over a progress indicator, under a header showing only the mark, from its first frame, and SHALL NOT show the front page's promises or form. A sign-in that fails SHALL bring the front page back with its failure under the field.

#### Scenario: Back from the server
- **WHEN** the account's server sends someone back to the web app to finish signing in
- **THEN** the page reads "Signing you in…" with no promises, form, Sign in or Create an account until the feed opens

### Requirement: The header's Sign in goes to the field
The signed-out header's Sign in SHALL move keyboard focus to the handle field and bring it into view. Create an account SHALL start creating an account as sign-in's own Create an account does.

#### Scenario: Sign in from the header
- **WHEN** someone scrolled to the footer chooses Sign in in the header
- **THEN** the page scrolls to the handle field and the field has focus

### Requirement: Focus rings follow the keyboard
The web header's and footer's links and buttons SHALL show their focus ring, and their focused look, only for focus the keyboard moved there, as a browser's `:focus-visible` does: a pointer press SHALL leave them unringed, and the next key press SHALL show the ring wherever focus is.

#### Scenario: Clicking the mark
- **WHEN** someone clicks the header's mark with a mouse
- **THEN** no focus ring stays around it, and pressing Tab then rings the control focus moves to

### Requirement: The front page's footer
Signed out, the site footer SHALL hold the app's name and what it is, and About, and SHALL show no Explore or You and no handle.

#### Scenario: Footer signed out
- **WHEN** someone scrolls to the end of the front page
- **THEN** the footer shows the app's name and About, with no Explore, You or "Signed in as"

### Requirement: A shared page signed out sits in the signed-out frame
On the web, a signed-out page (`feed/signed-out-pages`) SHALL sit in the signed-out frame: the signed-out header (Sign in and Create an account), the page's heading in the sky, over the default ranges on a post's page, and the site footer. An activity's sky SHALL hold its header, its author line giving the avatar, name, handle and date; a post's SHALL read the author's name. The header's Sign in and Create an account SHALL go to the front page.

#### Scenario: Shared ride, wide
- **WHEN** a visitor who isn't signed in opens alice's Public ride in a 1440dp window
- **THEN** the header shows the mark, Sign in and Create an account, the sky reads the ride's title over "Alice Reyes · @alice.test" and its date, and the footer ends the page

#### Scenario: Shared ride, narrow
- **WHEN** the visitor opens it in a 390dp window
- **THEN** the header shows the mark and a Sign in pill, and the footer folds to one line

### Requirement: Signed-out pages aren't indexed
Every page of the web app SHALL tell search engines not to index it (`noindex`), and a shared page SHALL draw no link-preview card.

#### Scenario: Crawler
- **WHEN** a search engine fetches a link to alice's Public ride
- **THEN** the page it gets says `noindex`

### Requirement: The web app works from the keyboard
Beyond its focus rings, the web app SHALL meet `ui/accessibility`'s keyboard requirement on every page: Tab reaches the header, the page's controls in reading order and the footer, Enter and Space act, and Escape closes what is open.

#### Scenario: Tabbing a page
- **WHEN** someone signed in presses Tab repeatedly from the top of the feed
- **THEN** focus moves through the header, each card's controls in reading order and the footer, ringed each time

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

### Requirement: A club's header sits under the site's bar
On the web, a club's page SHALL draw its header (`clubs/club-page`) across the window directly under the site's bar, which SHALL stay violet. The club's name SHALL be the page's heading, on one line with the Member menu, and no violet heading SHALL sit between them. The words SHALL start and a cover photo SHALL end on the page's content width, while the club's colour and its ridge run to the window's edges.

#### Scenario: Club without a photo
- **WHEN** alice opens a club with no cover photo in a 1440dp-wide browser window
- **THEN** the club's colour starts at the site's violet bar, its name and figures stand on the content width, and its ridge runs from edge to edge

#### Scenario: Club with a photo on a narrow page
- **WHEN** they open a club with a cover photo 390dp wide
- **THEN** the photo runs edge to edge under the site's bar, with the name, the Member menu and the figures under it

### Requirement: A profile's portrait sits under the site's bar
On the web, every profile but the athlete's own You page SHALL draw its portrait directly under the site's bar, which SHALL stay violet, with no violet heading between them. The athlete's name SHALL be the page's heading. Under 600dp the portrait SHALL run to the window's edges. In a wide window it SHALL stand at the head of the header's pane, on the page's content width. The You page SHALL keep its sky, and the athlete's own profile opened over another page SHALL have the portrait.

#### Scenario: A phone's browser
- **WHEN** a visitor opens alice's profile in a 390dp-wide browser window
- **THEN** her portrait starts at the site's bar and spans the window, and no Back button shows

#### Scenario: A desktop browser
- **WHEN** alice opens bob's profile in a 1440dp-wide window
- **THEN** his portrait heads the 400dp pane beside his activities, with no violet heading over them

#### Scenario: Own profile from the feed
- **WHEN** alice opens her own profile from an activity in the feed
- **THEN** her portrait shows with Edit profile in Follow's place, and her You page is as it was
