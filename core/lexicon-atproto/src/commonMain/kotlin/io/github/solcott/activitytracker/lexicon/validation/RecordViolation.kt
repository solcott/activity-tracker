package io.github.solcott.activitytracker.lexicon.validation

/**
 * Why a record of [collection] fails its lexicon: the field at [path] (`images[0].alt`; empty for the record itself) breaks [rule]. It
 * never holds the field's value, so it can be logged (data/record-validation).
 */
data class RecordViolation(val collection: String, val path: String, val rule: Rule) {
    override fun toString(): String = "$collection ${path.ifEmpty { "(record)" }}: $rule"
}

/** A lexicon rule a value broke, with the limit it broke and never the value. [kind] names the rule alone, for counting. */
sealed interface Rule {
    val kind: String

    /** No lexicon for the collection. */
    data object UnknownCollection : Rule {
        override val kind = "UnknownCollection"
    }

    /** The record's `$type` isn't its collection. */
    data object RecordType : Rule {
        override val kind = "RecordType"
    }

    data object Required : Rule {
        override val kind = "Required"
    }

    /** Null where the lexicon doesn't make the field nullable. */
    data object NotNullable : Rule {
        override val kind = "NotNullable"
    }

    data class Type(val expected: String) : Rule {
        override val kind = "Type"
    }

    data class Format(val format: StringFormat) : Rule {
        override val kind = "Format"

        override fun toString(): String = "Format(${format.lexiconName})"
    }

    /** A string's UTF-8 bytes, a byte string's bytes or an array's items. */
    data class MinLength(val limit: Int) : Rule {
        override val kind = "MinLength"
    }

    data class MaxLength(val limit: Int) : Rule {
        override val kind = "MaxLength"
    }

    data class MinGraphemes(val limit: Int) : Rule {
        override val kind = "MinGraphemes"
    }

    data class MaxGraphemes(val limit: Int) : Rule {
        override val kind = "MaxGraphemes"
    }

    data class Minimum(val limit: Long) : Rule {
        override val kind = "Minimum"
    }

    data class Maximum(val limit: Long) : Rule {
        override val kind = "Maximum"
    }

    /** Not one of a closed enum's values. */
    data object Enum : Rule {
        override val kind = "Enum"
    }

    data object Const : Rule {
        override val kind = "Const"
    }

    data class Accept(val accept: List<String>) : Rule {
        override val kind = "Accept"
    }

    data class MaxSize(val limit: Long) : Rule {
        override val kind = "MaxSize"
    }

    /** A closed union's member whose `$type` it doesn't list. */
    data object ClosedUnion : Rule {
        override val kind = "ClosedUnion"
    }

    /** A ref to a def the schemas don't hold: a gap in the generated schemas, not in the record. */
    data class UnknownDef(val ref: String) : Rule {
        override val kind = "UnknownDef"
    }
}
