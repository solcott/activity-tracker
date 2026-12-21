import SwiftUI

/// The accounts the sign-in field suggests (auth/handle-typeahead, design D7), in the promises' place over the field: this device's
/// accounts, then Activity Tracker's matches, then Bluesky's while its search is on, each a row of avatar, name and handle that signs
/// in when tapped; the device's rows have a × that forgets them. One muted line says when it is still looking, couldn't ask or found
/// no one, and the last row offers Bluesky's search, explains what it sends before it is turned on, and turns it off again.
struct HandleSuggestionsCard: View {
    let suggestions: HandleSuggestions

    private var texts: HandleSuggestionTexts { HandleSuggestionTexts.shared }

    var body: some View {
        AppCard {
            VStack(alignment: .leading, spacing: 0) {
                let device = suggestions.device.elements(as: HandleSuggestion.self)
                let appView = suggestions.appView.elements(as: HandleSuggestion.self)
                let bluesky = suggestions.bluesky.elements(as: HandleSuggestion.self)
                group(device, heading: texts.device)
                // Named only when the device's own come first, so a lone group needs no heading.
                group(appView, heading: device.isEmpty ? nil : texts.appView)
                group(bluesky, heading: texts.bluesky)
                if let line = texts.status(status: suggestions.status) {
                    HStack(spacing: 8) {
                        if suggestions.status == .Loading {
                            AppProgress().controlSize(.small)
                        }
                        Text(line)
                    }
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .padding(.vertical, 8)
                }
                offer
            }
        }
    }

    @ViewBuilder private func group(_ rows: [HandleSuggestion], heading: (any AppText)?) -> some View {
        if !rows.isEmpty {
            if let heading {
                Text(heading)
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(.secondary)
                    .padding(.top, 8)
                    .padding(.bottom, 4)
                    .accessibilityAddTraits(.isHeader)
            }
            ForEach(rows, id: \.did) { row in
                HandleSuggestionRow(row: row, texts: texts) { suggestions.eventSink($0) }
            }
        }
    }

    @ViewBuilder private var offer: some View {
        switch suggestions.offer {
        case .Offer:
            AppTextButton(texts.offer) { suggestions.eventSink(HandleSuggestionsEvent.OfferBluesky.shared) }
                .leadingAligned()
                .padding(.top, 4)
        case .Explaining:
            VStack(alignment: .leading, spacing: 12) {
                Text(texts.offerExplain)
                    .font(.subheadline)
                    .fixedSize(horizontal: false, vertical: true)
                HStack(spacing: 12) {
                    AppSecondaryButton(texts.searchBluesky, small: true) {
                        suggestions.eventSink(HandleSuggestionsEvent.SearchBluesky.shared)
                    }
                    AppTextButton(texts.notNow) { suggestions.eventSink(HandleSuggestionsEvent.NotNow.shared) }
                }
            }
            .padding(.top, 8)
        case .On:
            HStack(spacing: 8) {
                Text(texts.blueskyOn)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .frame(maxWidth: .infinity, alignment: .leading)
                AppTextButton(texts.turnOff) { suggestions.eventSink(HandleSuggestionsEvent.TurnOffBluesky.shared) }
            }
            .padding(.top, 4)
        default:
            EmptyView()
        }
    }
}

/// One suggested account: tapping it signs in as it, and a remembered one's × forgets it on this device.
private struct HandleSuggestionRow: View {
    let row: HandleSuggestion
    let texts: HandleSuggestionTexts
    let send: (any HandleSuggestionsEvent) -> Void

    var body: some View {
        HStack(spacing: 12) {
            Button {
                send(HandleSuggestionsEvent.Pick(handle: row.handle))
            } label: {
                HStack(spacing: 12) {
                    Avatar(url: row.avatarUrl, name: row.title, size: 40)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(verbatim: row.title)
                            .font(.body.weight(.semibold))
                            .foregroundStyle(.primary)
                        if row.title != row.handle {
                            Text(verbatim: row.handle)
                                .font(.subheadline)
                                .foregroundStyle(.secondary)
                        }
                    }
                    .lineLimit(1)
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .contextMenu {
                if row.forgettable {
                    Button(role: .destructive) {
                        send(HandleSuggestionsEvent.Forget(did: row.did))
                    } label: {
                        Label {
                            Text(texts.forget(row: row))
                        } icon: {
                            Image(AppIcon.close)
                        }
                    }
                }
            }
            if row.forgettable {
                AppIconButton(.close, label: texts.forget(row: row)) { send(HandleSuggestionsEvent.Forget(did: row.did)) }
            }
        }
        .padding(.vertical, 6)
    }
}
