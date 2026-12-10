package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.activity.AlreadyBroughtInException
import io.github.solcott.activitytracker.data.activity.PendingWritesException
import io.github.solcott.activitytracker.data.clubs.ClubHandOverRefusedException
import io.github.solcott.activitytracker.data.clubs.ClubHostClosedException
import io.github.solcott.activitytracker.data.clubs.ClubInboxMissingException
import io.github.solcott.activitytracker.data.clubs.ClubMembersPrivateException
import io.github.solcott.activitytracker.data.clubs.GroupSessionRefusedException
import io.github.solcott.activitytracker.data.di.SpacesUnsupportedException
import io.github.solcott.activitytracker.data.toDataError
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors

/**
 * [cause] as a [UiError] of [kind]: what failed, and why as a [io.github.solcott.dataresult.DataError] (unreachable, a server's answer, an
 * unreadable reply), never the exception's message. Here rather than beside [UiError] because classifying needs the atproto client's
 * exceptions, which the screen contracts never see.
 */
fun UiError.Companion.of(kind: UiError.Kind, cause: Throwable): UiError = UiError(kind, cause.toDataError())

/**
 * [cause] as a [UiError] of [kind], except that a session without access to the athlete's spaces is told to sign in again, one whose PDS
 * doesn't host spaces is told so, a save waiting on unsent writes says so, a shared activity already brought in says so, an invitee with no
 * club inbox is told to open Clubs first, a club write with no session as the club says where it can be made, a host that creates clubs
 * only for those it admitted says so, and a members list the host keeps to members says so.
 */
fun uiErrorOf(kind: UiError.Kind, cause: Throwable): UiError =
    when {
        cause is XrpcException && cause.error == SpaceErrors.SCOPE_MISSING -> UiError(UiError.Kind.SignInAgain)
        cause is SpacesUnsupportedException -> UiError(UiError.Kind.SpacesUnsupported)
        cause is PendingWritesException -> UiError(UiError.Kind.WritesPending)
        cause is AlreadyBroughtInException -> UiError(UiError.Kind.AlreadyBroughtIn)
        cause is ClubInboxMissingException -> UiError(UiError.Kind.ClubInboxMissing)
        cause is GroupSessionRefusedException -> UiError(UiError.Kind.ClubSessionMissing)
        cause is ClubHandOverRefusedException -> UiError(UiError.Kind.ClubLastOwner)
        cause is ClubHostClosedException -> UiError(UiError.Kind.ClubHostClosed)
        cause is ClubMembersPrivateException -> UiError(UiError.Kind.ClubMembersPrivate)
        else -> UiError.of(kind, cause)
    }
