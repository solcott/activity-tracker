package io.github.solcott.activitytracker.app.conformance

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import com.slack.circuit.runtime.CircuitUiState
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.club.ClubDiscoverSamples
import io.github.solcott.activitytracker.app.club.ClubDiscoverUi
import io.github.solcott.activitytracker.app.club.ClubDiscussionSamples
import io.github.solcott.activitytracker.app.club.ClubEventEditUi
import io.github.solcott.activitytracker.app.club.ClubEventSamples
import io.github.solcott.activitytracker.app.club.ClubEventUi
import io.github.solcott.activitytracker.app.club.ClubInvitePeopleSamples
import io.github.solcott.activitytracker.app.club.ClubInvitePeopleUi
import io.github.solcott.activitytracker.app.club.ClubReviewSamples
import io.github.solcott.activitytracker.app.club.ClubReviewUi
import io.github.solcott.activitytracker.app.club.ClubSamples
import io.github.solcott.activitytracker.app.club.ClubSettingsSamples
import io.github.solcott.activitytracker.app.club.ClubSettingsUi
import io.github.solcott.activitytracker.app.club.ClubThreadSamples
import io.github.solcott.activitytracker.app.club.ClubThreadUi
import io.github.solcott.activitytracker.app.club.ClubUi
import io.github.solcott.activitytracker.app.club.ClubsHomeSamples
import io.github.solcott.activitytracker.app.club.ClubsHomeUi
import io.github.solcott.activitytracker.app.club.RaceBoardUi
import io.github.solcott.activitytracker.app.club.RaceSamples
import io.github.solcott.activitytracker.app.comments.CommentsSamples
import io.github.solcott.activitytracker.app.comments.CommentsUi
import io.github.solcott.activitytracker.app.detail.ActivityDataSamples
import io.github.solcott.activitytracker.app.detail.ActivityDataUi
import io.github.solcott.activitytracker.app.detail.ActivityDetailSamples
import io.github.solcott.activitytracker.app.detail.ActivityDetailUi
import io.github.solcott.activitytracker.app.detail.CombinePickerSamples
import io.github.solcott.activitytracker.app.detail.CombinePickerUi
import io.github.solcott.activitytracker.app.edit.EditActivitySamples
import io.github.solcott.activitytracker.app.edit.EditActivityUi
import io.github.solcott.activitytracker.app.feed.FeedSamples
import io.github.solcott.activitytracker.app.feed.FeedUi
import io.github.solcott.activitytracker.app.feed.ImportBatchSamples
import io.github.solcott.activitytracker.app.feed.ImportBatchUi
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.gear.EditGearCollectionSamples
import io.github.solcott.activitytracker.app.gear.EditGearCollectionUi
import io.github.solcott.activitytracker.app.gear.EditGearSamples
import io.github.solcott.activitytracker.app.gear.EditGearUi
import io.github.solcott.activitytracker.app.gear.GearCollectionSamples
import io.github.solcott.activitytracker.app.gear.GearCollectionUi
import io.github.solcott.activitytracker.app.gear.GearListSamples
import io.github.solcott.activitytracker.app.gear.GearListUi
import io.github.solcott.activitytracker.app.gear.GearSamples
import io.github.solcott.activitytracker.app.gear.GearUi
import io.github.solcott.activitytracker.app.gear.IgnoredSensorsSamples
import io.github.solcott.activitytracker.app.gear.IgnoredSensorsUi
import io.github.solcott.activitytracker.app.goals.ClubGoalSamples
import io.github.solcott.activitytracker.app.goals.ClubGoalUi
import io.github.solcott.activitytracker.app.goals.GoalDetailSamples
import io.github.solcott.activitytracker.app.goals.GoalDetailUi
import io.github.solcott.activitytracker.app.goals.GoalPausesSamples
import io.github.solcott.activitytracker.app.goals.GoalPausesUi
import io.github.solcott.activitytracker.app.goals.GoalsSamples
import io.github.solcott.activitytracker.app.goals.GoalsUi
import io.github.solcott.activitytracker.app.goals.NewClubGoalSamples
import io.github.solcott.activitytracker.app.goals.NewClubGoalUi
import io.github.solcott.activitytracker.app.goals.NewGoalSamples
import io.github.solcott.activitytracker.app.goals.NewGoalUi
import io.github.solcott.activitytracker.app.inbox.InboxSamples
import io.github.solcott.activitytracker.app.inbox.InboxUi
import io.github.solcott.activitytracker.app.invites.AcceptInviteSamples
import io.github.solcott.activitytracker.app.invites.AcceptInviteUi
import io.github.solcott.activitytracker.app.invites.AddPeopleSamples
import io.github.solcott.activitytracker.app.invites.AddPeopleUi
import io.github.solcott.activitytracker.app.map.RouteMapSamples
import io.github.solcott.activitytracker.app.map.RouteMapUi
import io.github.solcott.activitytracker.app.media.MediaGallerySamples
import io.github.solcott.activitytracker.app.media.MediaGalleryUi
import io.github.solcott.activitytracker.app.onboarding.OnboardingSamples
import io.github.solcott.activitytracker.app.onboarding.OnboardingUi
import io.github.solcott.activitytracker.app.post.PostPageSamples
import io.github.solcott.activitytracker.app.post.PostPageUi
import io.github.solcott.activitytracker.app.post.PostQuotesSamples
import io.github.solcott.activitytracker.app.post.PostQuotesUi
import io.github.solcott.activitytracker.app.preview.SessionPreviewSubUis
import io.github.solcott.activitytracker.app.profile.BlockListSamples
import io.github.solcott.activitytracker.app.profile.BlockListUi
import io.github.solcott.activitytracker.app.profile.ClimbingPyramidSamples
import io.github.solcott.activitytracker.app.profile.ClimbingPyramidUi
import io.github.solcott.activitytracker.app.profile.EditProfileSamples
import io.github.solcott.activitytracker.app.profile.EditProfileUi
import io.github.solcott.activitytracker.app.profile.FollowListSamples
import io.github.solcott.activitytracker.app.profile.FollowListUi
import io.github.solcott.activitytracker.app.profile.ProfileSamples
import io.github.solcott.activitytracker.app.profile.ProfileUi
import io.github.solcott.activitytracker.app.search.AthleteSearchSamples
import io.github.solcott.activitytracker.app.search.AthleteSearchUi
import io.github.solcott.activitytracker.app.search.BlueskySuggestionsSamples
import io.github.solcott.activitytracker.app.search.BlueskySuggestionsUi
import io.github.solcott.activitytracker.app.segment.CreateSegmentSamples
import io.github.solcott.activitytracker.app.segment.CreateSegmentUi
import io.github.solcott.activitytracker.app.segment.PathSamples
import io.github.solcott.activitytracker.app.segment.PathUi
import io.github.solcott.activitytracker.app.segment.SegmentBrowseSamples
import io.github.solcott.activitytracker.app.segment.SegmentBrowseUi
import io.github.solcott.activitytracker.app.segment.SegmentLeaderboardSamples
import io.github.solcott.activitytracker.app.segment.SegmentLeaderboardUi
import io.github.solcott.activitytracker.app.segment.SegmentMapSamples
import io.github.solcott.activitytracker.app.segment.SegmentMapUi
import io.github.solcott.activitytracker.app.segment.SegmentMayorsSamples
import io.github.solcott.activitytracker.app.segment.SegmentMayorsUi
import io.github.solcott.activitytracker.app.segment.SegmentSamples
import io.github.solcott.activitytracker.app.segment.SegmentUi
import io.github.solcott.activitytracker.app.segment.StarredSegmentsSamples
import io.github.solcott.activitytracker.app.segment.StarredSegmentsUi
import io.github.solcott.activitytracker.app.segment.TrailPhotosUi
import io.github.solcott.activitytracker.app.segment.TrailReportSamples
import io.github.solcott.activitytracker.app.segment.TrailReportsUi
import io.github.solcott.activitytracker.app.settings.AiUseSamples
import io.github.solcott.activitytracker.app.settings.AiUseUi
import io.github.solcott.activitytracker.app.settings.ClubsSettingsSamples
import io.github.solcott.activitytracker.app.settings.ClubsSettingsUi
import io.github.solcott.activitytracker.app.settings.OrganizationSettingsSamples
import io.github.solcott.activitytracker.app.settings.OrganizationSettingsUi
import io.github.solcott.activitytracker.app.settings.PrivacyZonesSamples
import io.github.solcott.activitytracker.app.settings.PrivacyZonesUi
import io.github.solcott.activitytracker.app.settings.SportZonesSamples
import io.github.solcott.activitytracker.app.settings.SportZonesUi
import io.github.solcott.activitytracker.app.settings.ThresholdHistorySamples
import io.github.solcott.activitytracker.app.settings.ThresholdHistoryUi
import io.github.solcott.activitytracker.app.settings.TrainingZonesSamples
import io.github.solcott.activitytracker.app.settings.TrainingZonesUi
import io.github.solcott.activitytracker.app.settings.VerifiedOrganizationsSamples
import io.github.solcott.activitytracker.app.settings.VerifiedOrganizationsUi
import io.github.solcott.activitytracker.app.settings.ZonesSamples
import io.github.solcott.activitytracker.app.settings.ZonesUi
import io.github.solcott.activitytracker.app.site.CragRoutesSamples
import io.github.solcott.activitytracker.app.site.CragRoutesUi
import io.github.solcott.activitytracker.app.site.CreateRouteSamples
import io.github.solcott.activitytracker.app.site.CreateRouteUi
import io.github.solcott.activitytracker.app.site.CreateSiteSamples
import io.github.solcott.activitytracker.app.site.CreateSiteUi
import io.github.solcott.activitytracker.app.site.RouteSamples
import io.github.solcott.activitytracker.app.site.RouteUi
import io.github.solcott.activitytracker.app.site.SiteBrowseSamples
import io.github.solcott.activitytracker.app.site.SiteBrowseUi
import io.github.solcott.activitytracker.app.site.SiteRegularsSamples
import io.github.solcott.activitytracker.app.site.SiteRegularsUi
import io.github.solcott.activitytracker.app.site.SiteSamples
import io.github.solcott.activitytracker.app.site.SiteUi
import io.github.solcott.activitytracker.app.trim.TrimSamples
import io.github.solcott.activitytracker.app.trim.TrimUi
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.uploads.UploadsSamples
import io.github.solcott.activitytracker.app.uploads.UploadsUi
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.PagedState
import java.io.File
import java.util.jar.JarFile
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Every screen that loads content, rendered from its samples in the harness and checked against ui/content-loading through the shared
 * anchors ([TestTags]): progress before the first answer, empty shown as empty, retry on a first-load failure, content kept while
 * refreshing and after a failed refresh, and a paged list's footer. A screen whose `State` holds a `ContentState` or `PagedState` and isn't
 * in [screens] fails [everyContentLoadingScreenIsListed].
 */
