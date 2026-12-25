package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Comments
import org.jetbrains.exposed.v1.core.Join
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.alias
import org.jetbrains.exposed.v1.core.eq

/** Each comment with its thread's top-level one ([Roots]), when that's indexed on the same subject. */
internal fun Join.withThreadRoots(): Join =
    join(
        Roots,
        JoinType.LEFT,
        Comments.threadUri,
        Roots[Comments.uri],
        additionalConstraint = { Roots[Comments.subjectUri] eq Comments.subjectUri },
    )

/** The top-level comment of each comment's thread, joined by [withThreadRoots], when it's indexed on the same subject. */
internal val Roots = Comments.alias("roots")
