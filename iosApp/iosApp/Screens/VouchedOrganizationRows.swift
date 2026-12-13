import SwiftUI

/// An organization's members tab (clubs/delegated-verification): the organizations it verifies, each a row with its picture, name and
/// "@handle · Team" opening its page (`open`, with whether it is a club), a page at a time, as one section of rows or one under each relation's heading when they're mixed, as the
/// shared `vouchedOrganizations` lays them out. What each row says is Kotlin's (`VouchTexts.memberName`, `memberLine`).
struct VouchedOrganizationRows: View {
    let members: KotlinPagedState
    let retry: () -> Void
    let loadMore: () -> Void
    let open: (String, Bool) -> Void

    var body: some View {
        let items = members.items.compactMap { $0 as? VouchedOrganization }
        return PagedRows(
            members, items: items, errorKind: .LoadVouched,
            id: { $0.organization.did.value }, retry: retry, loadMore: loadMore, rows: true,
            heading: { VouchTexts.shared.memberHeading(members: items, index: Int32($0)) }
        ) { member in
            let org = member.organization
            let name = VouchTexts.shared.memberName(member: member)
            AppItemRow(
                Text(verbatim: name), lines: [Text(VouchTexts.shared.memberLine(member: member))],
                opens: { open(org.did.value, member.isClub) }
            ) {
                ClubAvatar(did: org.did.value, name: name, avatar: org.avatar)
            } trailing: {
                EmptyView()
            }
        } empty: {
            EmptyMessage(VouchTexts.shared.membersEmpty)
        }
    }
}
