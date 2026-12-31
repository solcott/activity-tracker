# ui/web-shell

## ADDED Requirements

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
