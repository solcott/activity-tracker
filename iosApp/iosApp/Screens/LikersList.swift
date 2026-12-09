import SwiftUI

/// Who liked or reposted something, under its toggle: progress while they load, why they couldn't with Retry, `empty` when no one
/// has (a list that is only offered with likes passes none), or a row per athlete opening their profile.
struct LikersList: View {
    let list: LikesList
    var empty: Text?
    let open: (ProfileViewBasic) -> Void

    var body: some View {
        ContentStateRows(list.content, errorKind: list.errorKind, retry: { list.eventSink(LikesListEvent.Retry.shared) }) {
            let athletes = list.athletes.elements(as: ProfileViewBasic.self)
            if athletes.isEmpty, let empty {
                empty.foregroundStyle(.secondary)
            } else {
                ForEach(athletes, id: \.did.value) { athlete in
                    PersonRow(athlete, opens: { open(athlete) })
                }
            }
        }
    }
}
