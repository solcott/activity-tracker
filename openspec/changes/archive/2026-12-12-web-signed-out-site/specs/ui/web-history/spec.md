## ADDED Requirements

### Requirement: A waiting link keeps its address signed out
Signed out on the web, the address bar SHALL show `/` on the front page, and SHALL keep a link's path while that link waits for sign-in, so reloading the page keeps the link waiting.

#### Scenario: Reload with a waiting link
- **WHEN** someone signed out loads `/activity/{did}/{rkey}` and reloads the page
- **THEN** the address bar still shows the activity's path and the notice names an activity

#### Scenario: Front page
- **WHEN** someone opens the web app's root signed out
- **THEN** the address bar shows `/`
