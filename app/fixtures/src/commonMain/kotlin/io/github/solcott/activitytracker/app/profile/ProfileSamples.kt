package io.github.solcott.activitytracker.app.profile

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.club.ClubTrailsSamples
import io.github.solcott.activitytracker.app.club.RaceSamples
import io.github.solcott.activitytracker.app.club.fakeRaceView
import io.github.solcott.activitytracker.app.feed.FeedSamples
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.People
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.VerificationFakes
import io.github.solcott.activitytracker.app.fixtures.fakeAdoptedPost
import io.github.solcott.activitytracker.app.fixtures.fakePost
import io.github.solcott.activitytracker.app.fixtures.fakeProfile
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.fixtures.fakePyramids
import io.github.solcott.activitytracker.app.fixtures.fakeSharedActivity
import io.github.solcott.activitytracker.app.fixtures.fakeVotedPost
import io.github.solcott.activitytracker.app.fixtures.pagedSamples
import io.github.solcott.activitytracker.app.goals.goalGlance
import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.app.mentions.MentionSamples
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.people.RowFollows
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.inbox.InboxCounts
import io.github.solcott.activitytracker.data.profile.DetailGroup
import io.github.solcott.activitytracker.data.profile.DetailsVisibility
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.FollowPolicy
import io.github.solcott.activitytracker.lexicon.app.GrantRole
import io.github.solcott.activitytracker.lexicon.app.LabelView
import io.github.solcott.activitytracker.lexicon.app.Location
import io.github.solcott.activitytracker.lexicon.app.OrganizationClass
import io.github.solcott.activitytracker.lexicon.app.OrganizationClassSource
import io.github.solcott.activitytracker.lexicon.app.OrganizationGrant
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationProfile
import io.github.solcott.activitytracker.lexicon.app.OrganizationView
import io.github.solcott.activitytracker.lexicon.app.ProfileDetails
import io.github.solcott.activitytracker.lexicon.app.ProfileView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.ProfileViewerState
import io.github.solcott.activitytracker.lexicon.app.RaceState
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TrailClubView
import io.github.solcott.activitytracker.lexicon.app.TrainingDetails
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import io.github.solcott.activitytracker.lexicon.app.VouchedCount
import io.github.solcott.activitytracker.lexicon.app.VouchedOrganization
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.dataresult.DataError
import io.github.solcott.uistate.ContentState
import kotlin.io.encoding.Base64
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.io.bytestring.ByteString

object ProfileSamples {
    /** Alice as anyone sees her: her public city, the sports she lists and when she joined. */
    val profile: ProfileView =
        fakeProfile().copy(sports = listOf(Sport.RUN, Sport.RIDE, Sport.HIKE), createdAt = Instant.parse("2025-03-04T10:00:00Z"))

    /** Every detail Alice keeps, as she sees them, with her training thresholds. */
    private val allDetails =
        ProfileDetails(
            location = Location(locality = "Boulder", region = "CO", country = "US"),
            birthDate = "1990-04-12",
            gender = "female",
            height = 1680,
            weight = 61_500,
            training = TrainingDetails(functionalThresholdPower = 250, maxHeartRate = 188, thresholdHeartRate = 172, restingHeartRate = 48),
        )

    private fun state(content: ContentState<ProfileView?>) =
        ProfileState(content = content, activities = ContentStates.loaded(FeedSamples.activities), viewerDid = Fixed.BOB.value)

    val loading: ProfileState
        get() = ProfileState(content = ContentStates.loading(null), viewerDid = Fixed.BOB.value)

    val failed: ProfileState
        get() = ProfileState(content = ContentStates.failed(null), viewerDid = Fixed.BOB.value)

    val loaded: ProfileState
        get() = state(ContentStates.loaded(profile))

    /** The header loaded and the athlete has no activities. */
    val empty: ProfileState
        get() = state(ContentStates.loaded(profile)).copy(activities = ContentStates.loaded(persistentListOf()))

    val refreshing: ProfileState
        get() = state(ContentStates.refreshing(profile))

    val refreshFailed: ProfileState
        get() = state(ContentStates.refreshFailed(profile))

    /** Posts chosen: the athlete's shared proposals (feed/posts). */
    val posts: ProfileState
        get() = loaded.copy(tab = ProfileTab.Posts, posts = PagedStates.end(listOf(fakeVotedPost(), fakeAdoptedPost()), Unit))

