import Foundation
import SnapshotTesting
import SwiftUI
import Testing
import UIKit

@testable import ActivityTracker

/// How the app's views are compared with their reference images (dev/ios-snapshot-tests).
nonisolated enum Snapshots {
    /// The simulator OS the references under `__Snapshots__` were recorded on. A reference is true for one OS version only: fonts,
    /// materials and control shapes change between releases. Rerecord on a newer one by changing this, deleting the references and
    /// running the tests twice.
    static let recordedOn = (major: 26, minor: 0)

    /// Whether this simulator is the kind the references were recorded on. Suites of snapshot tests are enabled only where it is.
    static var comparesHere: Bool {
        let version = ProcessInfo.processInfo.operatingSystemVersion
        return version.majorVersion == recordedOn.major && version.minorVersion == recordedOn.minor
    }

    static let skipped: Comment =
        "Snapshot references were recorded on iOS 26.0, and compare only there: run the tests on an iOS 26.0 simulator."

    /// An iPhone's width and height in points, for a whole screen.
    static let screen = CGSize(width: 393, height: 852)

    /// The height in points of the screen the references were drawn on (an iPhone 17's) and its home indicator's inset. A snapshot's
    /// window is shorter than the screen, so its bottom inset is what the indicator leaves under it; `KeptSafeArea` keeps the one this
    /// screen leaves on any simulator at least this tall (an iPhone 17, 17 Pro or Pro Max, or an Air).
    static let referenceScreenHeight: CGFloat = 874
    static let homeIndicator: CGFloat = 34

    /// How many draws in a row must be the same for a view to count as settled. Two aren't enough: a system transition that steps once
    /// a draw can start a draw late, so the two draws before it agree (a search field's clear button, dev/ios-snapshot-tests).
    static let settledDraws = 3

    /// The most times a view is drawn waiting for `settledDraws` in a row to agree.
    static let settleDraws = 9
}

extension Snapshotting where Value == UIViewController, Format == UIImage {
    /// The key window's drawing of a controller, as the library's `.image(drawHierarchyInKeyWindow: true)` makes it, drawn again until
    /// `Snapshots.settledDraws` draws in a row are the same (at most `Snapshots.settleDraws`), and compared as the library compares that
    /// strategy's images.
    ///
    /// One draw straight after the view is laid out can catch what the system renders on its own time, half done: the glass and soft
    /// scroll edge under a bar on iOS 26 blur a backdrop the render server captures apart from the draw, and while a full test run keeps
    /// the process busy that backdrop can lag the first draw, so a comparison failed only under a full run's load (dev/ios-snapshot-tests).
    /// A search field's clear button fades and grows in over three or four draws, whatever the time between them and though the view's
    /// layer time stands still: its symbol is a RenderBox layer that steps its appearing once a rendered frame. Under load that start can
    /// come a draw late, so the first two draws both lack the button and agree; a third has to agree too, and by then it has begun.
    /// The draws are synchronous, with a short pause between them and no turn of the run loop, so no other test runs in between and
    /// changes the key window. Two draws agree when their bitmaps hold the same bytes (`DrawnPixels`); nothing is encoded to tell, and
    /// only the last draw's bytes are kept.
    static func settledImage(precision: Float, perceptualPrecision: Float, size: CGSize, traits: UITraitCollection) -> Snapshotting {
        let base = Snapshotting.image(
            drawHierarchyInKeyWindow: true, precision: precision, perceptualPrecision: perceptualPrecision, size: size, traits: traits)
        return Snapshotting(
            pathExtension: base.pathExtension, diffing: base.diffing,
            asyncSnapshot: { controller in
                var last: (image: UIImage, pixels: DrawnPixels?)?
                var agreeing = 0
                for _ in 0..<Snapshots.settleDraws {
                    var drawn: UIImage?
                    base.snapshot(controller).run { drawn = $0 }
                    // A draw the library finishes later (a web view's) isn't one this app has: leave it to the library.
                    guard let image = drawn else { return base.snapshot(controller) }
                    let pixels = DrawnPixels(image)
                    // A draw whose bitmap can't be read never agrees, or two such would pass for a settled view.
                    agreeing = pixels != nil && last?.pixels == pixels ? agreeing + 1 : 1
                    if agreeing == Snapshots.settledDraws { return Async(value: image) }
                    last = (image, pixels)
                    usleep(50_000)
                }
                return last.map { Async(value: $0.image) } ?? base.snapshot(controller)
            })
    }
}

/// A draw's bitmap as it was drawn: its bytes with the size and row length they're laid out by, so that two draws can be told apart
/// without encoding either. A draw whose image has no bitmap to read has none.
private struct DrawnPixels: Equatable {
    let width: Int
    let height: Int
    let bytesPerRow: Int
    let bytes: Data

    init?(_ image: UIImage) {
        guard let cgImage = image.cgImage, let data = cgImage.dataProvider?.data else { return nil }
        width = cgImage.width
        height = cgImage.height
        bytesPerRow = cgImage.bytesPerRow
        bytes = data as Data
    }
}

