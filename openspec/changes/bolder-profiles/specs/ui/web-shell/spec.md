# ui/web-shell

## ADDED Requirements

### Requirement: A profile's portrait sits under the site's bar
On the web, a profile other than the athlete's own SHALL draw its portrait directly under the site's bar, which SHALL stay violet, with no violet heading between them. The athlete's name SHALL be the page's heading. Under 600dp the portrait SHALL run to the window's edges. In a wide window it SHALL stand at the head of the header's pane, on the page's content width. The athlete's own profile SHALL keep its sky.

#### Scenario: A phone's browser
- **WHEN** a visitor opens alice's profile in a 390dp-wide browser window
- **THEN** her portrait starts at the site's bar and spans the window, and no Back button shows

#### Scenario: A desktop browser
- **WHEN** alice opens bob's profile in a 1440dp-wide window
- **THEN** his portrait heads the 400dp pane beside his activities, with no violet heading over them
