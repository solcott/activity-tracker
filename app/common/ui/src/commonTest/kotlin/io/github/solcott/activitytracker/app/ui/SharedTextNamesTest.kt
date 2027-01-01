package io.github.solcott.activitytracker.app.ui

import io.github.solcott.activitytracker.app.ChangeTexts
import io.github.solcott.activitytracker.app.FailureReason
import io.github.solcott.activitytracker.app.ShareTexts
import io.github.solcott.activitytracker.app.SignedOutTexts
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.activitylist.CardPreviewCharts
import io.github.solcott.activitytracker.app.activitylist.CardPreviews
import io.github.solcott.activitytracker.app.activitylist.EffortPictures
import io.github.solcott.activitytracker.app.amenity.AmenityCard
import io.github.solcott.activitytracker.app.amenity.AmenityGlyph
import io.github.solcott.activitytracker.app.amenity.AmenityPlace
import io.github.solcott.activitytracker.app.amenity.AmenityTexts
import io.github.solcott.activitytracker.app.boards.RankBoardTexts
import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.browse.NameScope
import io.github.solcott.activitytracker.app.chart.ChartTexts
import io.github.solcott.activitytracker.app.club.ClubEventTexts
import io.github.solcott.activitytracker.app.club.ClubTexts
import io.github.solcott.activitytracker.app.club.RaceChoiceTexts
import io.github.solcott.activitytracker.app.detail.AvgMaxMetric
import io.github.solcott.activitytracker.app.detail.CardLines
import io.github.solcott.activitytracker.app.detail.ChartBreak
import io.github.solcott.activitytracker.app.detail.ChartBreakKind
import io.github.solcott.activitytracker.app.detail.DetailSection
import io.github.solcott.activitytracker.app.detail.Figure
import io.github.solcott.activitytracker.app.detail.FigureKey
import io.github.solcott.activitytracker.app.detail.FigureTexts
import io.github.solcott.activitytracker.app.detail.FigureUnit
import io.github.solcott.activitytracker.app.detail.FigureValue
import io.github.solcott.activitytracker.app.detail.GasMix
import io.github.solcott.activitytracker.app.detail.LapRow
import io.github.solcott.activitytracker.app.detail.LapTableTexts
import io.github.solcott.activitytracker.app.detail.LineSeries
import io.github.solcott.activitytracker.app.detail.PaceKind
import io.github.solcott.activitytracker.app.detail.StatsGroupKind
import io.github.solcott.activitytracker.app.detail.StreamKind
import io.github.solcott.activitytracker.app.detail.StreamUnits
import io.github.solcott.activitytracker.app.detail.ZoneRows
import io.github.solcott.activitytracker.app.detail.ZoneTime
import io.github.solcott.activitytracker.app.edit.ActivityDetailsFields
import io.github.solcott.activitytracker.app.edit.ActivityFormTexts
import io.github.solcott.activitytracker.app.edit.ActivityTextLimits
import io.github.solcott.activitytracker.app.edit.DetailsFormTexts
import io.github.solcott.activitytracker.app.edit.PhotoDescriptionTexts
import io.github.solcott.activitytracker.app.edit.PhotoDescriptions
import io.github.solcott.activitytracker.app.gear.GearTexts
import io.github.solcott.activitytracker.app.icon.SportIconNames
import io.github.solcott.activitytracker.app.identity.NameReservedKind
import io.github.solcott.activitytracker.app.interactions.CommentsPreview
import io.github.solcott.activitytracker.app.interactions.CommentsTexts
import io.github.solcott.activitytracker.app.media.PhotoLabels
import io.github.solcott.activitytracker.app.mentions.MentionRow
import io.github.solcott.activitytracker.app.mentions.MentionTexts
import io.github.solcott.activitytracker.app.mentions.MentionedPerson
import io.github.solcott.activitytracker.app.moderation.ModerationTexts
import io.github.solcott.activitytracker.app.record.GearCollectionOption
import io.github.solcott.activitytracker.app.record.GearField
import io.github.solcott.activitytracker.app.record.GearFieldTexts
import io.github.solcott.activitytracker.app.record.GearOption
import io.github.solcott.activitytracker.app.segment.CragGlyph
import io.github.solcott.activitytracker.app.segment.CragTexts
import io.github.solcott.activitytracker.app.segment.CreatePlaceTexts
import io.github.solcott.activitytracker.app.segment.EffortTexts
import io.github.solcott.activitytracker.app.segment.LapTimeFormat
import io.github.solcott.activitytracker.app.segment.RiverTexts
import io.github.solcott.activitytracker.app.segment.SegmentTexts
import io.github.solcott.activitytracker.app.segment.SpotGlyph
import io.github.solcott.activitytracker.app.segment.TrackTexts
import io.github.solcott.activitytracker.app.segment.TrailRating
import io.github.solcott.activitytracker.app.shell.ShellAddChoices
import io.github.solcott.activitytracker.app.sport.SportTypeGroups
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.CardStatsText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.DayText
import io.github.solcott.activitytracker.app.text.DiveText
import io.github.solcott.activitytracker.app.text.DomainText
import io.github.solcott.activitytracker.app.text.DurationText
import io.github.solcott.activitytracker.app.text.ErrorTexts
import io.github.solcott.activitytracker.app.text.GoalMetText
import io.github.solcott.activitytracker.app.text.HighlightTexts
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.OrganizationTexts
import io.github.solcott.activitytracker.app.text.StartText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.app.text.TypedFigureTexts
import io.github.solcott.activitytracker.app.text.VerificationTexts
import io.github.solcott.activitytracker.app.text.VouchTexts
import io.github.solcott.activitytracker.app.text.ZoneNameText
import io.github.solcott.activitytracker.app.visibility.CategoryVisibility
import io.github.solcott.activitytracker.app.visibility.DetailsSummary
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.app.week.SkyWeekTexts
import io.github.solcott.activitytracker.app.week.YourWeekTexts
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allDrawableResources
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.activity.WeekDay
import io.github.solcott.activitytracker.data.activity.WeekSummary
import io.github.solcott.activitytracker.data.amenities.Amenity
import io.github.solcott.activitytracker.data.moderation.BlurReason
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.data.moderation.WarnReason
import io.github.solcott.activitytracker.data.profile.DetailGroup
import io.github.solcott.activitytracker.data.rivers.FlowTrend
import io.github.solcott.activitytracker.data.rivers.RiverVerdict
import io.github.solcott.activitytracker.data.sport.SportUsage
import io.github.solcott.activitytracker.data.training.ZoneName
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveGas
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveRecorded
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTankRecorded
import io.github.solcott.activitytracker.lexicon.app.ActivityRace
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.AmenityDetails
import io.github.solcott.activitytracker.lexicon.app.AmenityHut
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.AmenityWater
import io.github.solcott.activitytracker.lexicon.app.BEST_EFFORT_DISTANCES
import io.github.solcott.activitytracker.lexicon.app.CardPreview
import io.github.solcott.activitytracker.lexicon.app.CardSet
import io.github.solcott.activitytracker.lexicon.app.ClimbResult
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.CombinedActivity
import io.github.solcott.activitytracker.lexicon.app.DecoModel
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.GearMainTotal
import io.github.solcott.activitytracker.lexicon.app.GearTotals
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.Gender
import io.github.solcott.activitytracker.lexicon.app.GoalMet
import io.github.solcott.activitytracker.lexicon.app.Highlight
import io.github.solcott.activitytracker.lexicon.app.HighlightKind
import io.github.solcott.activitytracker.lexicon.app.LeaderboardScope
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.github.solcott.activitytracker.lexicon.app.NotRanked
import io.github.solcott.activitytracker.lexicon.app.OrganizationClass
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OutsideVerification
import io.github.solcott.activitytracker.lexicon.app.OwnVouch
import io.github.solcott.activitytracker.lexicon.app.PausedVerification
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.RecordedStart
import io.github.solcott.activitytracker.lexicon.app.RiverTrend
import io.github.solcott.activitytracker.lexicon.app.RiverView
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteClimbing
import io.github.solcott.activitytracker.lexicon.app.SkiRun
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TickSummary
import io.github.solcott.activitytracker.lexicon.app.TrackType
import io.github.solcott.activitytracker.lexicon.app.TrackView
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.lexicon.app.TypedDiveFigure
import io.github.solcott.activitytracker.lexicon.app.TypedFigure
import io.github.solcott.activitytracker.lexicon.app.TypedTankFigure
import io.github.solcott.activitytracker.lexicon.app.VerificationSource
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.VouchRefusal
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import io.github.solcott.activitytracker.lexicon.app.VouchScope
import io.github.solcott.activitytracker.lexicon.app.VouchStatus
import io.github.solcott.activitytracker.lexicon.app.VouchVia
import io.github.solcott.activitytracker.lexicon.app.VouchedCount
import io.github.solcott.activitytracker.lexicon.app.WaterType
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus

