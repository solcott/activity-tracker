import Testing

@testable import ActivityTracker

/// A page's name moves to the bar only once its headline has scrolled away (ui/card-pages).
struct HeadlineTitleTests {
    /// Under a 100-point bar, a headline 80 points tall at the content's top.
    @Test func theTitleShowsOnlyOnceTheWholeHeadlineIsUnderTheBar() {
        #expect(!HeadlineTitle.gone(headlineBottom: 80, offset: -100, topInset: 100), "at rest")
        #expect(!HeadlineTitle.gone(headlineBottom: 80, offset: -60, topInset: 100), "half under the bar")
        #expect(HeadlineTitle.gone(headlineBottom: 80, offset: -20, topInset: 100), "wholly under it")
        #expect(HeadlineTitle.gone(headlineBottom: 80, offset: 300, topInset: 100), "far below")
    }

    @Test func anUnmeasuredHeadlineKeepsTheBarUntitled() {
        #expect(!HeadlineTitle.gone(headlineBottom: 0, offset: 300, topInset: 100))
    }
}
