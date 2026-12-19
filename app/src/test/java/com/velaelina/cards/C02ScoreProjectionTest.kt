package com.velaelina.cards

import org.junit.Assert.*
import org.junit.Test

class C02ScoreProjectionTest {
    @Test fun independentTotalsAndUnreadableLocale() {
        assertEquals(0, HomeScoreSnapshot(mapOf(AppLanguage.ES to 0, AppLanguage.EN to 0, AppLanguage.FR to 0, AppLanguage.RU to 0)).global)
        assertEquals(31, HomeScoreSnapshot(mapOf(AppLanguage.ES to 7, AppLanguage.EN to 6, AppLanguage.FR to 8, AppLanguage.RU to 10)).global)
        assertEquals(172, HomeScoreSnapshot(AppLanguage.entries.associateWith { 43 }).global)
        assertNull(HomeScoreSnapshot(mapOf(AppLanguage.ES to 7, AppLanguage.EN to 6, AppLanguage.FR to null, AppLanguage.RU to 10)).global)
    }
}
