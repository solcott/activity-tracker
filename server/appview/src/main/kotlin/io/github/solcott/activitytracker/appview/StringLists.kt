package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.lexicon.AtJson
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/** A column holding a JSON array of strings (a profile's sports, a membership's roles), read; null when absent or unreadable. */
internal fun decodeStringList(json: String?): List<String>? = json?.let {
    runCatching { AtJson.decodeFromString(ListSerializer(String.serializer()), it) }.getOrNull()
}
