package io.github.solcott.activitytracker.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

/** The app the journeys drive: androidApp's applicationId. */
internal const val PACKAGE_NAME = "io.github.solcott.activitytracker"

/** Opens the app, signs in when it opens signed out, and waits for the feed. */
internal fun MacrobenchmarkScope.startToFeed() {
    pressHome()
    startActivityAndWait()
    // A session restores before the first frame settles; until then neither the feed nor sign-in shows.
    val deadline = System.currentTimeMillis() + LONG_WAIT_MS
    while (!device.hasObject(SIGNED_IN) && System.currentTimeMillis() < deadline) {
        if (device.hasObject(SIGN_IN)) signIn() else device.wait(Until.hasObject(SIGNED_IN), SHORT_WAIT_MS)
    }
    checkNotNull(device.findObject(SIGNED_IN)) { "The feed never appeared" }
    checkNotNull(device.wait(Until.findObject(ACTIVITY_CARD), LONG_WAIT_MS)) { "The feed shows no activity" }
    device.waitForIdle()
}

/** Flings the feed down and back up, so its items compose, recycle and draw their maps and charts. */
internal fun MacrobenchmarkScope.scrollFeed() {
    val list = feedList()
    list.setGestureMargin(device.displayWidth / GESTURE_MARGIN_DIVISOR)
    repeat(FLINGS) {
        list.fling(Direction.DOWN)
        device.waitForIdle()
    }
    repeat(FLINGS) {
        list.fling(Direction.UP)
        device.waitForIdle()
    }
}

/** Opens the first activity in the feed, waits for its page to settle, and goes back to the feed. */
internal fun MacrobenchmarkScope.openActivity() {
    checkNotNull(device.findObject(ACTIVITY_CARD)) { "No activity in the feed" }.click()
    checkNotNull(device.wait(Until.findObject(BACK), LONG_WAIT_MS)) { "The activity's page never opened" }
    device.waitForIdle()
    device.pressBack()
    check(device.wait(Until.gone(BACK), LONG_WAIT_MS) == true) { "Back didn't return to the feed" }
}

/** The feed's list: the app's tallest scrollable node (the filter chips above it scroll sideways). */
private fun MacrobenchmarkScope.feedList(): UiObject2 =
    checkNotNull(device.findObjects(By.scrollable(true).pkg(PACKAGE_NAME)).maxByOrNull { it.visibleBounds.height() }) { "No feed list" }

/**
 * Signs in as the instrumentation's `accountHandle` with `accountPassword` (build.gradle.kts): the handle in the app, then the account's
 * server's sign-in and consent pages in the browser, which hands the app the OAuth redirect.
 */
private fun MacrobenchmarkScope.signIn() {
    val args = InstrumentationRegistry.getArguments()
    val handle = checkNotNull(args.getString("accountHandle")) { "No accountHandle argument" }
    val password = checkNotNull(args.getString("accountPassword")) { "No accountPassword argument" }
    device.findObject(By.clazz(EDIT_TEXT).pkg(PACKAGE_NAME)).text = handle
    device.findObject(SIGN_IN).click()
    // The browser: its first-run screens, then the server's pages, until the redirect brings the app back with its feed.
    val deadline = System.currentTimeMillis() + SIGN_IN_TIMEOUT_MS
    while (System.currentTimeMillis() < deadline) {
        if (device.wait(Until.hasObject(SIGNED_IN), SHORT_WAIT_MS) == true) return
        // The server's page fills in the handle; the one empty field left is the password, masked once typed. The page changes under
        // the lookups as it loads and submits, so a node they found may be gone: look again next turn.
        try {
            val passwordField = browserNodes(EDIT_TEXT).firstOrNull { it.text.isNullOrEmpty() }
            if (passwordField != null) passwordField.text = password else clickBrowserButton()
        } catch (_: StaleObjectException) {
            device.waitForIdle()
        }
    }
    error("Sign-in didn't reach the feed")
}

/** Presses the first of [BROWSER_BUTTONS] the browser shows, or scrolls its page to the end, where the consent page has its buttons. */
private fun MacrobenchmarkScope.clickBrowserButton() {
    val buttons = browserNodes(BUTTON).filter { it.isEnabled }
    val button = BROWSER_BUTTONS.firstNotNullOfOrNull { label -> buttons.firstOrNull { it.text == label } }
    if (button != null) {
        button.click()
    } else {
        device.findObject(By.clazz(WEB_VIEW))?.fling(Direction.DOWN)
    }
}

/** The nodes of [className] outside the app: the browser's. */
private fun MacrobenchmarkScope.browserNodes(className: String): List<UiObject2> =
    device.findObjects(By.clazz(className)).filter { it.applicationPackage != PACKAGE_NAME }

private const val SHORT_WAIT_MS = 2_000L
private const val LONG_WAIT_MS = 20_000L
private const val SIGN_IN_TIMEOUT_MS = 90_000L
private const val FLINGS = 3
private const val GESTURE_MARGIN_DIVISOR = 5
private const val EDIT_TEXT = "android.widget.EditText"
private const val BUTTON = "android.widget.Button"
private const val WEB_VIEW = "android.webkit.WebView"

private val SIGN_IN: BySelector = By.text("Sign in").pkg(PACKAGE_NAME)

/** An activity in the feed: a card that opens it, with its stats (every card shows a time). */
private val ACTIVITY_CARD: BySelector = By.clickable(true).pkg(PACKAGE_NAME).hasDescendant(By.text("Time"))

/** A pushed page's back button, which the feed, a tab's root, doesn't have. */
private val BACK: BySelector = By.desc("Back").pkg(PACKAGE_NAME)

/** The navigation's Feed tab, which only a signed-in session shows. */
private val SIGNED_IN: BySelector = By.text("Feed").pkg(PACKAGE_NAME)

/** What to press, in order of preference, in Chrome's first run and on the PDS's sign-in and consent pages. */
private val BROWSER_BUTTONS =
    listOf("Use without an account", "Accept & continue", "No thanks", "Sign in", "Next", "Accept", "Authorize", "Allow", "Continue")
