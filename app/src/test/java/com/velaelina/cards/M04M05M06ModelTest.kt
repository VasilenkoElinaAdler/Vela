package com.velaelina.cards

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class M04M05M06ModelTest {
    @Test fun M04_04_06_tillerDirectionUsesHullLocalCoordinates() {
        val points = listOf(
            listOf(0f,20f,-20f,45f), listOf(90f,20f,20f,45f),
            listOf(-90f,-20f,-20f,45f), listOf(180f,-20f,20f,45f),
            listOf(0f,-20f,-20f,-45f), listOf(90f,20f,-20f,-45f),
            listOf(-90f,-20f,20f,-45f), listOf(180f,20f,20f,-45f))
        for ((h,x,y,expected) in points) {
            val actual=requireNotNull(SteeringGeometry.tillerAngle(x,y,h))
            assertEquals(expected,actual,.001f)
            assertEquals(if(expected>0) -1 else 1,SteeringGeometry.bowDirection(actual))
        }
        assertNull(SteeringGeometry.tillerAngle(0f,0f,0f))
        assertEquals(0,SteeringGeometry.bowDirection(0f))
    }

    @Test fun M05_approvedSixTransitionsOnBothTacks() {
        val expected=listOf(
            listOf(135f,75f,90f,45f),listOf(90f,45f,45f,15f),
            listOf(45f,15f,90f,45f),listOf(90f,45f,135f,75f),
            listOf(135f,75f,45f,15f),listOf(45f,15f,135f,75f))
        assertEquals(listOf("01","02","03","04","05","06"),CourseChange.entries.map{it.reference})
        for ((i,task) in CourseChange.entries.withIndex()) for (mirror in listOf(false,true)) {
            val (h1,o1,h2,o2)=expected[i]
            assertEquals(SailingPose(h1,o1,mirror),task.pose(0f,mirror))
            assertEquals(SailingPose(h2,o2,mirror),task.correctPose(mirror))
            assertEquals(SailingPose(h2,null,mirror),task.target(mirror))
            assertEquals(i in setOf(0,1,4),task.cazar)
            for (step in 0..100) {
                val p=task.pose(step/100f,mirror)
                assertTrue(p.heading in minOf(h1,h2)..maxOf(h1,h2))
                assertTrue(requireNotNull(p.opening) in minOf(o1,o2)..maxOf(o1,o2))
                assertEquals(mirror,p.mirrored)
            }
        }
        for (task in listOf(CourseChange.LARGO_CENIDA,CourseChange.CENIDA_LARGO))
            assertEquals(SailingPose(90f,45f),task.pose(.5f))
    }

    @Test fun M06_T02_T03_T04_T05_T11_fourConfirmedKeysAndEndpointGeometry() {
        val mission=M06Mission("fixture.previous")
        val expected=listOf("m06.01","m06.02","m06.03","m06.04")
        val keys=listOf(WindCrossing.PROA,WindCrossing.PROA,WindCrossing.POPA,WindCrossing.POPA)
        assertEquals(expected.toSet(),mission.required)
        assertEquals(mission.required,MissionRegistry.find("m06")?.required)
        assertEquals(setOf("m05"),MissionRegistry.find("m06")?.prerequisites)
        for ((i,id) in expected.withIndex()) {
            val task=requireNotNull(mission.decode(id))
            assertEquals(id,mission.encode(task))
            assertEquals(keys[i],task.crossing)
            WindCrossing.entries.forEach{assertEquals(it==keys[i],mission.accepts(task,it))}
            fun heading(t:Float): Float {
                val pose=task.previewPose(t)
                return ((if(pose.mirrored)-pose.heading else pose.heading)+360f)%360f
            }
            val row=listOf(listOf(315f,0f,45f),listOf(45f,0f,315f),
                listOf(135f,180f,225f),listOf(225f,180f,135f))[i]
            assertEquals(row,listOf(heading(0f),heading(.5f),heading(1f)))
            val opening=if(i<2)15f else 75f
            assertEquals(opening,kotlin.math.abs(requireNotNull(task.previewPose(0f).opening)),.001f)
            assertEquals(-requireNotNull(task.previewPose(0f).opening),requireNotNull(task.previewPose(1f).opening),.001f)
        }
        assertNull(mission.decode("m06.05"))
        var order=emptyList<TackChangeExercise>()
        val rng=Random(32)
        repeat(30) {
            val next=mission.newOrder(order,rng)
            assertTrue(mission.validOrder(next))
            assertNotEquals(order,next)
            order=next
        }
    }

    @Test fun M06_T06_T07_T08_sharedAttemptAndLedger() {
        val m=M06Mission("fixture.previous")
        val prior=MissionRegistry.taskIds-m.required
        var state=TrainingAttempt(m,m.newOrder(emptyList(),Random(3)),GameProgress(earned=prior))
        val first=state.current
        state=state.answer(false,.5f,.5f)
        assertEquals(state,state.answer(true,.5f,.5f))
        state=state.advance()
        assertEquals(first,state.current)
        assertEquals(2,state.lives)
        repeat(4){i->
            state=state.answer(true,.5f,.5f)
            assertEquals(i+1,state.stars)
            assertEquals(if(i==3)prior+m.required else prior,state.progress.earned)
            state=state.advance()
        }
        assertTrue(state.won);assertEquals(4,state.progress.newStars)
        val earned=state.progress.earned
        state=TrainingAttempt(m,m.newOrder(state.questions,Random(9)),GameRules.newAttempt(state.progress))
        repeat(4){state=state.answer(true,.5f,.5f).advance()}
        assertEquals(0,state.progress.newStars)
        state=TrainingAttempt(m,m.newOrder(state.questions,Random(7)),GameRules.newAttempt(state.progress))
        state=state.answer(true,.5f,.5f).advance()
        repeat(3){state=state.answer(false,.5f,.5f).advance()}
        assertTrue(state.done);assertFalse(state.won);assertEquals(0,state.stars)
        assertEquals(earned,state.progress.earned)
    }
}
