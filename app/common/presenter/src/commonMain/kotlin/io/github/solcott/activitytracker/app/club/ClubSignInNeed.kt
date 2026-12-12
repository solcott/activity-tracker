package io.github.solcott.activitytracker.app.club

/**
 * When a write as a club needs the athlete to sign in as the club again: a failure [isScopeMissing] names (a session as the club granted
 * before the write's scope) sets [needsSignIn] to true, and a success sets it back to false.
 */
internal class ClubSignInNeed(val isScopeMissing: (Throwable) -> Boolean, val needsSignIn: (Boolean) -> Unit)
