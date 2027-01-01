import SwiftUI
import Testing

@testable import ActivityTracker

/// Activity defaults and Segments & groups in each of their sample states, alone and beside Settings' list as a wide window lays them
/// out, against their references (ui/settings-layout, dev/ios-snapshot-tests).
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct SettingsPagesSnapshotTests {
    /// A 13-inch iPad's width, upright: wide enough for the list beside its page.
    private let wide = CGSize(width: 1_032, height: 800)
    /// A phone's width and the whole of Activity defaults' form, down to what it shares with other apps.
    private let wholeForm = CGSize(width: Snapshots.screen.width, height: 2_200)

    @Test(arguments: [
        "loaded", "loading", "locked", "saveFailed", "saving", "capped", "saveWaiting", "sharing", "sharingSignInAgain",
        "followDeletesOff", "bringInAll", "unreadable",
    ])
    func activityDefaults(sample: String) throws {
        let state = try #require(Samples.activityDefaults[sample])
        assertAppSnapshot(of: NavigationStack { ActivityDefaultsView(state: state) }, size: wholeForm, named: sample)
    }

    @Test(arguments: ["loaded", "loading", "signInAgain", "saveFailed", "saveWaiting", "unreadable"])
    func segmentsAndGroups(sample: String) throws {
        let state = try #require(Samples.segmentsAndGroups[sample])
        assertAppSnapshot(of: NavigationStack { SegmentsAndGroupsView(state: state) }, named: sample)
    }

    @Test(arguments: ["loaded", "loading", "failed", "refreshing", "refreshFailed"])
    func clubsSettings(sample: String) throws {
        let state = try #require(Samples.clubsSettings[sample])
        assertAppSnapshot(of: NavigationStack { ClubsSettingsView(state: state) }, named: sample)
    }

    @Test(arguments: ["noClubs", "keptOffByDefault", "statsOffEverywhere", "saveFailed", "saveWaiting", "signInAgain", "unreadable"])
    func clubsSettingsVariants(sample: String) throws {
        let state = try #require(Samples.clubsSettingsVariants[sample])
        assertAppSnapshot(of: NavigationStack { ClubsSettingsView(state: state) }, named: sample)
    }

    @Test(arguments: ["loaded", "loading", "failed", "refreshing", "refreshFailed"])
    func aiUse(sample: String) throws {
        let state = try #require(Samples.aiUse[sample])
        assertAppSnapshot(of: NavigationStack { AiUseView(state: state) }, named: sample)
    }

    @Test(arguments: ["noPreference", "allowed", "mixed", "accountWide", "saving", "saveFailed"])
    func aiUseVariants(sample: String) throws {
        let state = try #require(Samples.aiUseVariants[sample])
        assertAppSnapshot(of: NavigationStack { AiUseView(state: state) }, named: sample)
    }

    @Test(arguments: ["loaded", "loading", "failed", "refreshing", "refreshFailed"])
    func organizationSettings(sample: String) throws {
        let state = try #require(Samples.organizationSettings[sample])
        assertAppSnapshot(of: NavigationStack { OrganizationSettingsView(state: state) }, named: sample)
    }

    @Test(arguments: [
        "notDeclared", "edited", "confirmingDiscard", "noClubChosen", "noClubs", "saveFailed", "confirmingUndeclare", "clubOwed",
        "reservedName", "verifies", "brandWaitingForDomain", "brandWaitingForReview", "brandDeclined", "brandApproved", "switchingToBrand",
    ])
    func organizationSettingsVariants(sample: String) throws {
        let state = try #require(Samples.organizationSettingsVariants[sample])
        assertAppSnapshot(of: NavigationStack { OrganizationSettingsView(state: state) }, named: sample)
    }

    @Test func help() throws {
        let state = try #require(Samples.help["loaded"])
        assertAppSnapshot(of: NavigationStack { HelpView(state: state) }, named: "loaded")
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.help.keys) == ["loaded"])
        #expect(
            Set(Samples.activityDefaults.keys) == [
                "loaded", "loading", "locked", "saveFailed", "saving", "capped", "saveWaiting", "sharing", "sharingSignInAgain",
                "followDeletesOff", "bringInAll", "unreadable",
            ])
        #expect(Set(Samples.segmentsAndGroups.keys) == ["loaded", "loading", "signInAgain", "saveFailed", "saveWaiting", "unreadable"])
        #expect(Set(Samples.clubsSettings.keys) == ["loaded", "loading", "failed", "refreshing", "refreshFailed"])
        #expect(
            Set(Samples.clubsSettingsVariants.keys) == [
                "noClubs", "keptOffByDefault", "statsOffEverywhere", "saveFailed", "saveWaiting", "signInAgain",
                "unreadable",
            ])
        #expect(Set(Samples.aiUse.keys) == ["loaded", "loading", "failed", "refreshing", "refreshFailed"])
        #expect(Set(Samples.aiUseVariants.keys) == ["noPreference", "allowed", "mixed", "accountWide", "saving", "saveFailed"])
        #expect(Set(Samples.organizationSettings.keys) == ["loaded", "loading", "failed", "refreshing", "refreshFailed"])
        #expect(
            Set(Samples.organizationSettingsVariants.keys) == [
                "notDeclared", "edited", "confirmingDiscard", "noClubChosen", "noClubs", "saveFailed", "confirmingUndeclare",
                "clubOwed", "reservedName", "verifies", "brandWaitingForDomain", "brandWaitingForReview", "brandDeclined",
                "brandApproved", "switchingToBrand",
            ])
        #expect(
            Set(Samples.verifiedOrganizations.keys) == [
                "loading", "failed", "empty", "loaded", "refreshing", "refreshFailed", "loadingMore", "pageFailed", "end",
            ])
        #expect(Set(Samples.verifiedOrganizationsVariants.keys) == ["searching", "searchFailed", "confirming", "revoking", "clubSignIn"])
    }

    @Test(arguments: [
        "loading", "failed", "empty", "loaded", "refreshing", "refreshFailed", "loadingMore", "pageFailed", "end",
    ])
    func verifiedOrganizations(sample: String) throws {
        let state = try #require(Samples.verifiedOrganizations[sample])
        assertAppSnapshot(of: NavigationStack { VerifiedOrganizationsView(state: state) }, named: sample)
    }

    @Test(arguments: ["searching", "searchFailed", "confirming", "revoking", "clubSignIn"])
    func verifiedOrganizationsVariants(sample: String) throws {
        let state = try #require(Samples.verifiedOrganizationsVariants[sample])
        assertAppSnapshot(of: NavigationStack { VerifiedOrganizationsView(state: state) }, named: sample)
    }

    @Test func activityDefaultsBesideTheList() throws {
        let page = ActivityDefaultsView(state: try #require(Samples.activityDefaults["loaded"]))
        assertAppSnapshot(of: try beside(SettingsRows.activityDefaults, page), size: wide, named: "loaded")
    }

    @Test func segmentsAndGroupsBesideTheList() throws {
        let page = SegmentsAndGroupsView(state: try #require(Samples.segmentsAndGroups["loaded"]))
        assertAppSnapshot(of: try beside(SettingsRows.segmentsAndGroups, page), size: wide, named: "loaded")
    }

    /// The list with `row` marked, and `page` in the column beside it, as the shell draws them.
    private func beside(_ row: any SettingsPage, _ page: some View) throws -> some View {
        let settings = try #require(Samples.settings["loaded"])
        return NavigationStack {
            SettingsColumns(
                list: {
                    SettingsView(state: settings).environment(\.settingsLayout, .beside(row))
                },
                page: page.environment(\.inPane, true))
        }
    }
}
