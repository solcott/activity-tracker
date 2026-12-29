package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.flushEnd
import io.github.solcott.activitytracker.app.ui.string
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * A page's section bar (DESIGN.md "Section bar"), pinned under the top bar: where the section in view is ("Section 2 of 9") over its name,
 * and a Sections button opening a menu of every section, the one in view checked; choosing one runs [onChoose] with its index. A hairline
 * parts it from content [scrolledUnder] it. It replaces a row of chips, which scrolled off the edge and read as filters.
 */
@Composable
internal fun SectionBar(
    labels: ImmutableList<AppText>,
    current: Int,
    onChoose: (Int) -> Unit,
    modifier: Modifier = Modifier,
    scrolledUnder: Boolean = true,
) {
    if (labels.isEmpty()) return
    val shown = current.coerceIn(0, labels.lastIndex)
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).testTag(SectionBarTags.BAR)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    LogbookTexts.place(shown, labels.size).string(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    labels[shown].string(),
                    Modifier.testTag(SectionBarTags.NAME),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            SectionsButton(labels, shown, onChoose)
        }
        if (scrolledUnder) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** Sections, in the primary colour with a chevron, opening the platform's menu of [labels] with [current] checked. */
@Composable
private fun SectionsButton(labels: ImmutableList<AppText>, current: Int, onChoose: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val names = labels.map { it.string() }
    val items =
        remember(names, current, onChoose) {
            names.mapIndexed { i, name -> AppMenuItem(name, checked = i == current) { onChoose(i) } }.toImmutableList()
        }
    Box {
        AppTextButton(onClick = { open = true }, Modifier.flushEnd().testTag(SectionBarTags.BUTTON)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(LogbookTexts.sections.string())
                PlatformIcon(AppIcon.ChevronDown, null, size = 18.dp)
            }
        }
        AppMenu(expanded = open, onDismiss = { open = false }, items = items)
    }
}

/**
 * The section a reader chose from a [SectionBar]'s menu: the bar names it, even when the list can't scroll it to the top (a table near the
 * end), until the reader scrolls by hand.
 */
@Stable
internal class ChosenSection {
    var index: Int? by mutableStateOf(null)
        private set

    private var jumping = false

    /** Chooses section [i] and runs [scroll] to it. */
    suspend fun jump(i: Int, scroll: suspend () -> Unit) {
        index = i
        jumping = true
        try {
            scroll()
        } finally {
            jumping = false
        }
    }

    fun scrolledByHand() {
        if (!jumping) index = null
    }
}

/** A [ChosenSection] for [listState], forgotten once the reader scrolls it by hand. */
@Composable
internal fun rememberChosenSection(listState: LazyListState): ChosenSection {
    val chosen = remember(listState) { ChosenSection() }
    LaunchedEffect(chosen) { snapshotFlow { listState.isScrollInProgress }.collect { if (it) chosen.scrolledByHand() } }
    return chosen
}

/** The section bar's test tags. */
internal object SectionBarTags {
    const val BAR = "sectionBar"
    const val NAME = "sectionBarName"
    const val BUTTON = "sectionBarButton"
}
