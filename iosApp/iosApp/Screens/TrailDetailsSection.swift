import AppCommonApi
import ExportedKotlinPackages
import SwiftUI

/// The Trail details (segments/trail-attributes) on the Segment page: one group under one heading, its rows (`TrailDetailsRows`) under the
/// small headings Kotlin groups them by. Nothing when there are no groups.
struct TrailDetailsSection: View {
    let groups: [TrailDetailGroup]
    /// The section's heading: Trail details, or Section details on a river (`SegmentState.trailTitle`, `PathState.trailTitle`).
    var title: any AppText = TrailTexts.shared.title
    /// "Riders confirmed these in Nov 2026", under the section's title (segments/trail-detail-suggestions).
    var lastConfirmed: (any AppText)?
    /// The space above it, less for the first group under a sign.
    var top: CGFloat = PageRhythm.sectionGap
    /// Opens a row's sheet, for a row that `opens`.
    var open: (String) -> Void = { _ in }

    var body: some View {
        if !groups.isEmpty {
            OpenGroup(top: top) {
                TrailDetailsRows(groups: groups, open: open)
            } heading: {
                if let lastConfirmed {
                    SectionHeader(
                        Text(title),
                        help: {
                            // A plain stack: a Label takes the list row's style, its icon a column of its own.
                            HStack(spacing: 4) {
                                Image(AppIcon.check).accessibilityHidden(true)
                                Text(lastConfirmed)
                            }
                        })
                } else {
                    SectionHeader(title)
                }
            }
        }
    }
}

/// The Trail details' rows under their small headings (Difficulty, Surface & width, Access & season; `TrailTexts.groups`, through the
/// state's `trailGroups`), as one compact table with no hairlines: each row's label leading and what the data says trailing, as the shared
/// pages show them. A Website row is a link the system browser opens, only once `TrailLink` finds an http(s) URL.
struct TrailDetailsRows: View {
    let groups: [TrailDetailGroup]
    /// Opens a row's sheet, for a row that `opens`.
    var open: (String) -> Void = { _ in }
    /// Opens a segment a Trail page row lists as varying.
    var openSegment: (String) -> Void = { _ in }

    var body: some View {
        ForEach(Array(groups.enumerated()), id: \.offset) { index, group in
            Text(group.title)
                .font(.subheadline.weight(.semibold))
                .accessibilityAddTraits(.isHeader)
                .openInsets(top: index == 0 ? 0 : 16, bottom: 4)
            rows(group)
        }
        .openQuiet()
    }

    private func rows(_ group: TrailDetailGroup) -> some View {
        ForEach(Array(group.shownRows.enumerated()), id: \.offset) { _, row in
            // A row that opens keeps a finger's height.
            TrailDetailRow(row: row, open: open).openInsets(vertical: row.opens || row.link != nil ? 11 : 5)
            // On the Trail page, the segments riders changed this detail on (segments/trail-attributes).
            ForEach(row.shownVarying, id: \.uri) { segment in
                Button {
                    openSegment(segment.uri)
                } label: {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(verbatim: segment.name)
                        Text(segment.detail)
                            .font(.footnote).foregroundStyle(.secondary)
                    }
                    .padding(.leading, 16)
                }
                .foregroundStyle(.primary)
            }
        }
    }
}

/// One Trail details row: its label leading and what the data says trailing with where it came from under it (segments/trail-detail-suggestions),
/// a Website row opening its link, and a row a rider may change opening its sheet.
private struct TrailDetailRow: View {
    let row: TrailDetail
    let open: (String) -> Void

    var body: some View {
        // Labels medium weight in the secondary colour, values regular in the primary one, as the shared rows read.
        if let url = TrailLink.url(row.link) {
            LabeledContent {
                Link(destination: url) { Text(row.value) }.foregroundStyle(.tint)
            } label: {
                label
            }
        } else if row.opens, let key = row.key {
            Button {
                open(key)
            } label: {
                // Its own stacked form for a value too long to sit beside its label: LabeledContent's is only as wide as the value, which
                // leaves the mark short of the edge the other rows' marks line up on.
                ViewThatFits(in: .horizontal) {
                    HStack(spacing: 6) {
                        label
                        Spacer(minLength: 12)
                        value(.trailing)
                        DisclosureMark()
                    }
                    HStack(spacing: 6) {
                        VStack(alignment: .leading, spacing: 2) {
                            label
                            value(.leading)
                        }
                        Spacer(minLength: 0)
                        DisclosureMark()
                    }
                }
            }
            .foregroundStyle(.primary)
        } else {
            LabeledContent {
                value(.trailing)
            } label: {
                label
            }
        }
    }

    private var label: some View {
        Text(row.label).fontWeight(.medium).foregroundStyle(.secondary)
    }

    private func value(_ side: HorizontalAlignment) -> some View {
        VStack(alignment: side, spacing: 2) {
            Text(row.value)
                .italic(row.question)
                .foregroundStyle(row.question ? AnyShapeStyle(.secondary) : AnyShapeStyle(.primary))
                .multilineTextAlignment(side == .leading ? .leading : .trailing)
            if let source = row.source {
                if row.community {
                    // A plain stack, not a Label: a Label in LabeledContent's value takes the list row's label style and leaves the
                    // rows after it blank.
                    HStack(spacing: 4) {
                        Image(.people).accessibilityHidden(true)
                        Text(source)
                    }
                    .font(.footnote).foregroundStyle(.secondary)
                } else {
                    Text(source).font(.footnote).foregroundStyle(.secondary)
                }
            }
            if let note = row.note {
                Text(note).font(.footnote.weight(.medium)).foregroundStyle(.secondary)
            }
        }
    }
}

/// Which links a Website row may open: an absolute http or https URL with a host, checked again on the device though Kotlin and the
/// AppView checked it, so a row never opens another scheme.
enum TrailLink {
    static func url(_ text: String?) -> URL? {
        guard let text, let url = URL(string: text), let scheme = url.scheme?.lowercased(),
            scheme == "https" || scheme == "http", url.host?.isEmpty == false
        else { return nil }
        return url
    }
}
