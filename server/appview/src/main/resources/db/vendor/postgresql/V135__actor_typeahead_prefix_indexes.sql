-- Sign-in's handle suggestions (auth/handle-typeahead) match by prefix from two characters, below what the trigram indexes (V6) serve.
-- varchar_pattern_ops b-trees let LIKE 'ab%' seek on the handle and the lower-cased display name.
CREATE INDEX actors_handle_prefix_idx ON actors (handle varchar_pattern_ops);
CREATE INDEX actors_display_name_prefix_idx ON actors (lower(display_name) varchar_pattern_ops);