    /** Posts chosen, and the athlete has none the viewer may see. */
    val noPosts: ProfileState
        get() = loaded.copy(tab = ProfileTab.Posts, posts = PagedStates.end(emptyList(), Unit))

    /** Posts chosen, and their first page failed. */
    val postsFailed: ProfileState
        get() = loaded.copy(tab = ProfileTab.Posts, posts = PagedStates.failed())

    /** The viewer's own profile. Not named `self`: Swift export can't carry a member of that name (dev/ios-swift-interop). */
    val own: ProfileState
        get() = loaded.copy(isSelf = true, viewerDid = Fixed.ALICE.value)

    /** The viewer's own profile with no sports and no details yet: Add sports and Add details show (DESIGN.md "Read and edit"). */
    val ownEmpty: ProfileState
        get() = state(ContentStates.loaded(profile.copy(sports = null, details = null))).copy(isSelf = true, viewerDid = Fixed.ALICE.value)

    /**
     * Alice's profile shared with someone who isn't signed in (profile/signed-out-profile): her Public activities, no viewer, and the card
     * asking them to sign in.
     */
    val signedOut: ProfileState
        get() {
            val stranger = profile.copy(viewer = null)
            return ProfileState(
                content = ContentStates.loaded(stranger),
                activities =
                    ContentStates.loaded(
                        FeedSamples.activities.filter { it.visibility == null || it.visibility == Visibility.PUBLIC }.toImmutableList(),
                    ),
                viewerDid = SignedOutViewer.NO_ONE.value,
                shareLink = "https://activitytracker.app/profile/${stranger.handle.value}",
                signedOut = SignedOutViewer(stranger.shownName),
            )
        }

    val all: Map<String, ProfileState>
        get() =
            mapOf(
                SampleKind.LOADING to loading,
                SampleKind.FAILED to failed,
                SampleKind.EMPTY to empty,
                SampleKind.LOADED to loaded,
                SampleKind.REFRESHING to refreshing,
                SampleKind.REFRESH_FAILED to refreshFailed,
                "self" to own,
                "ownEmpty" to ownEmpty,
                "posts" to posts,
                "noPosts" to noPosts,
                "postsFailed" to postsFailed,
                "signedOut" to signedOut,
            )

    /** The Utah League, verifying two teams. */
    private val leagueProfile: ProfileView =
        fakeProfile(Did("did:plc:utahleague"), handle = "utahmtb.org", displayName = "Utah League", description = null, details = null)
            .copy(
                organization =
                    OrganizationProfile(
                        kind = OrganizationKind.LEAGUE,
                        about = "High school mountain biking across Utah.",
                        vouched = VouchedCount(count = 2, relation = VouchRelation.TEAM),
                    ),
            )

    /** Park City Composite, a team with no domain of its own, which the Utah League verifies under NICA. */
    private val teamProfile: ProfileView =
        fakeProfile(Did("did:plc:pcc"), handle = "pcmtb.org", displayName = "Park City Composite", description = null, details = null)
            .copy(organization = OrganizationProfile(kind = OrganizationKind.TEAM, about = "High school mountain biking in Park City."))

    private val leagueTeams =
        persistentListOf(
            VouchedOrganization(
                OrganizationView(
                    Did("did:plc:lonepeak"),
                    handle = Handle("lonepeakmtb.org"),
                    kind = OrganizationKind.TEAM,
                    displayName = "Lone Peak Composite",
                ),
                relation = VouchRelation.TEAM,
                isClub = true,
            ),
            VouchedOrganization(
                OrganizationView(
                    Did("did:plc:pcc"),
                    handle = Handle("pcmtb.org"),
                    kind = OrganizationKind.TEAM,
                    displayName = "Park City Composite",
                ),
                relation = VouchRelation.TEAM,
                isClub = true,
            ),
        )

    /** Salt Lake County Parks, a verified land manager for 212 trails whose updates SLCo Parks Trails posts. */
    private val organizationProfile: ProfileView =
        fakeProfile(Did("did:plc:slco"), handle = "slco.gov", displayName = "Salt Lake County Parks", description = null, details = null)
            .copy(
                organization =
                    OrganizationProfile(
                        kind = OrganizationKind.LAND_MANAGER,
                        about = "Parks and trails across Salt Lake County.",
                        contact = "trails@slco.gov",
                        domain = Handle("slco.gov"),
                        organizationClass = OrganizationClass.GOVERNMENT,
                        classSource = OrganizationClassSource.AUTO,
                        club =
                            TrailClubView(
                                Did("did:plc:slcoparks"),
                                handle = Handle("slcoparks.example.com"),
                                displayName = "SLCo Parks Trails",
                            ),
                        grant = OrganizationGrant(role = GrantRole.LAND_MANAGER, trailCount = 212, boundaryName = "Salt Lake County"),
                    ),
            )

