package io.github.solcott.activitytracker.data.sport

import io.github.solcott.activitytracker.lexicon.formy.FormySports
import kotlin.test.Test
import kotlin.test.assertTrue

/** for-my.space's sports (feed/formy-activities) read as sports this app's catalog knows, and ours that it writes back are known too. */
class FormySportCatalogTest {
    @Test
    fun everyForMyKindReadsAsACatalogSport() {
        for (kind in FormySports.formyKinds) {
            val ours = FormySports.toOurs(kind.sport, kind.discipline, kind.environment, kind.motorAssist)
            assertTrue(SportCatalog.isKnown(ours), "$kind reads as $ours, which the catalog doesn't know")
        }
    }

    @Test
    fun everyKindTheTableWritesIsACatalogSport() {
        for (ours in FormySports.ourKinds) assertTrue(SportCatalog.isKnown(ours), "$ours isn't in the catalog")
    }
}
