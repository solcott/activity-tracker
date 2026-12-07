import SwiftUI

/// A club's verified domain beside its name (clubs/trail-stewards): "drapertrails.org" after a check icon, as a neutral small badge (`MarkBadge`), read
/// as "Verified domain drapertrails.org". The words are Kotlin's `DomainText`, which the shared `DomainBadge` resolves too.
struct DomainBadge: View {
    let domain: String

    var body: some View {
        MarkBadge(text: DomainText.shared.badge(domain: domain), description: DomainText.shared.description(domain: domain), icon: .check)
    }
}
