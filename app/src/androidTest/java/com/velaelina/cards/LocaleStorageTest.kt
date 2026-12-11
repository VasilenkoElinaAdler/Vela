package com.velaelina.cards

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/** Independent expectations from LOC-10..16, not derived from current storage keys. */
class LocaleStorageTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs get() = context.getSharedPreferences("vela_l10n_storage_test", Context.MODE_PRIVATE)
    @Before fun reset() { check(prefs.edit().clear().putBoolean("training_migrated_v2", true).commit()) }

    @Test fun ES_legacy43_does_not_transfer_to_other_languages() {
        check(prefs.edit().putStringSet("training_earned_tasks_v2", MissionRegistry.taskIds).commit())
        val es = GameProgressStore(prefs, MissionRegistry, AppLanguage.ES)
        assertEquals(43, es.totalScore())
        for (locale in listOf(AppLanguage.EN, AppLanguage.FR, AppLanguage.RU)) {
            val store = GameProgressStore(prefs, MissionRegistry, locale)
            assertEquals(0, store.totalScore())
            assertTrue(MissionRegistry.missions.all(store::isUnlocked))
            assertFalse(store.started(PartsMission.TOP))
            assertFalse(store.masteredInLocale(PartsMission.TOP))
        }
        assertEquals(43, es.totalScore())
    }

    @Test fun new_language_win_unlocks_globally_without_crediting_ES() {
        val en = GameProgressStore(prefs, MissionRegistry, AppLanguage.EN)
        val es = GameProgressStore(prefs, MissionRegistry, AppLanguage.ES)
        val mission = PartsMission.TOP
        var state = en.newAttempt(mission)
        repeat(7) {
            val next = state.answer(true, .5f, .5f)
            state = requireNotNull(en.commitAnswer(state, next, mission)).advance()
        }
        assertEquals(7, en.totalScore())
        assertEquals(0, es.totalScore())
        assertTrue(es.isUnlocked(PartsMission.SIDE))
        assertTrue(en.masteredInLocale(mission))
        assertFalse(es.masteredInLocale(mission))
        assertEquals(mission.required, es.earnedTaskIds())
    }

    @Test fun attempts_and_losses_remain_independent_after_reopen() {
        val mission = PartsMission.TOP
        val es = GameProgressStore(prefs, MissionRegistry, AppLanguage.ES)
        val fr = GameProgressStore(prefs, MissionRegistry, AppLanguage.FR)
        val a = es.newAttempt(mission)
        val b = fr.newAttempt(mission)
        assertNotEquals(a.attemptId, b.attemptId)
        val wrong = b.answer(false, .5f, .5f)
        assertTrue(fr.saveAccepted(b, wrong, mission))
        assertFalse(es.saveAccepted(b, wrong, mission))
        val restored = GameProgressStore(prefs, MissionRegistry, AppLanguage.FR).resumeAttempt(mission)
        assertEquals(b.attemptId, restored.attemptId)
        assertEquals(b.questions, restored.questions)
        assertEquals(2, restored.lives)
        assertEquals(3, es.resumeAttempt(mission).lives)
        assertEquals(a.attemptId, es.resumeAttempt(mission).attemptId)
    }

    @Test fun explicit_resource_locale_m06_has_approved_questions_and_answers() {
        val expected = listOf(
            Triple(AppLanguage.ES, "¿Trasluchada o virada?", listOf("VIRADA", "TRASLUCHADA")),
            Triple(AppLanguage.EN, "Gybe or tack?", listOf("TACK", "GYBE")),
            Triple(AppLanguage.FR, "Empannage ou virement ?", listOf("VIREMENT", "EMPANNAGE")),
            Triple(AppLanguage.RU, "Поворот фордевинд или оверштаг?", listOf("ОВЕРШТАГ", "ФОРДЕВИНД"))
        )
        for ((language, question, answers) in expected) {
            val localized = language.localizedContext(context)
            assertEquals(question, localized.getString(R.string.m06_question))
            assertEquals(answers, listOf(WindCrossing.PROA, WindCrossing.POPA).map { localized.getString(it.labelRes) })
            assertEquals("Elina Sailing Coach", localized.getString(R.string.app_name))
        }
    }
}
