# Spec Delta

## ADDED Requirements

### Requirement: Nordic lines are their own sport group and keep their ids
The importer SHALL give OSM `piste:type=nordic` ways, `route=ski` relations and agencies' cross-country ski uses the `nordic` group, and `piste:type=skitour` ways the `ski` group. A nordic candidate's id SHALL be computed as if its group were `ski`, so lines imported before the split keep their ids, and `refine` SHALL rewrite a published segment's `sport` to its candidate's, reporting how many it moved.

#### Scenario: A nordic piste published as ski
- **WHEN** the importer's repo holds a `ski` segment whose candidate is now `nordic`, and `refine` runs with the region's candidates
- **THEN** the segment's record is rewritten with `sport` `nordic`, every other field kept
