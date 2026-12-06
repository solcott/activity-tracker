// Generated from lexicons/ by :tools-lexicon (dev/lexicon-mirror). Don't edit: change the lexicon or the overrides.
package com.example.gen

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.KeepUnknownFieldsSerializer
import kotlin.OptIn
import kotlin.String
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.JsonObject

/**
 * `com.example.gen.note`
 */
@Immutable
@OptIn(ExperimentalSerializationApi::class)
@KeepGeneratedSerializer
@Serializable(with = NoteRecordSerializer::class)
public data class NoteRecord(
    public val text: String,
    public val status: String = NoteStatus.DRAFT,
    @SerialName("${'$'}type")
    public val type: String = TYPE,
    /**
     * Fields this mirror doesn't know, written back as they came.
     */
    @Transient
    public val unknownFields: JsonObject = JsonObject(emptyMap()),
) {
    public companion object {
        public const val TYPE: String = "com.example.gen.note"
    }
}

internal object NoteRecordSerializer : KeepUnknownFieldsSerializer<NoteRecord>(NoteRecord.generatedSerializer()) {
    override fun unknownOf(`value`: NoteRecord): JsonObject = value.unknownFields

    override fun withUnknown(`value`: NoteRecord, unknown: JsonObject): NoteRecord = value.copy(unknownFields = unknown)
}
