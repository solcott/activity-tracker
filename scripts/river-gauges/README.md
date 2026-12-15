# River gauge mapping files

One file per region, `<region>.json`, read by the segment importer's `publish-paths` (segments/whitewater-sections; `--gauges` names
another file). It links each whitewater section the region imports to the USGS monitoring location that measures its flow, and
optionally to the flows it runs between. The importer writes them onto the section's `feed.path` record as `river`, in whole litres a
second; the AppView polls the linked gauges.

```json
{
  "sections": [
    {
      "section": "r123",
      "name": "Westwater Canyon",
      "usgsSite": "USGS-09163500",
      "range": { "from": 1500, "to": 12000, "unit": "cfs" },
      "source": "https://example.org/the-public-page-the-range-comes-from"
    }
  ]
}
```

- `section`: the section's OSM element, `r<id>` for a `whitewater=section` or `route=whitewater` relation, `w<id>` for any of a section's
  ways (a `whitewater=section` way, or a river way carrying `whitewater:section_name`). Its path's `sectionElements` in the region's paths
  file lists them.
- `usgsSite`: `USGS-` and the 8 to 15 digit site number, as `https://waterdata.usgs.gov/monitoring-location/<site>/` shows it.
- `range` (optional): the lowest and highest runnable flow, `cfs` or `m3s`, the low below the high. It needs `source`, a public http(s)
  page the range was read from (a land manager's permit or river page). American Whitewater's data isn't used: its terms aren't an open
  licence.
- `name` is for the reviewer only.

Review before an import: every `section` is a real OSM element of the section meant, every site is the gauge on that stretch, and every
range is what its source says. `publish-paths` lists each entry it refuses and why (no imported river section, a section that couldn't be
oriented downstream, a malformed id or site, an upside-down or unsourced range, whose gauge is kept), and a section the file no longer
lists loses its gauge at the next republish.

`us-utah.json` lists no section yet: Geofabrik's Utah taginfo of 2026-12-14 counts no `whitewater` and no `whitewater:section_name`
tag at all, so OpenStreetMap maps no section there to link. Once Westwater Canyon is mapped (on the Colorado River below USGS 09163500,
Colorado River near Colorado-Utah State Line), add its element and `USGS-09163500`, with a range only from a public source you have
checked.
