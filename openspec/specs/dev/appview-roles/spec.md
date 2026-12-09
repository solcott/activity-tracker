# dev/appview-roles Specification

## Purpose
Lets the AppView's API run as several processes, so the routes athletes' PDSes depend on (`checkAccess`, which every read of an athlete's spaces by anyone else waits for) keep answering while one process restarts, while indexing stays in a single worker process, which its in-memory locks assume.

## Requirements

### Requirement: A process serves the API, the worker, or both
The AppView SHALL read its roles from `APPVIEW_ROLES`, comma-separated `api` and `worker`, both when unset or blank, and SHALL refuse to start on an unknown role. A process with the `api` role SHALL serve every client, PDS and space host route (XRPC, the well-known documents, images). A process with the `worker` role SHALL run every background worker and mount the admin site, whose actions drive those workers.

#### Scenario: A replicated API
- **WHEN** two processes run with `APPVIEW_ROLES=api` and one with `APPVIEW_ROLES=worker`, and one API process restarts
- **THEN** the other keeps answering `checkAccess` and clients, and indexing goes on in the worker

### Requirement: A process leaves out the work of a role it lacks
A process without the `api` role SHALL serve only the `_health` and `_ready` probes and the admin site; one without the `worker` role SHALL run no background worker and not mount the admin site.

#### Scenario: A worker alone
- **WHEN** a process runs with `APPVIEW_ROLES=worker`
- **THEN** it answers the probes and the admin site, and `404` for client routes

### Requirement: One worker runs at a time
On PostgreSQL, a process with the `worker` role SHALL take a session advisory lock on a connection of its own before starting any worker, waiting while another process holds it, and SHALL end itself if that connection is lost, so two workers never index at once. Where the database has no advisory locks (H2), it SHALL start without one.

#### Scenario: A rolling deploy of the worker
- **WHEN** a new worker starts while the old one still runs
- **THEN** the new one waits, starting its workers only once the old one has stopped and its connection closed

### Requirement: Only the lock holder answers the admin site
Where several processes have the `worker` role on Fly.io, a process waiting for the worker lock SHALL NOT run an admin request: it SHALL ask Fly's proxy to replay the request on the lock holder's machine, named by the `application_name` the holder gave its lock connection, and SHALL answer `503` with a `Retry-After` while no process holds the lock or for a request already replayed once. Off Fly, every process serves its own admin site.

#### Scenario: An admin page reaches the standby
- **WHEN** an admin request reaches a machine waiting for the worker lock while another machine holds it
- **THEN** it answers with `fly-replay: instance=<holder>` and runs nothing, and the holder serves the request

#### Scenario: The holder has just stopped
- **WHEN** an admin request reaches a waiting machine while no machine holds the lock
- **THEN** it answers `503` with `Retry-After`, and serves admin requests itself once it takes the lock

### Requirement: Notices reach the worker from any process
A space notice (`notifySpace`, `notifySpaceUpdate`) answered by any process SHALL make the space due in the database and count the notice there, so a sync running in the worker when it arrived pulls again as soon as it ends, as it would for a notice the worker answered itself.

#### Scenario: A write during a pull
- **WHEN** an API process answers a write notice for a space the worker is pulling at that moment
- **THEN** the worker's pull, once done, leaves the space due at once instead of at the next reconcile
