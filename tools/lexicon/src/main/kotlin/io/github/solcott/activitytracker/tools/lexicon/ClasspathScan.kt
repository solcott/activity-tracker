package io.github.solcott.activitytracker.tools.lexicon

import java.io.File
import java.net.JarURLConnection

/** The class names of one package on a class loader's classpath, read from class directories and jars alike. */
internal object ClasspathScan {
    fun classNames(pkg: String, loader: ClassLoader): List<String> {
        val path = pkg.replace('.', '/')
        return loader
            .getResources(path)
            .toList()
            .flatMap { url ->
                when (url.protocol) {
                    "file" ->
                        File(url.toURI())
                            .listFiles { file -> file.isFile && file.name.endsWith(".class") }
                            .orEmpty()
                            .map { "$pkg.${it.name.removeSuffix(".class")}" }
                    "jar" ->
                        // Uncached: closing the JDK's shared copy of the jar would break the class loader's later reads of it.
                        (url.openConnection() as JarURLConnection)
                            .apply { useCaches = false }
                            .jarFile
                            .use { jar ->
                                jar.entries()
                                    .toList()
                                    .map { it.name }
                                    .filter { it.startsWith("$path/") && it.endsWith(".class") && '/' !in it.removePrefix("$path/") }
                                    .map { it.removeSuffix(".class").replace('/', '.') }
                            }
                    else -> emptyList()
                }
            }
            .filterNot {
                '-' in it || it.endsWith("\$serializer") || it.endsWith("\$Companion") || it.endsWith("Kt") || SYNTHETIC.containsMatchIn(it)
            }
    }

    /** Lambdas and anonymous objects, `Outer$1`. */
    private val SYNTHETIC = Regex("""\$\d""")
}
