## ADDED Requirements

### Requirement: The web frames signing in as a website
Signed out on the web, sign-in SHALL be the site's front page, framed like a signed-in page: the website header pinned to the top, a heading in the sky over the ranges, and the site footer. Android, desktop and iOS SHALL keep their own sign-in screens. The header SHALL show the mark and "Activity Tracker", Sign in, and Create an account as its one filled action, and SHALL show no Feed, Search or Clubs. The mark SHALL open the front page.

#### Scenario: Wide window signed out
- **WHEN** someone opens the web app signed out in a 1440dp-wide window
- **THEN** a violet header shows the mark and "Activity Tracker", Sign in and a white Create an account button, with no Feed, Search or Clubs, and the site footer ends the page

#### Scenario: Narrow window signed out
- **WHEN** someone opens the web app signed out in a 390dp-wide window
- **THEN** the header shows the mark and a Sign in button, and Create an account shows on the page under Sign in

#### Scenario: Desktop keeps its sign-in
- **WHEN** someone opens the desktop app signed out
- **THEN** the sign-in screen shows with no website header or footer

### Requirement: The front page says what the app is
The web's front page SHALL head its sky with sign-in's headline and one line saying that the athlete's activities live in their own ATProto account and that they choose who sees each part. Under the sky it SHALL show sign-in's three promises and the sign-in form: the handle field, Sign in, and Create an account. From 840dp wide the promises SHALL sit beside the form; narrower, the promises SHALL sit above it. The sky's ranges SHALL be the still default ranges, drawing no one's data.

#### Scenario: Front page
- **WHEN** someone opens the web app signed out with no notice to show
- **THEN** the sky reads "Track every sport. Keep your data." with its line, and the three promises sit beside the handle field, Sign in and Create an account

#### Scenario: Ranges signed out
- **WHEN** someone points at the ranges on the front page
- **THEN** no label shows and the ranges stay still

### Requirement: The header's Sign in goes to the field
The signed-out header's Sign in SHALL move keyboard focus to the handle field and bring it into view. Create an account SHALL start creating an account as sign-in's own Create an account does.

#### Scenario: Sign in from the header
- **WHEN** someone scrolled to the footer chooses Sign in in the header
- **THEN** the page scrolls to the handle field and the field has focus

### Requirement: The front page's footer
Signed out, the site footer SHALL hold the app's name and what it is, and About, and SHALL show no Explore or You and no handle.

#### Scenario: Footer signed out
- **WHEN** someone scrolls to the end of the front page
- **THEN** the footer shows the app's name and About, with no Explore, You or "Signed in as"
