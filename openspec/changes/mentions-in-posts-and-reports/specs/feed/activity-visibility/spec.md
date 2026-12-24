# Spec Delta

## ADDED Requirements

### Requirement: Choosing who sees an activity says who of those mentioned won't
While the choices of who sees the activity are open on a form whose description mentions someone the chosen audience leaves out, one muted line under them SHALL name that person, or say how many when more than one. It SHALL follow the choice and the description, and SHALL NOT hold back Save or read as a warning. It SHALL NOT show for Public, for a reason that involves a block, or when who is in the audience couldn't be read.

#### Scenario: Narrowing a ride
- **WHEN** alice's ride mentions Dana, who follows her but isn't one of her mutuals, and she opens Who sees it on Edit and chooses Mutuals
- **THEN** a line under the choices reads "You mention Dana, who won't see it.", and Save still works

#### Scenario: Back to Followers
- **WHEN** she then chooses Followers
- **THEN** the line goes

#### Scenario: Three people
- **WHEN** the description mentions Dana, Lee and Carol, and only Carol is one of alice's mutuals
- **THEN** choosing Mutuals says that 2 people she mentions won't see it

#### Scenario: Offline
- **WHEN** she opens Edit on that ride without a connection
- **THEN** no line shows, and nothing says that it couldn't be worked out
