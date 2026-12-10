package com.velaelina.cards

import org.junit.Assert.*
import org.junit.Test

class IntegrationCatalogueTest {
    @Test fun archivedSteeringCandidateAndReleaseAssessment() {
        val expected=listOf(0f to -25f,0f to 25f,25f to -25f,-25f to 25f)
        assertEquals(expected,SteeringTask.entries.map{it.start to it.goal})
        for(q in SteeringTask.entries) {
            assertNull(q.assess(q.start))
            assertTrue(q.assess(q.goal)==true)
            assertTrue(q.assess(q.goal+8f)==true)
            val direction=if(q.goal>q.start)1f else -1f
            assertNull(q.assess(q.start-direction*9f))
            assertFalse(q.assess(q.start-direction*10f)!!)
            assertEquals(q,M04Mission.decode(M04Mission.encode(q)))
        }
    }

    @Test fun archivedM05EightQuestionsBothAnswerSidesAndOppositeBoard() {
        val headings=listOf(90f,45f,90f,135f,45f,135f,45f,135f)
        val openings=listOf(45f,15f,45f,75f,15f,75f,15f,75f)
        val wrong=listOf(75f,45f,15f,45f,75f,15f,-15f,-75f)
        val mirror=listOf(false,true,false,true,false,true,true,false)
        assertEquals((1..8).map{"course_change.0"+it}.toSet(),M05Mission.required)
        CourseExercise.entries.forEachIndexed { i,q ->
            assertEquals(SailingPose(headings[i],openings[i],mirror[i]),q.pose(true))
            assertEquals(SailingPose(headings[i],wrong[i],mirror[i]),q.pose(false))
            for(left in listOf(false,true)) {
                val p=CoursePrompt(q,left)
                assertEquals(p,M05Mission.decode(M05Mission.encode(p)))
                assertNotEquals(p.isCorrect(0),p.isCorrect(1))
            }
        }
    }

    @Test fun realRegistryContainsSevenSequentialMissionsWithoutDuplicateIds() {
        val missions=MissionRegistry.missions
        assertEquals(listOf("top","side","courses","m04","m05","m06","m07"),missions.map{it.storageKey})
        assertEquals(listOf(7,6,8,4,8,4,6),missions.map{it.required.size})
        assertEquals(43,MissionRegistry.taskIds.size)
        var earned=emptySet<String>()
        missions.forEachIndexed { i,m ->
            assertTrue(MissionRegistry.unlocked(m,earned))
            if(i<missions.lastIndex)assertFalse(MissionRegistry.unlocked(missions[i+1],earned))
            earned+=m.required
        }
        assertTrue(MissionRegistry.graph.regataQualified(earned))
        assertFalse(MissionRegistry.graph.regataQualified(earned-missions.last().required))
    }
}
