package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.app_name
import io.github.solcott.activitytracker.composeApp.resources.web_document_title
import org.jetbrains.compose.resources.stringResource

/**
 * Names the browser tab after the page [chrome] shows ("Morning ride – Activity Tracker"), or the app alone for a page with no title, so a
 * tab, the history list and a screen reader's page announcement all say where the athlete is. Nothing off the web.
 */
@Composable
fun WebDocumentTitle(chrome: WebChrome) {
    val app = stringResource(Res.string.app_name)
    val page = chrome.page?.title?.takeIf { it.isNotBlank() && it != app }
    val title = if (page == null) app else stringResource(Res.string.web_document_title, page, app)
    SideEffect { setDocumentTitle(title) }
}

/**
 * Names a page that has no [AppTopBar] in the web shell, so its browser tab says where it is ([WebDocumentTitle]): Explore, whose map fills
 * the page. The shell's bar shows no title for it. Nothing elsewhere.
 */
@Composable
fun WebPageTitle(title: String) {
    val chrome = LocalWebChrome.current ?: return
    val page = remember(chrome) { ShellPage() }
    page.title = title
    RegisterShellPage(chrome, page)
}

/** Sets the browser document's title; does nothing where there is no document. */
internal expect fun setDocumentTitle(title: String)
