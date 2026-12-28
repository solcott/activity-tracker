# Spec Delta

## MODIFIED Requirements

### Requirement: A summary has its source's audience
A heart rate summary SHALL be in the Heart rate category and a power summary in the Power category. A set summary, its count and its total weight SHALL be in the Sets category. Length summaries SHALL be core. No summary SHALL be stored wider than the data it was made from: where lengths are stored narrower than their activity, no summary of them SHALL be written.

#### Scenario: Heart rate for followers
- **WHEN** alice publishes a Public yoga session with Heart rate set to Followers
- **THEN** its public record holds no heart rate summary, and her followers see the picture

#### Scenario: Narrowed later
- **WHEN** alice changes that session's Heart rate to Only me
- **THEN** its heart rate summary moves with the rest of its heart rate, and nobody else sees the picture

#### Scenario: Sets for followers
- **WHEN** alice publishes a Public strength session with Sets set to Followers
- **THEN** its public record holds no set summary, count or total weight, and her followers see the sets picture

### Requirement: Sets picture
The sets picture SHALL show one row per exercise, in the order first done: its name, a block per active set as long as its weight, and its sets, reps and heaviest weight. Reps SHALL be left out when its sets differ. With no weights at all, blocks SHALL be as long as the reps. A set with no weight among weighted ones, or no reps where blocks show reps, SHALL be a short outlined block. The caption SHALL give the set count and, when known, the total weight in the viewer's units.

#### Scenario: Weighted session
- **WHEN** a session has squats at 80, 90 and 90 kg and rows at 50 and 50 kg, 10 reps each
- **THEN** a Squat row shows three blocks and "3 × 10 · 90 kg", a Row row shows two shorter ones and "2 × 10 · 50 kg", and the caption reads "5 sets · 3,600 kg"

#### Scenario: Bodyweight session
- **WHEN** a session's sets have reps and no weights
- **THEN** its blocks are as long as their reps, and neither its rows nor its caption give a weight

#### Scenario: Circuit
- **WHEN** a session goes round squats and rows three times
- **THEN** it shows one Squat row and one Row row of three blocks each

#### Scenario: A hold among bodyweight sets
- **WHEN** a session has 20 push-ups and a 45-second plank, with no weights
- **THEN** the Plank row shows one short outlined block and "1 set"
