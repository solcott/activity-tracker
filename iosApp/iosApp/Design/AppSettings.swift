import UIKit

extension UIApplication {
    /// Opens the app's page in the system's Settings, where its permissions are.
    func openAppSettings() {
        if let url = URL(string: Self.openSettingsURLString) { open(url) }
    }
}