@OptIn(ExperimentalTestApi::class)
class ContentLoadingConformanceTest {
    /** One screen: its samples, its UI, and text its loaded samples show. */
    private class Entry<S : Any>(
        val state: KClass<S>,
        val samples: () -> Map<String, S>,
        val shows: String?,
        val ui: @Composable (S) -> Unit,
    )

    private inline fun <reified S : Any> entry(
        noinline samples: () -> Map<String, S>,
        shows: String?,
        noinline ui: @Composable (S) -> Unit,
    ) = Entry(S::class, samples, shows, ui)

    private val screens: List<Entry<*>> =
        listOf(
            entry({ FeedSamples.all }, "Morning Ride") { FeedUi(it) },
            entry({ ImportBatchSamples.all }, "Evening Ride") { ImportBatchUi(it) },
            entry({ SegmentSamples.all }, "Ridge Trail") { SegmentUi(it) },
            entry({ SegmentMapSamples.all }, null) { SegmentMapUi(it) },
            entry({ PathSamples.all }, null) { PathUi(it) },
            entry({ TrailReportSamples.reportsAll }, "Maya Chen") { TrailReportsUi(it) },
            entry({ mapOf(SampleKind.LOADED to TrailReportSamples.photos) }, "Maya Chen") { TrailPhotosUi(it) },
            entry({ SegmentLeaderboardSamples.all }, "Carol") { SegmentLeaderboardUi(it) },
            entry({ SegmentMayorsSamples.all }, "Bob") { SegmentMayorsUi(it) },
            entry({ StarredSegmentsSamples.all }, "Flagstaff Climb") { StarredSegmentsUi(it) },
            entry({ SegmentBrowseSamples.all }, "Ridge Trail") { SegmentBrowseUi(it) },
            entry({ CreateSegmentSamples.all }, null) { CreateSegmentUi(it) },
            entry({ SiteSamples.all }, "Blue Hole") { SiteUi(it) },
            entry({ SiteRegularsSamples.all }, "Bob") { SiteRegularsUi(it) },
            entry({ SiteBrowseSamples.all }, "SS Thistlegorm") { SiteBrowseUi(it) },
            entry({ CreateSiteSamples.all }, null) { CreateSiteUi(it) },
            entry({ RouteSamples.all }, "Return of Chris Snyder") { RouteUi(it) },
            entry({ CragRoutesSamples.all }, "Bathtub Mary") { CragRoutesUi(it) },
            entry({ CreateRouteSamples.all }, null) { CreateRouteUi(it) },
            entry({ ActivityDetailSamples.all }, "Great ride!") { ActivityDetailUi(it) },
            entry({ ActivityDataSamples.all }, "Moving time") { ActivityDataUi(it) },
            entry({ CombinePickerSamples.all }, "Ride (watch)") { CombinePickerUi(it) },
            entry({ CommentsSamples.all }, "Legs were cooked by the top.") { CommentsUi(it) },
            entry({ RouteMapSamples.all }, null) { RouteMapUi(it) },
            entry({ MediaGallerySamples.all }, null) { MediaGalleryUi(it) },
            entry({ ProfileSamples.all }, "Trail runner and weekend rider.") { ProfileUi(it) },
            entry({ InboxSamples.all }, "Carol") { InboxUi(it) },
            entry({ ClubsHomeSamples.all }, "Lone Peak Riders, ") { ClubsHomeUi(it) },
            entry({ ClubSamples.all }, "No drop") { ClubUi(it) },
            entry({ ClubSamples.feed }, "Dawn loop on Ghost Falls") { ClubUi(it) },
            entry({ ClubSamples.stats }, "48 activities") { ClubUi(it) },
            entry({ ClubSamples.board }, "Carol") { ClubUi(it) },
            entry({ ClubEventSamples.events }, "Tuesday night ride") { ClubUi(it) },
            entry({ ClubDiscussionSamples.discussions }, "Tire pressure for the loose stuff") { ClubUi(it) },
            entry({ ClubEventSamples.event }, "Tuesday night ride") { ClubEventUi(it) },
            entry({ ClubEventSamples.edit }, null) { ClubEventEditUi(it) },
            entry({ RaceSamples.board }, "Carol") { RaceBoardUi(it) },
            entry({ ClubThreadSamples.all }, "Bringing the spare light") { ClubThreadUi(it) },
            entry({ ClubDiscoverSamples.all }, "Lone Peak Riders, ") { ClubDiscoverUi(it) },
            entry({ ClubInvitePeopleSamples.paged }, "Dana") { ClubInvitePeopleUi(it) },
            entry({ ClubSettingsSamples.all }, "Join requests (2)") { ClubSettingsUi(it) },
            entry({ ClubReviewSamples.all }, "Selling my Stumpjumper, DM me") { ClubReviewUi(it) },
            entry({ AcceptInviteSamples.all }, "Joining adds your own copy") { AcceptInviteUi(it) },
            entry({ AddPeopleSamples.all }, "Carol") { AddPeopleUi(it) },
            entry({ FollowListSamples.all }, "Carol") { FollowListUi(it) },
            entry({ ClimbingPyramidSamples.all }, "Most at") { ClimbingPyramidUi(it) },
            entry({ BlockListSamples.all }, "Fay") { BlockListUi(it) },
            entry({ AthleteSearchSamples.all }, "Carol") { AthleteSearchUi(it) },
            entry({ EditProfileSamples.all }, null) { EditProfileUi(it) },
            entry({ OnboardingSamples.all }, "Fay") { OnboardingUi(it) },
            entry({ BlueskySuggestionsSamples.all }, "Fay") { BlueskySuggestionsUi(it) },
            entry({ TrainingZonesSamples.all }, null) { TrainingZonesUi(it) },
            entry({ ThresholdHistorySamples.all }, null) { ThresholdHistoryUi(it) },
            entry({ ZonesSamples.all }, null) { ZonesUi(it) },
            entry({ SportZonesSamples.all }, null) { SportZonesUi(it) },
            entry({ PrivacyZonesSamples.all }, null) { PrivacyZonesUi(it) },
            entry({ EditActivitySamples.all }, null) { EditActivityUi(it) },
            entry({ TrimSamples.all }, null) { TrimUi(it) },
            entry({ GearListSamples.all }, "Gravel bike") { GearListUi(it) },
            entry({ GearSamples.all }, "Rivendell Appaloosa") { GearUi(it) },
            entry({ PostPageSamples.all }, "Everyone at the trailhead already calls it this.") { PostPageUi(it) },
            entry({ PostQuotesSamples.all }, "Proposes “Wiggly Woods”") { PostQuotesUi(it) },
            entry({ EditGearSamples.all }, null) { EditGearUi(it) },
            entry({ GearCollectionSamples.all }, "Cold water setup") { GearCollectionUi(it) },
            entry({ EditGearCollectionSamples.all }, null) { EditGearCollectionUi(it) },
            entry({ IgnoredSensorsSamples.all }, "Serial …2071") { IgnoredSensorsUi(it) },
            entry({ ClubsSettingsSamples.all }, "Wasatch Gravel Collective") { ClubsSettingsUi(it) },
            entry({ AiUseSamples.all }, "Don't allow") { AiUseUi(it) },
            entry({ OrganizationSettingsSamples.all }, "SLCo Parks Trails") { OrganizationSettingsUi(it) },
            entry({ VerifiedOrganizationsSamples.all }, "Utah League") { VerifiedOrganizationsUi(it) },
            entry({ UploadsSamples.all }, "Evening Run") { UploadsUi(it) },
            entry({ GoalsSamples.all }, "Run 40 km a week") { GoalsUi(it) },
            entry({ GoalDetailSamples.all }, "Run 40 km a week") { GoalDetailUi(it) },
            entry({ ClubGoalSamples.all }, "10,000 km in December") { ClubGoalUi(it) },
            entry({ NewClubGoalSamples.all }, null) { NewClubGoalUi(it) },
            entry({ NewGoalSamples.all }, null) { NewGoalUi(it) },
            entry({ GoalPausesSamples.all }, "Run 40 km a week") { GoalPausesUi(it) },
        )

