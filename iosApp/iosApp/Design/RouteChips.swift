import SwiftUI

/// A route's grade in a list (climbing/route-records, DESIGN.md "Grade chip"), as the shared `GradeChip`: a small chip in the crag sign's
/// colours, cream on rust, the grade as written, or a dash without one. VoiceOver reads it as "Grade 5.11c" (`RouteTexts.gradeSpoken`).
struct GradeChip: View {
    let grade: String?

    var body: some View {
        let style = PlaceSignStyle.crag
        Text(RouteTexts.shared.gradeChip(grade: grade))
            .font(.caption.weight(.semibold))
            .lineLimit(1)
            .foregroundStyle(style.ink)
            .padding(.horizontal, 6)
            .padding(.vertical, 3)
            .frame(minWidth: 44)
            .background(style.panel, in: RoundedRectangle(cornerRadius: 4, style: .continuous))
            .fixedSize()
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text(RouteTexts.shared.gradeSpoken(grade: grade)))
    }
}

/// A tick's result (climbing/route-ticks, DESIGN.md "Result chip"), as the shared `ResultChip`: an outlined chip in ink, never coloured,
/// a send (`RouteTexts.isSend`) with a dark 1.5-point outline and anything else a light hairline. A boulder problem's redpoint reads as
/// Send.
struct ResultChip: View {
    let result: String
    var boulder = false

    var body: some View {
        let send = RouteTexts.shared.isSend(result: result)
        Text(RouteTexts.shared.result(result: result, boulder: boulder))
            .font(.caption)
            .lineLimit(1)
            .foregroundStyle(send ? Color.primary : Color.secondary)
            .padding(.horizontal, 8)
            .padding(.vertical, 3)
            .overlay {
                RoundedRectangle(cornerRadius: 4, style: .continuous)
                    .strokeBorder(send ? Color.primary : Color(.separator), lineWidth: send ? 1.5 : 1)
            }
            .fixedSize()
    }
}
