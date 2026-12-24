-- Segment name search (segments/segment-records). Under three characters no trigram index narrows the name, so the search reads every
-- listed segment of the sport: 55,700 rides of 202,737 segments, from 35,000 table pages. This index holds what the statement groups,
-- filters and ranks by (nameListed, searchNames), so PostgreSQL answers from 2,900 of its own pages instead. A new column in that
-- statement has to join it, or the search reads the table again.
CREATE INDEX segments_name_search_idx ON segments (sport, status)
    INCLUDE (kind, author_did, uri, cid, group_uri, current_name, min_lat_e7, max_lat_e7, min_lng_e7, max_lng_e7);
