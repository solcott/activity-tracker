// Generated from lexicons/ by :tools-lexicon (dev/lexicon-mirror). Don't edit: change the lexicon or the overrides.
package com.example.gen

import androidx.compose.runtime.Immutable
import kotlin.Int
import kotlin.String
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * `com.example.gen.square`
 */
@Immutable
@Serializable
public data class Square(
    public val side: Int? = null,
    @SerialName("${'$'}type")
    public val type: String = TYPE,
) : Shape,
    Pick {
    public companion object {
        public const val TYPE: String = "com.example.gen.square"
    }
}
