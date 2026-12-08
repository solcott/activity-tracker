package io.github.solcott.activitytracker.data.feed

import io.github.solcott.activitytracker.data.PENDING_CID
import io.github.solcott.activitytracker.data.isPendingCid
import io.github.solcott.activitytracker.lexicon.app.PostView

/** The CID a post sent this session carries until the AppView lists it with its real one (feed/posts, feed/quote-posts). */
const val PENDING_POST_CID = PENDING_CID

/** Whether this is the athlete's post as sent this session, not yet listed: it has no real CID, so nothing may reference it yet. */
val PostView.isPending: Boolean
    get() = isPendingCid(cid.value)
