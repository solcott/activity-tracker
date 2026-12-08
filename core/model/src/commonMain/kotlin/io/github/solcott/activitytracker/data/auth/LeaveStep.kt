package io.github.solcott.activitytracker.data.auth

/** How far a leave has got (auth/leaving), in the order it runs. */
enum class LeaveStep {
    /** This device's queued writes, import, recording and export are being discarded. */
    Discard,

    /** The athlete's spaces are being deleted, `self` first. */
    Spaces,

    /** The app's records are being deleted from the repo. */
    Repo,

    /** The account's data on this device is being cleared, and the session ended. */
    Local,
}
