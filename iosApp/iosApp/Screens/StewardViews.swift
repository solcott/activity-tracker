import SwiftUI

// A trail organization's word on the native Trail and Segment pages (segments/trail-updates), as the shared pages draw it: the steward
// line under the name, and what it adds to the Conditions card. What each says is Kotlin's (`TrailStewardTexts`, `StewardLine`,
// `StewardCard`).

/// "Looked after by Draper Trail Alliance" (or a land manager's "Managed by Salt Lake County") with the organization's avatar and domain badge;
/// one element to VoiceOver, opening the club.
struct StewardLineView: View {
    let line: StewardLine
    let open: (String) -> Void
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        Button {
            open(line.club)
        } label: {
            // At accessibility sizes the domain goes under the words, where it fits whole rather than breaking inside its name.
            let large = typeSize.isAccessibilitySize
            let layout = large ? AnyLayout(VStackLayout(alignment: .leading, spacing: 8)) : AnyLayout(HStackLayout(spacing: 8))
            layout {
                HStack(spacing: 8) {
                    ClubAvatar(did: line.club, name: line.name, avatar: line.avatar, size: 24)
                    Text(line.text).font(.subheadline).foregroundStyle(.primary)
                }
                if let domain = line.domain {
                    DomainBadge(domain: domain, organizationClass: line.organizationClass)
                }
            }
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(line.spoken))
        .accessibilityAddTraits(.isButton)
    }
}

/// Who manages, runs races on and looks after a place, as a group of their own under its sign: a line each, nothing with none.
struct StewardLines: View {
    let lines: [StewardLine]
    let top: CGFloat
    let open: (String) -> Void

    var body: some View {
        if !lines.isEmpty {
            OpenGroup(top: top) {
                ForEach(lines, id: \.club) { line in
                    // The last keeps no room of its own under it, which the next group's gap is.
                    StewardLineView(line: line, open: open).openInsets(top: 8, bottom: line.club == lines.last?.club ? 0 : 8).openQuiet()
                }
            }
        }
    }
}

/// What a steward adds to a Conditions section, as its first rows: its status lines as bands (the stricter first when a land manager
/// disagrees), its notice with photos and byline, the tags it reported, and the next work day with Help out (bordered) opening the event.
struct StewardCardRows: View {
    let card: StewardCard
    let openWorkday: (String) -> Void
    /// Whether these rows lead a place page's map sheet (`mapSheetLead()`), marked row by row since a mark on their `Section` folds it.
    var lead = false

    var body: some View {
        ForEach(Array(card.shownLines.enumerated()), id: \.offset) { _, line in
            StatusLineBand(line: line)
                .leadUnless(!lead)
                .openInsets(vertical: 6)
                .openQuiet()
        }
        if let notice = card.notice {
            VStack(alignment: .leading, spacing: 6) {
                Text(verbatim: notice.text).font(.subheadline)
                let photos = notice.shownPhotos
                if !photos.isEmpty {
                    TrailPhotoStrip(photos: photos, more: nil, size: 72)
                }
                Text(notice.byline).font(.footnote).foregroundStyle(.secondary)
            }
            .padding(.vertical, 2)
            .leadUnless(!lead)
        }
        if let tags = card.tagsLine {
            Text(tags).font(.footnote).foregroundStyle(.secondary).leadUnless(!lead)
        }
        if let workday = card.workday {
            AppItemRow(
                Text(workday.title).font(.subheadline.weight(.semibold)), lines: [Text(workday.line)],
                leading: { EmptyView() }, trailing: { AppSecondaryButton(workday.helpOut) { openWorkday(workday.event) } }
            )
            .leadUnless(!lead)
        }
    }
}

/// One status line ("Closed until May 3" over "Per Draper Trail Alliance · 2 days ago") in the land manager's band's treatment: closed in
/// red on a red tint behind the closed symbol, open on the quiet fill behind a check, its source muted. One element to VoiceOver.
struct StatusLineBand: View {
    let line: TrailStatusLine

    var body: some View {
        StatusBand(closed: line.closed, title: line.title, detail: line.source, detailTinted: false)
    }
}
