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
        listOf("ALBUM","LEGACY_RACE","LEGACY_RESULT").forEach { assertEquals(AppRoute.HOME,AppRoute.restore(it)) }
    }
    @Test fun REL33_03_regataRequiresEveryOneOf43RealTaskIds() {
        val counts = listOf(7,6,8,4,8,4,6)
        val nodes = counts.mapIndexed { i, n ->
            MissionNode("m$i", if(i==0) emptySet() else setOf("m${i-1}"),
                (1..n).map { "m$i.task$it" }.toSet())
        }
        val graph = MissionGraph(nodes)
        val ids = nodes.flatMap { it.tasks }.toSet()
        assertEquals(43, ids.size)
        assertFalse(graph.regataQualified(emptySet()))
        assertFalse(graph.regataQualified(nodes.take(6).flatMap { it.tasks }.toSet()))
        assertFalse(graph.regataQualified(ids - ids.last()))
        assertFalse(graph.regataQualified((ids - ids.last()) + "unknown.legacy"))
        assertTrue(graph.regataQualified(ids))
        assertTrue(graph.regataQualified(ids + "unknown.legacy"))
        assertFalse(MissionGraph(nodes.take(6)).regataQualified(ids))
    }
    @Test fun G03_completedTaskCannotDebitOrAwardTwice() {
        val p=GameProgress(completed=setOf("a"))
        assertEquals(p,GameRules.answer(p,"a",false,setOf("a","b")))
        assertEquals(p,GameRules.answer(p,"a",true,setOf("a","b")))
    }
}
