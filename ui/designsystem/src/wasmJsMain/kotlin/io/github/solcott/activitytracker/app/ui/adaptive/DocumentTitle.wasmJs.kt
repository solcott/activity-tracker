package io.github.solcott.activitytracker.app.ui.adaptive

import kotlinx.browser.document

internal actual fun setDocumentTitle(title: String) {
    document.title = title
}
