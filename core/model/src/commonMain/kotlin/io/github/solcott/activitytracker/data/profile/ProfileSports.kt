package io.github.solcott.activitytracker.data.profile

/** The rules for a profile's sports list: the lexicon's limits. */
object ProfileSports {
    /** The lexicon's `maxLength` of `sports`. */
    const val MAX = 16

    /** The lexicon's `maxLength` of each token, in UTF-8 bytes as lexicon string lengths are counted. */
    const val MAX_LENGTH = 64

    /** [sports] as saved: distinct, non-blank tokens of at most [MAX_LENGTH] bytes, at most [MAX] of them, as the AppView keeps them. */
    fun clean(sports: List<String>): List<String> =
        sports.map(String::trim).filter { it.isNotEmpty() && it.encodeToByteArray().size <= MAX_LENGTH }.distinct().take(MAX)
}
