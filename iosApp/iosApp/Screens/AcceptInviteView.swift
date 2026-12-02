import SwiftUI

/// Joining someone's activity (feed/activity-invites), drawn from the states `AcceptInvitePresenter` publishes: who added the athlete as
/// their `PersonRow`, what joining does in one line with More for what the copy keeps and leaves out, the overlap notice, then the native
/// activity form narrowed to what a copy holds (`ActivityFormSections` with no details: the route and figures, Title and Who sees it, no
/// Photos, Sport, Gear or description), a failure with Sign in again when that is what failed, Join as the one prominent action and
/// Decline as a quiet one when the session can decline, all held while either runs. A gone invite says so. What it says is Kotlin's
/// (`AcceptInviteTexts`, `ActivityInvitesTexts`, `AcceptInviteState`), shared with the Compose page.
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
        .pageTitle(Text(AcceptInviteTexts.shared.title))
    }

    @ViewBuilder private func loaded(_ invite: InviteView) -> some View {
        Section {
            PersonRow(invite.inviter, badge: state.inviterBadge, activity: AcceptInviteTexts.shared.addedYou)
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
        Section {
            VStack(spacing: 8) {
                AppButton(AcceptInviteTexts.shared.accept(accepting: state.accepting), wide: true) { send(AcceptInviteEvent.Accept.shared) }
                if state.canDecline {
                    AppTextButton(AcceptInviteTexts.shared.decline) { send(AcceptInviteEvent.Decline.shared) }
                }
            }
            .disabled(state.busy)
            .frame(maxWidth: .infinity)
            .listStatusRow()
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
