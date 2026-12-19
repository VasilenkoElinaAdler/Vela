package com.velaelina.cards

import androidx.compose.ui.geometry.Size
import org.junit.Assert.*
import org.junit.Test

class C01ChromeOracleTest {
    @Test fun missionIdentityAndTaskCounts() {
        val ids=listOf("top","side","courses","m04","m05","m06","m07")
        val counts=listOf(7,6,8,4,8,4,6)
        val titles=listOf(R.string.mission_top_title,R.string.mission_side_title,R.string.mission_courses_title,
            R.string.m04_title,R.string.m05_title,R.string.m06_title,R.string.m07_title)
        assertEquals(ids,MissionRegistry.missions.map{it.storageKey})
        assertEquals(counts,MissionRegistry.missions.map{it.required.size})
        assertEquals(titles,MissionRegistry.missions.map{it.titleRes})
        assertEquals(43,MissionRegistry.taskIds.size)
    }

    @Test fun fieldAspectsAndContainedRect() {
        assertEquals(879f/899f,PartsMission.TOP.aspectRatio,0.00001f)
        assertEquals(1208f/1302f,PartsMission.SIDE.aspectRatio,0.00001f)
        assertEquals(Size(1271f,1238f),m03Canvas)
        // Literal independent letterbox oracle, including both portrait and landscape.
        for(v in listOf(
            listOf(1271f,1238f,1271f,1238f,0f,0f),
            listOf(2542f,1238f,1271f,1238f,635.5f,0f),
            listOf(1271f,2476f,1271f,1238f,0f,619f))) {
            val t=M03Transform(Size(v[0],v[1]))
            assertEquals(v[2],m03Canvas.width*t.scale,0.001f)
            assertEquals(v[3],m03Canvas.height*t.scale,0.001f)
            assertEquals(v[4],t.origin.x,0.001f)
            assertEquals(v[5],t.origin.y,0.001f)
        }
    }
}
