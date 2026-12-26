package io.github.solcott.activitytracker.app.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

/** This text with [part] set apart in semibold, wherever the language puts it; as it is when it doesn't hold it. */
fun String.withSemibold(part: String): AnnotatedString {
    val start = indexOf(part)
    return buildAnnotatedString {
        append(this@withSemibold)
        if (start >= 0) addStyle(SpanStyle(fontWeight = FontWeight.SemiBold), start, start + part.length)
    }
}
