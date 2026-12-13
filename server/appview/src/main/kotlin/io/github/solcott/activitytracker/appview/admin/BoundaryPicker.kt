package io.github.solcott.activitytracker.appview.admin

import io.github.solcott.activitytracker.appview.segments.Boundary
import io.github.solcott.activitytracker.appview.segments.BoundaryChoice
import io.github.solcott.activitytracker.appview.segments.PickedBoundary
import io.github.solcott.activitytracker.appview.segments.StewardBox
import io.github.solcott.activitytracker.location.e7ToDegrees
import java.util.Locale
import kotlinx.html.ButtonType
import kotlinx.html.FlowContent
import kotlinx.html.FormMethod
import kotlinx.html.a
import kotlinx.html.button
import kotlinx.html.div
import kotlinx.html.form
import kotlinx.html.h2
import kotlinx.html.hiddenInput
import kotlinx.html.label
import kotlinx.html.p
import kotlinx.html.span
import kotlinx.html.td
import kotlinx.html.textInput
import kotlinx.html.tr
import kotlinx.html.unsafe

// The boundary picker shared by the Stewards page (a land manager's jurisdiction) and the Trusted verifiers page (a verifier's region):
// public boundaries the segment importer staged, found by name and drawn as an outline.

/** The picker's search, what it found and what was picked, read before the page draws. */
internal class BoundaryPicker(val query: String, val found: List<BoundaryChoice>, val picked: PickedBoundary?) {
    companion object {
        const val QUERY = "boundaryQuery"
        const val PICK = "boundaryPick"
        const val PICKED_SIZE = 240
    }
}

/**
 * Finds staged boundaries by name with a GET to [page] carrying [hidden], and draws each, so an operator can pick one; [pickHref] links a
 * choice's id.
 */
internal fun FlowContent.boundaryPicker(page: String, hidden: Map<String, String>, picker: BoundaryPicker, pickHref: (String) -> String) {
    h2 { +"Boundary" }
    form(action = page, method = FormMethod.get, classes = "filters") {
        hidden.forEach { (name, value) -> hiddenInput(name = name) { this.value = value } }
        label {
            +"Find a boundary by name "
            textInput(name = BoundaryPicker.QUERY) { value = picker.query }
        }
        button(type = ButtonType.submit) { +"Find" }
    }
    picker.picked?.let { picked ->
        div(classes = "boundary-picked") {
            outline(picked.shape, BoundaryPicker.PICKED_SIZE)
            p {
                +"${picked.choice.name} (${picked.choice.kind}) "
                a(href = osmBox(picked.choice.box)) { +"open on a map" }
            }
        }
    }
    when {
        picker.query.isEmpty() -> p(classes = "muted") { +"Give a name to find a boundary." }
        picker.found.isEmpty() -> p(classes = "muted") { +"No staged boundary is named like \"${picker.query}\"." }
        else ->
            dataTable(listOf("Name", "Kind", "Source", "")) {
                picker.found.forEach { choice ->
                    tr {
                        td { +choice.name }
                        td { +choice.kind }
                        td { +choice.source }
                        td {
                            if (choice.id == picker.picked?.choice?.id) +"picked" else a(href = pickHref(choice.id)) { +"Pick" }
                        }
                    }
                }
            }
    }
}

/** The boundary's outer rings in an SVG, styled by `admin.css`; the path holds only numbers and path commands. */
internal fun FlowContent.outline(shape: Boundary, size: Int) {
    span {
        unsafe {
            +("""<svg class="boundary-outline" viewBox="0 0 $size $size" width="$size" height="$size" role="img" """ +
                """aria-label="Boundary outline"><path d="${shape.outline(size)}"/></svg>""")
        }
    }
}

/** [box] on OpenStreetMap. */
internal fun osmBox(box: StewardBox): String {
    fun deg(e7: Int) = "%.5f".format(Locale.ROOT, e7.e7ToDegrees())
    return "https://www.openstreetmap.org/?minlon=${deg(box.minLng)}&minlat=${deg(box.minLat)}" +
        "&maxlon=${deg(box.maxLng)}&maxlat=${deg(box.maxLat)}"
}
