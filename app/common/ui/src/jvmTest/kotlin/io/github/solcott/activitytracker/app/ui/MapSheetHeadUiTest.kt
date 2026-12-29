package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A [MapSheetLayout]'s head (ui/card-pages): it stays at the sheet's top while the sheet's list scrolls under it, and the middle height
 * shows it and the lead card.
 */
@OptIn(ExperimentalTestApi::class)
class MapSheetHeadUiTest {
    @Test
    fun theHeadStaysWhileTheSheetScrolls() = runComposeUiTest {
        setContent {
            AppPreview {
                Box(Modifier.size(400.dp, 800.dp)) {
                    MapSheetLayout(
                        map = {},
                        sheet = { LazyColumn(Modifier.fillMaxSize()) { items(100) { Text("Row $it", Modifier.height(48.dp)) } } },
                        state = rememberMapSheetState(MapSheetDetent.Full),
                        head = { Box(Modifier.fillMaxWidth().height(120.dp).testTag("head")) },
                    )
                }
            }
        }
        onNode(hasScrollAction()).performScrollToNode(hasText("Row 80"))
        onNodeWithText("Row 80").assertIsDisplayed()
        onNodeWithTag("head").assertIsDisplayed()
    }

    @Test
    fun theMiddleShowsTheHeadAndTheLeadCard() = runComposeUiTest {
        setContent { LeadPage(leadHeight = 200) }
        // 700 high, less the head (120), the list's top padding (12), the lead (200) and the gap with the next card's top (24).
        assertEquals(344f, onNodeWithTag("head").getUnclippedBoundsInRoot().top.value, 1f)
    }

    @Test
    fun aTallLeadLeavesTheMapAQuarter() = runComposeUiTest {
        setContent { LeadPage(leadHeight = 900) }
        assertEquals(175f, onNodeWithTag("head").getUnclippedBoundsInRoot().top.value, 1f)
    }

    @Test
    fun theSheetRunsOnUnderTheShellsAdd() = runComposeUiTest {
        setContent {
            AppPreview {
                Box(Modifier.size(400.dp, 600.dp)) {
                    MapSheetLayout(
                        map = {},
                        sheet = { Box(Modifier.fillMaxSize().testTag("body")) },
                        state = rememberMapSheetState(MapSheetDetent.Full),
                        head = { Box(Modifier.fillMaxWidth().height(120.dp).testTag("head")) },
                        under = 88.dp,
                    )
                }
            }
        }
        assertEquals(0f, onNodeWithTag("head").getUnclippedBoundsInRoot().top.value, 1f)
        assertEquals(688f, onNodeWithTag("body").getUnclippedBoundsInRoot().bottom.value, 1f)
    }

    @Composable
    private fun LeadPage(leadHeight: Int) {
        AppPreview {
            // Within the test's window, so the sheet's top is where the layout puts it.
            Box(Modifier.size(400.dp, 700.dp)) {
                MapSheetLayout(
                    map = {},
                    sheet = {
                        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 12.dp)) {
                            item { Box(Modifier.fillMaxWidth().height(leadHeight.dp).mapSheetLead()) }
                            items(20) { Text("Row $it", Modifier.height(48.dp)) }
                        }
                    },
                    head = { Box(Modifier.fillMaxWidth().height(120.dp).testTag("head")) },
                )
            }
        }
    }
}
