package io.github.solcott.activitytracker.lexicon

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.Foundation.NSMakeRange
import platform.Foundation.NSString
import platform.Foundation.NSStringEnumerationByComposedCharacterSequences
import platform.Foundation.NSStringEnumerationSubstringNotRequired
import platform.Foundation.create
import platform.Foundation.enumerateSubstringsInRange

@OptIn(BetaInteropApi::class, ExperimentalForeignApi::class)
internal actual fun graphemeEnds(text: String): List<Int> {
    val string = NSString.create(string = text)
    val ends = mutableListOf<Int>()
    string.enumerateSubstringsInRange(
        NSMakeRange(0u, string.length),
        NSStringEnumerationByComposedCharacterSequences or NSStringEnumerationSubstringNotRequired,
    ) { _, range, _, _ ->
        range.useContents { ends += (location + length).toInt() }
    }
    return ends
}
