# Spec Delta

## ADDED Requirements

### Requirement: Live results on Record are never efforts
The phone's live segment results while recording (`record/live-segments`) SHALL NOT be efforts. The AppView's matching of uploaded segment tracks SHALL stay the only source of efforts, bests, ranks, leaderboards and Mayors boards. The AppView SHALL accept no effort from a client.

#### Scenario: Different from the live time
- **WHEN** Record showed alice 6:31 on a segment and the AppView's matching of her uploaded track gives 6:32
- **THEN** her effort, her best and her rank use 6:32

#### Scenario: Live only
- **WHEN** Record showed alice a segment done that the AppView doesn't match after upload
- **THEN** she has no effort on it
