# Spec Delta

## MODIFIED Requirements

### Requirement: The new goal form
New goal SHALL be offered from the Goals page's bar. The form SHALL show the kind, then the goal's fields for that kind, then for a volume or sessions goal a line comparing the target with the athlete's last 8 periods, then Who sees it as a choice list set to Only me, then a Say when it's met switch, off, whose line says what it shows ("The activity that meets it says "Weekly distance goal met", never the numbers.") and follows the goal's kind, measure and period as they change. It SHALL commit from the save bar, which names the goal and its audience ("Run 40 km a week · Only me") beside Add goal, and Cancel SHALL ask before dropping entered fields.

#### Scenario: Adding a goal
- **WHEN** the athlete enters Run, Distance, 40 km, Week and taps Add goal
- **THEN** the goal is saved as Only me with Say when it's met off, and appears in This week

#### Scenario: The switch's line follows the goal
- **WHEN** the athlete changes the measure from Distance to Moving time with Every set to Month
- **THEN** the switch's line reads "The activity that meets it says "Monthly moving time goal met", never the numbers."

## ADDED Requirements

### Requirement: Say when it's met on a goal's page
A goal's page SHALL show the athlete a Say when it's met switch after Who sees it, with the line "On the activity that meets it, without numbers". Changing it SHALL save at once, and SHALL say that it applies to every met period, past ones included. Another viewer SHALL NOT see it.

#### Scenario: Turning it on
- **WHEN** the athlete turns on Say when it's met for "Run 40 km a week", met in seven past weeks
- **THEN** it saves, and the run that met each of those weeks shows the mark from the next read

### Requirement: The Goals page names the marked activity
When a goal in the This week card with Say when it's met on is met, the card SHALL say which activity shows its mark and to whom: its day and sport ("Saturday's run said so"), then that the mark shows on the activity's title to whoever can see it while the goal and its numbers keep the goal's visibility. Tapping it SHALL open the activity. Only the athlete SHALL be shown it.

#### Scenario: A met week
- **WHEN** alice's Only me "Run 40 km a week" is met by Saturday's run "Frosty river loop"
- **THEN** This week reads "Saturday's run said so", with ""Weekly distance goal met" shows on Frosty river loop to whoever can see that run. The goal and its numbers stay Only me."
