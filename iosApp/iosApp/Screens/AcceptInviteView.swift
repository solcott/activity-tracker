import SwiftUI

/// Joining someone's activity (feed/activity-invites), drawn from the states `AcceptInvitePresenter` publishes: who added the athlete as
/// their `PersonRow`, what joining does in one line with More for what the copy keeps and leaves out, the overlap notice, then the native
/// activity form narrowed to what a copy holds (`ActivityFormSections` with no details: the route and figures, Title and Who sees it, no
/// Photos, Sport, Gear or description), and a failure with Sign in again when that is what failed. Join is the publish bar's one action
/// (`SaveBar(publishes:)`: "Adds your copy" over the activity and who will see it), and Decline a quiet one beside the inviter when the
/// session can decline, both held while either runs. A gone invite says so. What it says is Kotlin's (`AcceptInviteTexts`,
/// `ActivityInvitesTexts`, `AcceptInviteState`), shared with the Compose page.
struct AcceptInviteView: View {
    let state: AcceptInviteState
    @State private var moreOpen = false
    @Environment(\.stats) private var stats

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadActivityInvite, retry: retry) {
            Form {
                RefreshStatusView(state: state.content, errorKind: .LoadActivityInvite, retry: retry).listStatusRow()
                if let invite = state.invite {
                    loaded(invite)
                } else {
                    Section { Text(AcceptInviteTexts.shared.gone) }
                }
            }
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            if state.invite != nil {
                SaveBar(publishes: state) { send(AcceptInviteEvent.Accept.shared) }
            }
        }
        .pageTitle(Text(AcceptInviteTexts.shared.title))
    }

    @ViewBuilder private func loaded(_ invite: InviteView) -> some View {
        Section {
            // Decline beside who added the athlete: the decline is about the invite.
            PersonRow(invite.inviter, badge: state.inviterBadge, activity: AcceptInviteTexts.shared.addedYou) {
                if state.canDecline {
                    AppTextButton(AcceptInviteTexts.shared.decline) { send(AcceptInviteEvent.Decline.shared) }
                        .disabled(state.busy)
                }
            }
        } footer: {
            intro
        }
        if state.overlaps {
            // A decision, so it stays a visible notice rather than folding under More.
            Section { Text(AcceptInviteTexts.shared.overlap) }
        }
        ActivityFormSections(
            title: state.title, titleHint: nil, details: nil, sport: nil as ActivityFormSport<EmptyView>?,
            figures: state.figures(units: stats.units), visibility: state.visibility,
            enabled: !state.busy
        ) {
            if let map = state.routeMap {
                RouteSketch { size in map.sketch(width: size.width, height: size.height, pad: RouteMarkerStyle.sketchPad) }
                    .frame(height: AcceptInviteLayout.routeHeight)
            }
        } more: {
            EmptyView()
        }
        if let error = state.error {
            Section {
                ErrorMessage(error, layout: .row)
                if state.offersSignInAgain {
                    AppSecondaryButton(.actionSignInAgain) { send(AcceptInviteEvent.SignInAgain.shared) }
                }
            }
        }
    }

    /// What joining does in one line, its own sentence, with More adding what the copy keeps and leaves out (DESIGN.md "Explanations").
    private var intro: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(AcceptInviteTexts.shared.introLine)
            if moreOpen {
                Text(AcceptInviteTexts.shared.introMore)
            }
            AppTextButton(AcceptInviteTexts.shared.more(open: moreOpen)) { moreOpen.toggle() }
                .font(.footnote)
        }
        .stripMotion(moreOpen)
    }

    private func retry() {
        send(AcceptInviteEvent.Retry.shared)
    }

    private func send(_ event: any AcceptInviteEvent) {
        state.eventSink(event)
    }
}

/// The route preview's height, as the shared page's line preview.
enum AcceptInviteLayout {
    static let routeHeight: CGFloat = 160
}

#if DEBUG
    #Preview("Join activity") {
        SamplePages(Samples.acceptInvite) { state in NavigationStack { AcceptInviteView(state: state) } }
    }
#endif
