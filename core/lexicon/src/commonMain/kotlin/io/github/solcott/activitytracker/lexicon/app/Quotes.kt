package io.github.solcott.activitytracker.lexicon.app

import io.github.solcott.activitytracker.lexicon.AtUri

/** This post as a quote of it shows it, one level deep: a quote of a quote links to the post that one quotes. */
fun PostView.asQuoted(): QuotedPost.Post =
    QuotedPost.Post(
        uri = uri,
        cid = cid,
        author = author,
        createdAt = createdAt,
        text = text,
        facets = facets,
        visibility = visibility,
        embed =
            when (val shared = embed) {
                is PostEmbedView.Proposal -> shared
                is PostEmbedView.Quote -> shared.quoted.uriOrNull()?.let(QuotedPostEmbed::Link)
                is PostEmbedView.Unknown -> null
            },
    )

/** The quoted post's URI, unless it's a kind this client doesn't know. */
fun QuotedPost.uriOrNull(): AtUri? =
    when (this) {
        is QuotedPost.Post -> uri
        is QuotedPost.Unavailable -> uri
        is QuotedPost.Unknown -> null
    }