    /** Trek Bicycle, a counted brand (clubs/organization-accounts): its domain badge, no class, club or grant. */
    private val brandProfile: ProfileView =
        fakeProfile(Did("did:plc:trek"), handle = "trek.test", displayName = "Trek Bicycle", description = null, details = null)
            .copy(
                organization =
                    OrganizationProfile(
                        kind = OrganizationKind.BRAND,
                        about = "Bikes, gear and apparel since 1976.",
                        contact = "https://trek.test",
                        domain = Handle("trek.test"),
                    ),
            )

    /** Wasatch Trail Series, a race organizer (clubs/organization-accounts) whose linked club holds its races. */
    private val raceOrganizerProfile: ProfileView =
        fakeProfile(
                Did("did:plc:wasatch"),
                handle = "wasatchtrails.org",
                displayName = "Wasatch Trail Series",
                description = null,
                details = null,
            )
            .copy(
                organization =
                    OrganizationProfile(
                        kind = OrganizationKind.RACE_ORGANIZER,
                        about = "Trail, gravel and uphill races along the Wasatch Front.",
                        domain = Handle("wasatchtrails.org"),
                        club =
                            TrailClubView(Did("did:plc:lonepeak"), handle = Handle("wasatch.example.com"), displayName = "Wasatch Racing"),
                    ),
            )

    /**
     * Its races as Races lists them by the previews' clock ([Fixed.NOW], June 1): one live now, one upcoming, then Corner Canyon Classic,
     * over since May 16.
     */
    private val organizerRaces =
        persistentListOf(
            RaceSamples.liveCard,
            RaceSamples.classic.copy(
                uri = Fixed.uri(Did("did:plc:lonepeak"), Nsid.CALENDAR_EVENT, "3krace2"),
                name = "Lambert Park Hill Climb",
                startsAt = Instant.parse("2026-06-13T13:00:00Z"),
                endsAt = Instant.parse("2026-06-13T18:00:00Z"),
                viewer = null,
                race =
                    fakeRaceView(
                        windowStart = Instant.parse("2026-06-13T13:00:00Z"),
                        windowEnd = Instant.parse("2026-06-13T18:00:00Z"),
                    ),
            ),
            RaceSamples.classic.copy(race = fakeRaceView(RaceState.RESULTS)),
        )

    private val follow = AtUri("at://did:plc:bob/app.activitytracker.graph.follow/3lfollow")
    private val block = AtUri("at://did:plc:bob/app.activitytracker.graph.block/3lblock")
    private val labeler = Did("did:plc:labeler")

