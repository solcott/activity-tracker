# Spec Delta

## ADDED Requirements

### Requirement: An import leads with its count
An import group SHALL lead with how many of its activities are uploaded out of all it saved, set larger than its label, and a progress bar. Below them it SHALL list what needs the athlete (refused items, with Send again, and skipped ones with why), then the import's progress by the month its activities started, then the action to cancel the rest.

#### Scenario: Import part way
- **WHEN** 412 of an import's 1,362 activities are uploaded, one was refused and October's are uploading
- **THEN** the group leads with 412 of 1,362, lists the refused ride under what needs the athlete with Send again, and shows October as uploading among its months

#### Scenario: Nothing needs the athlete
- **WHEN** an import has no refused or skipped activities
- **THEN** its group shows no section for what needs the athlete
