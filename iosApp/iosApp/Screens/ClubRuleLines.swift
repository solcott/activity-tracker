import SwiftUI

/// A club rule's numbered heading over its text, as the club page's Rules card and Manage club's rules strip both list it (words
/// `ClubPageTexts`').
struct ClubRuleLines: View {
    let rule: ClubRuleView
    let index: Int

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(ClubPageTexts.shared.ruleHeading(index: Int32(index), title: rule.title)).font(.subheadline.weight(.semibold))
            Text(rule.text).foregroundStyle(.secondary)
        }
    }
}
