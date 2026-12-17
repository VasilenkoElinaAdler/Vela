package com.velaelina.cards

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

/** Fixed independent handover oracle. Never derive expected rows from the implementation. */
class C03GeometryOracleTest {
    private data class Row(val id: String, val from: M03Course, val to: M03Course,
        val mirrored: Boolean, val start: Float, val end: Float, val wrong: Float)
    private val rows = listOf(
        Row("01", M03Course.LARGO, M03Course.TRAVES, false, 135f, 90f, 75f),
        Row("02", M03Course.TRAVES, M03Course.CENIDA, true, 90f, 45f, 45f),
        Row("03", M03Course.CENIDA, M03Course.TRAVES, false, 45f, 90f, 15f),
        Row("04", M03Course.TRAVES, M03Course.LARGO, true, 90f, 135f, 45f),
        Row("05", M03Course.LARGO, M03Course.CENIDA, false, 135f, 45f, 75f),
        Row("06", M03Course.CENIDA, M03Course.LARGO, true, 45f, 135f, 15f),
        Row("07", M03Course.LARGO, M03Course.CENIDA, true, 135f, 45f, -15f),
        Row("08", M03Course.CENIDA, M03Course.LARGO, false, 45f, 135f, -75f),
    )
    private fun opening(heading: Float) = when (heading) {
        45f -> 15f
        90f -> 45f
        135f -> 75f
        else -> error("unexpected oracle heading")
    }

    @Test fun catalogueAndPlacements() {
        assertEquals(8, CourseExercise.entries.size)
        assertEquals(rows.map { "course_change.${it.id}" }.toSet(), M05Mission.required)
        for (row in rows) {
            val task = CourseExercise.entries.single { it.id == "course_change.${row.id}" }
            assertEquals(row.from, task.transition.from)
            assertEquals(row.to, task.transition.to)
            assertEquals(row.mirrored, task.mirrored)
            assertEquals(SailingPose(row.end, opening(row.end), row.mirrored), task.pose(true))
            assertEquals(SailingPose(row.end, row.wrong, row.mirrored), task.pose(false))
            for (left in listOf(true, false)) {
                val question = CoursePrompt(task, left)
                assertEquals("course_change.${row.id}:${if (left) "L" else "R"}", M05Mission.encode(question))
                assertEquals(question, M05Mission.decode(M05Mission.encode(question)))
                assertEquals(left, question.isCorrect(0))
                assertEquals(!left, question.isCorrect(1))
            }
        }
        assertTrue(M05Mission.validOrder(CourseExercise.entries.map { CoursePrompt(it, true) }))
        assertFalse(M05Mission.validOrder(List(8) { CoursePrompt(CourseExercise.E01, true) }))
    }

    @Test fun signedHeadingAndSailOpening() {
        // Six distinct directed pairs, each on both tacks, 101 fractions each.
        for (row in rows.take(6)) for (mirrored in listOf(false, true)) {
            val change = CourseChange.entries.single { it.from == row.from && it.to == row.to }
            for (step in 0..100) {
                val fraction = step / 100f
                val expectedHeading = row.start + (row.end - row.start) * fraction
                val expectedOpening = opening(row.start) + (opening(row.end) - opening(row.start)) * fraction
                val pose = change.pose(fraction, mirrored)
                assertEquals(expectedHeading, pose.heading, .001f)
                assertEquals(expectedOpening, requireNotNull(pose.opening), .001f)
                assertEquals(mirrored, pose.mirrored)
                val signedHeading = if (mirrored) -pose.heading else pose.heading
                val dx = sin(Math.toRadians(signedHeading.toDouble()))
                assertTrue(if (mirrored) dx <= -0.7070 else dx >= 0.7070)
                assertTrue(expectedOpening in 15f..75f)
            }
            assertNull(change.target(mirrored).opening)
        }
    }
}
