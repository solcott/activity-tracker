## ADDED Requirements

### Requirement: Queries without a viewer have their own, lower limit
The AppView SHALL limit queries that carry no service auth per client address to their own configured number a minute (`RATE_LIMIT_ANONYMOUS_PER_MINUTE`, 120 unless configured), counted apart from the address's other requests, and answered past it as the general limit is. No origin SHALL be exempt, the web app's own included. Setting it to 0 SHALL leave such queries under the general limit alone.

#### Scenario: Scraping signed-out pages
- **WHEN** one address sends 200 queries without service auth in a minute
- **THEN** those past 120 are answered `429 RateLimitExceeded` with `Retry-After`, while its signed-in queries are still served

#### Scenario: The web app's origin
- **WHEN** queries without service auth carry the web app's own `Origin`
- **THEN** they count against the limit like any other
