package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.textfield.TextFieldState

/** A field as read: its [value] in the record's unit (null for none), whether it was [changed], and why it can't be saved. */
internal data class Typed(val value: Long?, val changed: Boolean = false, val problem: AppText? = null) {
    /** More than [most], once either was changed: what was stored that way isn't refused. */
    fun passes(most: Typed): Boolean = (changed || most.changed) && value != null && most.value != null && value > most.value
}

/**
 * This text as a figure whose [saved] value reads [savedText]: that exact value while the text still says so, none when blank, else what
 * [parse] makes of it, which must be in [limits]; [wrong] says why not.
 */
internal fun TextFieldState.read(saved: Long?, savedText: String, limits: LongRange, wrong: AppText, parse: (String) -> Long?): Typed {
    val text = typed
    val value = if (text == savedText) saved else if (text.isEmpty()) null else parse(text)
    return when {
        text == savedText -> Typed(saved)
        text.isEmpty() -> Typed(null, changed = saved != null)
        value == null || value !in limits -> Typed(null, changed = true, problem = wrong)
        else -> Typed(value, changed = value != saved)
    }
}

internal fun wholeOrNull(text: String): Long? = text.takeIf { it.length <= MAX_DIGITS && it.all { c -> c in '0'..'9' } }?.toLongOrNull()

internal val TextFieldState.typed: String
    get() = this.text.toString().trim()

/** Longer numbers than any figure takes, which could overflow. */
private const val MAX_DIGITS = 9