    /**
     * What [all]'s content-loading states don't show: Following and Requested, a follow being written, a muted athlete, a block (and one
     * held only on Bluesky), the athlete's own profile while they approve followers with more requests than counted and two invites, every
     * detail, a labelled avatar, a warned athlete, a hidden athlete reached by link, and a failed action. Kept apart from [all], whose keys
     * are the content-loading conformance set.
     */
    val variants: Map<String, ProfileState>
        get() {
            fun withViewer(viewer: ProfileViewerState) = profile.copy(viewer = viewer)
            return mapOf(
                // The portrait (profile/profile-page): with a photo, one that can't be loaded, a long name with no photo, and every badge.
                "photo" to state(ContentStates.loaded(profile.copy(avatar = "https://example.test/alice.jpg"))),
                "photoFailed" to state(ContentStates.loaded(profile.copy(avatar = "https://example.test/missing.jpg"))),
                "longName" to
                    state(ContentStates.loaded(profile.copy(displayName = "Erin Castellanos-Whitfield", handle = Handle("erin.test")))),
                "allBadges" to
                    state(
                        ContentStates.loaded(
                            profile.copy(
                                avatar = "https://example.test/alice.jpg",
                                viewer = ProfileViewerState(followedBy = follow),
                                followPolicy = FollowPolicy.APPROVE,
                                verifiedBy = listOf(VerificationFakes.bluesky),
                            ),
                        ),
                    ),
                // A bio that mentions a person and a trail, both links (feed/mentions).
                "mentions" to
                    MentionSamples.text("Rides Wiggly Woods most weekends, usually with @winnie.test.", MentionSamples.winnie).let {
                        state(ContentStates.loaded(profile.copy(description = it.text, descriptionFacets = it.facets())))
                    },
                "following" to state(ContentStates.loaded(withViewer(ProfileViewerState(following = follow)))),
                // The Goals card (goals/goals-page): someone else's goals they may see, and the athlete's own with this week's line.
                "goals" to loaded.copy(goals = goalGlance(isOwn = false)),
                "ownGoals" to loaded.copy(isSelf = true, viewerDid = Fixed.ALICE.value, goals = goalGlance()),
                // The Climbing card (climbing/route-ticks): 5.12a Hardest route, V5 Hardest boulder, the mini-pyramid and 47 sends.
                "climbing" to loaded.copy(goals = goalGlance(isOwn = false), climbing = fakePyramids().toImmutableList()),
                "requested" to state(ContentStates.loaded(withViewer(ProfileViewerState(following = follow, followRequested = true)))),
                "followPending" to loaded.copy(followPending = true),
                "muted" to loaded.copy(muting = true),
                "blocked" to
                    state(ContentStates.loaded(withViewer(ProfileViewerState(blocking = block))))
                        .copy(
                            blocking = true,
                            activities = ContentStates.loaded(persistentListOf()),
                        ),
                "blockedOnBluesky" to
                    state(ContentStates.loaded(withViewer(ProfileViewerState(blocking = block))))
                        .copy(
                            blocking = true,
                            blockedOnBluesky = true,
                            activities = ContentStates.loaded(persistentListOf()),
                        ),
                "ownApproving" to
                    own.copy(
                        content = ContentStates.loaded(profile.copy(followPolicy = FollowPolicy.APPROVE)),
                        inbox = InboxCounts(followRequests = 500, moreFollowRequests = true, activityInvites = 2),
                    ),
                "details" to state(ContentStates.loaded(profile.copy(details = allDetails))),
                // A mutual who approves followers: she follows the viewer back, and they see her Mutuals details.
                "followsYou" to
                    state(
                        ContentStates.loaded(
                            profile.copy(
                                details = allDetails.copy(birthDate = null, training = null),
                                followPolicy = FollowPolicy.APPROVE,
                                viewer = ProfileViewerState(following = follow, followedBy = follow),
                            ),
                        ),
                    ),
                // Her own profile, each detail marked with who may see it.
                "ownDetails" to
                    own.copy(
                        content = ContentStates.loaded(profile.copy(details = allDetails)),
                        ownVisibility =
                            DetailsVisibility(
                                location = Visibility.PUBLIC,
                                birthDate = Visibility.SELF,
                                gender = Visibility.FOLLOWERS,
                                weight = Visibility.MUTUALS,
                                training = Visibility.SELF,
                            ),
                    ),
                "labeled" to
                    state(
                        ContentStates.loaded(
                            profile.copy(
                                avatar = "https://example.test/alice.jpg",
                                labels = listOf(LabelView(labeler, value = "porn")),
                            ),
                        ),
                    ),
                "warned" to state(ContentStates.loaded(profile.copy(labels = listOf(LabelView(labeler, value = "!warn"))))),
                "hidden" to state(ContentStates.loaded(profile.copy(labels = listOf(LabelView(labeler, value = "!hide"))))),
                // Her own list holds two workouts other apps shared: the Bring in all banner leads it (feed/formy-adoption).
                "ownShared" to
                    own.copy(
                        activities =
                            ContentStates.loaded(
                                (listOf(
                                        fakeSharedActivity(rkey = "3kshared1", app = "Kimbia"),
                                        fakeSharedActivity(rkey = "3kshared2", app = "Treeline", dateOnly = true),
                                    ) + FeedSamples.activities)
                                    .toImmutableList(),
                            ),
                    ),
                "actionFailed" to loaded.copy(error = UiError(UiError.Kind.UpdateFollow, DataError.Network)),
                // An organization account (clubs/organization-accounts): a verified county land manager, linked to the club that posts its
                // trail updates, its latest ones listed; one with no updates yet; and its own page while the club it named doesn't name it
                // back.
                "organization" to
                    state(ContentStates.loaded(organizationProfile))
                        .copy(
                            activities = ContentStates.loaded(persistentListOf()),
                            organizationUpdates = ClubTrailsSamples.latestRows,
                            organizationUpdatesLoaded = true,
                        ),
                // Its avatar under a media label, blurred as an athlete's is.
                "organizationLabeled" to
                    state(
                            ContentStates.loaded(
                                organizationProfile.copy(
                                    avatar = "https://example.test/slco.jpg",
                                    labels = listOf(LabelView(labeler, value = "porn")),
                                ),
                            ),
                        )
                        .copy(activities = ContentStates.loaded(persistentListOf()), organizationUpdatesLoaded = true),
                // Outside verifications and reserved names (identity/outside-verifications, identity/reserved-names): an athlete Bluesky
                // verified, the county verified beside its domain, the athlete's own page while Bluesky's verification is paused, and an
                // account whose reserved name is withheld, shown as its handle.
                "verified" to
                    state(ContentStates.loaded(profile.copy(verifiedBy = listOf(VerificationFakes.bluesky))))
                        .copy(activities = ContentStates.loaded(persistentListOf())),
                "organizationVerified" to
                    state(ContentStates.loaded(organizationProfile.copy(verifiedBy = listOf(VerificationFakes.bluesky))))
                        .copy(activities = ContentStates.loaded(persistentListOf()), organizationUpdatesLoaded = true),
                "verificationPaused" to
                    own.copy(
                        content =
                            ContentStates.loaded(
                                profile.copy(
                                    verificationPaused = listOf(VerificationFakes.paused(profile.shownName, profile.handle.value)),
                                ),
                            ),
                    ),
                "nameReserved" to
                    state(ContentStates.loaded(profile.copy(displayName = null, nameReserved = "name")))
                        .copy(activities = ContentStates.loaded(persistentListOf())),
                // A league verifying teams (clubs/delegated-verification): its Teams tab, a team its vouch verifies, and the team's own
                // page while the vouch is paused by a rename.
                "leagueMembers" to
                    state(ContentStates.loaded(leagueProfile))
                        .copy(
                            activities = ContentStates.loaded(persistentListOf()),
                            organizationUpdatesLoaded = true,
                            tab = ProfileTab.Members,
                            members = PagedStates.end(leagueTeams, Unit),
                        ),
                "organizationVouched" to
                    state(ContentStates.loaded(teamProfile.copy(verifiedBy = listOf(VerificationFakes.delegatedVouch))))
                        .copy(activities = ContentStates.loaded(persistentListOf()), organizationUpdatesLoaded = true),
                "organizationVouchPaused" to
                    own.copy(
                        content = ContentStates.loaded(teamProfile.copy(verificationPaused = listOf(VerificationFakes.pausedVouch))),
                        activities = ContentStates.loaded(persistentListOf()),
                        organizationUpdatesLoaded = true,
                    ),
                // A race organizer (clubs/organization-accounts): Races, opened first, then Posts.
                "raceOrganizer" to
                    state(ContentStates.loaded(raceOrganizerProfile))
                        .copy(activities = ContentStates.loaded(persistentListOf()), races = PagedStates.end(organizerRaces, Unit)),
                // Its linked club members-only to this viewer: none listed.
                "raceOrganizerEmpty" to
                    state(ContentStates.loaded(raceOrganizerProfile))
                        .copy(activities = ContentStates.loaded(persistentListOf()), races = PagedStates.end(persistentListOf(), Unit)),
                "organizationNoUpdates" to
                    state(ContentStates.loaded(organizationProfile))
                        .copy(activities = ContentStates.loaded(persistentListOf()), organizationUpdatesLoaded = true),
                // A counted brand (clubs/organization-accounts): Posts alone, under the header with no tab row.
                "brand" to
                    state(ContentStates.loaded(brandProfile))
                        .copy(
                            activities = ContentStates.loaded(persistentListOf()),
                            posts =
                                PagedStates.end(
                                    listOf(
                                        fakePost(
                                                author = brandProfile.did,
                                                rkey = "3kbrandpost",
                                                text = "Our trail crew named this one first. Vote if it fits.",
                                                visibility = Visibility.PUBLIC,
                                            )
                                            .copy(author = fakeProfileBasic(brandProfile.did, "trek.test", "Trek Bicycle")),
                                    ),
                                    Unit,
                                ),
                        ),
                "organizationWaiting" to
                    own.copy(
                        content =
                            ContentStates.loaded(
                                organizationProfile.copy(
                                    organization =
                                        organizationProfile.organization?.copy(
                                            club = null,
                                            clubClaimed = Did("did:plc:slcoparks"),
                                            grant = null,
                                        ),
                                ),
                            ),
                        activities = ContentStates.loaded(persistentListOf()),
                        organizationUpdatesLoaded = true,
                        claimedClubName = "SLCo Parks Trails",
                    ),
            )
        }
}

