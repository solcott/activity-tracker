package io.github.solcott.activitytracker.tools.lexicon

import java.io.File
import kotlin.system.exitProcess

private const val ARGS = 4

/**
 * `generateLexiconModels`' entry point: `<lexicons dir> <overrides file> <output dir> <detekt config file>`. The detekt config lists the
 * generated types for `NameGeneratedLexiconArguments` ([Generator.detektTypes]).
 */
fun main(args: Array<String>) {
    if (args.size < ARGS) {
        System.err.println("usage: <lexicons dir> <overrides file> <output dir> <detekt config file> [<dependency overrides file>...]")
        exitProcess(2)
    }
    val (lexicons, overrides, out, detekt) = args.map(::File)
    try {
        Generator(LexiconSet.load(lexicons), Overrides.load(overrides, args.drop(ARGS).map(::File))).writeTo(out, detekt)
    } catch (e: IllegalStateException) {
        System.err.println(e.message)
        exitProcess(1)
    } catch (e: IllegalArgumentException) {
        System.err.println(e.message)
        exitProcess(1)
    } catch (e: LexiconParseException) {
        System.err.println(e.message)
        exitProcess(1)
    }
}
