package io.github.solcott.activitytracker.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.amenity.AmenityDetailLine
import io.github.solcott.activitytracker.app.amenity.AmenityList
import io.github.solcott.activitytracker.app.amenity.AmenityRow
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.StripMotion
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.adaptive.quietLink

/**
 * A page's card of amenities (places/amenities; DESIGN.md "Place row"): its heading with the count ("Along the way · 8"), a place row per
 * amenity shown (its glyph's neutral tile, title, muted line and trailing figure, read as one phrase), the open one followed by its detail
 * lines, its source and an outlined Directions, then Show all while folded, and the OpenStreetMap credit at its foot when the page gives
 * none of its own ([AmenityList.credit]). A tap on a row opens or closes it, and the open row is brought into view, so a mark tapped on the
 * map shows its row. Its parts are drawn as [amenityCardItems] draws them in a lazy list ([lazyCardRow]: one card ground, full-width
 * dividers, the open row's band reaching the card's sides), so the card reads the same on every page.
 */
@Composable
fun AmenityCard(list: AmenityList, modifier: Modifier = Modifier) {
    val keys = amenityItemKeys(list)
    Column(modifier.fillMaxWidth().testTag(TestTags.AMENITY_CARD)) {
        keys.forEachIndexed { index, key -> AmenityPart(list, key, last = index == keys.lastIndex, side = 0.dp) }
    }
}

/**
 * [AmenityCard] as items of a lazy list, a row at a time on the card's ground ([lazyCardRow], [side] in from the list's sides, [top] under
 * what comes before), keyed by [amenityItemKeys]: the heading, each row with its open lines, Show all while folded, and the credit when the
 * list has one. Nothing without [list].
 */
fun LazyListScope.amenityCardItems(list: AmenityList?, side: Dp = CARD_SIDE, top: Dp = 0.dp) {
    val keys = amenityItemKeys(list)
    if (list == null) return
    keys.forEachIndexed { index, key -> item(key = key) { AmenityPart(list, key, last = index == keys.lastIndex, side, top) } }
}

/** The keys of [amenityCardItems]' items, in order: none without [list]. A page counts them to find what follows. */
fun amenityItemKeys(list: AmenityList?): List<String> =
    if (list == null) emptyList()
    else
        listOf(list.headingKey) +
            list.visibleRows.map(::amenityRowKey) +
            listOfNotNull(list.showAllKey.takeIf { list.showAll != null }, list.creditKey.takeIf { list.credit != null })

/** The lazy item key of [row] in [amenityCardItems]. */
fun amenityRowKey(row: AmenityRow): String = "amenity:${row.id}"

/** The card's part keyed [key] ([amenityItemKeys]) on the card's ground, [last] closing the card; the heading [top] under what's above. */
@Composable
private fun AmenityPart(list: AmenityList, key: String, last: Boolean, side: Dp, top: Dp = 0.dp) {
    when (key) {
        list.headingKey ->
            AmenityHeading(
                list,
                Modifier.padding(top = top).fillMaxWidth().lazyCardRow(first = true, last = last, side).padding(top = 12.dp, bottom = 4.dp),
            )
        list.showAllKey -> ShowAll(list, Modifier.fillMaxWidth().lazyCardRow(first = false, last = last, side))
        list.creditKey ->
            AmenityCredit(list, Modifier.fillMaxWidth().lazyCardRow(first = false, last = last, side).padding(top = 8.dp, bottom = 12.dp))
        else ->
            list.visibleRows
                .firstOrNull { amenityRowKey(it) == key }
                ?.let { row -> AmenityRowItem(list, row, Modifier.lazyCardRow(first = false, last = last, side)) }
    }
}

