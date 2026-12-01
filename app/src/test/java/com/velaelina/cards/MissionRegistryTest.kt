package com.velaelina.cards
import org.junit.Assert.*
import org.junit.Test

class MissionRegistryTest {
    @Test fun A01_thirdSyntheticMissionNeedsNoRouterChanges() {
        val graph=MissionGraph(listOf(MissionNode("first",emptySet(),setOf("a")),MissionNode("second",setOf("first"),setOf("b")),MissionNode("third",setOf("second"),setOf("c"))))
        assertTrue(graph.unlocked("first",emptySet()))
        assertFalse(graph.unlocked("second",emptySet()))
        assertFalse(graph.unlocked("third",setOf("b")))
        assertFalse(graph.unlocked("unknown",setOf("a","b","c")))
        assertEquals("second",graph.next("first",setOf("a")))
        assertEquals("third",graph.next("second",setOf("a","b")))
        assertNull(graph.next("third",setOf("a","b","c")))
        assertNull(graph.next("first",emptySet()))
    }
    @Test fun A01_invalidGraphRejected() {
        assertTrue(runCatching{MissionGraph(listOf(MissionNode("a",setOf("b"),setOf("x")),MissionNode("b",setOf("a"),setOf("y"))))}.isFailure)
        assertTrue(runCatching{MissionGraph(listOf(MissionNode("a",setOf("absent"),setOf("x"))))}.isFailure)
        assertTrue(runCatching{MissionGraph(listOf(MissionNode("a",emptySet(),setOf("x")),MissionNode("b",emptySet(),setOf("x"))))}.isFailure)
    }
    @Test fun N05_allActiveRoutesReachHome() {
        assertEquals(AppRoute.CATALOGUE,AppRoute.MISSION.back())
        AppRoute.entries.forEach{assertEquals(AppRoute.HOME,it.back().back())}
        assertEquals(AppRoute.HOME,AppRoute.restore("unknown"))
    }
    @Test fun G03_completedTaskCannotDebitOrAwardTwice() {
        val p=GameProgress(completed=setOf("a"))
        assertEquals(p,GameRules.answer(p,"a",false,setOf("a","b")))
        assertEquals(p,GameRules.answer(p,"a",true,setOf("a","b")))
    }
}
