# dev/rate-limits Specification

## Purpose
Limits how many requests each client may send the AppView, so a flood or a scraper can't crowd out everyone else, without limiting the services that call it on behalf of many people.

## Requirements

### Requirement: Requests are limited per client address
The AppView SHALL allow each client address a configured number of requests a minute (`RATE_LIMIT_PER_MINUTE`, 1200 unless configured), refilled each minute and allowed in one burst, and SHALL answer a request past it with `429`, the XRPC error `RateLimitExceeded` and a `Retry-After` header in seconds. Setting the limit to 0 SHALL turn limiting off.

#### Scenario: A scraper
- **WHEN** one address sends more requests in a minute than the limit
- **THEN** the requests past it are answered `429 RateLimitExceeded` with `Retry-After`, and other addresses are served as usual

### Requirement: Services and operators aren't limited
Requests to `com.atproto.managedspace.checkAccess`, `com.atproto.space.confirmRegistration` and `com.atproto.space.notifySpaceUpdate`, the `_health` and `_ready` probes, and the admin site SHALL NOT count toward or be refused by the limit: a PDS asks `checkAccess` for every one of its users from a few addresses.

#### Scenario: A large PDS
- **WHEN** a PDS asks `checkAccess` thousands of times a minute for its users
- **THEN** none of those requests is refused for rate, while that address's other requests still count

### Requirement: Behind proxies, the client's address comes from the trusted hops only
With `RATE_LIMIT_FORWARDED_HOPS` set to the number of reverse proxies the operator runs in front of the AppView, the client address SHALL be the `X-Forwarded-For` entry that many places from the right, which the outermost of them appended; entries further left SHALL be ignored, and with fewer entries than hops the connection's peer SHALL be used. The header SHALL change nothing but the limiter's key.

#### Scenario: A spoofed header
- **WHEN** a client behind one trusted proxy sends `X-Forwarded-For: 192.0.2.1` and the proxy appends its real address
- **THEN** its requests count against its real address, not 192.0.2.1

### Requirement: Queries without a viewer have their own, lower limit
The AppView SHALL limit queries that carry no service auth per client address to their own configured number a minute (`RATE_LIMIT_ANONYMOUS_PER_MINUTE`, 120 unless configured), counted apart from the address's other requests, and answered past it as the general limit is. No origin SHALL be exempt, the web app's own included. Setting it to 0 SHALL leave such queries under the general limit alone.

#### Scenario: Scraping signed-out pages
- **WHEN** one address sends 200 queries without service auth in a minute
- **THEN** those past 120 are answered `429 RateLimitExceeded` with `Retry-After`, while its signed-in queries are still served

#### Scenario: The web app's origin
- **WHEN** queries without service auth carry the web app's own `Origin`
- **THEN** they count against the limit like any other