/// Compares `view`, drawn at `size` in the light and the dark appearance, with its two references. A missing reference is recorded and
/// fails the run that recorded it; one that exists is never rewritten.
///
/// Every pixel must match. What the system renders a little differently on each run is drawn still instead: a spinner
/// (`\.liveSpinners`) and the glass behind a bar's items (`\.liveGlass`), whose backdrop the render server captures apart from the draw,
/// so the capsule behind a bar's button came out a few levels apart, over a few pixels on most runs and over the whole capsule now and
/// then (dev/ios-snapshot-tests).
///
/// The safe area is fixed, never left to when the system passes a change on. The library lays the view out under the window's status
/// bar, then moves it off screen, where it has none; a list under a bar got its new inset only a run-loop turn later, which a slow draw
/// sometimes caught, the whole list then 52 points higher (dev/ios-snapshot-tests). So a navigation stack, which reads its safe area
/// from UIKit, keeps the window's (`KeptSafeArea`): its bar sits under the status bar and its list right below the bar, as on a device.
/// The view's own SwiftUI content takes none (`safeAreaRegions`), so a component in a small frame is drawn whole, where it would be
/// inside a screen, and not pushed down under a status bar it never sits under.
///
/// The key window is never the scene's only visible one while it draws (`CompanionWindow`).
///
/// `animated: false` draws with UIKit's animations off, for a view the system starts animating as it is drawn: the layer's stopped
/// time doesn't hold an animation the system steps a draw at a time, so the image caught it a step in, and which step depended on
/// how fast the process was (the iPad sidebar's dimming of the page beside it, in dark). With animations off there is no step to
/// catch. It is asked for by the snapshot, not set for all: a sheet a screen presents is drawn differently without them.
@MainActor
func assertAppSnapshot(
    of view: some View, size: CGSize = Snapshots.screen, named name: String, pad: Bool = false, animated: Bool = true,
    fileID: StaticString = #fileID, file filePath: StaticString = #filePath, testName: String = #function, line: UInt = #line,
    column: UInt = #column
) {
    let companion = CompanionWindow()
    defer { companion.close() }
    let animations = UIView.areAnimationsEnabled
    if !animated { UIView.setAnimationsEnabled(false) }
    defer { UIView.setAnimationsEnabled(animations) }
    for (style, appearance) in [(UIUserInterfaceStyle.light, "light"), (UIUserInterfaceStyle.dark, "dark")] {
        // Two pixels a point whatever the simulator, so the same references serve any device of the recorded OS. Two show every
        // line a layout draws, at under half the pixels of a phone's three to draw, compare and keep.
        let traits = UITraitCollection { mutable in
            mutable.userInterfaceStyle = style
            mutable.displayScale = 2
            if pad {
                mutable.userInterfaceIdiom = .pad
                mutable.horizontalSizeClass = .regular
                mutable.verticalSizeClass = .regular
            }
        }
        // A spinner draws still: the system's steps on a clock of its own, which the layer's stopped time below doesn't hold. A bar's
        // items sit on no glass: its backdrop is captured apart from the draw. Record's camera button is drawn as on a device with a
        // camera, which a simulator has only on a Mac that has one. The clock is the samples', never the Mac's own time and time zone,
        // unless the view sets another. Its strips open as the app's do.
        let hosting = UIHostingController(
            rootView: view.frame(width: size.width, height: size.height)
                .environment(\.liveSpinners, false)
                .environment(\.liveGlass, false)
                .environment(\.liveCamera, false)
                .environment(\.clock, Samples.clock)
                .disclosureGroupStyle(StripDisclosureStyle()))
        // Time stands still in the view, so whatever animates on the layer's time is drawn at the same point on every run.
        hosting.view.layer.speed = 0
        // A component lays out in its whole frame; a stack inside still reads the kept safe area from UIKit.
        hosting.safeAreaRegions = []
        dismissLeftPresentations()
        assertSnapshot(
            of: KeptSafeArea(hosting),
            // Drawn in the app's window, where lists and materials look as they do on screen; off screen a list's rows draw apart.
            as: .settledImage(precision: 1, perceptualPrecision: 0.98, size: size, traits: traits),
            named: "\(name).\(appearance)", fileID: fileID, file: filePath, testName: testName, line: line, column: column)
    }
}

/// Takes out of the key window what views drawn earlier presented and left in it (their alerts), so that none is there while a view draws.
///
/// The library draws a view under a root controller of its own and drops that controller without dismissing what the view presented,
/// and UIKit puts an alert up a run-loop turn after a view asks for it. So the alert of a screen that shows one lands in the key
/// window after the screen's snapshot and stays for the rest of the run. No image shows it: an image is the drawn view's own
/// hierarchy. But a window with an alert in it has keyboard focus on once the simulator's hardware keyboard has connected, which it
/// does some seconds to a couple of minutes into a test process, and with focus on the system draws the chosen row of the iPad
/// sidebar in the label's colour where it is otherwise tinted. The three sidebar snapshots failed whenever they came after both,
/// about half of the runs that take minutes, and never run alone, which takes ten seconds (dev/ios-snapshot-tests). Taking the
/// alerts out turns focus off again at once.
@MainActor
private func dismissLeftPresentations() {
    let windows = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.flatMap(\.windows).filter(\.isKeyWindow)
    for window in windows {
        for container in window.subviews {
            guard let presenter = controller(in: container, depth: 4)?.presentingViewController else { continue }
            presenter.dismiss(animated: false)
            // The presenter left the window with its snapshot, so the dismissal may leave what it presented where it is.
            if container.superview != nil { container.removeFromSuperview() }
        }
    }
}

