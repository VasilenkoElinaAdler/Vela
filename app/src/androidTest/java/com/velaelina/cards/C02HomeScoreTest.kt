package com.velaelina.cards

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

class C02HomeScoreTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    @After fun resetLanguage() { check(AppLanguage.select(rule.activity.applicationContext, AppLanguage.ES)) }

    @Test fun homeScoreUsesAllFourLocalesWithoutNewWrites() {
        val context = rule.activity.applicationContext
        val prefs = context.getSharedPreferences("vela_progress", Context.MODE_PRIVATE)
        val before = rule.runOnIdle {
            check(prefs.edit().clear().putBoolean("training_migrated_v2",true)
                .putBoolean("training_locale_namespace_v1",true)
                .putInt("training_score_v5",7)
                .putInt("l10n_v1_en_training_score_v5_side",6)
                .putInt("l10n_v1_fr_training_score_v5_courses",8)
                .putInt("l10n_v1_ru_training_score_v5",7)
                .putInt("l10n_v1_ru_training_score_v5_m04",3).commit())
            check(AppLanguage.select(context, AppLanguage.ES))
            prefs.all.toMap()
        }
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("home_title").assertDoesNotExist()
        rule.onNodeWithTag("home_art").assertExists()
        rule.onNodeWithTag("home_global_score").performScrollTo().assertTextEquals("★ 31/172")
        assertEquals(before, prefs.all)
        for (locale in AppLanguage.entries) {
            rule.onNodeWithTag("home_language_"+locale.tag).performScrollTo().performClick()
            rule.onNodeWithTag("home_global_score").performScrollTo().assertTextEquals("★ 31/172")
            assertEquals(31, GameProgressStore(context,locale).homeScores().global)
        }
    }

    private val context get()=rule.activity.applicationContext
    private val prefs get()=context.getSharedPreferences("vela_progress",Context.MODE_PRIVATE)

    private fun seedRu31() {
        rule.runOnIdle {
            val edit=prefs.edit().clear().putBoolean("training_migrated_v2",true)
                .putBoolean("training_locale_namespace_v1",true)
                .putStringSet("training_earned_tasks_v2",MissionRegistry.taskIds)
            for(m in MissionRegistry.missions) edit.putInt("training_legacy_score_v5"+
                if(m.storageKey=="top") "" else "_"+m.storageKey,0)
            check(edit.putInt("l10n_v1_ru_training_score_v5",7)
                .putInt("l10n_v1_ru_training_score_v5_side",6)
                .putInt("l10n_v1_ru_training_score_v5_courses",8)
                .putInt("l10n_v1_ru_training_score_v5_m04",4)
                .putInt("l10n_v1_ru_training_score_v5_m05",6)
                .putInt("l10n_v1_ru_training_best_stars_v5_courses",8)
                .putLong("l10n_v1_ru_training_best_seconds_v5_courses",20L).commit())
            check(AppLanguage.select(context,AppLanguage.ES))
        }
        rule.activityRule.scenario.recreate()
    }

    private fun assertHomeScore(total:Int) {
        rule.onNodeWithTag("home_global_score").performScrollTo().assertIsDisplayed()
            .assertTextEquals("★ $total/172")
    }

    private fun <Q:Any> applyAnswers(store:GameProgressStore,mission:TrainingMission<Q>,
        answers:List<Boolean>) {
        var current=store.newAttempt(mission)
        for(correct in answers) {
            val next=current.answer(correct,.5f,.5f)
            assertNotEquals(current.revision,next.revision)
            val accepted=requireNotNull(store.commitAnswer(current,next,mission))
            assertNull(store.commitAnswer(current,next,mission))
            current=accepted.advance()
        }
    }

    @Test fun scoreChangesAndLocaleIsolation() {
        seedRu31()
        assertHomeScore(31)
        val es=GameProgressStore(context,AppLanguage.ES)
        val ru=GameProgressStore(context,AppLanguage.RU)
        val earned=es.earnedTaskIds()
        assertEquals(0,es.totalScore())
        assertEquals(31,ru.totalScore())
        rule.runOnIdle { applyAnswers(es,PartsMission.TOP,List(7){true}) }
        rule.activityRule.scenario.recreate()
        assertHomeScore(38)
        assertEquals(7,es.totalScore())
        assertEquals(31,ru.totalScore())
        assertEquals(earned,es.earnedTaskIds())
        rule.runOnIdle { applyAnswers(ru,M03Mission,List(6){true}+listOf(false,true,false,true)) }
        rule.activityRule.scenario.recreate()
        assertHomeScore(36)
        assertEquals(29,ru.totalScore())
        assertEquals(6,ru.score(M03Mission))
        assertEquals(8,ru.load(M03Mission).result?.best?.stars)
        rule.runOnIdle { applyAnswers(ru,M03Mission,List(3){true}+List(3){false}) }
        rule.activityRule.scenario.recreate()
        assertHomeScore(33)
        assertEquals(26,ru.totalScore())
        assertEquals(3,ru.score(M03Mission))
        assertEquals(8,ru.load(M03Mission).result?.best?.stars)
        assertEquals(earned,ru.earnedTaskIds())
        for(language in AppLanguage.entries) {
            rule.onNodeWithTag("home_language_"+language.tag).performScrollTo().performClick()
            assertHomeScore(33)
            assertEquals(when(language){AppLanguage.ES->7;AppLanguage.RU->26;else->0},
                GameProgressStore(context,language).totalScore())
        }
        rule.runOnIdle {
            check(AppLanguage.select(context,AppLanguage.ES))
            check(prefs.edit().putString("l10n_v1_fr_training_score_v5_m06","corrupt").commit())
        }
        rule.activityRule.scenario.recreate()
        val snapshot=prefs.all.toMap()
        rule.onNodeWithTag("home_global_score").performScrollTo()
             .assertIsDisplayed()
            .assert(hasText(AppLanguage.ES.localizedContext(context).getString(R.string.save_error)) or
                hasText(AppLanguage.ES.localizedContext(context).getString(R.string.layout_save_error)))
        assertNull(es.homeScores().global)
        assertEquals(7,es.homeScores().perLocale[AppLanguage.ES])
        assertEquals(26,es.homeScores().perLocale[AppLanguage.RU])
        assertEquals(snapshot,prefs.all)
    }

    @Test fun homeAndResultActionsFitAllLocales() {
        val fixedPlay=listOf("Jugar","Play","Jouer","Играть")
        val fixedResult=listOf("Ver resultado","View result","Voir le résultat","Результат")
        for((i,language) in AppLanguage.entries.withIndex()) {
            seedRu31()
            rule.runOnIdle {
                check(AppLanguage.select(context,language))
                applyAnswers(GameProgressStore(context,language),PartsMission.TOP,List(7){true})
            }
            rule.activityRule.scenario.recreate()
            rule.onNodeWithTag("home_title").assertDoesNotExist()
            rule.onNodeWithTag("home_art").performScrollTo().assertIsDisplayed()
            rule.onNodeWithTag("home_play").performScrollTo().assertIsDisplayed()
            rule.onNode(hasText(fixedPlay[i]) and hasAnyAncestor(hasTestTag("home_play")),useUnmergedTree=true).assertIsDisplayed()
            rule.onNodeWithTag("home_regata").performScrollTo().assertIsNotEnabled()
            rule.onNodeWithTag("audio_settings").performScrollTo().assertIsDisplayed()
            rule.onNodeWithTag("home_play").performScrollTo().performClick()
            val action=rule.onNodeWithTag("mission_top").performScrollTo().assertIsEnabled()
                .assertTextEquals(fixedResult[i])
            val b=action.getUnclippedBoundsInRoot()
            assertTrue((b.bottom-b.top).value>=48f)
            rule.onAllNodes(SemanticsMatcher.keyIsDefined(VelaTextFits),useUnmergedTree=true)
                .fetchSemanticsNodes().forEach { assertTrue(it.config[VelaTextFits]) }
            val store=GameProgressStore(context,language)
            val before=store.resumeAttempt(PartsMission.TOP)
            action.performClick()
            assertEquals(before.attemptId,store.resumeAttempt(PartsMission.TOP).attemptId)
            assertEquals(before.progress.result,store.load(PartsMission.TOP).result)
            rule.onNodeWithTag("mission_home").performClick()
        }
    }
}
