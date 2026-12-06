package io.github.solcott.activitytracker.tools.lexicon

import java.io.File
import kotlin.system.exitProcess

private const val ARGS = 3

/** `generateLexiconModels`' entry point: `<lexicons dir> <overrides file> <output dir>`. */
fun main(args: Array<String>) {
    if (args.size != ARGS) {
        System.err.println("usage: <lexicons dir> <overrides file> <output dir>")
        exitProcess(2)
    }
    val (lexicons, overrides, out) = args.map(::File)
    try {
        Generator(LexiconSet.load(lexicons), Overrides.load(overrides)).writeTo(out)
    } catch (e: IllegalStateException) {
        System.err.println(e.message)
        exitProcess(1)
    } catch (e: LexiconParseException) {
        System.err.println(e.message)
        exitProcess(1)
    }
}
