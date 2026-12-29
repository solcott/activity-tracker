import SwiftUI
import Testing

@testable import ActivityTracker

/// Record in each of its sample states (record/record-screen-layout, record/gps-recording, dev/ios-snapshot-tests): each phase and GPS
/// state with the sheet at its middle height (on a segment and one just done too), the sheet pulled down and up (with the Segments group), location refused, a run in miles, the Save step's whole form,
/// and the middle height at an accessibility text size. The sheet is drawn in place, since a snapshot can't show a presented one.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct RecordSnapshotTests {
    nonisolated private static let samples = [
        "loaded", "searching", "recording", "weak", "lost", "laps", "photoTaken", "paused", "recovered", "saveFailed", "finishing",
        "saveStep", "onSegment", "segments", "heartRate", "heartConnecting", "heartLost", "heartNoZones", "sensorsOpen", "segmentDone",
    ]
    nonisolated private static let variants = [
        "noPermission", "locationRefused", "saving", "finishFailed", "permissionsSignInAgain", "run", "photosFull", "saveStepNewStrap",
        "onSegmentFirstTime",
    ]

    private static let tall = CGSize(width: 393, height: 1_500)

    private func screen(_ state: RecordState, sheet: RecordSheetHeight = .middle) -> some View {
        NavigationStack { RecordView(state: state, sheet: sheet) }
    }

    @Test(arguments: samples + variants)
    func record(sample: String) throws {
        let state = try #require(Samples.record[sample] ?? Samples.recordVariants[sample])
        assertAppSnapshot(of: screen(state), named: sample)
    }

    @Test(arguments: [RecordSheetHeight.down, .up])
    func sheetHeights(height: RecordSheetHeight) throws {
        let state = try #require(Samples.record[height == .up ? "laps" : "recording"])
        assertAppSnapshot(of: screen(state, sheet: height), named: "\(height)")
    }

    /// Pulled up on a segment: the Segments group with the live card and those done (record/live-segments).
    @Test func segmentsPulledUp() throws {
        let state = try #require(Samples.record["segments"])
        assertAppSnapshot(of: screen(state, sheet: .up), size: Self.tall, named: "segmentsUp")
    }

    /// Pulled up with a strap: the Heart rate tile in Max speed's place and the zones card, then the card without zones (record/sensors).
    @Test(arguments: ["heartRate", "heartNoZones"])
    func heartPulledUp(sample: String) throws {
        let state = try #require(Samples.record[sample])
        assertAppSnapshot(of: screen(state, sheet: .up), size: Self.tall, named: "\(sample)Up")
    }

    @Test func runInMiles() throws {
        let state = try #require(Samples.recordVariants["run"])
        assertAppSnapshot(
            of: screen(state).environment(\.stats, Stats(units: .Imperial)), named: "imperial")
    }

    @Test func wholeSaveStep() throws {
        let state = try #require(Samples.record["saveStep"])
        assertAppSnapshot(of: screen(state), size: Self.tall, named: "saveStepTall")
    }

    @Test func accessibilitySize() throws {
        let state = try #require(Samples.record["recording"])
        assertAppSnapshot(
            of: screen(state).environment(\.dynamicTypeSize, .accessibility2), named: "accessibility")
    }

    /// The largest text of all, pulled up while recording and paused: every control keeps its label on one line, and the tiles, zones,
    /// segments and laps read whole.
    @Test(arguments: ["heartRate", "segments", "laps"])
    func largestText(sample: String) throws {
        let state = try #require(Samples.record[sample])
        assertAppSnapshot(
            of: screen(state, sheet: .up).environment(\.dynamicTypeSize, .accessibility5), size: CGSize(width: 393, height: 852),
            named: "\(sample)Largest")
    }

    /// The groups of the sheet pulled up, whole at a large text.
    @Test(arguments: ["heartRate", "segments", "laps"])
    func sheetContentsAtLargeText(sample: String) throws {
        let state = try #require(Samples.record[sample])
        assertAppSnapshot(
            of: RecordSheet(state: state, height: .up, perform: { _ in }).background(Color(.systemBackground))
                .environment(\.dynamicTypeSize, .accessibility2), size: CGSize(width: 393, height: 1_700), named: "\(sample)Contents")
    }

    @Test(arguments: ["paused", "segmentDone", "onSegment"])
    func middleHeightAtLargestText(sample: String) throws {
        let state = try #require(Samples.record[sample])
        assertAppSnapshot(of: screen(state).environment(\.dynamicTypeSize, .accessibility5), named: "\(sample)Middle")
    }

    @Test func theSuiteCoversEverySample() {
        #expect(Set(Samples.record.keys) == Set(Self.samples))
        #expect(Set(Samples.recordVariants.keys) == Set(Self.variants))
    }
}

/// A photo the camera took is handed to the photo compression as a picked one is (record/record-screen-layout, Photos can be taken
/// while recording): what reaches the recording is the compressed photo, and bytes that aren't a picture send nothing.
@MainActor
struct RecordCameraTests {
    @Test func aTakenPhotoIsCompressedBeforeItIsSent() async throws {
        let image = UIGraphicsImageRenderer(size: CGSize(width: 40, height: 30)).image { context in
            UIColor.systemTeal.setFill()
            context.fill(CGRect(x: 0, y: 0, width: 40, height: 30))
        }
        let jpeg = try #require(image.jpegData(compressionQuality: 0.9))
        var sent: [PickedPhoto] = []
        await RecordCamera.handOff(jpeg) { sent.append($0) }
        let photo = try #require(sent.first)
        #expect(photo.mimeType == "image/webp")
        #expect(photo.width > 0 && photo.height > 0)
    }

    @Test func bytesThatArentAPictureSendNothing() async {
        var sent = 0
        await RecordCamera.handOff(Data([1, 2, 3])) { _ in sent += 1 }
        #expect(sent == 0)
    }
}
