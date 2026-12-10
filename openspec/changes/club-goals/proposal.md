# Proposal

## Why

Clubs want shared targets, such as "10,000 km in December", that members work toward together and see grow. Club stats already count members' activities without revealing any of them, so a club goal can stand on them. This builds on `add-goals`.

## What Changes

- **Setting a goal.** A club's admins set a goal for the club: a name, a measure (distance, moving time, elevation or activity count), a sport and a span. It's served to whoever may see the club's events.
- **Progress** is the club's stats total over the span, counted by the same rules: no Only me activities, no members who left the club's stats, and blocks applied.
- **Joining.** A member joins a club goal from the Goals page or the club page. Joining saves a goal of their own that names the club goal and is Only me by default. Their share ("you gave 214 km") is their own total under the same rules, served only to them.
- **Where it shows:**
  - the Goals page gains a Club card;
  - the empty Goals page offers the clubs' goals to join;
  - the club page's This week card shows the club's goals in progress.

## Capabilities

### New Capabilities
- `goals/club-goals`: who sets a club goal, how it's stored and served, its progress and a member's share, and joining.

### Modified Capabilities
- `goals/goal-records`: the club kind.
- `goals/goals-page`: the Club card and the clubs' goals on the empty page.
- `clubs/club-page`: club goals in the This week card.

## Impact

- **Lexicons:** `club.goal`, the club kind on `goal.goal`, and their views.
- **AppView:** indexes club goals where club events are kept, and reads club stats totals over a span.
- **Client:** the Club card, joining, the club page and the admins' form, on Compose and iOS.

## Still to decide

- Which club roles may set a goal.
- Whether a club goal may count sports outside the club's own.
