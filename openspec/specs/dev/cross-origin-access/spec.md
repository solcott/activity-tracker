# dev/cross-origin-access Specification

## Purpose
Says which browser origins may call the AppView and read its responses, so web clients, ours and third parties', can use its API without a page on another origin ever acting with a user's credentials.

## Requirements

### Requirement: Any origin may call the public API
The AppView SHALL let a page on any origin call its XRPC API, well-known documents and image routes with `GET` and `POST`, sending the `Authorization`, `Content-Type` and `atproto-proxy` request headers, and SHALL answer the browser's preflight for such a call. It SHALL NOT allow other methods or request headers cross-origin.

#### Scenario: A third-party web client reads a public profile
- **WHEN** a page on an origin the AppView doesn't know calls `getProfile`
- **THEN** the response allows that origin to read it

#### Scenario: A signed-in web call
- **WHEN** a browser preflights a `POST` with `Authorization` and `Content-Type` from another origin
- **THEN** the preflight allows that method and those headers

#### Scenario: A method clients never use
- **WHEN** a browser preflights a `DELETE` from another origin
- **THEN** the preflight does not allow it

### Requirement: Cross-origin calls never carry credentials
The AppView SHALL NOT allow credentialed cross-origin requests on any route: no response SHALL carry `Access-Control-Allow-Credentials: true`. Signed-in calls authenticate with a bearer token in `Authorization`, which a page on another origin can't obtain.

#### Scenario: A preflight asking for credentials
- **WHEN** a browser on another origin preflights a call to the XRPC API
- **THEN** the answer does not allow credentials

### Requirement: Cross-origin callers can read the rate-limit wait
A cross-origin caller SHALL be able to read the `Retry-After` header of an AppView response, so a web client can back off for as long as a `429` asked.

#### Scenario: The web app is rate limited
- **WHEN** a page on another origin gets `429 RateLimitExceeded`
- **THEN** the response exposes `Retry-After` to that page

### Requirement: Browsers may reuse a preflight answer
The AppView's preflight answers SHALL let a browser cache them for at least ten minutes, so a web session doesn't preflight every call.

#### Scenario: Repeated calls from the web app
- **WHEN** a browser preflights a call from another origin
- **THEN** the answer carries an `Access-Control-Max-Age` of at least 600 seconds

### Requirement: The admin site stays out of cross-origin access
Requests under `/admin` SHALL get no cross-origin access headers, whatever origin they come from, preflights included.

#### Scenario: Another origin preflights an admin page
- **WHEN** a browser on another origin preflights a request to `/admin`
- **THEN** the answer carries no `Access-Control-Allow-Origin` header
