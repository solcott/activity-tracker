# data/record-validation Specification

## Purpose
Defines how records are checked against their lexicons: what a check covers, which records are checked on the way out of the app and on the way into the AppView, what a failure does in each place, and when a PDS is asked to check a record itself.

## Requirements

### Requirement: A record is checked against its lexicon
A record SHALL be valid only when it satisfies its collection's lexicon record definition as the atproto lexicon rules define it: required and non-nullable fields, value types, string formats, lengths in UTF-8 bytes and in grapheme clusters, integer ranges, closed enums and consts, array lengths, blob `accept` and `maxSize`, and refs and union members checked against the definitions they name. Its `$type` SHALL be its collection.

#### Scenario: Over the grapheme limit
- **WHEN** a trail report's photo description has 301 grapheme clusters, over its `maxGraphemes` of 300
- **THEN** the record is invalid, and the failure names the field's path and the limit

#### Scenario: Missing required field
- **WHEN** an activity record has no `startedAt`
- **THEN** the record is invalid

#### Scenario: A string that isn't its format
- **WHEN** a comment's `subject` URI is not an `at-uri`
- **THEN** the record is invalid

#### Scenario: A known value we don't know
- **WHEN** an activity's sport is a value outside its `knownValues`
- **THEN** the record is valid

### Requirement: What a lexicon leaves open is accepted
A check SHALL accept fields the lexicon doesn't declare, values of a `knownValues` string outside its known list, and members of an open union whose `$type` the union doesn't list (without checking them further), since lexicons evolve and other apps may write more.

#### Scenario: Unknown field from a newer app
- **WHEN** a like record carries a field its lexicon doesn't declare
- **THEN** the record is valid

#### Scenario: Unknown member of an open union
- **WHEN** a post's embed is a member whose `$type` the open union doesn't list
- **THEN** the record is valid, and the member is not checked further

#### Scenario: A known value we don't know
- **WHEN** an activity's sport is a value outside its `knownValues`
- **THEN** the record is valid

### Requirement: A blob field accepts the type the PDS stores
The lexicon of every blob the app uploads SHALL accept each type a PDS may report for it, including the type a PDS works out from the bytes rather than the one the app sent. A record naming a blob by the type its PDS stored SHALL NOT be refused for that type.

#### Scenario: GPS track on a PDS that reads the bytes
- **WHEN** the app uploads an activity's GPX track and the PDS stores it as `application/xml`
- **THEN** the track's record passes its check and is published

#### Scenario: GPS track on a PDS that keeps the sent type
- **WHEN** the app uploads an activity's GPX track and the PDS stores it as `application/gpx+xml`
- **THEN** the track's record passes its check and is published

#### Scenario: A type the field doesn't allow
- **WHEN** a track's record names a blob stored as `image/png`
- **THEN** the record is refused, and the log names the field and the types it accepts

### Requirement: Every collection the app writes is checked
Every collection the app writes, to a repo or to a space, ours and the community and upstream ones, SHALL be checkable, and the build SHALL fail when a collection the app writes has no lexicon to check it against.

#### Scenario: A new collection without a lexicon
- **WHEN** a change makes the app write a collection whose lexicon isn't in the repository
- **THEN** the build fails and names the collection

### Requirement: The app never sends a record that fails its lexicon
Before writing a record to the athlete's or a club's repo or space, by any path (queued or immediate, as the athlete or as a club), the app SHALL check it and SHALL NOT send it when it is invalid, in every build. An invalid queued write SHALL be rejected as a write the server refuses is, without being sent; an invalid immediate write SHALL fail as that write fails when the PDS refuses it.

#### Scenario: Invalid queued activity
- **WHEN** a queued activity record breaks its lexicon
- **THEN** it is not sent, it is kept as rejected, and the writes for the same record wait behind it

#### Scenario: Invalid immediate write
- **WHEN** a privacy zones save builds a record that breaks its lexicon
- **THEN** nothing is sent and the save fails with the error it shows when the PDS refuses it

### Requirement: A failed check is logged without the record's content
Every failed check, in the app and in the AppView, SHALL be logged with the collection (and in the AppView the record's URI), the path of the field that failed and the rule it broke, and SHALL NOT log any field's value.

#### Scenario: Log names the rule, not the content
- **WHEN** a comment is refused for being over its length
- **THEN** the log names the collection, the `text` field and its `maxGraphemes`, and doesn't contain the comment's text

### Requirement: The athlete sees an invalid change as one that couldn't be published
A queued change refused for failing its lexicon SHALL be counted and listed as a change that couldn't be published, with retry and discard as for one the server refused. Its item SHALL say the app couldn't publish it, rather than that the server refused it, without the failure's details.

#### Scenario: Refused before sending
- **WHEN** the athlete's comment was refused for failing its lexicon
- **THEN** the upload queue lists the comment as one the app couldn't publish, and retry sends it again only once it passes

### Requirement: The AppView indexes only valid records
The AppView SHALL check every record it receives, from the firehose and from a repo or space reindex, against its collection's lexicon before indexing it, and SHALL NOT index one that is invalid: an invalid create is skipped, and an invalid update removes what was indexed for that record, as a delete does. Each skip SHALL be counted per collection. A record of a collection the AppView doesn't index SHALL be ignored as before, without a check.

#### Scenario: Another app's invalid like
- **WHEN** the firehose delivers a like whose `subject` is not a strong ref
- **THEN** it isn't indexed, the activity's like count doesn't change, and the skip is counted for the like collection

#### Scenario: An update that turns invalid
- **WHEN** an indexed comment is updated to a record over its length
- **THEN** the comment no longer shows, as if it had been deleted

#### Scenario: Reindex skips invalid records
- **WHEN** a repo reindex reads an activity record that breaks its lexicon
- **THEN** that activity isn't indexed and the reindex goes on with the next record

#### Scenario: Reindex checks records it already holds
- **WHEN** a repo reindex reads an activity the index already holds at the same CID, indexed before validation, and it breaks its lexicon
- **THEN** it's counted, and removed from the index unless the AppView runs with `APPVIEW_INVALID_RECORDS=index`

### Requirement: The PDS checks records whose lexicons it can resolve
For a collection whose lexicon a PDS can resolve (the upstream and community collections the app writes to a repo), a repo write, alone or in a batch of writes to such collections only, SHALL leave validation to the PDS's default, so the PDS checks the record when it knows the lexicon. For our own collections, whose lexicons a PDS can't resolve until they are published, a repo write SHALL ask the PDS not to validate. Space writes SHALL keep asking the PDS not to validate.

#### Scenario: A for-my.space mirror record
- **WHEN** the app writes the athlete's for-my.space activity mirror to their repo
- **THEN** the write doesn't set `validate`, and a record the PDS finds invalid is refused as any refused write is

#### Scenario: Our own record
- **WHEN** the app writes an activity to the athlete's repo
- **THEN** the write sets `validate` to false
