package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.AthleteSpaceType
import io.github.solcott.activitytracker.tools.lexicon.DefId
import io.github.solcott.activitytracker.tools.lexicon.LexType
import io.github.solcott.activitytracker.tools.lexicon.LexiconSet
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Checks [AppCollections] against the lexicon files, so a record type added there is exported too. */
class AppCollectionsTest {
    @Test
    fun mirrorsTheRecordLexicons() {
        val records =
            LexiconSet.load(File("../../lexicons"))
                .defs
                .filter { it.id.name == DefId.MAIN && it.type is LexType.Record && it.id.nsid.startsWith("app.activitytracker.") }
                .map { it.id.nsid }
                .sorted()
        assertEquals(records, AppCollections.records)
    }

    @Test
    fun coversEverySpaceCollection() {
        assertTrue(AppCollections.records.containsAll(AthleteSpaceType.collections))
    }
}