object FollowListSamples {
    /** The samples' viewer, Alice, and her follow actions. */
    val follows: RowFollows = RowFollows(viewer = Fixed.ALICE)

    /** Alice's followers: Bob, whom she follows back, and Carol, whom she doesn't. */
    val accounts: ImmutableList<ProfileViewBasic> = persistentListOf(People.mutual, People.follower)

    val all: Map<String, FollowListState>
        get() =
            pagedSamples(accounts, fakeProfileBasic()) { FollowListState(FollowListKind.Followers, it, follows = follows, eventSink = {}) }

    /**
     * What [all]'s content-loading states don't show: bob's Following list, seen by Alice (a mutual, someone she follows, someone unrelated
     * and Alice herself), or listing no one, and alice's own followers while she approves followers, with bob's removal being written and
     * the last removal failed. Kept apart from [all], whose keys are the content-loading conformance set.
     */
    val variants: Map<String, FollowListState>
        get() {
            val bob = fakeProfileBasic(Fixed.BOB)
            return mapOf(
                "following" to
                    FollowListState(
                        FollowListKind.Following,
                        PagedStates.end(listOf(People.followed, People.stranger, fakeProfileBasic(), People.follower), bob),
                        follows = follows,
                        eventSink = {},
                    ),
                "followingEmpty" to
                    FollowListState(FollowListKind.Following, PagedStates.end(emptyList(), bob), follows = follows, eventSink = {}),
                "removable" to
                    FollowListState(
                        FollowListKind.Followers,
                        PagedStates.end(accounts, fakeProfileBasic()),
                        canRemove = true,
                        removing = persistentSetOf(Fixed.BOB),
                        actionError = UiError(UiError.Kind.RemoveFollower, DataError.Network),
                        follows = follows,
                        eventSink = {},
                    ),
            )
        }
}

