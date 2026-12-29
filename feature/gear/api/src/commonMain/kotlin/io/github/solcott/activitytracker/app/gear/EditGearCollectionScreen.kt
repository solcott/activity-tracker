package io.github.solcott.activitytracker.app.gear

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.DiscardsChanges
import io.github.solcott.activitytracker.app.SavesChanges
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.hasLoaded
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Creates a gear collection ([rkey] null) or edits the athlete's collection at [rkey]: its name, notes and members in order. */
@CircuitSerializable(SessionScope::class) data class EditGearCollectionScreen(val rkey: String? = null) : Screen

@Immutable
data class EditGearCollectionState(
    /** The collection and the athlete's items as first read. */
    val content: ContentState<Unit>,
    val isNew: Boolean,
    val name: TextFieldState,
    val notes: TextFieldState,
    /** The members in the athlete's order. */
    val members: ImmutableList<GearRow> = persistentListOf(),
    /** The athlete's other items, which "Add items" offers, by name. */
    val others: ImmutableList<GearRow> = persistentListOf(),
    /** Whether the collection holds as many items as it can. */
    val full: Boolean = false,
    /** The athlete tried to save without a name. */
    val nameMissing: Boolean = false,
    override val saving: Boolean = false,
    val error: UiError? = null,
    /** What's unsaved: Name and notes, Items. */
    val changes: ImmutableList<GearChange> = persistentListOf(),
    /** Asking whether to drop [changes] before leaving. */
    override val confirmDiscard: Boolean = false,
    /** Whether the name field holds a name, as typed. */
    val named: Boolean = true,
    val eventSink: (EditGearCollectionEvent) -> Unit,
) : CircuitUiState, SavesChanges, DiscardsChanges {
    override fun back() = eventSink(EditGearCollectionEvent.Back)

    override fun discard() = eventSink(EditGearCollectionEvent.Discard)

    override fun keepEditing() = eventSink(EditGearCollectionEvent.KeepEditing)

    /** "New collection" or "Edit collection". */
    val title: AppText
        get() = EditGearTexts.collectionTitle(isNew)

    /** Whether the form's fields and buttons can be used: not while it saves. */
    val enabled: Boolean
        get() = !saving

    /** Whether the [index]th member can move earlier or later. */
    fun canMoveUp(index: Int): Boolean = index in 1..members.lastIndex

    fun canMoveDown(index: Int): Boolean = index in 0 until members.lastIndex

    /** Whether Save is offered: once what the form edits has loaded, as the shared form shows its Save only with the form. */
    val showsSave: Boolean
        get() = content.hasLoaded

    /** Save can be pressed: once loaded, not while saving, and for a saved collection only with something changed. */
    override val canSave: Boolean
        get() = GearFormRules.canSave(showsSave, saving, isNew, changes)

    /** The save bar's first line. */
    override val changesTitle: AppText
        get() = EditGearTexts.changesTitle(changes, isNew, collection = true)

    /** The save bar's second line. */
    override val changesLine: AppText
        get() = EditGearTexts.changesLine(changes, isNew, named)

    /** Whether Name and notes opens by itself: on a new collection, and after a save refused for want of a name. */
    val opensName: Boolean
        get() = GearFormRules.opensName(isNew, nameMissing)

    /** Whether Add items is offered: while the collection has room. */
    val canAdd: Boolean
        get() = !full
}

sealed interface EditGearCollectionEvent {
    /** Leaves, or asks first ([EditGearCollectionState.confirmDiscard]) when there are unsaved changes. */
    data object Back : EditGearCollectionEvent

    data object Discard : EditGearCollectionEvent

    data object KeepEditing : EditGearCollectionEvent

    data object Retry : EditGearCollectionEvent

    /** Adds the items at [rkeys] at the end, in the order given, while there's room. */
    data class Add(val rkeys: ImmutableList<String>) : EditGearCollectionEvent {
        /** For Swift, whose export gives no initialiser to a class that takes an immutable collection (dev/ios-swift-interop). */
        constructor(rkeys: List<String>) : this(rkeys.toImmutableList())
    }

    data class Remove(val rkey: String) : EditGearCollectionEvent

    /** Moves the member at [from] to [to], both indexes into [EditGearCollectionState.members]. */
    data class Move(val from: Int, val to: Int) : EditGearCollectionEvent

    data object Save : EditGearCollectionEvent
}
