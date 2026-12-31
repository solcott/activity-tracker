package io.github.solcott.activitytracker.traildatasets

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** The fetch scripts' open-licence allow-list is the importer's and the AppView's (segments/trail-datasets). */
class DatasetLicensesTest {
    @Test
    fun theScriptsAllowTheSameLicences() {
        val script =
            generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "scripts/lib/datasets.sh") }.first { it.isFile }
        val line = script.readLines().single { it.startsWith("ALLOWED_LICENSES=") }
        val allowed = line.substringAfter('=').trim('"').split(' ').filter { it.isNotEmpty() }
        assertEquals(ALLOWED_DATASET_LICENSES, allowed.toSet())
    }
}