/// The controller of `view` or of the first view inside it that has one, looking `depth` levels down.
@MainActor
private func controller(in view: UIView, depth: Int) -> UIViewController? {
    if let controller = view.next as? UIViewController { return controller }
    guard depth > 0 else { return nil }
    for subview in view.subviews {
        if let found = controller(in: subview, depth: depth - 1) { return found }
    }
    return nil
}

/// An empty window shown in the app's scene beside the key window while a snapshot draws, never key, so the key window is never the
/// scene's only visible one.
///
/// Alone in the scene, the key window drew a text field's text differently in the light appearance, the simulator's own, where the
/// snapshot changes nothing but the scale: the field was laid out as at the screen's three pixels a point (an accessibility-size field
/// 41.33 points tall, half a point taller on the two-pixel grid) and its glyphs' edges came out apart. With another window shown, as on
/// a device and through most of a full run (`ActivityDataScrollTests` shows a page in a window of its own for seconds), it is drawn at the
/// snapshot's two. So sign-in, whose field holds a handle, failed run alone and passed in a full run; it now draws the same either way
/// (dev/ios-snapshot-tests).
///
/// Every snapshot shows the same window. A hidden window stays in its scene for a long while, so one made for each snapshot left a
/// full run's process with over 1,300 of them and slowed it, and the two dark iPad sidebar images, which then caught the dimming of
/// the page beside the sidebar a step into its animation, settled a step further on (the page's title at 151 of 255 where the
/// reference had 142): they failed in two of five runs of the whole suite as one process, and whenever they were drawn again late
/// in a run that still made the windows. Those two are since drawn with animations off (`assertAppSnapshot`'s `animated`).
@MainActor
struct CompanionWindow {
    private static var shared: UIWindow?

    private let window: UIWindow?

    init() {
        if Self.shared == nil, let scene = UIApplication.shared.connectedScenes.compactMap({ $0 as? UIWindowScene }).first {
            let window = UIWindow(windowScene: scene)
            window.frame = CGRect(origin: .zero, size: Snapshots.screen)
            window.rootViewController = UIViewController()
            Self.shared = window
        }
        window = Self.shared
        window?.isHidden = false
    }

    func close() {
        window?.isHidden = true
    }
}

/// A controller that gives `child` the key window's safe area wherever its own view is. The library lays a key-window snapshot out at
/// the window's origin, under the status bar, then moves it off screen (10,000 points away) "to avoid safe area influence" and draws.
/// The move takes the safe area away: UIKit moves the stack's bar up at once, but the lists inside its columns get their new insets
/// from SwiftUI a run-loop turn later, which the draw may or may not come after. Here the child's additional insets make up what the
/// move took (UIKit clamps a negative one, so the child can't be given none), so its safe area never changes and nothing waits on a
/// later turn.
final class KeptSafeArea: UIViewController {
    let child: UIViewController

    init(_ child: UIViewController) {
        self.child = child
        super.init(nibName: nil, bundle: nil)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("init(coder:) is not used") }

    override func viewDidLoad() {
        super.viewDidLoad()
        addChild(child)
        child.view.frame = view.bounds
        child.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(child.view)
        child.didMove(toParent: self)
    }

    override func viewSafeAreaInsetsDidChange() {
        super.viewSafeAreaInsetsDidChange()
        keepWindowsSafeArea()
    }

    // Off screen its own insets stay none, so a change to the window's (another size or orientation) comes only with a layout.
    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        keepWindowsSafeArea()
    }

    private func keepWindowsSafeArea() {
        guard let window = view.window else { return }
        // The library sizes the window to the snapshot at the top of the screen, so its bottom inset depends on the simulator's screen:
        // only the part of the home indicator's the window still covers (12 points at 852 tall on an iPhone 17, none on a Pro Max), and
        // none when the window runs past the screen's bottom. The bottom kept is the one the reference screen gives, so a layout that
        // splits the height (segment browse's map over its list) is drawn the same on every simulator.
        var kept = window.safeAreaInsets
        let height = window.bounds.height
        let screen = Snapshots.referenceScreenHeight
        kept.bottom = height > screen ? 0 : max(0, Snapshots.homeIndicator - (screen - height))
        let own = view.safeAreaInsets
        let additional = UIEdgeInsets(
            top: max(0, kept.top - own.top), left: max(0, kept.left - own.left), bottom: max(0, kept.bottom - own.bottom),
            right: max(0, kept.right - own.right))
        // Setting the same insets again would lay the child out again for nothing.
        if child.additionalSafeAreaInsets != additional { child.additionalSafeAreaInsets = additional }
    }
}
