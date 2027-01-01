# ui/help Specification

## Purpose
Short answers, inside the app, to what athletes ask most: who sees an activity, why it isn't showing yet, how to bring one in, where it is kept, and what the training terms mean.

## Requirements

### Requirement: Settings has a Help page
Settings SHALL have a Help page on every platform, its row after Safety, listing questions in one card. A question SHALL open to its answer in place, one at a time. The page SHALL need no connection. Desktop's Help menu SHALL open it, and it SHALL have a link of its own (`/settings/help`).

#### Scenario: Who can see my activities
- **WHEN** alice opens Help in Settings and chooses "Who can see my activities?"
- **THEN** its answer names the four audiences and where to set the default, under the question

#### Scenario: Another question
- **WHEN** alice then chooses "How do I hide where I live?"
- **THEN** that answer opens and the first closes

#### Scenario: From the desktop menu
- **WHEN** alice chooses Help › Activity Tracker Help on desktop
- **THEN** Settings opens with its Help page

### Requirement: Help says only what the app does
Each answer SHALL describe what the app does now, in the words its screens use, and SHALL be changed with the behaviour it describes.

#### Scenario: Importing
- **WHEN** alice reads how to add activities from a watch
- **THEN** the answer names file types Import takes
