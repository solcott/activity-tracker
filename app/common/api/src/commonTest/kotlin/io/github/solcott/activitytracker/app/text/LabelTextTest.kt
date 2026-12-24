package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.segment.ReportNote
import io.github.solcott.activitytracker.data.profile.DetailGroup
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Gender
import io.github.solcott.activitytracker.lexicon.app.ProfileView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.test.Test
import kotlin.test.assertEquals

/** Labels looked up by a token, and what each shows for a token the app has no string for (dev/shared-display-text). */
class LabelTextTest {
    /** Strings for the tokens the app names here; anything else has none. */
    private val source =
        object : TextSource {
            private val strings =
                mapOf(
                    "sport_run" to "Run",
                    "sport_ride" to "Ride",
                    "sub_sport_ride_mountain" to "Mountain Bike Ride",
                    "dive_alert_ndlReached" to "No-deco limit reached",
                    "sensor_power" to "Power meter",
                    "sensor_other" to "Sensor",
                    "handle_format" to "@{1}",
                    "unknown_account" to "Unknown account",
                    "gender_female" to "Female",
                    "detail_body" to "Body",
                    "zones_visibility_heading" to "Zones",
                )

            override fun string(name: String, args: List<String>): String? =
                strings[name]?.let { args.foldIndexed(it) { index, text, arg -> text.replace("{${index + 1}}", arg) } }

            override fun plural(name: String, quantity: Int, args: List<String>): String? = null

            override fun zone(zoneId: String, epochSeconds: Long, long: Boolean): String = zoneId

            override fun time(epochSeconds: Long, utcOffsetMinutes: Int?): String =
                "time $epochSeconds" + utcOffsetMinutes?.let { " $it" }.orEmpty()
        }

    private fun AppText.read() = resolve(source)

    @Test
    fun aSport() {
        assertEquals("Run", LabelText.sport(Sport.RUN).read())
        assertEquals("Quidditch", LabelText.sport("quidditch").read())
    }

    @Test
    fun anActivityType() {
        assertEquals("Mountain Bike Ride", LabelText.activityType(ActivityType(Sport.RIDE, SubSport.MOUNTAIN)).read())
        assertEquals("Ride", LabelText.activityType(ActivityType(Sport.RIDE, "unicycle")).read())
        assertEquals("Ride", LabelText.activityType(ActivityType(Sport.RIDE)).read())
        assertEquals("Quidditch", LabelText.activityType(ActivityType("quidditch", "seeker")).read())
    }

    @Test
    fun aDiveAlert() {
        assertEquals("No-deco limit reached", LabelText.diveAlert("ndlReached").read())
        assertEquals("somethingNew", LabelText.diveAlert("somethingNew").read())
    }

    @Test
    fun aSensor() {
        assertEquals("Power meter", LabelText.sensorType("power").read())
        assertEquals("Sensor", LabelText.sensorType("tricorder").read())
    }

    @Test fun aHandle() = assertEquals("@alice.test", LabelText.handle("alice.test").read())

    @Test
    fun aShownNameFallsBackToTheHandleWithItsAt() {
        val carol = ProfileViewBasic(did = Did("did:plc:carol"), handle = Handle("carol.test"))
        assertEquals("@carol.test", LabelText.shownName(carol).read())
        assertEquals("Carol", LabelText.shownName(carol.copy(displayName = "Carol")).read())
        val bob = ProfileView(did = Did("did:plc:bob"), handle = Handle("bob.test"))
        assertEquals("@bob.test", LabelText.shownName(bob).read())
        assertEquals("Bob", LabelText.shownName(bob.copy(displayName = "Bob")).read())
    }

    @Test
    fun anAccountWithNoNameAndNoWorkingHandleIsUnknown() {
        val nobody = ProfileViewBasic(did = Did("did:plc:nobody"), handle = Handle.INVALID)
        assertEquals("Unknown account", LabelText.name(nobody).read())
        assertEquals("Unknown account", LabelText.shownName(nobody).read())
        assertEquals("Unknown account", LabelText.name(nobody.copy(displayName = " ")).read())
        assertEquals("Unknown account", LabelText.shownName(nobody.copy(displayName = " ")).read())
        assertEquals("Unknown account", LabelText.handle(Handle.INVALID.value).read())
        assertEquals("Unknown account", LabelText.name(ProfileView(did = Did("did:plc:nobody"), handle = Handle.INVALID)).read())
    }

    @Test
    fun aNameStandsWithoutABrokenHandlesLine() {
        val carol = ProfileViewBasic(did = Did("did:plc:carol"), handle = Handle.INVALID, displayName = "Carol")
        assertEquals("Carol", LabelText.name(carol).read())
        assertEquals("Carol", LabelText.shownName(carol).read())
        assertEquals(null, LabelText.handleLine(carol.handle.value))
        assertEquals("@carol.test", LabelText.handleLine("carol.test")?.read())
        assertEquals("carol.test", LabelText.name("carol.test").read())
    }

    @Test
    fun aDisclosureState() {
        assertEquals(AppText.named("detail_section_expanded"), LabelText.expanded(true))
        assertEquals(AppText.named("detail_section_collapsed"), LabelText.expanded(false))
    }

    @Test
    fun saveReadsSavingWhileItRuns() {
        assertEquals(AppText.named("action_save"), LabelText.save(saving = false))
        assertEquals(AppText.named("action_saving"), LabelText.save(saving = true))
    }

    @Test
    fun aGender() {
        assertEquals("Female", LabelText.gender(Gender.FEMALE).read())
        assertEquals("agender", LabelText.gender("agender").read())
    }

    @Test
    fun aVisibility() {
        assertEquals(AppText.named("visibility_public"), LabelText.visibility(Visibility.PUBLIC))
        assertEquals(AppText.named("visibility_followers"), LabelText.visibility(Visibility.FOLLOWERS))
        assertEquals(AppText.named("visibility_mutuals"), LabelText.visibility(Visibility.MUTUALS))
        assertEquals(AppText.named("visibility_self"), LabelText.visibility(Visibility.SELF))
        assertEquals(AppText.named("visibility_self"), LabelText.visibility("friendsOfFriends"), "an unknown value is never shown wider")
    }

    @Test
    fun aDetailGroup() {
        assertEquals("Body", LabelText.detailGroup(DetailGroup.Body).read())
        assertEquals("Zones", LabelText.visibilityScope(DetailGroup.Training).read())
    }

    @Test
    fun aReportsNoteNamesAnAccountThatCantBeNamedAsUnknown() {
        val age = AppText.written("2d")
        assertEquals(AppText.dotted(LabelText.unknownAccount, age), ReportNote(Handle.INVALID.value, age, MentionText("Muddy")).byline)
        assertEquals(AppText.dotted(AppText.written("Alice"), age), ReportNote("Alice", age, MentionText("Muddy")).byline)
    }
}
