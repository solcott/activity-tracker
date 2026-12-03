## MODIFIED Requirements

### Requirement: The gear page lists components
An item's gear page SHALL list the items mounted on it now under On it now, each with its kind, main total and since date, and the items mounted on it before in a folded Previous strip, each with its mount dates. On the owner's page each current item SHALL offer Replace and Unmount from its own menu, and the list SHALL end with Mount a component. A mounted item's page SHALL show its mount history. Other viewers SHALL see only the items they may see.

#### Scenario: Bike with current and past parts
- **WHEN** the athlete opens the Tarmac after replacing Chain #3 with Chain #4
- **THEN** On it now lists Chain #4 with its distance, and the Previous strip opens to Chain #3 with its mount dates

#### Scenario: Follower sees no actions
- **WHEN** a follower opens the Tarmac
- **THEN** On it now lists the parts they may see with no menu and no Mount a component
