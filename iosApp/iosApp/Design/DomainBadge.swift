import SwiftUI

/// An organization's verified domain beside its name (clubs/trail-stewards, clubs/organization-accounts): "drapertrails.org" after a check icon, or with
/// a class "slco.gov · Government", as a neutral small badge (`MarkBadge`), read as "Verified domain drapertrails.org". The words are Kotlin's `DomainText`, which the shared `DomainBadge` resolves too.
struct DomainBadge: View {
    let domain: String
    var organizationClass: String?

    var body: some View {
        MarkBadge(
            text: DomainText.shared.badge(domain: domain, organizationClass: organizationClass),
            description: DomainText.shared.description(domain: domain, organizationClass: organizationClass),
            icon: .check
        )
    }
}
