# Spec Delta

## ADDED Requirements

### Requirement: Held writes don't slow the others
The time the client takes to send a write that may go SHALL NOT grow with the number of rejected writes and writes held behind them. A run that sends nothing SHALL change nothing in the queue.

#### Scenario: Import with many refused writes
- **WHEN** 3,000 writes are held behind rejected ones and the athlete likes an activity
- **THEN** the like is sent as soon as it is with none held

#### Scenario: Nothing to send
- **WHEN** a run finds only rejected writes and writes held behind them
- **THEN** it ends without sending, removing or changing any of them