/**
 * Every string and image name shared code can choose exists (dev/shared-display-text). The choices are names, not typed resources, so the
 * compiler no longer says when one is missing; this does, for every kind of error and reason, every unit formatter in both unit systems,
 * every closed label and every sport's image. Labels from open sets are left out: a missing one is their fallback's case.
 */
@Suppress("LargeClass") // One test per closed set of shared names.
class SharedTextNamesTest {
    @Test
    fun everyKindOfErrorHasItsString() {
        val missing = UiError.Kind.entries.map(ErrorTexts::kindName).filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    @Test
    fun everyReasonHasItsString() {
        val reasons = FailureReason.entries.map(ErrorTexts::reasonName) + "error_with_reason"
        val missing = reasons.filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    @Test
    fun everyFormatterNamesAString() {
        val texts =
            UnitSystem.entries.flatMap { units ->
                listOf(
                    StatText.missing,
                    StatText.distance(1_000.0, units),
                    StatText.pace(1_000.0, 300, units),
                    StatText.speed(5_000, units),
                    StatText.swimPace(1_000.0, 1_200, units),
                    StatText.elevation(100.0, units),
                    StatText.depth(18.0, units),
                    StatText.temperature(200, units),
                    StatText.weight(70_000, units),
                ) +
                    listOf(Sport.RUN, Sport.RIDE, Sport.SWIM).flatMap { sport ->
                        StatText.rate(sport, 1_000.0, 300, units).let { listOfNotNull(it?.label, it?.value) }
                    }
            }
        assertAllExist(texts)
    }

    @Test
    fun everyClosedLabelNamesAString() {
        val texts =
            DetailGroup.entries.flatMap { listOf(LabelText.detailGroup(it), LabelText.visibilityScope(it)) } +
                listOf(Gender.FEMALE, Gender.MALE, Gender.NON_BINARY).map(LabelText::gender) +
                Visibility.all.map(LabelText::visibility) +
                LabelText.handle("alice.test") +
                listOf(false, true).flatMap { listOf(LabelText.expanded(it), LabelText.save(it)) } +
                // feed/photo-descriptions: each fallback label, the chip, the sheet and the reminder.
                listOf(1, 3).flatMap { count -> listOf(null, "Morning ride").map { PhotoLabels.of(null, 0, count, it) } } +
                listOf(false, true).flatMap { listOf(PhotoDescriptionTexts.chip(it), PhotoDescriptionTexts.chipLabel(it, 1)) } +
                listOf(1, 2).map { undescribed ->
                    PhotoDescriptionTexts.reminder(PhotoDescriptions(described = List(undescribed) { false }.toImmutableList()))
                } +
                PhotoDescriptionTexts.count(PhotoDescriptions()) +
                listOf(
                    PhotoDescriptionTexts.sheetTitle,
                    PhotoDescriptionTexts.fieldLabel,
                    PhotoDescriptionTexts.fieldHint,
                    PhotoDescriptionTexts.describe,
                    PhotoDescriptionTexts.dontRemind,
                    PhotoDescriptionTexts.setting,
                    PhotoDescriptionTexts.settingNote,
                ) +
                VisibilityTexts.activityNote(VisibilityFields(canChoose = true)) +
                DetailCategory.all.map(LabelText::detailCategory) +
                DetailCategory.all.mapNotNull(VisibilityTexts::categoryHelp) +
                VisibilityTexts.categoryName(VisibilityFields(runningForm = false), DetailCategory.CADENCE) +
                listOf(
                        persistentListOf(CategoryVisibility(DetailCategory.MAP, Visibility.PUBLIC)),
                        persistentListOf(
                            CategoryVisibility(DetailCategory.MAP, Visibility.PUBLIC),
                            CategoryVisibility(DetailCategory.POWER, Visibility.SELF),
                        ),
                    )
                    .flatMap { DetailsSummary.of(VisibilityFields(categories = it)) }
                    .flatMap { listOf(it.tier, it.text) } +
                listOfNotNull(VisibilityTexts.followersNote(Visibility.FOLLOWERS, approvesFollowers = false)) +
                listOf(false, true).map { VisibilityTexts.lockedNote(VisibilityFields(canChoose = false, spacesUnsupported = it)) } +
                NameScope.entries.map(MapBrowseTexts::scope) +
                listOf(MapBrowseTexts.searchEverywhere, MapBrowseTexts.locating) +
                listOf(ShareTexts.share, ShareTexts.copyLink, ShareTexts.copied) +
                listOf(
                    SignedOutTexts.author("Alice"),
                    SignedOutTexts.authorLine,
                    SignedOutTexts.profileLine("Alice"),
                    SignedOutTexts.place("Ann's"),
                    SignedOutTexts.placeLine,
                    SignedOutTexts.signIn,
                    SignedOutTexts.createAccount,
                ) +
                listOf(CreatePlaceTexts.nameTitle, CreatePlaceTexts.unnamed, CreatePlaceTexts.visibilityTitle, CreatePlaceTexts.limitLine) +
                listOf(false, true).map(CreatePlaceTexts::publish) +
                listOf(false, true).flatMap { touch -> listOf(false, true).map { MapBrowseTexts.rowAction(it, touch) } } +
                listOf(DomainText.badge("drapertrails.org", null), DomainText.description("drapertrails.org", null)) +
                OrganizationClass.all.flatMap { listOf(DomainText.badge("slco.gov", it), DomainText.description("slco.gov", it)) } +
                verificationTexts() +
                vouchTexts() +
                // The string an unknown sensor falls back to.
                (LabelText.sensorType("unknown") as AppText.Named).fallback!!
        assertAllExist(texts)
    }

    /** [VouchTexts]' fixed texts and those taking only a name. */
    private fun vouchFixedTexts(): List<AppText> =
        listOf(
            VouchTexts.membersEmpty,
            VouchTexts.title,
            VouchTexts.settingsRowHelp,
            VouchTexts.searchLabel,
            VouchTexts.searchEmpty,
            VouchTexts.listTitle,
            VouchTexts.listEmpty(offersSearch = true),
            VouchTexts.listEmpty(offersSearch = false),
            VouchTexts.notShown,
            VouchTexts.verifyAgain,
            VouchTexts.more("Utah League"),
            VouchTexts.revoke,
            VouchTexts.revokeTitle,
            VouchTexts.revokeBody("Park City Composite"),
            VouchTexts.confirmTitle("Park City Composite"),
            VouchTexts.confirmNote,
            VouchTexts.confirmName,
            VouchTexts.confirmHandle,
            VouchTexts.confirmKind,
            VouchTexts.confirmRelation,
            VouchTexts.confirm,
            VouchTexts.cancel,
        )

    /** Every text of [VouchTexts] and the vouch texts of [VerificationTexts], for each relation, kind, reason and status. */
    private fun vouchTexts(): List<AppText> {
        val vouch =
            OutsideVerification(
                Did("did:plc:nica"),
                name = "NICA",
                createdAt = Instant.fromEpochSeconds(0),
                source = VerificationSource.VOUCH,
                relation = VouchRelation.TEAM,
                via = VouchVia(Did("did:plc:league"), handle = Handle("utahmtb.org"), displayName = "Utah League"),
            )
        val own = { status: String ->
            OwnVouch(
                subject = Did("did:plc:pcc"),
                handle = Handle("pcmtb.org"),
                kind = OrganizationKind.TEAM,
                isClub = true,
                relation = VouchRelation.TEAM,
                createdAt = Instant.fromEpochSeconds(0),
                vouchedHandle = Handle("pcmtb.org"),
                vouchedName = "Park City Composite",
                vouchedKind = OrganizationKind.LEAGUE,
                status = status,
            )
        }
        val scope = VouchScope(Did("did:plc:nica"), rootName = "NICA", kinds = OrganizationKind.all)
        return listOfNotNull(
            VerificationTexts.chip(vouch),
            VerificationTexts.row(vouch, "Park City Composite", TimeZone.UTC),
            VerificationTexts.rootLine(vouch),
            VerificationTexts.openWriter(vouch),
            *vouchFixedTexts().toTypedArray(),
        ) +
            listOf(false, true).flatMap { own ->
                listOf(scope, scope.copy(regionName = "Utah")).map { VouchTexts.scope(it, own) }
            } +
            VouchTexts.relations.flatMap { relation ->
                listOf(
                    VouchTexts.tab(VouchedCount(count = 2, relation = relation)),
                    VerificationTexts.relation(relation),
                    VouchTexts.groupHeading(relation),
                )
            } +
            OrganizationKind.all.flatMap { listOf(VouchTexts.kindPlural(it), VouchTexts.mayVerify(it), OrganizationTexts.kind(it)) } +
            (VouchRefusal.all + "unknown").map(VouchTexts::reason) +
            (VouchStatus.all + "unknown").mapNotNull { VouchTexts.flag(own(it)) } +
            VouchTexts.rowLine(own(VouchStatus.COUNTED))
    }

    /** Every text of [VerificationTexts], for each kind and owner it varies by. */
    private fun verificationTexts(): List<AppText> {
        val verified = OutsideVerification(Did("did:plc:bsky"), name = "Bluesky", createdAt = Instant.fromEpochSeconds(0))
        val paused =
            PausedVerification(
                Did("did:plc:bsky"),
                name = "Bluesky",
                createdAt = Instant.fromEpochSeconds(0),
                verifiedHandle = Handle("maya.test"),
                verifiedName = "Maya",
            )
        return listOf(
            VerificationTexts.chip(verified),
            VerificationTexts.sheetTitle,
            VerificationTexts.row(verified, "Maya", TimeZone.UTC),
            VerificationTexts.sheetNote,
            VerificationTexts.pausedChip(paused),
            VerificationTexts.pausedBody(paused),
            VerificationTexts.pausedBody(paused.copy(source = VerificationSource.VOUCH, verifiedKind = OrganizationKind.TEAM)),
            VerificationTexts.nameReservedChip,
            VerificationTexts.fieldWarning("Specialized", club = true),
            VerificationTexts.fieldWarning("Specialized", club = false, handle = "spesh.test"),
            VerificationTexts.noticeTitle,
            VerificationTexts.noticeBody("Specialized", "spesh.test"),
            VerificationTexts.editProfile,
        ) + NameReservedKind.entries.flatMap { kind -> listOf(false, true).map { VerificationTexts.nameReservedBody(kind, it) } }
    }

    /** A value of every kind whose text names a string. */
    private val figureValues =
        listOf(
            FigureValue.Pace(3_000, swim = false),
            FigureValue.Pace(1_000, swim = true),
            FigureValue.Quantity(200, FigureUnit.Watts),
            FigureValue.Quantity(140, FigureUnit.Bpm),
            FigureValue.Quantity(90, FigureUnit.Rpm),
            FigureValue.Quantity(600, FigureUnit.Kilocalories),
            FigureValue.Quantity(900, FigureUnit.Kilojoules),
            FigureValue.Quantity(50, FigureUnit.Milliseconds),
            FigureValue.LeftRight(StreamKind.TorqueEffectiveness, 70.0, null),
            FigureValue.BatteryUsed(90.0, 40.0),
            FigureValue.Gear(3),
            FigureValue.Shifts(2, 30),
            FigureValue.PoolLength(25, yards = true),
            FigureValue.PoolLength(50, yards = false),
            FigureValue.GearItem("Bike", GearType.all.first(), null),
            FigureValue.Token(WaterType.SALT),
            FigureValue.Gases(persistentListOf(GasMix(21, 0), GasMix(32, 0), GasMix(18, 45), GasMix(100, 0)), closedCircuit = true),
            FigureValue.PercentRange(5, 12),
            FigureValue.Stamina(100, 70, 48),
            FigureValue.Stamina(100, null, null),
            FigureValue.Fluid(700),
            FigureValue.PressureRange(200.0, 50.0),
            FigureValue.Bar(1.4),
            FigureValue.GasRate(18.0),
            FigureValue.PressureRate(1.2),
            FigureValue.VerticalRate(150),
            FigureValue.Minutes(90),
            FigureValue.Minutes(3_000),
            FigureValue.DecoModel(DecoModel.ZHL16C, 30, 85),
            FigureValue.DecoModel(null, 30, 85),
            FigureValue.PpO2Limits(1400, 1600, 1600),
            FigureValue.Setpoints(700, 1300),
        )

    @Test
    fun everyFigureStreamAndCardNamesAString() {
        val now = Instant.parse("2026-06-01T18:00:00Z")
        val texts =
            UnitSystem.entries.flatMap { units ->
                figureValues.map { FigureTexts.value(it, units, now, TimeZone.UTC) } +
                    StreamKind.entries.map { StreamUnits.valueText(it, 1.0, units) } +
                    PaceKind.entries.map { StreamUnits.paceText(it, 300.0, units) }
            } +
                FigureKey.entries
                    .filterNot { it in setOf(FigureKey.StreamAverage, FigureKey.LeftRight) }
                    .map { FigureTexts.label(Figure(it, FigureValue.Missing)) } +
                FigureKey.entries.mapNotNull { FigureTexts.meaning(Figure(it, FigureValue.Missing)) } +
                StreamKind.entries.map(StreamUnits::title) +
                StatsGroupKind.entries.map(FigureTexts::group) +
                AvgMaxMetric.entries.map(FigureTexts::avgMax) +
                DetailSection.entries.map(FigureTexts::section) +
                listOf(FigureTexts.avgMaxHeading, FigureTexts.avgColumn, FigureTexts.minColumn, FigureTexts.maxColumn) +
                listOf(FigureTexts.allStats, FigureTexts.trainingLoad, AppText.named("chart_pace")) +
                listOf(DecoModel.VPM_B, DecoModel.VPM_B_GFS, DecoModel.DCIEM).map(DiveText::decoModel) +
                listOf(WaterType.FRESH, WaterType.EN13319, WaterType.CUSTOM).mapNotNull(DiveText::water) +
                listOf(DetailSection.HeartRate, DetailSection.Power).flatMap { section ->
                    ZoneRows.of(
                            listOf(
                                ZoneTime("1", ZoneName.entries.first(), 100, 120, 60),
                                ZoneTime("2", ZoneName.entries.first(), 120, null, 60),
                            ),
                            section,
                        )
                        .flatMap { listOf(it.label, it.range, it.title, it.percent, it.spoken) } + ZoneRows.heading(section)
                } +
                listOf(ZoneRows.missing, ZoneRows.setThresholds, ZoneRows.percent(0.001)) +
                UnitSystem.entries.flatMap { units ->
                    listOf(false, true).flatMap { ski ->
                        val laps =
                            listOf(
                                LapRow(1, 60, null, 1.0, 10.0, 140, 200, 80, 10.0, intensity = "warmup", descent = 5.0),
                                LapRow(2, 60, null, 1.0, 10.0, 140, null, 80, 10.0, intensity = "rest"),
                            )
                        LapTableTexts.of(laps, ski, units).let { table ->
                            table.headers + table.stackedHeaders + table.rows.flatMap { it.cells + it.spoken }
                        }
                    }
                }
        assertAllExist(texts)
    }

    @Test
    fun everyChartBreakNamesAString() {
        val gaps = persistentListOf(ChartBreak(0, 300, ChartBreakKind.Paused), ChartBreak(400, 700, ChartBreakKind.NoSignal))
        // The channels with a "No …" of their own; any other reads chart_no_data.
        val kinds =
            listOf(
                StreamKind.HeartRate,
                StreamKind.Power,
                StreamKind.Cadence,
                StreamKind.StepCadence,
                StreamKind.StrokeCadence,
                StreamKind.Speed,
            )
        val marks = kinds.flatMap { CardLines.breakMarks(LineSeries(it, persistentListOf(), null, null, breaks = gaps)) }
        val texts =
            marks.flatMap { listOf(it.label, it.readout, ChartTexts.breakSpoken(it.label, 0, 300)) } +
                listOf(ChartTexts.breakCluster(marks.filter { it.paused }), ChartTexts.breakCluster(marks), AppText.named("chart_no_data"))
        assertAllExist(texts)
    }

    @Test
    fun everyGearTypeAndTotalNamesAString() {
        val totals =
            GearTotals(activities = 1, movingTime = 3_600, distance = 1_000, elevationGain = 0, elevationLoss = 100, days = 1, dives = 1)
        val texts =
            GearType.all.map(GearTexts::type) +
                GearMainTotal.entries.flatMap { main -> UnitSystem.entries.map { GearTexts.mainTotal(main, totals, it) } } +
                GearTexts.mainTotal(GearMainTotal.DISTANCE, totals.copy(activities = 0, movingTime = 0, distance = 0), UnitSystem.Metric)
        assertAllExist(texts)
    }

    @Test
    fun everyGearFieldTextNamesAString() {
        val option =
            GearOption(AtUri("at://did:plc:a/app.activitytracker.gear.item/a"), "Canyon", GearType.BIKE, visibility = Visibility.SELF)
        val field = GearField(persistentListOf(option), notAdded = 2)
        val texts =
            listOfNotNull(
                GearFieldTexts.summary(field),
                GearFieldTexts.line(option),
                GearFieldTexts.line(option.copy(kind = "road", retired = true)),
                GearFieldTexts.collection(GearCollectionOption("race", "Race day", 3)),
                GearFieldTexts.notAdded(field),
                DetailsFormTexts.photosCount(ActivityDetailsFields(textFieldStateOf(), null, persistentListOf(), 4, {})),
                ActivityTextLimits.titleCounter("x".repeat(ActivityTextLimits.TITLE)),
                ActivityFormTexts.diveSiteSummary(""),
                ActivityFormTexts.photosTitle,
                ActivityFormTexts.publishTitle,
                ActivityFormTexts.publishLine(ActivityType(Sport.RIDE), Visibility.FOLLOWERS, 2),
                ChangeTexts.title(0),
                ChangeTexts.title(2),
                ChangeTexts.line(emptyList()),
                ChangeTexts.line(List(5) { AppText.written("x") }),
            )
        assertAllExist(texts)
    }

    @Test
    fun everyTypePickerHeadingAndAJoinedListNameAString() {
        val texts =
            (SportTypeGroups.allTypes(SportUsage.None) + SportTypeGroups.gearSports(SportUsage.None)).map { it.label } +
                listOfNotNull(
                    AppText.joined(listOf(AppText.written("Ride"), AppText.written("Run"))),
                    AppText.prose(listOf(AppText.written("Ride"), AppText.written("Run"), AppText.written("Swim"))),
                    AppText.sentences(listOf(AppText.written("One."), AppText.written("Two."))),
                    AppText.paragraphs(listOf(AppText.written("One."), AppText.written("Two."))),
                    LabelText.bullet,
                )
        assertAllExist(texts)
    }

    @Test
    fun everyHighlightNamesAString() {
        val distances = ActivityRecord.BEST_EFFORT_DISTANCES.map { Highlight(HighlightKind.DISTANCE_PR, distance = it, seconds = 1_300) }
        val visits = List(2) { Highlight(HighlightKind.FIRST_VISIT, name = "Olympus") }
        val leads =
            distances +
                visits.first() +
                Highlight(HighlightKind.HARDEST_SEND) +
                Highlight(HighlightKind.SEGMENT_PR, count = 1, name = "Rattler") +
                Highlight(HighlightKind.SEGMENT_PR, count = 2)
        val lines = leads.mapNotNull { HighlightTexts.line(listOf(it, visits.first())) }
        val texts =
            lines.flatMap { listOfNotNull(it.badge, it.words, it.more, it.spoken) } +
                listOfNotNull(
                    HighlightTexts.distancePrs(distances.reversed()),
                    HighlightTexts.distancePrs(distances.take(1)),
                    HighlightTexts.firstVisits(visits),
                    HighlightTexts.firstTime,
                )
        assertAllExist(texts)
    }

    @Test
    fun everyTypedFigureLineNamesAString() {
        val at = Instant.fromEpochSeconds(0)
        val run =
            ActivityRecord(
                sport = Sport.RUN,
                startedAt = at,
                elapsedTime = 60,
                createdAt = at,
                distance = 100,
                elevationGain = 1,
                avgTemperature = 1,
                avgHeartRate = 1,
                maxHeartRate = 1,
                avgPower = 1,
                calories = 1,
            )
        val edited = run.copy(typedFigures = listOf(TypedFigure.DISTANCE))
        // Alone each is first in its sentence; together each but the first is further on.
        val records =
            TypedFigure.all.map { run.copy(typedFigures = listOf(it)) } +
                run.copy(typedFigures = TypedFigure.all) +
                edited.copy(recordedDistance = 90) +
                run.copy(typedFigures = listOf(TypedFigure.LENGTHS), recordedDistance = 90) +
                edited.copy(combined = CombinedActivity(members = emptyList())) +
                listOf(null, run.startedAt, run.startedAt - 1.minutes, run.startedAt - 48.hours).map {
                    run.copy(recordedStart = RecordedStart(at = it))
                }
        val air = ActivityDiveGas(21, helium = 0)
        val ean32 = ActivityDiveGas(32, helium = 0)
        val dive = ActivityDive(diveNumber = 2, visibility = 1, minTemperature = 1, waterType = "salt", rmv = 1)
        fun corrected(from: ActivityDiveGas) =
            ActivityDiveTank(gas = ean32, typedFigures = listOf(TypedTankFigure.GAS), recorded = ActivityDiveTankRecorded(gas = from))
        val resized =
            ActivityDiveTank(volume = 2, typedFigures = TypedTankFigure.all - TypedTankFigure.TANK, recorded = ActivityDiveTankRecorded(1))
        val added = ActivityDiveTank(volume = 2, typedFigures = listOf(TypedTankFigure.TANK))
        val typed = TypedDiveFigure.all
        val dives =
            typed.filter { it != TypedDiveFigure.GASES }.map { dive.copy(typedFigures = listOf(it)) } +
                dive.copy(
                    typedFigures = typed,
                    tanks = listOf(added, ActivityDiveTank(volume = 2, typedFigures = listOf(TypedTankFigure.VOLUME))),
                ) +
                dive.copy(typedFigures = typed, recorded = ActivityDiveRecorded(diveNumber = 1, visibility = 2)) +
                ActivityDive(tanks = listOf(added)) +
                ActivityDive(tanks = listOf(added, resized.copy(recorded = null))) +
                ActivityDive(tanks = listOf(resized)) +
                listOf(listOf(air), listOf(air, ActivityDiveGas(50, helium = 0))).map {
                    ActivityDive(
                        endCns = 1,
                        gases = listOf(ean32),
                        tanks = it.map(::corrected),
                        typedFigures = listOf(TypedDiveFigure.GASES),
                        recorded = ActivityDiveRecorded(gases = it),
                    )
                }
        val all = records + dives.map { ActivityRecord(sport = Sport.DIVE, startedAt = at, elapsedTime = 60, createdAt = at, dive = it) }
        assertAllExist(all.map { assertNotNull(TypedFigureTexts.line(it, UnitSystem.Metric, TimeZone.UTC), "$it") })
    }

    @Test
    fun everyGoalMetMarkNamesAString() {
        val kinds =
            listOf("volume" to "distance", "volume" to "movingTime", "volume" to "elevationGain", "sessions" to null, "event" to null)
        val marks = kinds.flatMap { (kind, measure) ->
            listOf("week", "month", "year", null).map { GoalMet(kind = kind, measure = measure, every = it) }
        }
        val texts =
            marks.map(GoalMetText::of) +
                GoalMetText.of(GoalMet(kind = "mark")) +
                listOf("segmentTime", "distanceTime", "ftp", "vo2max").map { GoalMetText.of(GoalMet(kind = "mark", subject = it)) } +
                GoalMetText.of(GoalMet(kind = "volume", measure = "pace", every = "week")) +
                listOfNotNull(GoalMetText.line(marks.take(2)))
        assertAllExist(texts)
    }

    @Test
    fun everyLengthOfTimeAndDayNamesAString() {
        val today = LocalDate(2026, 6, 1)
        val texts =
            listOf(10.minutes, 3.hours, 2.days).map(DurationText::approximate) +
                (1..12).map { month -> DayText.day(LocalDate(2025, month, 1), today) } +
                DayText.day(today, today) +
                DayText.day(LocalDate(2026, 5, 31), today) +
                DayText.dayAndTime(Instant.parse("2026-06-01T07:00:00Z"), Instant.parse("2026-06-01T12:00:00Z"), TimeZone.UTC)
        assertAllExist(texts)
    }

    @Test
    fun everyDateSegmentTypeAndBoardWordNamesAString() {
        val texts =
            (1..12).map { DateText.date(2026, it, 1) } +
                listOf(SegmentKind.RUN, SegmentKind.LIFT).map { SegmentTexts.type(SegmentSportGroup.ALPINE, it) } +
                listOf(
                        SegmentSportGroup.RIDE,
                        SegmentSportGroup.RUN,
                        SegmentSportGroup.HIKE,
                        SegmentSportGroup.SKI,
                        SegmentSportGroup.ALPINE,
                        SegmentSportGroup.NORDIC,
                        SegmentSportGroup.SLED,
                        SegmentSportGroup.SNOWMOBILE,
                        SegmentSportGroup.PADDLE,
                        SegmentSportGroup.MOTOR,
                    )
                    .map(SegmentTexts::sportGroup) +
                trackTexts() +
                RankBoardTexts.scope(LeaderboardScope.EVERYONE).options.map { it.label } +
                RankBoardTexts.reached(DateText.isoDate("2026-10-26")) +
                TrailRating.entries.map { it.label } +
                TrailRating.unratedLabel +
                AppText.named("trail_rating_legend")
        assertAllExist(texts)
    }

    @Test
    fun everyAmenityWordNamesAString() {
        val units = UnitSystem.entries
        val texts =
            AmenityTexts.kinds +
                AmenityCard.entries.map(AmenityTexts::title) +
                listOf(
                    AmenityTexts.start,
                    AmenityTexts.end,
                    AmenityTexts.directions,
                    AmenityTexts.credit,
                    AmenityTexts.showAll(8),
                    AmenityTexts.seasonal("yes"),
                    AmenityTexts.hut(AmenityHut.ALPINE),
                    AmenityTexts.hut(AmenityHut.WILDERNESS),
                ) +
                AmenityWater.all.flatMap {
                    listOfNotNull(
                        AmenityTexts.waterShort(it),
                        AmenityTexts.waterCaution(it),
                    )
                } +
                amenitySamples().flatMap { amenity ->
                    AmenityPlace.entries.flatMap { place ->
                        units
                            .mapNotNull { AmenityTexts.row(amenity, place, it, 20_000.0) }
                            .flatMap { row ->
                                listOfNotNull(row.title, row.line, row.end, row.value?.unit, row.source, row.spoken, row.about) +
                                    row.shownDetails.flatMap { listOf(it.label, it.value) }
                            }
                    }
                }
        assertAllExist(texts)
    }

    @Test
    fun everyRiverWordNamesAString() {
        val now = Instant.fromEpochSeconds(100_000)
        val gauge =
            RiverView(
                usgsSite = "USGS-1",
                gaugeName = "Gauge",
                runnableFromLps = 1_000,
                runnableToLps = 9_000,
                flowLps = 5_000,
                observedAt = now - 25.minutes,
                trend = RiverTrend.RISING,
            )
        val trail = TrailAttributes(whitewaterClass = 3, whitewaterHardest = 4)
        val blocks =
            UnitSystem.entries.flatMap { units ->
                listOf(
                        gauge,
                        gauge.copy(observedAt = now - 7.hours),
                        gauge.copy(observedAt = now - 3.days),
                        gauge.copy(flowLps = null, observedAt = null),
                        gauge.copy(flowLps = 500),
                        gauge.copy(flowLps = 20_000),
                        null,
                    )
                    .map { RiverTexts.block(it, now, units) }
            }
        val texts =
            blocks.flatMap { block ->
                listOfNotNull(block.word, block.figure, block.trend, block.line) +
                    listOfNotNull(block.bar).flatMap { listOf(it.low, it.range, it.high) }
            } +
                UnitSystem.entries.flatMap { units ->
                    RiverTexts.signFigures(27_520, 47.0, 0.0, 11, units).flatMap { listOf(it.value, it.label) }
                } +
                FlowTrend.entries.map(RiverTexts::trend) +
                RiverVerdict.entries.flatMap { listOf(RiverTexts.word(it), RiverTexts.nowWord(it)) } +
                listOfNotNull(
                    RiverTexts.kicker,
                    RiverTexts.section,
                    RiverTexts.classLabel,
                    RiverTexts.downstreamOnly,
                    RiverTexts.downstreamOnly(AppText.written("Paddle")),
                    RiverTexts.noGauge,
                    RiverTexts.classLine(trail),
                    RiverTexts.signClass(trail)?.spoken,
                    RiverTexts.signClass(TrailAttributes(whitewaterClass = 2))?.spoken,
                    AmenityTexts.classSpoken(4),
                )
        assertAllExist(texts)
        val missing =
            (SpotGlyph.entries.map { it.drawable } + CragGlyph.entries.map { it.drawable }).filterNot { it in Res.allDrawableResources }
        assertTrue(missing.isEmpty(), "No drawable for $missing")
    }

    /** One of each amenity with every detail it can carry, at the start, partway and off its line. */
    private fun amenitySamples(): List<Amenity> {
        val details =
            AmenityDetails(
                water = AmenityWater.UNTREATED,
                seasonal = "May-Oct",
                openingHours = "24/7",
                fee = true,
                capacity = 1,
                hut = AmenityHut.ALPINE,
                phone = "+1 555 0100",
                website = "https://example.com",
                whitewaterClass = 4,
                about = "Scout from the right bank.",
            )
        return AmenityKind.all.flatMap { kind ->
            listOf(60, 19_900, 5_000).map { along ->
                Amenity(
                    "n$along",
                    kind,
                    "Named",
                    0,
                    0,
                    details,
                    Instant.fromEpochSeconds(0),
                    along = along,
                    off = 200,
                    away = 1_609,
                )
            }
        }
    }

    @Test
    fun everyZoneNameNamesAString() {
        assertAllExist(ZoneName.entries.map(ZoneNameText::of))
    }

    @Test
    fun everyLabelBadgeLockAndCardFigureNamesAString() {
        val labels =
            BlurReason.entries.map(ModerationTexts::blur) +
                BlurReason.entries.map(ModerationTexts::show) +
                WarnReason.entries.map(ModerationTexts::warn) +
                BlurReason.entries.flatMap { ModerationTexts.notices(ModerationDecision.Blur(it), isOwn = true) }.map { it.text } +
                ModerationTexts.notices(ModerationDecision.Takedown, isOwn = true).map { it.text }
        val tiers = Visibility.all.flatMap { listOfNotNull(VisibilityTexts.badge(it), VisibilityTexts.badgeDescription(it)) }
        val locks =
            DetailCategory.all.flatMap { category ->
                listOfNotNull(VisibilityTexts.lock(category, Visibility.SELF), VisibilityTexts.lockDescription(category, Visibility.SELF))
            }
        val sports = listOf(Sport.RIDE, Sport.RUN, Sport.SWIM, Sport.STRENGTH)
        val figures =
            UnitSystem.entries
                .flatMap { units ->
                    sports.flatMap { sport -> listOfNotNull(CardStatsText.distance(sport, 1_000.0, units)) } +
                        listOfNotNull(CardStatsText.maxDepth(null, 18.2, units))
                }
                .flatMap { listOf(it.label, it.value) }
        val start =
            StartText.of(
                FigureValue.StartTime(1_780_000_000, -360, dateOnly = false),
                Instant.fromEpochSeconds(1_780_000_000),
                TimeZone.UTC,
            )
        assertAllExist(labels + tiers + locks + figures + start)
    }

    @Test
    fun everyEffortRowWordNamesAString() {
        val effort = { rank: Int?, notRanked: String? ->
            EffortView(
                segment =
                    SegmentViewBasic(
                        uri = AtUri("at://did:plc:a/app.activitytracker.feed.segment/1"),
                        name = "Hill",
                        sport = "ride",
                        distanceMeters = 1,
                    ),
                activity = AtUri("at://did:plc:a/app.activitytracker.feed.activity/1"),
                startOffset = 0,
                elapsed = 60,
                startedOn = "2026-05-01",
                eBike = true,
                best = true,
                rank = rank,
                notRanked = notRanked,
            )
        }
        val efforts =
            (1..10).map { effort(it, null) } + listOf(NotRanked.HIDDEN, NotRanked.EXCLUDED, NotRanked.IMPLAUSIBLE).map { effort(null, it) }
        assertAllExist(
            efforts.flatMap {
                listOfNotNull(
                    EffortTexts.date(it),
                    EffortTexts.rank(it),
                    EffortTexts.notRanked(it),
                    EffortTexts.eBike(it),
                )
            },
        )
    }

    /** Every lap track word (segments/lap-tracks): each kind ranked and not, the unranked lines in both units, and a session's words. */
    private fun trackTexts(): List<AppText> {
        val tracks =
            listOf(TrackType.RUNNING, TrackType.CYCLING, TrackType.PUMP, TrackType.BMX, TrackType.CIRCUIT, "other").flatMap {
                listOf(TrackView(it, ranked = true), TrackView(it, ranked = false))
            }
        val session =
            EffortView(
                SegmentViewBasic(
                    AtUri("at://did:plc:importer/app.activitytracker.feed.segment/oval"),
                    name = "Oval",
                    sport = "run",
                    distanceMeters = 400,
                    track = tracks[0],
                ),
                activity = AtUri("at://did:plc:alice/app.activitytracker.feed.activity/a"),
                startOffset = 0,
                elapsed = 1_920,
                startedOn = "2026-05-01",
                lapCount = 18,
                bestLapMs = 82_340,
            )
        return tracks.flatMap { track ->
            listOfNotNull(
                TrackTexts.kind(track),
                TrackTexts.kicker(track, SegmentSportGroup.RUN),
                TrackTexts.unranked(track, UnitSystem.Metric),
                TrackTexts.unranked(track, UnitSystem.Imperial),
            )
        } +
            listOf(
                TrackTexts.lap(400, UnitSystem.Metric).spoken,
                TrackTexts.lap(400, UnitSystem.Metric).unit,
                TrackTexts.lapFigure,
                CragTexts.routesSource(SiteClimbing(routes = 142), activeRoutes = 64)!!,
                CragTexts.routesSource(SiteClimbing(routes = 142), activeRoutes = 0)!!,
                TrackTexts.laps(1),
                TrackTexts.onTrack(1_920),
                TrackTexts.bestLapLabel,
                TrackTexts.onTrackLabel,
                TrackTexts.bestLaps,
                TrackTexts.yourSessions,
                TrackTexts.tracksHeading,
                TrackTexts.rowLine(session),
                LapTimeFormat.behindFirst(3_400),
                LapTimeFormat.behindFirst(65_200),
            )
    }

    /** The racer's choice on their own activity's Race card (segments/race-boards). */
    @Test
    fun everyRaceChoiceWordNamesAString() {
        val race =
            ActivityRace(
                AtUri("at://did:plc:club/x/3krace"),
                name = "Corner Canyon Classic",
                elapsedSeconds = 7_110,
                shownOnResults = false,
            )
        assertAllExist(listOf(RaceChoiceTexts.showMe, RaceChoiceTexts.heading, RaceChoiceTexts.line(race)))
    }

    @Test
    fun everyClubSignInWordNamesAString() =
        assertAllExist(
            listOf(
                ClubTexts.signInNeeded,
                ClubTexts.signInNeededLine,
                ClubTexts.signIn(signingIn = true),
                ClubTexts.signIn(signingIn = false),
            ),
        )

    @Test
    fun everyCommentsBlockWordNamesAString() {
        val block = CommentsPreview(count = 14)
        val loading = CommentsPreview(count = 14, loading = true)
        val now = Instant.parse("2026-06-01T21:00:00Z")
        val zone = TimeZone.UTC
        val posted = listOf(now, now - 5.minutes, now - 3.hours).map { CommentsTexts.posted(it, now, zone) }
        assertAllExist(
            listOfNotNull(block.cardCount?.spoken, block.openText, block.viewAll, block.addComment, loading.loadingText) + posted,
        )
    }

    @Test
    fun everySportImageExists() {
        val kinds =
            listOfNotNull(
                SegmentTexts.kindIcon(SegmentSportGroup.ALPINE, SegmentKind.LIFT),
                SegmentTexts.kindIcon(SegmentSportGroup.ALPINE, null),
            ) + SegmentSportGroup.all.map { assertNotNull(ClubEventTexts.sportIcon(it), it) }
        // An amenity's glyph by the name the iOS resources are generated under (places/amenities).
        val amenities = AmenityGlyph.entries.map { it.drawable }
        val missing = (SportIconNames.all + kinds + amenities).filterNot { it in Res.allDrawableResources }
        assertTrue(missing.isEmpty(), "No drawable for $missing")
    }

    @Test
    fun everyFeedCardPreviewNamesAString() {
        val start = Instant.parse("2026-01-02T09:00:00Z")
        val record =
            ActivityRecord(
                sport = Sport.SKI,
                startedAt = start,
                elapsedTime = 3_000,
                createdAt = start,
                lapSpeeds = listOf(3_000, 3_100),
                depthProfile = listOf(0, 900, 0),
                skiRuns = List(5) { SkiRun(100, descent = 400) },
                setPreview = List(10) { CardSet(category = "squat$it", reps = 10, weight = 50_000) } + CardSet(category = "plank"),
                setVolume = 5_000_000,
                lengthTimes = listOf(30, 31),
                heartRateProfile = List(60) { 120 },
                powerProfile = List(60) { 200 },
            )
        val climbs = TickSummary(1, sends = 1, firstSends = 0, climbs = listOf(ClimbResult("5.9", gradeSystem = "yds", sent = true)))
        val pictures =
            CardPreviews.available(record, climbs).flatMap { kind ->
                UnitSystem.entries.flatMap { units ->
                    listOf(null, 2_500, 2_286).mapNotNull {
                        EffortPictures.card(record.copy(cardPreview = kind, poolLength = it), climbs, units)
                    }
                }
            }
        val texts =
            CardPreviews.options(record, climbs).map { it.label } +
                pictures.flatMap { listOf(it.title, it.spoken) + it.captions + it.chart?.readouts.orEmpty() } +
                pictures.mapNotNull { it.sets }.flatMap { sets -> listOfNotNull(sets.more) + sets.rows.map { it.summary } } +
                listOf("detail_section_sets", "stat_calories", "stat_avg_power", "stat_heart_rate").map { AppText.named(it) } +
                CardPreviews.label(CardPreview.NONE) +
                UnitSystem.entries.flatMap { units ->
                    listOf(Sport.RUN, Sport.SWIM, Sport.RIDE).flatMap { sport ->
                        val laps = record.copy(sport = sport)
                        listOfNotNull(CardPreviewCharts.splitsCaption(laps, units)) +
                            CardPreviewCharts.splitsChart(laps, units)?.let { it.readouts + it.description }.orEmpty()
                    } +
                        listOfNotNull(CardPreviewCharts.depthCaption(record, units)) +
                        CardPreviewCharts.depthChart(record, units)?.let { it.readouts + it.description }.orEmpty() +
                        CardPreviewCharts.runRows(record, units).flatMap { listOf(it.label, it.value) }
                } +
                listOfNotNull(CardPreviewCharts.moreRuns(record)) +
                // The proposal card's vote buttons (PostCardContent.voteForLabel and voteAgainstLabel), in both states.
                listOf("post_vote_for", "post_voted_for", "post_vote_against", "post_voted_against").map { AppText.named(it) } +
                // The cards' action rows (ActivityCardContent and PostCardContent): each count as read, and what the comment count does.
                listOf("like_count", "comments_count", "repost_count", "quote_count").map { AppText.count(it, 2) } +
                AppText.named("card_open_comments") +
                AppText.named("card_after_author") +
                // A shared activity's app (ActivityCardContent.sharedFrom), named and not, and its link.
                listOf("shared_from_app", "shared_from_another_app", "shared_open_in_app").map {
                    AppText.named(it, AppText.written("Treeline"))
                }
        assertAllExist(texts)
    }

    @Test
    fun everyShellAndYourWeekTextNamesAString() {
        val monday = LocalDate(2026, 6, 1)
        fun days(active: Set<Int>) =
            List(7) { index ->
                WeekDay(
                    monday.plus(DatePeriod(days = index)),
                    movingTime = if (index in active) 62.minutes else Duration.ZERO,
                    distance = if (index in active) 5_000 else 0,
                    activities = if (index in active) 1 else 0,
                )
            }
        val weeks =
            listOf(
                WeekSummary(monday.plus(DatePeriod(days = 3)), days(setOf(0, 2, 4)), days(setOf(5))),
                WeekSummary(monday, days(emptySet()), days(setOf(1))),
                WeekSummary(monday.plus(DatePeriod(days = 1)), days(setOf(0)), days(emptySet())),
            )
        val texts =
            weeks.flatMap { week ->
                UnitSystem.entries.flatMap { units ->
                    listOf(
                        YourWeekTexts.kicker(),
                        YourWeekTexts.nothingYet(),
                        YourWeekTexts.dates(week),
                        YourWeekTexts.time(week),
                        YourWeekTexts.distance(week, units),
                        YourWeekTexts.activities(week),
                        YourWeekTexts.spoken(week, units),
                    ) +
                        YourWeekTexts.figures(week, units).flatMap { listOf(it.label, it.value) } +
                        YourWeekTexts.bars(week).map { it.initial }
                } +
                    // The web sky's week (ui/web-shell).
                    SkyWeekTexts.description(week) +
                    SkyWeekTexts.lastWeekLabel +
                    (SkyWeekTexts.thisWeek(week) + SkyWeekTexts.lastWeek(week)).flatMap { listOf(it.label, it.text) }
            } +
                listOf(true, false).flatMap { record -> ShellAddChoices.choices(record).map { it.label } } +
                ShellAddChoices.label() +
                // The Add menu's toggle when open, and the split button's arrow (ShellAdd.kt).
                listOf("shell_add_close", "shell_add_more").map { AppText.named(it) }
        assertAllExist(texts)
    }

    /** A field's mentions (feed/mentions): why each is offered, in every sport's words, and who of those mentioned won't see the text. */
    @Test
    fun everyMentionTextHasAString() {
        val dan = ProfileViewBasic(Did("did:plc:dan"), handle = Handle("dan.test"), displayName = "Dan")
        val inside = MentionedPerson(AppText.written("Dana"), Visibility.PUBLIC)
        val texts =
            (Sport.all + "kitesurf").flatMap { sport ->
                listOf(MentionTexts.author(sport), MentionTexts.partner(sport), MentionTexts.onActivity(sport)) +
                    UnitSystem.entries.map { MentionTexts.away(1_900, sport, it) }
            } +
                listOf(MentionTexts.startedThread, MentionTexts.replied, MentionTexts.anyoneReadsNames, MentionTexts.notInClub("Riders")) +
                listOf(ClubRole.OWNER, ClubRole.ADMIN, ClubRole.MODERATOR, ClubRole.MEMBER).mapNotNull(MentionTexts::clubRole) +
                listOf(MentionTexts.author(null), MentionTexts.commented, MentionTexts.segment, MentionTexts.count(2)) +
                listOf(MentionPolicy.FOLLOWERS, MentionPolicy.MUTUALS).map { MentionTexts.refusal(dan, it) } +
                MentionRow.Person(dan, name = AppText.written("Dan"), line = MentionTexts.commented).spoken +
                listOf(Visibility.FOLLOWERS, Visibility.MUTUALS, "other").flatMap { audience ->
                    listOf(true, false).flatMap { own ->
                        listOf(listOf(inside), listOf(inside, inside)).mapNotNull {
                            MentionTexts.unseen(it, dan.takeUnless { own }, audience)
                        }
                    } + listOf(listOf(inside), listOf(inside, inside)).mapNotNull { MentionTexts.unseenBelowChoices(it, audience) }
                }
        assertAllExist(texts)
    }

    private fun assertAllExist(texts: List<AppText>) {
        val missing =
            texts.flatMap(::names).distinct().filterNot {
                it in Res.allStringResources || it in Res.allPluralStringResources || isStringArrayItem(it)
            }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    /** The names [text] and its arguments choose. */
    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Written,
            is AppText.Zone,
            is AppText.Time -> emptyList()
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
        }
}
