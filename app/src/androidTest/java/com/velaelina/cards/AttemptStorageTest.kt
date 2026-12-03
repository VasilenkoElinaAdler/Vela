package com.velaelina.cards
import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class AttemptStorageTest {
    private val context get()=InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs get()=context.getSharedPreferences("vela_progress",Context.MODE_PRIVATE)
    @Before fun seed(){prefs.edit().clear().putBoolean("training_migrated_v2",true).commit()}
    @Test fun T02_T06_G03_persistOrderAndRejectDuplicateEvent() {
        val store=GameProgressStore(context)
        val start=store.newAttempt(PartsMission.TOP)
        val wrong=start.answer(BoatHit(null),.5f,.5f)
        assertTrue(store.saveAccepted(start,wrong,PartsMission.TOP))
        assertFalse(store.saveAccepted(start,wrong,PartsMission.TOP))
        val restored=GameProgressStore(context).resumeAttempt(PartsMission.TOP)
        assertEquals(start.questions,restored.questions)
        assertEquals(start.current,restored.current)
        assertEquals(2,restored.lives)
        val correct=restored.answer(BoatHit(restored.current),.5f,.5f)
        assertTrue(store.saveAccepted(restored,correct,PartsMission.TOP))
        assertFalse(store.saveAccepted(restored,correct,PartsMission.TOP))
        val next=GameProgressStore(context).resumeAttempt(PartsMission.TOP)
        assertEquals(start.questions,next.questions)
        assertEquals(start.questions[1],next.current)
        assertEquals(1,next.stars)
        assertEquals(0,next.progress.permanentStars)
    }
    @Test fun A02_migrateBothLegacyAttemptsAndEarnedIds() {
        val top=setOf("parts.proa","parts.popa","parts.babor","parts.estribor","parts.timon","parts.foque","parts.vela_mayor")
        val side=setOf("parts.side.foque","parts.side.vela_mayor","parts.side.casco","parts.side.orza","parts.side.botavara","parts.side.mastil")
        prefs.edit().putStringSet("training_earned_tasks_v2",top+side)
            .putInt("training_lives_v2",2).putStringSet("training_attempt_tasks_v2",setOf("parts.proa"))
            .putString("parts_order_v1","PROA,POPA,BABOR,ESTRIBOR,TIMON,FOQUE,VELA_MAYOR")
            .putInt("training_lives_v2_side",1).putStringSet("training_attempt_tasks_v2_side",setOf("parts.side.foque"))
            .putString("parts_order_v1_side","FOQUE,VELA_MAYOR,CASCO,ORZA,BOTAVARA,MASTIL").commit()
        val store=GameProgressStore(context)
        val a=store.resumeAttempt(PartsMission.TOP)
        val b=store.resumeAttempt(PartsMission.SIDE)
        assertEquals(13,a.progress.permanentStars);assertEquals(13,b.progress.permanentStars)
        assertEquals(2,a.lives);assertEquals(1,b.lives)
        assertEquals(BoatPart.POPA,a.current);assertEquals(BoatPart.VELA_MAYOR,b.current)
        assertEquals(1,a.stars);assertEquals(1,b.stars)
        val reset=store.newAttempt(PartsMission.TOP)
        assertEquals(3,reset.lives);assertEquals(0,reset.stars);assertEquals(13,reset.progress.permanentStars)
        assertEquals(1,store.resumeAttempt(PartsMission.SIDE).lives)
    }
    @Test fun A02_freshAndLegacySevenAndUnknownIds() {
        val top=PartsMission.TOP.required
        prefs.edit().putStringSet("training_earned_tasks_v2",top+setOf("obsolete.unknown")).commit()
        val store=GameProgressStore(context)
        assertEquals(7,store.load(PartsMission.TOP).permanentStars)
        assertTrue(store.isUnlocked(PartsMission.SIDE))
        assertTrue(store.newAttempt(PartsMission.TOP).progress.earned.containsAll(top))
        assertTrue(prefs.getStringSet("training_earned_tasks_v2",emptySet())!!.contains("obsolete.unknown"))
    }
    @Test fun A03_invalidV4OrderIsNotSilentlyOverwritten() {
        val store=GameProgressStore(context)
        store.newAttempt(PartsMission.TOP)
        prefs.edit().putString("training_order_v4","INVALID").commit()
        assertTrue(runCatching{store.resumeAttempt(PartsMission.TOP)}.isFailure)
        assertEquals("INVALID",prefs.getString("training_order_v4",null))
        assertEquals(0,store.load(PartsMission.TOP).permanentStars)
    }
}
