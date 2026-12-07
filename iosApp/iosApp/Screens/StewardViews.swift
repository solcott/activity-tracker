import SwiftUI

// A trail organization's word on the native Trail and Segment pages (segments/trail-updates), as the shared pages draw it: the steward
// line under the name, and what it adds to the Conditions card. What each says is Kotlin's (`TrailStewardTexts`, `StewardLine`,
// `StewardCard`).

/// "Looked after by Draper Trail Alliance" with the club's avatar and domain badge; one element to VoiceOver, opening the club.
struct StewardLineView: View {
    let line: StewardLine
    let open: (String) -> Void

    var body: some View {
        let text = AppStrings.string(line.text)
        Button {
            open(line.club)
        } label: {
            HStack(spacing: 8) {
                ClubAvatar(did: line.club, name: line.name, avatar: line.avatar, size: 24)
                Text(verbatim: text).font(.subheadline).foregroundStyle(.primary)
                if let domain = line.domain {
                    DomainBadge(domain: domain)
                }
            }
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(line.spoken))
        .accessibilityAddTraits(.isButton)
    }
}

/// What a steward adds to a Conditions section, as its first rows: its status lines as bands (the stricter first when a land manager
/// disagrees), its notice with photos and byline, the tags it reported, and the next work day with Help out (bordered) opening the event.
struct StewardCardRows: View {
    let card: StewardCard
    let openWorkday: (String) -> Void

    var body: some View {
        ForEach(Array(card.shownLines.enumerated()), id: \.offset) { _, line in
            StatusLineBand(line: line)
                .listRowInsets(EdgeInsets(top: 8, leading: 16, bottom: 8, trailing: 16))
                .listRowSeparator(.hidden)
        }
        if let notice = card.notice {
            VStack(alignment: .leading, spacing: 6) {
                Text(verbatim: notice.text).font(.subheadline)
                let photos = notice.shownPhotos
                if !photos.isEmpty {
                    TrailPhotoStrip(photos: photos, more: nil, size: 72) { _ in }
                }
                Text(notice.byline).font(.footnote).foregroundStyle(.secondary)
            }
            .padding(.vertical, 2)
        }
        if let tags = card.tagsLine {
            Text(tags).font(.footnote).foregroundStyle(.secondary)
        }
        if let workday = card.workday {
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(workday.title).font(.subheadline.weight(.semibold))
                    Text(workday.line).font(.footnote).foregroundStyle(.secondary)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .accessibilityElement(children: .combine)
                AppSecondaryButton(workday.helpOut) { openWorkday(workday.event) }
            }
        }
    }
}

/// One status line ("Closed until May 3" over "Per Draper Trail Alliance · 2 days ago") in the land manager's band's treatment: closed in
/// red on a red tint behind the closed symbol, open on the quiet fill behind a check, its source muted. One element to VoiceOver.
struct StatusLineBand: View {
    let line: TrailStatusLine

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 10) {
            Image(line.closed ? AppIcon.closed : AppIcon.check)
                .foregroundStyle(line.closed ? AnyShapeStyle(.error) : AnyShapeStyle(.secondary))
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(line.title).font(.subheadline.weight(.semibold))
                if let source = line.source {
                    // The system's secondary label colour, not the hierarchical style, which would be the band's red dimmed.
                    Text(source).font(.footnote).foregroundStyle(Color.secondary)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .foregroundStyle(line.closed ? AnyShapeStyle(.error) : AnyShapeStyle(.primary))
        .padding(.horizontal, 12)
        .padding(.vertical, 10)
        .background(
            line.closed ? AnyShapeStyle(Color.error.opacity(0.12)) : AnyShapeStyle(Color(.secondarySystemFill)),
            in: RoundedRectangle(cornerRadius: 8, style: .continuous),
        )
        .accessibilityElement(children: .combine)
    }
}
