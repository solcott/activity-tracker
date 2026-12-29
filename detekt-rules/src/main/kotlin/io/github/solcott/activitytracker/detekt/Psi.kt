package io.github.solcott.activitytracker.detekt

import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.ValueArgument

/** The callee as written: `Text` in `Text(…)`, null where there is none. */
internal val KtCallExpression.calleeName: String?
    get() = calleeExpression?.text

/** The parameter a named argument names; null for a positional one. */
internal val ValueArgument.parameterName: String?
    get() = getArgumentName()?.asName?.asString()

/** The file's name without `.kt`, as rules' `allowed` lists write it. */
internal val KtFile.baseName: String
    get() = name.removeSuffix(".kt")

/** Whether the file is in `ui.adaptive`, whose components wrap the widgets the UI rules keep out of screens. */
internal val KtFile.isAdaptive: Boolean
    get() = packageFqName.asString().endsWith(".ui.adaptive")
