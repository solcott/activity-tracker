package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetMentionSuggestions
import io.github.solcott.activitytracker.lexicon.app.PathView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.client.request.HttpRequestData

/** What a fake AppView's `getMentionSuggestions` answers about texts of Alice's own, and what it was asked (feed/mentions). */
class FakeMentions {
    /** Everyone Alice may mention: Bob is her mutual, Carol and Lee follow her, Dana follows her too. */
    var people: List<GetMentionSuggestions.Person> =
        listOf(
            person("bob", Visibility.MUTUALS),
            person("carol", Visibility.MUTUALS),
            person("dana", Visibility.FOLLOWERS),
            person("lee", Visibility.FOLLOWERS),
        )

    /** Each request's parameters, in order. */
    val asked = mutableListOf<Map<String, List<String>>>()

    /** The answer to [request] as JSON. */
    fun answer(request: HttpRequestData): String {
        val params = request.url.parameters
        asked += params.entries().associate { it.key to it.value }
        val mentioned = params.getAll("mentioned")
        val q = params["q"].orEmpty().lowercase()
        val output =
            when {
                mentioned != null -> GetMentionSuggestions.Output(people.filter { it.account.did.value in mentioned }, places = emptyList())
                q.isEmpty() -> GetMentionSuggestions.Output(people = emptyList(), places = emptyList())
                else ->
                    GetMentionSuggestions.Output(
                        people.filter { it.account.handle.value.startsWith(q) },
                        places = listOf(WIGGLY).filter { it.path?.name.orEmpty().lowercase().startsWith(q) },
                    )
            }
        return AtJson.encodeToString(GetMentionSuggestions.Output.serializer(), output)
    }

    companion object {
        /** The URI of the trail Wiggly Woods. */
        const val WIGGLY_WOODS = "at://did:plc:importer/${Nsid.FEED_PATH}/wiggly"

        private val WIGGLY =
            GetMentionSuggestions.Place(
                path =
                    PathView(
                        AtUri(WIGGLY_WOODS),
                        cid = Cid("bafywiggly"),
                        kind = "trail",
                        name = "Wiggly Woods",
                        lines = emptyList(),
                        lengthMeters = 1_000,
                        source = "osm",
                        license = "ODbL-1.0",
                        sports = listOf("ride"),
                        groupCount = 1,
                        oneWays = emptyList(),
                    ),
            )

        /** The account "[name].test" with no display name, in Alice's audience [within] and every wider one. */
        fun person(name: String, within: String): GetMentionSuggestions.Person =
            GetMentionSuggestions.Person(ProfileViewBasic(Did("did:plc:$name"), handle = Handle("$name.test")), within = within)
    }
}
