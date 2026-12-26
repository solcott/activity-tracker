package io.github.solcott.activitytracker.activityfile

/**
 * What kind of FIT file bytes hold, from the file's first message alone, so the thousands of wellness files in an account export are passed
 * without decoding each whole. No SDK offers this: Garmin's all read a file from end to end.
 */
internal object FitFileType {
    private const val HEADER_SIZE_MIN = 12

    /** A message header's kind: 0x40 for a definition, without the compressed timestamp bit. */
    private const val KIND_MASK = 0xC0
    private const val DEFINITION = 0x40
    private const val DEVELOPER_FLAG = 0x20
    private const val LOCAL_TYPE_MASK = 0x0F

    /** Where a definition has its message number (two bytes), field count and fields, from its header byte. */
    private const val NUMBER_OFFSET = 3
    private const val FIELD_COUNT_OFFSET = 5
    private const val FIELDS_OFFSET = 6

    /** A field's number, size and base type, a byte each. */
    private const val FIELD_SIZE = 3
    private const val INVALID = 0xFF
    private const val BYTE_MASK = 0xFF

    /** The names the FIT profile gives the kinds an account export holds most of; any other is named by its number. */
    private val NAMES =
        mapOf(
            1 to "device",
            2 to "settings",
            3 to "sport",
            5 to "workout",
            6 to "course",
            7 to "schedules",
            9 to "weight",
            10 to "totals",
            11 to "goals",
            14 to "blood_pressure",
            15 to "monitoring_a",
            20 to "activity_summary",
            28 to "monitoring_daily",
            32 to "monitoring_b",
            34 to "segment",
            35 to "segment_list",
        )

    /**
     * The kind of FIT file [bytes] is when it's another than an activity; null for an activity, and when the first message isn't a readable
     * `file_id`, so the file is decoded in full to find out.
     */
    fun otherThanActivity(bytes: ByteArray): String? =
        typeOf(bytes)?.takeIf { it.toLong() != FitProfile.FileId.TYPE_ACTIVITY }?.let { NAMES[it] ?: it.toString() }

    /** The `file_id`'s `type`, read from its definition and the data message after it; null when it's not there to read. */
    private fun typeOf(bytes: ByteArray): Int? {
        val start = bytes.at(0)
        val header = bytes.at(start)
        // `file_id` is message 0, so its number is two zero bytes in either byte order.
        val isFileId =
            start >= HEADER_SIZE_MIN &&
                header and KIND_MASK == DEFINITION &&
                bytes.at(start + NUMBER_OFFSET) == FitProfile.FileId.NUM &&
                bytes.at(start + NUMBER_OFFSET + 1) == FitProfile.FileId.NUM
        if (!isFileId) return null

        val fields = (0 until bytes.at(start + FIELD_COUNT_OFFSET)).map { start + FIELDS_OFFSET + it * FIELD_SIZE }
        val sizes = fields.map { bytes.at(it + 1) }
        val type = fields.indexOfFirst { bytes.at(it) == FitProfile.FileId.TYPE.num }
        val fieldsEnd = start + FIELDS_OFFSET + fields.size * FIELD_SIZE
        val data = if (header and DEVELOPER_FLAG == 0) fieldsEnd else fieldsEnd + 1 + bytes.at(fieldsEnd) * FIELD_SIZE
        // The message after must be of the definition just read.
        val readable = type >= 0 && sizes[type] == 1 && bytes.at(data) == header and LOCAL_TYPE_MASK
        return if (readable) bytes.at(data + 1 + sizes.take(type).sum()).takeIf { it in 0 until INVALID } else null
    }

    /** The unsigned byte at [index], or -1 past either end. */
    private fun ByteArray.at(index: Int): Int = getOrNull(index)?.toInt()?.and(BYTE_MASK) ?: -1
}
