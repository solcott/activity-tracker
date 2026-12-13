import SwiftUI
import UIKit

extension View {
    /// What the back button of the page pushed over this one says (`title`; nil leaves the system's choice, this page's title or
    /// "Back"), as UIKit's `navigationItem.backButtonTitle` does: a crag's page and its routes give the crag's name to the route page
    /// over them (climbing/route-records), whose back button stays the stack's own, with its edge swipe and iOS 26's swipe from anywhere.
    /// SwiftUI has no modifier for it, so a hidden controller sets it on the stack's controller for this page.
    func backButtonTitle(_ title: String?) -> some View {
        background(BackButtonTitleSetter(title: title).frame(width: 0, height: 0).accessibilityHidden(true))
    }
}

private struct BackButtonTitleSetter: UIViewControllerRepresentable {
    let title: String?

    func makeUIViewController(context: Context) -> Controller { Controller() }

    func updateUIViewController(_ controller: Controller, context: Context) {
        controller.title = title
        controller.apply()
    }

    final class Controller: UIViewController {
        override var title: String? {
            didSet { apply() }
        }

        override func didMove(toParent parent: UIViewController?) {
            super.didMove(toParent: parent)
            apply()
        }

        override func viewWillAppear(_ animated: Bool) {
            super.viewWillAppear(animated)
            apply()
        }

        /// The page's own controller: the ancestor a navigation controller holds directly.
        private var page: UIViewController? {
            var controller: UIViewController? = self
            while let current = controller {
                if current.parent is UINavigationController { return current }
                controller = current.parent
            }
            return nil
        }

        func apply() {
            guard let page, page.navigationItem.backButtonTitle != title else { return }
            page.navigationItem.backButtonTitle = title
        }
    }
}
