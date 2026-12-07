package io.github.solcott.activitytracker.data.activity

/** What a combine suggestion looks like, from where and when the athlete's own data shows its activities ended and started. */
enum class CombineCue {
    /** The two overlap: one activity recorded on two devices. */
    SameActivity,

    /** The later one starts a few minutes after, and close to where, the earlier one ended. */
    SwitchedDevices,

    /** The later one starts well above where the earlier one ended. */
    ShuttleOrLift,

    /** Anything else, including activities whose ends aren't known (a polyline trimmed by a privacy zone, say). */
    Break,
}
