package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.identity.ReservedNames
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.OutsideVerification
import io.github.solcott.activitytracker.lexicon.app.PausedVerification
import io.github.solcott.activitytracker.lexicon.app.VerificationSource
import io.github.solcott.activitytracker.lexicon.app.VouchVia
import kotlin.time.Instant
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction

// How vouches (clubs/delegated-verification) join a subject's shown identity: judged by the names shown, then listed under their roots.

/**
 * Judges [graph]'s vouches by the names shown here: first by names as written, to learn which roots' vouches make each organization a
 * reservation's owner, then by each name shown or withheld given those owners.
 */
internal fun JdbcTransaction.judgeVouches(graph: VouchGraph, reserved: ReservedNames): JudgedVouches {
    val written = { did: String -> graph.facts[did]?.name }
    val vouchedRoots =
        if (reserved.reservations.none { it.ownerVerifiers.isNotEmpty() }) emptyMap()
        else
            (graph.judge(written) + graph.judgeDelegations(written))
                .filter { it.counted }
                .groupBy({ it.vouch.subject }) { checkNotNull(it.root).did }
                .mapValues { it.value.toSet() }
    val identities = graph.facts.values.map { IdentityOf(it.did, it.handle, it.name, club = it.isClub) }
    val holders = nameHolders(identities, reserved, vouchedRoots)
    val shownNames = graph.facts.mapValues { (did, facts) -> facts.name?.takeIf { reserved.withheld(it, holders.getValue(did)) == null } }
    return JudgedVouches(graph, vouchedRoots, shownNames, graph.judge { shownNames[it] })
}

/** Where a vouch sorts among a subject's verifications: its root's place, then its own vouch before delegated ones by date. */
internal fun VouchVerdict.ordered(): ShownOrder =
    ShownOrder(checkNotNull(root).position, if (via == null) Long.MIN_VALUE + 1 else vouch.createdAt)

/** Where a verification sorts among a subject's: its root's [position] in the operator's order, then [at] (outside first, then by date). */
internal data class ShownOrder(val position: Int, val at: Long)

/** A counted vouch as `verifiedBy` lists it: under its root, with the delegate that wrote it as [JudgedVouches] shows it. */
internal fun VouchVerdict.view(judged: JudgedVouches): OutsideVerification {
    val trust = checkNotNull(root)
    return OutsideVerification(
        Did(trust.did),
        name = trust.name,
        createdAt = Instant.fromEpochMilliseconds(vouch.createdAt),
        source = VerificationSource.VOUCH,
        relation = vouch.relation,
        via = viaView(judged),
        writerIsClub = judged.graph.facts[via ?: trust.did]?.isClub,
    )
}

/** A paused vouch as the subject's own `verificationPaused` lists it, with what it was given for. */
internal fun VouchVerdict.pausedView(judged: JudgedVouches): PausedVerification {
    val trust = checkNotNull(root)
    return PausedVerification(
        Did(trust.did),
        name = trust.name,
        createdAt = Instant.fromEpochMilliseconds(vouch.createdAt),
        verifiedHandle = Handle(vouch.handle),
        verifiedName = vouch.displayName,
        source = VerificationSource.VOUCH,
        relation = vouch.relation,
        via = viaView(judged),
        verifiedKind = vouch.kind,
    )
}

/** The delegate that wrote a vouch, by its verified handle and the name shown here. */
internal fun VouchVerdict.viaView(judged: JudgedVouches): VouchVia? = via?.let { did ->
    VouchVia(Did(did), handle = Handle(judged.graph.facts[did]?.handle ?: Handle.INVALID.value), displayName = judged.shownNames[did])
}