@Composable
private fun AmenityHeading(list: AmenityList, modifier: Modifier = Modifier) {
    Text(list.heading.string(), modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
}

/** Show all, the app's text action (the primary colour at label weight) across the card's width, its band reaching the card's sides. */
@Composable
private fun ShowAll(list: AmenityList, modifier: Modifier = Modifier) {
    val label = list.showAll ?: return
    Text(
        label.string(),
        modifier
            .highlight(placement = HighlightPlacement.Fill)
            .clickable(role = Role.Button) { list.eventSink(list.showAllEvent) }
            .highlightInset(placement = HighlightPlacement.Fill)
            .wrapContentHeight(Alignment.CenterVertically),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun AmenityCredit(list: AmenityList, modifier: Modifier = Modifier) {
    val credit = list.credit ?: return
    Text(
        credit.string(),
        modifier,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * One amenity's place row, marked while open, then its open lines. The row reads as one phrase ([AmenityRow.spoken]), says whether it's
 * expanded, and opens or closes on a tap; opening it brings it into view.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AmenityRowItem(list: AmenityList, row: AmenityRow, modifier: Modifier = Modifier) {
    val open = list.isSelected(row)
    val select = { list.eventSink(list.selectEvent(row)) }
    val spoken = row.spoken.string()
    val openState = LabelText.expanded(open).string()
    val inView = remember { BringIntoViewRequester() }
    LaunchedEffect(open) { if (open) inView.bringIntoView() }
    Column(modifier.bringIntoViewRequester(inView)) {
        PlaceRow(
            row.title,
            row.line,
            Modifier.highlight(selected = open, placement = HighlightPlacement.Fill)
                .clickable(role = Role.Button, onClick = select)
                .clearAndSetSemantics {
                    testTag = TestTags.AMENITY_ROW
                    contentDescription = spoken
                    selected = open
                    stateDescription = openState
                    role = Role.Button
                    onClick {
                        select()
                        true
                    }
                    if (open) {
                        collapse {
                            select()
                            true
                        }
                    } else {
                        expand {
                            select()
                            true
                        }
                    }
                }
                .highlightInset(placement = HighlightPlacement.Fill),
            mark = row.mark,
            value = row.value,
            control = row.end?.let { end -> { Text(end.string(), style = MaterialTheme.typography.titleSmall) } },
        )
        AnimatedVisibility(open, enter = StripMotion.enter, exit = StripMotion.exit) {
            AmenityOpenLines(row, Modifier.padding(bottom = 12.dp))
        }
    }
}

/**
 * An open amenity's lines (places/amenities): each detail as its label and value (a website or phone a link), OpenStreetMap's description
 * when it has one, its source muted, then the outlined Directions handing its point to the system's maps (none for a rapid). The map browse
 * card and the enlarged segment map's card show the same.
 */
@Composable
fun AmenityOpenLines(row: AmenityRow, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        row.details.forEach { DetailLine(it) }
        row.about?.let { Text(it.string(), style = MaterialTheme.typography.bodyMedium) }
        Text(
            row.source.string(),
            Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (row.offersDirections) {
            AppSecondaryButton(
                onClick = { uriHandler.openUri(row.directionsUrl) },
                Modifier.padding(top = 4.dp).testTag(TestTags.AMENITY_DIRECTIONS),
            ) {
                Text(row.directions.string())
            }
        }
    }
}

/** A detail's label, muted, and its value at the end; a link's value opens it. */
@Composable
private fun DetailLine(line: AmenityDetailLine) {
    val uriHandler = LocalUriHandler.current
    val link = line.link
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
        Text(
            line.label.string(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            line.value.string(),
            Modifier.weight(1f).then(if (link != null) Modifier.quietLink { uriHandler.openUri(link) } else Modifier),
            style = MaterialTheme.typography.bodyMedium,
            color = if (link != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
        )
    }
}

/** The card's own keys, apart for each card, so a page's Rapids and Along the way cards share one lazy list. */
private val AmenityList.headingKey: String
    get() = "amenities:$card:heading"

private val AmenityList.showAllKey: String
    get() = "amenities:$card:showAll"

private val AmenityList.creditKey: String
    get() = "amenities:$card:credit"

private val CARD_SIDE = 16.dp
