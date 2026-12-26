import SwiftUI

extension AttributedString {
    /// [text] with [part] set apart by [attributes], wherever the language puts it; as it is when it doesn't hold it.
    init(_ text: String, emphasizing part: String, _ attributes: AttributeContainer) {
        self.init(text)
        if let range = range(of: part) { self[range].mergeAttributes(attributes) }
    }
}
