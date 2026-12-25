import SwiftUI

/// A line a labeled subject shows above its content (moderation/labels): Kotlin's `NoticeText` in a small rounded chip, red for an error
/// (a takedown). It wraps rather than truncating, since a takedown's notice is a sentence, longer than a phone is wide. The activity card,
/// the activity page, the profile and a comment all show their notices with it.
struct NoticeChip: View {
    let notice: NoticeText

    var body: some View {
        Text(notice.text)
            .font(.caption)
            .fixedSize(horizontal: false, vertical: true)
            .padding(.horizontal, 8)
            .padding(.vertical, 4)
            .foregroundStyle(notice.isError ? Color.error : Color.primary)
            .background(
                notice.isError ? Color.error.opacity(0.15) : Color(.secondarySystemFill),
                in: RoundedRectangle(cornerRadius: 8, style: .continuous))
    }
}

/// Every notice a labeled subject shows, a chip each, in whatever stack they are put in.
struct NoticeChips: View {
    let notices: [NoticeText]

    var body: some View {
        ForEach(Array(notices.enumerated()), id: \.offset) { _, notice in
            NoticeChip(notice: notice)
        }
    }
}
