import Testing

@testable import ActivityTracker

/// How SwiftUI's navigation path meets a stack Kotlin owns (ui/ios-native-shell, dev/presenter-host).
struct StackPathTests {
    @Test func theFirstRecordIsTheRootAndTheRestAreThePath() {
        #expect(StackPath.path(for: ["feed"]).isEmpty)
        #expect(StackPath.path(for: ["feed", "activity", "edit"]) == ["activity", "edit"])
    }

    @Test func goingBackOneScreenShortensTheStackByOne() {
        #expect(StackPath.size(afterWriting: ["activity"], over: ["feed", "activity", "edit"]) == 2)
    }

    @Test func goingBackSeveralScreensAtOnceShortensItToWhatIsLeft() {
        #expect(StackPath.size(afterWriting: [], over: ["feed", "activity", "edit"]) == 1)
    }

    @Test func writingThePathThatIsAlreadyThereChangesNothing() {
        #expect(StackPath.size(afterWriting: ["activity"], over: ["feed", "activity"]) == nil)
        #expect(StackPath.size(afterWriting: [], over: ["feed"]) == nil)
    }

    @Test func goingBackFromSettingsBesideAPageClosesThePageToo() {
        // Beside a page the path ends at Settings, while Kotlin holds the page above it: shortening to the profile drops both.
        #expect(StackPath.size(afterWriting: [], over: ["profile", "settings"]) == 1)
    }

    @Test func swiftUINeverOpensAScreen() {
        // A longer path, or one that isn't the start of what Kotlin holds, is ignored: screens open only from Kotlin.
        #expect(StackPath.size(afterWriting: ["activity", "edit"], over: ["feed", "activity"]) == nil)
        #expect(StackPath.size(afterWriting: ["other"], over: ["feed", "activity", "edit"]) == nil)
    }

    @Test func aReplacedPageIsClosedBeforeTheNextOpens() {
        #expect(StackPath.stop(from: ["settings", "account"], to: ["settings", "zones"]) == 1)
        #expect(StackPath.stop(from: ["settings", "account", "leave"], to: ["settings", "zones"]) == 1)
        #expect(StackPath.stop(from: ["activity"], to: ["settings", "zones"]) == 0)
    }

    @Test func onlyOpeningOrOnlyClosingGoesStraightThere() {
        #expect(StackPath.stop(from: ["settings"], to: ["settings", "zones"]) == nil)
        #expect(StackPath.stop(from: ["settings", "zones"], to: ["settings"]) == nil)
        #expect(StackPath.stop(from: ["settings"], to: ["settings"]) == nil)
        #expect(StackPath.stop(from: [], to: ["settings"]) == nil)
    }
}
