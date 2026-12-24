package com.velaelina.cards

import org.junit.Assert.*
import org.junit.Test

class M06AttemptStateTest {
    private object Mission:TrainingMission<String> {
        override val storageKey="m06"; override val titleRes=0
        override val prerequisites=emptySet<String>()
        override val required=setOf("m06.01","m06.02","m06.03","m06.04")
        override fun taskId(question:String)=question
        override fun encode(question:String)=question
        override fun decode(token:String)=token.takeIf{it in required}
        override fun validOrder(order:List<String>)=order.size==4&&order.toSet()==required
        override fun newOrder(previous:List<String>)=required.toList()
    }
    private fun fresh(lives:Int=3) = TrainingAttempt(Mission,Mission.required.toList(),
        progress=GameProgress(lives=lives),attemptId="new-1",m06=M06AttemptState.newAttempt("new-1","m06.01",null))
    private fun observed(a:TrainingAttempt<String>):TrainingAttempt<String> {
        val step=requireNotNull(a.m06).beginObservation()
        return a.copy(m06=requireNotNull(step.finishObservation(step.generation)))
    }
    private fun answer(a:TrainingAttempt<String>,correct:Boolean)=a.answer(correct,.5f,.5f)
    @Test fun releaseFixCancelledViewingAndFreshTaskMarker() {
        val first=fresh().m06!!
        assertFalse(first.hasStartedTask)
        val running=first.beginObservation()
        assertTrue(running.hasStartedTask)
        val stopped=running.cancelObservation()!!
        assertFalse(stopped.observed);assertTrue(stopped.hasStartedTask)
        assertEquals(first.revision,stopped.revision);assertEquals(first.stage,stopped.stage)
        assertNull(stopped.finishObservation(running.generation));assertNull(stopped.finishObservation(stopped.generation))
        assertEquals(stopped,M06AttemptState.decode(stopped.encode()))
        val replay=stopped.beginObservation()
        val stage2=replay.finishObservation(replay.generation)!!.acceptFirst()
        assertTrue(stage2.hasStartedTask);assertTrue(stage2.observed)
        val next=stage2.finishTask("m06.02")
        assertFalse(next.hasStartedTask);assertFalse(next.observed);assertTrue(next.generation>0)
        assertFalse(M06AttemptState.decode("1|old|2|m06.02|0|1|0|8").hasStartedTask)
        assertTrue(M06AttemptState.decode("1|old|2|m06.02|0|2|0|8").hasStartedTask)
        assertTrue(M06AttemptState.decode("1|old|2|m06.02|0|1|1|8").hasStartedTask)
    }
    @Test fun stageOneNeutralAndCleanFinalUsesSharedRule(){
        val start=fresh(2)
        assertEquals(start,answer(start,true))
        val first=answer(observed(start),true)
        assertEquals(2,first.lives);assertEquals(0,first.stars);assertTrue(first.progress.completed.isEmpty())
        assertNull(first.feedback);assertEquals(0,first.index);assertEquals(1,first.revision);assertEquals(2,first.m06!!.stage)
        assertEquals(start.series,first.series);assertTrue(first.m06!!.observed)
        val second=answer(first,true)
        assertEquals(3,second.lives);assertEquals(1,second.stars);assertEquals(setOf("m06.01"),second.progress.completed)
        assertEquals("m06.02",second.m06!!.taskId);assertEquals(1,second.m06!!.stage);assertFalse(second.m06!!.observed)
        assertEquals(1,second.advance().index)
    }
    @Test fun eitherErrorCostsOneAndKeepsStage(){
        val wrong1=answer(observed(fresh()),false).advance()
        assertEquals(2,wrong1.lives);assertEquals(1,wrong1.m06!!.stage);assertTrue(wrong1.progress.taskHadError)
        val stage2=answer(observed(wrong1),true)
        val wrong2=answer(stage2,false).advance()
        assertEquals(1,wrong2.lives);assertEquals(2,wrong2.m06!!.stage);assertFalse(wrong2.m06!!.observed)
        val fixed=answer(observed(wrong2),true).advance()
        assertEquals(1,fixed.lives);assertEquals(0,fixed.stars);assertEquals(1,fixed.index)
        val next=answer(answer(observed(fixed),true),true).advance()
        assertEquals(2,next.lives);assertEquals(1,next.stars)
        val lost=answer(observed(wrong2),false).advance()
        assertEquals(0,lost.lives);assertEquals(AttemptOutcome.LOSS,lost.progress.outcome);assertTrue(lost.done)
    }
    @Test fun exactMarkerRoundTripAndStaleObservation(){
        val stage2=answer(observed(fresh()),true).m06!!
        val replay=stage2.beginObservation()
        assertEquals(2,replay.stage);assertEquals(stage2.revision,replay.revision)
        assertNull(replay.finishObservation(stage2.generation))
        val done=replay.finishObservation(replay.generation)!!
        assertEquals(done,M06AttemptState.decode(done.encode()));assertTrue(done.observed)
        assertFalse(done.matches("old",done.revision,done.taskId));assertFalse(done.matches(done.attemptId,0,done.taskId))
        assertFalse(done.matches(done.attemptId,done.revision,"m06.04"))
        try { M06AttemptState.decode("9|bad");fail("Corrupt marker must fail") } catch(_:IllegalArgumentException){}
    }
    @Test fun canonicalCasesAndMirrorsAlternateAcrossAttempts(){
        val first=fresh().m06!!; val next=M06AttemptState.newAttempt("new-2","m06.04",first.flipped)
        assertEquals(listOf("tack","tack_loss","controlled","loose"),Mission.required.map(first::caseFor))
        assertEquals(listOf(false,true,false,true),Mission.required.map(first::mirrorFor))
        assertEquals(listOf(true,false,true,false),Mission.required.map(next::mirrorFor))
        assertEquals(4,Mission.required.size)
    }
    @Test fun allFourCleanGiveFourStarsAndLegacyStillSingleStage(){
        var a=fresh()
        repeat(4){a=answer(answer(observed(a),true),true).advance()}
        assertTrue(a.won);assertEquals(4,a.stars);assertEquals(Mission.required,a.progress.earned);assertNull(a.m06!!.taskId)
        val legacy=fresh().copy(m06=null)
        assertEquals(1,answer(legacy,true).stars);assertEquals(setOf("m06.01"),answer(legacy,true).progress.completed)
    }
}