object BlockListSamples {
    val accounts: ImmutableList<BlockListAccount> =
        persistentListOf(
            BlockListAccount(People.withoutActivity(People.mutual)),
            BlockListAccount(People.withoutActivity(People.stranger)),
        )

    val all: Map<String, BlockListState>
        get() = pagedSamples(accounts, Unit) { BlockListState(BlockListKind.Blocked, it, eventSink = {}) }

    /**
     * What [all]'s content-loading states don't show: the muted list, and the blocked list with bob's unblock being written, a block made
     * only on Bluesky (dave) and the last unblock failed. Kept apart from [all], whose keys are the content-loading conformance set.
     */
    val variants: Map<String, BlockListState>
        get() =
            mapOf(
                "muted" to BlockListState(BlockListKind.Muted, PagedStates.end(accounts, Unit), eventSink = {}),
                "mutedEmpty" to BlockListState(BlockListKind.Muted, PagedStates.end(emptyList(), Unit), eventSink = {}),
                "actions" to
                    BlockListState(
                        BlockListKind.Blocked,
                        PagedStates.end(
                            accounts + BlockListAccount(fakeProfileBasic(DAVE, displayName = null), removable = false, onBluesky = true),
                            Unit,
                        ),
                        removing = persistentSetOf(Fixed.BOB),
                        actionError = UiError(UiError.Kind.UpdateBlock, DataError.Network),
                        eventSink = {},
                    ),
            )

    private val DAVE = Did("did:plc:dave")
}

object EditProfileSamples {
    /** Who may see each group, as the presenter always fills it: the location public, the birthdate hidden, gender to followers. */
    private val visibility =
        DetailsVisibility(
            location = Visibility.PUBLIC,
            birthDate = Visibility.SELF,
            gender = Visibility.FOLLOWERS,
            weight = Visibility.MUTUALS,
        )

