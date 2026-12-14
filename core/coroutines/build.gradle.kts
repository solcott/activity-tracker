plugins {
    id("activitytracker.kmp.library")
}

// Coroutine-safe catching helpers (runSuspendCatching, Result.throwIf) shared by every client and server module. Zero dependencies:
// kotlin.coroutines.cancellation.CancellationException is in the Kotlin standard library.