    @Test
    fun everyScreenMeetsContentLoading() {
        val failures = screens.flatMap { screen -> screen.check() }
        assertTrue(failures.isEmpty(), failures.joinToString("\n", prefix = "${failures.size} content-loading failures:\n"))
    }

    @Test
    fun everyContentLoadingScreenIsListed() {
        val listed = screens.map { it.state.java }.toSet()
        val missing = contentLoadingStates().filterNot { it in listed }.map { it.simpleName }.sorted()
        assertEquals(emptyList(), missing, "Content-loading screens without samples in ContentLoadingConformanceTest: $missing")
    }

    private fun <S : Any> Entry<S>.check(): List<String> =
        samples().mapNotNull { (kind, state) ->
            runCatching { render(state) { assertKind(kind, shows) } }
                .exceptionOrNull()
                ?.let { "${this.state.simpleName} $kind (shows \"$shows\"): ${it.message?.lines()?.first()}" }
        }

    private fun <S : Any> Entry<S>.render(state: S, checks: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { AppPreview(subUis = SessionPreviewSubUis) { ui(state) } }
        checks()
    }

    private fun ComposeUiTest.assertKind(kind: String, shows: String?) {
        fun tag(tag: String) = onNodeWithTag(tag, useUnmergedTree = true)
        fun content() = shows?.let {
            val shown = hasText(it, substring = true) or hasContentDescription(it, substring = true)
            scrollTo(shown)
            // A row that reads as one sentence holds its text twice in the unmerged tree (its description and the text), as does a figure
            // a summary line repeats (This week's totals), so any match will do.
            onAllNodes(shown, useUnmergedTree = true).onFirst().assertExists()
        }
        when (kind) {
            SampleKind.LOADING -> tag(TestTags.LOADING).assertExists()
            SampleKind.FAILED -> {
                tag(TestTags.LOAD_ERROR).assertExists()
                tag(TestTags.RETRY).assertExists()
            }
            SampleKind.EMPTY -> {
                tag(TestTags.LOADING).assertDoesNotExist()
                tag(TestTags.LOAD_ERROR).assertDoesNotExist()
            }
            SampleKind.LOADED -> {
                tag(TestTags.LOADING).assertDoesNotExist()
                tag(TestTags.LOAD_ERROR).assertDoesNotExist()
                content()
            }
            SampleKind.REFRESHING -> {
                tag(TestTags.LOADING).assertDoesNotExist()
                tag(TestTags.LOAD_ERROR).assertDoesNotExist()
                content()
            }
            SampleKind.REFRESH_FAILED -> {
                tag(TestTags.REFRESH_ERROR).assertExists()
                tag(TestTags.LOAD_ERROR).assertDoesNotExist()
                content()
            }
            SampleKind.LOADING_MORE -> {
                scrollToFooter(TestTags.PAGE_LOADING)
                tag(TestTags.PAGE_LOADING).assertExists()
            }
            SampleKind.PAGE_FAILED -> {
                scrollToFooter(TestTags.PAGE_ERROR)
                tag(TestTags.PAGE_ERROR).assertExists()
                tag(TestTags.PAGE_RETRY).assertExists()
            }
            SampleKind.END -> {
                scrollToFooter(TestTags.LIST_END)
                tag(TestTags.LIST_END).assertExists()
                tag(TestTags.PAGE_LOADING).assertDoesNotExist()
            }
        }
    }

