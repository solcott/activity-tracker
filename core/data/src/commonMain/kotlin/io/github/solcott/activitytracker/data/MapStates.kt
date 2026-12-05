package io.github.solcott.activitytracker.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Changes the value at [key] by [change], starting from [default] when there is none yet: a club's or a segment's session changes. */
internal fun <T> MutableStateFlow<Map<String, T>>.updateAt(key: String, default: T, change: (T) -> T) = update {
    it + (key to change(it[key] ?: default))
}
