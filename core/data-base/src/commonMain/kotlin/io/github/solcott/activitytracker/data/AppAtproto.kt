package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.SpaceScopes
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.AppViewErrors
import io.github.solcott.activitytracker.lexicon.app.AthleteSpaceType
import io.github.solcott.activitytracker.lexicon.app.ClubDiscussionSpaceType
import io.github.solcott.activitytracker.lexicon.app.ClubSpaceType
import io.github.solcott.activitytracker.lexicon.community.CalendarCollectionSpaceType

// What the app hands :core-atproto, which names nothing of the app's (dev/module-boundaries).

/** The service fragment our AppView's DID document lists as the managing app of athletes' spaces. */
const val MANAGING_APP_FRAGMENT = "activitytracker_space"

/** What the granted scope allows in the space types we write to and generate, filled from their declared collections. */
val AppSpaceScopes =
    SpaceScopes(
        mapOf(
            AthleteSpaceType.NSID to AthleteSpaceType.collections,
            ClubSpaceType.NSID to ClubSpaceType.collections,
            ClubDiscussionSpaceType.NSID to ClubDiscussionSpaceType.collections,
            CalendarCollectionSpaceType.NSID to CalendarCollectionSpaceType.collections,
        ),
    )

/**
 * The app's loopback client, asking for [scope] and declaring [declared], every scope the app may ask for (`AppScopes.athlete` and
 * `AppScopes.declared` for the build's permission-set choice; auth/permission-sets).
 */
fun OAuthClientConfig.Companion.appLoopback(
    redirectUri: String,
    scope: String = AppScopes.DEFAULT_SCOPE,
    declared: String = AppScopes.DECLARED_SCOPE,
): OAuthClientConfig = loopback(redirectUri, scope, declared)

/** The web app's client for its page [origin] (auth/web-client), asking for [scope] and declaring [declared] as [appLoopback] does. */
fun OAuthClientConfig.Companion.appForWebOrigin(
    origin: String,
    appViewUrl: String,
    scope: String = AppScopes.DEFAULT_SCOPE,
    declared: String = AppScopes.DECLARED_SCOPE,
): OAuthClientConfig = forWebOrigin(origin, appViewUrl, scope, declared)

/** [block]'s answer, or null when the AppView answers [AppViewErrors.NOT_FOUND]: what it asked for isn't served to this viewer. */
inline fun <T> nullWhenNotFound(block: () -> T): T? =
    try {
        block()
    } catch (e: XrpcException) {
        if (e.error == AppViewErrors.NOT_FOUND) null else throw e
    }