    /**
     * Brings a list's footer ([tag]) into view where a screen leads with something tall (the feed's batch with its month grid): a lazy list
     * composes only what's on screen.
     */
    private fun ComposeUiTest.scrollToFooter(tag: String) = scrollTo(hasTestTag(tag))

    /** Brings what [matcher] finds into view, as [scrollToFooter] does, for content under something tall (a club's This week card). */
    private fun ComposeUiTest.scrollTo(matcher: SemanticsMatcher) {
        // The page's list may not be the first scrollable (a club's view row scrolls sideways inside it), so try each until one has it.
        val lists = onAllNodes(hasScrollToNodeAction(), useUnmergedTree = true)
        for (index in lists.fetchSemanticsNodes().indices) {
            if (runCatching { lists[index].performScrollToNode(matcher) }.isSuccess) return
        }
    }

    /** Every `CircuitUiState` in `:app-common-api` or a feature's `-api` module with a `ContentState` or `PagedState` field. */
    private fun contentLoadingStates(): List<Class<*>> {
        val common = File(UiError::class.java.protectionDomain.codeSource.location.toURI())
        val roots =
            listOf(common) +
                System.getProperty("java.class.path").split(File.pathSeparatorChar).map(::File).filter {
                    FEATURE_API.containsMatchIn(it.path)
                }
        return roots
            .flatMap(::classNames)
            .filter { it.endsWith("State.class") && '$' !in it }
            .map { Class.forName(it.removeSuffix(".class").replace(File.separatorChar, '.').replace('/', '.')) }
            .filter { CircuitUiState::class.java.isAssignableFrom(it) && !it.isInterface }
            .filter { state -> state.declaredFields.any { it.type == ContentState::class.java || it.type == PagedState::class.java } }
            .ifEmpty { fail("Found no content-loading states in $roots") }
    }

    private fun classNames(root: File): List<String> =
        if (root.isDirectory) root.walk().filter { it.isFile }.map { it.relativeTo(root).path }.toList()
        else JarFile(root).use { jar -> jar.entries().asSequence().map { it.name }.toList() }

    private companion object {
        /** A feature `-api` module's classes on the test classpath: its jar or class output under `feature/<name>/api`. */
        val FEATURE_API = Regex("""[/\\]feature[/\\][^/\\]+[/\\]api[/\\]""")
    }
}
