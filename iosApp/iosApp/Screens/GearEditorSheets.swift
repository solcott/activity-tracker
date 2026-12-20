import IosShell
import OrgJetbrainsKotlinxKotlinxIoBytestring
import SwiftUI
import UIKit

/// Which of the gear form's sheets is open.
enum TypeChoice: Identifiable {
    /// The sports the item is for: each category's bare sports.
    case sports
    /// The activity types new activities start with the item for: every type, sub-sports under their sport.
    case defaultFor

    var id: Self { self }
}

/// The gear form's sports or default-for sheet: its list in a stack of its own, for its title and Done. A tap ticks or unticks at once,
/// as the shared sheet does, so Done only closes it.
struct TypeChoiceSheet: View {
    let choice: TypeChoice
    let state: EditGearState
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            list
                .navigationTitle(choice == .sports ? Text(.gearSportsChoose) : Text(.gearDefaultFor))
                .navigationBarTitleDisplayMode(.inline)
                .appToolbar {
                    ToolbarItem(placement: .confirmationAction) { Button(.actionDone) { dismiss() } }
                }
        }
    }

    @ViewBuilder private var list: some View {
        switch choice {
        case .sports:
            TypeChoiceList(
                groups: state.sportGroups.elements(as: SportTypeGroup.self),
                isChosen: { state.isForSport(sport: $0.sport) },
                toggle: { state.eventSink(EditGearEvent.ToggleSport(sport: $0.sport)) })
        case .defaultFor:
            TypeChoiceList(
                groups: state.defaultForGroups.elements(as: SportTypeGroup.self),
                isChosen: { state.isDefaultFor(type: $0) },
                toggle: { state.eventSink(EditGearEvent.ToggleDefault(type: $0)) })
        }
    }
}

/// Activity types by category (`SportTypeGroups`), each with its icon and a checkmark when chosen. A sport with sub-sports under it
/// (`SportTypeRow.nested`) discloses them, collapsed at first as the shared picker's are; its own row still ticks it. The categories fold
/// to a row each, those holding a tick open.
struct TypeChoiceList: View {
    let groups: [SportTypeGroup]
    let isChosen: (KotlinActivityType) -> Bool
    let toggle: (KotlinActivityType) -> Void
    @State private var expanded: Set<String> = []
    @State private var openCategories: Set<SportCategory>

    init(
        groups: [SportTypeGroup], isChosen: @escaping (KotlinActivityType) -> Bool,
        toggle: @escaping (KotlinActivityType) -> Void
    ) {
        self.groups = groups
        self.isChosen = isChosen
        self.toggle = toggle
        let picked = groups.flatMap { $0.types.elements(as: KotlinActivityType.self) }.filter(isChosen)
        _openCategories = State(
            initialValue: Set(
                groups.map(\.category).filter { SportTypeGroups.shared.startsOpen(category: $0, groups: groups, picked: picked) }))
    }

    var body: some View {
        List {
            SportTypeGroupsList(groups: groups, expanded: $expanded, openCategories: $openCategories) { group in
                Text(group.label)
            } row: { type, _ in
                choice(type)
            }
        }
    }

    private func choice(_ type: KotlinActivityType) -> some View {
        let chosen = isChosen(type)
        return AppCheckRow(checked: chosen, spacing: 12) {
            toggle(type)
        } label: {
            SportTypeLabel(type: type)
        }
    }
}

/// The gear form's photo at `size` points (72 by default): the saved photo from its URL, the picked one from its bytes, or the
/// placeholder.
struct GearPhotoView: View {
    let photo: (any GearPhoto)?
    var size: CGFloat = 72
    /// The item's name, which a photo with no description is named by to VoiceOver ("Photo of Tarmac"); nil names it Photo.
    var label: String?

    var body: some View {
        PhotoThumbnail(
            picked: (photo as? GearPhoto.Picked)?.photo.bytes, url: (photo as? GearPhoto.Saved)?.url, size: size,
            shape: RoundedRectangle(cornerRadius: 8)
        ) { placeholder }
        .accessibilityLabel(
            photo == nil
                ? Text(.gearPhoto)
                : Text(
                    PhotoLabels.shared.of(
                        alt: photo?.alt, index: 0, count: 1, subject: label.flatMap { $0.isEmpty ? nil : $0 })))
    }

    private var placeholder: some View {
        Rectangle().fill(Color(.tertiarySystemFill))
    }
}

#if DEBUG
    #Preview("Sports sheet") {
        if let editGear = Samples.editGear["loaded"] {
            TypeChoiceSheet(choice: .sports, state: editGear)
        }
    }

    #Preview("Default-for sheet") {
        if let editGear = Samples.editGear["loaded"] {
            TypeChoiceSheet(choice: .defaultFor, state: editGear)
        }
    }
#endif
