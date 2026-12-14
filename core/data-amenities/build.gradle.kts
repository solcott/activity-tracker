plugins {
    id("activitytracker.data")
}

// The amenities domain (dev/module-boundaries), layer 7 of :core-data's domains: OpenStreetMap amenities along a path or segment, near a
// site and in a map's box (places/amenities), read from the AppView and never written. It builds on :core-data-base alone and on no other
// layer-7 domain. :core-data exposes this module to its dependents.
