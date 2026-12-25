package io.github.solcott.activitytracker.data.auth

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Multibinds
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did

/**
 * What a domain keeps for an account on this device and drops when the athlete signs out (not when a session expires) or leaves. Each
 * domain contributes one (`@ContributesIntoSet(AppScope::class)`), so `auth` names none; they run in [order], lowest first.
 *
 * Leaving (auth/leaving) runs every one in its first step, before the athlete's spaces and repo are deleted, and a failure stops the leave
 * there to run again ([AuthRepository.discardAccountOrThrow]); it runs them once more as the session ends. So [signedOut] must drop only
 * what this device keeps, never anything a later leave step reads, and must be safe to run twice.
 */
interface AccountCleanup {
    /** Where this runs among the others: lower first. A batch save stops before an export is cancelled, as leaving always did. */
    val order: Int
        get() = 0

    /** [did] signed out or left: drop what is kept for them. */
    suspend fun signedOut(did: Did)

    /** Whether [did] has work running that leaving must wait for, since leaving would pull what it reads away from under it. */
    suspend fun holdsLeave(did: Did): Boolean = false
}

/** What a domain would leave behind if the athlete signed out now, added to the sign-out check's summary ([SignOutCheck]). */
fun interface PendingWorkCheck {
    /** [work] with this domain's pending work for [did] added. */
    suspend fun addTo(did: Did, work: PendingWork): PendingWork
}

/** A sign-in that comes back through the app's redirect but isn't the account's own (a club's), which its domain completes. */
interface SignInRedirect {
    /** Whether the redirect carrying [state] is this one's. */
    suspend fun owns(state: String?): Boolean

    /** Completes the sign-in [callback] came back from. */
    suspend fun complete(callback: Map<String, String>)

    /** The browser was closed before it came back, whichever sign-in it was open for: end this one's, if it was waiting. */
    suspend fun browserClosed() = Unit

    /**
     * The athlete is back in the app and no redirect has come, though the browser may still be open behind it: stop waiting for this one,
     * but let it finish should its redirect come after all.
     */
    fun returnedToApp() = Unit
}

/** Declares the app's hook sets, so an app whose domains contribute none still has them. */
@ContributesTo(AppScope::class)
interface AccountHookSets {
    @Multibinds(allowEmpty = true) fun accountCleanups(): Set<AccountCleanup>

    @Multibinds(allowEmpty = true) fun signInRedirects(): Set<SignInRedirect>
}

/** Declares the session's pending-work checks. */
@ContributesTo(SessionScope::class)
interface PendingWorkChecks {
    @Multibinds(allowEmpty = true) fun pendingWorkChecks(): Set<PendingWorkCheck>
}
