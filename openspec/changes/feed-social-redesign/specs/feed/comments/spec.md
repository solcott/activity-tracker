# Spec Delta

## ADDED Requirements

### Requirement: The Comments screen draws each thread as a card
The Comments screen SHALL list each top-level comment and its replies as one card of rows, cards 12dp apart, in one column at the readable width at every window width:
- the top-level comment fills the card's first row: the avatar, the author and when it was written, the text, then Reply, its like and its menu;
- its replies follow in the same card, indented under it and split from it and each other by hairlines;
- "More replies" and a failed page of replies sit at the end of their thread's card;
- a placeholder for an unavailable top-level comment heads its card as today.

The count SHALL head the list, and the field SHALL stay at the screen's foot as today.

#### Scenario: Thread with a reply
- **WHEN** bob opens the Comments screen of alice's post, where carol's comment has bob's reply and dan's comment has none
- **THEN** he sees two cards: carol's comment with bob's reply indented under it, and dan's comment alone

#### Scenario: Wide window
- **WHEN** bob opens the same Comments screen in an Expanded window
- **THEN** the thread cards sit in one centred column at the readable width, with the field at the foot of that column
