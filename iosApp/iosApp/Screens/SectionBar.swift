import SwiftUI

/// A page's section bar (DESIGN.md "Section bar"), pinned under the bar: where the section in view is ("Section 2 of 9") over its name,
/// and Sections, opening a menu of every section with the one in view checked; choosing one runs `select` with its index. A hairline
/// parts it from content scrolled under it. It replaces a row of chips, which scrolled off the edge and read as filters. Its words are
/// Kotlin's (`LogbookTexts.place`, `LogbookTexts.sections`), as the shared bar's are.
struct SectionBar: View {
    let labels: [any AppText]
    let selected: Int?
    var scrolledUnder = true
    let select: (Int) -> Void

    var body: some View {
        if !labels.isEmpty {
            let shown = min(max(selected ?? 0, 0), labels.count - 1)
            VStack(spacing: 0) {
                HStack(spacing: 8) {
                    VStack(alignment: .leading, spacing: 1) {
                        Text(LogbookTexts.shared.place(index: Int32(shown), count: Int32(labels.count)))
                            .font(.caption).foregroundStyle(.secondary)
                        Text(labels[shown]).font(.headline).lineLimit(1)
                    }
                    .accessibilityElement(children: .combine)
                    Spacer(minLength: 0)
                    Menu {
                        // An inline picker, so the section in view carries the system's checkmark.
                        Picker(selection: Binding(get: { shown }, set: { select($0) })) {
                            ForEach(labels.indices, id: \.self) { index in
                                Text(labels[index]).tag(index)
                            }
                        } label: {
                            Text(LogbookTexts.shared.sections)
                        }
                        .pickerStyle(.inline)
                    } label: {
                        HStack(spacing: 4) {
                            Text(LogbookTexts.shared.sections)
                            Image(.chevronDown).imageScale(.small)
                        }
                        .font(.subheadline.weight(.semibold))
                    }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 8)
                if scrolledUnder {
                    Divider()
                }
            }
            .background(.bar)
        }
    }
}

/// Which section a page's section bar names (`SectionBar`): the first of its sections on screen, following the scroll, except the one
/// the athlete just chose from the bar or a story item, which it names until they scroll themselves, since a section near the end can't
/// scroll to the top and the sections above it may still show under the bar. The activity page and All data both follow it, by key.
struct SectionFollow: Equatable {
    /// The sections with a row on screen, by key.
    private(set) var visible: Set<String> = []
    /// The section last chosen, by key, until the reader scrolls.
    private(set) var chosen: String?

    /// A section's row came on screen, or left it.
    mutating func seen(_ key: String, _ onScreen: Bool) {
        if onScreen { visible.insert(key) } else { visible.remove(key) }
    }

    /// The athlete chose the section `key` names: the bar names it while the page scrolls there and after.
    mutating func choose(_ key: String) {
        chosen = key
    }

    /// The list's scroll phase changed: once the reader scrolls themselves, the bar follows the scroll again.
    mutating func scrollPhase(_ phase: ScrollPhase) {
        if phase == .interacting { chosen = nil }
    }

    /// Whether the section `key` names has a row on screen.
    func shows(_ key: String) -> Bool {
        visible.contains(key)
    }

    /// The index in `keys` of the section the bar names: the chosen one while it is among them, else the first on screen; nil for none.
    func selected(in keys: [String]) -> Int? {
        if let chosen, let index = keys.firstIndex(of: chosen) { return index }
        return keys.firstIndex { visible.contains($0) }
    }
}
