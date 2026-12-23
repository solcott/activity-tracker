package io.github.solcott.activitytracker.app.club

/**
 * When a write as a club needs the athlete to sign in as the club again: no session as the club, or a failure [isScopeMissing] names (a
 * session granted before the write's scope), sets [needsSignIn] to true, and a success sets it back to false.
 */
class ClubSignInNeed(val isScopeMissing: (Throwable) -> Boolean, val needsSignIn: (Boolean) -> Unit)
