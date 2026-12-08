package io.github.solcott.activitytracker.data.activity

/** An upload queue item's state (data/upload-queue). */
enum class UploadState {
    /** None of its writes is sent. */
    Waiting,

    /** Some are sent, or one is being sent. */
    Uploading,

    /** All are sent. */
    Uploaded,

    /** One was refused by the server. */
    Refused,

    /** An imported file that couldn't be read again at save. */
    Skipped,
}
