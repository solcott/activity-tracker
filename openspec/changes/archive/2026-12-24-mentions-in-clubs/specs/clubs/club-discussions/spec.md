## ADDED Requirements

### Requirement: A thread's text takes mentions
The text field of New thread SHALL take mentions (`feed/mentions`), and the thread SHALL be saved with them in the author's copy of the discussion space. Its title SHALL NOT. A thread SHALL show its mentions as soon as it's posted, before the AppView lists it. A post that is refused SHALL keep them in the sheet with the text.

#### Scenario: Calling on a clubmate
- **WHEN** alice writes "@dana.test can you lead?" with Dana picked, and posts
- **THEN** the thread is listed at once, and on its page "@dana.test" opens Dana's profile

#### Scenario: Session lacks the scope
- **WHEN** the post is refused because she must sign in again
- **THEN** the sheet still holds the text, with `@dana.test` still a mention in it

### Requirement: The list of threads colours mentions
In the club's list of threads, a mention in the start of a thread's text SHALL be coloured and SHALL NOT be a link, and one the cut runs through SHALL be plain. Choosing any part of the row SHALL open the thread.

#### Scenario: Tapping a name in the list
- **WHEN** bob taps "@dana.test" in a thread's row
- **THEN** the thread opens, not Dana's profile
