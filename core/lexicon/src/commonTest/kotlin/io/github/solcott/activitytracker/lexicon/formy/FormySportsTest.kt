package io.github.solcott.activitytracker.lexicon.formy

import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.formy.FormySports.Values
import kotlin.test.Test
import kotlin.test.assertEquals

class FormySportsTest {
    // Every (sport, discipline) pair of for-my.space's /docs/sports, and its environment and assist examples.
    private val documented =
        listOf(
            FormyKind("run"),
            FormyKind("run", "road"),
            FormyKind("run", "trail"),
            FormyKind("run", "track"),
            FormyKind("walk"),
            FormyKind("hike"),
            FormyKind("hike", "mountaineering"),
            FormyKind("hike", "snowshoe"),
            FormyKind("ride"),
            FormyKind("ride", "road"),
            FormyKind("ride", "gravel"),
            FormyKind("ride", "cyclocross"),
            FormyKind("ride", "mtb"),
            FormyKind("ride", "track"),
            FormyKind("ride", "handcycle"),
            FormyKind("wheelchair"),
            FormyKind("swim"),
            FormyKind("swim", "pool"),
            FormyKind("swim", "open_water"),
            FormyKind("rowing"),
            FormyKind("paddle"),
            FormyKind("paddle", "kayak"),
            FormyKind("paddle", "canoe"),
            FormyKind("paddle", "paddleboard"),
            FormyKind("surf"),
            FormyKind("kitesurf"),
            FormyKind("windsurf"),
            FormyKind("sail"),
            FormyKind("climb"),
            FormyKind("climb", "boulder"),
            FormyKind("ski"),
            FormyKind("ski", "telemark"),
            FormyKind("ski_touring"),
            FormyKind("ski_touring", "splitboard"),
            FormyKind("ski_touring", "telemark"),
            FormyKind("nordic_ski"),
            FormyKind("nordic_ski", "classic"),
            FormyKind("nordic_ski", "skate"),
            FormyKind("nordic_ski", "roller"),
            FormyKind("nordic_ski", "off_track"),
            FormyKind("snowboard"),
            FormyKind("strength"),
            FormyKind("strength", "weight_training"),
            FormyKind("strength", "crossfit"),
            FormyKind("strength", "hiit"),
            FormyKind("mobility"),
            FormyKind("mobility", "yoga"),
            FormyKind("mobility", "pilates"),
            FormyKind("wellness"),
            FormyKind("other"),
            FormyKind("run", environment = "indoor"),
            FormyKind("run", "track", environment = "indoor"),
            FormyKind("ride", environment = "indoor"),
            FormyKind("ride", environment = "virtual"),
            FormyKind("run", environment = "virtual"),
            FormyKind("rowing", environment = "indoor"),
            FormyKind("swim", "pool", environment = "indoor"),
            FormyKind("climb", "boulder", environment = "indoor"),
            FormyKind("ride", motorAssist = true),
            FormyKind("ride", "mtb", motorAssist = true),
        )

    private fun read(kind: FormyKind) = FormySports.toOurs(kind.sport, kind.discipline, kind.environment, kind.motorAssist)

    @Test
    fun everyDocumentedKindHasItsOwnRow() {
        for (kind in documented) assertEquals(true, kind in FormySports.formyKinds, "$kind has no row")
    }

    @Test
    fun everyDocumentedKindReadsBackAsTheSameSport() {
        // Read as ours and written back, a kind keeps its for-my sport, though a discipline we have no match for (road runs, velodrome
        // rides, telemark) is lost.
        for (kind in documented) {
            val back = FormySports.toFormy(read(kind))
            assertEquals(kind.sport, back.sport, "$kind -> ${read(kind)} -> $back")
        }
    }

    @Test
    fun everyKindOfOursTheTableWritesReadsBackTheSame() {
        for (ours in FormySports.ourKinds) {
            val formy = FormySports.toFormy(ours)
            val back = read(formy)
            // A walk on a treadmill writes as an indoor walk, which reads back as one.
            if (ours == ActivityType(Sport.WALK, SubSport.TREADMILL)) assertEquals(ActivityType(Sport.WALK, SubSport.INDOOR), back)
            else assertEquals(ours, back, "$ours -> $formy")
        }
    }

    @Test
    fun aTrailRunIsOurTrailRun() {
        assertEquals(ActivityType(Sport.RUN, SubSport.TRAIL), FormySports.toOurs("run", "trail", null, null))
    }

    @Test
    fun outdoorIsAbsent() {
        assertEquals(ActivityType(Sport.RUN, SubSport.TRAIL), FormySports.toOurs("run", "trail", Values.OUTDOOR, false))
    }

    @Test
    fun anUnknownDisciplineShowsTheSport() {
        assertEquals(ActivityType(Sport.RIDE), FormySports.toOurs("ride", "unicycle", null, null))
        assertEquals(ActivityType(Sport.RIDE, SubSport.INDOOR), FormySports.toOurs("ride", "unicycle", "indoor", null))
    }

    @Test
    fun anUnknownSportIsAGenericActivity() {
        assertEquals(ActivityType(Sport.OTHER), FormySports.toOurs("bossaball", null, null, null))
    }

    @Test
    fun aSportOfOursForMySpaceLacksIsOther() {
        assertEquals(FormyKind(Values.OTHER), FormySports.toFormy(ActivityType(Sport.SOCCER)))
        assertEquals(FormyKind(Values.RUN), FormySports.toFormy(ActivityType(Sport.RUN, SubSport.ULTRA)))
    }
}
