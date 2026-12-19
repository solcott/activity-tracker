package io.github.solcott.activitytracker.tools.lexicon.fixture.vendored

import io.github.solcott.activitytracker.tools.lexicon.fixture.XrpcQuery
import kotlinx.serialization.Serializable

/** A hand-written `com.atproto` method, for the rule that its lexicon must be vendored. Scanned only by the test that wants it. */
object DescribeThing {
    @Serializable data class Params(val name: String)

    @Serializable data class Output(val ok: Boolean)

    val method = XrpcQuery("com.atproto.example.describeThing", Params.serializer(), Output.serializer())
}
