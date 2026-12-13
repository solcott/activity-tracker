## ADDED Requirements

### Requirement: The web app is reachable on a public hostname in device mode
Device mode's tunnel SHALL serve the web dev server on `web-<device host>`, keeping the cross-origin isolation headers the web app's database needs, and the local AppView SHALL list that origin among its web origins, so the dev web app opened there signs in from any device.

#### Scenario: Web sign-in from a phone
- **WHEN** device mode is on, the web dev server is running, and someone opens `https://web-<device host>` on a phone and signs in to a local `.test` account
- **THEN** sign-in completes and the feed opens

#### Scenario: Setting up an older tunnel
- **WHEN** a developer whose tunnel was set up before the web hostname runs device setup again
- **THEN** the web hostname is routed and added to the ingress file, and the other hostnames keep working
