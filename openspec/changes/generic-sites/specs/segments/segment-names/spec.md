# Spec Delta

## MODIFIED Requirements

### Requirement: A name proposal is a public record
A name proposal SHALL be a `feed.segmentNameProposal` record in its proposer's repo, naming the segment or site by URI and holding a name that's non-empty after trimming and at most 100 graphemes. The site MAY be named by its `feed.site` URI or by a `feed.diveSite` URI, which follows a move (`sites/site-moves`). The AppView SHALL ignore one in any space, one with an invalid name, and one naming a segment or site it hasn't indexed. A proposal naming a site SHALL follow `sites/site-names`.

#### Scenario: Proposal written
- **WHEN** alice proposes "Wiggly Woods" for a segment
- **THEN** her repo gains a `feed.segmentNameProposal` naming the segment's URI and "Wiggly Woods"

#### Scenario: Blank name
- **WHEN** a proposal's name is only spaces
- **THEN** the AppView ignores it

#### Scenario: Proposal in a space
- **WHEN** a `feed.segmentNameProposal` appears in an athlete's `interactions` space
- **THEN** the AppView ignores it

#### Scenario: Proposal for a dive site
- **WHEN** alice proposes "Shark Alley" for a dive site
- **THEN** her repo gains a `feed.segmentNameProposal` naming the site's URI, which the AppView treats under the site naming rules

#### Scenario: Proposal naming a moved site's old URI
- **WHEN** bob's proposal names a dive site's `feed.diveSite` URI, and the site has since been moved to a `feed.site`
- **THEN** the AppView counts it as a proposal for the moved site