    private fun state(
        content: ContentState<Unit>,
        displayName: String = "Alice",
        weight: String = "61.5",
    ) =
        EditProfileState(
            displayName = textFieldStateOf(displayName),
            description = textFieldStateOf("Trail runner and weekend rider."),
            avatar = null,
            locality = textFieldStateOf("Boulder"),
            region = textFieldStateOf("CO"),
            country = "US",
            birthDate = "1990-04-12",
            gender = textFieldStateOf(),
            weight = textFieldStateOf(weight),
            height = textFieldStateOf("168"),
            heightInches = textFieldStateOf(),
            units = UnitSystem.Metric,
            visibility = visibility,
            nowHidden = persistentListOf(),
            content = content,
            saving = false,
            error = null,
            // The bio edited and the sports changed.
            changes = persistentListOf(AppText.named("edit_profile_description"), AppText.named("edit_profile_sports")),
            eventSink = {},
        )

    private val loaded: EditProfileState
        get() = state(ContentStates.loaded(Unit))

    val all: Map<String, EditProfileState>
        get() =
            mapOf(
                SampleKind.LOADING to state(ContentStates.loading(Unit), displayName = "", weight = ""),
                SampleKind.FAILED to state(ContentStates.failed(Unit), displayName = "", weight = ""),
                SampleKind.LOADED to loaded,
                SampleKind.INVALID to state(ContentStates.loaded(Unit), weight = "heavy"),
            )

    /**
     * What [all]'s content-loading states don't show: imperial units with a self-described gender and no country or birthdate; a saved
     * photo and a picked one; the location public until now and set to Followers; approving followers with gender to Followers (so no
     * note); saving; a failed save; a session that must sign in again; nothing changed; five changes, so the bar names three and "2 more";
     * and Back asking before dropping the changes. Kept apart from [all], whose keys are the content-loading conformance set.
     */
    val variants: Map<String, EditProfileState>
        get() =
            mapOf(
                "imperial" to
                    loaded.copy(
                        units = UnitSystem.Imperial,
                        weight = textFieldStateOf("135"),
                        height = textFieldStateOf("5"),
                        heightInches = textFieldStateOf("6"),
                        gender = textFieldStateOf("Agender"),
                        country = "",
                        birthDate = "",
                    ),
                "savedPhoto" to loaded.copy(avatar = AvatarImage.Saved("https://example.test/alice.jpg")),
                "pickedPhoto" to loaded.copy(avatar = AvatarImage.Picked(ByteString(Base64.decode(PICKED_PNG)))),
                "nowHidden" to
                    loaded.copy(
                        visibility = visibility.copy(location = Visibility.FOLLOWERS),
                        nowHidden = persistentListOf(DetailGroup.Location),
                    ),
                "approving" to loaded.copy(approveFollowers = true),
                // A display name reserved for someone else (identity/reserved-names): a warning under the field, Save still offered.
                "reservedName" to
                    loaded.copy(displayName = textFieldStateOf("Specialized"), reservedName = "Specialized", handle = "spesh.bsky.social"),
                "saving" to loaded.copy(saving = true),
                "saveFailed" to loaded.copy(error = UiError(UiError.Kind.SaveProfile, DataError.Network)),
                "needsSignIn" to loaded.copy(needsSignIn = true),
                "saveWaiting" to loaded.copy(saveWaiting = true),
                "unchanged" to loaded.copy(changes = persistentListOf()),
                "manyChanges" to
                    loaded.copy(
                        changes =
                            persistentListOf(
                                AppText.named("edit_profile_change_photo"),
                                AppText.named("edit_profile_display_name"),
                                AppText.named("edit_profile_description"),
                                LabelText.detailGroup(DetailGroup.Location),
                                AppText.named("edit_profile_approve_followers"),
                            ),
                    ),
                "confirmDiscard" to loaded.copy(confirmDiscard = true),
                // A name being typed in the bio, with the list open over the form's foot (feed/mentions).
                "mentionList" to
                    loaded.copy(
                        description = textFieldStateOf(TYPED_BIO),
                        mentions = MentionSamples.picker(MentionText(TYPED_BIO), MentionSamples.found),
                    ),
            )

    private const val TYPED_BIO = "Trail runner and weekend rider with @wi"

    /** An 8 × 8 teal PNG, standing in for a picked photo's bytes. */
    internal const val PICKED_PNG = "iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAIAAABLbSncAAAAEUlEQVR4nGPQmtuPFTEMLQkAT3dVgRdrT9YAAAAASUVORK5CYII="
}
