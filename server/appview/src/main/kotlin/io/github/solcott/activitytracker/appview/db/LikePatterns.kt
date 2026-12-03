package io.github.solcott.activitytracker.appview.db

import org.jetbrains.exposed.v1.core.LikePattern

// LIKE patterns over text taken literally. A DID, a record key or a search query may hold LIKE's wildcards (a did:web's percent-encoded
// port, an underscore), so every pattern escapes them, and names its escape character in the SQL rather than leaning on the database's
// default.

/** The escape character every pattern here names: H2 and PostgreSQL both accept it. */
internal const val LIKE_ESCAPE = '\\'

/** [text] matched literally, its wildcards escaped: the start of a pattern [plus]es extend. */
private fun likeLiteral(text: String): LikePattern = LikePattern.ofLiteral(text, LIKE_ESCAPE)

/** [pattern] as written, wildcards and all, with [LIKE_ESCAPE] named: to join with [likeLiteral]s. */
internal fun likeWildcards(pattern: String): LikePattern = LikePattern(pattern, LIKE_ESCAPE)

/** Values starting with [prefix], taken literally: a URI prefix such as an account's records (`at://<did>/`) or a collection's. */
internal fun likeStartsWith(prefix: String): LikePattern = likeLiteral(prefix) + "%"

/** Values ending with [suffix], taken literally: a record key at the end of a URI. */
internal fun likeEndsWith(suffix: String): LikePattern = likeWildcards("%") + likeLiteral(suffix)

/** Values containing [text], taken literally: a search query matched anywhere in a name. */
internal fun likeContains(text: String): LikePattern = likeWildcards("%") + likeLiteral(text) + "%"
