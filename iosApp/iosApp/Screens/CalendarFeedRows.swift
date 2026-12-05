import IosShell
import SwiftUI
import UIKit

/// A club's Calendar feed in its Settings → Clubs strip (clubs/club-events "Calendar feed settings"), as the shared `CalendarFeedRow`: a
/// row that fetches and shows the club's private feed URL, selectable, with Copy and Reset, which asks first since old subscriptions stop.
/// It sends its own `CalendarFeedEvent`s, so the page that places it handles none.
struct CalendarFeedRows: View {
    let feeds: CalendarFeedFields
    let club: String
    @State private var copied = false

    var body: some View {
        let texts = CalendarFeedTexts.shared
        Button {
            feeds.eventSink(CalendarFeedEvent.Toggle(club: club))
        } label: {
            HStack {
                Text(texts.title)
                Spacer()
                Image(.chevron)
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(.tertiary)
                    .rotationEffect(.degrees(feeds.isOpen(club: club) ? 90 : 0))
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .onChange(of: feeds.url) { copied = false }
        .alert(
            Text(texts.resetTitle),
            isPresented: .shown(feeds.confirmingReset && feeds.isOpen(club: club)) {
                feeds.eventSink(CalendarFeedEvent.ConfirmReset(yes: false))
            }
        ) {
            Button(role: .destructive) {
                feeds.eventSink(CalendarFeedEvent.ConfirmReset(yes: true))
            } label: {
                Text(texts.reset)
            }
            Button(.actionCancel, role: .cancel) {}
        } message: {
            Text(texts.resetBody)
        }
        if feeds.isOpen(club: club) {
            if let error = feeds.error {
                ErrorMessage(error, layout: .row) { feeds.eventSink(CalendarFeedEvent.Retry.shared) }
            }
            if let url = feeds.url {
                Text(verbatim: url).font(.footnote).foregroundStyle(.secondary).textSelection(.enabled)
            }
            if feeds.loading {
                AppProgress()
            }
            HStack(spacing: 8) {
                AppSecondaryButton(texts.copy, small: true) {
                    UIPasteboard.general.string = feeds.url
                    copied = true
                }
                .disabled(!feeds.canAct)
                Button(role: .destructive) {
                    feeds.eventSink(CalendarFeedEvent.AskReset.shared)
                } label: {
                    Text(texts.reset)
                }
                .buttonStyle(.bordered)
                .disabled(!feeds.canAct)
            }
            .buttonStyle(.borderless)
            if copied {
                Text(texts.copied).font(.footnote)
            }
        }
    }
}
