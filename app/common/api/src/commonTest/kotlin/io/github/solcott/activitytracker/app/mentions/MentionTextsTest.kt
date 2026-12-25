package io.github.solcott.activitytracker.app.mentions

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** feed/mentions: why each suggestion is listed, and who won't see a text. */
class MentionTextsTest {
    private val carol = ProfileViewBasic(Did("did:plc:carol"), handle = Handle("carol.test"), displayName = "Carol")

    private fun person(name: String, within: String?) = MentionedPerson(AppText.written(name), within)

    private fun unseen(vararg people: MentionedPerson, audience: String, isOwn: Boolean = false) =
        MentionTexts.unseen(people.toList(), carol.takeUnless { isOwn }, audience)

    private fun sentences(first: AppText, second: AppText) = AppText.sentences(listOf(first, second))

    @Test
    fun aReasonIsInTheSportsWords() {
        assertEquals(AppText.named("mention_author_ride"), MentionTexts.author(Sport.RIDE))
        assertEquals(AppText.named("mention_author_post"), MentionTexts.author(null))
        assertEquals(AppText.named("mention_on_paddle"), MentionTexts.onActivity(Sport.KAYAK))
        assertEquals(AppText.named("mention_on_activity"), MentionTexts.onActivity("somethingNew"))
        assertEquals(
            AppText.named("mention_from_ride", AppText.named("unit_distance_mi", AppText.written("1.2"))),
            MentionTexts.away(1_931, Sport.RIDE, UnitSystem.Imperial),
        )
    }

    @Test
    fun aRefusalNamesThePolicyAndThePerson() {
        val name = AppText.written("Carol")
        assertEquals(AppText.named("mention_refused_followers", name), MentionTexts.refusal(carol, MentionPolicy.FOLLOWERS))
        assertEquals(AppText.named("mention_refused_mutuals", name), MentionTexts.refusal(carol, MentionPolicy.MUTUALS))
        assertEquals(AppText.named("mention_refused_mutuals", name), MentionTexts.refusal(carol, "somethingNew"))
    }

    @Test
    fun aRoleOfANewerAppViewIsNotNamed() {
        assertEquals(AppText.named("club_role_owner"), MentionTexts.clubRole("owner"))
        assertEquals(AppText.named("club_member"), MentionTexts.clubRole("member"))
        assertNull(MentionTexts.clubRole("treasurer"))
    }

    @Test
    fun someoneOutsideTheAudienceIsNamedWithWhoCanSeeIt() {
        val dana = person("Dana", Visibility.PUBLIC)
        val only = AppText.named("mention_unseen_one", AppText.written("Dana"))
        assertEquals(
            sentences(only, AppText.named("mention_seen_followers", AppText.written("Carol"))),
            unseen(dana, person("Bob", Visibility.FOLLOWERS), audience = Visibility.FOLLOWERS),
        )
        assertEquals(
            sentences(only, AppText.named("mention_seen_own_mutuals")),
            unseen(dana, person("Bob", Visibility.MUTUALS), audience = Visibility.MUTUALS, isOwn = true),
        )
        assertEquals(
            sentences(only, AppText.named("mention_seen", AppText.written("Carol"))),
            unseen(dana, person("Carol", Visibility.SELF), audience = Visibility.SELF),
        )
    }

    @Test
    fun moreThanOneAreCounted() {
        assertEquals(
            sentences(AppText.count("mention_unseen_people", 2), AppText.named("mention_seen_mutuals", AppText.written("Carol"))),
            unseen(person("Dana", Visibility.PUBLIC), person("Lee", Visibility.FOLLOWERS), audience = Visibility.MUTUALS),
        )
    }

    @Test
    fun nothingIsSaidForAPublicTextNorOfABlock() {
        assertNull(unseen(person("Dana", Visibility.PUBLIC), audience = Visibility.PUBLIC))
        assertNull(unseen(person("Dana", within = null), audience = Visibility.MUTUALS))
        assertNull(unseen(audience = Visibility.MUTUALS))
    }
}
