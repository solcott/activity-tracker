import SwiftUI

/// An organization's page header (clubs/organization-accounts; .impeccable/surfaces/activitytracker-app-profile-organizationpage.md), as
/// the shared page draws it: the avatar beside its name over its handle, its kind and verified domain as badges, its grant line, the
/// labels' notices, what it's about and its contact (a link when it's an email or web address). `OrganizationSections` adds the owner's
/// notice while its club hasn't named it back and the club it posts through as a row opening the club. No sports, activity count, goals
/// or athlete details: the words and conditions are Kotlin's (`ProfileState`, `ProfileOrganization`, `OrganizationTexts`).
struct OrganizationHeader: View {
    let state: ProfileState
    let profile: ProfileView
    let organization: ProfileOrganization

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(alignment: .top, spacing: 16) {
                Avatar(url: profile.avatar, name: AppStrings.string(ProfileTexts.shared.title(profile: profile)), size: 80)
                VStack(alignment: .leading, spacing: 2) {
                    Text(ProfileTexts.shared.title(profile: profile)).font(.title2.weight(.semibold))
                    if profile.displayName != nil {
                        Text(LabelText.shared.handle(handle: profile.handle.value))
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }
                    FlowRow(spacing: 6, lineSpacing: 6) {
                        MarkBadge(text: organization.kind)
                        if let domain = organization.domain {
                            DomainBadge(domain: domain, organizationClass: organization.organizationClass)
                        }
                        if state.followsYou {
                            MarkBadge(text: ProfileTexts.shared.followsYou)
                        }
                    }
                    .padding(.top, 4)
                    if let grant = organization.grant {
                        Text(grant).font(.subheadline).foregroundStyle(.secondary).padding(.top, 4)
                    }
                }
            }
            let notices = state.notices()
            ForEach(Array(notices.enumerated()), id: \.offset) { _, notice in
                NoticeChip(notice: notice)
            }
            if let about = organization.about ?? state.bio {
                Text(verbatim: about)
            }
            if let contact = organization.contact {
                if let link = organization.contactLink, let url = URL(string: link) {
                    Link(destination: url) { Text(verbatim: contact) }
                        .buttonStyle(.borderless)
                } else {
                    Text(verbatim: contact).font(.subheadline).foregroundStyle(.secondary)
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.vertical, 6)
    }
}

/// The sections an organization's page adds under its header: the owner's notice while its club hasn't named it back, with Organization
/// settings, and the club that posts its trail updates, its avatar beside the line saying so, opening the club.
struct OrganizationSections: View {
    let state: ProfileState
    let organization: ProfileOrganization

    var body: some View {
        if let waiting = state.organizationWaiting {
            Section {
                VStack(alignment: .leading, spacing: 4) {
                    Text(waiting)
                    Text(OrganizationTexts.shared.clubWaitingHelp).font(.footnote).foregroundStyle(.secondary)
                }
                Button {
                    state.eventSink(ProfileEvent.OpenOrganizationSettings.shared)
                } label: {
                    Text(OrganizationTexts.shared.openSettings)
                }
            }
        }
        if let club = organization.club, let line = organization.clubLine {
            Section {
                AppItemRow(Text(line), opens: { state.eventSink(ProfileEvent.OpenClub(did: club)) }) {
                    Avatar(url: organization.clubAvatar, name: organization.clubName ?? "", size: 36)
                }
            }
        }
    }
}

/// An organization's latest trail updates, as Our trails draws its rows, each opening its trail; or that it has none yet.
struct OrganizationUpdatesSection: View {
    let state: ProfileState

    var body: some View {
        if state.showsActivities {
            let rows = state.organizationUpdates.elements(as: ClubTrailRow.self)
            if !rows.isEmpty {
                Section {
                    ForEach(rows, id: \.uri) { row in
                        ClubTrailRowView(
                            row: row, canPost: false, open: { state.eventSink(ProfileEvent.OpenTrail(row: row)) }, changeStatus: {})
                    }
                }
            }
            if state.organizationUpdatesEmpty {
                EmptyMessage(OrganizationTexts.shared.updatesEmpty).listStatusRow()
            }
        }
    }
}
