# dev/web-hosting Specification

## Purpose
Says how the web app is built for athletes and served: for one deployed AppView, with the headers its database needs and a policy that keeps other people's scripts out, and tested in a browser as it will be served.

## Requirements

### Requirement: A production build names its AppView
A client build SHALL take the deployed AppView's host from `activitytracker.productionHost`, given with the build and never read from a developer's settings. Such a build SHALL call that AppView over HTTPS and resolve accounts through the public PLC directory and a public handle resolver, and SHALL use nothing of the developer's local or device setup, the local labeler included.

#### Scenario: Built on a developer's machine
- **WHEN** a developer whose checkout is in device mode builds the site with a production host
- **THEN** the site calls only that host's AppView and public services

#### Scenario: No host given
- **WHEN** a site built for the local stack is packed for hosting
- **THEN** the image fails to build, naming the setting

### Requirement: The site is served cross-origin isolated
Every page and script of the site SHALL be served with the headers that make the page cross-origin isolated, so the browser lets the app keep its database.

#### Scenario: Coming back
- **WHEN** someone opens the site and later loads it again
- **THEN** the app opens the database it kept

### Requirement: Only the site's own scripts run
The site SHALL be served with a content security policy under which only scripts and WebAssembly from the site itself run, workers start only from the site's files or from what its running scripts hand them, no other site may frame it, and requests go only to the site itself or over HTTPS. The policy SHALL block nothing the app does itself. Requests may go to any HTTPS address, since an athlete's PDS can be anywhere.

#### Scenario: An injected script
- **WHEN** a script written into the page, or one from another site, is added to it
- **THEN** the browser refuses to run it

#### Scenario: A map
- **WHEN** someone opens an activity with a route
- **THEN** the map, its tiles and its workers load with nothing blocked

#### Scenario: A photo
- **WHEN** someone opens an activity with a photo
- **THEN** the photo is drawn

### Requirement: A browser that can't run the app is told why
The page SHALL start the app only once the browser lets it keep files for the site. When the browser refuses, as Safari and Firefox do in private windows, the page SHALL say that the app can't keep its data there and to open it in a regular window. When the app fails before it draws, the page SHALL say which browsers it needs. Neither SHALL leave the loading spinner up.

#### Scenario: A private window
- **WHEN** someone opens a link to the app in a private Safari window
- **THEN** the page says to open it in a regular window, and the app doesn't start

### Requirement: A page's path opens the app and a missing file is missing
A path that names no file SHALL answer with the app's page, so a link's own path opens in the app. A missing script, WebAssembly file or app resource SHALL answer 404.

#### Scenario: A shared link
- **WHEN** someone opens `/profile/alice.test/activity/3kx`
- **THEN** the app opens on that activity

#### Scenario: A file of an earlier build
- **WHEN** a browser asks for a WebAssembly file a newer build renamed
- **THEN** the answer is 404, not the app's page

### Requirement: A new build reaches browsers at once
A browser SHALL be told to keep only files whose name changes with their contents, and to ask again about every other file each time it uses it. The site's scripts and WebAssembly SHALL be sent compressed.

#### Scenario: After a release
- **WHEN** someone who used the site before opens it after a new build is served
- **THEN** they get the new build

### Requirement: The served site is tested in a browser
CI SHALL open the production build in a real browser, served by the image production would run, and SHALL fail when the app doesn't start, keeps no database, or has anything of its own blocked. The test SHALL reach no server outside the machine.

CI SHALL also do in it what an athlete does signed in (sign in, import an activity with a photo, edit it, export it and the whole account, sign out), against a PDS, relay and AppView of its own, and SHALL fail when a step doesn't finish, a picture isn't drawn or anything is blocked. Developers SHALL be able to run the same in Firefox's and Safari's engines.

#### Scenario: A dependency the policy blocks
- **WHEN** a pushed commit makes the app run a script the policy refuses as it starts
- **THEN** the workflow fails, naming what was blocked

#### Scenario: An export that breaks
- **WHEN** a pushed commit makes the web app's account export stop before its zip is ready
- **THEN** the workflow fails at that step
